package feature.study.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import components.StreakFlame
import feature.study.util.greetingFor
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.completion_streak_days
import lexicon.resources.generated.resources.today_day_done
import lexicon.resources.generated.resources.today_start_streak
import org.jetbrains.compose.resources.stringResource
import theme.Theme

/**
 * Names the state of the day ("Good morning", "Day done") with the streak beside it. No streak yet:
 * the flame moves under the title and invites one. Null [streak] (offline) shows no flame at all.
 */
@Composable
fun TodayHeader(isDayDone: Boolean, streak: Int?, actions: @Composable RowScope.() -> Unit = {}) {
    val hour = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).hour }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = Theme.spacing.xs, bottom = Theme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
        Row(
            modifier = Modifier.heightIn(min = Theme.dimensions.touchTarget),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(if (isDayDone) Res.string.today_day_done else greetingFor(hour)),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            actions()
            if (streak != null && streak > 0) {
                val label = stringResource(Res.string.completion_streak_days, streak)
                StreakFlame(
                    text = streak.toString(),
                    lit = true,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = label },
                )
            }
        }
        if (streak == 0) StreakFlame(stringResource(Res.string.today_start_streak), lit = false)
    }
}
