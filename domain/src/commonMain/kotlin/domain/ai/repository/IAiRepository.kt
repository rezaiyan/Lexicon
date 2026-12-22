package domain.ai.repository

import core.common.Try
import domain.ai.model.AiGuidance
import domain.ai.model.ExampleSentence
import domain.onboarding.model.ProficiencyLevel
import domain.word.add.model.LanguagePair
import domain.word.add.model.WordDraft
import domain.word.model.Word

interface IAiRepository {
    /**
     * Vocabulary read from an upload-ready image: terms in [languages] learning, translations in native.
     * [guidance] narrows what is read; guided calls cost more and may be refused.
     */
    suspend fun extractWords(
        image: ByteArray,
        languages: LanguagePair,
        guidance: AiGuidance = AiGuidance(),
    ): Try<List<WordDraft>>

    /** AI-generated words for a level and topics, skipping words the user already has. */
    suspend fun suggestWords(
        languages: LanguagePair,
        level: ProficiencyLevel,
        topics: List<String>,
        guidance: AiGuidance = AiGuidance(),
        /** How many words to ask for; the learner's own number in [guidance] wins. Null leaves it to the server. */
        count: Int? = null,
    ): Try<List<WordDraft>>

    /** [term], in the language [languages] learns, translated into their native language. Costs a credit. */
    suspend fun translate(term: String, languages: LanguagePair): Try<String>

    /** A short example sentence using [word], translated into its native language. Costs a credit. */
    suspend fun exampleSentence(word: Word): Try<ExampleSentence>
}

