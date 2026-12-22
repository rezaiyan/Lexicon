package feature.sharing

import analytics.IAnalyticsTracker
import androidx.lifecycle.viewModelScope
import core.base.BaseViewModel
import core.common.fold
import domain.sharing.model.ShareLink
import domain.sharing.usecase.GetTagLinkUseCase
import domain.sharing.usecase.ShareTagUseCase
import domain.sharing.usecase.StopSharingTagUseCase
import kotlinx.coroutines.launch

data class ShareTagState(
    /** Set while the tag is shared. */
    val link: ShareLink? = null,
    val isBusy: Boolean = false,
    val failed: Boolean = false,
)

sealed interface ShareTagEffect {
    /** The link shows the tag's current words: hand it to the share sheet. */
    data class Send(val url: String) : ShareTagEffect
}

/** Shares one tag as a link anyone can open. */
class ShareTagViewModel(
    private val getTagLink: GetTagLinkUseCase,
    private val shareTag: ShareTagUseCase,
    private val stopSharingTag: StopSharingTagUseCase,
    private val analytics: IAnalyticsTracker,
) : BaseViewModel<ShareTagState, ShareTagEffect>() {

    override fun initialState() = ShareTagState()

    fun load(tagId: Long) {
        updateState { ShareTagState() }
        viewModelScope.launch {
            // Only decides whether "Stop sharing" is offered; sharing itself says when the server is away
            getTagLink(tagId).fold(onSuccess = { updateState { copy(link = it) } }, onFailure = { })
        }
    }

    fun share(tagId: Long) = change {
        shareTag(tagId).fold(
            onSuccess = { link ->
                updateState { copy(link = link, isBusy = false) }
                emitEffect(ShareTagEffect.Send(link.url))
                analytics.logEvent("list_shared", mapOf("words" to link.wordCount.toString()))
            },
            onFailure = { updateState { copy(isBusy = false, failed = true) } },
        )
    }

    fun stopSharing(tagId: Long) = change {
        stopSharingTag(tagId).fold(
            onSuccess = { updateState { ShareTagState() } },
            onFailure = { updateState { copy(isBusy = false, failed = true) } },
        )
    }

    private fun change(block: suspend () -> Unit) {
        if (currentState.isBusy) return
        updateState { copy(isBusy = true, failed = false) }
        viewModelScope.launch { block() }
    }
}
