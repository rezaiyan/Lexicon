package presentation.ui.components.imports

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import components.sheet.LanguagePairChip
import utils.Language
import utils.localizedName

/*
 * Language-aware pieces of the add-words flow. Generic sheet building blocks live in
 * design-system `components.sheet`.
 */

/**
 * "German → English ⌄" — shows the import language pair and opens the language picker. With
 * [onClick] null it only shows the pair (no chevron, not tappable): the words were already made
 * for it, or a request is running.
 */
@Composable
internal fun LanguagePairChip(
    source: Language,
    target: Language,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    LanguagePairChip(source.localizedName, target.localizedName, onClick, modifier)
}
