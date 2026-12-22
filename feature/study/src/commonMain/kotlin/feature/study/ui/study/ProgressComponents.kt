package feature.study.ui.study

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import components.WordStage
import domain.word.model.LearningStage
import domain.word.model.ProgressStats
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.stage_known_description
import lexicon.resources.generated.resources.stage_learning_description
import lexicon.resources.generated.resources.stage_new_description
import lexicon.resources.generated.resources.stage_strong_description
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme

private val LearningStage.look: WordStage get() = WordStage.entries[ordinal]

private val LearningStage.description: StringResource
    get() = when (this) {
        LearningStage.NEW -> Res.string.stage_new_description
        LearningStage.LEARNING -> Res.string.stage_learning_description
        LearningStage.STRONG -> Res.string.stage_strong_description
        LearningStage.KNOWN -> Res.string.stage_known_description
    }

/**
 * Every learning stage in one card: a bar of where the words are, then a slim row per stage (tap to
 * browse its words, long-press for the tag choice).
 */
@Composable
fun LearningStagesList(
    stats: ProgressStats,
    onStageClick: (LearningStage, String) -> Unit,
    onStageLongClick: ((LearningStage, String) -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Theme.shapes.large))
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = Theme.spacing.sm),
    ) {
        if (stats.totalWords > 0) StageBar(stats)
        LearningStage.entries.forEach { stage ->
            StageRow(stage, stats.countFor(stage), onStageClick, onStageLongClick)
        }
    }
}

@Composable
private fun StageBar(stats: ProgressStats) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xs)
            .height(StageBarHeight)
            .clip(RoundedCornerShape(Theme.shapes.pill))
            .clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxxs),
    ) {
        LearningStage.entries.forEach { stage ->
            val count = stats.countFor(stage)
            if (count > 0) {
                Box(
                    Modifier
                        .weight(count.toFloat() / stats.totalWords)
                        .fillMaxHeight()
                        .background(stage.look.color),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StageRow(
    stage: LearningStage,
    count: Int,
    onStageClick: (LearningStage, String) -> Unit,
    onStageLongClick: ((LearningStage, String) -> Unit)?,
) {
    val name = stringResource(stage.look.label)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Theme.dimensions.touchTarget)
            .combinedClickable(
                enabled = count > 0,
                role = Role.Button,
                onClick = { onStageClick(stage, name) },
                onLongClick = onStageLongClick?.let { { it(stage, name) } },
            )
            .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        Box(Modifier.size(StageDotSize).clip(CircleShape).background(stage.look.color))
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (count > 0) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                text = stringResource(stage.description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (count > 0) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        if (count > 0) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(StageIconSize),
            )
        }
    }
}

private val StageBarHeight = 10.dp
private val StageIconSize = 20.dp
private val StageDotSize = 12.dp
