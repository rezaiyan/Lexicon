package feature.study.ui.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import components.animation.ConfettiOverlay
import domain.word.model.DailyPlan
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.completion_streak_days
import lexicon.resources.generated.resources.done
import lexicon.resources.generated.resources.today_done_title
import lexicon.resources.generated.resources.today_tomorrow
import lexicon.resources.generated.resources.weekday_initial_1
import lexicon.resources.generated.resources.weekday_initial_2
import lexicon.resources.generated.resources.weekday_initial_3
import lexicon.resources.generated.resources.weekday_initial_4
import lexicon.resources.generated.resources.weekday_initial_5
import lexicon.resources.generated.resources.weekday_initial_6
import lexicon.resources.generated.resources.weekday_initial_7
import org.jetbrains.compose.resources.stringResource
import theme.AppColors
import theme.Theme
import kotlin.time.Clock
import theme.legible

private val BadgeSize = 64.dp
private val DaySize = 34.dp
private val BadgeIconSize = 36.dp
private const val WEEK = 7

/**
 * The moment a day's path is finished, shown once a day: what was done, the last seven days as a
 * strip (the streak's days filled), and what tomorrow holds, so stopping now feels like finishing.
 */
@Composable
fun DayDoneContent(plan: DailyPlan?, streak: Int?, onClose: () -> Unit) {
    Box {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Theme.spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        ) {
            Box(
                modifier = Modifier.size(BadgeSize).clip(CircleShape).background(AppColors.secondary),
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
            streak?.takeIf { it > 0 }?.let {
                Text(
                    text = stringResource(Res.string.completion_streak_days, it),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppColors.tertiary.legible(),
                )
            }
            WeekStrip(filledDays = streak ?: 1)
            plan?.let {
                Text(
                    text = stringResource(Res.string.today_tomorrow, it.reviewsTomorrow, it.newTomorrow),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().heightIn(min = Theme.dimensions.touchTarget),
                shape = RoundedCornerShape(Theme.shapes.pill),
            ) {
                Text(stringResource(Res.string.done), fontWeight = FontWeight.Bold)
            }
        }
        ConfettiOverlay(modifier = Modifier.matchParentSize())
    }
}

/** The last seven days ending today; the streak's days are filled, today ringed. */
@Composable
private fun WeekStrip(filledDays: Int) {
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    Row(
        modifier = Modifier.clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        for (back in WEEK - 1 downTo 0) {
            val day = today.minus(DatePeriod(days = back))
            val filled = back < filledDays
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
            ) {
                Box(
                    modifier = Modifier
                        .size(DaySize)
                        .clip(CircleShape)
                        .background(if (filled) AppColors.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .then(
                            if (back == 0) {
                                Modifier.border(2.dp, AppColors.secondary, CircleShape)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (filled) {
                        Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                Text(
                    text = weekdayInitial(day.dayOfWeek.ordinal + 1),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun weekdayInitial(isoDay: Int): String = stringResource(
    when (isoDay) {
        1 -> Res.string.weekday_initial_1
        2 -> Res.string.weekday_initial_2
        3 -> Res.string.weekday_initial_3
        4 -> Res.string.weekday_initial_4
        5 -> Res.string.weekday_initial_5
        6 -> Res.string.weekday_initial_6
        else -> Res.string.weekday_initial_7
    }
)
