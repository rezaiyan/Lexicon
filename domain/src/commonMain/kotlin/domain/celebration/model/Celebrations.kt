package domain.celebration.model

/** What the learner was already shown, and whether they want these moments at all. */
data class CelebrationPrefs(
    val enabled: Boolean = true,
    val topMilestone: Int = 0,
    /** Monday (ISO date) of the last week whose recap was opened or dismissed. */
    val recapSeenWeek: String? = null,
)

/** Numbers of known words worth stopping for. */
object KnownWordMilestones {
    val STEPS = listOf(10, 50, 100, 250, 500, 1_000)

    /**
     * The highest step passed going from [before] to [now] known words. A word that slipped and came
     * back doesn't bring back a step already celebrated ([top]).
     */
    fun passed(before: Int, now: Int, top: Int): Int? = STEPS.lastOrNull { it in (before + 1)..now && it > top }
}
