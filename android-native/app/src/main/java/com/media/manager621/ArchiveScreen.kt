package com.media.manager621

import java.io.File

internal fun MainActivity.archiveScreen(source:File, prefix:String="", selected:MutableSet<String> = mutableSetOf()) {
    if (!unlocked || !hasAllFilesAccess()) return
    layout(source.name+" / "+prefix,compact=true)
    button("Share"){sendFiles(listOf(source))}
    if(source.extension.equals("apk",true))button("Open in system package installer"){sendFiles(listOf(source),true)}
    button("Back") {
        if(prefix.isEmpty())previewBack?.invoke()
        else archiveScreen(source,prefix.trimEnd('/').substringBeforeLast('/',"").let { if(it.isEmpty())"" else "$it/" },selected)
    }
    readForScreen({ archiveFiles(source){files->files.map {it.name}} }) { names ->
        fun extract(keys:Set<String>) {
            val parent=source.parentFile ?: return
            changeFile({ unpack(source,parent,keys,::checkpoint) }) { browseInternal(parent) }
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
                if(name.endsWith("/")) archiveScreen(source,key,selected)
                else {
                    if(!selected.add(key))selected.remove(key)
                    archiveScreen(source,prefix,selected)
                }
            }
        }
    }
}
