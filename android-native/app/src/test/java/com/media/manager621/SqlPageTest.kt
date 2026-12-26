package com.media.manager621
import org.junit.Test
import org.junit.Assert.*
class SqlPageTest {
    @Test fun quotedPagination(){
        assertEquals("SELECT * FROM \"a\"\"b\" LIMIT 51 OFFSET 100",sqlPage("a\"b",2))
        assertTrue(runCatching {sqlPage("a",-1)}.isFailure)
    }
}
