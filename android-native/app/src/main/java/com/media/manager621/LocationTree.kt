package com.media.manager621

import android.widget.*
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.nio.file.Files

internal fun volumeKey(primary:Boolean,uuid:String?,fallback:String)=
    when {primary->"primary"; !uuid.isNullOrBlank()->uuid.lowercase(); else->"mount:$fallback"}
internal fun activeGrant(id:String,grants:Set<String>)=id in grants
internal fun pageChildren(dir:File,start:Int,hidden:Boolean,tick:()->Unit):List<File> =
    Files.newDirectoryStream(dir.toPath()).use { stream ->
        stream.asSequence().onEach {tick()}.filter {
            !Files.isSymbolicLink(it) && (hidden || !it.fileName.toString().startsWith("."))
        }.drop(start).take(65).map {it.toFile()}.toList()
    }

internal fun MainActivity.locationsTree(){
    layout("Locations",compact=true)
    storageRefresh={showVolumes()}
    button("Back"){showMediaHome()}
    note("Android 11+ may block a drive root, Download, Android/data and Android/obb in the picker. Select a permitted subfolder. App sandboxes and other profiles remain private.")
    note("For SD and USB drives, finish all jobs, use Eject in Android Settings and wait for the safe-to-remove message. Use raw reads only for unmounted drives.")
    button("Add folder or cloud provider"){folderPicker.launch(null)}
    val generation=listingGeneration
    fun branch(parent:LinearLayout,title:String,build:(LinearLayout)->Unit){
        val label=Button(this).apply{isAllCaps=false;text="▸ $title"}
        parent.addView(label)
        var child:LinearLayout?=null
        label.setOnClickListener {
            val old=child
            if(old!=null){
                parent.removeView(old);child=null;label.text="▸ $title"
            }else{
                val next=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(12,0,0,0)}
                child=next
                parent.addView(next,parent.indexOfChild(label)+1)
                label.text="▾ $title"
                build(next)
            }
        }
    }
    fun action(box:LinearLayout,title:String,run:()->Unit){
        box.addView(Button(this).apply{isAllCaps=false;text=title;setOnClickListener{run()}})
    }
    fun local(box:LinearLayout,dir:File,start:Int){
        if(start==0){
            action(box,"Open · ${dir.path}"){browseInternal(dir)}
            action(box,"Disk map"){spaceScreen(dir)}
        }
        val loading=TextView(this).apply{text="Loading…"}
        box.addView(loading)
        val job=listingExecutor.submit {
            val result=runCatching {pageChildren(dir,start,showHidden,::checkpoint)}
            runOnUiThread {
                if(generation!=listingGeneration || !box.isAttachedToWindow)return@runOnUiThread
                box.removeView(loading)
                result.onSuccess { entries ->
                    if(entries.isEmpty())box.addView(TextView(this).apply{text="Empty folder"})
                    entries.take(64).forEach {file->
                        if(file.isDirectory)branch(box,file.name){local(it,file,0)}
                        else if(file.extension.lowercase() in archiveTypes)branch(box,file.name){archive->
                            action(archive,"Open archive"){previewNativeFile(file)}
                            readForScreen({archiveFiles(file){items->items.map{it.name}}}){names->
                                lazyFiles(archive,names){name->text=name;setOnClickListener{previewNativeFile(file)}}
                            }
                        }else action(box,file.name){previewNativeFile(file)}
                    }
                    if(entries.size>64)branch(box,"More…"){local(it,dir,start+64)}
                }.onFailure {action(box,"Unavailable · refresh"){showVolumes()}}
            }
        }
        box.addOnAttachStateChangeListener(object:android.view.View.OnAttachStateChangeListener{
            override fun onViewAttachedToWindow(v:android.view.View){}
            override fun onViewDetachedFromWindow(v:android.view.View){job.cancel(true)}
        })
    }
    val tree=content
    storageLocations().forEach {volume->
        val dir=volume.directory
        val key=volumeKey(volume.primary,volume.uuid,dir?.path ?: volume.mountId)
        branch(tree,"${volume.label} · $key"){box->
            if(dir!=null && hasAllFilesAccess()){
                readForScreen({dir.usableSpace}){bytes->box.addView(TextView(this).apply{text="${formatSize(bytes)} free"})}
                local(box,dir,0)
            }
            action(box,"Select folder on drive"){
                folderPicker.launch((if(volume.primary)"primary" else volume.uuid)?.let {
                    DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","$it:")
                })
            }
        }
    }
    branch(tree,"Approved folders and cloud grants"){box->
        contentResolver.persistedUriPermissions.filter{it.isReadPermission && DocumentsContract.isTreeUri(it.uri)}.forEach {g->
            val uri=g.uri
            action(box,"${uri.authority} · ${DocumentsContract.getTreeDocumentId(uri)}"){
                readForScreen({
                    val grants=contentResolver.persistedUriPermissions.filter{it.isReadPermission}.map{it.uri.toString()}.toSet()
                    if(activeGrant(uri.toString(),grants))DocumentFile.fromTreeUri(this,uri)?.takeIf{it.canRead()} else null
                }){folder->if(folder==null)error("Access expired. Choose the folder again.") else {currentFolder=folder;render()}}
            }
        }
        action(box,"Choose another folder"){folderPicker.launch(null)}
    }
    branch(tree,"USB devices"){box->content=box;try{usbDevices()}finally{content=tree}}
    if(BuildConfig.FLAVOR in listOf("full","play"))branch(tree,"Network and cloud"){box->
        content=box
        try{(Class.forName("com.media.manager621.RemoteScreen").getDeclaredConstructor().newInstance() as OnlineStorage).locations(this)}
        finally{content=tree}
    }
    if(BuildConfig.FLAVOR=="full" && BuildConfig.DEBUG)branch(tree,"Root · restricted"){box->action(box,"Review consent"){showSecuritySettings()}}
    button("Refresh drives and grants"){showVolumes()}
}
