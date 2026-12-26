package com.media.manager621
import org.junit.Test
import org.junit.Assert.assertEquals
class ImageScaleTest {
    @Test fun bounds() {
        assertEquals(1,imageSample(10,20,20))
        assertEquals(8,imageSample(4097,800,1024))
    }
}
