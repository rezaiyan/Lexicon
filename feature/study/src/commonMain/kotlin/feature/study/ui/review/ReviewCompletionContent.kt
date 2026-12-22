package feature.study.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import components.PrimaryButton
import components.StageMeter
import components.WordStage
import components.animation.staggeredFadeSlide
import components.sheet.SheetGroup
import feature.study.ReviewState
import feature.study.ReviewedWord
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.completion_done_for_now
import lexicon.resources.generated.resources.completion_streak_days
import lexicon.resources.generated.resources.done
import lexicon.resources.generated.resources.next_round
import lexicon.resources.generated.resources.review_round
import lexicon.resources.generated.resources.round_done
import lexicon.resources.generated.resources.summary_moved_up
import lexicon.resources.generated.resources.summary_none
import lexicon.resources.generated.resources.summary_now_known
import lexicon.resources.generated.resources.summary_review_missed
import lexicon.resources.generated.resources.word_count_label
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import theme.legible

private const val MINUTE_MS = 60_000L

/**
 * After a round: what moved, each word with when it returns, and the next step. With more words due
 * it is a short breath before the next round, otherwise the session's summary. Quiet on purpose: the
 * day has one celebration, when it is done.
 */
@Composable
internal fun ReviewCompletionContent(
    completed: ReviewState.Completed,
    onNextRound: () -> Unit,
    onReviewMissed: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasNextRound = completed.moreDue > 0
    Column(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Theme.spacing.md)
                .padding(top = Theme.spacing.xl, bottom = Theme.spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
        ) {
            DoneMark(Modifier.staggeredFadeSlide(index = 0))
            Headline(completed, hasNextRound, Modifier.staggeredFadeSlide(index = 1))
            if (completed.results.isNotEmpty()) {
                SheetGroup(Modifier.staggeredFadeSlide(index = 2)) {
                    completed.results.forEachIndexed { index, result ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = Theme.opacity.overlay),
                                modifier = Modifier.padding(start = Theme.spacing.md),
                            )
                        }
                        ResultRow(result)
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val missed = completed.missed.size
            when {
                hasNextRound -> {
                    PrimaryButton(
                        text = stringResource(Res.string.next_round),
                        badge = completed.moreDue.let { pluralStringResource(Res.plurals.word_count_label, it, it) },
                        onClick = onNextRound,
                    )
                    SecondaryAction(stringResource(Res.string.completion_done_for_now), onDismiss)
                }
                missed > 0 -> {
                    PrimaryButton(
                        text = pluralStringResource(Res.plurals.summary_review_missed, missed, missed),
                        onClick = onReviewMissed,
                    )
                    SecondaryAction(stringResource(Res.string.done), onDismiss)
                }
                else -> PrimaryButton(text = stringResource(Res.string.done), onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun SecondaryAction(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text(text) }
}

@Composable
private fun DoneMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(72.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(40.dp),
        )
    }
}

@Composable
private fun Headline(completed: ReviewState.Completed, hasNextRound: Boolean, modifier: Modifier = Modifier) {
    val moved = if (completed.movedUp == 0) {
        stringResource(Res.string.summary_none)
    } else {
        pluralStringResource(Res.plurals.summary_moved_up, completed.movedUp, completed.movedUp)
    }
    val known = completed.nowKnown.takeIf { it > 0 }
        ?.let { pluralStringResource(Res.plurals.summary_now_known, it, it) }
    val round = completed.round
    // Between rounds the count leads; at the end what the session changed does.
    val title = when {
        !hasNextRound -> moved
        round != null -> stringResource(Res.string.review_round, round.number, round.total)
        else -> stringResource(Res.string.round_done)
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        val changes = listOfNotNull(moved.takeIf { hasNextRound }, known).joinToString(" · ")
        listOfNotNull(changes.ifEmpty { null }, completed.outro).forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        completed.newStreak?.takeIf { it > 0 && !hasNextRound }?.let { StreakBadge(it) }
    }
}

@Composable
private fun StreakBadge(days: Int) {
    val color = MaterialTheme.colorScheme.tertiary
    Row(
        modifier = Modifier
            .padding(top = Theme.spacing.xxs)
            .clip(RoundedCornerShape(Theme.shapes.pill))
            .background(color.copy(alpha = Theme.opacity.focus))
            .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
    ) {
        Icon(
            imageVector = Icons.Rounded.LocalFireDepartment,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(Theme.dimensions.iconSizeSmall),
        )
        Text(
            text = stringResource(Res.string.completion_streak_days, days),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = color.legible(),
        )
    }
}

/** A reviewed word: where it stands now and when it returns. */
@Composable
private fun ResultRow(result: ReviewedWord) {
    val word = result.word
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = word.originalWord,
                style = Theme.word.row,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = word.translation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
            StageMeter(level = word.level, stage = WordStage.entries[result.stageAfter.ordinal])
            Text(
                text = returnTime((word.nextReviewDate - word.lastReviewDate) / MINUTE_MS),
                style = MaterialTheme.typography.labelLarge,
                color = if (result.wasCorrect) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.tertiary.legible()
                },
            )
        }
    }
}
