package feature.study.ui.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import components.PrimaryButton
import domain.word.model.ReviewSource
import domain.word.model.TodayPath
import domain.word.model.TodayPath.Step
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.completion_streak_days
import lexicon.resources.generated.resources.next_round
import lexicon.resources.generated.resources.today_catch_up_title
import lexicon.resources.generated.resources.today_day_n
import lexicon.resources.generated.resources.today_day_today
import lexicon.resources.generated.resources.today_done_title
import lexicon.resources.generated.resources.today_first_subtitle
import lexicon.resources.generated.resources.today_first_title
import lexicon.resources.generated.resources.today_minutes
import lexicon.resources.generated.resources.today_play
import lexicon.resources.generated.resources.today_round_size
import lexicon.resources.generated.resources.today_skip
import lexicon.resources.generated.resources.today_start
import lexicon.resources.generated.resources.today_step_meet
import lexicon.resources.generated.resources.today_step_meet_done
import lexicon.resources.generated.resources.today_step_meet_paused
import lexicon.resources.generated.resources.today_step_review
import lexicon.resources.generated.resources.today_step_review_done
import lexicon.resources.generated.resources.today_step_use
import lexicon.resources.generated.resources.today_step_use_done
import lexicon.resources.generated.resources.today_title
import lexicon.resources.generated.resources.today_tomorrow
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import theme.legible

private val StepDot = 32.dp
private val Connector = 2.dp

/**
 * The Study tab's hero: today as three steps (review, meet new words, use them) with one button that
 * always does the next thing. Day one gets a single "learn your first words" card instead, and a
 * finished day says so, with what tomorrow holds.
 */
@Composable
fun TodaySection(
    path: TodayPath,
    streak: Int?,
    /** Opens a review session: [ReviewSource.FirstSession] on day one, today's plan otherwise. */
    onStudy: (ReviewSource) -> Unit,
    onUse: () -> Unit,
    onSkipUse: () -> Unit,
    onChangePace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Theme.shapes.large))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = Theme.opacity.hover))
            .padding(Theme.spacing.heroPadding),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        when {
            path.isFirstDay -> FirstDay(path, onStart = { onStudy(ReviewSource.FirstSession) })
            path.isDayDone -> DayDone(path, streak)
            else -> {
                Header(stringResource(Res.string.today_title), streak)
                if (path.plan.isCatchingUp) CatchUpDays(path.plan.catchUpSchedule)
                Steps(path, onSkipUse)
                NextButton(path, onStudy = { onStudy(ReviewSource.DueCards) }, onUse = onUse)
                // The catch-up days above already say new words wait; this line is for the pace.
                PaceNote(catchUpDays = 0, path.plan.waiting, path.plan.pace, onChangePace)
            }
        }
    }
}

@Composable
private fun Header(title: String, streak: Int?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        streak?.takeIf { it > 0 }?.let { StreakPill(it) }
    }
}

@Composable
private fun StreakPill(days: Int) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(Theme.shapes.pill))
            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = Theme.opacity.focus))
            .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
        Icon(
            imageVector = Icons.Rounded.LocalFireDepartment,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(Theme.dimensions.iconSizeSmall),
        )
        Text(
            text = stringResource(Res.string.completion_streak_days, days),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.tertiary.legible(),
        )
    }
}

@Composable
private fun FirstDay(path: TodayPath, onStart: () -> Unit) {
    val count = minOf(path.plan.newToday, ReviewSource.FirstSession.SIZE)
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        Text(
            text = pluralStringResource(Res.plurals.today_first_title, count, count),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(Res.string.today_first_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    PrimaryButton(text = stringResource(Res.string.today_start), onClick = onStart)
}

@Composable
private fun DayDone(path: TodayPath, streak: Int?) {
    Header(stringResource(Res.string.today_done_title), streak)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        StepDot(Step.Done, Icons.Rounded.Check)
        Text(
            text = stringResource(Res.string.today_tomorrow, path.plan.reviewsTomorrow, path.plan.newTomorrow),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A long backlog as a few named days, so it reads as "a few light days", not one big number. */
@Composable
private fun CatchUpDays(schedule: List<Int>) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        Text(
            text = stringResource(Res.string.today_catch_up_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
            schedule.take(MaxCatchUpDays).forEachIndexed { index, words ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(Theme.shapes.medium))
                        .background(
                            if (index == 0) MaterialTheme.colorScheme.primary.copy(alpha = Theme.opacity.focus)
                            else MaterialTheme.colorScheme.surface,
                        )
                        .padding(Theme.spacing.sm),
                ) {
                    Text(
                        text = if (index == 0) {
                            stringResource(Res.string.today_day_today)
                        } else {
                            stringResource(Res.string.today_day_n, index + 1)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        text = words.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

private const val MaxCatchUpDays = 4

@Composable
private fun Steps(path: TodayPath, onSkipUse: () -> Unit) {
    val plan = path.plan
    Column {
        StepRow(
            status = path.review,
            icon = Icons.Rounded.Replay,
            title = if (path.review == Step.Done) {
                stringResource(Res.string.today_step_review_done)
            } else {
                pluralStringResource(Res.plurals.today_step_review, plan.reviews, plan.reviews)
            },
            minutes = path.reviewMinutes.takeIf { path.review != Step.Done },
            isLast = false,
        )
        StepRow(
            status = path.meet,
            icon = Icons.Rounded.AutoAwesome,
            title = when (path.meet) {
                Step.Done -> stringResource(Res.string.today_step_meet_done)
                Step.Paused -> stringResource(Res.string.today_step_meet_paused)
                else -> pluralStringResource(Res.plurals.today_step_meet, plan.newToday, plan.newToday)
            },
            minutes = path.meetMinutes.takeIf { path.meet == Step.Next || path.meet == Step.Later },
            isLast = false,
        )
        StepRow(
            status = path.use,
            icon = Icons.Rounded.SportsEsports,
            title = stringResource(
                if (path.use == Step.Done) Res.string.today_step_use_done else Res.string.today_step_use,
            ),
            minutes = TodayPath.USE_MINUTES.takeIf { path.use != Step.Done },
            isLast = true,
            trailing = if (path.use == Step.Next) {
                { TextButton(onClick = onSkipUse) { Text(stringResource(Res.string.today_skip)) } }
            } else {
                null
            },
        )
    }
}

@Composable
private fun StepRow(
    status: Step,
    icon: ImageVector,
    title: String,
    minutes: Int?,
    isLast: Boolean,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        // The dot and the line down to the next step make the three read as one path.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            StepDot(status, icon)
            if (!isLast) {
                Box(
                    Modifier
                        .width(Connector)
                        .weight(1f)
                        .background(
                            with(MaterialTheme.colorScheme) { if (status == Step.Done) secondary else outlineVariant },
                        ),
                )
            }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = Theme.spacing.sm, bottom = if (isLast) 0.dp else Theme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(top = Theme.spacing.xxs)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (status == Step.Next) FontWeight.Bold else FontWeight.Medium,
                    color = when (status) {
                        Step.Next -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                minutes?.takeIf { it > 0 }?.let {
                    Text(
                        text = stringResource(Res.string.today_minutes, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
private fun StepDot(status: Step, icon: ImageVector) {
    val (background, tint) = when (status) {
        Step.Done -> MaterialTheme.colorScheme.secondary to Color.White
        Step.Next -> MaterialTheme.colorScheme.primary to Color.White
        Step.Later, Step.Paused -> Color.Transparent to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .size(StepDot)
            .clip(CircleShape)
            .background(background)
            .then(
                if (status == Step.Later || status == Step.Paused) {
                    Modifier.border(Connector, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = when (status) {
                Step.Done -> Icons.Rounded.Check
                Step.Paused -> Icons.Rounded.Pause
                else -> icon
            },
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** One button that always does the next thing: the next round, then a game. */
@Composable
private fun NextButton(path: TodayPath, onStudy: () -> Unit, onUse: () -> Unit) {
    val words = path.plan.nextRoundSize
    when {
        words > 0 -> PrimaryButton(
            text = stringResource(if (path.plan.doneToday > 0) Res.string.next_round else Res.string.today_start),
            badge = pluralStringResource(Res.plurals.today_round_size, words, words, path.roundMinutes),
            onClick = onStudy,
        )
        path.use == Step.Next -> PrimaryButton(text = stringResource(Res.string.today_play), onClick = onUse)
    }
}
