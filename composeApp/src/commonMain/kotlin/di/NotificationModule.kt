package di

import data.notification.remote.IPushNotificationDataSource
import data.notification.remote.PushNotificationDataSource
import data.notification.remote.model.Platform
import data.notification.repository.NotificationEngagementRepositoryImpl
import data.notification.repository.NotificationRepositoryImpl
import data.notification.repository.PushTokenRepositoryImpl
import data.storage.DailyInsightCache
import data.storage.SecureStorage
import domain.notifications.repository.INotificationEngagementRepository
import domain.notifications.repository.INotificationRepository
import domain.notifications.repository.IPushTokenRepository
import domain.notifications.usecase.DeactivatePushTokenUseCase
import domain.notifications.usecase.InitializePushNotificationsUseCase
import domain.notifications.usecase.OpenNotificationSettingsUseCase
import domain.notifications.usecase.RegisterPushTokenUseCase
import domain.notifications.usecase.ReportNotificationOpenedUseCase
import domain.notifications.usecase.ReportRescueCompletedUseCase
import domain.notifications.usecase.RequestNotificationPermissionUseCase
import domain.notifications.usecase.ScheduleNotificationsUseCase
import domain.notifications.usecase.SendPendingNotificationOpensUseCase
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import notification.INotificationManager
import notification.NotificationTapHandler
import presentation.navigation.NotificationNavigator
import notification.createNotificationManager
import org.koin.core.module.dsl.factoryOf
import org.koin.core.scope.Scope
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import pushnotification.IPushTokenManager
import pushnotification.createPushTokenManager

fun notificationModule(backendUrl: String, platform: Platform) = module {

    // Notification Manager (platform-specific)
    single<INotificationManager> { createNotificationManager() }

    // Push Token Manager (platform-specific)
    single<IPushTokenManager> { createPushTokenManager() }

    // Notification Payload Handlers
    single<notification.payload.NotificationPayloadHandlerRegistry> {
        notification.payload.NotificationPayloadHandlerRegistry(payloadHandlers().associateBy { it.type })
    }

    // Data Sources
    single<IPushNotificationDataSource> {
        PushNotificationDataSource(
            baseUrl = backendUrl,
            getAuthToken = { get<SecureStorage>().getAccessToken() },
            httpClient = get<HttpClient>()
        )
    }

    // Repositories
    single<IPushTokenRepository> {
        PushTokenRepositoryImpl(
            pushTokenManager = get(),
            pushNotificationDataSource = get(),
            secureStorage = get(),
            platform = platform
        )
    }

    single<INotificationRepository> {
        NotificationRepositoryImpl(notificationManager = get())
    }

    single<INotificationEngagementRepository> {
        NotificationEngagementRepositoryImpl(pushNotificationDataSource = get(), queries = get())
    }

    // Use Cases
    singleOf(::ScheduleNotificationsUseCase)
    singleOf(::RegisterPushTokenUseCase)
    singleOf(::DeactivatePushTokenUseCase)
    singleOf(::RequestNotificationPermissionUseCase)
    singleOf(::OpenNotificationSettingsUseCase)
    singleOf(::InitializePushNotificationsUseCase)
    factoryOf(::ReportNotificationOpenedUseCase)
    factoryOf(::ReportRescueCompletedUseCase)
    factoryOf(::SendPendingNotificationOpensUseCase)

    single { NotificationNavigator() }
    single {
        NotificationTapHandler(
            reportNotificationOpened = get(),
            navigator = get(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        )
    }
}

/** Handlers for data pushes, keyed by their push type. */
private fun Scope.payloadHandlers(): List<notification.payload.NotificationPayloadHandler> = listOf(
    notification.payload.AccountDeletionHandler(
        clearAllUserDataUseCase = get(),
        onboardingRepository = get(),
    ),
    notification.payload.SignOutHandler(
        clearAllUserDataUseCase = get()
    ),
    notification.payload.DailyInsightHandler(
        dailyInsightCache = get<DailyInsightCache>()
    ),
    notification.payload.NoOpHandler("streak_reminder"),
    notification.payload.NoOpHandler("review_reminder"),
    notification.payload.NoOpHandler("achievement_unlocked"),
    notification.payload.SubscriptionUpdatedHandler(refreshSubscriptionState = get()),
    notification.payload.SupportReplyHandler(syncSupportReplies = get()),
)
