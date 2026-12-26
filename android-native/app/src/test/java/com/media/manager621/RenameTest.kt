package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class RenameTest {
    @Test fun cases(){
        javaClass.getResourceAsStream("/names.txt")!!.bufferedReader().readLines().forEach {
            val (name,p,expected)=it.split('|')
            assertEquals(expected,newName(name,false,0,p))
        }
        assertEquals("b.txt",newName("a.txt",false,0,"{name}","^a","b"))
    }
}
