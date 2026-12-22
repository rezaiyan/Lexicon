package presentation.ui.components.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.runtime.Composable
import domain.settings.model.ThemeMode
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.theme
import org.jetbrains.compose.resources.stringResource
import presentation.ui.components.SettingsCard
import presentation.ui.components.label

@Composable
fun ThemeSettingsCard(
    themeMode: ThemeMode,
    onShowThemeDialog: () -> Unit
) {
    SettingsCard(
        icon = Icons.Rounded.DarkMode,
        title = stringResource(Res.string.theme),
        subtitle = themeMode.label(),
        onClick = onShowThemeDialog
    )
}
