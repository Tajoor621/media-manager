package com.media.manager621

import java.io.File

internal fun MainActivity.archiveScreen(source:File, prefix:String="", selected:MutableSet<String> = mutableSetOf(), limits:Limits=Limits(), cached:List<String>?=null, password:CharArray?=null) {
    if (!unlocked) return
    val scoped=isScopedArchive(source)
    if (!scoped && !hasAllFilesAccess()) return
    layout(source.name+" / "+prefix,compact=true)
    button("Share"){sendFiles(listOf(source))}
    if(source.extension.equals("apk",true))button("Open in system package installer"){sendFiles(listOf(source),true)}
    button("Back") {
        if(prefix.isEmpty()){
            if(scoped)listingExecutor.execute{source.parentFile?.deleteRecursively()}
            previewBack?.invoke() ?: showVolumes()
        }
        else archiveScreen(source,prefix.trimEnd('/').substringBeforeLast('/',"").let { if(it.isEmpty())"" else "$it/" },selected,limits,cached)
    }
    button("Unlock encrypted listing"){passwordOnce {archiveScreen(source,prefix,selected,limits,null,it)}}
    button("Safety limits · ${limits.count} entries · ${limits.bytes/1048576} MiB · ${limits.ratio}×"){
        textDialog("Entries, MiB, ratio · raising limits risks exhaustion","${limits.count},${limits.bytes/1048576},${limits.ratio}"){line->
            val next=runCatching{
                val (n,m,r)=line.split(",").map{it.trim().toInt()}
                Limits(n,m*1048576L,r)
            }.getOrNull()
            if(next==null)error("Invalid safety limits") else archiveScreen(source,prefix,selected,next)
        }
    }
    readForScreen({
        try{cached ?: archiveFiles(source,password,limits){files->files.map {it.name}}}
        finally{password?.fill('\u0000')}
    }) { names ->
        fun extract(keys:Set<String>) {
            val parent=source.parentFile ?: return
            if(scoped){
                archiveDestination={dest->
                    android.app.AlertDialog.Builder(this).setTitle("Extract to approved folder?")
                        .setMessage("Existing output folders are never overwritten.")
                        .setNegativeButton("Cancel",null)
                        .setNeutralButton("Password"){_,_->passwordOnce{exportArchive(source,dest,keys,limits,it)}}
                        .setPositiveButton("Extract"){_,_->exportArchive(source,dest,keys,limits,null)}.show()
                }
                archivePicker.launch(null)
            }else extractOptions(source,parent,keys,limits) { browseInternal(parent) }
        }
        button("Extract all") {extract(emptySet())}
        button("Extract selected · ${selected.size}") { if(selected.isNotEmpty())extract(selected.toSet()) }
        val children=names.filter {it.startsWith(prefix)}.map {
            val relative=it.removePrefix(prefix)
            if('/' in relative)relative.substringBefore('/')+"/" else relative
        }.distinct().sorted()
        lazyFiles(content,children){ name ->
            val key=prefix+name
            text=(if(key in selected)"✓ " else "")+name
            setOnClickListener {
                if(name.endsWith("/")) archiveScreen(source,key,selected,limits,names)
                else {
                    if(!selected.add(key))selected.remove(key)
                    archiveScreen(source,prefix,selected,limits,names)
                }
            }
        }
    }
}

private fun MainActivity.passwordOnce(use:(CharArray)->Unit){
    val field=android.widget.EditText(this).apply {
        inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        isSaveEnabled=false
        importantForAutofill=android.view.View.IMPORTANT_FOR_AUTOFILL_NO
    }
    android.app.AlertDialog.Builder(this).setTitle("Password for this operation only").setView(field)
        .setNegativeButton("Cancel",null).setPositiveButton("Continue"){_,_->
            val chars=CharArray(field.length()){field.text[it]}
            field.text.clear()
            use(chars)
        }.show()
}

internal fun MainActivity.extractOptions(source:File,parent:File,keys:Set<String>,limits:Limits,done:()->Unit){
    val encrypted=android.widget.CheckBox(this).apply{text="Prompt for password"}
    android.app.AlertDialog.Builder(this).setTitle("If the output folder exists").setView(encrypted)
        .setItems(arrayOf("Skip","Use new name","Replace folder · keep old in local trash")){_,i->
            val choice=listOf(Conflict.SKIP,Conflict.RENAME,Conflict.REPLACE)[i]
            fun launch(password:CharArray?){
                changeFile({
                    try{unpack(source,parent,keys,::checkpoint,password,limits,choice)}
                    finally{password?.fill('\u0000')}
                },done)
            }
            if(encrypted.isChecked)passwordOnce{launch(it)} else launch(null)
        }.show()
}
