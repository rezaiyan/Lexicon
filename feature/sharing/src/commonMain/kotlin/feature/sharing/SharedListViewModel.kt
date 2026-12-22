package feature.sharing

import analytics.IAnalyticsTracker
import androidx.lifecycle.viewModelScope
import core.base.BaseViewModel
import core.common.fold
import domain.sharing.model.SharedList
import domain.sharing.usecase.AddSharedListUseCase
import domain.sharing.usecase.OpenSharedListUseCase
import domain.word.add.model.WordOrigin
import kotlinx.coroutines.launch

data class SharedListState(
    /** Null when the link could not be opened: offline, or no longer shared. */
    val list: SharedList? = null,
    val isLoading: Boolean = true,
    val isAdding: Boolean = false,
    val addFailed: Boolean = false,
)

sealed interface SharedListEffect {
    data class Added(val added: Int) : SharedListEffect
}

/** A word list someone shared: look at it, then add it. */
class SharedListViewModel(
    private val openSharedList: OpenSharedListUseCase,
    private val addSharedList: AddSharedListUseCase,
    private val analytics: IAnalyticsTracker,
) : BaseViewModel<SharedListState, SharedListEffect>() {

    override fun initialState() = SharedListState()

    fun open(token: String) {
        updateState { SharedListState() }
        viewModelScope.launch {
            openSharedList(token).fold(
                onSuccess = { list ->
                    updateState { copy(list = list, isLoading = false) }
                    analytics.logEvent("shared_list_opened", mapOf("words" to list.words.size.toString()))
                },
                onFailure = { updateState { copy(isLoading = false) } },
            )
        }
    }

    fun add() {
        val list = currentState.list ?: return
        if (currentState.isAdding) return
        updateState { copy(isAdding = true, addFailed = false) }
        viewModelScope.launch {
            addSharedList(list).fold(
                onSuccess = { outcome ->
                    updateState { copy(isAdding = false) }
                    emitEffect(SharedListEffect.Added(outcome.added))
                    if (outcome.added > 0) {
                        analytics.logWordsImported(outcome.added, WordOrigin.SharedList.analyticsName)
                    }
                },
                onFailure = { updateState { copy(isAdding = false, addFailed = true) } },
            )
        }
    }
}
