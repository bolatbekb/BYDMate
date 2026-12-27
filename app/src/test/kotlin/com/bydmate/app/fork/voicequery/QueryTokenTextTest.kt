package com.bydmate.app.fork.voicequery

import com.bydmate.app.data.local.entity.ActionDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueryTokenTextTest {

    @Test
    fun `text is split into words and the block`() {
        assertEquals(
            listOf(QueryPiece.Text("обзор "), QueryPiece.Token, QueryPiece.Text(" 2026")),
            splitTokens("обзор {query} 2026"),
        )
        assertEquals(listOf(QueryPiece.Token, QueryPiece.Token), splitTokens("{query}{query}"))
        assertEquals(emptyList<QueryPiece>(), splitTokens(""))
        assertEquals(listOf(QueryPiece.Text("{quer")), splitTokens("{quer"))
    }

    @Test
    fun `the block goes in at the cursor, more than once`() {
        assertEquals("обзор {query}", insertToken("обзор ", cursor = 6))
        assertEquals("{query}обзор", insertToken("обзор", cursor = 0))
        assertEquals("обзор {query}{query}", insertToken("обзор {query}", cursor = 13))
        assertEquals("ab{query}", insertToken("ab", cursor = 99))
    }

    @Test
    fun `backspace right after the block removes it whole`() {
        assertEquals("обзор  2026", deleteBefore("обзор {query} 2026", cursor = 13))
        assertNull(deleteBefore("обзор {query} 2026", cursor = 14))
        assertNull(deleteBefore("обзор", cursor = 5))
        assertNull(deleteBefore("x", cursor = 9))
    }

    @Test
    fun `an edit that breaks the block removes the whole block`() {
        // backspace after the block: «}» went away
        assertEquals(TokenEdit("обзор ", 6), repairEdit("обзор {query}", "обзор {query"))
        // delete before the block: «{» went away
        assertEquals(TokenEdit("a b", 2), repairEdit("a {query}b", "a query}b"))
        // a plain edit is left alone
        assertNull(repairEdit("обзор {query}", "обзор! {query}"))
        assertNull(repairEdit("обзор {query}", "обзор {query}x"))
        // typing inside the block lands after it
        assertEquals(TokenEdit("{query}x", 8), repairEdit("{query}", "{quxery}"))
    }

    @Test
    fun `offsets skip over the block label`() {
        val label = "LBL" // 3 chars stand for 7
        val text = "ab{query}c"
        assertEquals("abLBLc", displayText(text, label))
        assertEquals(2, toDisplay(text, 2, label.length))
        assertEquals(5, toDisplay(text, 9, label.length))
        assertEquals(6, toDisplay(text, 10, label.length))
        assertEquals(5, toDisplay(text, 5, label.length)) // inside the block → after the label
        assertEquals(2, toOriginal(text, 2, label.length))
        assertEquals(9, toOriginal(text, 4, label.length)) // inside the label → after the block
        assertEquals(9, toOriginal(text, 5, label.length))
        assertEquals(10, toOriginal(text, 6, label.length))
        assertEquals(9, snapOutside(text, 4))
        assertEquals(2, snapOutside(text, 2))
    }

    @Test
    fun `the default example follows the first action with the block`() {
        val yt = ActionDef("", "YouTube", "youtube", """{"query":"обзор {query}","mode":"play"}""")
        val url = ActionDef("", "url", "url", """{"url":"https://x/?q={query}"}""")
        val plain = ActionDef("", "YouTube", "youtube", """{"query":"","mode":"play"}""")
        assertEquals(DEFAULT_EXAMPLE_VIDEO, defaultExample(listOf(plain, yt, url)))
        assertEquals(DEFAULT_EXAMPLE, defaultExample(listOf(url, yt)))
        assertEquals(DEFAULT_EXAMPLE, defaultExample(emptyList()))
    }

    @Test fun `a brace typed right before the block stays before it`() {
        assertNull(repairEdit("{query}", "{{query}"))
        assertNull(repairEdit("a {query}", "a {{query}"))
    }

    @Test fun `typing inside the block still lands after it`() {
        assertEquals(TokenEdit("{query}x", 8), repairEdit("{query}", "{quxery}"))
    }
}
