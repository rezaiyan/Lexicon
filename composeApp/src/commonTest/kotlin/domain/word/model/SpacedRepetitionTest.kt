package domain.word.model

import core.common.getOrNull
import domain.word.usecase.ReviewWordUseCase
import fakes.FakeReviewSyncRepository
import fakes.FakeWordRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.time.Clock
import kotlinx.coroutines.test.runTest
import utils.Language

private const val HOUR = 60L
private const val DAY = 24 * HOUR

class SpacedRepetitionTest {

    private fun word(level: Int, interval: Int = 1, easeFactor: Float = 2f) = Word(
        id = 1, originalWord = "Haus", translation = "house", description = "",
        sourceLanguage = Language.GERMAN, targetLanguage = Language.ENGLISH,
        level = level, interval = interval, easeFactor = easeFactor, nextReviewDate = 0L,
    )

    @Test
    fun `remembering returns the word later the stronger it is`() {
        val minutes = (0..6).map { SpacedRepetition.minutesUntilReturn(word(it, interval = 30), SpacedRepetition.REMEMBERED) }

        assertEquals(listOf(10, DAY, 3 * DAY, 7 * DAY, 14 * DAY, 30 * DAY, 60 * DAY), minutes)
    }

    @Test
    fun `forgetting drops two levels and returns the word sooner`() {
        val minutes = (0..6).map { SpacedRepetition.minutesUntilReturn(word(it, interval = 30), SpacedRepetition.FORGOT) }

        assertEquals(listOf(1, 1, 1, 10, DAY, 3 * DAY, 7 * DAY), minutes)
    }

    @Test
    fun `the time shown on a rating is the time then scheduled`() = runTest {
        for (level in 0..6) for (quality in listOf(SpacedRepetition.FORGOT, SpacedRepetition.REMEMBERED)) {
            val word = word(level, interval = 30)
            val shown = SpacedRepetition.minutesUntilReturn(word, quality)
            val before = Clock.System.now().toEpochMilliseconds()

            val saved = assertNotNull(
                ReviewWordUseCase(FakeWordRepository(), FakeReviewSyncRepository())(word, quality).getOrNull(),
            ).updatedWord

            val scheduled = (saved.nextReviewDate - saved.lastReviewDate) / 60_000
            assertEquals(shown, scheduled, "level $level quality $quality")
            assertEquals(true, saved.lastReviewDate >= before)
        }
    }
}
