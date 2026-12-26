package com.media.manager621
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare

internal fun smbRows(server:Remote,path:String):List<RemoteRow> {
    val parts = path.trim('/').split('/')
    require(parts.all(::remoteLeaf)) { "Enter a share name as starting folder" }
    val domain = server.user.substringBefore('\\',"")
    val login = server.user.substringAfter('\\')
    val config = SmbConfig.builder().withSigningRequired(true).build()
    SMBClient(config).use { client ->
        client.connect(server.host,server.port).use { connection ->
            val auth = AuthenticationContext(login,server.password.toCharArray(),domain)
            connection.authenticate(auth).use { session ->
                (session.connectShare(parts.first()) as DiskShare).use { disk ->
                    return disk.list(parts.drop(1).joinToString("\\")).map {
                        RemoteRow(it.fileName,(it.fileAttributes and 16L)!=0L,it.endOfFile)
                    }
                }
            }
        }
    }
}
