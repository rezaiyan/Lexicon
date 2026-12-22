package feature.sharing.di

import feature.sharing.InviteViewModel
import feature.sharing.ShareTagViewModel
import feature.sharing.SharedListViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

fun sharingPresentationModule() = module {
    viewModelOf(::ShareTagViewModel)
    viewModelOf(::SharedListViewModel)
    viewModelOf(::InviteViewModel)
}
