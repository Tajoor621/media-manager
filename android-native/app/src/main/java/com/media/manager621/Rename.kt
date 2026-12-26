package com.media.manager621
import java.io.File
import java.nio.file.Files
import android.widget.*
import androidx.core.widget.doAfterTextChanged

internal fun newName(name:String,dir:Boolean,i:Int,pattern:String,find:String="",replace:String=""):String {
    val dot=if(dir)-1 else name.lastIndexOf('.')
    val stem=if(dot>0)name.take(dot) else name
    val base=Regex("[{](name|n)[}]").replace(pattern){
        if(it.value=="{n}") (i+1).toString().padStart(3,'0')
        else if(find.isEmpty())stem else Regex(find).replace(stem,replace)
    }.trim()
    val result=base+name.drop(stem.length)
    require(base.isNotEmpty() && remoteLeaf(result) && result.length<=255){"Invalid name"}
    return result
}

internal fun renameAll(plan:Map<File,File>){
    val done=mutableListOf<Pair<File,File>>()
    try {
        for((from,to) in plan)if(from!=to){
            checkpoint()
            require(from.parentFile==to.parentFile && !Files.isSymbolicLink(from.toPath()) && !to.exists())
            Files.move(from.toPath(),to.toPath())
            done.add(from to to)
        }
    } catch(e:Exception){
        done.asReversed().forEach { (a,b)->runCatching { Files.move(b.toPath(),a.toPath()) } }
        throw e
    }
}

internal fun MainActivity.renamePreview(files:List<File>){
    val parent=files.first().parentFile!!
    layout("Rename · ${files.size} items")
    button("Cancel"){browseInternal(parent)}
    fun field(label:String)=EditText(this).apply { hint=label;content.addView(this) }
    val pattern=field("Pattern").apply{setText("{name}-{n}")}
    val find=field("Find in stem · regular expression")
    val replace=field("Replace with")
    val preview=TextView(this)
    var plan=emptyMap<File,File>()
    button("Apply rename"){
        val changes=plan
        if(changes.isEmpty())error("Check preview first")
        else changeFile({renameAll(changes)}){
            layout("Renamed")
            button("Undo"){changeFile({renameAll(changes.entries.associate {it.value to it.key})}){browseInternal(parent)}}
            button("Done"){browseInternal(parent)}
        }
    }
    content.addView(preview)
    var version=0
    fun update(){
        plan=emptyMap()
        val id=++version
        val args=listOf(pattern,find,replace).map{it.text.toString()}
        readForScreen({ runCatching {
            val used=requireNotNull(parent.listFiles()).toHashSet().apply{removeAll(files.toSet())}.map{it.name.lowercase()}.toMutableSet()
            files.mapIndexed {i,f->
                val name=newName(f.name,f.isDirectory,i,args[0],args[1],args[2])
                require(used.add(name.lowercase())){"Conflict · $name"}
                val dest=parent.resolve(name)
                require(dest==f || !dest.exists()){"Target occupied · $name"}
                f to dest
            }.toMap()
        } }) {result ->
            if(id==version)preview.text=result.fold({changes->
                plan=changes
                changes.entries.joinToString("\n"){"${it.key.name} → ${it.value.name}"}
            },{it.message ?: "Invalid pattern"})
        }
    }
    listOf(pattern,find,replace).forEach {it.doAfterTextChanged {update()}}
    update()
}
