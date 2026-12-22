package presentation.ui.components.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.runtime.Composable
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.pace_title
import lexicon.resources.generated.resources.settings_pace_subtitle
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import presentation.ui.components.SettingsCard

@Composable
fun DailyGoalSettingsCard(
    wordsPerDay: Int,
    onClick: () -> Unit
) {
    SettingsCard(
        icon = Icons.Rounded.TrackChanges,
        title = stringResource(Res.string.pace_title),
        subtitle = pluralStringResource(Res.plurals.settings_pace_subtitle, wordsPerDay, wordsPerDay),
        onClick = onClick
    )
}
