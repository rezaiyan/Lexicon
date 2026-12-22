package feature.words.model

import domain.tts.model.TtsState
import domain.word.model.Word

/** Sound and example sentences for the word list and the word sheet. */
data class WordPageState(
    val spokenLanguages: Set<String> = emptySet(),
    /** The word last asked for, so only its speaker shows [tts]. */
    val spokenWordId: Int? = null,
    val tts: TtsState = TtsState.Idle,
    /** Credits one example costs; null while the balance is unknown. */
    val exampleCost: Int? = null,
    val example: ExampleRequest? = null,
) {
    fun canSpeak(word: Word): Boolean = word.targetLanguage.code in spokenLanguages

    fun ttsOf(wordId: Int): TtsState = if (wordId == spokenWordId) tts else TtsState.Idle

    fun exampleStatusOf(wordId: Int): ExampleRequest.Status? = example?.takeIf { it.wordId == wordId }?.status
}

/** An example sentence being written for a word, or why it wasn't. */
data class ExampleRequest(val wordId: Int, val status: Status) {
    enum class Status { Loading, NoCredits, Failed }
}
