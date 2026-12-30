package com.media.manager621

import android.app.AlertDialog
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.text.InputType
import android.util.Base64
import android.widget.*
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.SSLContext
import org.apache.commons.net.ftp.*
import org.json.JSONArray

internal data class Remote(val protocol:String,val host:String,val port:Int,val user:String,val password:String,val path:String)
internal data class RemoteRow(val name:String,val directory:Boolean,val size:Long)
private val protocols = arrayOf("FTPS","FTP","SMB","SFTP","SFTP key")
private object Credentials {
    private const val alias = "mm-remote-accounts"
    @Synchronized private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias,null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build()
        return KeyGenerator.getInstance("AES","AndroidKeyStore").apply { init(spec) }.generateKey()
    }
    fun encode(remote: Remote):String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        val body = with(remote) { JSONArray(listOf(protocol,host,port,user,password,path)).toString() }
        return Base64.encodeToString(cipher.iv+cipher.doFinal(body.toByteArray()),Base64.NO_WRAP)
    }
    fun decode(value:String):Remote {
        val data = Base64.decode(value,Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,data,0,12))
        val row = JSONArray(String(cipher.doFinal(data,12,data.size-12),Charsets.UTF_8))
        return with(row) { Remote(getString(0),getString(1),getInt(2),getString(3),getString(4),getString(5)) }
    }
}

internal class RemoteScreen : OnlineStorage {
    override fun locations(activity:MainActivity):Unit=with(activity){
        button("Network · Add or manage servers"){show(activity)}
        button("Cloud · Manage provider access"){cloudLocations()}
        val target=content
        getSharedPreferences("remote-servers",0).all.values.filterIsInstance<String>().forEach { value ->
            readForScreen({Credentials.decode(value)}){r->
                target.addView(Button(activity).apply{text="Network · ${r.protocol} · ${r.host} / ${r.path}"; setOnClickListener{browse(activity,r,r.path)}})
            }
        }
    }
    override fun show(activity: MainActivity): Unit = with(activity) {
        if (!unlocked) return@with
        layout("Network storage",compact=true)
        button("Back to storage") { showMediaHome() }
        button("DLNA · HTTPS device description") { textDialog("Device description URL") { mediaServer(it) } }
        val store = getSharedPreferences("remote-servers",0)
        for ((id,value) in store.all) {
            if(value !is String)continue
            readForScreen({ Credentials.decode(value) }) { remote ->
                button("${remote.protocol} · ${remote.host}:${remote.port}") {
                    AlertDialog.Builder(this).setTitle(remote.host)
                        .setItems(if(remote.protocol.startsWith("SFTP")) arrayOf("Browse","Forget","SSH terminal") else arrayOf("Browse","Forget")) { _,i ->
                            if(i==0) browse(this,remote,remote.path)
                            else if(i==2) terminal(remote)
                            else {store.edit().remove(id).apply();show(this)}
                        }.show()
                }
            }
        }
        button("Cloud folders · Android providers") { cloudLocations() }
        button("Add connection") {
            val fields = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
            val type = Spinner(this)
            type.adapter = ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,protocols)
            fields.addView(type)
            fun field(label:String)=EditText(this).apply { hint=label;isSingleLine=true;fields.addView(this) }
            val host=field("Hostname or IPv4")
            val port=field("Port (optional)")
            val user=field("Username")
            val password=field("Password").apply { inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
            val privateKey=field("For key mode only: paste unencrypted PEM").apply {
                inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                isSingleLine=false
            }
            val path=field("Starting folder (SMB requires share name)")
            AlertDialog.Builder(this).setTitle("Save connection").setView(ScrollView(this).apply {addView(fields)})
                .setNegativeButton("Cancel",null).setPositiveButton("Save") { _,_ ->
                    val protocol=type.selectedItem.toString()
                    val number=port.text.toString().ifBlank { if(protocol=="SMB") "445" else if(protocol.startsWith("SFTP")) "22" else "21" }.toIntOrNull()
                    val address=host.text.toString().trim()
                    val login=user.text.toString()
                    val secret=if(protocol.endsWith("key"))privateKey.text.toString() else password.text.toString()
                    val base=path.text.toString().trim('/').let { if(it.isBlank()) "" else "/$it" }
                    if(!endpointHost(address)||number==null||number !in 1..65535||
                        listOf(login,if(protocol.endsWith("key"))"" else secret,base).any { v -> v.any { it.code < 32 } }||
                        base.split('/').any {it==".."} ) error("Invalid connection details")
                    else readForScreen({Credentials.encode(Remote(protocol,address,number,login,secret,base))}) {
                        store.edit().putString(java.util.UUID.randomUUID().toString(),it).apply()
                        show(this)
                    }
                }.show()
        }
        note("FTPS uses explicit TLS and system trust. Plain FTP exposes credentials and contents. Use only on a trusted network. Saved credentials are encrypted on this device.")
    }

    private fun browse(activity:MainActivity,remote:Remote,path:String):Unit = with(activity) {
        if(!unlocked)return@with
        layout(remote.host+path,compact=true)
        button("Connections") {show(activity)}
        if(path!=remote.path)button("Parent") {browse(activity,remote,path.substringBeforeLast('/'))}
        note("Read-only directory listing")
        fun display(files:List<RemoteRow>) {
            note("${files.size} entries")
            lazyFiles(content,files.filter {remoteLeaf(it.name)}) { f ->
                text=if(f.directory)"▸ "+f.name else f.name+" · "+formatSize(f.size)
                setOnClickListener { if(f.directory)browse(activity,remote,path+"/"+f.name) }
            }
        }
        if(remote.protocol.startsWith("SFTP")) withSsh(remote,{ ssh ->
            ssh.newSFTPClient().use { sftp -> sftp.ls(path.ifEmpty { "/" }).map { RemoteRow(it.name,it.isDirectory,it.attributes.size) } }
        },::display)
        else readForScreen({list(remote,path)},::display)
    }

    private fun list(remote:Remote,path:String):List<RemoteRow> {
        if(remote.protocol=="SMB") return smbRows(remote,path)
        val client = if(remote.protocol=="FTPS") FTPSClient(false,SSLContext.getDefault()).apply {
            setEndpointCheckingEnabled(true)
        } else FTPClient()
        try {
            client.connectTimeout=12000
            client.defaultTimeout=20000
            client.setDataTimeout(20000)
            client.connect(remote.host,remote.port)
            check(FTPReply.isPositiveCompletion(client.replyCode)) { "Server refused connection" }
            check(client.login(remote.user,remote.password)) { "Login failed" }
            if(client is FTPSClient){client.execPBSZ(0);client.execPROT("P")}
            client.enterLocalPassiveMode()
            check(client.changeWorkingDirectory(path.ifEmpty { "/" })) { "Cannot open folder" }
            val rows=client.listFiles()
            check(FTPReply.isPositiveCompletion(client.replyCode)) { "Cannot list files" }
            return rows.map { RemoteRow(it.name,it.isDirectory,it.size) }
        } finally { runCatching { client.disconnect() } }
    }
}
