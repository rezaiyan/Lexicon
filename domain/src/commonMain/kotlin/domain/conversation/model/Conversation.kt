package domain.conversation.model

import utils.Language

/** Mirrors the server's scenario names; [wire] is what the API expects. */
enum class ConversationScenario(val wire: String) {
    FreeTalk("FREE_TALK"),
    Cafe("CAFE"),
    Travel("TRAVEL"),
    Shopping("SHOPPING"),
    Doctor("DOCTOR"),
    JobInterview("JOB_INTERVIEW"),
    SmallTalk("SMALL_TALK"),
}

enum class ConversationLevel { A1, A2, B1, B2, C1, C2 }

/** Partner helpers the learner can switch off. All on by default. */
data class ConversationOptions(
    val corrections: Boolean = true,
    val dueWords: Boolean = true,
    val recap: Boolean = true,
)

data class ConversationSetup(
    val language: Language,
    val nativeLanguage: Language,
    val level: ConversationLevel = ConversationLevel.B1,
    val scenario: ConversationScenario = ConversationScenario.FreeTalk,
    val options: ConversationOptions = ConversationOptions(),
)

data class ConversationCorrection(
    val original: String,
    val corrected: String,
    val note: String,
)

data class PartnerReply(
    val text: String,
    val correction: ConversationCorrection? = null,
    /** Paid turns left in the current credit block; null when the server didn't say. */
    val turnsLeft: Int? = null,
)

data class ConversationStart(
    val sessionId: Long,
    val opening: PartnerReply,
    val focusWords: List<String>,
    val turnsLeft: Int? = null,
)

/** One finished exchange: what the learner said and the partner's answer to it. */
data class PastTurn(val text: String, val reply: PartnerReply)

/** A conversation left open earlier that can still be continued. */
data class OpenConversation(
    val sessionId: Long,
    val setup: ConversationSetup,
    val opening: String,
    val turns: List<PastTurn>,
    val focusWords: List<String> = emptyList(),
    val turnsLeft: Int? = null,
) {
    val lastPartnerLine: String get() = turns.lastOrNull()?.reply?.text ?: opening
}

data class RecapWord(val term: String, val translation: String)

data class ConversationRecap(
    val summary: String,
    val mistakes: List<ConversationCorrection>,
    val newWords: List<RecapWord>,
)

/** What the microphone side reports while waiting for one learner utterance. */
sealed interface SpeechEvent {
    /** Mic open, nobody talking yet. */
    data object Listening : SpeechEvent

    /** Voice detected; the learner is talking, this loud ([level] 0..1). Repeats while they do. */
    data class Hearing(val level: Float = 0f) : SpeechEvent

    /** Learner stopped; speech is being turned into text. */
    data object Transcribing : SpeechEvent

    /** The final text of the utterance. Ends the stream. */
    data class Heard(val text: String) : SpeechEvent

    /** Nobody spoke for too long. Ends the stream. */
    data object Silence : SpeechEvent
}

/** Learning languages the on-device speech model handles well enough (Phase 0 findings). */
val CONVERSATION_LANGUAGES: Set<Language> = setOf(
    Language.ENGLISH, Language.GERMAN, Language.SPANISH, Language.FRENCH, Language.ITALIAN,
    Language.PORTUGUESE, Language.DUTCH, Language.RUSSIAN, Language.CHINESE, Language.ARABIC,
    Language.TURKISH,
)

data class RememberedMistake(val pattern: String, val example: String, val count: Int)

/** What the partner remembers about the learner in one language; the learner can erase any of it. */
data class PartnerMemory(
    val level: ConversationLevel? = null,
    val facts: List<String> = emptyList(),
    val mistakes: List<RememberedMistake> = emptyList(),
    val nextFocus: String? = null,
    val sessions: Int = 0,
    /** The learner has never had a conversation (in any language): the first one costs no credits. */
    val firstConversationFree: Boolean = false,
) {
    val isEmpty: Boolean get() = facts.isEmpty() && mistakes.isEmpty() && level == null
}
