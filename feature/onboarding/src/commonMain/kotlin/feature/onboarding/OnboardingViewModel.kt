package feature.onboarding

import analytics.IAnalyticsTracker
import androidx.lifecycle.viewModelScope
import core.base.BaseViewModel
import core.common.getOrDefault
import domain.notifications.repository.INotificationRepository
import domain.onboarding.model.OnboardingPreferences
import domain.onboarding.model.ProficiencyLevel
import domain.onboarding.model.StarterPack
import domain.onboarding.model.SuggestedVocabulary
import domain.onboarding.usecase.SubmitPreferencesUseCase
import domain.settings.usecase.SetDailyGoalWordsUseCase
import domain.settings.usecase.SetReminderHourUseCase
import feature.onboarding.model.DailyGoalOption
import feature.onboarding.model.OnboardingEffect
import feature.onboarding.model.OnboardingStage
import feature.onboarding.model.OnboardingStep
import feature.onboarding.model.OnboardingUiState
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import utils.Language

/**
 * One [stage] of the first run. [preferences] are the answers of the earlier stage, when this process
 * still knows them: [OnboardingStage.Setup] prepares more words from them while the learner answers.
 */
@Suppress("TooManyFunctions") // one event-sink method per answer
class OnboardingViewModel(
    private val stage: OnboardingStage,
    private val preferences: OnboardingPreferences?,
    private val submitPreferencesUseCase: SubmitPreferencesUseCase,
    private val setDailyGoalWordsUseCase: SetDailyGoalWordsUseCase,
    private val setReminderHourUseCase: SetReminderHourUseCase,
    private val notificationRepository: INotificationRepository,
    private val analyticsTracker: IAnalyticsTracker,
    private val device: DeviceInfo,
) : BaseViewModel<OnboardingUiState, OnboardingEffect>() {

    override fun initialState() = OnboardingUiState()

    private var moreWords: Deferred<List<SuggestedVocabulary>>? = null

    init {
        val code = device.languageCode()?.lowercase()
        val language = currentState.languages.firstOrNull { it.code == code }
        updateState {
            copy(
                stage = this@OnboardingViewModel.stage,
                deviceLanguage = language,
                nativeLanguage = language,
                welcomeWords = welcomeWords(language ?: Language.ENGLISH),
            )
        }
        updateState { copy(step = steps.first()) }
        analyticsTracker.logEvent("onboarding_started", mapOf("stage" to stage.name.lowercase()))
        if (stage == OnboardingStage.Setup) {
            checkReminders()
            moreWords = preferences?.let { viewModelScope.async { suggestMoreWords(it) } }
        }
    }

    private fun checkReminders() {
        if (!device.hasReminders) return
        viewModelScope.launch {
            val allowed = notificationRepository.areNotificationsEnabled().getOrDefault(true)
            updateState { copy(isReminderAsked = !allowed) }
        }
    }

    /** AI words for the answers, without the ones the starter pack already offered. Empty when that fails. */
    private suspend fun suggestMoreWords(preferences: OnboardingPreferences): List<SuggestedVocabulary> {
        val pack = StarterPack.words(preferences)
        val offered = pack.map { it.originalWord.lowercase() }.toSet()
        // By meaning too: the pack has "das Wasser" where the AI may write "Wasser".
        val meanings = pack.map { it.translation.lowercase() }.toSet()
        return submitPreferencesUseCase(preferences).getOrDefault(emptyList()).filterNot {
            it.originalWord.trim().lowercase() in offered || it.translation.trim().lowercase() in meanings
        }
    }

    fun haveAccount() {
        analyticsTracker.logEvent("onboarding_have_account")
        emitEffect(OnboardingEffect.SignIn)
    }

    fun selectTargetLanguage(language: Language) {
        updateState {
            // The native language can't be the one being learned; fall back to the phone's language.
            val native = nativeLanguage.takeIf { it != language } ?: deviceLanguage?.takeIf { it != language }
            copy(targetLanguage = language, nativeLanguage = native)
        }
        analyticsTracker.logEvent(
            "onboarding_language_selected",
            mapOf("type" to "target", "language" to language.displayName),
        )
    }

    fun selectNativeLanguage(language: Language) {
        updateState { copy(nativeLanguage = language) }
        analyticsTracker.logEvent(
            "onboarding_language_selected",
            mapOf("type" to "native", "language" to language.displayName),
        )
    }

    /** From the words back to the language they are translated into. */
    fun changeNativeLanguage() = updateState { copy(isNativeAsked = true, step = OnboardingStep.NativeLanguage) }

    fun selectLevel(level: ProficiencyLevel) {
        updateState { copy(level = level) }
        analyticsTracker.logEvent("onboarding_level_selected", mapOf("level" to level.name.lowercase()))
    }

    fun toggleWord(index: Int) = updateState {
        copy(selectedWords = if (index in selectedWords) selectedWords - index else selectedWords + index)
    }

    fun selectDailyGoal(goal: DailyGoalOption) {
        updateState { copy(dailyGoal = goal) }
    }

    fun selectReminderHour(hour: Int?) = updateState { copy(reminderHour = hour) }

    /** Primary action of the current screen. */
    fun next() {
        val state = currentState
        if (!state.canContinue || state.isBuilding) return
        when (state.step) {
            OnboardingStep.Words -> startFirstSession(state)
            OnboardingStep.DailyGoal -> {
                viewModelScope.launch { setDailyGoalWordsUseCase(state.dailyGoal.words) }
                advance()
            }
            else -> advance()
        }
    }

    /** The reminders question was answered, whatever the system dialog said. */
    fun remindersAnswered(allowed: Boolean) {
        if (currentState.step != OnboardingStep.Reminders) return
        analyticsTracker.logEvent("onboarding_reminders", mapOf("allowed" to allowed.toString()))
        currentState.reminderHour?.let { hour -> viewModelScope.launch { setReminderHourUseCase(hour) } }
        advance()
    }

    /** Passes the current setup question; before that it leaves for an empty library. */
    fun skip() {
        if (!currentState.canSkip || currentState.isBuilding) return
        analyticsTracker.logEvent("onboarding_skipped", mapOf("step" to currentState.step.name.lowercase()))
        if (stage == OnboardingStage.Setup) advance() else emitEffect(OnboardingEffect.NavigateToMain)
    }

    /** Back arrow and system back. */
    fun back() {
        val state = currentState
        if (state.canGoBack) updateState { copy(step = steps[steps.indexOf(step) - 1]) }
    }

    private fun advance() {
        val state = currentState
        val nextStep = state.steps.getOrNull(state.steps.indexOf(state.step) + 1)
        if (nextStep == null) {
            finishSetup()
            return
        }
        updateState { copy(step = nextStep) }
        if (nextStep == OnboardingStep.Words) offerWords()
        analyticsTracker.logEvent("onboarding_step_viewed", mapOf("step" to nextStep.name.lowercase()))
    }

    /** The pack for the answers. Ticks survive going back and forth as long as the pack stays the same. */
    private fun offerWords() {
        val pack = answers()?.let(StarterPack::words).orEmpty()
        if (pack == currentState.words) return
        updateState { copy(words = pack, selectedWords = pack.indices.take(StarterPack.SUGGESTED).toSet()) }
    }

    private fun answers(): OnboardingPreferences? {
        val state = currentState
        return OnboardingPreferences(
            targetLanguage = state.targetLanguage ?: return null,
            nativeLanguage = state.nativeLanguage ?: return null,
            level = state.level ?: return null,
        )
    }

    private fun startFirstSession(state: OnboardingUiState) {
        val answers = answers() ?: return
        val picked = state.words.filterIndexed { index, _ -> index in state.selectedWords }
        analyticsTracker.logEvent("onboarding_words_picked", mapOf("count" to picked.size.toString()))
        emitEffect(OnboardingEffect.StartFirstSession(picked, answers))
    }

    /** Offers the extra words if they arrive in time. They are a bonus: nobody waits long or sees an error for them. */
    private fun finishSetup() {
        updateState { copy(isBuilding = true) }
        viewModelScope.launch {
            val words = withTimeoutOrNull(MORE_WORDS_WAIT_MS) { moreWords?.await() }.orEmpty()
            analyticsTracker.logEvent("onboarding_completed", mapOf("more_words" to words.size.toString()))
            // Building stays on so the screen holds until navigation swaps it out.
            emitEffect(
                if (words.isEmpty()) OnboardingEffect.NavigateToMain else OnboardingEffect.NavigateToPreview(words),
            )
        }
    }

    /** A different language on every card: the welcome shows what the app does before anything is picked. */
    private fun welcomeWords(native: Language): List<SuggestedVocabulary> =
        WelcomeLanguages.filter { it != native }.take(WELCOME_CARDS).mapIndexed { index, language ->
            StarterPack.words(language, native, ProficiencyLevel.BEGINNER)[index]
        }

    private companion object {
        const val MORE_WORDS_WAIT_MS = 10_000L
        const val WELCOME_CARDS = 4
        val WelcomeLanguages = listOf(
            Language.GERMAN, Language.SPANISH, Language.FRENCH, Language.JAPANESE, Language.ITALIAN,
        )
    }
}
