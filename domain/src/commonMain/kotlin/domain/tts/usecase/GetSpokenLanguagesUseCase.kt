package domain.tts.usecase

import core.common.NoParamUseCase
import core.common.Try
import domain.tts.repository.ITtsRepository

/** Codes of the languages a word can be spoken in, whether or not their voice is on the device yet. */
class GetSpokenLanguagesUseCase(private val ttsRepository: ITtsRepository) : NoParamUseCase<Set<String>> {
    override suspend fun invoke(params: Unit): Try<Set<String>> =
        Try.success(ttsRepository.getSupportedLanguageCodes())
}
