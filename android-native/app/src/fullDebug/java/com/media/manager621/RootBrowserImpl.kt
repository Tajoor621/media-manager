package com.media.manager621

import java.util.concurrent.TimeUnit

/** Debug builds only. No automatic probing on startup or refresh. */
internal class RootBrowserImpl:RootBrowser {
    companion object {
        private val availability=RootAvailability{android.os.SystemClock.elapsedRealtime()}
    }
    private fun invoke(args:List<String>,path:String?=null):List<String>{
        // Android su implementations accept a single shell command after -c.
        // Every variable word is quoted, including the canonical path comparison.
        val command=buildString {
            if(path!=null){
                val quoted=shellWord(path)
                append("test \"\$(/system/bin/readlink -f $quoted)\" = $quoted && ")
            }
            append(args.joinToString(" ",transform=::shellWord))
        }
        val process=ProcessBuilder(listOf("su","-c",command)).redirectErrorStream(true).start()
        val timer=java.util.concurrent.Executors.newSingleThreadScheduledExecutor()
        try{
            timer.schedule(Runnable{process.destroyForcibly()},15,TimeUnit.SECONDS)
            process.outputStream.close()
            val rows=process.inputStream.bufferedReader().useLines{it.take(50001).toList()}
            check(rows.size<=50000 && process.waitFor(1,TimeUnit.SECONDS) && process.exitValue()==0)
            return rows
        }finally{timer.shutdownNow();process.destroy()}
    }
    override fun showRoot(activity:MainActivity,path:String):Unit=with(activity){
        val extended=extendedRoot
        if(!unlocked || !rootSession || !systemImagePath(path,extended))return@with
        layout(path,compact=true)
        button("End session"){rootSession=false;showSecuritySettings()}
        val roots=listOf("/system","/product","/vendor","/odm")+if(extended)listOf("/apex","/system_ext") else emptyList()
        button("System locations"){
            android.app.AlertDialog.Builder(activity).setItems(roots.toTypedArray()){_,i->showRoot(activity,roots[i])}.show()
        }
        val parent=path.substringBeforeLast('/')
        if(systemImagePath(parent,extended))button("Parent"){showRoot(activity,parent)}
        readForScreen({
            if(!availability.check(rootSession && unlocked){invoke(listOf("/system/bin/id","-u"))==listOf("0")})null
            else if(!rootSession || !unlocked)null
            else runCatching{invoke(listingArgs(path,extended),path)}.getOrNull()
        }){rows->
            if(rows==null){
                rootSession=false
                showSecuritySettings()
                error("Requires a rooted device. Access denied, timed out or directory unavailable.")
            }else lazyFiles(content,rows){name->
                text=name
                val child=path+"/"+name.removeSuffix("/")
                setOnClickListener{
                    if(name.endsWith("/") && systemImagePath(child,extended))showRoot(activity,child)
                    else toast("Read-only system listing")
                }
            }
        }
    }
}
