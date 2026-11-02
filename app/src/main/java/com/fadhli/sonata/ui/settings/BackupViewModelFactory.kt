package com.fadhli.sonata.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras

/**
 * Builds [BackupViewModel] from the application's backup actions, the same shape as [M3uViewModelFactory] (i99).
 * It lives in its own file so `BackupViewModel.kt` stays the logic under test.
 */
class BackupViewModelFactory(
    private val actions: BackupActions,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        @Suppress("UNCHECKED_CAST")
        return BackupViewModel(actions = actions) as T
    }
}
