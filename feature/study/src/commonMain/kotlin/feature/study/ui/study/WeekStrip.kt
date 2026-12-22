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
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import lexicon.resources.generated.resources.Res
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
private const val WEEK = 7

/** The last seven days ending today; the streak's days are filled, today ringed until it is done. */
@Composable
internal fun WeekStrip(streak: Int, doneToday: Boolean, modifier: Modifier = Modifier) {
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    Row(
        modifier = modifier.clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs, Alignment.CenterHorizontally),
    ) {
        for (back in WEEK - 1 downTo 0) {
            val day = today.minus(DatePeriod(days = back))
            // Until today is done, the streak still ends yesterday.
            val filled = if (doneToday) back < streak else back in 1..streak
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
            ) {
                Box(
                    modifier = Modifier
                        .size(DaySize)
                        .clip(CircleShape)
                        .background(
                            with(MaterialTheme.colorScheme) { if (filled) primary else surfaceVariant },
                        )
                        .then(
                            if (back == 0) {
                                Modifier.border(2.dp, MaterialTheme.colorScheme.secondary, CircleShape)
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
