package com.media.manager621

internal data class Attempts(val failures: Int = 0, val until: Long = 0) {
    val needsSystem get() = failures >= 10
    fun blocked(now: Long) = needsSystem || now < until
    fun record(ok: Boolean, now: Long) = if (ok) Attempts() else
        Attempts(failures + 1, now + listOf(30,60,300,900,3600)[failures.coerceIn(0,4)] * 1000L)
    companion object {
        fun valid(pin: String) = pin.length in 6..64 && pin.any { it != pin.first() }
    }
}
