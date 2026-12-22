package presentation.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import components.StageMeter
import domain.tts.model.TtsState
import domain.word.model.DueIn
import domain.word.model.LearningStage
import domain.word.model.Word
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.select
import lexicon.resources.generated.resources.word_due_in_days
import lexicon.resources.generated.resources.word_due_in_hours
import lexicon.resources.generated.resources.word_due_now
import lexicon.resources.generated.resources.word_hear
import lexicon.resources.generated.resources.word_lined_up
import lexicon.resources.generated.resources.word_row_status
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import theme.legible

private val CheckSize = 22.dp

/**
 * One row of the grouped word list. Rows stack edge to edge; [isFirst] / [isLast]
 * round the outer corners so consecutive rows read as a single card.
 *
 * Touch long press belongs to the list's drag-select gesture, so the row itself only
 * handles taps. [onLongPress] is exposed as the accessibility long-click action.
 */
@Composable
internal fun WordCard(
    word: Word,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    ttsState: TtsState,
    onSpeak: (() -> Unit)?,
    onTap: () -> Unit,
    isFirst: Boolean,
    isLast: Boolean,
    nowMs: Long,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = Theme.motion
    val stage = LearningStage.fromLevel(word.level)
    val selectLabel = stringResource(Res.string.select)

    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary.copy(alpha = Theme.opacity.focus)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(motion.durationShort),
    )

    val corner = Theme.shapes.large
    val shape = RoundedCornerShape(
        topStart = if (isFirst) corner else 0.dp,
        topEnd = if (isFirst) corner else 0.dp,
        bottomStart = if (isLast) corner else 0.dp,
        bottomEnd = if (isLast) corner else 0.dp,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundColor)
            .clickable(onClick = onTap)
            .semantics {
                if (isSelectionMode) selected = isSelected
                onLongClick(label = selectLabel) {
                    onLongPress()
                    true
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Theme.dimensions.inputFieldHeight + Theme.spacing.xs)
                .padding(vertical = Theme.spacing.sm)
                .padding(
                    start = Theme.spacing.cardPadding,
                    // The speaker's touch area reaches past its icon, so it brings its own margin.
                    end = if (onSpeak != null && !isSelectionMode) Theme.spacing.xxs else Theme.spacing.cardPadding,
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(
                visible = isSelectionMode,
                enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
                exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut(),
            ) {
                SelectionCheck(
                    checked = isSelected,
                    modifier = Modifier.padding(end = Theme.spacing.inlineGap),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.textGap)
            ) {
                Text(
                    text = word.originalWord,
                    style = Theme.word.row,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = word.translation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            WordStatus(
                level = word.level,
                stage = stage,
                dueIn = DueIn.of(word.nextReviewDate, nowMs),
                started = word.lastReviewDate > 0L,
                modifier = Modifier.padding(start = Theme.spacing.inlineGap),
            )
            // While picking words a tap anywhere on the row should select it.
            if (onSpeak != null && !isSelectionMode) RowSpeaker(ttsState, onSpeak)
        }
        if (!isLast) {
            HorizontalDivider(
                modifier = Modifier.padding(start = Theme.spacing.cardPadding),
                thickness = Theme.dimensions.hairlineThickness,
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
private fun RowSpeaker(ttsState: TtsState, onSpeak: () -> Unit) {
    IconButton(onClick = onSpeak) {
        if (ttsState is TtsState.Loading || ttsState is TtsState.Downloading) {
            CircularProgressIndicator(Modifier.size(Theme.dimensions.iconSizeMedium), strokeWidth = 2.dp)
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = stringResource(Res.string.word_hear),
                tint = if (ttsState is TtsState.Speaking) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(Theme.dimensions.iconSizeMedium),
            )
        }
    }
}

/** Round check: hollow ring when off, filled primary disc with a tick that pops in when on. */
@Composable
private fun SelectionCheck(checked: Boolean, modifier: Modifier = Modifier) {
    val motion = Theme.motion
    val primary = MaterialTheme.colorScheme.primary
    val fill by animateColorAsState(if (checked) primary else Color.Transparent, tween(motion.durationShort))
    val ring by animateColorAsState(
        targetValue = if (checked) primary else MaterialTheme.colorScheme.outline,
        animationSpec = tween(motion.durationShort),
    )
    val tickScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    )

    Box(
        modifier = modifier
            .size(CheckSize)
            .clip(CircleShape)
            .background(fill)
            .border(Theme.dimensions.borderWidthThick, ring, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .size(Theme.dimensions.iconSizeSmall)
                .scale(tickScale),
        )
    }
}

/**
 * Right side of a row: where the word stands, never an alarm. Not started yet: "Lined up" (the daily
 * pace starts it). Mastered: "Known". Otherwise a six-step strength meter, over when it comes back
 * unless that is now: most words are ready most of the time, so saying it tells nothing.
 * Reads as one phrase for screen readers, which do hear it.
 */
@Composable
private fun WordStatus(
    level: Int,
    stage: LearningStage,
    dueIn: DueIn,
    started: Boolean,
    modifier: Modifier = Modifier,
) {
    val stageLabel = stringResource(stage.look.label)
    val isKnown = stage == LearningStage.KNOWN
    val statusLabel = when {
        !started -> stringResource(Res.string.word_lined_up)
        isKnown -> stageLabel
        dueIn == DueIn.Now -> stringResource(Res.string.word_due_now)
        dueIn is DueIn.Hours -> stringResource(Res.string.word_due_in_hours, dueIn.hours)
        dueIn is DueIn.Days -> stringResource(Res.string.word_due_in_days, dueIn.days)
        else -> ""
    }
    val description = stringResource(Res.string.word_row_status, stageLabel, statusLabel)
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
        if (started) StageMeter(level = level, stage = stage.look)
        if (started && !isKnown && dueIn == DueIn.Now) return@Column
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxxs),
        ) {
            if (isKnown && started) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Theme.colors.success,
                    modifier = Modifier.size(Theme.dimensions.iconSizeSmall),
                )
            }
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (isKnown && started) {
                    Theme.colors.success.legible()
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
            )
        }
    }
}
