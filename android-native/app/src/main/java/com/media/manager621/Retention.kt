package com.media.manager621

import android.app.AlertDialog
import java.io.File
import java.nio.file.Files
import com.media.manager621.core.files.AtomicFiles

internal fun expiredTrash(time:Long,days:Int,now:Long)=days>0 && time>0 && now-time>=days*86400000L
private fun eraseTree(file:File){
    checkpoint()
    require(!Files.isSymbolicLink(file.toPath()))
    if(file.isDirectory)requireNotNull(file.listFiles()).forEach(::eraseTree)
    Files.delete(file.toPath())
}
internal fun MainActivity.retention()=getSharedPreferences("trash-settings",0).getInt("days",30)
internal fun MainActivity.discard(file:File,days:Int) {
    if(days==0){eraseTree(file);return}
    val time=System.currentTimeMillis()
    val target=file.resolveSibling(".mm-trash-$time-${file.name}")
    Files.move(file.toPath(),target.toPath())
    getSharedPreferences("discarded",0).edit().putLong(target.path,time).apply()
}
internal fun MainActivity.trashScreen(folder:File) {
    val days=retention()
    layout("Local trash")
    button("Back"){browseInternal(folder)}
    button("Retention · "+when(days){0->"Trash disabled";-1->"Keep until emptied";else->"$days days"}){
        AlertDialog.Builder(this).setTitle("Local trash retention").setItems(arrayOf("7 days","30 days","90 days","Keep until emptied","Disable trash · permanent deletion")){_,i->
            getSharedPreferences("trash-settings",0).edit().putInt("days",listOf(7,30,90,-1,0)[i]).apply()
            trashScreen(folder)
        }.show()
    }
    note("Only tracked local items on mounted drives are listed. Review expired items before permanent removal. Provider trash stays in its original folder.")
    val prefs=getSharedPreferences("discarded",0)
    val roots=storageLocations().mapNotNull{it.directory}
    val volume=containingVolume(folder,roots) ?: return
    note("Current volume · ${volume.path}")
    readForScreen({ prefs.all.mapNotNull { (path,stamp)->
        val f=File(path)
        if(f.name.startsWith(".mm-trash-$stamp-") && f.canonicalFile==f && containingVolume(f,roots)==volume && f.exists()) f to (stamp as Long) else null
    } }) { items ->
        fun purge(list:List<File>){
            if(list.isEmpty()){toast("No items");return}
            AlertDialog.Builder(this).setTitle("Permanently delete ${list.size} items?")
                .setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->changeFile({
                    list.forEach {f->
                        require(f.canonicalFile==f && prefs.contains(f.path))
                        eraseTree(f)
                        prefs.edit().remove(f.path).apply()
                    }
                }){trashScreen(folder)}}.show()
        }
        val due=items.filter{expiredTrash(it.second,days,System.currentTimeMillis())}.map{it.first}
        button("Clear expired · ${due.size}"){purge(due)}
        button("Empty trash · ${items.size}"){purge(items.map{it.first})}
        items.forEach { (file,time)->
            val name=file.name.removePrefix(".mm-trash-$time-")
            button("$name · ${file.parent}") {
                AlertDialog.Builder(this).setTitle("Restore $name").setItems(arrayOf("Original folder","Here · $folder")){_,i->
                    changeFile({
                        require(remoteLeaf(name) && file.canonicalFile==file)
                        if(i==0)Files.move(file.toPath(),file.resolveSibling(name).toPath())
                        else AtomicFiles.copy(file,folder.resolve(name),true,::checkpoint)
                        prefs.edit().remove(file.path).apply()
                    }){trashScreen(folder)}
                }.show()
            }
        }
    }
}
