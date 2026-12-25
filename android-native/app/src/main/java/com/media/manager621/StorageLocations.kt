package com.media.manager621

import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.io.File

internal data class StorageLocation(
    val label: String,
    val directory: File?,
    val uuid: String?,
    val primary: Boolean,
    val readOnly: Boolean
)

internal fun MainActivity.storageLocations(): List<StorageLocation> {
    val manager = getSystemService(StorageManager::class.java)
    val mounted = manager?.storageVolumes.orEmpty().filter {
        it.state == Environment.MEDIA_MOUNTED || it.state == Environment.MEDIA_MOUNTED_READ_ONLY
    }
    val locations = mounted.sortedByDescending { it.isPrimary }.map { volume ->
        val dir = when {
            Build.VERSION.SDK_INT >= 30 -> volume.directory
            volume.isPrimary -> Environment.getExternalStorageDirectory()
            else -> null
        }
        StorageLocation(
            if (volume.isPrimary) "Internal shared storage" else volume.getDescription(this),
            dir, volume.uuid, volume.isPrimary, volume.state == Environment.MEDIA_MOUNTED_READ_ONLY
        )
    }.toMutableList()
    // Some OEMs expose a second emulated storage tree outside StorageManager.
    val extra = File("/storage/emulated/95")
    if (hasAllFilesAccess() && locations.none { it.directory == extra } &&
        extra.isDirectory && extra.canRead() && extra.canExecute() &&
        runCatching { extra.canonicalFile == extra }.getOrDefault(false)) {
        locations.add(StorageLocation("Shared storage · 95", extra, null, false, !extra.canWrite()))
    }
    return locations
}

internal fun MainActivity.openLocation(volume: StorageLocation) {
    if (!unlocked) { unlock(); return }
    query = ""
    val dir = volume.directory
    when {
        dir != null && hasAllFilesAccess() && dir.canRead() -> browseInternal(dir)
        volume.primary && BuildConfig.ALLOW_ALL_FILES && Build.VERSION.SDK_INT >= 30 &&
            !hasAllFilesAccess() -> requestAllFilesAccess()
        else -> folderPicker.launch(volume.uuid?.let {
            DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "$it:")
        })
    }
}

internal fun MainActivity.storageRows(active: File? = null) {
    for (volume in storageLocations()) {
        val dir = volume.directory
        val selected = active != null && active == dir
        val direct = dir != null && hasAllFilesAccess() && dir.canRead()
        val action = when {
            direct -> dir!!.path
            volume.primary && BuildConfig.ALLOW_ALL_FILES && Build.VERSION.SDK_INT >= 30 &&
                !hasAllFilesAccess() -> "Allow all files access"
            else -> "Choose a folder"
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 16, 20, 16)
            setBackgroundColor(if (selected) 0xff383123.toInt() else 0xff202025.toInt())
            setOnClickListener { openLocation(volume) }
            isFocusable = true
        }
        val title = TextView(this).apply {
            text = (if (selected) "▾ " else "▸ ") + volume.label +
                if (volume.readOnly) " · Read only" else ""
            textSize = 17f
            setTextColor(0xffe5c582.toInt())
        }
        row.addView(title)
        val details = TextView(this).apply {
            text = action
            setTextColor(0xffe0e0e0.toInt())
        }
        row.addView(details)
        content.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 5 })
        if (dir != null) {
            val generation = listingGeneration
            listingExecutor.execute {
                val total = dir.totalSpace
                val free = dir.usableSpace
                if (total <= 0) return@execute
                runOnUiThread {
                    if (generation != listingGeneration || isDestroyed || isFinishing) return@runOnUiThread
                    details.text = "$action\n${formatSize(free)} free of ${formatSize(total)}"
                    row.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                        max = 100
                        progress = ((total - free) * 100.0 / total).toInt().coerceIn(0, 100)
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    })
                }
            }
        }
    }
}
