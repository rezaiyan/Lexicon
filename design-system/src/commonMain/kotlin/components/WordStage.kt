package components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.stage_known
import lexicon.resources.generated.resources.stage_learning
import lexicon.resources.generated.resources.stage_new
import lexicon.resources.generated.resources.stage_strong
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import theme.legible

/**
 * How each of a word's four stages looks and reads, everywhere. Same order as the domain's
 * `LearningStage`, so callers map with `WordStage.entries[stage.ordinal]`.
 */
enum class WordStage(val label: StringResource) {
    New(Res.string.stage_new),
    Learning(Res.string.stage_learning),
    Strong(Res.string.stage_strong),
    Known(Res.string.stage_known);

    val color: Color
        @Composable
        @ReadOnlyComposable
        get() = when (this) {
            New -> Theme.colors.stageNew
            Learning -> Theme.colors.stageLearning
            Strong -> Theme.colors.stageStrong
            Known -> Theme.colors.stageKnown
        }
}

private val MeterStepWidth = 9.dp
private val MeterStepHeight = 5.dp
private val MeterGap = 3.dp
private const val METER_STEPS = 6

/** A word's strength: six small steps, filled up to [level], in its stage's colour. Decorative. */
@Composable
fun StageMeter(level: Int, stage: WordStage, modifier: Modifier = Modifier) {
    val empty = MaterialTheme.colorScheme.outlineVariant
    val filled = stage.color
    val spec = tween<Color>(Theme.motion.durationMedium)
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(MeterGap)) {
        repeat(METER_STEPS) { step ->
            val color by animateColorAsState(if (step < level) filled else empty, spec, label = "meterStep")
            Box(
                Modifier
                    .size(width = MeterStepWidth, height = MeterStepHeight)
                    .clip(RoundedCornerShape(Theme.shapes.pill))
                    .background(color),
            )
        }
    }
}

/** [StageMeter] with the stage's name: the one badge for where a word stands. */
@Composable
fun StageBadge(level: Int, stage: WordStage, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        StageMeter(level, stage)
        Text(
            text = stringResource(stage.label),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = when (stage) {
                WordStage.New, WordStage.Learning -> MaterialTheme.colorScheme.onSurfaceVariant
                WordStage.Strong, WordStage.Known -> stage.color.legible()
            },
            maxLines = 1,
        )
    }
}

private val StageBarHeight = 10.dp

/** Where a whole library stands: one bar split by stage. [counts] follows the order of [WordStage]. */
@Composable
fun StageBar(counts: List<Int>, modifier: Modifier = Modifier) {
    val label = WordStage.entries.map { stringResource(it.label) }.zip(counts) { name, count -> "$name $count" }
        .joinToString()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(StageBarHeight)
            .clip(RoundedCornerShape(Theme.shapes.pill))
            .clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxxs),
    ) {
        WordStage.entries.forEach { stage ->
            val count = counts.getOrElse(stage.ordinal) { 0 }
            if (count > 0) Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(stage.color))
        }
    }
}
