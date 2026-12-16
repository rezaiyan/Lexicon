package feature.study.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import components.sheet.SheetGroup
import components.sheet.SheetSectionLabel
import components.sheet.SheetTextButton
import domain.conversation.model.PartnerMemory
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.conversation_memory_facts
import lexicon.resources.generated.resources.conversation_memory_forget
import lexicon.resources.generated.resources.conversation_memory_forget_all
import lexicon.resources.generated.resources.conversation_memory_hint
import lexicon.resources.generated.resources.conversation_memory_level
import lexicon.resources.generated.resources.conversation_memory_mistake_count
import lexicon.resources.generated.resources.conversation_memory_mistakes
import lexicon.resources.generated.resources.conversation_memory_title
import org.jetbrains.compose.resources.stringResource
import theme.Theme

/** What the partner remembers in the selected language, each item erasable. */
@Composable
internal fun MemorySection(memory: PartnerMemory, actions: ConversationActions) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        SheetSectionLabel(stringResource(Res.string.conversation_memory_title))
        Text(
            text = stringResource(Res.string.conversation_memory_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        memory.level?.let {
            Text(
                text = stringResource(Res.string.conversation_memory_level, it.name),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
        if (memory.facts.isNotEmpty()) {
            Text(stringResource(Res.string.conversation_memory_facts), style = MaterialTheme.typography.labelLarge)
            SheetGroup {
                memory.facts.forEach { fact -> MemoryRow(title = fact, detail = null) { actions.onForgetFact(fact) } }
            }
        }
        if (memory.mistakes.isNotEmpty()) {
            Text(stringResource(Res.string.conversation_memory_mistakes), style = MaterialTheme.typography.labelLarge)
            SheetGroup {
                memory.mistakes.forEach { mistake ->
                    val count = stringResource(Res.string.conversation_memory_mistake_count, mistake.count)
                    MemoryRow(
                        title = "${mistake.pattern} · $count",
                        detail = mistake.example.ifBlank { null },
                    ) { actions.onForgetMistake(mistake.pattern) }
                }
            }
        }
        SheetTextButton(
            text = stringResource(Res.string.conversation_memory_forget_all),
            onClick = actions.onClearMemory,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun MemoryRow(title: String, detail: String?, onForget: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = Theme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(vertical = Theme.spacing.xs)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onForget) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.conversation_memory_forget))
        }
    }
}
