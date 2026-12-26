package com.media.manager621

import android.app.AlertDialog
import com.media.manager621.core.files.AtomicFiles
import java.io.File
import java.nio.file.Files

internal fun MainActivity.batch(files:List<File>,folder:File) {
    if(files.isEmpty()){toast("Select files first");return}
    val days=retention()
    AlertDialog.Builder(this).setTitle("${files.size} selected")
        .setItems(arrayOf("Copy","Move","Trash","Share files","Rename","Compress","Favorite","Single item tools")){_,i->
            when(i){
                0,1->{transfer=files to (i==1);browseInternal(folder);toast("Open the destination and tap Paste selection")}
                2->readForScreen({files.map {treeSummary(it,::checkpoint)}}){summary->
                    AlertDialog.Builder(this).setTitle(if(days==0)"Delete permanently?" else "Move to trash?")
                        .setMessage("${summary.sumOf{it.first}} items · ${formatSize(summary.sumOf{it.second})}")
                        .setNegativeButton("Cancel",null)
                        .setPositiveButton(if(days==0)"Delete permanently" else "Trash"){_,_->changeFile({
                            files.forEach{f->
                                checkpoint()
                                discard(f,days)
                            }
                        }){browseInternal(folder)}}.show()
                }
                3->sendFiles(files)
                4->renamePreview(files)
                5->createZip(files.first(),folder,files)
                6->{
                    val prefs=getSharedPreferences("pins",0)
                    val old=org.json.JSONArray(prefs.getString("order","[]")!!)
                    val paths=List(old.length()){old.getString(it)}+files.map{it.path}
                    prefs.edit().putString("order",org.json.JSONArray(paths.distinct()).toString()).apply()
                    toast("Favorites updated")
                }
                7->if(files.size==1)manageInternal(files.single(),folder) else toast("Select one item")
            }
        }.show()
}
internal fun MainActivity.pasteSelection(folder:File) {
    val (files,move)=transfer ?: return
    AlertDialog.Builder(this).setTitle(if(move)"Move selection?" else "Copy selection?")
        .setMessage("${files.size} items → ${folder.path}").setNegativeButton("Cancel",null)
        .setPositiveButton("Continue"){_,_->
            transfer=null
            changeFile({
                files.forEach {f -> AtomicFiles.copy(f,folder.resolve(f.name),move,::checkpoint)}
            }){browseInternal(folder)}
        }.show()
}
