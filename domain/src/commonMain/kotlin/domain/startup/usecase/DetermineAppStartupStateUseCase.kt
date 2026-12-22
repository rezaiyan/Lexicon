package domain.startup.usecase

import core.common.Try
import core.common.UseCase
import core.common.getOrDefault
import core.common.getOrNull
import domain.onboarding.repository.IOnboardingRepository
import domain.onboarding.usecase.GetGuestProgressUseCase
import domain.startup.model.AppStartupDestination

/**
 * Determines where the app should navigate after session verification.
 *
 * Input: [Boolean] — whether the user is currently authenticated.
 * Output: [AppStartupDestination] — the navigation target.
 */
class DetermineAppStartupStateUseCase(
    private val onboardingRepository: IOnboardingRepository,
    private val getGuestProgress: GetGuestProgressUseCase,
) : UseCase<Boolean, AppStartupDestination> {

    override suspend fun invoke(params: Boolean): Try<AppStartupDestination> {
        val isAuthenticated = params
        val onboardingCompleted = onboardingRepository.hasCompletedOnboarding().getOrDefault(false)

        val destination = when {
            onboardingCompleted && isAuthenticated -> AppStartupDestination.Ready

            onboardingCompleted -> AppStartupDestination.RequiresAuth

            isAuthenticated -> {
                // Authenticated but no onboarding flag — returning user after reinstall.
                // Skip onboarding and mark it completed.
                onboardingRepository.markOnboardingCompleted()
                AppStartupDestination.Ready
            }

            else -> {
                val progress = getGuestProgress(Unit).getOrNull()
                if (progress == null || progress.words.isEmpty()) {
                    AppStartupDestination.FirstRun
                } else {
                    AppStartupDestination.SaveProgress(progress)
                }
            }
        }

        return Try.success(destination)
    }
}
