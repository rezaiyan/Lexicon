package feature.study.ui.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import domain.word.model.LearningStage
import domain.word.model.ProgressStats
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import theme.AppColors
import theme.Theme
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.level_0_description
import lexicon.resources.generated.resources.level_0_fresh
import lexicon.resources.generated.resources.level_1_description
import lexicon.resources.generated.resources.level_1_learning
import lexicon.resources.generated.resources.level_2_description
import lexicon.resources.generated.resources.level_2_familiar
import lexicon.resources.generated.resources.level_3_building
import lexicon.resources.generated.resources.level_3_description
import lexicon.resources.generated.resources.level_4_almost
import lexicon.resources.generated.resources.level_4_description
import lexicon.resources.generated.resources.level_5_description
import lexicon.resources.generated.resources.level_5_strong
import lexicon.resources.generated.resources.level_6_description
import lexicon.resources.generated.resources.level_6_mastered
import theme.legible

private const val STAGE_DESCRIPTION_SEPARATOR = "•"

private data class StageStyle(
    val stage: LearningStage,
    val nameResId: StringResource,
    val descriptionResId: StringResource,
    val icon: ImageVector,
    val color: Color,
)

private val StageStyles = listOf(
    StageStyle(
        LearningStage.LEVEL_0_FRESH,
        Res.string.level_0_fresh,
        Res.string.level_0_description,
        Icons.Rounded.Lightbulb,
        AppColors.novice,
    ),
    StageStyle(
        LearningStage.LEVEL_1_LEARNING,
        Res.string.level_1_learning,
        Res.string.level_1_description,
        Icons.Rounded.MenuBook,
        AppColors.apprentice,
    ),
    StageStyle(
        LearningStage.LEVEL_2_FAMILIAR,
        Res.string.level_2_familiar,
        Res.string.level_2_description,
        Icons.Rounded.AutoAwesome,
        AppColors.apprentice,
    ),
    StageStyle(
        LearningStage.LEVEL_3_BUILDING,
        Res.string.level_3_building,
        Res.string.level_3_description,
        Icons.Rounded.TrendingUp,
        AppColors.adept,
    ),
    StageStyle(
        LearningStage.LEVEL_4_ALMOST,
        Res.string.level_4_almost,
        Res.string.level_4_description,
        Icons.Rounded.Verified,
        AppColors.adept,
    ),
    StageStyle(
        LearningStage.LEVEL_5_STRONG,
        Res.string.level_5_strong,
        Res.string.level_5_description,
        Icons.Rounded.Star,
        AppColors.master,
    ),
    StageStyle(
        LearningStage.LEVEL_6_MASTERED,
        Res.string.level_6_mastered,
        Res.string.level_6_description,
        Icons.Rounded.EmojiEvents,
        AppColors.master,
    ),
)

/**
 * Every learning stage in one card: a bar of where the words are, then a slim row per stage (tap to
 * browse its words, long-press for the tag choice). With [showEmptyStages] off, empty stages are left out.
 */
@Composable
fun LearningStagesList(
    stats: ProgressStats,
    onStageClick: (LearningStage, String) -> Unit,
    onStageLongClick: ((LearningStage, String) -> Unit)? = null,
    showEmptyStages: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Theme.shapes.large))
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = Theme.spacing.sm),
    ) {
        if (stats.totalWords > 0) StageBar(stats)
        StageStyles.forEach { style ->
            val count = stats.countFor(style.stage)
            if (count == 0 && !showEmptyStages) return@forEach
            key(style.stage) { StageRow(style, count, onStageClick, onStageLongClick) }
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
        StageStyles.forEach { style ->
            val count = stats.countFor(style.stage)
            if (count > 0) {
                Box(
                    Modifier
                        .weight(count.toFloat() / stats.totalWords)
                        .fillMaxHeight()
                        .background(style.color),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StageRow(
    style: StageStyle,
    count: Int,
    onStageClick: (LearningStage, String) -> Unit,
    onStageLongClick: ((LearningStage, String) -> Unit)?,
) {
    val name = stringResource(style.nameResId)
    // Descriptions read "Level 1 • Just discovered" in every locale. Stages go by name only
    // (the word sheet shows no number either), so just the part after the dot.
    val description = stringResource(style.descriptionResId).substringAfter(STAGE_DESCRIPTION_SEPARATOR).trim()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Theme.dimensions.touchTarget)
            .combinedClickable(
                enabled = count > 0,
                role = Role.Button,
                onClick = { onStageClick(style.stage, name) },
                onLongClick = onStageLongClick?.let { { it(style.stage, name) } },
            )
            .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        Icon(style.icon, contentDescription = null, tint = style.color, modifier = Modifier.size(StageIconSize))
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
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (count > 0) style.color.legible() else MaterialTheme.colorScheme.onSurfaceVariant,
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
