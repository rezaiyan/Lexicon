package feature.study.wordrush

import core.common.getOrThrow
import domain.focus.usecase.ObserveLearningFocusUseCase
import domain.word.model.Word
import domain.wordrush.usecase.GetWordRushRoundUseCase
import fakes.FakeLearningFocusRepository
import fakes.FakeWordRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import utils.Language

class GetWordRushRoundUseCaseTest {

    private fun word(id: Int, ease: Float) = Word(
        id = id, originalWord = "w$id", translation = "t$id", description = "",
        sourceLanguage = Language.GERMAN, targetLanguage = Language.ENGLISH, nextReviewDate = 0L,
        easeFactor = ease, level = 2,
    )

    @Test
    fun `every shaky word is in the round when they fit in half of it`() = runTest {
        val repo = FakeWordRepository().apply {
            storedWords = ((1..60).map { word(it, ease = 2.5f) } + (100..104).map { word(it, ease = 1.9f) })
                .toMutableList()
        }
        val getRound = GetWordRushRoundUseCase(repo, ObserveLearningFocusUseCase(repo, FakeLearningFocusRepository()))

        val round = getRound(10).getOrThrow().map { it.word.id }

        assertEquals(10, round.toSet().size)
        assertTrue(round.containsAll((100..104).toList()))
    }
}
