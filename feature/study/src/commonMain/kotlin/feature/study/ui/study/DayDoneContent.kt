package feature.study.ui.study

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import components.PrimaryButton
import components.animation.ConfettiOverlay
import components.animation.rememberAnimatedCounter
import components.sheet.SheetTextButton
import domain.credits.model.StudyReward
import domain.word.model.DailyPlan
import kotlinx.datetime.LocalDate
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.completion_streak_days
import lexicon.resources.generated.resources.done
import lexicon.resources.generated.resources.paywall_after_win
import lexicon.resources.generated.resources.reminder_time_pick
import lexicon.resources.generated.resources.today_done_title
import lexicon.resources.generated.resources.today_tomorrow
import lexicon.resources.generated.resources.today_words_known
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import theme.legible

private val BadgeSize = 64.dp
private val BadgeIconSize = 36.dp

/**
 * The moment a day's path is finished, shown once a day: what was done, the last seven days as a
 * strip (the streak's days filled), and what tomorrow holds, so stopping now feels like finishing.
 * One quiet link at most: [onSeePremium] on milestone days, else [onPickReminderTime] until a time is set.
 */
@Composable
fun DayDoneContent(
    plan: DailyPlan?,
    streak: Int?,
    coveredDays: List<LocalDate>,
    knownWords: Int,
    reward: StudyReward?,
    onClose: () -> Unit,
    onSeePremium: (() -> Unit)? = null,
    onPickReminderTime: (() -> Unit)? = null,
) {
    Box {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Theme.spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        ) {
            Box(
                modifier = Modifier.size(BadgeSize).clip(CircleShape).background(MaterialTheme.colorScheme.secondary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(BadgeIconSize))
            }
            Text(
                text = stringResource(Res.string.today_done_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            streak?.takeIf { it > 0 }?.let { days ->
                // Rolls from yesterday's count to today's.
                var target by remember { mutableIntStateOf(days - 1) }
                LaunchedEffect(days) { target = days }
                Text(
                    text = stringResource(Res.string.completion_streak_days, rememberAnimatedCounter(target)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.tertiary.legible(),
                )
            }
            StudyRewardEarned(reward)
            WeekStrip(streak = streak ?: 1, coveredDays = coveredDays, doneToday = true)
            if (knownWords > 0) {
                Text(
                    text = pluralStringResource(Res.plurals.today_words_known, knownWords, knownWords),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Theme.colors.stageKnown.legible(),
                )
            }
            plan?.let {
                Text(
                    text = stringResource(Res.string.today_tomorrow, it.reviewsTomorrow, it.newTomorrow),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            PrimaryButton(text = stringResource(Res.string.done), onClick = onClose)
            when {
                onSeePremium != null ->
                    SheetTextButton(text = stringResource(Res.string.paywall_after_win), onClick = onSeePremium)
                onPickReminderTime != null ->
                    SheetTextButton(text = stringResource(Res.string.reminder_time_pick), onClick = onPickReminderTime)
            }
        }
        ConfettiOverlay(modifier = Modifier.matchParentSize())
    }
}
