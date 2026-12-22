package feature.leaderboard.model

import androidx.compose.runtime.Immutable
import core.common.UiState

/** Number of top entries highlighted on the podium. */
internal const val PODIUM_SIZE = 3

/** Learners shown above and below the user before the top of the board. */
private const val NEIGHBOURS = 2

/** A shorter board shows everyone at a glance, so nobody is picked out twice. */
private const val MIN_BOARD_FOR_AROUND = 7

@Immutable
data class LeaderboardState(
    val content: UiState<LeaderboardUiData> = UiState.Loading,
    /** True while a refresh runs on top of already loaded content. */
    val isRefreshing: Boolean = false,
    /** True when the last refresh failed and stale content is shown. */
    val refreshFailed: Boolean = false,
)

@Immutable
data class LeaderboardUiData(
    /** Top three entries, shown on the podium. Empty when fewer than three people are ranked. */
    val podium: List<LeaderboardEntryUiModel>,
    /** Entries shown as rows below the podium. */
    val rows: List<LeaderboardEntryUiModel>,
    /** The current user's entry, or null when they are not ranked yet. */
    val userEntry: LeaderboardEntryUiModel?,
    /** Index of the current user's row in [rows], or null when the row is not in the list. */
    val userRowIndex: Int?,
    /** The closest entry ranked above the current user: the next person to overtake. */
    val nextUp: LeaderboardEntryUiModel?,
) {
    /** The user's row with the learners right above and below it; empty when they are on the podium or not listed. */
    val around: List<LeaderboardEntryUiModel> = userRowIndex?.let { index ->
        val all = podium + rows
        val me = podium.size + index
        if (all.size < MIN_BOARD_FOR_AROUND) return@let null
        all.subList((me - NEIGHBOURS).coerceAtLeast(0), (me + NEIGHBOURS + 1).coerceAtMost(all.size))
    }.orEmpty()

    val isEmpty: Boolean get() = podium.isEmpty() && rows.isEmpty()
}

@Immutable
data class LeaderboardEntryUiModel(
    val rank: Int,
    val displayName: String,
    val currentStreak: Int,
    val longestStreak: Int,
    val masteredWords: Int,
    val isCurrentUser: Boolean,
    val profileImageUrl: String? = null
)
