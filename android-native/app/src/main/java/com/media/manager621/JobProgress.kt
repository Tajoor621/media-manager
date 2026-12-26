package com.media.manager621

internal class JobProgress(
    private val cancelled: () -> Boolean,
    private val report: (Long) -> Unit
) {
    private var steps = 0L
    fun advance() {
        if (cancelled()) throw java.io.InterruptedIOException("Cancelled")
        if (++steps == 1L || steps % 64L == 0L) report(steps)
    }
}
