package feature.sharing

import analytics.IAnalyticsTracker
import androidx.lifecycle.viewModelScope
import core.base.BaseViewModel
import core.common.fold
import domain.sharing.model.InviteOverview
import domain.sharing.usecase.AcceptPendingInviteUseCase
import domain.sharing.usecase.GetInvitesUseCase
import domain.sharing.usecase.ObservePendingInviteUseCase
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/** [invites] is null while unknown and when invites are switched off: the app then doesn't offer them. */
data class InviteState(val invites: InviteOverview? = null)

sealed interface InviteEffect {
    /** This account joined through a friend's link. */
    data object Accepted : InviteEffect
}

/** The learner's own invite link, and the friend's one the app was opened with. */
class InviteViewModel(
    private val getInvites: GetInvitesUseCase,
    private val acceptPendingInvite: AcceptPendingInviteUseCase,
    private val analytics: IAnalyticsTracker,
    observePendingInvite: ObservePendingInviteUseCase,
) : BaseViewModel<InviteState, InviteEffect>() {

    override fun initialState() = InviteState()

    init {
        refresh()
        viewModelScope.launch {
            observePendingInvite(Unit).filterNotNull().collect {
                acceptPendingInvite(Unit).fold(
                    onSuccess = { accepted ->
                        if (!accepted) return@fold
                        analytics.logEvent("invite_accepted", null)
                        emitEffect(InviteEffect.Accepted)
                    },
                    onFailure = { },
                )
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            getInvites(Unit).fold(onSuccess = { updateState { copy(invites = it) } }, onFailure = { })
        }
    }

    fun onInviteSent() = analytics.logEvent("invite_sent", null)
}
