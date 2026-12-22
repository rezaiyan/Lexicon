package presentation.ui.components.imports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import components.BrandSegmentedRow
import components.PrimaryButton
import components.sheet.ConfirmDialog
import components.sheet.ConfirmTone
import components.sheet.SheetTonalButton
import domain.word.model.DailyPlan
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.add_more_words
import lexicon.resources.generated.resources.add_words_duplicates_skipped
import lexicon.resources.generated.resources.ai_wizard_discard
import lexicon.resources.generated.resources.ai_wizard_discard_message
import lexicon.resources.generated.resources.ai_wizard_discard_title
import lexicon.resources.generated.resources.done
import lexicon.resources.generated.resources.import_pace_days
import lexicon.resources.generated.resources.import_pace_label
import lexicon.resources.generated.resources.import_pace_today
import lexicon.resources.generated.resources.keep_editing
import lexicon.resources.generated.resources.start_review
import lexicon.resources.generated.resources.word_added_title
import lexicon.resources.generated.resources.words_added_subtitle
import lexicon.resources.generated.resources.words_added_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme

private const val MaxPreviewWords = 3

/**
 * "Discard these words?" — shown when leaving a flow that holds unsaved suggestions.
 * A real Dialog (not a nested sheet) so it can be raised from inside any sheet page.
 */
@Composable
internal fun DiscardConfirmationDialog(
    onDiscard: () -> Unit,
    onKeep: () -> Unit,
) {
    ConfirmDialog(
        icon = Icons.Rounded.DeleteOutline,
        title = stringResource(Res.string.ai_wizard_discard_title),
        message = stringResource(Res.string.ai_wizard_discard_message),
        confirmText = stringResource(Res.string.ai_wizard_discard),
        onConfirm = onDiscard,
        dismissText = stringResource(Res.string.keep_editing),
        onDismiss = onKeep,
        tone = ConfirmTone.Danger,
    )
}

/** "18 words added" — closing page of every flow, with a shortcut into review. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ImportSuccessContent(
    count: Int,
    previewWords: List<String>,
    onStartReview: (() -> Unit)?,
    onAddMore: () -> Unit,
    onDone: () -> Unit,
    duplicates: Int = 0,
    plan: DailyPlan? = null,
    onPaceSelected: (Int) -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(vertical = Theme.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
    ) {
        Box(
            modifier = Modifier
                .size(Theme.dimensions.iconSizeMassive + Theme.spacing.lg - Theme.spacing.xxs)
                .clip(CircleShape)
                .background(
                    MaterialTheme.colorScheme.secondary.copy(alpha = Theme.opacity.focus + Theme.opacity.hover),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(Theme.dimensions.iconSizeHuge - Theme.spacing.xs),
            )
        }

        Column(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs + Theme.spacing.xxxs),
        ) {
            Text(
                text = if (count == 1) stringResource(Res.string.word_added_title)
                else stringResource(Res.string.words_added_title, count),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            // "Ready for your first review" would contradict the pace card when some words wait
            if (plan == null || plan.waiting == 0) {
                Text(
                    stringResource(Res.string.words_added_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (duplicates > 0) {
                Text(
                    stringResource(Res.string.add_words_duplicates_skipped, duplicates),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        plan?.let { PaceCard(it, onPaceSelected) }

        if (previewWords.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(
                    Theme.spacing.xxs + Theme.spacing.xxxs,
                    Alignment.CenterHorizontally,
                ),
                verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs + Theme.spacing.xxxs),
            ) {
                previewWords.take(MaxPreviewWords).forEach { PreviewChip(it) }
                val more = count - MaxPreviewWords
                if (more > 0) PreviewChip("+$more", muted = true)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
            if (onStartReview != null) {
                PrimaryButton(text = stringResource(Res.string.start_review), onClick = onStartReview)
                SheetTonalButton(text = stringResource(Res.string.add_more_words), onClick = onAddMore)
            } else {
                PrimaryButton(text = stringResource(Res.string.done), onClick = onDone)
                SheetTonalButton(text = stringResource(Res.string.add_more_words), onClick = onAddMore)
            }
        }
    }
}

/** When the new words start, with the pace right under it: a pile becomes a plan the learner sets. */
@Composable
private fun PaceCard(plan: DailyPlan, onPaceSelected: (Int) -> Unit) {
    val days = plan.daysToStartWaiting
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Theme.shapes.large))
            .background(MaterialTheme.colorScheme.surface)
            .padding(Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        Text(
            text = if (plan.waiting == 0) {
                stringResource(Res.string.import_pace_today)
            } else {
                pluralStringResource(Res.plurals.import_pace_days, days, plan.pace, days)
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Text(
            text = stringResource(Res.string.import_pace_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BrandSegmentedRow(
            labels = DailyPlan.PACE_OPTIONS.map { it.toString() },
            selectedIndex = DailyPlan.PACE_OPTIONS.indexOf(plan.pace).takeIf { it >= 0 },
            onSelect = { onPaceSelected(DailyPlan.PACE_OPTIONS[it]) },
        )
    }
}

@Composable
private fun PreviewChip(text: String, muted: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(Theme.shapes.small + Theme.spacing.xxxs))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xxs + Theme.spacing.xxxs),
    )
}
