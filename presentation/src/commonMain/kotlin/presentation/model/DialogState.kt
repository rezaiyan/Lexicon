package presentation.model

import domain.onboarding.model.GuestProgress
import domain.onboarding.model.OnboardingPreferences
import domain.onboarding.model.SuggestedVocabulary
import feature.auth.AuthPhase
import feature.onboarding.model.OnboardingStage

sealed class AppUiState {
    data class Auth(
        val phase: AuthPhase = AuthPhase.Verifying,
        /** What a guest learned: signing in keeps it. */
        val progress: GuestProgress? = null,
        /** Reached from the first run by "I have an account", so there is a way back to it. */
        val fromFirstRun: Boolean = false,
    ) : AppUiState()

    data class Onboarding(
        val stage: OnboardingStage,
        /** Answers of the stage before, while this process remembers them. */
        val preferences: OnboardingPreferences? = null,
        /** Grows with every new start, so a second account on this device doesn't meet the first one's answers. */
        val run: Int = 0,
    ) : AppUiState()

    /** The first few words, right after picking them. */
    data class FirstSession(val isGuest: Boolean, val preferences: OnboardingPreferences) : AppUiState()

    data class VocabularyPreview(val words: List<SuggestedVocabulary>) : AppUiState()
    data object Ready : AppUiState()
}
