package di

import analytics.IAnalyticsTracker
import analytics.createAnalyticsTracker
import domain.auth.manager.IUserManager
import domain.featureflag.IFeatureFlagProvider
import domain.streak.manager.IStreakManager
import featureflag.createFeatureFlagProvider
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import performance.IPerformanceTracer
import performance.createPerformanceTracer
import presentation.manager.StreakManagerImpl
import presentation.manager.UserManagerImpl
import domain.word.usecase.ClassifyImportErrorUseCase
import org.koin.core.module.dsl.singleOf
import presentation.viewmodel.AppNavigationViewModel
import feature.auth.di.authModule
import feature.study.di.studyModule
import feature.words.di.wordsModule
import feature.profile.di.profileModule
import feature.settings.di.settingsModule
import feature.onboarding.di.onboardingModule
import feature.subscription.di.subscriptionModule
import feature.leaderboard.di.leaderboardModule
import feature.sharing.di.sharingPresentationModule
import feature.support.di.supportModule as supportPresentationModule
import feature.addwords.di.addWordsPresentationModule
import data.analytics.tracking.AppEventQueue
import data.analytics.tracking.AppEventRemoteDataSource
import data.analytics.tracking.ServerAnalyticsTracker
import data.auth.token.ITokenManager
import domain.analytics.usecase.RetryAnalyticsSyncUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import domain.startup.usecase.DetermineAppStartupStateUseCase
import domain.startup.usecase.DeterminePostAuthDestinationUseCase
import feature.insights.di.insightsModule

fun presentationModule() = module {

    // Analytics Tracker (platform-specific, and our server)
    single<IAnalyticsTracker> {
        ServerAnalyticsTracker(
            platform = createAnalyticsTracker(),
            queue = AppEventQueue(queries = get()),
            remote = { AppEventRemoteDataSource(apiClient = get()) },
            isSignedIn = { get<ITokenManager>().hasTokens() },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1)),
        )
    }

    // KAN-15: Performance Tracer (platform-specific)
    single<IPerformanceTracer> { createPerformanceTracer() }

    // KAN-20: Feature Flag Provider (platform-specific)
    single<IFeatureFlagProvider> { createFeatureFlagProvider() }

    // User Manager
    single<IUserManager> {
        UserManagerImpl(
            logoutUseCase = get(),
            deleteAccountUseCase = get(),
            subscriptionManager = get(),
            streakManager = get(),
            deactivatePushTokenUseCase = get(),
        )
    }

    // Streak Manager
    single<IStreakManager> {
        StreakManagerImpl(streakRepository = get())
    }

    // Startup use cases
    singleOf(::DetermineAppStartupStateUseCase)
    singleOf(::DeterminePostAuthDestinationUseCase)

    // App Navigation (stays in presentation — app-level coordinator)
    viewModel {
        AppNavigationViewModel(
            onboardingRepository = get(),
            retryAnalyticsSyncUseCase = get<RetryAnalyticsSyncUseCase>(),
            determineAppStartupStateUseCase = get(),
            determinePostAuthDestinationUseCase = get(),
            addStarterWordsUseCase = get(),
            getGuestProgress = get(),
            recordStreakActivity = get(),
            uploadPendingWordsUseCase = get(),
            markMovedNoteSeen = get(),
            analytics = get(),
        )
    }

    singleOf(::ClassifyImportErrorUseCase)

    // Feature modules
    includes(
        authModule(),
        studyModule(),
        wordsModule(),
        profileModule(),
        settingsModule(),
        onboardingModule(),
        subscriptionModule(),
        leaderboardModule(),
        addWordsPresentationModule(),
        insightsModule(),
        supportPresentationModule(),
        sharingPresentationModule(),
    )
}
