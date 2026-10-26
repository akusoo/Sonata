package com.fadhli.sonata.ui.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.fadhli.sonata.data.m3u.M3uExporter
import com.fadhli.sonata.data.m3u.M3uImporter
import com.fadhli.sonata.data.playlist.PlaylistRepository

/**
 * Builds [M3uViewModel] from the application's M3U use cases, the same shape as the other screens' `Factory`
 * classes (i55-b). It lives in its own file so `M3uViewModel.kt` stays the logic under test.
 */
class M3uViewModelFactory(
    private val importer: M3uImporter,
    private val exporter: M3uExporter,
    private val playlistRepository: PlaylistRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        @Suppress("UNCHECKED_CAST")
        return M3uViewModel(
            importer = importer,
            exporter = exporter,
            playlistRepository = playlistRepository,
        ) as T
    }
}
