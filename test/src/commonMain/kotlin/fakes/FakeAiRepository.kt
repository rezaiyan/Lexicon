package fakes

import core.common.Try
import domain.ai.model.AiGuidance
import domain.ai.model.ExampleSentence
import domain.ai.repository.IAiRepository
import domain.onboarding.model.ProficiencyLevel
import domain.word.add.model.LanguagePair
import domain.word.add.model.WordDraft
import domain.word.model.Word

class FakeAiRepository : IAiRepository {
    var drafts: Try<List<WordDraft>> = Try.success(emptyList())
    var lastImage: ByteArray? = null
    var lastLanguages: LanguagePair? = null
    var lastExtractGuidance: AiGuidance? = null

    override suspend fun extractWords(
        image: ByteArray,
        languages: LanguagePair,
        guidance: AiGuidance,
    ): Try<List<WordDraft>> {
        lastImage = image
        lastLanguages = languages
        lastExtractGuidance = guidance
        return drafts
    }

    var suggestions: Try<List<WordDraft>> = Try.success(emptyList())
    var lastSuggestionRequest: Triple<LanguagePair, ProficiencyLevel, List<String>>? = null
    var lastSuggestionGuidance: AiGuidance? = null
    var lastSuggestionCount: Int? = null

    override suspend fun suggestWords(
        languages: LanguagePair,
        level: ProficiencyLevel,
        topics: List<String>,
        guidance: AiGuidance,
        count: Int?,
    ): Try<List<WordDraft>> {
        lastSuggestionRequest = Triple(languages, level, topics)
        lastSuggestionGuidance = guidance
        lastSuggestionCount = count
        return suggestions
    }

    var translation: Try<String> = Try.success("translation")
    val translated = mutableListOf<String>()

    override suspend fun translate(term: String, languages: LanguagePair): Try<String> {
        translated += term
        return translation
    }

    var example: Try<ExampleSentence> = Try.success(ExampleSentence("Ein Beispiel.", "An example."))
    val examplesFor = mutableListOf<Word>()

    override suspend fun exampleSentence(word: Word): Try<ExampleSentence> {
        examplesFor += word
        return example
    }
}
