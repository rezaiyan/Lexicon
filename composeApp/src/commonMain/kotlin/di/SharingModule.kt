package di

import data.sharing.ISharingRemoteDataSource
import data.sharing.SharingRemoteDataSource
import data.sharing.SharingRepositoryImpl
import domain.sharing.repository.ISharingRepository
import domain.sharing.usecase.AcceptPendingInviteUseCase
import domain.sharing.usecase.AddSharedListUseCase
import domain.sharing.usecase.GetInvitesUseCase
import domain.sharing.usecase.GetTagLinkUseCase
import domain.sharing.usecase.ObservePendingInviteUseCase
import domain.sharing.usecase.OpenSharedListUseCase
import domain.sharing.usecase.ShareTagUseCase
import domain.sharing.usecase.StopSharingTagUseCase
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import presentation.navigation.AppLinkHandler

/** Word lists and invites behind links, and the links that open the app. */
fun sharingModule() = module {
    single<ISharingRemoteDataSource> { SharingRemoteDataSource(apiClient = get()) }
    single<ISharingRepository> { SharingRepositoryImpl(remote = get()) }
    singleOf(::AppLinkHandler)

    factoryOf(::GetTagLinkUseCase)
    factoryOf(::ShareTagUseCase)
    factoryOf(::StopSharingTagUseCase)
    factoryOf(::OpenSharedListUseCase)
    factoryOf(::AddSharedListUseCase)
    factoryOf(::GetInvitesUseCase)
    factoryOf(::ObservePendingInviteUseCase)
    factoryOf(::AcceptPendingInviteUseCase)
}
