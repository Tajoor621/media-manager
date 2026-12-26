package com.media.manager621

/** Existing owner-authorized su only. No shell input, writes, private data or cross-profile paths. */
internal class RootBrowserImpl : RootBrowser {
    override fun showRoot(activity: MainActivity,path:String): Unit = with(activity) {
        if (!rootSession || !unlocked || !systemImagePath(path)) return@with
        layout(path, compact=true)
        button("End root session") { rootSession=false; showSecuritySettings() }
        val parent = path.substringBeforeLast('/')
        if (systemImagePath(parent)) button("Parent") { showRoot(activity,parent) }
        readForScreen({
            runCatching {
                val command = "test \"\$(/system/bin/id -u)\" = 0 && test \"\$(/system/bin/readlink -f '$path')\" = '$path' && /system/bin/ls -1Ap '$path'"
                val process = ProcessBuilder("su","-c",command).redirectErrorStream(true).start()
                try {
                    val rows = process.inputStream.bufferedReader().use { it.readLines() }
                    check(process.waitFor()==0)
                    rows
                } finally { process.destroy() }
            }.getOrNull()
        }) { rows ->
            if (rows == null) {
                rootSession=false
                showSecuritySettings()
                error("Requires a rooted device.")
            } else lazyFiles(content,rows) { name ->
                text=name
                val child = path+"/"+name.removeSuffix("/")
                setOnClickListener {
                    if (name.endsWith("/") && systemImagePath(child)) showRoot(activity,child)
                    else toast("Read-only system listing")
                }
            }
        }
    }
}
