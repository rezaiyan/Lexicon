package domain.model

import domain.word.model.LearningStage
import kotlin.test.Test
import kotlin.test.assertEquals

class LearningStageTest {

    @Test
    fun `seven scheduling levels map to four stages`() {
        val expected = listOf(
            LearningStage.NEW,
            LearningStage.LEARNING,
            LearningStage.LEARNING,
            LearningStage.STRONG,
            LearningStage.STRONG,
            LearningStage.STRONG,
            LearningStage.KNOWN,
        )

        assertEquals(expected, (0..LearningStage.MAX_LEVEL).map(LearningStage::fromLevel))
    }

    @Test
    fun `a level outside the range counts as new`() {
        assertEquals(LearningStage.NEW, LearningStage.fromLevel(-1))
        assertEquals(LearningStage.NEW, LearningStage.fromLevel(LearningStage.MAX_LEVEL + 1))
    }
}
