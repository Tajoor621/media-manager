package com.media.manager621

import java.io.File

/** Compare canonical path components so sibling volumes and escaping links never match. */
internal fun containingVolume(directory: File, roots: List<File>): File? {
    val path = runCatching { directory.canonicalFile.toPath() }.getOrNull() ?: return null
    return roots.mapNotNull { runCatching { it.canonicalFile }.getOrNull() }
        .filter { path.startsWith(it.toPath()) && it.parentFile != null }
        .maxByOrNull { it.path.length }
}
