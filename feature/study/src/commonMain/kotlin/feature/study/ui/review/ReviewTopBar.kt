package feature.study.ui.review

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import components.GradientProgressBar
import domain.tts.model.TtsSettings
import feature.study.ReviewState
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.auto_play
import lexicon.resources.generated.resources.close
import lexicon.resources.generated.resources.notification_disabled
import lexicon.resources.generated.resources.notification_on
import lexicon.resources.generated.resources.review_round
import lexicon.resources.generated.resources.tts_playback_speed
import lexicon.resources.generated.resources.undo_last_answer
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import utils.LexiconFormatters

private val MarkHeight = 6.dp

/** More cards than this get one bar: single marks would be too thin to read. */
private const val MAX_MARKS = 15

/**
 * Close, how the round is going (a mark per card), undo and auto-play.
 * Long-pressing the auto-play toggle opens a rich tooltip with a speech speed slider.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReviewTopBar(active: ReviewState.Active, speechRate: Float, actions: ReviewActions) {
    val tooltipState = rememberTooltipState(isPersistent = true)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = Theme.spacing.xxs, end = Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        IconButton(onClick = actions.onClose) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = stringResource(Res.string.close),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        RoundProgress(active, Modifier.weight(1f))

        AnimatedVisibility(visible = active.canUndo) {
            IconButton(onClick = actions.onUndo) {
                Icon(
                    Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = stringResource(Res.string.undo_last_answer),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        TooltipBox(
            positionProvider = TooltipDefaults.rememberRichTooltipPositionProvider(),
            tooltip = {
                RichTooltip(
                    title = { Text(stringResource(Res.string.tts_playback_speed)) },
                ) {
                    SpeedSliderContent(
                        speechRate = speechRate,
                        onSpeechRateChanged = actions.onSpeechRateChanged,
                    )
                }
            },
            state = tooltipState,
        ) {
            AutoPlayToggle(
                enabled = active.isAutoPlayEnabled,
                onToggle = actions.onAutoPlayToggle,
            )
        }
    }
}

/** One mark per card, filled as it is answered, over where this round sits in the day. */
@Composable
private fun RoundProgress(active: ReviewState.Active, modifier: Modifier = Modifier) {
    val position = "${active.progress} / ${active.total}"
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
        if (active.total > MAX_MARKS) {
            GradientProgressBar(
                progress = active.progress.toFloat() / active.total,
                gradientColors = listOf(colors.primary, colors.primary),
                trackColor = colors.outlineVariant,
                height = MarkHeight,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Theme.shapes.pill)),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = position },
                horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
            ) {
                repeat(active.total) { index ->
                    val result = active.results.getOrNull(index)
                    val color by animateColorAsState(
                        targetValue = when {
                            result?.wasCorrect == false -> colors.onSurfaceVariant.copy(alpha = Theme.opacity.overlay)
                            result != null || index < active.currentIndex -> colors.primary
                            index == active.currentIndex -> colors.primary.copy(alpha = Theme.opacity.overlay)
                            else -> colors.outlineVariant
                        },
                        animationSpec = tween(Theme.motion.durationMedium),
                        label = "mark",
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .height(MarkHeight)
                            .background(color, RoundedCornerShape(Theme.shapes.pill)),
                    )
                }
            }
        }
        Text(
            text = active.round?.takeIf { it.total > 1 }
                ?.let { stringResource(Res.string.review_round, it.number, it.total) } ?: position,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun SpeedSliderContent(
    speechRate: Float,
    onSpeechRateChanged: (Float) -> Unit,
) {
    var sliderValue by remember(speechRate) { mutableFloatStateOf(speechRate) }

    Row(
        modifier = Modifier.width(220.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            onValueChangeFinished = { onSpeechRateChanged(sliderValue) },
            valueRange = TtsSettings.MIN_SPEECH_RATE..TtsSettings.MAX_SPEECH_RATE,
            steps = 5,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = LexiconFormatters.speed(sliderValue) + "x",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}


/**
 * Auto-play toggle: 40dp tonal circle. ON = brand tint + VolumeUp, OFF = neutral + VolumeOff.
 * Long-press (via the surrounding TooltipBox) opens the speech-speed slider.
 */
@Composable
private fun AutoPlayToggle(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val motion = Theme.motion
    val label = stringResource(Res.string.auto_play)
    val stateText = stringResource(if (enabled) Res.string.notification_on else Res.string.notification_disabled)
    val bgColor by animateColorAsState(
        targetValue = if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = Theme.opacity.focus)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(motion.durationMedium, easing = FastOutSlowInEasing),
        label = "autoPlayBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (enabled) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(motion.durationMedium, easing = FastOutSlowInEasing),
        label = "autoPlayContent"
    )

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(bgColor)
            .semantics {
                role = Role.Switch
                contentDescription = label
                stateDescription = stateText
                toggleableState = if (enabled) ToggleableState.On else ToggleableState.Off
            }
            .clickable(role = Role.Switch) { onToggle(!enabled) },
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = enabled,
            transitionSpec = {
                (scaleIn(
                    initialScale = 0.6f,
                    animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f)
                ) + fadeIn(tween(motion.durationShort)))
                    .togetherWith(
                        scaleOut(targetScale = 0.6f, animationSpec = tween(motion.durationShort)) +
                            fadeOut(tween(motion.durationXShort)),
                    )
                    .using(SizeTransform(clip = false))
            },
            label = "autoPlayIcon"
        ) { isEnabled ->
            Icon(
                imageVector = if (isEnabled) Icons.AutoMirrored.Rounded.VolumeUp
                else Icons.AutoMirrored.Rounded.VolumeOff,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = contentColor
            )
        }
    }
}
