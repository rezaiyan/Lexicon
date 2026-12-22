package feature.insights.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import domain.word.model.ReviewSource
import feature.insights.coach.ui.YouScreen
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The You tab. Keeps the old route name: a back stack saved before an update must still restore. */
@Serializable
@SerialName("feature.insights.navigation.InsightsRoute")
data object YouRoute

/** Sessions, the leaderboard, settings and the account live elsewhere, so You reaches them through these. */
@Suppress("LongParameterList") // one callback per way out of the tab
fun NavGraphBuilder.youGraph(
    onStartReview: (ReviewSource) -> Unit,
    onStartWordRush: () -> Unit,
    onShowLeaderboard: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigateToNotificationSettings: () -> Unit,
    onReminderEnabled: () -> Unit,
    connectionNotice: @Composable () -> Unit,
    account: @Composable () -> Unit,
) {
    composable<YouRoute> {
        YouScreen(
            onStartReview = onStartReview,
            onStartWordRush = onStartWordRush,
            onShowLeaderboard = onShowLeaderboard,
            onOpenSettings = onOpenSettings,
            onOpenNotificationSettings = onNavigateToNotificationSettings,
            onReminderEnabled = onReminderEnabled,
            connectionNotice = connectionNotice,
            account = account,
        )
    }
}
