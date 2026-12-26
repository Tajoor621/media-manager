package com.media.manager621

import android.content.Intent
import android.provider.DocumentsContract

internal fun MainActivity.cloudLocations() {
    layout("Cloud folders",compact=true)
    button("Back") { RemoteScreen().show(this) }
    note("Sign in through an installed Drive, OneDrive, Dropbox, Box or WebDAV provider. Only providers supporting Android folder access appear in the picker. Sign out in the provider app.")
    button("Choose a provider folder") { folderPicker.launch(null) }
    note("Remove local folder grants below. Files remain with the provider.")
    for (p in contentResolver.persistedUriPermissions.filter { DocumentsContract.isTreeUri(it.uri) }) {
        button("Disconnect · ${p.uri.authority} / ${DocumentsContract.getTreeDocumentId(p.uri)}") {
            val flags = (if(p.isReadPermission) Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or
                (if(p.isWritePermission) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
            changeFile({ contentResolver.releasePersistableUriPermission(p.uri,flags) }) {
                currentFolder=null
                cloudLocations()
            }
        }
    }
}
