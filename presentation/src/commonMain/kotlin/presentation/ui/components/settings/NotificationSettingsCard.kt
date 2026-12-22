package presentation.ui.components.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.notification_disabled
import lexicon.resources.generated.resources.notification_on
import lexicon.resources.generated.resources.notification_permission_required
import lexicon.resources.generated.resources.notifications
import org.jetbrains.compose.resources.stringResource
import presentation.ui.components.SettingsCard

@Composable
fun NotificationSettingsCard(
    systemNotificationsEnabled: Boolean,
    notificationsEnabled: Boolean,
    onEnable: () -> Unit
) {
    val isError = !systemNotificationsEnabled

    SettingsCard(
        icon = Icons.Rounded.Notifications,
        title = stringResource(Res.string.notifications),
        subtitle = if (isError) stringResource(Res.string.notification_permission_required) else null,
        value = when {
            isError -> null
            notificationsEnabled -> stringResource(Res.string.notification_on)
            else -> stringResource(Res.string.notification_disabled)
        },
        onClick = onEnable,
        iconTint = if (isError) MaterialTheme.colorScheme.error else null,
        iconBackgroundColor = with(MaterialTheme.colorScheme) { if (isError) error else onSurfaceVariant },
        subtitleColor = if (isError) MaterialTheme.colorScheme.error else null
    )
}
