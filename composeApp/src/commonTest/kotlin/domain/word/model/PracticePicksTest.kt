package domain.word.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import utils.Language

class PracticePicksTest {

    private fun word(id: Int, ease: Float = 2.5f, level: Int = 2) = Word(
        id = id, originalWord = "w$id", translation = "t$id", description = "",
        sourceLanguage = Language.ENGLISH, targetLanguage = Language.GERMAN, nextReviewDate = 0L,
        easeFactor = ease, level = level,
    )

    @Test
    fun `hardest words are the ones forgotten most and stop at five`() {
        val picks = PracticePicks.of(listOf(word(1), word(2, 2.3f), word(3, 1.7f)) + (10..14).map { word(it, 2.1f) })

        assertEquals(7, picks.shakyCount)
        assertEquals(listOf(3, 10, 11, 12, 13), picks.hardest.map { it.id })
    }

    @Test
    fun `a recovered word and a known word are not shaky`() {
        val slipped = SpacedRepetition.review(word(1, level = 3), SpacedRepetition.FORGOT, nowMillis = 0)
        var recovered = slipped
        repeat(6) { recovered = SpacedRepetition.review(recovered, SpacedRepetition.REMEMBERED, nowMillis = 0) }

        assertEquals(1, PracticePicks.of(listOf(slipped)).shakyCount)
        assertFalse(recovered.isShaky)
        assertFalse(word(2, ease = 1.7f, level = LearningStage.MAX_LEVEL).isShaky)
    }

    @Test
    fun `shaky words suggest the game and steady ones the partner`() {
        val shaky = PracticePicks.of(listOf(word(1, 2.1f)))
        val steady = PracticePicks.of(listOf(word(1)))

        assertEquals(PracticeMode.WordRush, shaky.suggest(canPlay = true, hasVoice = true))
        assertEquals(PracticeMode.Partner, steady.suggest(canPlay = true, hasVoice = true))
        assertEquals(PracticeMode.WordRush, steady.suggest(canPlay = true, hasVoice = false))
        assertEquals(PracticeMode.Listening, steady.suggest(canPlay = false, hasVoice = true))
        assertNull(steady.suggest(canPlay = false, hasVoice = false))
    }
}
