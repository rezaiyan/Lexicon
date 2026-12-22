package domain.tts.usecase

import core.common.Try
import core.common.UseCase
import domain.tts.repository.ITtsRepository

/** Whether a language can be spoken right now, without downloading a voice first. */
class HasVoiceUseCase(private val ttsRepository: ITtsRepository) : UseCase<String, Boolean> {
    override suspend fun invoke(params: String): Try<Boolean> =
        if (params.isBlank() || !ttsRepository.isLanguageSupported(params)) {
            Try.success(false)
        } else {
            ttsRepository.isModelDownloaded(params)
        }
}
