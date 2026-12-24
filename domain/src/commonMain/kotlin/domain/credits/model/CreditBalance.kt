package domain.credits.model

/** Something that spends AI credits. Mirrors the server's action names. */
enum class CreditAction {
    PHOTO_EXTRACTION,
    AI_SUGGESTION,
    TEXT_TRANSLATION,

    /** A photo extraction with the learner's own instructions. */
    PHOTO_EXTRACTION_GUIDED,

    /** AI suggestions with the learner's own instructions. */
    AI_SUGGESTION_GUIDED,

    /** A block of voice-conversation turns: starting one, or "keep talking". */
    CONVERSATION_BLOCK,

    /** One example sentence for a saved word. */
    EXAMPLE_SENTENCE,
}

/** The plan a monthly allowance is sized for. */
enum class CreditTier { FREE, TRIAL, PREMIUM }

/** Credits for studying: [credits] for a day with a finished review round, up to [monthlyLimit] a month. */
data class StudyReward(
    val credits: Int,
    val earnedToday: Boolean,
    val earnedThisMonth: Int,
    val monthlyLimit: Int,
) {
    val canEarnToday: Boolean get() = !earnedToday && earnedThisMonth + credits <= monthlyLimit
}

/**
 * The signed-in user's AI credits, as the server last reported them. The server is the only
 * authority: this is for display and for skipping a request that would be refused anyway.
 *
 * Costs and allowances come from the server too, so pricing changes need no app release.
 */
data class CreditBalance(
    /** Monthly allowance left; restored in full (never rolled over) at [periodEndsAtMillis]. */
    val allowanceRemaining: Int,
    val monthlyAllowance: Int,
    /** Signup bonus and grants; never expires. */
    val bonusBalance: Int,
    val periodEndsAtMillis: Long?,
    val tier: CreditTier,
    val costs: Map<CreditAction, Int>,
    val monthlyAllowances: Map<CreditTier, Int>,
    /** Null when studying earns nothing (switched off, or an older server). */
    val studyReward: StudyReward? = null,
) {
    val balance: Int get() = allowanceRemaining + bonusBalance

    /** An action the server didn't price is free. */
    fun costOf(action: CreditAction): Int = costs[action] ?: 0

    fun canAfford(action: CreditAction): Boolean = balance >= costOf(action)

    /** What premium includes per month, for upgrade prompts; null if the server didn't say. */
    val premiumMonthlyAllowance: Int? get() = monthlyAllowances[CreditTier.PREMIUM]

    /** How often a premium month pays for [action] if nothing else is used; null when free or unknown. */
    fun premiumUsesOf(action: CreditAction): Int? {
        val cost = costOf(action)
        return if (cost > 0) premiumMonthlyAllowance?.div(cost) else null
    }
}
