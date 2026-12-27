package com.media.manager621

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

internal class Pairing(private val code:String) {
    private var attempts=5
    private var token:String?=null
    @Synchronized fun pair(input:String):String? {
        if(token!=null || attempts<=0)return null
        attempts--
        if(!MessageDigest.isEqual(code.toByteArray(),input.toByteArray()))return null
        return Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also{ SecureRandom().nextBytes(it) }).also {token=it}
    }
    @Synchronized fun accepts(value:String):Boolean {
        val key=token ?: return false
        return MessageDigest.isEqual("Bearer $key".toByteArray(),value.toByteArray())
    }
}
internal interface PhoneHost { fun offer(activity:MainActivity,folder:java.io.File) }

/** Limit the phone API to visible descendants of the folder chosen for this session. */
internal fun shareTarget(root:java.io.File,relative:String):java.io.File {
    require(root.isDirectory && root.canonicalFile==root)
    if(relative.isEmpty())return root
    val segments=relative.split('/')
    require(segments.size<=64)
    var target=root
    segments.forEach { part ->
        require(remoteLeaf(part) && !part.startsWith("."))
        target=target.resolve(part)
        require(!java.nio.file.Files.isSymbolicLink(target.toPath()))
    }
    require(target.canonicalFile==target)
    return target
}
