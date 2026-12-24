package data.ai.repository

import core.common.Try
import core.common.getOrNull
import core.common.map
import data.ai.remote.IAiRemoteDataSource
import data.ai.remote.model.ExampleSentenceRequest
import data.ai.remote.model.ExtractWordsRequest
import data.ai.remote.model.SuggestWordsRequest
import data.ai.remote.model.TranslateTextRequest
import data.ai.remote.model.toDtoOrNull
import data.onboarding.remote.model.toApiValue
import domain.ai.model.AiGuidance
import domain.ai.model.ExampleSentence
import domain.ai.repository.IAiRepository
import domain.credits.ICreditsRepository
import domain.onboarding.model.ProficiencyLevel
import domain.word.add.model.LanguagePair
import domain.word.add.model.WordDraft
import domain.word.model.Word
import kotlin.io.encoding.Base64

/**
 * Every call spends AI credits on the server (or refunds, or refuses with 402), so each one ends by
 * telling [credits] the balance changed: every screen showing it updates without asking. A call
 * repeated because its answer never arrived isn't paid for twice (see [PaidAttempts]).
 */
class AiRepositoryImpl(
    private val aiRemoteDataSource: IAiRemoteDataSource,
    private val credits: ICreditsRepository,
) : IAiRepository {

    private val attempts = PaidAttempts()

    override suspend fun extractWords(
        image: ByteArray,
        languages: LanguagePair,
        guidance: AiGuidance,
    ): Try<List<WordDraft>> {
        val request = ExtractWordsRequest(
            imageBase64 = Base64.encode(image),
            learningLanguage = languages.learning.aiPromptName,
            nativeLanguage = languages.native.aiPromptName,
            focus = guidance.focus.toDtoOrNull(),
            instructions = guidance.instruction?.text,
        )
        return attempts.send(request) { aiRemoteDataSource.extractWords(request, it) }
            .also { credits.invalidate() }
            .map { body -> body.items.mapNotNull { WordDraft.of(it.term, it.translation, it.note).getOrNull() } }
    }

    override suspend fun suggestWords(
        languages: LanguagePair,
        level: ProficiencyLevel,
        topics: List<String>,
        guidance: AiGuidance,
        count: Int?,
    ): Try<List<WordDraft>> {
        val request = SuggestWordsRequest(
            targetLanguage = languages.learning.displayName,
            nativeLanguage = languages.native.displayName,
            currentLevel = level.toApiValue(),
            interests = topics,
            targetLanguageCode = languages.learning.code,
            focus = guidance.focus.toDtoOrNull(),
            instructions = guidance.instruction?.text,
            count = count,
        )
        return attempts.send(request) { aiRemoteDataSource.suggestWords(request, it) }
            .also { credits.invalidate() }
            .map { response ->
                response.items.mapNotNull { WordDraft.of(it.originalWord, it.translation, it.description).getOrNull() }
            }
    }

    override suspend fun translate(term: String, languages: LanguagePair): Try<String> {
        val request = TranslateTextRequest(text = term, targetLanguage = languages.native.aiPromptName)
        return attempts.send(request) { aiRemoteDataSource.translate(request, it) }
            .also { credits.invalidate() }
            .map { it.translation.trim() }
    }

    override suspend fun exampleSentence(word: Word): Try<ExampleSentence> {
        val request = ExampleSentenceRequest(
            word = word.originalWord,
            translation = word.translation,
            language = word.targetLanguage.aiPromptName,
            nativeLanguage = word.sourceLanguage.aiPromptName,
        )
        return attempts.send(request) { aiRemoteDataSource.exampleSentence(request, it) }
            .also { credits.invalidate() }
            .map { ExampleSentence(it.sentence.trim(), it.translation.trim()) }
    }
}
