package presentation.feature.onboarding

import core.common.Try
import domain.onboarding.model.OnboardingPreferences
import domain.onboarding.model.ProficiencyLevel
import domain.onboarding.model.StarterPack
import domain.onboarding.model.SuggestedVocabulary
import domain.onboarding.repository.IOnboardingRepository
import domain.onboarding.usecase.SubmitPreferencesUseCase
import domain.settings.model.ThemeMode
import domain.settings.repository.ISettingsRepository
import domain.settings.usecase.SetDailyGoalWordsUseCase
import domain.settings.usecase.SetReminderHourUseCase
import fakes.FakeAnalyticsTracker
import fakes.FakeNotificationRepository
import feature.onboarding.DeviceInfo
import feature.onboarding.OnboardingViewModel
import feature.onboarding.model.DailyGoalOption
import feature.onboarding.model.OnboardingEffect
import feature.onboarding.model.OnboardingStage
import feature.onboarding.model.OnboardingStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import presentation.ViewModelTestBase
import utils.Language

class OnboardingViewModelTest : ViewModelTestBase() {

    private var submitResult: Try<List<SuggestedVocabulary>> = Try.success(testResponse())
    private var submitGate: CompletableDeferred<Unit>? = null
    private var submittedPreferences: OnboardingPreferences? = null
    private var submitCount = 0
    private var dailyGoalSet: Int? = null

    private fun testResponse() = listOf(
        SuggestedVocabulary("der Bahnhof", "station", "place", Language.ENGLISH, Language.GERMAN),
    )

    private val onboardingRepository = object : IOnboardingRepository {
        override suspend fun submitPreferences(
            preferences: OnboardingPreferences,
        ): Try<List<SuggestedVocabulary>> {
            submitCount++
            submittedPreferences = preferences
            submitGate?.await()
            return submitResult
        }
        override suspend fun hasCompletedOnboarding(): Try<Boolean> = Try.success(false)
        override suspend fun markOnboardingCompleted(): Try<Unit> = Try.success(Unit)
        override suspend fun resetOnboarding(): Try<Unit> = Try.success(Unit)
    }

    private var reminderHour: Int? = null
    private val settingsRepository = object : ISettingsRepository {
        override suspend fun setDailyGoalWords(count: Int): Try<Unit> {
            dailyGoalSet = count
            return Try.success(Unit)
        }
        override fun getThemeMode(): Flow<ThemeMode> = flowOf(ThemeMode.AUTO)
        override suspend fun setThemeMode(mode: ThemeMode): Try<Unit> = Try.success(Unit)
        override suspend fun clearSettings(): Try<Unit> = Try.success(Unit)
        override fun getNotificationsEnabled(): Flow<Boolean> = flowOf(false)
        override suspend fun setNotificationsEnabled(enabled: Boolean): Try<Unit> = Try.success(Unit)
        override suspend fun setReminderHour(hour: Int?): Try<Unit> {
            reminderHour = hour
            return Try.success(Unit)
        }
        override fun getReviewRemindersEnabled(): Flow<Boolean> = flowOf(false)
        override suspend fun setReviewRemindersEnabled(enabled: Boolean): Try<Unit> = Try.success(Unit)
        override fun getMotivationalMessagesEnabled(): Flow<Boolean> = flowOf(false)
        override suspend fun setMotivationalMessagesEnabled(enabled: Boolean): Try<Unit> = Try.success(Unit)
                override suspend fun getMinimumDueCards(): Try<Int> = Try.success(5)
        override suspend fun setMinimumDueCards(count: Int): Try<Unit> = Try.success(Unit)
    }

    private val notifications = FakeNotificationRepository()

    private val answers = OnboardingPreferences(Language.GERMAN, Language.ENGLISH, ProficiencyLevel.INTERMEDIATE)

    private fun createViewModel(
        deviceLanguage: String? = "en",
        stage: OnboardingStage = OnboardingStage.Guest,
        preferences: OnboardingPreferences? = null,
        hasReminders: Boolean = true,
    ) = OnboardingViewModel(
        stage = stage,
        preferences = preferences,
        submitPreferencesUseCase = SubmitPreferencesUseCase(onboardingRepository),
        setDailyGoalWordsUseCase = SetDailyGoalWordsUseCase(settingsRepository),
        setReminderHourUseCase = SetReminderHourUseCase(settingsRepository),
        notificationRepository = notifications,
        analyticsTracker = FakeAnalyticsTracker(),
        device = DeviceInfo(languageCode = { deviceLanguage }, hasReminders = hasReminders),
    )

    /** Walks Welcome → Words answering German / Intermediate. */
    private fun OnboardingViewModel.answerAll() {
        next()
        selectTargetLanguage(Language.GERMAN)
        next()
        selectLevel(ProficiencyLevel.INTERMEDIATE)
        next()
    }

    // Before sign-in

    @Test
    fun `a guest starts on welcome with the phone language as native`() {
        val vm = createViewModel(deviceLanguage = "en")

        assertEquals(OnboardingStep.Welcome, vm.currentState.step)
        assertNull(vm.currentState.targetLanguage)
        assertEquals(Language.ENGLISH, vm.currentState.nativeLanguage)
        assertFalse(vm.currentState.canSkip)
    }

    @Test
    fun `welcome cards never show the phone language`() {
        val vm = createViewModel(deviceLanguage = "de")

        val cards = vm.currentState.welcomeWords
        assertEquals(4, cards.size)
        assertTrue(cards.none { it.targetLanguage == Language.GERMAN })
        assertTrue(cards.all { it.sourceLanguage == Language.GERMAN })
    }

    @Test
    fun `three questions are enough when the phone language is known`() {
        val vm = createViewModel()

        vm.answerAll()

        assertEquals(OnboardingStep.Words, vm.currentState.step)
        assertEquals(3, vm.currentState.questionNumber)
        assertEquals(3, vm.currentState.questionCount)
    }

    @Test
    fun `an unsupported phone language asks for the native language`() {
        val vm = createViewModel(deviceLanguage = "hi")
        vm.next()
        vm.selectTargetLanguage(Language.GERMAN)

        vm.next()

        assertEquals(OnboardingStep.NativeLanguage, vm.currentState.step)
        assertFalse(vm.currentState.canContinue)
    }

    @Test
    fun `learning the phone language asks for the native language`() {
        val vm = createViewModel(deviceLanguage = "en")
        vm.next()
        vm.selectTargetLanguage(Language.ENGLISH)

        vm.next()

        assertEquals(OnboardingStep.NativeLanguage, vm.currentState.step)
        assertNull(vm.currentState.nativeLanguage)
        assertNull(vm.currentState.nativeSuggestion)
    }

    @Test
    fun `selectTargetLanguage when changed away again restores the phone language as native`() {
        val vm = createViewModel(deviceLanguage = "en")
        vm.selectTargetLanguage(Language.ENGLISH)

        vm.selectTargetLanguage(Language.GERMAN)

        assertEquals(Language.ENGLISH, vm.currentState.nativeLanguage)
    }

    @Test
    fun `otherNativeLanguages excludes the target and the suggestion`() {
        val vm = createViewModel(deviceLanguage = "en")

        vm.selectTargetLanguage(Language.GERMAN)

        val others = vm.currentState.otherNativeLanguages
        assertFalse(Language.GERMAN in others)
        assertFalse(Language.ENGLISH in others)
    }

    @Test
    fun `next when the question is unanswered stays on the step`() {
        val vm = createViewModel()
        vm.next()

        vm.next()

        assertEquals(OnboardingStep.TargetLanguage, vm.currentState.step)
    }

    @Test
    fun `back walks to welcome and stops there`() {
        val vm = createViewModel()
        vm.answerAll()

        repeat(5) { vm.back() }

        assertEquals(OnboardingStep.Welcome, vm.currentState.step)
        assertEquals(Language.GERMAN, vm.currentState.targetLanguage)
    }

    @Test
    fun `the words come from the starter pack with five ticked`() {
        val vm = createViewModel()

        vm.answerAll()

        assertEquals(StarterPack.words(answers), vm.currentState.words)
        assertEquals(setOf(0, 1, 2, 3, 4), vm.currentState.selectedWords)
    }

    @Test
    fun `ticks survive going back and forth but not another level`() {
        val vm = createViewModel()
        vm.answerAll()
        vm.toggleWord(0)

        vm.back()
        vm.next()
        assertEquals(setOf(1, 2, 3, 4), vm.currentState.selectedWords)

        vm.back()
        vm.selectLevel(ProficiencyLevel.BEGINNER)
        vm.next()
        assertEquals(setOf(0, 1, 2, 3, 4), vm.currentState.selectedWords)
    }

    @Test
    fun `changing the native language translates the words again`() {
        val vm = createViewModel()
        vm.answerAll()

        vm.changeNativeLanguage()
        assertEquals(OnboardingStep.NativeLanguage, vm.currentState.step)
        vm.selectNativeLanguage(Language.PERSIAN)
        vm.next()
        vm.next()

        assertEquals(OnboardingStep.Words, vm.currentState.step)
        assertTrue(vm.currentState.words.all { it.sourceLanguage == Language.PERSIAN })
    }

    @Test
    fun `the ticked words start the first session`() = runTest(UnconfinedTestDispatcher()) {
        val vm = createViewModel()
        vm.answerAll()
        vm.toggleWord(1)

        vm.next()

        val effect = assertIs<OnboardingEffect.StartFirstSession>(vm.effects.first())
        val pack = StarterPack.words(answers)
        assertEquals(listOf(pack[0], pack[2], pack[3], pack[4]), effect.words)
        assertEquals(answers, effect.preferences)
        assertEquals(0, submitCount)
    }

    @Test
    fun `no ticked word can not start a session`() {
        val vm = createViewModel()
        vm.answerAll()

        repeat(5, vm::toggleWord)

        assertFalse(vm.currentState.canContinue)
    }

    @Test
    fun `haveAccount goes to sign-in`() = runTest(UnconfinedTestDispatcher()) {
        val vm = createViewModel()

        vm.haveAccount()

        assertEquals(OnboardingEffect.SignIn, vm.effects.first())
    }

    // Signed in with an empty library

    @Test
    fun `signed in starts with the language and can skip to the app`() = runTest(UnconfinedTestDispatcher()) {
        val vm = createViewModel(stage = OnboardingStage.SignedIn)
        assertEquals(OnboardingStep.TargetLanguage, vm.currentState.step)
        assertFalse(vm.currentState.canGoBack)

        vm.skip()

        assertEquals(OnboardingEffect.NavigateToMain, vm.effects.first())
    }

    // After the first session

    @Test
    fun `setup asks for pace then reminders and offers the extra words`() = runTest(UnconfinedTestDispatcher()) {
        notifications.notificationsEnabled = false
        val vm = createViewModel(stage = OnboardingStage.Setup, preferences = answers)
        assertEquals(OnboardingStep.DailyGoal, vm.currentState.step)
        vm.selectDailyGoal(DailyGoalOption.Serious)

        vm.next()
        assertEquals(20, dailyGoalSet)
        assertEquals(OnboardingStep.Reminders, vm.currentState.step)
        vm.selectReminderHour(8)
        vm.remindersAnswered(allowed = true)
        assertEquals(8, reminderHour)

        val effect = assertIs<OnboardingEffect.NavigateToPreview>(vm.effects.first())
        assertEquals(testResponse(), effect.words)
        assertEquals(answers, submittedPreferences)
        assertTrue(vm.currentState.isBuilding)
    }

    @Test
    fun `skip in setup passes one question without saving it`() {
        notifications.notificationsEnabled = false
        val vm = createViewModel(stage = OnboardingStage.Setup)

        vm.skip()

        assertNull(dailyGoalSet)
        assertEquals(OnboardingStep.Reminders, vm.currentState.step)
    }

    @Test
    fun `reminders are not asked when already allowed or impossible`() {
        notifications.notificationsEnabled = true
        assertEquals(1, createViewModel(stage = OnboardingStage.Setup).currentState.questionCount)

        notifications.notificationsEnabled = false
        val web = createViewModel(stage = OnboardingStage.Setup, hasReminders = false)
        assertEquals(1, web.currentState.questionCount)
    }

    @Test
    fun `failed extra words go straight to the app`() = runTest(UnconfinedTestDispatcher()) {
        notifications.notificationsEnabled = true
        submitResult = Try.failure(RuntimeException("Network error"))
        val vm = createViewModel(stage = OnboardingStage.Setup, preferences = answers)

        vm.next()

        assertEquals(OnboardingEffect.NavigateToMain, vm.effects.first())
    }

    @Test
    fun `extra words leave out the ones the starter pack offered`() = runTest(UnconfinedTestDispatcher()) {
        notifications.notificationsEnabled = true
        val offered = StarterPack.words(answers).first()
        val sameWord = offered.copy(translation = "expertise")
        val sameMeaning = offered.copy(originalWord = "without the article")
        submitResult = Try.success(listOf(sameWord, sameMeaning) + testResponse())
        val vm = createViewModel(stage = OnboardingStage.Setup, preferences = answers)

        vm.next()

        assertEquals(testResponse(), assertIs<OnboardingEffect.NavigateToPreview>(vm.effects.first()).words)
    }

    @Test
    fun `selectDailyGoal updates goal and monthly estimate`() {
        val vm = createViewModel(stage = OnboardingStage.Setup)

        vm.selectDailyGoal(DailyGoalOption.Serious)

        assertEquals(600, vm.currentState.monthlyWords)
    }
}
