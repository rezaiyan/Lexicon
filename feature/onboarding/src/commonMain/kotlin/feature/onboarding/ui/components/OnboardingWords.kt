package feature.onboarding.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import components.HourPicker
import components.LexiconLogo
import components.sheet.LanguagePairChip
import components.sheet.WordTickRow
import domain.onboarding.model.SuggestedVocabulary
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.first_run_words_highlight
import lexicon.resources.generated.resources.first_run_words_subtitle
import lexicon.resources.generated.resources.first_run_words_title
import lexicon.resources.generated.resources.onboarding_reminders_example
import lexicon.resources.generated.resources.onboarding_reminders_highlight
import lexicon.resources.generated.resources.onboarding_reminders_subtitle
import lexicon.resources.generated.resources.onboarding_reminders_title
import lexicon.resources.generated.resources.reminder_time_auto
import lexicon.resources.generated.resources.reminder_time_title
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import utils.localizedName

/** The starter pack, ready to learn: untick what isn't wanted. */
@Composable
internal fun FirstWords(
    words: List<SuggestedVocabulary>,
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
    onChangeNative: () -> Unit,
) {
    OnboardingQuestionPage(
        title = stringResource(Res.string.first_run_words_title),
        highlight = stringResource(Res.string.first_run_words_highlight),
        subtitle = stringResource(Res.string.first_run_words_subtitle),
    ) {
        words.firstOrNull()?.let {
            LanguagePairChip(it.targetLanguage.localizedName, it.sourceLanguage.localizedName, onChangeNative)
        }
        Column {
            words.forEachIndexed { index, word ->
                WordTickRow(
                    term = word.originalWord,
                    translation = word.translation,
                    selected = index in selected,
                    showDivider = index < words.lastIndex,
                    onToggle = { onToggle(index) },
                    trailing = { StarterWordSpeaker(word) },
                )
            }
        }
    }
}

/** Why reminders help, before the system asks. */
@Composable
internal fun RemindersQuestion(hour: Int?, onHourSelected: (Int?) -> Unit) {
    OnboardingQuestionPage(
        title = stringResource(Res.string.onboarding_reminders_title),
        highlight = stringResource(Res.string.onboarding_reminders_highlight),
        subtitle = stringResource(Res.string.onboarding_reminders_subtitle),
    ) {
        ReminderExample()
        Text(
            stringResource(Res.string.reminder_time_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        HourPicker(hour, automaticLabel = stringResource(Res.string.reminder_time_auto), onSelect = onHourSelected)
    }
}

/** What will show up, drawn like a notification. */
@Composable
private fun ReminderExample() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(Theme.shapes.large))
            .padding(Theme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        LexiconLogo(size = ExampleLogoSize)
        Text(
            stringResource(Res.string.onboarding_reminders_example),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
    }
}

private val ExampleLogoSize = 40.dp
