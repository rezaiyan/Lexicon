package presentation.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import components.PrimaryButton
import components.StageBadge
import components.sheet.SheetDestructiveIconButton
import components.sheet.SheetFooterRow
import components.sheet.SheetGroup
import components.sheet.SheetInfoRow
import components.sheet.SheetOptionRow
import components.sheet.SheetPage
import components.sheet.SheetSectionLabel
import domain.common.util.EpochDateFormatter
import domain.tag.model.Tag
import domain.word.model.DueIn
import domain.word.model.LearningStage
import domain.word.model.Word
import kotlin.time.Clock
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.assign_tags
import lexicon.resources.generated.resources.delete
import lexicon.resources.generated.resources.detail_added
import lexicon.resources.generated.resources.detail_languages
import lexicon.resources.generated.resources.detail_next_review
import lexicon.resources.generated.resources.edit
import lexicon.resources.generated.resources.filter_tag
import lexicon.resources.generated.resources.learning_progress
import lexicon.resources.generated.resources.word_due_now
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import utils.localizedName

@Composable
internal fun WordDetailSheetContent(
    word: Word,
    tags: List<Tag>,
    onEdit: (Word) -> Unit,
    onDelete: (Word) -> Unit,
    onAssignTags: (Word) -> Unit,
) {
    // A word not started yet has no review date of its own; the daily pace starts it.
    val hasReviewDate = word.nextReviewDate > 0L && word.lastReviewDate > 0L
    val isDue = DueIn.of(word.nextReviewDate, Clock.System.now().toEpochMilliseconds()) == DueIn.Now
    val assignedTags = tags.filter { it.id in word.tagIds }

    SheetPage(
        title = word.originalWord,
        titleStyle = Theme.word.title,
        subtitle = word.translation,
        footer = {
            SheetFooterRow(
                secondary = {
                    SheetDestructiveIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(Res.string.delete),
                        onClick = { onDelete(word) },
                        modifier = it,
                    )
                },
                primary = {
                    PrimaryButton(
                        text = stringResource(Res.string.edit),
                        onClick = { onEdit(word) },
                        modifier = it,
                    )
                },
            )
        },
    ) {
        if (word.description.isNotBlank()) {
            Text(
                text = word.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
            SheetSectionLabel(stringResource(Res.string.learning_progress))
            StageBadge(level = word.level, stage = LearningStage.fromLevel(word.level).look)
        }

        SheetGroup {
            SheetInfoRow(
                icon = Icons.Rounded.Language,
                label = stringResource(Res.string.detail_languages),
                value = "${word.targetLanguage.localizedName} → ${word.sourceLanguage.localizedName}",
                showDivider = true,
            )
            SheetInfoRow(
                icon = Icons.Rounded.CalendarToday,
                label = stringResource(Res.string.detail_added),
                value = EpochDateFormatter.toShortDate(word.dateAdded),
                showDivider = hasReviewDate,
            )
            if (hasReviewDate) {
                SheetInfoRow(
                    icon = Icons.Rounded.School,
                    label = stringResource(Res.string.detail_next_review),
                    value = if (isDue) {
                        stringResource(Res.string.word_due_now)
                    } else {
                        EpochDateFormatter.toShortDate(word.nextReviewDate)
                    },
                    showDivider = false,
                )
            }
        }

        SheetGroup {
            SheetOptionRow(
                icon = Icons.AutoMirrored.Rounded.Label,
                title = stringResource(if (assignedTags.isEmpty()) Res.string.assign_tags else Res.string.filter_tag),
                subtitle = assignedTags.takeIf { it.isNotEmpty() }?.joinToString(", ") { it.name },
                onClick = { onAssignTags(word) },
                showDivider = false,
            )
        }
    }
}
