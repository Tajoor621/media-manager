package com.media.manager621
import java.io.File
import android.app.AlertDialog
import android.widget.*
import org.json.JSONArray

internal fun MainActivity.favorites(folder:File,open:(File)->Unit){
    val prefs=getSharedPreferences("pins",0)
    val saved=JSONArray(prefs.getString("order","[]")!!)
    val list=MutableList(saved.length()){File(saved.getString(it))}
    val volumes=storageLocations()
    readForScreen({
        val roots=volumes.mapNotNull{it.directory}
        list.groupBy{containingVolume(it,roots)}
    }){groups->
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        val dialog=AlertDialog.Builder(this).setTitle("Favorites")
            .setView(ScrollView(this).apply{addView(body)}).setNegativeButton("Close",null).create()
        fun save(){
            prefs.edit().putString("order",JSONArray(list.map{it.path}).toString()).apply()
            dialog.dismiss()
            favorites(folder,open)
        }
        body.addView(Button(this).apply{
            text=if(folder in list)"Unpin current" else "Pin current"
            setOnClickListener{if(!list.remove(folder))list.add(folder);save()}
        })
        for((root,items) in groups){
            val label=volumes.firstOrNull{root!=null && it.directory==root}
            body.addView(TextView(this).apply{text=label?.let{"${it.label} · ${it.uuid ?: root?.path}"} ?: "Unavailable"})
            items.forEachIndexed {i,item->
                body.addView(Button(this).apply{
                    text=item.path;isAllCaps=false
                    setOnClickListener {
                        AlertDialog.Builder(this@favorites).setTitle(item.name)
                            .setItems(arrayOf("Open","Move up","Move down","Remove")){_,which->
                                when(which){
                                    0->{
                                        dialog.dismiss()
                                        if(root==null || !hasAllFilesAccess() || !item.exists() || containingVolume(item,listOf(root))==null)error("Storage unavailable")
                                        else if(item.isDirectory)open(item) else previewNativeFile(item)
                                    }
                                    1,2->{
                                        val neighbor=items.getOrNull(i+if(which==1)-1 else 1)
                                        if(neighbor!=null){java.util.Collections.swap(list,list.indexOf(item),list.indexOf(neighbor));save()}
                                    }
                                    3->{list.remove(item);save()}
                                }
                            }.show()
                    }
                })
            }
        }
        dialog.show()
        dialog.window?.apply{setGravity(android.view.Gravity.START);setLayout(resources.displayMetrics.widthPixels*4/5,-1)}
    }
}
