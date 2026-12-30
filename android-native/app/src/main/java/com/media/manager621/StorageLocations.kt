package com.media.manager621

import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import java.io.File

internal data class StorageLocation(
    val label: String,
    val directory: File?,
    val uuid: String?,
    val primary: Boolean,
    val readOnly: Boolean, val mountId:String=""
)

internal fun MainActivity.storageLocations(): List<StorageLocation> {
    val manager = getSystemService(StorageManager::class.java)
    val mounted = manager?.storageVolumes.orEmpty().filter {
        it.state == Environment.MEDIA_MOUNTED || it.state == Environment.MEDIA_MOUNTED_READ_ONLY
    }
    val locations = mounted.sortedByDescending { it.isPrimary }.mapIndexed { index,volume ->
        val dir = when {
            Build.VERSION.SDK_INT >= 30 -> volume.directory
            volume.isPrimary -> Environment.getExternalStorageDirectory()
            else -> null
        }
        StorageLocation(
            if (volume.isPrimary) "Internal shared storage" else volume.getDescription(this),
            dir, volume.uuid, volume.isPrimary, volume.state == Environment.MEDIA_MOUNTED_READ_ONLY,index.toString()
        )
    }.toMutableList()
    return locations
}
