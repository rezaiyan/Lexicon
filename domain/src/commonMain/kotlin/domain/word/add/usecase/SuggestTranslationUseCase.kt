package domain.word.add.usecase

import core.common.Try
import core.common.UseCase
import core.error.DomainError
import domain.ai.repository.IAiRepository
import domain.word.add.model.LanguagePair

/**
 * A translation for a word the learner is typing in by hand. Spends an AI credit server-side
 * (refunded when nothing comes back); fails with `InsufficientCredits` when the balance is short.
 */
class SuggestTranslationUseCase(
    private val aiRepository: IAiRepository,
) : UseCase<SuggestTranslationUseCase.Params, String> {

    data class Params(val term: String, val languages: LanguagePair)

    override suspend fun invoke(params: Params): Try<String> {
        val term = params.term.trim()
        if (term.isEmpty()) return Try.failure(DomainError.Validation.BlankField("term"))
        return aiRepository.translate(term.take(MAX_TERM_LENGTH), params.languages)
    }

    private companion object {
        /** The server translates at most 200 characters. */
        const val MAX_TERM_LENGTH = 200
    }
}
