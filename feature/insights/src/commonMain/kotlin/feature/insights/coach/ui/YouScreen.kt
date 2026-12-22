package feature.insights.coach.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import components.GroupedRow
import components.GroupedSection
import components.SectionHeader
import components.scaffold.ActionIconConfig
import components.scaffold.LexiconColumn
import domain.word.model.ReviewSource
import events.OnEvents
import feature.insights.coach.InsightsCoachEffect
import feature.insights.coach.InsightsCoachState
import feature.insights.coach.InsightsCoachViewModel
import feature.insights.coach.UpdatedAgo
import feature.insights.coach.model.CoachCardUi
import feature.support.SupportBadgeViewModel
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.insights_coach_updated_days
import lexicon.resources.generated.resources.insights_coach_updated_hours
import lexicon.resources.generated.resources.insights_coach_updated_just_now
import lexicon.resources.generated.resources.insights_coach_updated_minutes
import lexicon.resources.generated.resources.insights_coach_welcome_action
import lexicon.resources.generated.resources.insights_coach_welcome_body
import lexicon.resources.generated.resources.insights_coach_welcome_title
import lexicon.resources.generated.resources.insights_coming_up
import lexicon.resources.generated.resources.insights_offline
import lexicon.resources.generated.resources.leaderboard
import lexicon.resources.generated.resources.retry
import lexicon.resources.generated.resources.settings
import lexicon.resources.generated.resources.you_leaderboard_line
import lexicon.resources.generated.resources.you_tab
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import theme.Theme

/**
 * You tab: words known as the headline, then the streak and week, one tip worth acting on, what is
 * coming up, and the ways to the leaderboard and the account. Words and forecast are local, so they
 * show offline.
 */
@Composable
internal fun YouScreen(
    onStartReview: (ReviewSource) -> Unit,
    onStartWordRush: () -> Unit,
    onShowLeaderboard: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onReminderEnabled: () -> Unit,
    connectionNotice: @Composable () -> Unit,
    account: @Composable () -> Unit,
) {
    val viewModel = koinViewModel<InsightsCoachViewModel>()
    val state by viewModel.state()
    val supportUnread by koinViewModel<SupportBadgeViewModel>().state()

    // Refresh every time the tab is shown; cached content renders immediately.
    LaunchedEffect(Unit) { viewModel.refresh() }

    OnEvents(viewModel.effects) { effect ->
        when (effect) {
            is InsightsCoachEffect.StartReview -> onStartReview(effect.source)
            InsightsCoachEffect.StartWordRush -> onStartWordRush()
            InsightsCoachEffect.OpenNotificationSettings -> onOpenNotificationSettings()
            InsightsCoachEffect.ReminderEnabled -> onReminderEnabled()
        }
    }

    LexiconColumn(
        title = stringResource(Res.string.you_tab),
        actionIcon1 = ActionIconConfig(
            icon = Icons.Rounded.Settings,
            contentDescription = stringResource(Res.string.settings),
            onClick = onOpenSettings,
            size = Theme.dimensions.iconSize,
            showBadge = supportUnread.onSettings,
        ),
    ) {
        YouContent(
            state = state,
            onRetry = viewModel::refresh,
            onAction = viewModel::onCoachAction,
            onDismiss = viewModel::dismissCard,
            onReviewDueNow = viewModel::reviewDueNow,
            onShowLeaderboard = onShowLeaderboard,
            connectionNotice = connectionNotice,
            account = account,
        )
    }
}

@Composable
internal fun YouContent(
    state: InsightsCoachState,
    onRetry: () -> Unit,
    onAction: (CoachCardUi) -> Unit,
    onDismiss: (CoachCardUi) -> Unit,
    onReviewDueNow: () -> Unit,
    onShowLeaderboard: () -> Unit,
    connectionNotice: @Composable () -> Unit,
    account: @Composable () -> Unit,
) {
    val content = state.content
    Column(
        modifier = Modifier.padding(top = Theme.spacing.xs, bottom = Theme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        connectionNotice()
        state.stages?.let { WordsKnownCard(it) }
        state.updatedAgo?.takeIf { state.isStale }?.let { UpdatedAgoLabel(it) }
        when {
            // No reviews yet: nothing to summarise, but the words and forecast already apply.
            content?.isNewUser == true -> WelcomeCard(onReviewDueNow)
            content != null -> WeekCard(content.hero)
            state.error != null -> OfflineNotice(onRetry)
            else -> HeroPlaceholder()
        }
        // One tip at a time; hiding it brings up the next. A new learner's step is the welcome card.
        content?.takeUnless { it.isNewUser }?.coach?.firstOrNull()?.let { card ->
            CoachCardItem(card, onAction, onDismiss)
        }
        state.forecast?.takeIf { state.stages != null }?.let { forecast ->
            Section(stringResource(Res.string.insights_coming_up)) {
                // The welcome card already offers the first review
                ForecastSection(forecast, onReviewDueNow, showReviewNow = content?.isNewUser != true)
            }
        }
        GroupedSection(title = null) {
            GroupedRow(
                title = stringResource(Res.string.leaderboard),
                subtitle = stringResource(Res.string.you_leaderboard_line),
                icon = Icons.Rounded.EmojiEvents,
                onClick = onShowLeaderboard,
            )
            account()
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.padding(top = Theme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sectionHeaderGap),
    ) {
        SectionHeader(title = title)
        content()
    }
}

/** Plain raised panel shared by the Insights blocks. */
@Composable
internal fun InsightsPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Theme.shapes.large),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(Theme.spacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
            content = content,
        )
    }
}

@Composable
private fun HeroPlaceholder() {
    InsightsPanel {
        Box(Modifier.fillMaxWidth().height(Theme.dimensions.profilePictureSize), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    }
}

/** Shown in place of the week summary when it can't load; local blocks below still work. */
@Composable
private fun OfflineNotice(onRetry: () -> Unit) {
    InsightsPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.insights_offline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) { Text(stringResource(Res.string.retry)) }
        }
    }
}

@Composable
private fun UpdatedAgoLabel(ago: UpdatedAgo) {
    val text = when (ago) {
        UpdatedAgo.JustNow -> stringResource(Res.string.insights_coach_updated_just_now)
        is UpdatedAgo.Minutes -> stringResource(Res.string.insights_coach_updated_minutes, ago.value)
        is UpdatedAgo.Hours -> stringResource(Res.string.insights_coach_updated_hours, ago.value)
        is UpdatedAgo.Days -> stringResource(Res.string.insights_coach_updated_days, ago.value)
    }
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun WelcomeCard(onStartFirstReview: () -> Unit) {
    InsightsPanel {
        Text(
            text = stringResource(Res.string.insights_coach_welcome_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stringResource(Res.string.insights_coach_welcome_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onStartFirstReview) { Text(stringResource(Res.string.insights_coach_welcome_action)) }
    }
}
