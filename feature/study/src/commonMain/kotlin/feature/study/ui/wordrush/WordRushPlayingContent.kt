package feature.study.ui.wordrush

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import components.haptics.Haptic
import components.haptics.rememberHaptics
import domain.wordrush.model.WordRushDirection
import domain.wordrush.model.WordRushQuestion
import feature.study.wordrush.WordRushPhase
import feature.study.wordrush.WordRushPowerUp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.language_arabic
import lexicon.resources.generated.resources.language_chinese
import lexicon.resources.generated.resources.language_dutch
import lexicon.resources.generated.resources.language_english
import lexicon.resources.generated.resources.language_french
import lexicon.resources.generated.resources.language_german
import lexicon.resources.generated.resources.language_italian
import lexicon.resources.generated.resources.language_japanese
import lexicon.resources.generated.resources.language_korean
import lexicon.resources.generated.resources.language_persian
import lexicon.resources.generated.resources.language_portuguese
import lexicon.resources.generated.resources.language_russian
import lexicon.resources.generated.resources.language_spanish
import lexicon.resources.generated.resources.language_turkish
import lexicon.resources.generated.resources.word_rush_lives_left
import lexicon.resources.generated.resources.word_rush_points_earned
import lexicon.resources.generated.resources.word_rush_powerup_fifty
import lexicon.resources.generated.resources.word_rush_powerup_fifty_desc
import lexicon.resources.generated.resources.word_rush_powerup_freeze
import lexicon.resources.generated.resources.word_rush_powerup_freeze_desc
import lexicon.resources.generated.resources.word_rush_powerup_peek
import lexicon.resources.generated.resources.word_rush_powerup_peek_desc
import lexicon.resources.generated.resources.word_rush_powerup_unlocked
import lexicon.resources.generated.resources.word_rush_prompt_recall
import lexicon.resources.generated.resources.word_rush_prompt_recognize
import lexicon.resources.generated.resources.word_rush_question_counter
import lexicon.resources.generated.resources.word_rush_score
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import theme.AppColors
import theme.Theme
import theme.legible
import utils.Language

private val IceBlue = Color(0xFF64B5F6)

@Composable
internal fun PlayingContent(
    phase: WordRushPhase.Playing,
    isUntimed: Boolean,
    timerProgressProvider: () -> Float,
    isTimerFrozenProvider: () -> Boolean,
    onSelectAnswer: (Int) -> Unit,
    onUsePowerUp: (WordRushPowerUp) -> Unit,
) {
    val motion = Theme.motion

    // Re-evaluates every 50ms but only notifies observers when the color threshold flips
    val scheme = MaterialTheme.colorScheme
    val timerColorTarget by remember(scheme) {
        derivedStateOf {
            val p = timerProgressProvider()
            when {
                isTimerFrozenProvider() -> IceBlue
                p > 0.5f -> scheme.secondary
                p > 0.25f -> scheme.tertiary
                else -> scheme.error
            }
        }
    }
    val timerColor by animateColorAsState(
        targetValue = timerColorTarget,
        label = "timer-color",
    )

    val haptics = rememberHaptics()
    LaunchedEffect(phase.questionIndex, phase.isCorrect) {
        when (phase.isCorrect) {
            true -> haptics(Haptic.Success)
            false -> haptics(Haptic.Reject)
            null -> Unit
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!isUntimed) {
            LinearProgressIndicator(
                progress = { timerProgressProvider() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(Theme.shapes.pill)),
                color = timerColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )

            Spacer(Modifier.height(Theme.spacing.md))
        }

        val cardBorderColor by animateColorAsState(
            targetValue = when {
                phase.selectedIndex != null && phase.isCorrect == true -> MaterialTheme.colorScheme.secondary
                phase.selectedIndex != null && phase.isCorrect == false -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            },
            animationSpec = tween(motion.durationShort2),
            label = "card-border",
        )
        // The card absorbs whatever height the HUD and options leave, so the whole round
        // always fits on screen; the prompt shrinks instead of pushing the options off.
        AnimatedContent(
            targetState = phase.questionIndex,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                val enter = slideInHorizontally(tween(motion.durationMedium)) { direction * it / 3 } +
                    fadeIn(tween(motion.durationMedium))
                val exit = slideOutHorizontally(tween(motion.durationMedium)) { -direction * it / 3 } +
                    fadeOut(tween(motion.durationShort2))
                enter togetherWith exit
            },
            label = "word-card",
        ) { _ ->
            val scheme = MaterialTheme.colorScheme
            // The serif is for the word being learned, not for its meaning.
            val promptStyle = when (phase.question.direction) {
                WordRushDirection.Recognize -> Theme.word.hero
                WordRushDirection.Recall ->
                    MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold)
            }
            Card(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 1.5.dp,
                        color = cardBorderColor,
                        shape = RoundedCornerShape(Theme.shapes.large),
                    ),
                shape = RoundedCornerShape(Theme.shapes.large),
                colors = CardDefaults.cardColors(containerColor = scheme.primaryContainer),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.sm),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(
                            space = Theme.spacing.xs,
                            alignment = Alignment.CenterVertically,
                        ),
                    ) {
                        Text(
                            text = stringResource(
                                Res.string.word_rush_question_counter,
                                phase.questionIndex + 1,
                                phase.totalQuestions,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onPrimaryContainer.copy(alpha = 0.7f),
                        )
                        Text(
                            text = promptCaption(phase.question),
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onPrimaryContainer.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = phase.question.prompt,
                            style = promptStyle,
                            textAlign = TextAlign.Center,
                            color = scheme.onPrimaryContainer,
                            maxLines = 3,
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 16.sp,
                                maxFontSize = promptStyle.fontSize,
                                stepSize = 2.sp,
                            ),
                            // Weighted so the word claims the card's remaining height and
                            // auto-size fits it there, rather than being measured last and clipped.
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                        )
                    }
                }
            }
        }

        PowerUpsRow(
            powerUps = phase.powerUps,
            enabled = phase.selectedIndex == null,
            onUsePowerUp = onUsePowerUp,
        )

        Spacer(Modifier.height(Theme.spacing.md))

        key(phase.questionIndex) {
            OptionsColumn(phase = phase, onSelectAnswer = onSelectAnswer)
        }
    }
}

@Composable
private fun promptCaption(question: WordRushQuestion): String = when (question.direction) {
    WordRushDirection.Recognize -> stringResource(Res.string.word_rush_prompt_recognize)
    WordRushDirection.Recall -> stringResource(
        Res.string.word_rush_prompt_recall,
        question.word.targetLanguage.localizedName(),
    )
}

@Composable
private fun Language.localizedName(): String {
    val res = when (this) {
        Language.ENGLISH -> Res.string.language_english
        Language.PERSIAN -> Res.string.language_persian
        Language.GERMAN -> Res.string.language_german
        Language.SPANISH -> Res.string.language_spanish
        Language.FRENCH -> Res.string.language_french
        Language.ITALIAN -> Res.string.language_italian
        Language.PORTUGUESE -> Res.string.language_portuguese
        Language.RUSSIAN -> Res.string.language_russian
        Language.CHINESE -> Res.string.language_chinese
        Language.JAPANESE -> Res.string.language_japanese
        Language.KOREAN -> Res.string.language_korean
        Language.ARABIC -> Res.string.language_arabic
        Language.TURKISH -> Res.string.language_turkish
        Language.DUTCH -> Res.string.language_dutch
        Language.HINDI -> null
    }
    return res?.let { stringResource(it) } ?: displayName
}

@Composable
internal fun PointsFloater(
    lastPointsEarned: Int?,
    isCorrect: Boolean?,
    earnedPowerUp: WordRushPowerUp?,
    modifier: Modifier,
) {
    val motion = Theme.motion
    val offsetY = remember { Animatable(0f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(lastPointsEarned, isCorrect) {
        if (lastPointsEarned != null && isCorrect == true) {
            offsetY.snapTo(0f)
            alpha.snapTo(1f)
            // An unlocked power-up needs time to be read; plain points can fly off quickly.
            val holdMs = if (earnedPowerUp != null) 900L else 600L
            launch { delay(holdMs); alpha.animateTo(0f, tween(motion.durationMedium)) }
            offsetY.animateTo(-120f, tween(holdMs.toInt() + 300, easing = FastOutLinearInEasing))
        } else {
            alpha.snapTo(0f)
        }
    }

    Column(
        modifier = modifier.graphicsLayer {
            translationY = offsetY.value
            this.alpha = alpha.value
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .background(
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(Theme.shapes.pill),
                )
                .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xs),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(Res.string.word_rush_points_earned, lastPointsEarned ?: 0),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary.legible(),
            )
        }
        if (earnedPowerUp != null) {
            val info = powerUpInfo(earnedPowerUp)
            Row(
                modifier = Modifier
                    .background(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(Theme.shapes.pill),
                    )
                    .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(Theme.shapes.pill))
                    .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = info.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(Theme.spacing.xs))
                Text(
                    text = stringResource(
                        Res.string.word_rush_powerup_unlocked,
                        stringResource(info.nameRes),
                        stringResource(info.descriptionRes),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private data class PowerUpInfo(
    val icon: ImageVector,
    val nameRes: StringResource,
    val descriptionRes: StringResource,
)

private fun powerUpInfo(powerUp: WordRushPowerUp): PowerUpInfo = when (powerUp) {
    WordRushPowerUp.Freeze -> PowerUpInfo(
        Icons.Rounded.AcUnit,
        Res.string.word_rush_powerup_freeze, Res.string.word_rush_powerup_freeze_desc,
    )
    WordRushPowerUp.FiftyFifty -> PowerUpInfo(
        Icons.Rounded.ContentCut,
        Res.string.word_rush_powerup_fifty, Res.string.word_rush_powerup_fifty_desc,
    )
    WordRushPowerUp.Peek -> PowerUpInfo(
        Icons.Rounded.Visibility,
        Res.string.word_rush_powerup_peek, Res.string.word_rush_powerup_peek_desc,
    )
}

@Composable
private fun OptionsColumn(
    phase: WordRushPhase.Playing,
    onSelectAnswer: (Int) -> Unit,
) {
    val motion = Theme.motion
    val letters = listOf("A", "B", "C", "D")

    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        phase.question.options.forEachIndexed { index, option ->
            val isSelected = phase.selectedIndex == index
            val isCorrectOption = index == phase.question.correctIndex
            val hasAnswered = phase.selectedIndex != null
            val isHidden = phase.hiddenOptionIndices.contains(index)
            val isPeekTarget = phase.isPeeking && isCorrectOption

            val backgroundColor by animateColorAsState(
                targetValue = when {
                    isPeekTarget -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                    isHidden -> MaterialTheme.colorScheme.surface.copy(alpha = 0.3f)
                    hasAnswered && isCorrectOption -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
                    hasAnswered && isSelected && !isCorrectOption -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                    else -> MaterialTheme.colorScheme.surface
                },
                label = "option-bg-$index",
            )
            val borderColor by animateColorAsState(
                targetValue = when {
                    isPeekTarget -> MaterialTheme.colorScheme.secondary
                    isHidden -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                    hasAnswered && isCorrectOption -> MaterialTheme.colorScheme.secondary
                    hasAnswered && isSelected && !isCorrectOption -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
                label = "option-border-$index",
            )
            val textColor by animateColorAsState(
                targetValue = when {
                    isPeekTarget -> MaterialTheme.colorScheme.secondary.legible()
                    isHidden -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                    hasAnswered && isCorrectOption -> MaterialTheme.colorScheme.secondary.legible()
                    hasAnswered && isSelected && !isCorrectOption -> MaterialTheme.colorScheme.error.legible()
                    else -> MaterialTheme.colorScheme.onSurface
                },
                label = "option-text-$index",
            )

            // Staggered entrance: each option fades + scales in with 60ms delay per index
            val entranceAlpha = remember { Animatable(0f) }
            val entranceScale = remember { Animatable(0.88f) }
            LaunchedEffect(Unit) {
                delay((index * 60).toLong())
                launch { entranceAlpha.animateTo(1f, tween(motion.durationShort2)) }
                entranceScale.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 400f))
            }

            val shakeOffsetX = remember { Animatable(0f) }
            LaunchedEffect(phase.selectedIndex) {
                if (isSelected && !isCorrectOption && !motion.reduced) {
                    repeat(3) {
                        shakeOffsetX.animateTo(8f, tween(50))
                        shakeOffsetX.animateTo(-8f, tween(50))
                    }
                    shakeOffsetX.animateTo(0f, tween(50))
                }
            }

            val popScale = remember { Animatable(1f) }
            LaunchedEffect(phase.selectedIndex) {
                if (isSelected && isCorrectOption && !motion.reduced) {
                    popScale.animateTo(1.05f, spring(dampingRatio = 0.4f, stiffness = 600f))
                    popScale.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 400f))
                }
            }

            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()
            val pressScale by animateFloatAsState(
                targetValue = if (isPressed) 0.96f else 1f,
                animationSpec = spring(stiffness = 500f),
                label = "option-press-scale-$index",
            )

            val shouldHighlightBorder = isPeekTarget || (hasAnswered && (isCorrectOption || isSelected))
            val optionFontWeight = when {
                isPeekTarget || (hasAnswered && isCorrectOption) -> FontWeight.Bold
                else -> FontWeight.Normal
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val combined = pressScale * popScale.value * entranceScale.value
                        scaleX = combined
                        scaleY = combined
                        translationX = shakeOffsetX.value
                        alpha = entranceAlpha.value
                    }
                    .clickable(
                        enabled = !hasAnswered && !isHidden,
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                    ) { onSelectAnswer(index) },
                colors = CardDefaults.cardColors(containerColor = backgroundColor),
                border = BorderStroke(
                    width = if (shouldHighlightBorder) 2.dp else 1.dp,
                    color = borderColor,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(
                                color = borderColor.copy(alpha = 0.18f),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = letters.getOrElse(index) { "?" },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            // The idle border is a faint outline; the letter needs readable contrast.
                            color = if (shouldHighlightBorder) {
                                borderColor
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    Spacer(Modifier.width(Theme.spacing.sm))
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = optionFontWeight,
                        color = textColor,
                        maxLines = 2,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 12.sp,
                            maxFontSize = MaterialTheme.typography.bodyLarge.fontSize,
                            stepSize = 1.sp,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun LivesRow(lives: Int, totalLives: Int) {
    val livesLabel = stringResource(Res.string.word_rush_lives_left, lives)
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = livesLabel },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(totalLives) { index ->
            val isAlive = index < lives
            val heartScale by animateFloatAsState(
                targetValue = if (isAlive) 1f else 0.8f,
                animationSpec = spring(dampingRatio = 0.6f),
                label = "heart-scale-$index",
            )
            Icon(
                imageVector = if (isAlive) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = null,
                tint = if (isAlive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        scaleX = heartScale
                        scaleY = heartScale
                        alpha = if (isAlive) 1f else 0.4f
                    },
            )
        }
    }
}

/** Only the power-ups earned so far, named; each gives its room back once used. */
@Composable
private fun PowerUpsRow(
    powerUps: List<WordRushPowerUp>,
    enabled: Boolean,
    onUsePowerUp: (WordRushPowerUp) -> Unit,
) {
    AnimatedVisibility(visible = powerUps.isNotEmpty(), label = "power-ups") {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Theme.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs, Alignment.CenterHorizontally),
        ) {
            powerUps.forEach { powerUp ->
                val info = powerUpInfo(powerUp)
                val description = stringResource(info.descriptionRes)
                AssistChip(
                    onClick = { onUsePowerUp(powerUp) },
                    enabled = enabled,
                    label = { Text(stringResource(info.nameRes)) },
                    leadingIcon = {
                        Icon(
                            imageVector = info.icon,
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize),
                        )
                    },
                    shape = RoundedCornerShape(Theme.shapes.pill),
                    modifier = Modifier.semantics { onClick(label = description, action = null) },
                )
            }
        }
    }
}

/** The score ticks up; the combo beside it grows with the run. */
@Composable
internal fun ScoreRow(score: Int, multiplier: Int, modifier: Modifier = Modifier) {
    val motion = Theme.motion
    val shownScore by animateIntAsState(score, tween(motion.durationMedium), label = "score")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.word_rush_score),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = shownScore.toString(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        if (multiplier > 1) {
            val scale = remember { Animatable(1f) }
            LaunchedEffect(multiplier) {
                if (motion.reduced) return@LaunchedEffect
                scale.snapTo(COMBO_POP)
                scale.animateTo(1f, spring(dampingRatio = 0.6f))
            }
            Text(
                text = "×$multiplier",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = AppColors.accentAmber.legible(),
                modifier = Modifier.graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
            )
        }
    }
}

private const val COMBO_POP = 1.4f
