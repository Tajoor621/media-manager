package com.media.manager621

import com.media.manager621.core.files.AtomicFiles
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.provider.DocumentsContract
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.FragmentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import java.util.concurrent.Executor

import android.util.Log
import com.media.manager621.core.files.FileSafety
import com.media.manager621.core.files.SafFileRepository

internal fun MainActivity.manageInternal(file: java.io.File, parent: java.io.File) {
        val options = arrayOf("Details", "Rename", "Hide / unhide", "Copy to another folder", "Move to another folder", "Copy into this folder", "Create ZIP", "Extract ZIP", "Delete", "Rename with pattern")
        AlertDialog.Builder(this).setTitle(file.name).setItems(options) { _, which ->
            when (which) {
                0 -> showNativeDetails(file)
                1, 2 -> {
                    val targetName = if (which == 2) {
                        if (file.name.startsWith(".")) file.name.removePrefix(".") else ".${file.name}"
                    } else null
                    val action: (String) -> Unit = { name ->
                        val dest = java.io.File(parent, name)
                        fileJob {
                            checkpoint()
                            val ok = FileSafety.isSafeLeafName(name) && !dest.exists() && file.renameTo(dest)
                            runOnUiThread { if (ok) browseInternal(parent) else error("Rename denied or name already exists") }
                        }
                    }
                    if (targetName != null) action(targetName)
                    else textDialog("Rename", file.name, action)
                }
                3, 4 -> {
                    clipboard = file
                    cutClipboard = which == 4
                    toast("Navigate to a destination folder, then tap Paste.")
                    browseInternal(parent)
                }
                5 -> {
                    if (file.isDirectory) error("Use Copy to another folder for directory copies.")
                    else textDialog("Copy as", "Copy of ${file.name}") { name ->
                        fileJob { try {
                            val dest = java.io.File(parent, name)
                            require(FileSafety.isSafeLeafName(name) && !dest.exists())
                            AtomicFiles.copy(file,dest,tick=::checkpoint)
                            runOnUiThread { browseInternal(parent) }
                        } catch (e: Exception) { runOnUiThread { error("Copy failed: ${e.message}") } } }
                    }
                }
                6 -> createZip(file, parent)
                7 -> if (file.isFile && file.extension.equals("zip", true)) extractZip(file, parent) else error("Select a ZIP file to extract")
                8 -> confirmTrash(local=file)
                9 -> renamePreview(listOf(file))
            }
        }.show()
    }


internal fun nativeDetailsMessage(
    kind: String,
    path: String,
    size: String,
    modified: String,
    readable: Boolean,
    writable: Boolean,
): String = listOf(
    "Type: $kind",
    "Path: $path",
    "Size: $size",
    "Last modified: $modified",
    "Readable: $readable",
    "Writable: $writable",
).joinToString("\n")

internal fun MainActivity.showNativeDetails(file: java.io.File) {
        readForScreen({
        val kind = if (file.isDirectory) "Directory" else "File"
        val readable = file.canRead()
        val writable = file.canWrite()
        val modified = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(file.lastModified()))
        nativeDetailsMessage(kind, file.absolutePath, formatSize(file.length()), modified, readable, writable)
        }) { message ->
            AlertDialog.Builder(this).setTitle(file.name).setMessage(message).setPositiveButton("OK", null).show()
        }
    }


internal fun MainActivity.pasteInto(destination: java.io.File) {
        val source = clipboard ?: return

        val target = java.io.File(destination, source.name)
        AlertDialog.Builder(this).setTitle(if (cutClipboard) "Move here?" else "Copy here?")
            .setMessage("${source.name} → ${destination.absolutePath}")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ ->
                val move = cutClipboard
                fileJob {
                    try {
                        AtomicFiles.copy(source,target,move,::checkpoint)
                        runOnUiThread {
                            if (move && clipboard == source) clipboard = null
                            if (!isDestroyed) browseInternal(destination)
                        }
                    } catch (e: Exception) { runOnUiThread { if (!isDestroyed) error("Transfer failed: ${e.message}") } }
                }
            }.show()
    }


internal fun MainActivity.createZip(source: java.io.File, parent: java.io.File, sources:List<java.io.File> = listOf(source)) {
        val destination = java.io.File(parent, "${source.name}.zip")
        AlertDialog.Builder(this).setTitle("Create ZIP?")
            .setMessage("Compress ${sources.size} items in this folder. Large files may take time.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create") { _, _ ->
                fileJob {
                val zipFile = java.io.File(parent,".zip-" + java.util.UUID.randomUUID())
                try {
                    check(!destination.exists() && zipFile.createNewFile())
                    java.util.zip.ZipOutputStream(zipFile.outputStream().buffered()).use { zip ->
                        fun add(current: java.io.File, relative: String) {
                            checkpoint()
                            require(!java.nio.file.Files.isSymbolicLink(current.toPath()))
                            if (current.isDirectory) {
                                val children = current.listFiles() ?: throw java.io.IOException("Cannot list ${current.name}")
                                if (children.isEmpty()) {
                                    zip.putNextEntry(java.util.zip.ZipEntry("$relative/"))
                                    zip.closeEntry()
                                }
                                for (child in children) add(child, "$relative/${child.name}")
                            } else {
                                zip.putNextEntry(java.util.zip.ZipEntry(relative))
                                current.inputStream().use { input ->
                                    val chunk = ByteArray(65536)
                                    while (true) {
                                        checkpoint()
                                        val n = input.read(chunk)
                                        if (n < 0) break
                                        zip.write(chunk,0,n)
                                    }
                                }
                                zip.closeEntry()
                            }
                        }
                        sources.forEach { add(it,it.name) }
                    }
                    checkpoint()
                    java.nio.file.Files.move(zipFile.toPath(),destination.toPath())
                    runOnUiThread { browseInternal(parent) }
                } catch (e: Exception) {
                    zipFile.delete()
                    runOnUiThread { error("ZIP creation failed: ${e.message}") }
                }
                }
            }.show()
    }


internal fun MainActivity.extractZip(file: java.io.File, parent: java.io.File) {
        val destination = java.io.File(parent, file.nameWithoutExtension)
        AlertDialog.Builder(this).setTitle("Extract ZIP?")
            .setMessage("Extract to ${destination.name}/. Archive entries are checked against unsafe paths.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Extract") { _, _ ->
                fileJob {
                    val folder = java.io.File(parent,".extract-" + java.util.UUID.randomUUID())
                    try {
                        check(!destination.exists())
                        require(folder.mkdir()) { "Cannot create extraction folder" }
                        val root = folder.canonicalFile.toPath()
                        var count = 0
                        var total = 0L
                        java.util.zip.ZipInputStream(file.inputStream().buffered()).use { zip ->
                            while (true) {
                                val entry = zip.nextEntry ?: break
                                count++
                                checkZip(count,total,file.length())
                                val out = java.io.File(folder, entry.name)
                                require(out.canonicalFile.toPath().startsWith(root)) { "Unsafe archive entry" }
                                if (entry.isDirectory) require(out.isDirectory || out.mkdirs()) { "Cannot create directory" }
                                else {
                                    require(out.parentFile?.isDirectory == true || out.parentFile?.mkdirs() == true)
                                    out.outputStream().use { stream ->
                                        val buffer = ByteArray(32_768)
                                        while (true) {
                                            checkpoint()
                                            val n = zip.read(buffer)
                                            if (n < 0) break
                                            total += n
                                            checkZip(count,total,file.length())
                                            stream.write(buffer, 0, n)
                                        }
                                    }
                                }
                                zip.closeEntry()
                            }
                        }
                        checkpoint()
                        java.nio.file.Files.move(folder.toPath(),destination.toPath())
                        runOnUiThread { browseInternal(parent) }
                    } catch (e: Exception) {
                        folder.deleteRecursively()
                        runOnUiThread { error("ZIP extraction failed: ${e.message}") }
                    }
                }
            }.show()
    }


internal fun MainActivity.transferSafFile(
    source: DocumentFile, destination: DocumentFile, move: Boolean
) {
    readForScreen({
        require(!source.isDirectory || !move) { "Provider folders support copy only." }
        require(destination.canWrite()) { "Destination is read-only" }
        requireNotNull(source.name).also { FileSafety.requireSafeLeafName(it) }
    }) { name ->
    AlertDialog.Builder(this)
        .setTitle(if (move) "Move file?" else "Copy file?")
        .setMessage("Transfer \"$name\" to the selected folder? Existing files will never be overwritten.")
        .setNegativeButton("Cancel", null)
        .setPositiveButton("Transfer") { _, _ ->
            toast("Transferring file in background…")
            fileJob {

                try {
                    val repository = SafFileRepository(contentResolver)
                    if (source.isDirectory) repository.copyFolder(source,destination,name,::checkpoint)
                    else repository.copyFile(source.uri,destination,name,source.type ?: "application/octet-stream",::checkpoint)
                    checkpoint()
                    val removed = !move || repository.delete(source)
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed) {
                            toast(if (removed) "Transfer complete" else "Copy complete; original could not be deleted")
                            render()
                        }
                    }
                } catch (failure: Exception) {

                    Log.e("MM621", "SAF transfer failed", failure)
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed) error("Transfer failed: ${failure.message}")
                    }
                }
            }
        }.show()
    }
}

internal fun MainActivity.manage(file: DocumentFile) {
        selected = file
        val actions = mutableListOf("Rename", "Hide / unhide", "Delete")
        if (file.isDirectory) actions.add("Copy to another folder")
        if (file.isFile) { actions.add("Copy into current folder"); actions.add("Copy to another folder"); actions.add("Move to another folder"); actions.add("Add encrypted copy to Vault"); actions.add("Share file") }
        AlertDialog.Builder(this).setTitle(file.name).setItems(actions.toTypedArray()) { _, which ->
            when (actions[which]) {
                "Rename" -> textDialog("New name", file.name ?: "") { rename(file, it) }
                "Hide / unhide" -> {
                    val name = file.name ?: return@setItems
                    rename(file, if (name.startsWith(".")) name.removePrefix(".") else ".$name")
                }
                "Delete" -> confirmTrash(document=file)
                "Copy to another folder", "Move to another folder" -> {
                    pendingSafTransfer = file to (actions[which] == "Move to another folder")
                    transferPicker.launch(null)
                }
                "Copy into current folder" -> {
                    val folder = currentFolder
                    if (folder == null) { error("Choose a destination folder first"); return@setItems }
                    textDialog("Copy as", "Copy of ${file.name ?: "file"}") { newName ->
                        if (!FileSafety.isSafeLeafName(newName)) { error("Invalid file name"); return@textDialog }
                        toast("Copying file…")
                        fileJob {

                            try {
                                val repo = SafFileRepository(contentResolver)
                                repo.copyFile(file.uri,folder,newName,file.type ?: "application/octet-stream",::checkpoint)
                                runOnUiThread { if (!isFinishing && !isDestroyed) { toast("Copy complete"); render() } }
                            } catch (e: Exception) {

                                Log.e("MM621", "SAF copy failed", e)
                                runOnUiThread { if (!isFinishing && !isDestroyed) error("Copy failed: ${e.message}") }
                            }
                        }
                    }
                }
                "Add encrypted copy to Vault" -> {
                    importAuthenticated(file.uri)
                }
                "Share file" -> {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = file.type ?: "*/*"
                        putExtra(Intent.EXTRA_STREAM, file.uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(intent, "Share file"))
                }
            }
        }.show()
    }

internal fun MainActivity.rename(file: DocumentFile, name: String) {
        if (!FileSafety.isSafeLeafName(name)) { error("Invalid name"); return }
        fileJob {
            val ok = runCatching { SafFileRepository(contentResolver).rename(file, name) }.getOrDefault(false)
            runOnUiThread { if (ok) render() else error("Provider denied rename") }
        }
    }

internal fun MainActivity.textDialog(title: String, initial: String = "", onSave: (String) -> Unit) {
        val field = EditText(this).apply { setText(initial); setSingleLine() }
        AlertDialog.Builder(this).setTitle(title).setView(field)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ -> onSave(field.text.toString().trim()) }.show()
    }

internal fun MainActivity.openFile(file: DocumentFile) {
        previewBack = { render() }
        readForScreen({ Triple(file.name ?: "",file.type ?: "",file.length()) }) { (name,mime,length) ->
            openFile(file.uri,name,mime,length)
        }
    }


internal fun MainActivity.openFile(uri: Uri, name: String, mime: String, length: Long) {
        layout("Preview • $name")
        if(uri.scheme=="file")button("Share"){sendFiles(listOf(java.io.File(requireNotNull(uri.path))))}
        else if(uri.scheme=="content")button("Share"){
            val send=Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            runCatching { startActivity(Intent.createChooser(send,"Share")) }.onFailure { error("Sharing unavailable") }
        }
        if(uri.scheme=="file")button("Hex pages"){hex(java.io.File(requireNotNull(uri.path)))}
        button("← Back to files") { previewBack?.invoke() ?: openHome() }
        when {
            name.endsWith(".pdf",true) -> pdf(uri)
            mime.startsWith("image/") -> {
                val image = ImageView(this).apply { adjustViewBounds = true }
                content.addView(image, LinearLayout.LayoutParams(-1,-2))
                val target = resources.displayMetrics.let { maxOf(it.widthPixels,it.heightPixels).coerceIn(1,2048) }
                val work = listingExecutor.submit {
                    try {
                        val bitmap=decodePicture(uri,target)
                        runOnUiThread {if(image.isAttachedToWindow)image.setImageBitmap(bitmap)}
                        val nearby=if(uri.scheme=="file")neighbors(java.io.File(requireNotNull(uri.path))) else emptyMap()
                        runOnUiThread {zoom(image){d->nearby[d]?.let {previewNativeFile(it)}}}
                        nearby.values.forEach { f -> runCatching {checkpoint();decodePicture(Uri.fromFile(f),target)} }
                    } catch (_: OutOfMemoryError) {
                        runOnUiThread { if (image.isAttachedToWindow) error("Image too large to preview safely.") }
                    } catch (_: Exception) {
                        runOnUiThread { if (image.isAttachedToWindow) error("Cannot preview this image.") }
                    }
                }
                image.addOnAttachStateChangeListener(object : android.view.View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: android.view.View) {}
                    override fun onViewDetachedFromWindow(v: android.view.View) { work.cancel(true) }
                })
            }
            mime.startsWith("video/") -> { video(uri)
            }
            mime.startsWith("audio/") -> {
                val controls = mapOf("Play" to "play","Add to queue" to "queue","Pause / resume" to "pause",
                    "Previous" to "previous","Next" to "next","Cycle repeat · off / one / all" to "repeat",
                    "Toggle shuffle" to "shuffle","Stop" to "stop")
                controls.forEach { (label,command) ->
                    button(label) {
                        startService(Intent(this,AudioService::class.java).apply {
                            action="mm.audio.$command"
                            data=uri
                            putExtra("title",name)
                        })
                    }
                }
            }
            mime.startsWith("text/") || name.endsWith(".txt", true) ||
                name.endsWith(".md", true) || name.endsWith(".json", true) -> {
                val generation = listingGeneration
                listingExecutor.execute {
                    try {
                    require(length <= 2_000_000) { "Text editor supports files up to 2 MB" }
                    val body = requireNotNull(contentResolver.openInputStream(uri)).use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(16384)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            require(output.size()+n <= 2_000_000) { "Text editor supports files up to 2 MB" }
                            output.write(buffer,0,n)
                        }
                        output.toString("UTF-8")
                    }
                    runOnUiThread {
                    if (generation != listingGeneration || isDestroyed) return@runOnUiThread
                    val editor = EditText(this).apply {
                        setText(body)
                        minLines = 10
                        setTextColor(0xffeeeeee.toInt())
                    }
                    content.addView(editor)
                    if(uri.scheme!="file"){ editor.keyListener=null; note("Read only · Open a local copy to edit safely.") } else
                    button("Save changes to original file") {
                        AlertDialog.Builder(this).setTitle("Overwrite original?")
                            .setMessage("This will replace the contents of the selected file.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Overwrite") { _, _ ->
                                val bytes = editor.text.toString().toByteArray()
                                fileJob { try {
                                    require(uri.scheme == "file") { "Provider cannot guarantee atomic replacement. Edit a local copy instead." }
                                    val target = java.io.File(requireNotNull(uri.path))
                                    require(hasAllFilesAccess() && containingVolume(target,storageLocations().mapNotNull { it.directory }) != null)
                                    AtomicFiles.save(target) { it.write(bytes); checkpoint() }
                                    runOnUiThread { toast("Saved") }
                                } catch (e: Exception) { runOnUiThread { error("Save failed: ${e.message}") } } }
                            }.show()
                    }
                    }
                    } catch (e: Exception) { runOnUiThread { if (!isDestroyed) error("Text preview failed: ${e.message}") } }
                }
            }
            else -> note("This format does not have a native in-app viewer yet. No external app is launched automatically.")
        }
    }

