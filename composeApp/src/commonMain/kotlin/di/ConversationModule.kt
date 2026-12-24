package di

import asr.createAsrEngine
import asr.createAsrModelFiles
import asr.createMicrophone
import data.conversation.ConversationRepositoryImpl
import data.conversation.SpeechRepositoryImpl
import data.conversation.remote.ConversationRemoteDataSource
import data.conversation.remote.IConversationRemoteDataSource
import domain.conversation.repository.IConversationRepository
import domain.conversation.repository.ISpeechRepository
import domain.conversation.usecase.CheckConversationModelsUseCase
import domain.conversation.usecase.ClearPartnerMemoryUseCase
import domain.conversation.usecase.ForgetPartnerMemoryUseCase
import domain.conversation.usecase.GetOpenConversationUseCase
import domain.conversation.usecase.GetPartnerMemoryUseCase
import domain.conversation.usecase.DownloadConversationModelsUseCase
import domain.conversation.usecase.EndConversationUseCase
import domain.conversation.usecase.GetConversationDefaultsUseCase
import domain.conversation.usecase.ListenForUtteranceUseCase
import domain.conversation.usecase.PrepareSpeechUseCase
import domain.conversation.usecase.ReleaseSpeechUseCase
import domain.conversation.usecase.SaveRecapWordsUseCase
import domain.conversation.usecase.SendConversationTurnUseCase
import domain.conversation.usecase.StartConversationUseCase
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module

/** Voice conversation partner: server-side partner, on-device speech recognition. */
fun conversationModule() = module {
    single<IConversationRemoteDataSource> { ConversationRemoteDataSource(apiClient = get()) }
    single<IConversationRepository> { ConversationRepositoryImpl(remote = get(), credits = get()) }
    single<ISpeechRepository> {
        SpeechRepositoryImpl(engine = createAsrEngine(), microphone = createMicrophone(), files = createAsrModelFiles())
    }

    factoryOf(::StartConversationUseCase)
    factoryOf(::GetOpenConversationUseCase)
    factoryOf(::SendConversationTurnUseCase)
    factoryOf(::EndConversationUseCase)
    factoryOf(::GetConversationDefaultsUseCase)
    factoryOf(::SaveRecapWordsUseCase)
    factoryOf(::CheckConversationModelsUseCase)
    factoryOf(::DownloadConversationModelsUseCase)
    factoryOf(::PrepareSpeechUseCase)
    factoryOf(::ListenForUtteranceUseCase)
    factoryOf(::ReleaseSpeechUseCase)
    factoryOf(::GetPartnerMemoryUseCase)
    factoryOf(::ForgetPartnerMemoryUseCase)
    factoryOf(::ClearPartnerMemoryUseCase)
}
