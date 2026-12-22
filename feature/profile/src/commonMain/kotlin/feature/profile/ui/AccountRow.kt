package feature.profile.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import components.GroupedRow
import core.common.UiState
import feature.profile.ProfileViewModel
import feature.profile.ui.components.statusText
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.account_section
import lexicon.resources.generated.resources.credits_balance_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** The way into the account from the You tab: who is signed in, the plan and the AI credits left. */
@Composable
fun AccountRow(onClick: () -> Unit) {
    val viewModel = koinViewModel<ProfileViewModel>()
    val state by viewModel.state()
    val profile = (state as? UiState.Loaded)?.value
    val credits = profile?.credits?.balance
    GroupedRow(
        title = profile?.userInfo?.shownName ?: stringResource(Res.string.account_section),
        subtitle = listOfNotNull(
            profile?.let { statusText(it.subscriptionStatus) },
            credits?.let { pluralStringResource(Res.plurals.credits_balance_title, it, it) },
        ).joinToString(" · ").ifEmpty { null },
        icon = Icons.Rounded.Person,
        onClick = onClick,
        showDivider = false,
    )
}
