package feature.sharing.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import components.GroupedRow
import components.PrimaryButton
import components.sheet.SheetPage
import domain.sharing.model.InviteOverview
import expects.getShareService
import feature.sharing.InviteViewModel
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.app_name
import lexicon.resources.generated.resources.invite_body
import lexicon.resources.generated.resources.invite_limit
import lexicon.resources.generated.resources.invite_message
import lexicon.resources.generated.resources.invite_row
import lexicon.resources.generated.resources.invite_row_line
import lexicon.resources.generated.resources.invite_status
import org.jetbrains.compose.resources.stringResource
import overlay.LocalOverlayHost
import overlay.bottomsheet.showSizeToFitBottomSheet

/** "Invite a friend" on You; nothing at all while invites are switched off. */
@Composable
fun InviteRow(viewModel: InviteViewModel) {
    val state by viewModel.state()
    val invites = state.invites ?: return
    val overlayHost = LocalOverlayHost.current
    GroupedRow(
        title = stringResource(Res.string.invite_row),
        subtitle = stringResource(Res.string.invite_row_line, invites.credits),
        icon = Icons.Rounded.GroupAdd,
        onClick = {
            viewModel.refresh()
            overlayHost.showSizeToFitBottomSheet(tag = "invite") { nav ->
                val current by viewModel.state()
                InvitePage(current.invites ?: invites, viewModel::onInviteSent, onClose = nav::dismiss)
            }
        },
    )
}

@Composable
private fun InvitePage(invites: InviteOverview, onSent: () -> Unit, onClose: () -> Unit) {
    val title = stringResource(Res.string.app_name)
    val message = stringResource(Res.string.invite_message, invites.credits)
    var isCopied by remember { mutableStateOf(false) }
    SheetPage(
        title = stringResource(Res.string.invite_row),
        subtitle = stringResource(Res.string.invite_body, invites.credits),
        onClose = onClose,
        footer = {
            PrimaryButton(
                text = shareLabel(isCopied),
                onClick = {
                    getShareService().share(title, "$message\n${invites.url}")
                    isCopied = isWeb
                    onSent()
                },
            )
        },
    ) {
        if (invites.joined > 0) {
            Text(
                stringResource(Res.string.invite_status, invites.joined, invites.rewarded),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        if (invites.remaining == 0) {
            Text(
                stringResource(Res.string.invite_limit),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
