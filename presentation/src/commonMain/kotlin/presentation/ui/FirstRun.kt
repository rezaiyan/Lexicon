package presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import domain.word.model.ReviewSource
import events.OnEvents
import feature.onboarding.OnboardingViewModel
import feature.onboarding.di.FirstRunAnswers
import feature.onboarding.model.OnboardingEffect
import feature.onboarding.ui.OnboardingActions
import feature.onboarding.ui.OnboardingScreen
import feature.study.ReviewEffect
import feature.study.ReviewState
import feature.study.ReviewViewModel
import feature.study.ui.review.ReviewScreen
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import presentation.model.AppUiState
import presentation.ui.permissions.rememberNotificationPermissionRequester
import presentation.viewmodel.AppNavigationViewModel

/** Welcome and questions, before and after the first session. */
@Composable
internal fun FirstRunQuestions(onboarding: AppUiState.Onboarding, navigation: AppNavigationViewModel) {
    val viewModel: OnboardingViewModel = koinViewModel(key = "onboarding-${onboarding.stage}-${onboarding.run}") {
        parametersOf(onboarding.stage, FirstRunAnswers(onboarding.preferences))
    }
    val state by viewModel.state()
    val askForReminders = rememberNotificationPermissionRequester(viewModel::remindersAnswered)

    OnEvents(viewModel.effects) { effect ->
        when (effect) {
            OnboardingEffect.SignIn -> navigation.onHaveAccount()
            is OnboardingEffect.StartFirstSession -> navigation.onStartFirstSession(effect.words, effect.preferences)
            is OnboardingEffect.NavigateToPreview -> navigation.onNavigateToVocabularyPreview(effect.words)
            OnboardingEffect.NavigateToMain -> navigation.onOnboardingFinished(words = emptyList())
        }
    }

    OnboardingScreen(
        state = state,
        actions = OnboardingActions(
            onHaveAccount = viewModel::haveAccount,
            onTargetLanguageSelected = viewModel::selectTargetLanguage,
            onNativeLanguageSelected = viewModel::selectNativeLanguage,
            onChangeNativeLanguage = viewModel::changeNativeLanguage,
            onLevelSelected = viewModel::selectLevel,
            onToggleWord = viewModel::toggleWord,
            onDailyGoalSelected = viewModel::selectDailyGoal,
            onReminderHourSelected = viewModel::selectReminderHour,
            onAllowReminders = askForReminders,
            onNext = viewModel::next,
            onBack = viewModel::back,
            onSkip = viewModel::skip,
        ),
    )
}

/** The words just picked, in the same review the app uses every day. */
@Composable
internal fun FirstSession(isGuest: Boolean, onDone: () -> Unit) {
    val viewModel = koinViewModel<ReviewViewModel>()
    LaunchedEffect(Unit) {
        // Still running after a rotation: carry on
        if (viewModel.currentState.review is ReviewState.Idle) viewModel.startSession(ReviewSource.FirstSession)
    }
    OnEvents(viewModel.effects) { effect ->
        when (effect) {
            is ReviewEffect.SessionComplete -> onDone()
        }
    }
    ReviewScreen(
        viewModel = viewModel,
        onDismiss = {
            viewModel.abandonSession()
            onDone()
        },
        isGuest = isGuest,
    )
}
