package feature.onboarding.model

import domain.onboarding.model.OnboardingPreferences
import domain.onboarding.model.ProficiencyLevel
import domain.onboarding.model.SuggestedVocabulary
import utils.Language

/** Which part of the first run is asking. */
enum class OnboardingStage {
    /** Before sign-in: welcome, then a language, a level and the first words. */
    Guest,

    /** Signed in with an empty library: the same questions, without the welcome. */
    SignedIn,

    /** After the first session: pace and reminders. */
    Setup,
}

/** The screens of the first run. Every step but [Welcome] is a question. */
enum class OnboardingStep {
    Welcome,
    TargetLanguage,
    NativeLanguage,
    Level,
    Words,
    DailyGoal,
    Reminders,
}

enum class DailyGoalOption(val words: Int) {
    Casual(5),
    Regular(10),
    Serious(20),
    Intense(30),
}

data class OnboardingUiState(
    val stage: OnboardingStage = OnboardingStage.Guest,
    val step: OnboardingStep = OnboardingStep.Welcome,
    val languages: List<Language> = OnboardingPreferences.SupportedLanguages,
    val targetLanguage: Language? = null,
    val nativeLanguage: Language? = null,
    /** The phone's language when it is one we support; the native language unless the learner says otherwise. */
    val deviceLanguage: Language? = null,
    /** The learner asked to change the language they speak, so it is a question even when we could guess it. */
    val isNativeAsked: Boolean = false,
    val level: ProficiencyLevel? = null,
    /** The starter pack for the answers so far. */
    val words: List<SuggestedVocabulary> = emptyList(),
    /** Positions in [words] that are ticked. */
    val selectedWords: Set<Int> = emptySet(),
    val dailyGoal: DailyGoalOption = DailyGoalOption.Regular,
    /** False when reminders are already allowed, or can't be (web). */
    val isReminderAsked: Boolean = false,
    /** Hour picked for reminders; null leaves it to the server. */
    val reminderHour: Int? = null,
    /** The questions are done but the extra words aren't ready yet. */
    val isBuilding: Boolean = false,
    /** Cards the welcome screen turns over. */
    val welcomeWords: List<SuggestedVocabulary> = emptyList(),
) {
    val steps: List<OnboardingStep>
        get() = when (stage) {
            OnboardingStage.Guest, OnboardingStage.SignedIn -> listOfNotNull(
                OnboardingStep.Welcome.takeIf { stage == OnboardingStage.Guest },
                OnboardingStep.TargetLanguage,
                OnboardingStep.NativeLanguage.takeIf { needsNativeQuestion },
                OnboardingStep.Level,
                OnboardingStep.Words,
            )
            OnboardingStage.Setup -> listOfNotNull(
                OnboardingStep.DailyGoal,
                OnboardingStep.Reminders.takeIf { isReminderAsked },
            )
        }

    private val needsNativeQuestion: Boolean
        get() = isNativeAsked || deviceLanguage == null || deviceLanguage == targetLanguage

    private val questions: List<OnboardingStep> get() = steps - OnboardingStep.Welcome

    val questionCount: Int get() = questions.size

    /** 1-based position among the questions; 0 for the welcome. */
    val questionNumber: Int get() = questions.indexOf(step) + 1

    val canGoBack: Boolean get() = !isBuilding && steps.indexOf(step) > 0

    /** A guest has nowhere to skip to: the app behind this needs an account and a first word. */
    val canSkip: Boolean get() = stage != OnboardingStage.Guest

    /** Suggested native language, unless it is the language being learned. */
    val nativeSuggestion: Language? get() = deviceLanguage?.takeIf { it != targetLanguage }

    /** Native-language choices below the suggestion: everything except the target and the suggestion. */
    val otherNativeLanguages: List<Language>
        get() = languages.filter { it != targetLanguage && it != nativeSuggestion }

    val canContinue: Boolean
        get() = when (step) {
            OnboardingStep.Welcome, OnboardingStep.DailyGoal, OnboardingStep.Reminders -> true
            OnboardingStep.TargetLanguage -> targetLanguage != null
            OnboardingStep.NativeLanguage -> nativeLanguage != null
            OnboardingStep.Level -> level != null
            OnboardingStep.Words -> selectedWords.isNotEmpty()
        }

    val monthlyWords: Int get() = dailyGoal.words * DaysPerMonth

    private companion object {
        const val DaysPerMonth = 30
    }
}
