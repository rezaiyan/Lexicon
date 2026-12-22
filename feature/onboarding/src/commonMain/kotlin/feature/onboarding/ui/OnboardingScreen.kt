package feature.onboarding.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import domain.onboarding.model.ProficiencyLevel
import expects.BackHandler
import feature.onboarding.model.DailyGoalOption
import feature.onboarding.model.OnboardingStep
import feature.onboarding.model.OnboardingUiState
import feature.onboarding.ui.components.DailyGoalQuestion
import feature.onboarding.ui.components.FirstWords
import feature.onboarding.ui.components.LevelQuestion
import feature.onboarding.ui.components.NativeLanguageQuestion
import feature.onboarding.ui.components.OnboardingBuilding
import feature.onboarding.ui.components.OnboardingPrimaryFooter
import feature.onboarding.ui.components.OnboardingTopBar
import feature.onboarding.ui.components.OnboardingWelcome
import feature.onboarding.ui.components.RemindersQuestion
import feature.onboarding.ui.components.TargetLanguageQuestion
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.first_run_learn_words
import lexicon.resources.generated.resources.onboarding_continue
import lexicon.resources.generated.resources.onboarding_reminders_allow
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.Theme
import utils.Language

/** Which of the three onboarding layouts is on screen. */
private enum class OnboardingLayout { Welcome, Questions, Building }

private val OnboardingUiState.layout: OnboardingLayout
    get() = when {
        isBuilding -> OnboardingLayout.Building
        step == OnboardingStep.Welcome -> OnboardingLayout.Welcome
        else -> OnboardingLayout.Questions
    }

/** What the learner can do on the onboarding screens. */
@Suppress("LongParameterList") // one callback per answer
class OnboardingActions(
    val onHaveAccount: () -> Unit,
    val onTargetLanguageSelected: (Language) -> Unit,
    val onNativeLanguageSelected: (Language) -> Unit,
    val onChangeNativeLanguage: () -> Unit,
    val onLevelSelected: (ProficiencyLevel) -> Unit,
    val onToggleWord: (Int) -> Unit,
    val onDailyGoalSelected: (DailyGoalOption) -> Unit,
    val onReminderHourSelected: (Int?) -> Unit,
    /** Opens the system's permission question. */
    val onAllowReminders: () -> Unit,
    val onNext: () -> Unit,
    val onBack: () -> Unit,
    val onSkip: () -> Unit,
)

@Composable
fun OnboardingScreen(state: OnboardingUiState, actions: OnboardingActions) {
    val motion = Theme.motion
    BackHandler(enabled = state.canGoBack, onBack = actions.onBack)

    AnimatedContent(
        targetState = state.layout,
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        transitionSpec = {
            val fade = tween<Float>(motion.durationMedium)
            fadeIn(fade) togetherWith fadeOut(fade)
        },
        label = "onboarding_layout",
    ) { layout ->
        when (layout) {
            OnboardingLayout.Welcome -> OnboardingWelcome(
                words = state.welcomeWords,
                onStart = actions.onNext,
                onHaveAccount = actions.onHaveAccount,
            )
            OnboardingLayout.Questions -> OnboardingQuestions(state, actions)
            OnboardingLayout.Building -> OnboardingBuilding()
        }
    }
}

@Composable
private fun OnboardingQuestions(state: OnboardingUiState, actions: OnboardingActions) {
    val motion = Theme.motion
    Column(modifier = Modifier.fillMaxSize()) {
        OnboardingTopBar(state = state, onBack = actions.onBack, onSkip = actions.onSkip)
        AnimatedContent(
            targetState = state.step,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                val slide = tween<IntOffset>(motion.durationMedium)
                val fade = tween<Float>(motion.durationMedium)
                ContentTransform(
                    targetContentEnter = slideInHorizontally(slide) { it * direction } + fadeIn(fade),
                    initialContentExit = slideOutHorizontally(slide) { -it * direction } + fadeOut(fade),
                )
            },
            label = "onboarding_step",
        ) { step -> Question(step, state, actions) }
        when (state.step) {
            OnboardingStep.Words -> OnboardingPrimaryFooter(
                text = pluralStringResource(
                    Res.plurals.first_run_learn_words, state.selectedWords.size, state.selectedWords.size,
                ),
                enabled = state.canContinue,
                onClick = actions.onNext,
            )
            OnboardingStep.Reminders -> OnboardingPrimaryFooter(
                text = stringResource(Res.string.onboarding_reminders_allow),
                enabled = true,
                onClick = actions.onAllowReminders,
            )
            else -> OnboardingPrimaryFooter(
                text = stringResource(Res.string.onboarding_continue),
                enabled = state.canContinue,
                onClick = actions.onNext,
            )
        }
    }
}

@Composable
private fun Question(step: OnboardingStep, state: OnboardingUiState, actions: OnboardingActions) {
    when (step) {
        OnboardingStep.TargetLanguage -> TargetLanguageQuestion(
            languages = state.languages,
            selected = state.targetLanguage,
            onSelected = actions.onTargetLanguageSelected,
        )
        OnboardingStep.NativeLanguage -> NativeLanguageQuestion(
            suggestion = state.nativeSuggestion,
            others = state.otherNativeLanguages,
            selected = state.nativeLanguage,
            onSelected = actions.onNativeLanguageSelected,
        )
        OnboardingStep.Level -> LevelQuestion(selected = state.level, onSelected = actions.onLevelSelected)
        OnboardingStep.Words -> FirstWords(
            words = state.words,
            selected = state.selectedWords,
            onToggle = actions.onToggleWord,
            onChangeNative = actions.onChangeNativeLanguage,
        )
        OnboardingStep.DailyGoal -> DailyGoalQuestion(
            selected = state.dailyGoal,
            monthlyWords = state.monthlyWords,
            onSelected = actions.onDailyGoalSelected,
        )
        OnboardingStep.Reminders -> RemindersQuestion(state.reminderHour, actions.onReminderHourSelected)
        // Welcome has its own layout and never reaches this content
        OnboardingStep.Welcome -> Unit
    }
}
