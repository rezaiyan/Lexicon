package di

import data.celebration.CelebrationLocalDataSource
import data.celebration.CelebrationRepositoryImpl
import data.celebration.ICelebrationLocalDataSource
import domain.celebration.repository.ICelebrationRepository
import domain.celebration.usecase.CountKnownWordsUseCase
import domain.celebration.usecase.GetWeeklyRecapUseCase
import domain.celebration.usecase.MarkRecapSeenUseCase
import domain.celebration.usecase.ObserveCelebrationPrefsUseCase
import domain.celebration.usecase.PassMilestoneUseCase
import domain.celebration.usecase.SetCelebrationsEnabledUseCase
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module

/** Milestones of known words and the weekly recap. */
fun celebrationModule() = module {
    single<ICelebrationLocalDataSource> { CelebrationLocalDataSource(queries = get()) }
    single<ICelebrationRepository> { CelebrationRepositoryImpl(local = get()) }
    factoryOf(::ObserveCelebrationPrefsUseCase)
    factoryOf(::SetCelebrationsEnabledUseCase)
    factoryOf(::CountKnownWordsUseCase)
    factoryOf(::PassMilestoneUseCase)
    factoryOf(::MarkRecapSeenUseCase)
    // Explicit lambda: the clock's default can't be resolved by Koin's constructor DSL.
    factory { GetWeeklyRecapUseCase(statsRepository = get()) }
}
