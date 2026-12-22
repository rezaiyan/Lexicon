package presentation.ui.components.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.runtime.Composable
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.tag_manager
import lexicon.resources.generated.resources.tag_manager_subtitle
import org.jetbrains.compose.resources.stringResource
import presentation.ui.components.SettingsCard

@Composable
fun TagManagerCard(onClick: () -> Unit) {
    SettingsCard(
        icon = Icons.Rounded.LocalOffer,
        title = stringResource(Res.string.tag_manager),
        subtitle = stringResource(Res.string.tag_manager_subtitle),
        onClick = onClick
    )
}
