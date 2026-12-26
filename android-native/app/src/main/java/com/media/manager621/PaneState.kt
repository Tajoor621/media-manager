package com.media.manager621
import java.io.File

internal class PaneState(start: File) {
    var folder = start
        private set
    private val history = ArrayDeque<File>()
    val expanded = mutableSetOf<File>()
    fun open(next: File) {
        if (next == folder) return
        history.addLast(folder)
        folder = next
        expanded.clear()
    }
    fun back() {
        history.removeLastOrNull()?.let { folder = it; expanded.clear() }
    }
}
