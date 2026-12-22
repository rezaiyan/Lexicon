package domain.word.add.parser

import kotlin.test.Test
import kotlin.test.assertEquals

class SharedTextTest {

    @Test
    fun `a selected word loses the quotes and punctuation around it`() {
        assertEquals("Rechnung", termFromSharedText(" „Rechnung“, "))
        assertEquals("aujourd'hui", termFromSharedText("aujourd'hui."))
        assertEquals("واژه", termFromSharedText("«واژه»"))
    }

    @Test
    fun `a phrase keeps its punctuation`() {
        assertEquals("Wie geht's dir?", termFromSharedText("\"Wie   geht's\n dir?\""))
    }

    @Test
    fun `a page address is dropped and a bare link leaves nothing`() {
        assertEquals("das Fernweh", termFromSharedText("das Fernweh https://example.com/a?b=c"))
        assertEquals("", termFromSharedText("https://example.com/article"))
    }

    @Test
    fun `a long passage is cut to what a word can hold`() {
        assertEquals(200, termFromSharedText("wort ".repeat(100)).length)
    }
}
