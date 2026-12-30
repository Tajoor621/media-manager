package com.media.manager621

internal interface RootBrowser { fun showRoot(activity:MainActivity,path:String) }
internal fun systemImagePath(path:String,extended:Boolean=false): Boolean =
    path.length<=4096 && path.matches(Regex("/(system|vendor|product|odm"+(if(extended)"|apex|system_ext" else "")+")(/[A-Za-z0-9_.+-]+)*")) &&
        path.split('/').none { it == "." || it == ".." }

internal fun shellWord(value:String):String {
    require(value.none{it.code<32})
    return "'"+value.replace("'","'\\''")+"'"
}
internal fun listingArgs(path:String,extended:Boolean):List<String>{
    require(systemImagePath(path,extended))
    return listOf("/system/bin/ls","-1Ap","--",path)
}
internal class RootAvailability(private val now:()->Long){
    private var until=Long.MIN_VALUE
    private var result=false
    @Synchronized fun check(consent:Boolean,probe:()->Boolean):Boolean{
        if(!consent)return false
        if(now()>=until){
            result=runCatching(probe).getOrDefault(false)
            until=now()+60000
        }
        return result
    }
}
