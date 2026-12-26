package com.media.manager621
import java.io.File

internal fun MainActivity.gitScreen(folder:File, branch:String?=null, stack:List<String> = emptyList()) {
    if(!unlocked || !hasAllFilesAccess()) return
    layout("Git snapshot · ${branch ?: "branches"}",compact=true)
    button("Working folder") { browseInternal(folder) }
    note("Read only · loose Git objects only. No checkout or hooks.")
    if(branch==null)readForScreen({GitSnapshot(folder).branches()}) { names ->
        names.forEach { name -> button(name) { gitScreen(folder,name) } }
    } else {
        button("Back") { if(stack.isEmpty())gitScreen(folder) else gitScreen(folder,branch,stack.dropLast(1)) }
        readForScreen({
            val git=GitSnapshot(folder)
            git.tree(stack.lastOrNull() ?: git.root(branch))
        }) { entries ->
            lazyFiles(content,entries) { entry ->
                text=(if(entry.folder)"▸ " else "")+entry.name
                setOnClickListener {
                    if(entry.folder)gitScreen(folder,branch,stack+entry.id)
                    else readForScreen({String(GitSnapshot(folder).read(entry.id,"blob")).take(32000)}) {
                        android.app.AlertDialog.Builder(this@gitScreen).setTitle(entry.name).setMessage(it).show()
                    }
                }
            }
        }
    }
}
