package com.media.manager621
import java.io.File
import android.app.AlertDialog
import org.json.JSONArray

internal fun MainActivity.favorites(folder:File,open:(File)->Unit) {
    val prefs=getSharedPreferences("pins",0)
    val saved=JSONArray(prefs.getString("order","[]")!!)
    val list=MutableList(saved.length()){ File(saved.getString(it)) }
    fun save(){prefs.edit().putString("order",JSONArray(list.map {it.path}).toString()).apply()}
    AlertDialog.Builder(this).setTitle("Favorites")
        .setPositiveButton(if(folder in list)"Unpin current" else "Pin current"){_,_->
            if(!list.remove(folder))list.add(folder)
            save()
        }.setItems(list.map {it.path}.toTypedArray()){_,i->
            val item=list[i]
            AlertDialog.Builder(this).setTitle(item.name).setItems(arrayOf("Open","Move up","Remove")){_,action->
                when(action){
                    0 -> if(!hasAllFilesAccess() || containingVolume(item,storageLocations().mapNotNull { it.directory })==null || !item.exists()) error("Storage unavailable") else if(item.isDirectory)open(item) else previewNativeFile(item)
                    1 -> {list.removeAt(i);list.add(maxOf(0,i-1),item);save();favorites(folder,open)}
                    2 -> {list.removeAt(i);save()}
                }
            }.show()
        }.show()
}
