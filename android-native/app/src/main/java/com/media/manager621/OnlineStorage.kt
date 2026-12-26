package com.media.manager621
internal interface OnlineStorage { fun show(activity:MainActivity) }
internal fun endpointHost(host:String):Boolean =
    host.length in 1..253 && host.matches(Regex("[a-zA-Z0-9][a-zA-Z0-9.-]*")) && !host.contains("..")
internal fun remoteLeaf(value:String):Boolean =
    value.isNotBlank() && value != "." && value != ".." && value.none { it == '/' || it == '\\' || it.code < 32 }
