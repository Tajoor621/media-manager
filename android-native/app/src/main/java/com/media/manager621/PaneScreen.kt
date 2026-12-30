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
    val automatic = resources.configuration.let { it.orientation == Configuration.ORIENTATION_LANDSCAPE || it.screenWidthDp >= 600 }
    val wide=automatic || prefs.getBoolean("split",false)
    layout("Transfer files",compact=true)
    storageRefresh = { showPanes(panes,active) }
    button("Exit · Open current folder") { browseInternal(panes[active].folder) }
    queueView()
    if(!automatic)button(if(wide)"One pane" else "Side by side"){prefs.edit().putBoolean("split",!wide).apply();showPanes(panes,active)}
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
        val crumbs=LinearLayout(this)
        column.addView(HorizontalScrollView(this).apply{addView(crumbs)})
        fun chip(label:String,action:()->Unit){
            crumbs.addView(Button(this).apply{isAllCaps=false;text=label;setOnClickListener{action()}})
        }
        chip("Path…"){
            textDialog("Absolute path inside mounted storage",folder.path){value->
                readForScreen({
                    val target=File(value)
                    require(target.isAbsolute && target.canonicalFile==target && containingVolume(target,roots)!=null && target.isDirectory && target.canRead()){"Choose a readable folder on a mounted volume"}
                    target
                }){open(it)}
            }
        }
        generateSequence(folder){if(it==root)null else it.parentFile}.toList().asReversed().forEach {dir->
            chip(dir.name+" ›"){open(dir)}
        }
        chip("Forward"){pane.forward();refresh()}
        chip("Usage"){spaceScreen(folder)}
        chip("Trash"){trashScreen(folder)}
        readForScreen({folder.usableSpace}){bytes->chip(formatSize(bytes)+" free"){spaceScreen(folder)}}
        val nav = LinearLayout(this)
        column.addView(nav)
        nav.addView(Button(this).apply { text="Back"; setOnClickListener { pane.back(); refresh() } })
        nav.addView(Button(this).apply { text="Up"; isEnabled=folder!=root; setOnClickListener { folder.parentFile?.let { open(it) } } })
        column.addView(Button(this).apply { text="Favorites"; setOnClickListener { favorites(folder){open(it)} } })
        val archive=pane.archive
        if(archive!=null){
            archiveColumn(column,pane,archive,other){refresh()}
            return@forEachIndexed
        }
        column.addView(Button(this).apply {text=if(pane.hidden)"Hide dotfiles" else "Show dotfiles";setOnClickListener{pane.hidden=!pane.hidden;refresh()}})
        chip(if(pane.selecting)"End selection" else "Select"){
            pane.selecting=!pane.selecting
            if(!pane.selecting)pane.marked.clear()
            refresh()
        }
        fun transfer(items:List<File>,move:Boolean){
            if(items.isEmpty())return
            val verb=if(move)"Move" else "Copy"
            AlertDialog.Builder(this).setTitle("$verb ${items.size} items?").setMessage(other.path)
                .setNegativeButton("Cancel",null).setPositiveButton(verb){_,_->
                    changeFile({
                        require(hasAllFilesAccess() && other.canonicalFile==other)
                        val sources=items.filter{f->generateSequence(f.parentFile){it.parentFile}.none{it in items}}
                        val total=sources.sumOf{f->
                            require(f.canonicalFile==f && containingVolume(f,roots)!=null)
                            treeSummary(f,::checkpoint).second
                        }
                        require(total<=other.usableSpace){"Insufficient space on destination"}
                        sources.forEach{AtomicFiles.copy(it,other.resolve(it.name),move,::checkpoint)}
                    }){pane.marked.removeAll(items.toSet());refresh()}
                }.show()
        }
        if(pane.marked.isNotEmpty()){
            chip("Copy ${pane.marked.size} →"){transfer(pane.marked.toList(),false)}
            chip("Move ${pane.marked.size} →"){transfer(pane.marked.toList(),true)}
            chip("Actions"){
                if(pane.marked.all{it.parentFile==folder})batch(pane.marked.toList(),folder)
                else toast("Use Copy or Move for items in several folders")
            }
        }
        val expanded = pane.expanded.toSet()
        val generation=listingGeneration
        readForScreen({
            val rows = mutableListOf<TreeLine>()
            fun visit(dir: File,depth:Int) {
                val files = mutableListOf<DiskRow>()
                diskPages(dir,pane.hidden,"") { if(generation!=listingGeneration)throw java.io.InterruptedIOException();files.addAll(it) }
                for (row in files.sortedWith(compareByDescending<DiskRow> { it.directory }.thenBy { it.file.name.lowercase() })) {
                    rows.add(TreeLine(row,depth))
                    if (row.directory && row.file in expanded) visit(row.file,depth+1)
                }
            }
            visit(folder,0)
            rows
        }) { rows ->
            chip("Select current folder"){pane.selecting=true;pane.marked.addAll(rows.filter{it.depth==0}.map{it.row.file});refresh()}
            lazyFiles(column,rows) { (row,depth) ->
                val file = row.file
                text = (if(file in pane.marked)"✓ " else "")+"  ".repeat(depth) + (if (!row.directory) "" else if (file in expanded) "▾ " else "▸ ") + file.name
                setOnClickListener {
                    if(pane.selecting && !row.directory){
                        if(!pane.marked.add(file))pane.marked.remove(file)
                        refresh()
                    }else if (row.directory) {
                        if (!pane.expanded.add(file)) pane.expanded.remove(file)
                        refresh()
                    } else {
                        if(file.extension.lowercase() in archiveTypes){
                            pane.archive=file;pane.selected.clear();pane.prefix="";refresh();return@setOnClickListener
                        }
                        previewNativeFile(file)
                        previewBack = { refresh() }
                    }
                }
                setOnLongClickListener {
                    AlertDialog.Builder(this@showPanes).setTitle(file.name)
                        .setItems(arrayOf("Open","Copy to ${other.path}","Move to ${other.path}","Toggle selection","Disk map")) { _,which ->
                            when(which){
                                0->if(row.directory)open(file)else previewNativeFile(file)
                                1,2->transfer(listOf(file),which==2)
                                3->{pane.selecting=true;if(!pane.marked.add(file))pane.marked.remove(file);refresh()}
                                4->spaceScreen(if(row.directory)file else folder)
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
                extractOptions(file,destination,keys,Limits(),refresh)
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
