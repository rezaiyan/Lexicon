package data.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TranscriptFilterTest {

    @Test
    fun `clean keeps ordinary speech and tidies spacing`() {
        assertEquals("Ich möchte einen Kaffee.", TranscriptFilter.clean("  Ich möchte   einen Kaffee. "))
    }

    @Test
    fun `clean drops caption-only output`() {
        assertNull(TranscriptFilter.clean("[Music]"))
        assertNull(TranscriptFilter.clean("(applause) ♪♪"))
        assertNull(TranscriptFilter.clean("..."))
    }

    @Test
    fun `clean strips captions around real words`() {
        assertEquals("Hola amigo", TranscriptFilter.clean("[laughs] Hola amigo"))
    }

    @Test
    fun `clean drops runaway repetition`() {
        assertNull(TranscriptFilter.clean("the the the the the"))
        assertEquals("no no no", TranscriptFilter.clean("no no no"))
    }

    @Test
    fun `clean drops subtitle credits Whisper invents in silence`() {
        assertNull(TranscriptFilter.clean("Untertitel der Amara.org-Community"))
        assertNull(TranscriptFilter.clean("Untertitelung des ZDF, 2020"))
    }

    @Test
    fun `clean keeps a learner talking about subtitles`() {
        val text = "Ich schaue Filme mit Untertiteln."
        assertEquals(text, TranscriptFilter.clean(text))
    }

    @Test
    fun `clean keeps text without spaces such as Chinese`() {
        assertEquals("我想喝咖啡", TranscriptFilter.clean("我想喝咖啡"))
    }
}
