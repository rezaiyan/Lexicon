package domain.startup.model

import domain.onboarding.model.GuestProgress

/**
 * Domain representation of where the app should navigate after startup/auth verification.
 * ViewModels map this to platform-specific UI state (e.g. AppUiState in presentation layer).
 */
sealed interface AppStartupDestination {
    /** User is authenticated and has completed onboarding — show main content. */
    data object Ready : AppStartupDestination

    /** Signed in with an empty library: pick a language and first words. */
    data object Onboarding : AppStartupDestination

    /** Nobody has used the app on this device yet: try it before signing in. */
    data object FirstRun : AppStartupDestination

    /** Someone tried the app without signing in: their words wait for an account. */
    data class SaveProgress(val progress: GuestProgress) : AppStartupDestination

    /** Signed out on a device where someone has finished onboarding. */
    data object RequiresAuth : AppStartupDestination
}
