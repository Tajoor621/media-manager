package com.media.manager621
import org.junit.Test
import org.junit.Assert.assertTrue
class ZipLimitsTest {
    @Test fun limits() {
        checkZip(1,100,1)
        assertTrue(runCatching { checkZip(1,101,1) }.isFailure)
        assertTrue(runCatching { checkZip(10001,0,1) }.isFailure)
        assertTrue(runCatching { checkZip(1,268435457,268435457) }.isFailure)
    }
}
