package di

import data.tts.repository.TtsRepositoryImpl
import domain.tts.repository.ITtsRepository
import domain.tts.usecase.DeleteTtsModelUseCase
import domain.tts.usecase.DownloadTtsModelUseCase
import domain.tts.usecase.GetSpokenLanguagesUseCase
import domain.tts.usecase.GetTtsModelsInfoUseCase
import domain.tts.usecase.HasVoiceUseCase
import domain.tts.usecase.ObserveTtsStateUseCase
import domain.tts.usecase.SelectTtsVoiceUseCase
import domain.tts.usecase.SpeakWordUseCase
import domain.tts.usecase.StopSpeakingUseCase
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import tts.IModelFileManager
import tts.createModelFileManager
import tts.createTtsEngine

fun ttsModule() = module {
    single<IModelFileManager> { createModelFileManager() }

    single<ITtsRepository> {
        TtsRepositoryImpl(
            engineFactory = ::createTtsEngine,
            modelFileManager = get(),
            performanceTracer = get(),
            settingsRepository = get(),
        )
    }

    singleOf(::ObserveTtsStateUseCase)
    factoryOf(::SpeakWordUseCase)
    factoryOf(::HasVoiceUseCase)
    factoryOf(::GetSpokenLanguagesUseCase)
    singleOf(::StopSpeakingUseCase)
    singleOf(::GetTtsModelsInfoUseCase)
    singleOf(::DeleteTtsModelUseCase)
    singleOf(::DownloadTtsModelUseCase)
    singleOf(::SelectTtsVoiceUseCase)
}
