package domain.word.usecase

import core.common.Try
import core.common.UseCase
import core.common.flatMap
import domain.word.model.Word
import domain.word.repository.IReviewSyncRepository
import domain.word.repository.IWordRepository

/** Puts a word back as it was before its last rating. Queued for sync, in case the rating already went out. */
class UndoReviewUseCase(
    private val wordRepository: IWordRepository,
    private val reviewSyncRepository: IReviewSyncRepository,
) : UseCase<Word, Unit> {
    override suspend fun invoke(params: Word): Try<Unit> =
        wordRepository.updateWordLocal(params).flatMap { reviewSyncRepository.enqueue(params.id) }
}
