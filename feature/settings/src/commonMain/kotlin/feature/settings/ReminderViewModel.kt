package feature.settings

import analytics.IAnalyticsTracker
import androidx.lifecycle.viewModelScope
import core.base.BaseViewModel
import domain.celebration.usecase.ObserveCelebrationPrefsUseCase
import domain.celebration.usecase.SetCelebrationsEnabledUseCase
import domain.settings.usecase.ObserveReminderHourUseCase
import domain.settings.usecase.RefreshReminderHourUseCase
import domain.settings.usecase.SetReminderHourUseCase
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

data class ReminderState(
    /** Local hour picked for reminders; null while the server learns the best one. */
    val hour: Int? = null,
    val celebrationsEnabled: Boolean = true,
)

/** The switches for what brings a learner back: when reminders come, and the milestone and weekly moments. */
class ReminderViewModel(
    observeReminderHour: ObserveReminderHourUseCase,
    refreshReminderHour: RefreshReminderHourUseCase,
    private val setReminderHour: SetReminderHourUseCase,
    observeCelebrationPrefs: ObserveCelebrationPrefsUseCase,
    private val setCelebrationsEnabled: SetCelebrationsEnabledUseCase,
    private val analyticsTracker: IAnalyticsTracker,
) : BaseViewModel<ReminderState, Nothing>() {

    override fun initialState() = ReminderState()

    init {
        viewModelScope.launch {
            observeReminderHour(Unit).catch { emit(null) }.collect { updateState { copy(hour = it) } }
        }
        viewModelScope.launch {
            observeCelebrationPrefs(Unit).catch { }.collect { updateState { copy(celebrationsEnabled = it.enabled) } }
        }
        viewModelScope.launch { refreshReminderHour(Unit) }
    }

    fun setHour(hour: Int?) {
        analyticsTracker.logEvent("reminder_time_picked", mapOf("hour" to (hour?.toString() ?: "auto")))
        viewModelScope.launch { setReminderHour(hour) }
    }

    fun setCelebrations(enabled: Boolean) {
        analyticsTracker.logEvent("celebrations_toggled", mapOf("enabled" to enabled.toString()))
        viewModelScope.launch { setCelebrationsEnabled(enabled) }
    }
}
