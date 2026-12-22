package feature.sharing.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import components.PrimaryButton
import components.sheet.SheetPage
import components.sheet.SheetTextButton
import core.getPlatformName
import events.OnEvents
import expects.getShareService
import feature.sharing.ShareTagEffect
import feature.sharing.ShareTagViewModel
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.copy_link
import lexicon.resources.generated.resources.link_copied
import lexicon.resources.generated.resources.share_link
import lexicon.resources.generated.resources.share_list_body
import lexicon.resources.generated.resources.share_list_message
import lexicon.resources.generated.resources.share_list_refresh
import lexicon.resources.generated.resources.share_list_title
import lexicon.resources.generated.resources.sharing_failed
import lexicon.resources.generated.resources.stop_sharing
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Says what a shared tag shows and hides, then hands the link to the platform's share sheet. */
@Composable
fun ShareTagPage(tagId: Long, tagName: String) {
    val viewModel = koinViewModel<ShareTagViewModel>()
    val state by viewModel.state()
    LaunchedEffect(tagId) { viewModel.load(tagId) }
    val message = stringResource(Res.string.share_list_message, tagName)
    var isCopied by remember { mutableStateOf(false) }
    OnEvents(viewModel.effects) { effect ->
        when (effect) {
            is ShareTagEffect.Send -> {
                getShareService().share(tagName, "$message\n${effect.url}")
                isCopied = isWeb
            }
        }
    }

    SheetPage(
        title = stringResource(Res.string.share_list_title),
        subtitle = tagName,
        footer = {
            PrimaryButton(
                text = shareLabel(isCopied),
                onClick = { viewModel.share(tagId) },
                isLoading = state.isBusy,
            )
            if (state.link != null) {
                SheetTextButton(
                    text = stringResource(Res.string.stop_sharing),
                    onClick = {
                        isCopied = false
                        viewModel.stopSharing(tagId)
                    },
                    enabled = !state.isBusy,
                )
            }
        },
    ) {
        Text(stringResource(Res.string.share_list_body), style = MaterialTheme.typography.bodyLarge)
        if (state.link != null) {
            Text(
                stringResource(Res.string.share_list_refresh),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.failed) SharingFailed()
    }
}

/** A browser has no share sheet every platform supports, so the web app copies the link instead. */
internal val isWeb = getPlatformName() == "Web"

@Composable
internal fun shareLabel(isCopied: Boolean): String = stringResource(
    when {
        isCopied -> Res.string.link_copied
        isWeb -> Res.string.copy_link
        else -> Res.string.share_link
    },
)

@Composable
internal fun SharingFailed() {
    Text(
        stringResource(Res.string.sharing_failed),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}
