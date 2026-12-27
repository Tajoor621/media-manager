package com.media.manager621

import android.app.*
import android.content.Intent
import android.graphics.Bitmap
import android.widget.*
import android.security.keystore.*
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.security.*
import java.net.*
import javax.net.ssl.*

internal data class HostRequest(val folder:File,val write:Boolean,val ready:(String,String,String)->Unit)
private val requests=java.util.concurrent.ConcurrentHashMap<String,HostRequest>()

class HostSetup:PhoneHost {
    override fun offer(activity:MainActivity,folder:File) {
        with(activity) {
            button("Share folder over HTTPS") {
                val write=CheckBox(this).apply { text="Allow new files for this session" }
                AlertDialog.Builder(this).setTitle("Share ${folder.path} for 10 minutes?")
                    .setMessage("Includes visible subfolders. Use a trusted private network. Compare the certificate fingerprint before pairing. Stop from the notification.")
                    .setView(write).setNegativeButton("Cancel",null).setPositiveButton("Start"){_,_ ->
                        val id=java.util.UUID.randomUUID().toString()
                        requests[id]=HostRequest(folder,write.isChecked){ url,fp,pin ->
                            runOnUiThread {
                                if(!isDestroyed && unlocked) {
                                    val matrix=QRCodeWriter().encode(fp,BarcodeFormat.QR_CODE,400,400)
                                    val bitmap=Bitmap.createBitmap(400,400,Bitmap.Config.RGB_565)
                                    for(y in 0..399)for(x in 0..399)bitmap.setPixel(x,y,if(matrix[x,y])-16777216 else -1)
                                    AlertDialog.Builder(this).setTitle("HTTPS · $url")
                                        .setMessage("SHA-256\n$fp\nPairing code · $pin")
                                        .setView(ImageView(this).apply{setImageBitmap(bitmap)})
                                        .setNegativeButton("Stop"){_,_->stopService(Intent(this,PhoneService::class.java))}
                                        .setPositiveButton("Hide",null).show()
                                } else stopService(Intent(this,PhoneService::class.java))
                            }
                        }
                        startForegroundService(Intent(this,PhoneService::class.java).setAction(id))
                    }.show()
            }
            button("Stop HTTPS sharing"){stopService(Intent(this,PhoneService::class.java))}
        }
    }
}

private fun certificate():Pair<SSLContext,String> {
    val alias="phone-share"
    val keys=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    KeyPairGenerator.getInstance("EC","AndroidKeyStore").apply {
        initialize(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
            .setDigests(KeyProperties.DIGEST_SHA256,KeyProperties.DIGEST_SHA384,KeyProperties.DIGEST_SHA512).build())
        generateKeyPair()
    }
    val cert=keys.getCertificate(alias) as java.security.cert.X509Certificate
    cert.verify(cert.publicKey)
    val manager=object:X509ExtendedKeyManager(){
        override fun chooseServerAlias(type:String,issuers:Array<out Principal>?,socket:Socket?)=if(type=="EC") alias else null
        override fun getServerAliases(type:String,issuers:Array<out Principal>?)=if(type=="EC")arrayOf(alias) else null
        override fun getPrivateKey(name:String)=if(name==alias)keys.getKey(alias,null) as PrivateKey else null
        override fun getCertificateChain(name:String)=if(name==alias)arrayOf(cert) else null
        override fun chooseClientAlias(types:Array<out String>?,issuers:Array<out Principal>?,socket:Socket?)=null
        override fun getClientAliases(type:String,issuers:Array<out Principal>?)=null
    }
    val context=SSLContext.getInstance("TLS").apply {init(arrayOf(manager),null,null)}
    return context to MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString(":"){"%02X".format(it)}
}

class PhoneService:Service() {
    @Volatile private var server:ServerSocket?=null
    @Volatile private var peer:Socket?=null
    private val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    private val timer=android.os.Handler(android.os.Looper.getMainLooper())
    private var active=false
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent?.action=="stop"){stopSelf();return START_NOT_STICKY}
        val share=requests.remove(intent?.action.orEmpty()) ?: return START_NOT_STICKY
        if(active){Toast.makeText(this,"Stop the active share first",Toast.LENGTH_LONG).show();return START_NOT_STICKY}
        active=true
        val notifications=getSystemService(NotificationManager::class.java)!!
        notifications.createNotificationChannel(NotificationChannel("lan","HTTPS sharing",NotificationManager.IMPORTANCE_DEFAULT))
        val stop=PendingIntent.getService(this,0,Intent(this,PhoneService::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        startForeground(623,Notification.Builder(this,"lan").setContentTitle("Sharing ${share.folder.name} over HTTPS")
            .setSmallIcon(android.R.drawable.stat_sys_upload).setOngoing(true)
            .addAction(Notification.Action.Builder(null,"Stop",stop).build()).build())
        timer.postDelayed({stopSelf()},600000)
        worker.execute {
            try {
                val ip=NetworkInterface.getNetworkInterfaces().toList().filter {it.isUp && it.name.startsWith("wlan")}
                    .flatMap{it.inetAddresses.toList()}.first {it is Inet4Address && it.isSiteLocalAddress}
                val (tls,fp)=certificate()
                val pin=(10000000+SecureRandom().nextInt(90000000)).toString()
                val session=Pairing(pin)
                (tls.serverSocketFactory.createServerSocket(8792,4,ip) as SSLServerSocket).use { listener ->
                    server=listener
                    listener.enabledProtocols=listener.supportedProtocols.filter {it=="TLSv1.2" || it=="TLSv1.3"}.toTypedArray()
                    checkpoint()
                    share.ready("https://${ip.hostAddress}:8792",fp,pin)
                    while(!Thread.currentThread().isInterrupted) {
                        listener.accept().use { socket ->
                            peer=socket
                            socket.soTimeout=10000
                            runCatching { checkpoint();servePhone(socket,session,share) }
                        }
                    }
                }
            } catch(e:Exception){
                if(!Thread.currentThread().isInterrupted)timer.post {Toast.makeText(this,"Share unavailable. Check Wi-Fi and port 8792.",Toast.LENGTH_LONG).show()}
            } finally {stopSelf()}
        }
        return START_NOT_STICKY
    }
    override fun onDestroy(){
        timer.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        runCatching {server?.close()}
        runCatching {peer?.close()}
        super.onDestroy()
    }
}
