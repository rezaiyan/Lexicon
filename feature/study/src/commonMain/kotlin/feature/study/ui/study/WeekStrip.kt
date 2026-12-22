package feature.study.ui.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.streak_day_covered
import lexicon.resources.generated.resources.weekday_initial_1
import lexicon.resources.generated.resources.weekday_initial_2
import lexicon.resources.generated.resources.weekday_initial_3
import lexicon.resources.generated.resources.weekday_initial_4
import lexicon.resources.generated.resources.weekday_initial_5
import lexicon.resources.generated.resources.weekday_initial_6
import lexicon.resources.generated.resources.weekday_initial_7
import org.jetbrains.compose.resources.stringResource
import theme.Theme

private val DaySize = 34.dp
private val MarkSize = 16.dp
private const val WEEK = 7

enum class StreakDay { Studied, Covered, Open }

/**
 * The last seven days, today last. The streak's days are filled walking back from today, or from
 * yesterday until today is done; days it survived without studying are [StreakDay.Covered].
 */
fun streakWeek(streak: Int, coveredDays: List<LocalDate>, doneToday: Boolean, today: LocalDate): List<StreakDay> {
    var left = streak
    return (0 until WEEK).map { back ->
        when {
            back == 0 && !doneToday -> StreakDay.Open
            left > 0 && today.minus(DatePeriod(days = back)) in coveredDays -> StreakDay.Covered
            left > 0 -> StreakDay.Studied.also { left-- }
            else -> StreakDay.Open
        }
    }.reversed()
}

/** [streakWeek] as a strip, today ringed until it is done, and a plain word about a covered day. */
@Composable
internal fun WeekStrip(streak: Int, coveredDays: List<LocalDate>, doneToday: Boolean, modifier: Modifier = Modifier) {
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val week = remember(streak, coveredDays, doneToday) { streakWeek(streak, coveredDays, doneToday, today) }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        Row(
            modifier = Modifier.clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs, Alignment.CenterHorizontally),
        ) {
            week.forEachIndexed { index, state ->
                val day = today.minus(DatePeriod(days = WEEK - 1 - index))
                DayMark(state, isToday = index == WEEK - 1, initial = weekdayInitial(day.dayOfWeek.ordinal + 1))
            }
        }
        if (StreakDay.Covered in week) {
            Text(
                text = stringResource(Res.string.streak_day_covered),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DayMark(state: StreakDay, isToday: Boolean, initial: String) {
    val colors = MaterialTheme.colorScheme
    val ring = when {
        isToday -> colors.secondary
        state == StreakDay.Covered -> colors.primary
        else -> Color.Transparent
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
        Box(
            modifier = Modifier
                .size(DaySize)
                .clip(CircleShape)
                .background(if (state == StreakDay.Studied) colors.primary else colors.surfaceVariant)
                .border(2.dp, ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            when (state) {
                StreakDay.Studied -> Icon(Icons.Rounded.Check, null, Modifier.size(MarkSize), Color.White)
                // Kept, but not studied: hollow where the others are filled
                StreakDay.Covered -> Icon(Icons.Rounded.Remove, null, Modifier.size(MarkSize), colors.primary)
                StreakDay.Open -> Unit
            }
        }
        Text(text = initial, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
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
