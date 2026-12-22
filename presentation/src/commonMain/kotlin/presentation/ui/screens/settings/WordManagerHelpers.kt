package presentation.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import components.EmptyScreen
import components.ErrorScreen
import components.ListSkeleton
import components.WordStage
import domain.common.util.EpochDateFormatter
import domain.word.model.ImportErrorClassification
import domain.word.model.LearningStage
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.add_words_title
import lexicon.resources.generated.resources.clear_filters
import lexicon.resources.generated.resources.empty_library
import lexicon.resources.generated.resources.error
import lexicon.resources.generated.resources.loading_words
import lexicon.resources.generated.resources.no_connection
import lexicon.resources.generated.resources.no_results_filter_hint
import lexicon.resources.generated.resources.no_results_found
import lexicon.resources.generated.resources.no_results_search_hint
import lexicon.resources.generated.resources.start_by_importing
import lexicon.resources.generated.resources.words_load_failed
import lexicon.resources.generated.resources.words_load_offline
import org.jetbrains.compose.resources.stringResource
import theme.Theme

@Composable
internal fun LoadingView() {
    ListSkeleton(label = stringResource(Res.string.loading_words))
}

@Composable
internal fun ErrorView(
    message: String,
    classification: ImportErrorClassification = ImportErrorClassification.GenericError
) {
    val isNetworkError = classification is ImportErrorClassification.NetworkError
    ErrorScreen(
        message = if (isNetworkError) {
            stringResource(Res.string.words_load_offline)
        } else {
            message.ifEmpty { stringResource(Res.string.words_load_failed) }
        },
        title = stringResource(if (isNetworkError) Res.string.no_connection else Res.string.error),
        icon = Icons.Rounded.Error,
    )
}

@Composable
internal fun EmptyLibraryView(onAddWords: () -> Unit) {
    EmptyScreen(
        title = stringResource(Res.string.empty_library),
        subtitle = stringResource(Res.string.start_by_importing),
        actionLabel = stringResource(Res.string.add_words_title),
        onAction = onAddWords,
        icon = {
            Icon(
                imageVector = Icons.Rounded.FileUpload,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    )
}

/** No word passes the search / filters. Offers a one-tap reset when filters (not just search) hide words. */
@Composable
internal fun EmptySearchView(
    hasSearchQuery: Boolean,
    onClearFilters: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Theme.spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            modifier = Modifier.size(Theme.dimensions.touchTarget),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(Res.string.no_results_found),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(
                if (hasSearchQuery) Res.string.no_results_search_hint else Res.string.no_results_filter_hint
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        TextButton(onClick = onClearFilters) {
            Text(stringResource(Res.string.clear_filters))
        }
    }
}

internal fun formatDateAdded(timestamp: Long): String = EpochDateFormatter.toShortDate(timestamp)

internal val LearningStage.look: WordStage get() = WordStage.entries[ordinal]
