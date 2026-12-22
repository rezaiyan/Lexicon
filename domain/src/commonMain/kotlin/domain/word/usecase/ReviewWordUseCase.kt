package domain.word.usecase

import core.common.Try
import core.common.UseCase
import core.common.flatMap
import domain.word.model.ReviewWordResult
import domain.word.model.SpacedRepetition
import domain.word.model.Word
import domain.word.repository.IReviewSyncRepository
import domain.word.repository.IWordRepository
import kotlin.time.Clock

/**
 * 7-Bucket Spaced Repetition System
 *
 * BUCKETS (Levels 0–6):
 * - Level 0: New           (1 minute)
 * - Level 1: Learning      (10 minutes)
 * - Level 2: Familiarizing (1 day)
 * - Level 3: Consolidating (3 days)
 * - Level 4: Young         (7 days)
 * - Level 5: Mature        (14 days)
 * - Level 6: Mastered      (30+ days, growing)
 *
 * RESPONSES (2-button):
 * - quality = 0: FORGOT  — drop [ReviewSettings.forgotPenalty] levels
 * - quality = 1: REMEMBERED — advance after [ReviewSettings.successesToAdvance] successes
 *
 * Returns [ReviewWordResult] so callers can detect mastery without duplicating
 * the SRS algorithm.
 */
class ReviewWordUseCase(
    private val wordRepository: IWordRepository,
    private val reviewSyncRepository: IReviewSyncRepository,
) : UseCase<ReviewWordUseCase.Params, ReviewWordResult> {

    data class Params(val word: Word, val quality: Int)

    override suspend fun invoke(params: Params): Try<ReviewWordResult> =
        invoke(params.word, params.quality)

    suspend operator fun invoke(word: Word, quality: Int): Try<ReviewWordResult> {
        val previousLevel = word.level
        val computed = SpacedRepetition.review(word, quality, Clock.System.now().toEpochMilliseconds())
        return wordRepository.updateWordLocal(computed)
            .flatMap { reviewSyncRepository.enqueue(computed.id) }
            .flatMap { Try.success(ReviewWordResult(computed, previousLevel)) }
    }
}
