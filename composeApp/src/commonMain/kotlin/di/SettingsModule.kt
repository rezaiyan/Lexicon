package di

import data.settings.local.ISettingsLocalDataSource
import data.settings.local.SettingsLocalDataSourceImpl
import data.settings.remote.ISettingsRemoteDataSource
import data.settings.remote.SettingsRemoteDataSourceImpl
import data.settings.repository.SettingsRepositoryImpl
import data.streak.remote.IStreakRemoteDataSource
import data.streak.remote.StreakRemoteDataSource
import data.streak.repository.StreakRepositoryImpl
import domain.settings.repository.ISettingsRepository
import domain.settings.usecase.GetDailyGoalWordsUseCase
import domain.settings.usecase.GetReviewSettingsUseCase
import domain.settings.usecase.GetSkipTagSelectorUseCase
import domain.settings.usecase.ObserveReminderHourUseCase
import domain.settings.usecase.ObserveSpeechRateUseCase
import domain.settings.usecase.RefreshReminderHourUseCase
import domain.settings.usecase.SetDailyGoalWordsUseCase
import domain.settings.usecase.SetNotificationsEnabledUseCase
import domain.settings.usecase.SetReminderHourUseCase
import domain.settings.usecase.SetReviewRemindersEnabledUseCase
import domain.settings.usecase.SetSkipTagSelectorUseCase
import domain.settings.usecase.SetThemeModeUseCase
import domain.settings.usecase.SetTtsExpressivenessUseCase
import domain.settings.usecase.SetTtsSpeechRateUseCase
import domain.settings.usecase.SetTtsVoiceUseCase
import domain.settings.usecase.SyncDeviceTimezoneUseCase
import domain.streak.repository.IStreakRepository
import domain.streak.usecase.GetStreakUseCase
import domain.streak.usecase.RecordStreakActivityUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

fun settingsModule() = module {

    // Local Data Sources
    single<ISettingsLocalDataSource> { SettingsLocalDataSourceImpl(queries = get()) }

    // Remote Data Sources
    single<ISettingsRemoteDataSource> { SettingsRemoteDataSourceImpl(apiClient = get()) }
    single<IStreakRemoteDataSource> { StreakRemoteDataSource(apiClient = get()) }

    // Repositories
    single {
        SettingsRepositoryImpl(
            localDataSource = get(),
            remoteDataSource = get(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        )
    } bind ISettingsRepository::class

    single<IStreakRepository> {
        StreakRepositoryImpl(streakRemoteDataSource = get())
    }

    // Use Cases - Settings Read
    singleOf(::GetDailyGoalWordsUseCase)
    single { GetReviewSettingsUseCase() }
    singleOf(::ObserveSpeechRateUseCase)

    // Use Cases - Settings Write
    singleOf(::SetDailyGoalWordsUseCase)
    factoryOf(::ObserveReminderHourUseCase)
    factoryOf(::SetReminderHourUseCase)
    factoryOf(::RefreshReminderHourUseCase)
    singleOf(::SetThemeModeUseCase)
    singleOf(::SetNotificationsEnabledUseCase)
    singleOf(::SetReviewRemindersEnabledUseCase)
    singleOf(::SetTtsSpeechRateUseCase)
    singleOf(::SetTtsVoiceUseCase)
    singleOf(::SetTtsExpressivenessUseCase)
    singleOf(::GetSkipTagSelectorUseCase)
    singleOf(::SetSkipTagSelectorUseCase)
    factoryOf(::SyncDeviceTimezoneUseCase)

    // Use Cases - Streak
    singleOf(::GetStreakUseCase)
    singleOf(::RecordStreakActivityUseCase)
}
