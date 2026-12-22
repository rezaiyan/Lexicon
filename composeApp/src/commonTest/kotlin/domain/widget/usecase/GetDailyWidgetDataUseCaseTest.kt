package domain.widget.usecase

import core.common.exceptionOrNull
import core.common.getOrNull
import domain.focus.model.LearningFocus
import domain.focus.usecase.ObserveLearningFocusUseCase
import domain.word.model.Word
import fakes.FakeLearningFocusRepository
import fakes.FakeWidgetRefresher
import fakes.FakeWordRepository
import fakes.fakeGetDailyWidgetDataUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import utils.Language

class GetDailyWidgetDataUseCaseTest {

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private fun testWord(id: Int, original: String = "word$id", translation: String = "trans$id") = Word(
        id = id,
        originalWord = original,
        translation = translation,
        description = "",
        sourceLanguage = Language.ENGLISH,
        targetLanguage = Language.ENGLISH,
        nextReviewDate = 0L,
    )

    // ─────────────────────────────────────────────────────────────────────────
    // Tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    fun `fails with NoWordsAvailableException when word list is empty`() = runTest {
        val repo = FakeWordRepository() // storedWords is empty by default
        val useCase = fakeGetDailyWidgetDataUseCase(repo)

        val result = useCase(Unit)

        assertTrue(result.isFailure)
        val exception = result.exceptionOrNull()
        assertIs<NoWordsAvailableException>(exception)
    }

    @Test
    fun `returns DailyWidgetData with correct word on success`() = runTest {
        val word = testWord(1, "hello", "hola")
        val repo = FakeWordRepository().apply { storedWords.add(word) }
        val useCase = fakeGetDailyWidgetDataUseCase(repo)

        val result = useCase(Unit)

        assertTrue(result.isSuccess)
        val data = result.getOrNull()!!
        assertEquals(word.id, data.wordId)
        assertEquals(word.originalWord, data.word)
        assertEquals(word.translation, data.translation)
    }

    @Test
    fun `pushes data to widget refresher after successful retrieval`() = runTest {
        val word = testWord(2, "apple", "manzana")
        val repo = FakeWordRepository().apply { storedWords.add(word) }
        val refresher = FakeWidgetRefresher()
        val useCase = GetDailyWidgetDataUseCase(
            repo,
            noOpStreakRepo(),
            refresher,
            ObserveLearningFocusUseCase(repo, FakeLearningFocusRepository()),
        )

        useCase(Unit)

        assertNotNull(refresher.pushedData)
        assertEquals(word.id, refresher.pushedData!!.wordId)
    }

    @Test
    fun `widget with Single focus picks focused word and counts the focused plan`() = runTest {
        val now = 1_000_000_000L
        val german = Word(
            id = 1,
            originalWord = "Hund",
            translation = "dog",
            description = "",
            sourceLanguage = Language.ENGLISH,
            targetLanguage = Language.GERMAN,
            nextReviewDate = now - 1,
        )
        val spanish = (2..4).map { german.copy(id = it, originalWord = "perro$it", targetLanguage = Language.SPANISH) }
        val repo = FakeWordRepository().apply { storedWords = (listOf(german) + spanish).toMutableList() }
        val useCase = GetDailyWidgetDataUseCase(
            repo,
            noOpStreakRepo(),
            FakeWidgetRefresher(),
            ObserveLearningFocusUseCase(repo, FakeLearningFocusRepository(LearningFocus.Single(Language.GERMAN))),
            nowMillis = { now },
        )

        val data = useCase(Unit).getOrNull()

        assertEquals("Hund", data?.word)
        assertEquals(1, data?.wordsLeft)
    }

    @Test
    fun `shows the first word of the plan and how many it holds`() = runTest {
        val repo = FakeWordRepository().apply { storedWords.addAll((1..30).map { testWord(it) }) }

        val data = fakeGetDailyWidgetDataUseCase(repo)(Unit).getOrNull()!!

        assertEquals(1, data.wordId)
        assertEquals(10, data.wordsLeft)
    }

    @Test
    fun `a finished day keeps one word until midnight`() = runTest {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        val done = (1..10).map { testWord(it).copy(lastReviewDate = now, nextReviewDate = Long.MAX_VALUE, repetitions = 2) }
        val useCase = fakeGetDailyWidgetDataUseCase(FakeWordRepository().apply { storedWords.addAll(done) })

        val first = useCase(Unit).getOrNull()!!

        assertEquals(0, first.wordsLeft)
        assertEquals(first.wordId, useCase(Unit).getOrNull()!!.wordId)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Shared helpers
    // ─────────────────────────────────────────────────────────────────────────

    private fun noOpStreakRepo() = object : domain.streak.repository.IStreakRepository {
        override suspend fun getStreak(): core.common.Try<domain.streak.model.StreakData> =
            core.common.Try.success(domain.streak.model.StreakData(0))
        override suspend fun recordActivity(count: Int): core.common.Try<domain.streak.model.StreakData> =
            core.common.Try.success(domain.streak.model.StreakData(0))
    }
}
