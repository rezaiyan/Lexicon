package presentation.ui.components.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import presentation.ui.components.SettingsCard
import presentation.ui.components.label
import domain.settings.model.ThemeMode
import theme.AppColors
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.theme

@Composable
fun ThemeSettingsCard(
    themeMode: ThemeMode,
    onShowThemeDialog: () -> Unit
) {
    SettingsCard(
        icon = Icons.Default.DarkMode,
        title = stringResource(Res.string.theme),
        subtitle = themeMode.label(),
        iconBackgroundColor = AppColors.settingsThemeIcon,
        onClick = onShowThemeDialog
    )
}
