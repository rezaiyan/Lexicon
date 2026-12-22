package presentation.ui.screens.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import components.PrimaryButton
import components.sheet.SheetCheckboxRow
import components.sheet.SheetGroup
import components.sheet.SheetOptionRow
import components.sheet.SheetPage
import domain.tag.model.Tag
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.assign_tags
import lexicon.resources.generated.resources.new_tag
import lexicon.resources.generated.resources.no_tags
import lexicon.resources.generated.resources.word_count_label
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Multi-select tag list shared by single-word and batch assignment.
 * Pass [onCreateTag] to offer a "New Tag" row, so the list is never a dead end when no tag fits (or none exists).
 */
@Composable
internal fun TagChecklistContent(
    title: String,
    subtitle: String?,
    tags: List<Tag>,
    selectedTagIds: Set<Long>,
    onToggle: (Long) -> Unit,
    onApply: () -> Unit,
    isLoading: Boolean = false,
    isSaving: Boolean = false,
    onClose: (() -> Unit)? = null,
    onCreateTag: (() -> Unit)? = null,
) {
    SheetPage(
        title = title,
        subtitle = subtitle,
        onClose = onClose,
        footer = {
            PrimaryButton(
                text = stringResource(Res.string.assign_tags),
                onClick = onApply,
                enabled = !isLoading && tags.isNotEmpty(),
                isLoading = isSaving,
            )
        },
    ) {
        when {
            isLoading -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            tags.isEmpty() -> Text(
                text = stringResource(Res.string.no_tags),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            else -> SheetGroup {
                tags.forEachIndexed { index, tag ->
                    val wordCount = tag.wordCount.toInt()
                    SheetCheckboxRow(
                        title = tag.name,
                        subtitle = pluralStringResource(Res.plurals.word_count_label, wordCount, wordCount),
                        icon = Icons.AutoMirrored.Rounded.Label,
                        checked = tag.id in selectedTagIds,
                        onCheckedChange = { onToggle(tag.id) },
                        showDivider = index < tags.lastIndex,
                    )
                }
            }
        }

        if (onCreateTag != null && !isLoading) {
            SheetGroup {
                SheetOptionRow(
                    icon = Icons.Rounded.Add,
                    title = stringResource(Res.string.new_tag),
                    onClick = onCreateTag,
                    showDivider = false,
                )
            }
        }
    }
}
