package presentation.ui.components.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import presentation.ui.components.SettingsCard
import theme.AppColors
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.pace_title
import lexicon.resources.generated.resources.settings_pace_subtitle

@Composable
fun DailyGoalSettingsCard(
    wordsPerDay: Int,
    onClick: () -> Unit
) {
    SettingsCard(
        icon = Icons.Default.TrackChanges,
        title = stringResource(Res.string.pace_title),
        subtitle = pluralStringResource(Res.plurals.settings_pace_subtitle, wordsPerDay, wordsPerDay),
        iconBackgroundColor = AppColors.settingsDailyGoalIcon,
        onClick = onClick
    )
}
