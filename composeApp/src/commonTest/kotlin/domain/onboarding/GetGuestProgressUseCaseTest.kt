package domain.onboarding

import core.common.getOrThrow
import domain.onboarding.model.GuestProgress
import domain.onboarding.usecase.GetGuestProgressUseCase
import domain.word.model.Word
import fakes.FakeWordRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import utils.Language

class GetGuestProgressUseCaseTest {

    private val now = Instant.parse("2026-12-22T10:00:00Z")

    private fun word(id: Int, term: String, reviewed: Instant?) =
        Word.newCard(term, "t$id", "", Language.GERMAN, Language.ENGLISH, emptyList(), nowMillis = 1L)
            .copy(id = id, lastReviewDate = reviewed?.toEpochMilliseconds() ?: 0L)

    @Test
    fun `lists words as added and counts the ones reviewed today`() = runTest {
        val repository = FakeWordRepository().apply {
            storedWords = mutableListOf(
                word(3, "Tag", reviewed = null),
                word(1, "Hund", reviewed = now - 1.hours),
                word(2, "Katze", reviewed = now - 11.hours),
            )
        }
        val useCase = GetGuestProgressUseCase(
            repository,
            clock = object : Clock { override fun now() = this@GetGuestProgressUseCaseTest.now },
            timeZone = { TimeZone.UTC },
        )

        assertEquals(GuestProgress(listOf("Hund", "Katze", "Tag"), reviewedToday = 1), useCase(Unit).getOrThrow())
    }
}
