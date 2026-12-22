package feature.insights.coach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import components.StageBar
import components.StatNumber
import components.WordStage
import feature.insights.coach.InsightsUiMapper
import feature.insights.coach.model.StagesUi
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.you_all_words
import lexicon.resources.generated.resources.you_next_milestone
import lexicon.resources.generated.resources.you_words_known
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import theme.legible

private val LegendDotSize = 8.dp

/** The number learning is for: words known, the next round number, and where the rest stands. */
@Composable
internal fun WordsKnownCard(stages: StagesUi) {
    val known = Theme.colors.stageKnown
    val milestone = InsightsUiMapper.nextMilestone(stages.known)
    InsightsPanel {
        Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            StatNumber(value = stages.known, color = known.legible(), modifier = Modifier.alignByBaseline())
            Column(Modifier.weight(1f).alignByBaseline()) {
                Text(
                    text = pluralStringResource(Res.plurals.you_words_known, stages.known),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (milestone != null) {
                    Text(
                        text = stringResource(Res.string.you_next_milestone, milestone - stages.known, milestone),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (milestone != null) MilestoneBar(stages.known.toFloat() / milestone, known)
        Text(
            text = pluralStringResource(Res.plurals.you_all_words, stages.total, stages.total),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = Theme.spacing.sm),
        )
        val counts = listOf(stages.new, stages.learning, stages.strong, stages.known)
        StageBar(counts)
        Row(Modifier.fillMaxWidth()) {
            WordStage.entries.forEach { StageLegend(it, counts[it.ordinal], Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun MilestoneBar(fraction: Float, color: Color) {
    val shape = RoundedCornerShape(Theme.shapes.pill)
    Box(
        Modifier
            .fillMaxWidth()
            .height(Theme.dimensions.progressBarHeight)
            .clip(shape)
            .background(MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(shape).background(color))
    }
}

@Composable
private fun StageLegend(stage: WordStage, count: Int, modifier: Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxxs)) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
        ) {
            Box(Modifier.size(LegendDotSize).background(stage.color, CircleShape))
            Text(
                text = stringResource(stage.label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
