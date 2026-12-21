package feature.study.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import components.sheet.SheetGroup
import components.sheet.SheetPrimaryButton
import components.sheet.SheetSectionLabel
import components.sheet.SheetTextButton
import feature.study.conversation.ConversationPhase
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.conversation_close
import lexicon.resources.generated.resources.conversation_recap_mistakes
import lexicon.resources.generated.resources.conversation_recap_new_words
import lexicon.resources.generated.resources.conversation_recap_none
import lexicon.resources.generated.resources.conversation_recap_save
import lexicon.resources.generated.resources.conversation_recap_saved
import lexicon.resources.generated.resources.conversation_recap_title
import lexicon.resources.generated.resources.conversation_talk_again
import org.jetbrains.compose.resources.stringResource
import theme.Theme

@Composable
internal fun ConversationRecapContent(phase: ConversationPhase.Recap, actions: ConversationActions) {
    val recap = phase.recap
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = Theme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
        ) {
            Text(
                text = stringResource(
                    if (recap != null) Res.string.conversation_recap_title else Res.string.conversation_recap_none,
                ),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (recap != null) {
                Text(text = recap.summary, style = MaterialTheme.typography.bodyLarge)
                if (recap.mistakes.isNotEmpty()) {
                    RecapSection(stringResource(Res.string.conversation_recap_mistakes)) {
                        recap.mistakes.forEach { mistake ->
                            RecapRow(
                                title = mistake.corrected,
                                detail = listOf(mistake.original, mistake.note).filter { it.isNotBlank() }
                                    .joinToString(" · "),
                            )
                        }
                    }
                }
                if (recap.newWords.isNotEmpty()) {
                    RecapSection(stringResource(Res.string.conversation_recap_new_words)) {
                        recap.newWords.forEach { word -> RecapRow(title = word.term, detail = word.translation) }
                    }
                }
            }
        }
        val words = recap?.newWords.orEmpty()
        val saved = phase.savedWords
        when {
            saved != null -> Text(
                text = stringResource(Res.string.conversation_recap_saved, saved),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = Theme.spacing.sm),
            )
            words.isNotEmpty() -> SheetPrimaryButton(
                text = stringResource(Res.string.conversation_recap_save, words.size),
                onClick = actions.onSaveWords,
                modifier = Modifier.fillMaxWidth().padding(top = Theme.spacing.sm),
            )
        }
        SheetTextButton(
            text = stringResource(Res.string.conversation_talk_again),
            onClick = actions.onRestart,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth(),
        )
        SheetTextButton(
            text = stringResource(Res.string.conversation_close),
            onClick = actions.onDismiss,
            modifier = Modifier.fillMaxWidth().padding(bottom = Theme.spacing.sm),
        )
    }
}

@Composable
private fun RecapSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        SheetSectionLabel(title)
        SheetGroup { content() }
    }
}

@Composable
private fun RecapRow(title: String, detail: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.sm)) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        if (detail.isNotBlank()) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
