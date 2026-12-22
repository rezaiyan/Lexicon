package domain.word.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import utils.Language

class CardKindTest {

    private fun word(term: String, note: String = "", level: Int = 6) = Word(
        id = 1, originalWord = term, translation = "x", description = note, level = level,
        sourceLanguage = Language.ENGLISH, targetLanguage = Language.GERMAN, nextReviewDate = 0L,
    )

    private fun kinds(word: Word, canListen: Boolean) = (0..2).map { CardKind.pick(word, it, canListen) }

    @Test
    fun `harder ways of asking open up as the word gets stronger`() {
        val note = "Das Haus ist alt."

        assertEquals(setOf(CardKind.Read), kinds(word("Haus", note, level = 1), true).toSet())
        assertEquals(setOf(CardKind.Read, CardKind.Listen), kinds(word("Haus", note, level = 2), true).toSet())
        assertEquals(CardKind.entries, kinds(word("Haus", note, level = 3), true))
    }

    @Test
    fun `no listening without a voice and no gap without an example`() {
        assertEquals(setOf(CardKind.Read), kinds(word("Haus"), canListen = false).toSet())
        assertEquals(setOf(CardKind.Read, CardKind.Listen), kinds(word("Haus"), canListen = true).toSet())
    }

    @Test
    fun `the example is split around the word and keeps its translation`() {
        val example = ExampleSentence.of(word("das Haus", "Unser haus ist alt.\nOur house is old."))

        assertEquals(ExampleSentence("Unser ", "haus", " ist alt.", "Our house is old."), example)
    }

    @Test
    fun `an inflected form is found but an unrelated word is not`() {
        assertEquals("bestelle", ExampleSentence.of(word("bestellen", "Ich bestelle einen Tee."))?.match)
        assertNull(ExampleSentence.of(word("Haus", "Die Hausaufgaben sind schwer.")))
        assertNull(ExampleSentence.of(word("gehen", "Er ging nach Hause.")))
    }

    @Test
    fun `the word alone is not an example`() {
        assertNull(ExampleSentence.of(word("Haus", "Haus")))
        assertNull(ExampleSentence.of(word("Haus", "")))
    }

    @Test
    fun `scripts without spaces work too`() {
        assertEquals(
            ExampleSentence("私は", "水", "を飲みます。", null),
            ExampleSentence.of(word("水", "私は水を飲みます。")),
        )
    }
}
