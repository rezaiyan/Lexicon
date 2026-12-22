package presentation.viewmodel

import core.common.NoParamUseCase
import core.common.Try
import domain.focus.usecase.MarkMovedNoteSeenUseCase
import domain.onboarding.model.OnboardingPreferences
import domain.onboarding.model.ProficiencyLevel
import domain.onboarding.model.SuggestedVocabulary
import domain.onboarding.repository.IOnboardingRepository
import domain.onboarding.usecase.GetGuestProgressUseCase
import domain.startup.usecase.DetermineAppStartupStateUseCase
import domain.startup.usecase.DeterminePostAuthDestinationUseCase
import domain.streak.usecase.RecordStreakActivityUseCase
import domain.word.add.usecase.AddStarterWordsUseCase
import domain.word.add.usecase.AddWordsUseCase
import domain.word.add.usecase.UploadPendingWordsUseCase
import domain.word.model.Word
import fakes.FakeAddWordsLanguageRepository
import fakes.FakeAnalyticsTracker
import fakes.FakeLearningFocusRepository
import fakes.FakeStreakRepository
import fakes.FakeTagRepository
import fakes.FakeWordRepository
import feature.auth.AuthPhase
import feature.onboarding.model.OnboardingStage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import presentation.ViewModelTestBase
import presentation.model.AppUiState
import utils.Language

class AppNavigationViewModelTest : ViewModelTestBase() {

    private var onboardingMarkedComplete = false

    private class FakeRetryAnalyticsSyncUseCase : NoParamUseCase<Unit> {
        var called = false
        override suspend fun invoke(params: Unit): Try<Unit> {
            called = true
            return Try.success(Unit)
        }
    }

    private fun fakeOnboardingRepo(
        hasCompleted: Boolean = true
    ) = object : IOnboardingRepository {
        var markCompletedCalled = false
        override suspend fun submitPreferences(preferences: OnboardingPreferences): Try<List<SuggestedVocabulary>> =
            Try.failure(UnsupportedOperationException())
        override suspend fun hasCompletedOnboarding(): Try<Boolean> = Try.success(hasCompleted)
        override suspend fun markOnboardingCompleted(): Try<Unit> {
            markCompletedCalled = true
            onboardingMarkedComplete = true
            return Try.success(Unit)
        }
        override suspend fun resetOnboarding(): Try<Unit> = Try.success(Unit)
    }

    private val analytics = FakeAnalyticsTracker()

    private val focusRepo = FakeLearningFocusRepository()

    private val streak = FakeStreakRepository()

    private val words = FakeWordRepository()

    private val preferences = OnboardingPreferences(Language.SPANISH, Language.ENGLISH, ProficiencyLevel.BEGINNER)

    private val hola = SuggestedVocabulary("hola", "hello", "greeting", Language.ENGLISH, Language.SPANISH)

    private fun word(term: String) =
        Word.newCard(term, "t-$term", "", Language.SPANISH, Language.ENGLISH, emptyList(), nowMillis = 1L)

    private fun createViewModel(
        hasCompleted: Boolean = true,
        retryAnalyticsSyncUseCase: NoParamUseCase<Unit> = FakeRetryAnalyticsSyncUseCase(),
    ): AppNavigationViewModel {
        val onboardingRepo = fakeOnboardingRepo(hasCompleted)
        val getGuestProgress = GetGuestProgressUseCase(words)
        return AppNavigationViewModel(
            onboardingRepository = onboardingRepo,
            retryAnalyticsSyncUseCase = retryAnalyticsSyncUseCase,
            determineAppStartupStateUseCase = DetermineAppStartupStateUseCase(onboardingRepo, getGuestProgress),
            determinePostAuthDestinationUseCase = DeterminePostAuthDestinationUseCase(onboardingRepo, words),
            addStarterWordsUseCase = AddStarterWordsUseCase(
                AddWordsUseCase(words, FakeTagRepository(), Clock.System), FakeAddWordsLanguageRepository(),
            ),
            getGuestProgress = getGuestProgress,
            recordStreakActivity = RecordStreakActivityUseCase(streak),
            uploadPendingWordsUseCase = UploadPendingWordsUseCase(words),
            markMovedNoteSeen = MarkMovedNoteSeenUseCase(focusRepo),
            analytics = analytics,
        )
    }

    /** A guest who has just closed their first session, on the page that asks them to sign in. */
    private fun guestAtSaveProgress(): AppNavigationViewModel = createViewModel(hasCompleted = false).apply {
        onSessionVerified(isAuthenticated = false)
        onStartFirstSession(listOf(hola), preferences)
        words.storedWords = words.storedWords
            .map { it.copy(lastReviewDate = Clock.System.now().toEpochMilliseconds()) }.toMutableList()
        onFirstSessionDone()
    }

    // Visits

    @Test
    fun `coming back counts as a new visit only after half an hour`() {
        val viewModel = createViewModel()
        fun visits() = analytics.events.count { it.first == "app_opened" }

        viewModel.onAppVisible(now = 0)
        viewModel.onAppVisible(now = 1)
        viewModel.onAppHidden(now = 1_000)
        viewModel.onAppVisible(now = 60_000)
        assertEquals(1, visits())

        viewModel.onAppHidden(now = 61_000)
        viewModel.onAppVisible(now = 61_000 + 31 * 60_000)
        assertEquals(2, visits())
    }

    // First run

    @Test
    fun `a new device starts with the first run`() {
        val vm = createViewModel(hasCompleted = false)

        vm.onSessionVerified(isAuthenticated = false)

        assertEquals(OnboardingStage.Guest, assertIs<AppUiState.Onboarding>(vm.currentState).stage)
    }

    @Test
    fun `a guest with words comes back to save progress`() {
        words.storedWords = mutableListOf(word("hola"))
        val vm = createViewModel(hasCompleted = false)

        vm.onSessionVerified(isAuthenticated = false)

        val state = assertIs<AppUiState.Auth>(vm.currentState)
        assertEquals(AuthPhase.LoginRequired, state.phase)
        assertEquals(listOf("hola"), state.progress?.words)
    }

    @Test
    fun `have account opens sign-in and back returns to the same first run`() {
        val vm = createViewModel(hasCompleted = false)
        vm.onSessionVerified(isAuthenticated = false)
        val firstRun = vm.currentState

        vm.onHaveAccount()
        assertTrue(assertIs<AppUiState.Auth>(vm.currentState).fromFirstRun)

        vm.onBackToFirstRun()
        assertEquals(firstRun, vm.currentState)
    }

    @Test
    fun `picked words are added and start the first session`() {
        val vm = createViewModel(hasCompleted = false)
        vm.onSessionVerified(isAuthenticated = false)

        vm.onStartFirstSession(listOf(hola), preferences)

        assertEquals(AppUiState.FirstSession(isGuest = true, preferences), vm.currentState)
        assertEquals(listOf("hola"), words.addedWords.map { it.originalWord })
        assertEquals(listOf(1 to "onboarding"), analytics.wordsImported)
    }

    @Test
    fun `words that can not be stored keep the learner on the page`() {
        words.addResult = Try.failure(RuntimeException("disk full"))
        val vm = createViewModel(hasCompleted = false)
        vm.onSessionVerified(isAuthenticated = false)

        vm.onStartFirstSession(listOf(hola), preferences)

        assertIs<AppUiState.Onboarding>(vm.currentState)
    }

    @Test
    fun `a new guest who signs in goes on to setup with their answers`() {
        val vm = guestAtSaveProgress()
        assertEquals(1, assertIs<AppUiState.Auth>(vm.currentState).progress?.reviewedToday)

        vm.onSignedIn()

        val state = assertIs<AppUiState.Onboarding>(vm.currentState)
        assertEquals(OnboardingStage.Setup, state.stage)
        assertEquals(preferences, state.preferences)
        assertTrue(onboardingMarkedComplete)
        assertEquals(1, streak.lastRecordedCount)
        assertEquals("false", analytics.events.last { it.first == "guest_signed_in" }.second?.get("returning"))
    }

    @Test
    fun `a guest whose account already has words goes to the app`() {
        val vm = guestAtSaveProgress()
        words.storedWords.add(word("gato"))

        vm.onSignedIn()

        assertIs<AppUiState.Ready>(vm.currentState)
        assertTrue(onboardingMarkedComplete)
    }

    @Test
    fun `signed in the first session leads straight to setup`() {
        val vm = createViewModel(hasCompleted = false)
        vm.onSessionVerified(isAuthenticated = false)
        vm.onHaveAccount()
        vm.onSignedIn()
        assertEquals(OnboardingStage.SignedIn, assertIs<AppUiState.Onboarding>(vm.currentState).stage)

        vm.onStartFirstSession(listOf(hola), preferences)
        assertEquals(AppUiState.FirstSession(isGuest = false, preferences), vm.currentState)
        vm.onFirstSessionDone()

        assertEquals(OnboardingStage.Setup, assertIs<AppUiState.Onboarding>(vm.currentState).stage)
    }

    // Sign-in

    @Test
    fun `sign-in after onboarding goes to Ready`() {
        val vm = createViewModel(hasCompleted = true)
        vm.onLogout()

        vm.onSignedIn()

        assertIs<AppUiState.Ready>(vm.currentState)
    }

    @Test
    fun `sign-in when onboarding was reset but words exist goes to Ready`() {
        words.totalCountResult = Try.success(5)
        val vm = createViewModel(hasCompleted = false)
        vm.onLogout()

        vm.onSignedIn()

        assertIs<AppUiState.Ready>(vm.currentState)
        assertTrue(onboardingMarkedComplete)
    }

    @Test
    fun `initial state is Auth with Verifying phase`() {
        val vm = createViewModel()
        val state = assertIs<AppUiState.Auth>(vm.currentState)
        assertEquals(AuthPhase.Verifying, state.phase)
    }

    @Test
    fun `onSessionVerified with authenticated and onboarding completed goes to Ready`() = runTest {
        val vm = createViewModel(hasCompleted = true)
        vm.onSessionVerified(isAuthenticated = true)
        assertIs<AppUiState.Ready>(vm.currentState)
    }

    @Test
    fun `onSessionVerified with not authenticated and onboarding completed goes to Auth LoginRequired`() = runTest {
        val vm = createViewModel(hasCompleted = true)
        vm.onSessionVerified(isAuthenticated = false)
        val state = assertIs<AppUiState.Auth>(vm.currentState)
        assertEquals(AuthPhase.LoginRequired, state.phase)
        assertEquals(null, state.progress)
    }

    @Test
    fun `onLogout goes to Auth LoginRequired`() {
        val vm = createViewModel()
        vm.onLogout()
        val state = assertIs<AppUiState.Auth>(vm.currentState)
        assertEquals(AuthPhase.LoginRequired, state.phase)
    }

    @Test
    fun `onNavigateToVocabularyPreview sets VocabularyPreview state`() {
        val vm = createViewModel()
        val words = listOf(
            SuggestedVocabulary("hola", "hello", "greeting", Language.ENGLISH, Language.SPANISH)
        )
        vm.onNavigateToVocabularyPreview(words)
        val state = assertIs<AppUiState.VocabularyPreview>(vm.currentState)
        assertEquals(words, state.words)
    }

    @Test
    fun `onSessionVerified signed in without the onboarding flag marks it and opens the app`() {
        val vm = createViewModel(hasCompleted = false)

        vm.onSessionVerified(isAuthenticated = true)

        assertIs<AppUiState.Ready>(vm.currentState)
        assertTrue(onboardingMarkedComplete)
    }

    @Test
    fun `onOnboardingFinished adds the extra words and opens the app`() {
        val vm = createViewModel(hasCompleted = false)

        vm.onOnboardingFinished(listOf(hola))

        assertIs<AppUiState.Ready>(vm.currentState)
        assertEquals(listOf("hola"), words.addedWords.map { it.originalWord })
        assertTrue(onboardingMarkedComplete)
        // New learners never knew the old tabs
        assertTrue(focusRepo.notes.value.movedNoteSeen)
    }

    @Test
    fun `isVerifying returns true only in Verifying phase`() {
        val vm = createViewModel()
        assertEquals(true, vm.isVerifying)
        vm.onLogout()
        assertEquals(false, vm.isVerifying)
    }

    @Test
    fun `onSessionVerified authenticated triggers analytics retry`() = runTest {
        val retryUseCase = FakeRetryAnalyticsSyncUseCase()
        val vm = createViewModel(hasCompleted = true, retryAnalyticsSyncUseCase = retryUseCase)
        vm.onSessionVerified(isAuthenticated = true)
        assertEquals(true, retryUseCase.called)
    }

    @Test
    fun `onSessionVerified unauthenticated does not trigger analytics retry`() = runTest {
        val retryUseCase = FakeRetryAnalyticsSyncUseCase()
        val vm = createViewModel(hasCompleted = true, retryAnalyticsSyncUseCase = retryUseCase)
        vm.onSessionVerified(isAuthenticated = false)
        assertEquals(false, retryUseCase.called)
    }

    @Test
    fun `onSessionVerified authenticated uploads words added while offline`() = runTest {
        val vm = createViewModel(hasCompleted = true)

        vm.onSessionVerified(isAuthenticated = true)

        assertEquals(1, words.uploadCallCount)
    }

    @Test
    fun `onSessionVerified unauthenticated does not upload words`() = runTest {
        val vm = createViewModel(hasCompleted = true)

        vm.onSessionVerified(isAuthenticated = false)

        assertEquals(0, words.uploadCallCount)
    }
}
