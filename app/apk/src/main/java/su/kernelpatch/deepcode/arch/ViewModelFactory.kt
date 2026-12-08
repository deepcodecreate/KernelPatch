package su.kernelpatch.deepcode.arch

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import su.kernelpatch.deepcode.core.di.ServiceLocator
import su.kernelpatch.deepcode.ui.deny.DenyListViewModel
import su.kernelpatch.deepcode.ui.flash.FlashViewModel
import su.kernelpatch.deepcode.ui.home.HomeViewModel
import su.kernelpatch.deepcode.ui.install.InstallViewModel
import su.kernelpatch.deepcode.ui.log.LogViewModel
import su.kernelpatch.deepcode.ui.module.ActionViewModel
import su.kernelpatch.deepcode.ui.module.ModuleViewModel
import su.kernelpatch.deepcode.ui.settings.SettingsViewModel
import su.kernelpatch.deepcode.ui.superuser.SuperuserGrantViewModel
import su.kernelpatch.deepcode.ui.superuser.SuperuserViewModel

val VMFactory: ViewModelProvider.Factory = viewModelFactory {
    initializer { HomeViewModel(ServiceLocator.networkService) }
    initializer { LogViewModel(ServiceLocator.logRepo) }
    initializer { SuperuserViewModel(ServiceLocator.policyDB) }
    initializer { SuperuserGrantViewModel(ServiceLocator.policyDB) }
    initializer { InstallViewModel(ServiceLocator.networkService, ServiceLocator.firmwareCrawler) }
    initializer { DenyListViewModel() }
    initializer { FlashViewModel(createSavedStateHandle()) }
    initializer { ActionViewModel(createSavedStateHandle()) }
    initializer { ModuleViewModel() }
    initializer { SettingsViewModel() }
}
