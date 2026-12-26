package com.media.manager621

import java.net.URI
import javax.net.ssl.HttpsURLConnection
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

private fun xml(data:String):Element {
    require(!data.contains("<!DOCTYPE",true) && !data.contains("<!ENTITY",true))
    return DocumentBuilderFactory.newInstance().apply { isNamespaceAware=true; isExpandEntityReferences=false }
        .newDocumentBuilder().parse(data.byteInputStream()).documentElement
}
private fun Element.elements(key:String):List<Element> {
    val list=getElementsByTagNameNS("*",key)
    return (0 until list.length).map { list.item(it) as Element }
}
private fun Element.value(key:String)=elements(key).firstOrNull()?.textContent.orEmpty()

private fun mediaRequest(uri:URI,service:String?=null,id:String="0"):Element {
    val c=uri.toURL().openConnection() as HttpsURLConnection
    try {
        c.connectTimeout=10000;c.readTimeout=15000;c.instanceFollowRedirects=false
        if(service!=null) {
            c.requestMethod="POST";c.doOutput=true
            c.setRequestProperty("SOAPAction","\"$service#Browse\"")
            c.setRequestProperty("Content-Type","text/xml; charset=utf-8")
            val body="""<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"><s:Body>
            <u:Browse xmlns:u="$service"><ObjectID>${android.text.TextUtils.htmlEncode(id)}</ObjectID>
            <BrowseFlag>BrowseDirectChildren</BrowseFlag><Filter>*</Filter>
            <StartingIndex>0</StartingIndex><RequestedCount>500</RequestedCount><SortCriteria/>
            </u:Browse></s:Body></s:Envelope>"""
            c.outputStream.use { it.write(body.toByteArray()) }
        }
        check(c.responseCode==200)
        val sink=java.io.ByteArrayOutputStream()
        c.inputStream.use { input ->
            val chunk=ByteArray(16384)
            while(true){
                val n=input.read(chunk)
                if(n<0)break
                require(sink.size()+n<=4*1024*1024)
                sink.write(chunk,0,n)
            }
        }
        return xml(sink.toString("UTF-8"))
    } finally {c.disconnect()}
}
internal fun MainActivity.mediaServer(input:String,history:List<String> = listOf("0")) {
    if(!unlocked)return
    layout("Media server · Read only",compact=true)
    button("Back") { if(history.size==1)RemoteScreen().show(this) else mediaServer(input,history.dropLast(1)) }
    note("First 500 entries per folder. Other origins and redirects are refused.")
    readForScreen({
        val base=sameOrigin(URI(input),input)
        val service=mediaRequest(base).elements("service").first { it.value("serviceType").matches(Regex("urn:schemas-upnp-org:service:ContentDirectory:[0-9]+")) }
        val endpoint=sameOrigin(base,service.value("controlURL"))
        val response=mediaRequest(endpoint,service.value("serviceType"),history.last())
        val list=xml(response.value("Result"))
        list.elements("container").map { Triple(it.value("title"),it.getAttribute("id"),true) }+
            list.elements("item").mapNotNull { item ->
                val url=item.value("res")
                if(url.isBlank())null else runCatching { Triple(item.value("title"),sameOrigin(endpoint,url).toString(),false) }.getOrNull()
            }
    }) { entries ->
        lazyFiles(content,entries){ (label,url,folder) ->
            text=if(folder)"▸ $label" else label
            setOnClickListener {
                if(folder)mediaServer(input,history+url)
                else android.app.AlertDialog.Builder(this@mediaServer).setTitle(label).setMessage(url).setPositiveButton("Close",null).show()
            }
        }
    }
}
