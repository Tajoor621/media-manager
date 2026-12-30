package com.media.manager621
import java.io.File

internal class PaneState(start: File) {
    var folder = start
        private set
    private val history = ArrayDeque<File>()
    private val future=ArrayDeque<File>()
    val marked=linkedSetOf<File>()
    var selecting=false
    var hidden=false
    var archive:File?=null
    var prefix=""
    val selected=mutableSetOf<String>()
    val expanded = mutableSetOf<File>()
    fun open(next: File) {
        archive=null;prefix="";selected.clear()
        if (next == folder) return
        future.clear()
        history.addLast(folder)
        folder = next
        expanded.clear()
    }
    fun back() {
        if (archive != null) {
            if (prefix.isEmpty()) {
                archive = null
                selected.clear()
            } else {
                val parent = prefix.trimEnd('/').substringBeforeLast('/', "")
                prefix = if (parent.isEmpty()) "" else "$parent/"
            }
            return
        }
        history.removeLastOrNull()?.let { future.addLast(folder); folder = it; expanded.clear() }
    }
    fun forward(){
        if(archive==null)future.removeLastOrNull()?.let{history.addLast(folder);folder=it;expanded.clear()}
    }
}
