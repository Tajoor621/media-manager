package com.media.manager621
internal interface OnlineStorage { fun show(activity:MainActivity); fun locations(activity:MainActivity) }
internal fun endpointHost(host:String):Boolean =
    host.length in 1..253 && host.matches(Regex("[a-zA-Z0-9][a-zA-Z0-9.-]*")) && !host.contains("..")
internal fun remoteLeaf(value:String):Boolean =
    value.isNotBlank() && value != "." && value != ".." && value.none { it == '/' || it == '\\' || it.code < 32 }
internal enum class Trust { ASK, MATCH, CHANGED }
internal fun hostTrust(saved:String?,received:String) = when {
    saved==null -> Trust.ASK
    saved==received -> Trust.MATCH
    else -> Trust.CHANGED
}
internal fun terminalKey(label:String) = when(label) {
    "Esc" -> "\u001b"
    "Tab" -> "\t"
    "↑" -> "\u001b[A"
    "↓" -> "\u001b[B"
    "→" -> "\u001b[C"
    "←" -> "\u001b[D"
    "Enter" -> "\r"
    else -> label
}
