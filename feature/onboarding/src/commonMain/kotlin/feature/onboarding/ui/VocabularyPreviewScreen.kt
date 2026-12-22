package feature.onboarding.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import components.PrimaryButton
import components.sheet.LanguagePairChip
import components.sheet.SheetTextButton
import components.sheet.SheetTitle
import components.sheet.WordTickRow
import feature.onboarding.model.VocabularyPreviewUiState
import feature.onboarding.ui.components.OnboardingFooter
import feature.onboarding.ui.components.StarterWordSpeaker
import feature.onboarding.ui.components.onboardingContentWidth
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.add_n_words
import lexicon.resources.generated.resources.onboarding_not_now
import lexicon.resources.generated.resources.onboarding_starter_eyebrow
import lexicon.resources.generated.resources.onboarding_starter_highlight
import lexicon.resources.generated.resources.onboarding_starter_subtitle
import lexicon.resources.generated.resources.onboarding_starter_title
import lexicon.resources.generated.resources.onboarding_word_count
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import utils.localizedName

/** More words made from the onboarding answers: a bonus to pick from, or pass. */
@Composable
fun VocabularyPreviewScreen(
    state: VocabularyPreviewUiState,
    onToggleWord: (Int) -> Unit,
    onAddWords: () -> Unit,
    onStartEmpty: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StarterHeader(state = state, modifier = Modifier.onboardingContentWidth())
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.onboardingContentWidth(),
                contentPadding = PaddingValues(bottom = Theme.spacing.md),
            ) {
                itemsIndexed(state.words, key = { index, word -> "$index-${word.originalWord}" }) { index, word ->
                    WordTickRow(
                        term = word.originalWord,
                        translation = word.translation,
                        selected = index in state.selectedWords,
                        showDivider = index < state.words.lastIndex,
                        onToggle = { onToggleWord(index) },
                        trailing = { StarterWordSpeaker(word) },
                    )
                }
            }
        }
        OnboardingFooter {
            PrimaryButton(
                text = stringResource(Res.string.add_n_words, state.selectedWords.size),
                onClick = onAddWords,
                enabled = state.selectedWords.isNotEmpty(),
            )
            SheetTextButton(text = stringResource(Res.string.onboarding_not_now), onClick = onStartEmpty)
        }
    }
}

@Composable
private fun StarterHeader(state: VocabularyPreviewUiState, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(top = Theme.spacing.xxxl, bottom = Theme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.textGap)) {
            Text(
                stringResource(Res.string.onboarding_starter_eyebrow),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            SheetTitle(
                title = stringResource(Res.string.onboarding_starter_title),
                highlight = stringResource(Res.string.onboarding_starter_highlight),
            )
            Text(
                stringResource(Res.string.onboarding_starter_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val learning = state.learningLanguage
        val native = state.nativeLanguage
        if (learning != null && native != null) {
            LanguagePairChip(learning.localizedName, native.localizedName, onClick = null)
        }
        Text(
            stringResource(Res.string.onboarding_word_count, state.words.size),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = Theme.spacing.xs),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = Theme.opacity.overlay))
    }
}
