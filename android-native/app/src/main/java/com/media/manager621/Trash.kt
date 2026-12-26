package com.media.manager621

import android.app.AlertDialog
import java.io.File
import androidx.documentfile.provider.DocumentFile

internal fun treeSummary(root: File, tick: () -> Unit): Pair<Int,Long> {
    var count = 0
    var bytes = 0L
    fun visit(item: File) {
        tick()
        require(!java.nio.file.Files.isSymbolicLink(item.toPath()))
        count++
        if (item.isDirectory) requireNotNull(item.listFiles()).forEach(::visit)
        else bytes += item.length()
    }
    visit(root)
    return count to bytes
}

internal fun MainActivity.confirmTrash(local: File? = null, document: DocumentFile? = null) {
    val days=if(local!=null)retention() else 30
    fileJob {
        try {
            var count = 0
            var bytes = 0L
            fun visit(d: DocumentFile) {
                checkpoint()
                count++
                if (d.isDirectory) d.listFiles().forEach(::visit) else bytes += d.length()
            }
            if (local != null) {
                val summary = treeSummary(local,::checkpoint)
                count = summary.first
                bytes = summary.second
            } else visit(requireNotNull(document))
            runOnUiThread {
                if (!unlocked || isDestroyed) return@runOnUiThread
                AlertDialog.Builder(this).setTitle(if(days==0)"Delete permanently?" else "Move to trash?")
                    .setMessage("$count items · ${formatSize(bytes)}.")
                    .setNegativeButton("Cancel",null)
                    .setPositiveButton(if(days==0)"Delete permanently" else "Move to trash") { _,_ ->
                        fileJob {
                            try {
                                checkpoint()
                                val name = ".mm-trash-${System.currentTimeMillis()}-" + (local?.name ?: requireNotNull(document?.name))
                                if (local != null) discard(local,days)
                                else check(document!!.renameTo(name))
                                runOnUiThread { if (!isDestroyed) { if (local != null) browseInternal(local.parentFile!!) else render() } }
                            } catch (_: Exception) { runOnUiThread { toast("Could not move to trash") } }
                        }
                    }.show()
            }
        } catch (_: Exception) { runOnUiThread { toast("Scan stopped. No changes made.") } }
    }
}

internal fun MainActivity.restoreTrash(name: String, restore: (String)->Unit) {
    val original = name.removePrefix(".mm-trash-").substringAfter('-')
    AlertDialog.Builder(this).setTitle("Restore $original?").setNegativeButton("Cancel",null)
        .setPositiveButton("Restore") { _,_ -> fileJob {
            try {
                require(com.media.manager621.core.files.FileSafety.isSafeLeafName(original))
                restore(original)
            } catch (_: Exception) { runOnUiThread { toast("Cannot restore. Check name conflicts.") } }
        }}.show()
}
