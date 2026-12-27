package com.media.manager621

import java.net.Socket
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import org.json.*

internal fun servePhone(socket:Socket,session:Pairing,share:HostRequest) {
    val input=socket.getInputStream().buffered()
    val output=socket.getOutputStream()
    var remaining=16384
    fun line():String {
        val s=StringBuilder()
        while(--remaining>0){
            val b=input.read()
            require(b>=0)
            if(b==10)return s.toString().removeSuffix("\r")
            s.append(b.toChar())
        }
        throw IllegalArgumentException()
    }
    val (method,path)=line().split(" ")
    val url=android.net.Uri.parse(path)
    val headers=mutableMapOf<String,String>()
    while(true){
        val row=line()
        if(row.isEmpty())break
        require(headers.put(row.substringBefore(':').lowercase(),row.substringAfter(':').trim())==null)
    }
    val origin="https://tajoor621.github.io"
    fun head(code:Int,length:Long,type:String) {
        output.write(("HTTP/1.1 $code Response\r\nConnection: close\r\nCache-Control: no-store\r\n"+
            "Access-Control-Allow-Origin: $origin\r\nAccess-Control-Allow-Headers: Authorization, Content-Type\r\n"+
            "Access-Control-Allow-Methods: GET, PUT, POST, OPTIONS\r\nX-Content-Type-Options: nosniff\r\n"+
            "Content-Type: $type\r\nContent-Length: $length\r\n\r\n").toByteArray())
    }
    fun reply(code:Int,body:String=""){
        val data=body.toByteArray()
        head(code,data.size.toLong(),"application/json")
        output.write(data)
    }
    if(headers["origin"]?.let{it!=origin}==true)return reply(403)
    if(method=="OPTIONS")return reply(204)
    val auth=headers["authorization"].orEmpty()
    if(method=="POST" && url.path=="/pair" && auth.startsWith("Pin ")){
        val token=session.pair(auth.drop(4)) ?: return reply(401)
        return reply(200,JSONObject().put("token",token).toString())
    }
    if(!session.accepts(auth))return reply(401)
    val root=share.folder
    if(root.canonicalFile!=root || !root.isDirectory)return reply(403)
    val name=url.getQueryParameter("path").orEmpty()
    val file=runCatching {shareTarget(root,name)}.getOrElse{return reply(403)}
    if(method=="GET" && url.path=="/list"){
        if(!file.isDirectory)return reply(404)
        val entries=JSONArray()
        diskPages(file,false,"") { rows -> rows.filter{ it.directory || it.file.isFile }.forEach {
            require(entries.length()<10000)
            entries.put(JSONObject().put("name",it.file.name).put("size",it.size).put("folder",it.directory))
        }}
        return reply(200,JSONObject().put("entries",entries).put("writable",share.write).toString())
    }
    if(url.path!="/file" || name.isEmpty())return reply(400)
    val parent=file.parentFile ?: return reply(400)
    if(!parent.isDirectory)return reply(404)
    if(method=="GET"){
        if(!file.isFile || file.canonicalFile!=file)return reply(404)
        Files.newInputStream(file.toPath(),LinkOption.NOFOLLOW_LINKS).use { stream ->
            head(200,file.length(),"application/octet-stream")
            stream.copyTo(output)
        }
    } else if(method=="PUT" && share.write){
        val length=headers["content-length"]?.toLongOrNull() ?: return reply(400)
        if(length !in 0..268435456L)return reply(413)
        if(file.exists())return reply(409)
        val tmp=Files.createTempFile(parent.toPath(),".phone-",".part")
        try {
            Files.newOutputStream(tmp,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS).use { dest ->
                var left=length
                val buffer=ByteArray(65536)
                while(left>0){
                    checkpoint()
                    val n=input.read(buffer,0,minOf(left,buffer.size.toLong()).toInt())
                    require(n>0)
                    dest.write(buffer,0,n)
                    left-=n
                }
            }
            checkpoint()
            require(shareTarget(root,name)==file && !Files.isSymbolicLink(tmp))
            Files.move(tmp,file.toPath())
            reply(201)
        } finally { Files.deleteIfExists(tmp) }
    } else reply(403)
}
