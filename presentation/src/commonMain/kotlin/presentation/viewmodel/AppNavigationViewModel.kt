package presentation.viewmodel

import analytics.IAnalyticsTracker
import androidx.lifecycle.viewModelScope
import core.base.BaseViewModel
import core.common.NoParamUseCase
import core.common.fold
import core.common.getOrDefault
import core.common.getOrElse
import core.common.getOrNull
import domain.focus.usecase.MarkMovedNoteSeenUseCase
import domain.onboarding.model.GuestProgress
import domain.onboarding.model.OnboardingPreferences
import domain.onboarding.model.SuggestedVocabulary
import domain.onboarding.repository.IOnboardingRepository
import domain.onboarding.usecase.GetGuestProgressUseCase
import domain.startup.model.AppStartupDestination
import domain.startup.usecase.DetermineAppStartupStateUseCase
import domain.startup.usecase.DeterminePostAuthDestinationUseCase
import domain.streak.usecase.RecordStreakActivityUseCase
import domain.word.add.model.WordOrigin
import domain.word.add.usecase.AddStarterWordsUseCase
import domain.word.add.usecase.UploadPendingWordsUseCase
import feature.auth.AuthPhase
import feature.onboarding.model.OnboardingStage
import kotlin.time.Clock
import kotlinx.coroutines.launch
import presentation.model.AppUiState

/** Which part of the app is on screen: the first run, sign-in, or the app itself. */
@Suppress(
    "LongParameterList", // each is one step of getting someone from install to the app
    "TooManyFunctions", // one event-sink method per way on
)
class AppNavigationViewModel(
    private val onboardingRepository: IOnboardingRepository,
    private val retryAnalyticsSyncUseCase: NoParamUseCase<Unit>,
    private val determineAppStartupStateUseCase: DetermineAppStartupStateUseCase,
    private val determinePostAuthDestinationUseCase: DeterminePostAuthDestinationUseCase,
    private val addStarterWordsUseCase: AddStarterWordsUseCase,
    private val getGuestProgress: GetGuestProgressUseCase,
    private val recordStreakActivity: RecordStreakActivityUseCase,
    private val uploadPendingWordsUseCase: UploadPendingWordsUseCase,
    private val markMovedNoteSeen: MarkMovedNoteSeenUseCase,
    private val analytics: IAnalyticsTracker,
) : BaseViewModel<AppUiState, Nothing>() {

    override fun initialState(): AppUiState = AppUiState.Auth()

    /** Onboarding starts so far; see [AppUiState.Onboarding.run]. */
    private var runs = 0

    /** What the learner answered before the first session, for the words prepared after it. */
    private var preferences: OnboardingPreferences? = null

    /** Non-composable read for Android splash screen keep-on-screen condition. */
    val isVerifying: Boolean get() = (currentState as? AppUiState.Auth)?.phase == AuthPhase.Verifying

    private var leftAt: Long? = null
    private var isOpen = false

    /** The app is on screen. A short trip to another app is still the same visit. */
    fun onAppVisible(now: Long = Clock.System.now().toEpochMilliseconds()) {
        val awayFor = leftAt?.let { now - it }
        if (!isOpen || (awayFor != null && awayFor > NEW_VISIT_AFTER_MS)) analytics.logEvent("app_opened")
        isOpen = true
        leftAt = null
    }

    fun onAppHidden(now: Long = Clock.System.now().toEpochMilliseconds()) {
        leftAt = now
        analytics.flush()
    }

    fun onSessionVerified(isAuthenticated: Boolean) {
        // Retry what failed to reach the server in a previous run (analytics, words added offline) — fire-and-forget.
        if (isAuthenticated) {
            viewModelScope.launch { retryAnalyticsSyncUseCase(Unit) }
            viewModelScope.launch { uploadPendingWordsUseCase(Unit) }
        }
        viewModelScope.launch {
            determineAppStartupStateUseCase(isAuthenticated).fold(
                onSuccess = { destination -> show(destination) },
                onFailure = { updateState { AppUiState.Auth(phase = AuthPhase.LoginRequired) } }
            )
        }
    }

    /** "I have an account" on the welcome screen. */
    fun onHaveAccount() {
        updateState { AppUiState.Auth(phase = AuthPhase.LoginRequired, fromFirstRun = true) }
    }

    /** Back from there. The first run picks up where it was. */
    fun onBackToFirstRun() {
        updateState { AppUiState.Onboarding(OnboardingStage.Guest, run = runs) }
    }

    /** The first words are picked: they go into the library, and straight into a session. */
    fun onStartFirstSession(words: List<SuggestedVocabulary>, preferences: OnboardingPreferences) {
        val isGuest = (currentState as? AppUiState.Onboarding ?: return).stage == OnboardingStage.Guest
        viewModelScope.launch {
            // Nothing added and nothing there means storage failed; the page stays and the learner can try again.
            val added = addStarterWords(words)
            if (added == 0 && guestProgress().words.isEmpty()) return@launch
            updateState { AppUiState.FirstSession(isGuest, preferences) }
        }
    }

    /** The first session is over, finished or not. */
    fun onFirstSessionDone() {
        val session = currentState as? AppUiState.FirstSession ?: return
        viewModelScope.launch {
            val progress = guestProgress()
            analytics.logEvent(
                "first_session_finished",
                mapOf("guest" to session.isGuest.toString(), "reviewed" to progress.reviewedToday.toString()),
            )
            preferences = session.preferences
            if (session.isGuest) showSaveProgress(progress) else startOnboarding(OnboardingStage.Setup)
        }
    }

    /** Sign-in finished, wherever it was started from, with the account's words already on the device. */
    fun onSignedIn() {
        val auth = currentState as? AppUiState.Auth ?: return
        viewModelScope.launch {
            if (auth.progress != null) {
                onGuestSignedIn(auth.progress)
            } else if (onboardingRepository.hasCompletedOnboarding().getOrDefault(false)) {
                updateState { AppUiState.Ready }
            } else {
                // Also when the flag was cleared because the account was deleted.
                val destination = determinePostAuthDestinationUseCase(Unit)
                    .getOrElse { AppStartupDestination.Onboarding }
                show(destination)
            }
        }
    }

    private suspend fun onGuestSignedIn(progress: GuestProgress) {
        // What the server couldn't be told while nobody was signed in.
        viewModelScope.launch {
            retryAnalyticsSyncUseCase(Unit)
            if (progress.reviewedToday > 0) recordStreakActivity(progress.reviewedToday)
        }
        val isReturning = guestProgress().words.size > progress.words.size
        analytics.logEvent("guest_signed_in", mapOf("returning" to isReturning.toString()))
        // From here on this is someone's app, even if they leave before the last questions.
        finishOnboarding()
        if (isReturning) updateState { AppUiState.Ready } else startOnboarding(OnboardingStage.Setup)
    }

    fun onNavigateToVocabularyPreview(words: List<SuggestedVocabulary>) {
        updateState { AppUiState.VocabularyPreview(words) }
    }

    /**
     * Ends onboarding (the user is already signed in): adds the extra [words] they picked, if any, and
     * opens the app. A failed import doesn't block entry.
     */
    fun onOnboardingFinished(words: List<SuggestedVocabulary>) {
        viewModelScope.launch {
            addStarterWords(words)
            finishOnboarding()
            updateState { AppUiState.Ready }
        }
    }

    fun onLogout() {
        updateState { AppUiState.Auth(phase = AuthPhase.LoginRequired) }
    }

    private suspend fun addStarterWords(words: List<SuggestedVocabulary>): Int {
        val added = addStarterWordsUseCase(words).getOrNull()?.added ?: 0
        if (added > 0) analytics.logWordsImported(added, WordOrigin.Onboarding.analyticsName)
        return added
    }

    private suspend fun finishOnboarding() {
        onboardingRepository.markOnboardingCompleted()
        // Someone new never knew the old tabs, so nothing "moved" for them.
        markMovedNoteSeen(Unit)
    }

    private suspend fun guestProgress(): GuestProgress =
        getGuestProgress(Unit).getOrDefault(GuestProgress(emptyList(), reviewedToday = 0))

    private fun startOnboarding(stage: OnboardingStage) {
        val answers = preferences.takeIf { stage == OnboardingStage.Setup }
        runs++
        updateState { AppUiState.Onboarding(stage, answers, runs) }
    }

    private fun showSaveProgress(progress: GuestProgress) {
        analytics.logEvent("save_progress_shown", mapOf("words" to progress.words.size.toString()))
        updateState { AppUiState.Auth(phase = AuthPhase.LoginRequired, progress = progress) }
    }

    private fun show(destination: AppStartupDestination) = when (destination) {
        AppStartupDestination.Ready -> updateState { AppUiState.Ready }
        AppStartupDestination.FirstRun -> startOnboarding(OnboardingStage.Guest)
        AppStartupDestination.Onboarding -> startOnboarding(OnboardingStage.SignedIn)
        AppStartupDestination.RequiresAuth -> updateState { AppUiState.Auth(phase = AuthPhase.LoginRequired) }
        is AppStartupDestination.SaveProgress -> showSaveProgress(destination.progress)
    }

    private companion object {
        /** The same limit Google Analytics uses for a new session. */
        const val NEW_VISIT_AFTER_MS = 30 * 60 * 1000L
    }
}
