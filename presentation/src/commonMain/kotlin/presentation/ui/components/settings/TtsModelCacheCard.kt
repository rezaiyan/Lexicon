package presentation.ui.components.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.runtime.Composable
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.tts_models
import lexicon.resources.generated.resources.tts_models_subtitle
import org.jetbrains.compose.resources.stringResource
import presentation.ui.components.SettingsCard

@Composable
fun TtsModelCacheCard(
    onClick: () -> Unit,
    showDivider: Boolean = true,
) {
    SettingsCard(
        icon = Icons.Rounded.RecordVoiceOver,
        title = stringResource(Res.string.tts_models),
        subtitle = stringResource(Res.string.tts_models_subtitle),
        onClick = onClick,
        showDivider = showDivider,
    )
}
