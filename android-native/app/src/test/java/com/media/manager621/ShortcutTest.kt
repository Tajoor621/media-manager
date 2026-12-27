package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class ShortcutTest {
    @Test fun mappings(){
        assertTrue(validKeys("fplur"))
        listOf("aaaaa","ab","12345","abcdeq").forEach {assertFalse(validKeys(it))}
    }
}
