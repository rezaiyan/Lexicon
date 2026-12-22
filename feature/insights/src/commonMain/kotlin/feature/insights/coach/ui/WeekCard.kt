package feature.insights.coach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import feature.insights.coach.model.DayDotUi
import feature.insights.coach.model.HeroUi
import feature.insights.coach.model.StatUi
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.insights_coach_accuracy
import lexicon.resources.generated.resources.insights_coach_accuracy_locked
import lexicon.resources.generated.resources.insights_coach_leveled_up
import lexicon.resources.generated.resources.insights_coach_reviews
import lexicon.resources.generated.resources.today_start_streak
import lexicon.resources.generated.resources.you_streak
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme

/** The streak and this week: a dot per day, then the week's three numbers with their change. */
@Composable
internal fun WeekCard(hero: HeroUi) {
    InsightsPanel {
        Text(
            text = if (hero.streak > 0) {
                pluralStringResource(Res.plurals.you_streak, hero.streak, hero.streak)
            } else {
                stringResource(Res.string.today_start_streak)
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        WeekDots(hero.week)
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            HeroStat(stringResource(Res.string.insights_coach_reviews), hero.reviews, Modifier.weight(1f))
            val accuracy = hero.accuracy
            if (accuracy != null) {
                HeroStat(stringResource(Res.string.insights_coach_accuracy), accuracy, Modifier.weight(1f))
            } else {
                LockedStat(stringResource(Res.string.insights_coach_accuracy), Modifier.weight(1f))
            }
            HeroStat(stringResource(Res.string.insights_coach_leveled_up), hero.leveledUp, Modifier.weight(1f))
        }
    }
}

@Composable
private fun HeroStat(label: String, stat: StatUi, modifier: Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxxs)) {
        Text(
            text = stat.value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ChangeLabel(stat)
    }
}

@Composable
private fun LockedStat(label: String, modifier: Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxxs)) {
        Text(
            text = "—",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = stringResource(Res.string.insights_coach_accuracy_locked),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WeekDots(week: List<DayDotUi>) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        week.forEach { day -> DayDot(day) }
    }
}

@Composable
private fun DayDot(day: DayDotUi) {
    val label = weekdayInitial(day.isoDay)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxxs),
        modifier = Modifier.semantics { contentDescription = "$label ${day.reviews}" },
    ) {
        val fill = when {
            day.reviews > 0 -> MaterialTheme.colorScheme.primary
            // outlineVariant, not surfaceVariant: the latter vanishes on the tinted hero card in light theme.
            day.isFuture -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = Theme.opacity.overlay)
            else -> MaterialTheme.colorScheme.outlineVariant
        }
        Box(
            Modifier
                .size(Theme.dimensions.iconSize)
                .clip(CircleShape)
                .background(fill)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (day.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
