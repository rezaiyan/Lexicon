package feature.profile.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.runtime.Composable
import components.sheet.ConfirmSheetContent
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.cancel
import lexicon.resources.generated.resources.logout
import lexicon.resources.generated.resources.logout_message
import lexicon.resources.generated.resources.logout_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun LogoutDialogContent(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ConfirmSheetContent(
        icon = Icons.AutoMirrored.Rounded.Logout,
        title = stringResource(Res.string.logout_title),
        message = stringResource(Res.string.logout_message),
        confirmText = stringResource(Res.string.logout),
        onConfirm = onConfirm,
        dismissText = stringResource(Res.string.cancel),
        onDismiss = onDismiss,
    )
}
