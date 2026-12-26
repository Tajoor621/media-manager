package com.media.manager621
internal fun checkZip(entries: Int, bytes: Long, compressed: Long) {
    require(entries in 0..10000 && bytes in 0L..268435456L && bytes <= compressed.coerceIn(0L,268435456L)*100) {
        "ZIP exceeds entry, size or compression ratio limits"
    }
}
