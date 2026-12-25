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
        layout("Media Manager 621 • File Explorer")
        button("← Media library") { showMediaHome() }
        button("USB OTG, SD cards & providers") { showVolumes() }
        if (!hasAllFilesAccess()) {
            note("File explorer setup • The media library is the default home. Use the SAF picker to select a folder, or optionally enable All files access. Automatic internal explorer launch is available in Security & app lock settings.")
            if (BuildConfig.ALLOW_ALL_FILES && Build.VERSION.SDK_INT >= 30) {
                button("1. Enable internal storage access") { requestAllFilesAccess() }
                note("In Android Settings, enable \"Allow access to manage all files\" for Media Manager 621, then return to the app. Android may use slightly different wording.")
            } else {
                note("Use the system folder picker. This edition does not require broad storage access.")
            }
            button("2. Choose a folder instead") { folderPicker.launch(null) }
            button("Open previously approved folder") {
                val saved = getSharedPreferences("mm621-folders", android.content.Context.MODE_PRIVATE).getString("last", null)
                if (saved == null) error("No approved folder is saved yet.")
                else {
                    currentFolder = DocumentFile.fromTreeUri(this, Uri.parse(saved))
                    render()
                }
            }
            button("Private Vault") { showVault() }
            button("Installed apps") { showInstalledApps() }
            button("Security & app lock") { showSecuritySettings() }
            val granted = currentFolder
            if (granted == null) {
                note("No folder is currently connected. Choose an option above to display files.")
                return
            }
        }
        note("File explorer and encrypted vault. Android controls storage approval; restricted system folders remain protected.")
        button("Choose / connect device folder") { folderPicker.launch(null) }
        button("Open previously granted folder") {
            val saved = getSharedPreferences("mm621-folders", android.content.Context.MODE_PRIVATE).getString("last", null)
            if (saved == null) error("No previously selected folder")
            else {
                currentFolder = DocumentFile.fromTreeUri(this, Uri.parse(saved))
                render()
            }
        }
        if (BuildConfig.ALLOW_ALL_FILES && Build.VERSION.SDK_INT >= 30)
            button("Optional: Grant broad storage access (Android Settings)") { requestAllFilesAccess() }
        if (hasAllFilesAccess()) {
            button("Browse internal storage (native)") { browseInternal(Environment.getExternalStorageDirectory()) }
        }
        button("Installed apps (launchable)") { showInstalledApps() }
        button("Security & app lock") { showSecuritySettings() }
        button("Private Vault") { showVault() }
        if (pin.lockEnabled) button("Lock now") { unlocked = false; unlock() }
        val folder = currentFolder
        if (folder == null) {
            note("Choose a folder to browse. File access is limited to what Android allows.")
            return
        }
        note("Current folder: ${folder.name ?: "Selected storage"}")
        if (folder.parentFile != null) button("⬆ Parent folder") {
            currentFolder = folder.parentFile
            render()
        }
        button("Create folder here") { textDialog("New folder name") { name ->
            try {
                SafFileRepository(contentResolver).createDirectory(folder, name)
                render()
            } catch (e: Exception) { error(e.message ?: "Cannot create folder") }
        } }
        button("Create empty file here") { textDialog("New file name") { name ->
            try {
                SafFileRepository(contentResolver).createFile(folder, "application/octet-stream", name)
                render()
            } catch (e: Exception) { error(e.message ?: "Cannot create file") }
        } }
        val generation = listingGeneration
        note("Loading selected folder…")
        listingExecutor.execute {
            val children = try {
                SafFileRepository(contentResolver).children(folder)
            } catch (e: Exception) {
                Log.e("MM621", "SAF folder listing failed", e)
                runOnUiThread { if (listingGeneration == generation && !isFinishing) error("Cannot list folder: ${e.message}") }
                emptyList()
            }
            Log.d("MM621", "SAF listing: ${children.size} items")
            runOnUiThread {
                if (listingGeneration != generation || isFinishing || isDestroyed) return@runOnUiThread
                note("${children.size} items. Tap a file to open; long-press to manage.")
        for (item in children.take(1500)) {
            val name = item.name ?: "(unnamed)"
            val entry = TextView(this).apply {
                text = (if (item.isDirectory) "📁 " else "📄 ") + name
                textSize = 17f
                setTextColor(0xfff1e8d8.toInt())
                setPadding(14, 17, 14, 17)
                setOnClickListener {
                    if (item.isDirectory) { currentFolder = item; render() }
                    else openFile(item)
                }
                setOnLongClickListener { manage(item); true }
            }
            content.addView(entry)
        }
        if (children.size > 1500) note("Only the first 1,500 entries are displayed. Browse smaller folders to continue.")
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
        val root = Environment.getExternalStorageDirectory().canonicalFile
        val folder = directory.canonicalFile
        if (folder != root && !folder.toPath().startsWith(root.toPath())) {
            error("Cannot browse outside approved storage"); return
        }
        if (!hasAllFilesAccess()) { render(); return }
        layout("Internal storage • ${folder.name}")
        val stat = android.os.StatFs(root.path)
        val capacity = stat.totalBytes
        val available = stat.availableBytes
        note("Internal shared storage · ${formatSize(capacity - available)} used of ${formatSize(capacity)} · ${formatSize(available)} free")
        button("Installed apps (launchable)") { showInstalledApps() }
        button("Private Vault") { showVault() }
        button("Security & app lock") { showSecuritySettings() }
        if (pin.lockEnabled) button("Lock now") { unlocked = false; unlock() }
        button("USB OTG, SD cards & providers") { showVolumes() }
        button("Browse approved folder") { render() }
        button("Search in this folder") { textDialog("Filter names (current folder)", query) { query = it; browseInternal(folder) } }
        if (query.isNotBlank()) button("Clear search: $query") { query = ""; browseInternal(folder) }
        button(if (sortBySize) "Sort: size ↓" else "Sort: name A–Z") { sortBySize = !sortBySize; browseInternal(folder) }
        button(if (showHidden) "Hide dotfiles" else "Show dotfiles") { showHidden = !showHidden; browseInternal(folder) }
        if (clipboard != null) button("Paste ${if (cutClipboard) "move" else "copy"}: ${clipboard?.name}") { pasteInto(folder) }
        if (clipboard != null) button("Clear copy/move selection") { clipboard = null; browseInternal(folder) }
        if (folder != root) button("⬆ Parent") { browseInternal(folder.parentFile ?: root) }
        button("Create new folder") { textDialog("Folder name") { name ->
            val target = java.io.File(folder, name)
            if (name.isNotBlank() && !name.contains('/') && target.mkdir()) browseInternal(folder)
            else error("Cannot create folder")
        } }
        val generation = listingGeneration
        val filter = query
        val hidden = showHidden
        val sizeSort = sortBySize
        note("Loading internal storage…")
        listingExecutor.execute {
            val children = try {
                val entries = folder.listFiles()?.asSequence()?.filter { (hidden || !it.name.startsWith(".")) && it.name.contains(filter, ignoreCase = true) }?.toList() ?: emptyList()
                if (sizeSort) entries.sortedWith(compareByDescending<java.io.File> { it.isDirectory }.thenByDescending { it.length() })
                else entries.sortedWith(compareByDescending<java.io.File> { it.isDirectory }.thenBy { it.name.lowercase() })
            } catch (e: Exception) {
                Log.e("MM621", "Internal storage listing failed", e)
                runOnUiThread { if (listingGeneration == generation && !isFinishing) error("Storage access failed: ${e.message}") }
                emptyList()
            }
            Log.d("MM621", "Internal storage listing: ${children.size} entries")
            runOnUiThread {
                if (listingGeneration != generation || isFinishing || isDestroyed) return@runOnUiThread
                note("${children.size} entries · Android still restricts protected system folders.")
        for (item in children.take(1500)) {
            val row = TextView(this).apply {
                text = (if (item.isDirectory) "📁 " else "📄 ") + item.name +
                    (if (item.isFile) " · ${formatSize(item.length())}" else "")
                textSize = 17f
                setTextColor(0xfff1e8d8.toInt())
                setPadding(14, 17, 14, 17)
                setOnClickListener {
                    if (item.isDirectory) browseInternal(item) else previewNativeFile(item)
                }
                setOnLongClickListener { manageInternal(item, folder); true }
            }
            content.addView(row)
        }
        if (children.size > 1500) note("Showing first 1,500 entries.")
            }
        }
        button("Refresh folder") { browseInternal(folder) }
    }


internal fun MainActivity.previewNativeFile(file: java.io.File) {
        // FileProvider creates a temporary content URI for our own viewer.
        val uri = Uri.fromFile(file) // In-process preview; FileProvider is restricted to app-owned share directories.
        val mime = android.webkit.MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
        previewBack = { browseInternal(file.parentFile ?: Environment.getExternalStorageDirectory()) }
        openFile(uri, file.name, mime, file.length())
    }


internal fun MainActivity.showVolumes() {
    if (!unlocked) { unlock(); return }
    layout("Storage locations")
    button("← File explorer") { render() }
    note("Attach a USB drive or insert an SD card, then select a folder in the Android picker. Some drives are read-only.")
    button("Choose a folder or installed storage provider") { folderPicker.launch(null) }
    button("Refresh connected drives") { showVolumes() }
    val manager = getSystemService(android.os.storage.StorageManager::class.java)
    val drives = manager?.storageVolumes.orEmpty().filter {
        it.isRemovable && (it.state == Environment.MEDIA_MOUNTED ||
            it.state == Environment.MEDIA_MOUNTED_READ_ONLY)
    }
    if (drives.isEmpty()) note("No mounted removable volumes detected.")
    for (drive in drives) {
        val label = drive.getDescription(this)
        val access = if (drive.state == Environment.MEDIA_MOUNTED_READ_ONLY) "read only" else "mounted"
        button("$label · $access") {
            val initial = drive.uuid?.let {
                DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "$it:")
            }
            folderPicker.launch(initial)
        }
    }
    for (grant in contentResolver.persistedUriPermissions) {
        if (!grant.isReadPermission || !DocumentsContract.isTreeUri(grant.uri)) continue
        val tree = DocumentFile.fromTreeUri(this, grant.uri) ?: continue
        button("Approved · ${DocumentsContract.getTreeDocumentId(grant.uri)}") {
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
                AlertDialog.Builder(this).setTitle(label)
                    .setMessage("Package: $pkg\nVersion: $version\nInstalled: ${installed ?: "unknown"}\nManage permissions, storage and uninstall in App info.")
                    .setNegativeButton("Cancel", null)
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

