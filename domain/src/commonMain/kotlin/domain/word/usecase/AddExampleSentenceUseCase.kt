package domain.word.usecase

import core.common.Try
import core.common.UseCase
import core.common.flatMap
import domain.ai.repository.IAiRepository
import domain.word.model.Word

/**
 * Writes an example sentence for a word that has no note yet and saves it as the note, so it
 * shows on the card from then on. Spends an AI credit server-side.
 */
class AddExampleSentenceUseCase(
    private val aiRepository: IAiRepository,
    private val updateWord: UpdateWordUseCase,
) : UseCase<Word, Word> {

    override suspend fun invoke(params: Word): Try<Word> =
        aiRepository.exampleSentence(params)
            .flatMap { example -> updateWord(params.copy(description = example.asNote())) }
}
