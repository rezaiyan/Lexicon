package feature.study.ui.conversation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import feature.study.ui.components.PracticeModeTile
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.conversation_card_subtitle
import lexicon.resources.generated.resources.conversation_title
import org.jetbrains.compose.resources.stringResource

/** Study-tab entry point for the voice conversation partner. */
@Composable
fun ConversationCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    PracticeModeTile(
        title = stringResource(Res.string.conversation_title),
        subtitle = stringResource(Res.string.conversation_card_subtitle),
        icon = Icons.Rounded.RecordVoiceOver,
        accent = MaterialTheme.colorScheme.tertiary,
        enabled = true,
        onClick = onClick,
        modifier = modifier,
    )
}
