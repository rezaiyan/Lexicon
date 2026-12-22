package presentation.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import components.HourPicker
import components.PrimaryButton
import components.hourLabel
import components.sheet.ConfirmSheetContent
import components.sheet.SheetGroup
import components.sheet.SheetPage
import components.sheet.SheetSwitchRow
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.done
import lexicon.resources.generated.resources.notification_enable_notifications
import lexicon.resources.generated.resources.notification_gentle_reminders
import lexicon.resources.generated.resources.notification_maybe_later
import lexicon.resources.generated.resources.notification_missing_nudges
import lexicon.resources.generated.resources.notification_open_settings
import lexicon.resources.generated.resources.notification_permission_message
import lexicon.resources.generated.resources.notification_permission_title
import lexicon.resources.generated.resources.notification_settings_subtitle
import lexicon.resources.generated.resources.notification_settings_title
import lexicon.resources.generated.resources.notification_stay_motivated
import lexicon.resources.generated.resources.notification_study_reminders
import lexicon.resources.generated.resources.notification_study_reminders_subtitle
import lexicon.resources.generated.resources.reminder_time_auto
import lexicon.resources.generated.resources.reminder_time_auto_hint
import lexicon.resources.generated.resources.reminder_time_hint
import lexicon.resources.generated.resources.reminder_time_title
import org.jetbrains.compose.resources.stringResource
import theme.Theme

@Composable
fun NotificationPermissionContent(
    onDismiss: () -> Unit,
    onEnableNotifications: () -> Unit
) {
    ConfirmSheetContent(
        icon = Icons.Rounded.Notifications,
        title = stringResource(Res.string.notification_permission_title),
        message = stringResource(Res.string.notification_permission_message),
        confirmText = stringResource(Res.string.notification_open_settings),
        onConfirm = onEnableNotifications,
        dismissText = stringResource(Res.string.notification_maybe_later),
        onDismiss = onDismiss,
        onClose = onDismiss,
    )
}

@Composable
fun NotificationSettingsContent(
    notificationsEnabled: Boolean,
    systemNotificationsEnabled: Boolean,
    reviewRemindersEnabled: Boolean,
    onNotificationsToggle: (Boolean) -> Unit,
    onReviewRemindersToggle: (Boolean) -> Unit,
    reminderHour: Int?,
    onReminderHourSelected: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    SheetPage(
        title = stringResource(Res.string.notification_settings_title),
        subtitle = stringResource(Res.string.notification_settings_subtitle),
        onClose = onDismiss,
        footer = {
            PrimaryButton(text = stringResource(Res.string.done), onClick = onDismiss)
        },
    ) {
        SheetGroup {
            SheetSwitchRow(
                title = stringResource(Res.string.notification_enable_notifications),
                subtitle = if (notificationsEnabled) {
                    stringResource(Res.string.notification_stay_motivated)
                } else {
                    stringResource(Res.string.notification_missing_nudges)
                },
                icon = Icons.Rounded.Notifications,
                checked = notificationsEnabled,
                onCheckedChange = onNotificationsToggle,
                enabled = systemNotificationsEnabled,
                showDivider = true,
            )
            SheetSwitchRow(
                title = stringResource(Res.string.notification_study_reminders),
                subtitle = stringResource(Res.string.notification_study_reminders_subtitle),
                icon = Icons.Rounded.Schedule,
                checked = reviewRemindersEnabled,
                onCheckedChange = onReviewRemindersToggle,
                enabled = notificationsEnabled,
                showDivider = false,
            )
        }
        if (notificationsEnabled) {
            ReminderTime(reminderHour, onReminderHourSelected)
            Text(
                stringResource(Res.string.notification_gentle_reminders),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReminderTime(hour: Int?, onSelect: (Int?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
        Text(
            stringResource(Res.string.reminder_time_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        HourPicker(hour, automaticLabel = stringResource(Res.string.reminder_time_auto), onSelect = onSelect)
        Text(
            text = if (hour == null) {
                stringResource(Res.string.reminder_time_auto_hint)
            } else {
                stringResource(Res.string.reminder_time_hint, hourLabel(hour))
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
