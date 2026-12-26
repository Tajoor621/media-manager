package com.media.manager621
internal interface RootBrowser { fun showRoot(activity: MainActivity,path:String) }
internal fun systemImagePath(path:String): Boolean =
    path.matches(Regex("/(system|vendor|product|odm)(/[A-Za-z0-9_.+-]+)*")) &&
        path.split('/').none { it == "." || it == ".." }
