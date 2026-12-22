package feature.onboarding.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import domain.onboarding.model.ProficiencyLevel
import domain.onboarding.model.StarterPack
import domain.onboarding.model.SuggestedVocabulary
import feature.onboarding.model.DailyGoalOption
import feature.onboarding.model.OnboardingStage
import feature.onboarding.model.OnboardingStep
import feature.onboarding.model.OnboardingUiState
import feature.onboarding.model.VocabularyPreviewUiState
import theme.LexiconTheme
import utils.Language

private val Answered = OnboardingUiState(
    targetLanguage = Language.GERMAN,
    nativeLanguage = Language.ENGLISH,
    deviceLanguage = Language.ENGLISH,
    level = ProficiencyLevel.INTERMEDIATE,
    dailyGoal = DailyGoalOption.Regular,
)

@Composable
private fun Onboarding(state: OnboardingUiState) {
    LexiconTheme {
        OnboardingScreen(
            state = state,
            actions = OnboardingActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}),
        )
    }
}

@Preview(name = "Welcome", showSystemUi = true)
@Composable
private fun WelcomePreview() = Onboarding(
    OnboardingUiState(
        welcomeWords = StarterPack.words(Language.GERMAN, Language.ENGLISH, ProficiencyLevel.BEGINNER).take(2),
    )
)

@Preview(name = "1 Language to learn", showSystemUi = true)
@Composable
private fun TargetLanguagePreview() = Onboarding(Answered.copy(step = OnboardingStep.TargetLanguage))

@Preview(name = "2 Native language", showSystemUi = true)
@Composable
private fun NativeLanguagePreview() = Onboarding(Answered.copy(step = OnboardingStep.NativeLanguage))

@Preview(name = "3 Level", showSystemUi = true)
@Composable
private fun LevelPreview() = Onboarding(Answered.copy(step = OnboardingStep.Level))

@Preview(name = "4 Daily goal", showSystemUi = true)
@Composable
private fun DailyGoalPreview() =
    Onboarding(Answered.copy(stage = OnboardingStage.Setup, step = OnboardingStep.DailyGoal))

@Preview(name = "First words", showSystemUi = true)
@Composable
private fun FirstWordsPreview() = Onboarding(
    Answered.copy(
        step = OnboardingStep.Words,
        words = StarterPack.words(Language.GERMAN, Language.ENGLISH, ProficiencyLevel.INTERMEDIATE),
        selectedWords = setOf(0, 1, 2, 3, 4),
    )
)

@Preview(name = "Reminders", showSystemUi = true)
@Composable
private fun RemindersPreview() = Onboarding(
    Answered.copy(stage = OnboardingStage.Setup, step = OnboardingStep.Reminders, isReminderAsked = true)
)

@Preview(name = "Building more words", showSystemUi = true)
@Composable
private fun BuildingPreview() = Onboarding(
    Answered.copy(stage = OnboardingStage.Setup, step = OnboardingStep.DailyGoal, isBuilding = true)
)

@Preview(name = "Starter words", showSystemUi = true)
@Composable
private fun StarterWordsPreview() {
    LexiconTheme {
        VocabularyPreviewScreen(
            state = VocabularyPreviewUiState(
                words = listOf(
                    SuggestedVocabulary("die Erfahrung", "experience", "", Language.ENGLISH, Language.GERMAN),
                    SuggestedVocabulary("sich bewerben", "to apply", "", Language.ENGLISH, Language.GERMAN),
                    SuggestedVocabulary("zuverlässig", "reliable", "", Language.ENGLISH, Language.GERMAN),
                ),
                selectedWords = setOf(0, 1),
                learningLanguage = Language.GERMAN,
                nativeLanguage = Language.ENGLISH,
            ),
            onToggleWord = {},
            onAddWords = {},
            onStartEmpty = {},
        )
    }
}
