package feature.onboarding.di

import androidx.compose.ui.text.intl.Locale
import core.getPlatformName
import domain.onboarding.model.OnboardingPreferences
import domain.onboarding.model.SuggestedVocabulary
import feature.onboarding.DeviceInfo
import feature.onboarding.OnboardingViewModel
import feature.onboarding.StarterAudioViewModel
import feature.onboarding.VocabularyPreviewViewModel
import feature.onboarding.model.OnboardingStage
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

fun onboardingModule() = module {
    single {
        DeviceInfo(languageCode = { Locale.current.language }, hasReminders = getPlatformName() != "Web")
    }
    viewModel { (stage: OnboardingStage, answers: FirstRunAnswers) ->
        OnboardingViewModel(
            stage = stage,
            preferences = answers.preferences,
            submitPreferencesUseCase = get(),
            setDailyGoalWordsUseCase = get(),
            setReminderHourUseCase = get(),
            notificationRepository = get(),
            analyticsTracker = get(),
            device = get(),
        )
    }
    viewModelOf(::StarterAudioViewModel)
    viewModel { (words: List<SuggestedVocabulary>) -> VocabularyPreviewViewModel(words) }
}

/** Koin parameters can't be null, so the optional answers travel in a holder. */
class FirstRunAnswers(val preferences: OnboardingPreferences?)
