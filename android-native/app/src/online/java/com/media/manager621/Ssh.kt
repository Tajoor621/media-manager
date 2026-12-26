package com.media.manager621

import android.app.AlertDialog
import android.util.Base64
import java.security.MessageDigest
import java.security.PublicKey
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.transport.verification.HostKeyVerifier

internal fun <T> MainActivity.withSsh(remote:Remote, work:(SSHClient)->T, deliver:(T)->Unit) {
    val prefs = getSharedPreferences("ssh-pins",0)
    val host = remote.host.lowercase()+":"+remote.port
    val saved = prefs.getString(host,null)
    readForScreen({
        var seen:String?=null
        val result = runCatching {
            SSHClient().use { ssh ->
                ssh.connectTimeout=12000
                ssh.timeout=30000
                ssh.addHostKeyVerifier(object:HostKeyVerifier {
                    override fun findExistingAlgorithms(hostname:String,port:Int) = mutableListOf<String>()
                    override fun verify(hostname:String,port:Int,key:PublicKey):Boolean {
                        val data=Buffer.PlainBuffer().putPublicKey(key).compactData
                        val fingerprint="SHA256:"+Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(data),Base64.NO_WRAP or Base64.NO_PADDING)
                        seen=fingerprint
                        return hostTrust(saved,fingerprint)==Trust.MATCH
                    }
                })
                ssh.connect(remote.host,remote.port)
                if(remote.protocol.endsWith("key")) {
                    val provider=ssh.loadKeys(remote.password,null,null)
                    ssh.authPublickey(remote.user,provider)
                } else ssh.authPassword(remote.user,remote.password)
                work(ssh)
            }
        }
        seen to result
    }) { (received,result) ->
        when {
            received==null -> error("No SSH host key received. Check connection and supported algorithms.")
            hostTrust(saved,received)==Trust.CHANGED -> error("Host key changed for $host. Connection blocked.")
            saved==null -> AlertDialog.Builder(this).setTitle("Confirm host key")
                .setMessage("$host\n$received\nCompare this fingerprint with the administrator before saving.")
                .setNegativeButton("Cancel",null).setPositiveButton("Pin and connect") { _,_ ->
                    prefs.edit().putString(host,received).apply()
                    withSsh(remote,work,deliver)
                }.show()
            else -> result.fold(deliver) { error("SSH connection or operation failed.") }
        }
    }
}
