package feature.onboarding.model

import domain.onboarding.model.OnboardingPreferences
import domain.onboarding.model.SuggestedVocabulary

sealed interface OnboardingEffect {
    /** "I have an account". */
    data object SignIn : OnboardingEffect

    /** The first words are picked: learn them now. */
    data class StartFirstSession(
        val words: List<SuggestedVocabulary>,
        val preferences: OnboardingPreferences,
    ) : OnboardingEffect

    data class NavigateToPreview(val words: List<SuggestedVocabulary>) : OnboardingEffect
    data object NavigateToMain : OnboardingEffect
}
