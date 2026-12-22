package feature.study.ui.wordrush

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import components.PrimaryButton
import components.animation.ConfettiOverlay
import components.animation.animateLoop
import domain.wordrush.model.WordRushGrade
import domain.wordrush.model.WordRushMiss
import feature.study.wordrush.WordRushPhase
import kotlinx.coroutines.launch
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.word_rush_accuracy
import lexicon.resources.generated.resources.word_rush_avg_speed
import lexicon.resources.generated.resources.word_rush_best_streak_result
import lexicon.resources.generated.resources.word_rush_correct_label
import lexicon.resources.generated.resources.word_rush_game_over
import lexicon.resources.generated.resources.word_rush_grade_a
import lexicon.resources.generated.resources.word_rush_grade_b
import lexicon.resources.generated.resources.word_rush_grade_c
import lexicon.resources.generated.resources.word_rush_grade_d
import lexicon.resources.generated.resources.word_rush_grade_s
import lexicon.resources.generated.resources.word_rush_new_best
import lexicon.resources.generated.resources.word_rush_out_of_lives
import lexicon.resources.generated.resources.word_rush_perfect_round
import lexicon.resources.generated.resources.word_rush_play_again
import lexicon.resources.generated.resources.word_rush_points
import lexicon.resources.generated.resources.word_rush_result_score
import lexicon.resources.generated.resources.word_rush_review_missed
import lexicon.resources.generated.resources.word_rush_review_timed_out
import lexicon.resources.generated.resources.word_rush_review_title
import lexicon.resources.generated.resources.word_rush_review_you_picked
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.AppColors
import theme.Theme
import theme.legible
import utils.LexiconFormatters

private data class GradeStyle(
    val color: Color,
    val messageRes: StringResource,
    val isExcellent: Boolean = false,
)

@Composable
private fun gradeStyleOf(grade: WordRushGrade): GradeStyle {
    val scheme = MaterialTheme.colorScheme
    return when (grade) {
        WordRushGrade.S -> GradeStyle(AppColors.accentAmber, Res.string.word_rush_grade_s, isExcellent = true)
        WordRushGrade.A -> GradeStyle(scheme.secondary, Res.string.word_rush_grade_a, isExcellent = true)
        WordRushGrade.B -> GradeStyle(scheme.primary, Res.string.word_rush_grade_b)
        WordRushGrade.C -> GradeStyle(scheme.tertiary, Res.string.word_rush_grade_c)
        WordRushGrade.D -> GradeStyle(scheme.primary, Res.string.word_rush_grade_d)
    }
}

@Composable
internal fun ResultContent(
    phase: WordRushPhase.Result,
    isUntimed: Boolean,
    onPlayAgain: () -> Unit,
    onSwitchTimer: () -> Unit,
    onReviewMissed: (List<Long>) -> Unit,
) {
    val style = gradeStyleOf(phase.grade)

    Box(modifier = Modifier.fillMaxSize()) {
        // Summary and actions always fit on one screen; only the missed-words list
        // (unbounded length) takes the leftover height and scrolls inside its card.
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ResultGradeBadge(grade = phase.grade, style = style)
            Spacer(Modifier.height(Theme.spacing.sm))
            Text(
                text = stringResource(
                    if (phase.endedByLives) Res.string.word_rush_out_of_lives else Res.string.word_rush_game_over,
                ),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(style.messageRes),
                style = MaterialTheme.typography.titleMedium,
                color = style.color.legible(),
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
            ResultNewBestBadge(isNewBest = phase.isNewBest)
            Spacer(Modifier.height(Theme.spacing.md))
            ResultStatsRow(phase = phase)
            Spacer(Modifier.height(Theme.spacing.sm))
            ResultStreakRow(bestStreak = phase.bestStreak)
            Spacer(Modifier.height(Theme.spacing.md))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                ResultMissedWords(
                    misses = phase.missedWords,
                    showPerfect = phase.missedWords.isEmpty() && phase.answeredCount > 0,
                )
            }
            Spacer(Modifier.height(Theme.spacing.md))
            ResultActions(phase.missedWords, onPlayAgain, onReviewMissed)
            SwitchTimerButton(isUntimed = isUntimed, onClick = onSwitchTimer)
        }

        // Confetti-only overlay: decorative particles that don't block any UI elements
        if (phase.isNewBest || style.isExcellent) ConfettiOverlay(modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun ResultGradeBadge(grade: WordRushGrade, style: GradeStyle) {
    Box(contentAlignment = Alignment.Center) {
        if (style.isExcellent) {
            ExcellentGlowRing(color = style.color)
        }
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(color = style.color.copy(alpha = 0.15f), shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = grade.code,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = style.color.legible(),
            )
        }
    }
}

@Composable
private fun ExcellentGlowRing(color: Color) {
    val rotation = animateLoop(0f, 360f, durationMillis = 2500, LinearEasing, RepeatMode.Restart)
    Box(
        modifier = Modifier
            .size(96.dp)
            .drawBehind {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            color.copy(alpha = 0.9f),
                            color,
                            color.copy(alpha = 0.9f),
                            Color.Transparent,
                        ),
                    ),
                    startAngle = rotation.value,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx()),
                )
            },
    )
}

@Composable
private fun ResultStatsRow(phase: WordRushPhase.Result) {
    val motion = Theme.motion
    val scoreAnim = remember { Animatable(0f) }
    val accuracyAnim = remember { Animatable(0f) }
    val speedAnim = remember { Animatable(0f) }
    val correctAnim = remember { Animatable(0f) }
    val countUp = tween<Float>(motion.durationXXLong, easing = LinearEasing)
    LaunchedEffect(Unit) {
        launch { scoreAnim.animateTo(phase.score.toFloat(), countUp) }
        launch { correctAnim.animateTo(phase.correctCount.toFloat(), countUp) }
        launch { accuracyAnim.animateTo(phase.accuracy, countUp) }
        speedAnim.animateTo(phase.avgResponseTimeMs.toFloat(), countUp)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        ResultStatColumn(
            value = scoreAnim.value.toInt().toString(),
            label = stringResource(Res.string.word_rush_points),
        )
        ResultStatColumn(
            value = stringResource(
                Res.string.word_rush_result_score,
                correctAnim.value.toInt(),
                phase.totalQuestions,
            ),
            label = stringResource(Res.string.word_rush_correct_label),
        )
        ResultStatColumn(
            value = "${(accuracyAnim.value * 100).toInt()}%",
            label = stringResource(Res.string.word_rush_accuracy),
        )
        ResultStatColumn(
            value = LexiconFormatters.secondsOneDecimal(speedAnim.value.toLong()),
            label = stringResource(Res.string.word_rush_avg_speed),
        )
    }
}

@Composable
private fun ResultStreakRow(bestStreak: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val fireCount = bestStreak.coerceAtMost(3)
        if (fireCount > 0) {
            repeat(fireCount) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(Theme.spacing.xs))
        }
        Text(
            text = stringResource(Res.string.word_rush_best_streak_result, bestStreak),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ResultNewBestBadge(isNewBest: Boolean) {
    val motion = Theme.motion
    AnimatedVisibility(
        visible = isNewBest,
        enter = fadeIn(tween(motion.durationShort2)) + scaleIn(
            initialScale = 0.7f,
            animationSpec = spring(dampingRatio = 0.5f),
        ),
        label = "new-best",
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(Theme.spacing.xs))
            Box(
                modifier = Modifier
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(AppColors.leaderboardGold, AppColors.accentAmber, AppColors.leaderboardGold),
                        ),
                        shape = RoundedCornerShape(Theme.shapes.medium),
                    )
                    .background(
                        color = AppColors.leaderboardGold.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(Theme.shapes.medium),
                    )
                    .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.xs),
            ) {
                Text(
                    text = stringResource(Res.string.word_rush_new_best),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.leaderboardGold.legible(),
                )
            }
        }
    }
}

/** The words just missed are the best next step; without any, another round is. */
@Composable
private fun ResultActions(
    misses: List<WordRushMiss>,
    onPlayAgain: () -> Unit,
    onReviewMissed: (List<Long>) -> Unit,
) {
    val missedIds = remember(misses) { misses.map(WordRushMiss::wordId).distinct() }
    if (missedIds.isEmpty()) {
        PrimaryButton(
            text = stringResource(Res.string.word_rush_play_again),
            onClick = onPlayAgain,
            modifier = Modifier.fillMaxWidth(),
        )
        return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PrimaryButton(
            text = pluralStringResource(Res.plurals.word_rush_review_missed, missedIds.size, missedIds.size),
            onClick = { onReviewMissed(missedIds) },
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = onPlayAgain) { Text(stringResource(Res.string.word_rush_play_again)) }
    }
}

@Composable
private fun ResultMissedWords(misses: List<WordRushMiss>, showPerfect: Boolean) {
    if (misses.isEmpty()) {
        if (showPerfect) {
            Text(
                text = stringResource(Res.string.word_rush_perfect_round),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.secondary.legible(),
                fontWeight = FontWeight.Medium,
            )
        }
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(Theme.shapes.large),
            )
            .padding(vertical = Theme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        Text(
            text = stringResource(Res.string.word_rush_review_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = Theme.spacing.md),
        )
        // Header stays visible; only the rows scroll when they outgrow the space left.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Theme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        ) {
            misses.forEachIndexed { index, miss ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
                MissedWordRow(miss)
            }
        }
    }
}

@Composable
private fun MissedWordRow(miss: WordRushMiss) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = miss.prompt,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = Theme.spacing.xs)
                    .size(16.dp),
            )
            Text(
                text = miss.correctAnswer,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary.legible(),
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Text(
            text = miss.chosenAnswer
                ?.let { stringResource(Res.string.word_rush_review_you_picked, it) }
                ?: stringResource(Res.string.word_rush_review_timed_out),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ResultStatColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(Theme.spacing.xxs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

