package com.media.manager621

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

internal fun MainActivity.hasAllFilesAccess(): Boolean =
        BuildConfig.ALLOW_ALL_FILES && Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()


internal fun MainActivity.render() {
        if (!unlocked) { unlock(); return }
        val folder = currentFolder ?: return showMediaHome()
        layout("Approved folder", compact = true)
        storageRefresh = { render() }
        button("← Storage & media") { showMediaHome() }
        button("Switch storage") { showVolumes() }
        note("Current folder: ${folder.name ?: "Selected storage"}")
        if (folder.parentFile != null) button("⬆ Parent folder") {
            currentFolder = folder.parentFile
            render()
        }
        button("Create folder here") { textDialog("New folder name") { name ->
            changeFile({ SafFileRepository(contentResolver).createDirectory(folder, name) }) { render() }
        } }
        button("Create empty file here") { textDialog("New file name") { name ->
            changeFile({ SafFileRepository(contentResolver).createFile(folder, "application/octet-stream", name) }) { render() }
        } }
        val generation = listingGeneration
        note("Loading selected folder…")
        listingExecutor.execute {
            val children = try {
                SafFileRepository(contentResolver).children(folder).map { Triple(it,it.name ?: "Unnamed",it.isDirectory) }
            } catch (e: Exception) {
                Log.e("MM621", "SAF folder listing failed", e)
                runOnUiThread { if (listingGeneration == generation && !isFinishing) error("Cannot list folder: ${e.message}") }
                emptyList()
            }
            Log.d("MM621", "SAF listing: ${children.size} items")
            runOnUiThread {
                if (listingGeneration != generation || isFinishing || isDestroyed) return@runOnUiThread
                note("${children.size} items. Tap a file to open; long-press to manage.")
                lazyFiles(content,children) { (item,name,directory) ->
                text = (if (directory) "📁 " else "📄 ") + name
                textSize = 17f
                setTextColor(0xfff1e8d8.toInt())
                setPadding(14, 17, 14, 17)
                setOnClickListener {
                    if (name.startsWith(".mm-trash-")) restoreTrash(name) { original ->
                        check(folder.findFile(original) == null && item.renameTo(original))
                        runOnUiThread { render() }
                    } else if (directory) { currentFolder = item; render() }
                    else openFile(item)
                }
                setOnLongClickListener { manage(item); true }
                }
            }
        }
    }


internal fun MainActivity.formatSize(bytes: Long): String = when {
        bytes >= 1_073_741_824 -> "%.1f GB".format(bytes.toDouble() / 1_073_741_824)
        bytes >= 1_048_576 -> "%.1f MB".format(bytes.toDouble() / 1_048_576)
        else -> "$bytes B"
    }


internal fun MainActivity.browseInternal(directory: java.io.File) {
        if (!unlocked) { unlock(); return }
        if (!hasAllFilesAccess()) { showMediaHome(); return }
        val folder = runCatching { directory.canonicalFile }.getOrNull()
        val root = folder?.let { containingVolume(it, storageLocations().mapNotNull { v -> v.directory }) }
        if (folder == null || root == null || !folder.isDirectory || !folder.canRead()) {
            showMediaHome()
            toast("Storage unavailable. Reconnect the drive or choose an approved folder.")
            return
        }
        layout("Shared storage", compact = true)
        storageRefresh = { browseInternal(folder) }
        storageRows(root)
        note(folder.path)
        if (folder != root) button("↑ Parent folder") { browseInternal(folder.parentFile ?: root) }
        button("Media library & storage access") { showMediaHome() }
        toolbar(folder)
        if(transfer!=null)button("Paste selection"){pasteSelection(folder)}
        val chosen=linkedSetOf<java.io.File>()
        var selecting=false
        val toggle=Button(this).apply{text="Select"}
        content.addView(toggle)
        button("Trash · Restore and retention"){trashScreen(folder)}
        val entriesView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val loading = TextView(this).apply {
            text = "Loading folder…"
            setTextColor(0xfff1e8d8.toInt())
        }
        entriesView.addView(loading)
        val tools = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val filesView = content
        button("Folder tools · Search, sort, paste & create") {
            tools.visibility = if (tools.visibility == View.GONE) View.VISIBLE else View.GONE
        }
        content.addView(tools)
        content.addView(entriesView)
        content = tools
        if(BuildConfig.FLAVOR=="full") (Class.forName("com.media.manager621.HostSetup").getDeclaredConstructor().newInstance() as PhoneHost).offer(this,folder)
        button("Installed apps (launchable)") { showInstalledApps() }
        button("Private Vault") { showVault() }
        button("Security & app lock") { showSecuritySettings() }
        if (pin.lockEnabled) button("Lock now") { unlocked = false; unlock() }
        button("USB OTG, SD cards & providers") { showVolumes() }
        if (currentFolder != null) button("Browse approved folder") { render() }
        button("Compare file contents here") {
            val current = listingGeneration
            listingExecutor.execute {
                try {
                    val matches = contentMatches(requireNotNull(folder.listFiles()).toList())
                    val bytes = matches.sumOf { it.first().length() * (it.size - 1) }
                    runOnUiThread {
                        if (current != listingGeneration || isDestroyed) return@runOnUiThread
                        layout("Matching files")
                        note("Reclaimable: ${formatSize(bytes)}")
                        button("Back") { browseInternal(folder) }
                        matches.forEachIndexed { index, files ->
                            note("Group ${index+1}")
                            files.forEach { f -> button("Trash · ${f.name}") { confirmTrash(local=f) } }
                        }
                    }
                } catch (_: Exception) { runOnUiThread { toast("Comparison stopped") } }
            }
        }
        button("Storage usage · Map and large files") { spaceScreen(folder) }
        button("Git snapshots · Open repository here") { gitScreen(folder) }
        button("Search in this folder") { textDialog("Filter names (current folder)", query) { query = it; browseInternal(folder) } }
        if (query.isNotBlank()) button("Clear search: $query") { query = ""; browseInternal(folder) }
        button(if (sortBySize) "Sort: size ↓" else "Sort: name A–Z") { sortBySize = !sortBySize; browseInternal(folder) }
        button(if (showHidden) "Hide dotfiles" else "Show dotfiles") { showHidden = !showHidden; browseInternal(folder) }
        if (clipboard != null) button("Paste ${if (cutClipboard) "move" else "copy"}: ${clipboard?.name}") { pasteInto(folder) }
        if (clipboard != null) button("Clear copy/move selection") { clipboard = null; browseInternal(folder) }

        button("Create new folder") { textDialog("Folder name") { name ->
            val target = java.io.File(folder, name)
            changeFile({ FileSafety.requireSafeLeafName(name); check(target.mkdir()) }) { browseInternal(folder) }
        } }
        val generation = listingGeneration
        val filter = query
        val hidden = showHidden
        val sizeSort = sortBySize
        button("Refresh folder") { browseInternal(folder) }
        content = filesView
        listingExecutor.execute {
            val children = try {
                val entries = ArrayList<DiskRow>()
                diskPages(folder, hidden, filter) { page ->
                    if (generation != listingGeneration || isDestroyed) return@execute
                    entries.addAll(page)
                }
                if (sizeSort) entries.sortedWith(compareByDescending<DiskRow> { it.directory }.thenByDescending { it.size })
                else entries.sortedWith(compareByDescending<DiskRow> { it.directory }.thenBy { it.file.name.lowercase() })
            } catch (e: Exception) {
                Log.e("MM621", "Internal storage listing failed", e)
                runOnUiThread { if (listingGeneration == generation && !isFinishing) error("Storage access failed: ${e.message}") }
                emptyList()
            }
            Log.d("MM621", "Internal storage listing: ${children.size} entries")
            runOnUiThread {
                if (listingGeneration != generation || isFinishing || isDestroyed) return@runOnUiThread
                loading.text = "${children.size} items · Hold an item for actions"
                val actions=LinearLayout(this)
                entriesView.addView(actions)
                val count=Button(this)
                fun updateSelection(){
                    toggle.text=if(selecting)"Exit selection" else "Select"
                    count.text="Actions · ${chosen.size}"
                    actions.visibility=if(selecting)View.VISIBLE else View.GONE
                    (entriesView.getChildAt(entriesView.childCount-1) as? androidx.recyclerview.widget.RecyclerView)?.adapter?.notifyDataSetChanged()
                }
                toggle.setOnClickListener {selecting=!selecting;chosen.clear();updateSelection()}
                actions.addView(Button(this).apply{text="All";setOnClickListener {chosen.addAll(children.map{it.file});updateSelection()}})
                actions.addView(count)
                count.setOnClickListener { batch(chosen.toList(),folder) }
                updateSelection()
                lazyFiles(entriesView,children) { row ->
                val item = row.file
                thumbnail(this,row)
                text = (if(item in chosen)"✓ " else "") + (if (row.directory) "📁 " else "📄 ") + item.name +
                    (if (!row.directory) " · ${formatSize(row.size)}" else "")
                textSize = 17f
                setTextColor(0xfff1e8d8.toInt())
                setPadding(14, 17, 14, 17)
                setOnClickListener {
                    if(selecting){if(!chosen.add(item))chosen.remove(item);updateSelection()} else if (item.name.startsWith(".mm-trash-")) restoreTrash(item.name) { original ->
                        java.nio.file.Files.move(item.toPath(),java.io.File(folder,original).toPath())
                        runOnUiThread { browseInternal(folder) }
                    } else if (row.directory) browseInternal(item) else previewNativeFile(item)
                }
                setOnLongClickListener { selecting=true;chosen.add(item);updateSelection();true }
                }
            }
        }
    }


internal fun MainActivity.previewNativeFile(file: java.io.File) {
        // FileProvider creates a temporary content URI for our own viewer.
        val uri = Uri.fromFile(file) // In-process preview; FileProvider is restricted to app-owned share directories.
        val mime = android.webkit.MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
        previewBack = { browseInternal(file.parentFile ?: Environment.getExternalStorageDirectory()) }
        if (file.extension.lowercase() in listOf("zip","7z","apk")) return archiveScreen(file)
        if (file.extension.lowercase() in listOf("sqlite","sqlite3","db")) return databaseScreen(file)
        readForScreen({ file.length() }) { openFile(uri, file.name, mime, it) }
    }


internal fun MainActivity.showVolumes() {
    if (!unlocked) { unlock(); return }
    layout("Storage locations", compact = true)
    note("Device · Internal storage and mounted drives")
    storageRefresh = { showVolumes() }
    storageRows()
    button("← Storage & media") { showMediaHome() }
    note("Attach a USB drive or insert an SD card, then select a folder in the Android picker. Some drives are read-only.")
    usbDevices()
    button("Choose a folder or installed storage provider") { folderPicker.launch(null) }
    button("Refresh connected drives") { showVolumes() }
    if(BuildConfig.FLAVOR in listOf("full","play")) (Class.forName("com.media.manager621.RemoteScreen").getDeclaredConstructor().newInstance() as OnlineStorage).locations(this)
    for (grant in contentResolver.persistedUriPermissions) {
        if (!grant.isReadPermission || !DocumentsContract.isTreeUri(grant.uri)) continue
        val tree = DocumentFile.fromTreeUri(this, grant.uri) ?: continue
        button("Provider · ${grant.uri.authority} · ${DocumentsContract.getTreeDocumentId(grant.uri)}") {
            if (runCatching { tree.canRead() }.getOrDefault(false)) {
                currentFolder = tree
                render()
            } else error("Folder unavailable. Reconnect the drive or select the folder again.")
        }
    }
}

internal fun MainActivity.showInstalledApps(filter: String = "") {
        if (!unlocked) { unlock(); return }
        layout("Installed apps • launchable")
        button("← Internal storage") { openHome() }
        note("Shows launchable apps visible to Android's package manager. Hidden, system-only and non-launchable packages may not appear. App-private data is not accessible.")
        button("Search apps") { textDialog("App or package name", filter) { showInstalledApps(it.trim()) } }
        if (filter.isNotBlank()) button("Clear search") { showInstalledApps() }
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val pm = packageManager
        val apps = pm.queryIntentActivities(intent, 0)
            .distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName.contains(filter, true) || it.loadLabel(pm).toString().contains(filter, true) }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }
        note("${apps.size} visible apps")
        for (app in apps) {
            val pkg = app.activityInfo.packageName
            val label = app.loadLabel(pm).toString()
            button("$label · $pkg") {
                val info = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull()
                val version = info?.versionName ?: "unknown"
                val installed = info?.let { java.text.DateFormat.getDateInstance().format(java.util.Date(it.firstInstallTime)) }
                val base = java.io.File(app.activityInfo.applicationInfo.sourceDir)
                readForScreen({ base.length() }) { size ->
                AlertDialog.Builder(this).setTitle(label)
                    .setMessage("Package: $pkg\nVersion: $version\nBase APK: ${formatSize(size)}\nInstalled: ${installed ?: "unknown"}\nManage permissions, storage and uninstall in App info.")
                    .setNegativeButton("Share base APK") { _, _ -> sendFiles(listOf(base)) }
                    .setNeutralButton("Launch") { _, _ ->
                        val launch = pm.getLaunchIntentForPackage(pkg)
                        if (launch == null) error("App unavailable")
                        else runCatching { startActivity(launch) }.onFailure { error("Could not launch app") }
                    }
                    .setPositiveButton("App info") { _, _ ->
                        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:$pkg")))
                    }.show()
                }
            }
        }
    }


internal fun MainActivity.requestAllFilesAccess() {
        if (!BuildConfig.ALLOW_ALL_FILES || Build.VERSION.SDK_INT < 30) {
            error("All-files access is unavailable in this edition or Android version.")
            return
        }
        if (Environment.isExternalStorageManager()) {
            browseInternal(Environment.getExternalStorageDirectory())
            return
        }
        awaitingAllFilesPermission = true
        Log.d("MM621", "Requesting Android All files access in system Settings")
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName")))
        } catch (_: Exception) {
            try { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
            catch (e: Exception) { awaitingAllFilesPermission = false; error("Cannot open storage settings: ${e.message}") }
        }
    }

