package com.media.manager621

import android.widget.*
import android.app.AlertDialog
import android.content.res.Configuration
import com.media.manager621.core.files.AtomicFiles
import java.io.File

internal fun MainActivity.openPanes(start: File) {
    val prefs = getSharedPreferences("pane-folders",0)
    val roots = storageLocations().mapNotNull { it.directory }
    val panes = List(2) { i ->
        val saved = File(prefs.getString("path$i",null) ?: start.path)
        PaneState(if (containingVolume(saved,roots)!=null && saved.isDirectory) saved else start)
    }
    showPanes(panes,0)
}

private data class TreeLine(val row: DiskRow,val depth: Int)
private fun MainActivity.showPanes(panes: List<PaneState>, active: Int) {
    if (!unlocked || !hasAllFilesAccess()) { showMediaHome(); return }
    val roots = storageLocations().mapNotNull { it.directory }
    if (panes.any { containingVolume(it.folder,roots)==null || !it.folder.isDirectory }) {
        showMediaHome()
        return
    }
    val prefs = getSharedPreferences("pane-folders",0)
    panes.forEachIndexed { i,p -> prefs.edit().putString("path$i",p.folder.path).apply() }
    val wide = resources.configuration.let { it.orientation == Configuration.ORIENTATION_LANDSCAPE || it.screenWidthDp >= 600 }
    layout("Transfer files",compact=true)
    storageRefresh = { showPanes(panes,active) }
    button("Exit · Open current folder") { browseInternal(panes[active].folder) }
    if (!wide) button("Switch to ${panes[1-active].folder.path}") { showPanes(panes,1-active) }
    note("Tap a folder name to expand it. Hold any item for actions.")
    val host = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
    content.addView(host)
    panes.forEachIndexed { index,pane ->
        if (!wide && index != active) return@forEachIndexed
        val column = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        host.addView(column,LinearLayout.LayoutParams(0,-2,1f))
        val folder = pane.folder
        val other = panes[1-index].folder
        val root = containingVolume(folder,roots) ?: return@forEachIndexed
        fun refresh() = showPanes(panes,index)
        fun open(file: File) { pane.open(file); refresh() }
        column.addView(Button(this).apply {
            isAllCaps=false
            text=folder.path
            setOnClickListener {
                AlertDialog.Builder(this@showPanes).setTitle("Storage")
                    .setItems(roots.map { it.path }.toTypedArray()) { _,i -> open(roots[i]) }.show()
            }
        })
        val nav = LinearLayout(this)
        column.addView(nav)
        nav.addView(Button(this).apply { text="Back"; setOnClickListener { if(pane.archive!=null) { if(pane.prefix.isEmpty())pane.archive=null else pane.prefix=pane.prefix.dropLast(1).substringBeforeLast('/',"").let { if(it.isEmpty())"" else "$it/" } } else pane.back(); refresh() } })
        nav.addView(Button(this).apply { text="Up"; isEnabled=folder!=root; setOnClickListener { folder.parentFile?.let { open(it) } } })
        column.addView(Button(this).apply { text="Favorites"; setOnClickListener { favorites(folder){open(it)} } })
        val archive=pane.archive
        if(archive!=null){
            archiveColumn(column,pane,archive,other){refresh()}
            return@forEachIndexed
        }
        val expanded = pane.expanded.toSet()
        readForScreen({
            val rows = mutableListOf<TreeLine>()
            fun visit(dir: File,depth:Int) {
                val files = mutableListOf<DiskRow>()
                diskPages(dir,true,"") { files.addAll(it) }
                for (row in files.sortedWith(compareByDescending<DiskRow> { it.directory }.thenBy { it.file.name.lowercase() })) {
                    rows.add(TreeLine(row,depth))
                    if (row.directory && row.file in expanded) visit(row.file,depth+1)
                }
            }
            visit(folder,0)
            rows
        }) { rows ->
            lazyFiles(column,rows) { (row,depth) ->
                val file = row.file
                text = "  ".repeat(depth) + (if (!row.directory) "" else if (file in expanded) "▾ " else "▸ ") + file.name
                setOnClickListener {
                    if (row.directory) {
                        if (!pane.expanded.add(file)) pane.expanded.remove(file)
                        refresh()
                    } else {
                        if(file.extension.lowercase() in listOf("zip","apk","7z")){
                            pane.archive=file;pane.selected.clear();pane.prefix="";refresh();return@setOnClickListener
                        }
                        previewNativeFile(file)
                        previewBack = { refresh() }
                    }
                }
                setOnLongClickListener {
                    AlertDialog.Builder(this@showPanes).setTitle(file.name)
                        .setItems(arrayOf("Open","Copy to ${other.path}","Move to ${other.path}")) { _,which ->
                            if (which == 0) {
                                if (row.directory) open(file) else performClick()
                            } else {
                                AlertDialog.Builder(this@showPanes).setTitle(if(which==1)"Copy?" else "Move?")
                                    .setMessage("${file.path} → ${other.path}")
                                    .setNegativeButton("Cancel",null)
                                    .setPositiveButton("Continue") { _,_ ->
                                        changeFile({ AtomicFiles.copy(file,other.resolve(file.name),which==2,::checkpoint) }) { refresh() }
                                    }.show()
                            }
                        }.show()
                    true
                }
            }
        }
    }
}

private fun MainActivity.archiveColumn(column:LinearLayout,pane:PaneState,file:File,destination:File,refresh:()->Unit){
    val prefix=pane.prefix
    column.addView(TextView(this).apply{text="${file.name} / $prefix"})
    readForScreen({archiveFiles(file){items->items.map{it.name}}}){names->
        column.addView(Button(this).apply {
            text="Extract "+(if(pane.selected.isEmpty())"all" else pane.selected.size.toString())+" → $destination"
            setOnClickListener {
                val keys=pane.selected.toSet()
                changeFile({unpack(file,destination,keys,::checkpoint)},refresh)
            }
        })
        val rows=names.filter {it.startsWith(prefix)}.map {
            val leaf=it.removePrefix(prefix)
            if('/' in leaf)leaf.substringBefore('/')+"/" else leaf
        }.distinct().sorted()
        lazyFiles(column,rows){ name ->
            val key=prefix+name
            text=(if(key in pane.selected)"✓ " else "")+name
            setOnClickListener {
                if(name.endsWith("/"))pane.prefix=key
                else if(!pane.selected.add(key))pane.selected.remove(key)
                refresh()
            }
        }
    }
}
