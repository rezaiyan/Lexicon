package domain.onboarding.model

/** What someone learned before signing in. */
data class GuestProgress(
    /** Every word they have, the learning-language side, in the order they were added. */
    val words: List<String>,
    val reviewedToday: Int,
)
