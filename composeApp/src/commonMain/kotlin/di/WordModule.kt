package di

import core.common.getOrDefault
import data.ai.remote.AiRemoteDataSource
import data.ai.remote.IAiRemoteDataSource
import data.ai.repository.AiRepositoryImpl
import data.tag.local.ITagLocalDataSource
import data.tag.local.TagLocalDataSource
import data.tag.remote.ITagRemoteDataSource
import data.tag.remote.TagRemoteDataSource
import data.tag.repository.TagRepositoryImpl
import data.word.local.IWordLocalDataSource
import data.word.local.WordLocalDataSource
import data.word.remote.IWordRemoteDataSource
import data.word.remote.WordRemoteDataSource
import data.word.repository.ReviewSyncRepository
import data.word.repository.WordRepositoryImpl
import data.word.sync.IWordConflictResolver
import data.word.sync.IWordRemoteSyncHandler
import data.word.sync.WordConflictResolver
import data.word.sync.WordRemoteSyncHandler
import domain.ai.repository.IAiRepository
import domain.ai.usecase.IsAiAvailableUseCase
import domain.settings.usecase.GetDailyGoalWordsUseCase
import domain.tag.repository.ITagRepository
import domain.tag.usecase.AssignWordTagsUseCase
import domain.tag.usecase.BatchAssignTagsUseCase
import domain.tag.usecase.CreateTagUseCase
import domain.tag.usecase.DeleteTagUseCase
import domain.tag.usecase.GetDueTagsUseCase
import domain.tag.usecase.GetTagsByLevelUseCase
import domain.tag.usecase.GetTagsUseCase
import domain.tag.usecase.RenameTagUseCase
import domain.tag.usecase.SyncTagsFromRemoteUseCase
import domain.widget.usecase.GetDailyWidgetDataUseCase
import domain.word.model.DailyPlan
import domain.word.repository.IReviewSyncRepository
import domain.word.repository.IWordRepository
import domain.word.usecase.BatchUpdateLanguagesUseCase
import domain.word.usecase.DeleteWordUseCase
import domain.word.usecase.DeleteWordsUseCase
import domain.word.usecase.ExportWordsUseCase
import domain.word.usecase.FlushReviewSyncQueueUseCase
import domain.word.usecase.GetAllWordsUseCase
import domain.word.usecase.GetDueWordsByTagUseCase
import domain.word.usecase.GetDueWordsUseCase
import domain.word.usecase.GetProgressStatsUseCase
import domain.word.usecase.GetReviewRoundUseCase
import domain.word.usecase.GetSourceLanguageUseCase
import domain.word.usecase.GetTodayPlanUseCase
import domain.word.usecase.GetWordsByStageUseCase
import domain.word.usecase.LoadReviewQueueUseCase
import domain.word.usecase.RefreshWordsUseCase
import domain.word.usecase.ReviewWordUseCase
import domain.word.usecase.SyncRemoteToLocalUseCase
import domain.word.usecase.UndoReviewUseCase
import domain.word.usecase.UpdateWordUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

fun wordModule() = module {

    // Tag Data Components
    single<ITagLocalDataSource> { TagLocalDataSource(queries = get()) }
    single<ITagRemoteDataSource> { TagRemoteDataSource(apiClient = get()) }
    single<ITagRepository> { TagRepositoryImpl(localDataSource = get(), remoteDataSource = get()) }

    // Tag Use Cases
    singleOf(::GetTagsUseCase)
    singleOf(::GetTagsByLevelUseCase)
    singleOf(::GetDueTagsUseCase)
    singleOf(::CreateTagUseCase)
    singleOf(::RenameTagUseCase)
    singleOf(::DeleteTagUseCase)
    singleOf(::AssignWordTagsUseCase)
    singleOf(::BatchAssignTagsUseCase)
    singleOf(::SyncTagsFromRemoteUseCase)

    // Word Data Components
    single<IWordLocalDataSource> { WordLocalDataSource(queries = get()) }
    single<IWordRemoteSyncHandler> {
        WordRemoteSyncHandler(wordRemoteDataSource = get(), performanceTracer = get())
    }
    single<IWordConflictResolver> { WordConflictResolver() }

    // Remote Data Sources
    single<IWordRemoteDataSource> { WordRemoteDataSource(apiClient = get()) }
    single<IAiRemoteDataSource> { AiRemoteDataSource(apiClient = get()) }

    // Repositories
    single<IReviewSyncRepository> { ReviewSyncRepository(queries = get()) }

    single<IWordRepository> {
        // localDataSource, remoteSyncHandler, conflictResolver, sessionManager, settingsLocalDataSource, scope
        val uploadScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        WordRepositoryImpl(get(), get(), get(), get(), get(), uploadScope)
    }

    single {
        AiRepositoryImpl(aiRemoteDataSource = get(), credits = get())
    } bind IAiRepository::class

    // Use Cases - Vocabulary
    singleOf(::ReviewWordUseCase)
    factoryOf(::UndoReviewUseCase)
    factory { GetReviewRoundUseCase(get(), get(), get()) }
    singleOf(::GetProgressStatsUseCase)
    singleOf(::GetWordsByStageUseCase)
    singleOf(::GetDueWordsUseCase)
    single { LoadReviewQueueUseCase(get(), get(), get(), get(), get()) }
    factory { GetTodayPlanUseCase(get(), get()) }
    singleOf(::GetDueWordsByTagUseCase)
    singleOf(::IsAiAvailableUseCase)
    singleOf(::SyncRemoteToLocalUseCase)
    singleOf(::FlushReviewSyncQueueUseCase)
    singleOf(::RefreshWordsUseCase)

    // Use Cases - Word Management
    singleOf(::GetAllWordsUseCase)
    singleOf(::DeleteWordUseCase)
    singleOf(::BatchUpdateLanguagesUseCase)
    singleOf(::DeleteWordsUseCase)
    singleOf(::UpdateWordUseCase)
    singleOf(::ExportWordsUseCase)
    singleOf(::GetSourceLanguageUseCase)

    // Use Cases - Widget
    // Explicit lambda: the `nowMillis` default param can't be resolved by singleOf.
    single {
        val getDailyGoal = get<GetDailyGoalWordsUseCase>()
        GetDailyWidgetDataUseCase(
            get(), get(), get(),
            observeLearningFocus = get(),
            getDailyGoal = { getDailyGoal().getOrDefault(DailyPlan.DEFAULT_PACE) },
        )
    }
}
