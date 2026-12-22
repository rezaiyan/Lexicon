package feature.sharing.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import components.ListSkeleton
import components.PrimaryButton
import components.sheet.SheetPage
import domain.sharing.model.SharedWord
import events.OnEvents
import feature.sharing.SharedListEffect
import feature.sharing.SharedListViewModel
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.add_n_words
import lexicon.resources.generated.resources.loading_words
import lexicon.resources.generated.resources.retry
import lexicon.resources.generated.resources.shared_list_eyebrow
import lexicon.resources.generated.resources.shared_list_gone_body
import lexicon.resources.generated.resources.shared_list_gone_title
import lexicon.resources.generated.resources.shared_list_note
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import theme.Theme

/** A word list from a link: what is in it, and one button to learn it. [onAdded] gets the number of new words. */
@Composable
fun SharedListSheet(token: String, onAdded: (Int) -> Unit, onClose: () -> Unit) {
    val viewModel = koinViewModel<SharedListViewModel>()
    val state by viewModel.state()
    val currentOnAdded by rememberUpdatedState(onAdded)
    LaunchedEffect(token) { viewModel.open(token) }
    OnEvents(viewModel.effects) { effect ->
        when (effect) {
            is SharedListEffect.Added -> currentOnAdded(effect.added)
        }
    }

    val list = state.list
    when {
        state.isLoading -> SheetPage(title = stringResource(Res.string.shared_list_eyebrow), onClose = onClose) {
            ListSkeleton(label = stringResource(Res.string.loading_words), rows = LOADING_ROWS)
        }

        list == null -> SheetPage(
            title = stringResource(Res.string.shared_list_gone_title),
            subtitle = stringResource(Res.string.shared_list_gone_body),
            onClose = onClose,
            footer = { PrimaryButton(text = stringResource(Res.string.retry), onClick = { viewModel.open(token) }) },
        ) {}

        else -> SheetPage(
            eyebrow = stringResource(Res.string.shared_list_eyebrow),
            title = list.name,
            subtitle = stringResource(Res.string.shared_list_note, list.name),
            onClose = onClose,
            scrollable = false,
            footer = {
                if (state.addFailed) SharingFailed()
                PrimaryButton(
                    text = stringResource(Res.string.add_n_words, list.words.size),
                    onClick = viewModel::add,
                    isLoading = state.isAdding,
                )
            },
        ) {
            LazyColumn(Modifier.weight(1f, fill = false)) {
                itemsIndexed(list.words) { index, word -> SharedWordRow(word, showDivider = index > 0) }
            }
        }
    }
}

@Composable
private fun SharedWordRow(word: SharedWord, showDivider: Boolean) {
    if (showDivider) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = Theme.spacing.sm).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxxs),
    ) {
        Text(word.term, style = Theme.word.row)
        Text(
            word.translation,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val LOADING_ROWS = 4
