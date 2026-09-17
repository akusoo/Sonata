package com.fadhli.sonata.ui.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.favorites.FavoriteRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives [FavoritesUiState]. Collects favorited tracks from [FavoriteRepository],
 * exposing them as a [StateFlow<FavoritesUiState>].
 *
 * Seeded with [Loading] and transitions to [FavoritesUiState.Loaded] on the
 * first emission from the repository, avoiding a flash of wrong state on
 * cold start.
 */
class FavoritesViewModel(
    private val favoriteRepository: FavoriteRepository,
) : ViewModel() {

    val uiState: StateFlow<FavoritesUiState> = favoriteRepository.favorites()
        .map { tracks ->
            FavoritesUiState.Loaded(tracks) as FavoritesUiState
        }
        .stateIn(
            scope = viewModelScope,
            // WhileSubscribed, not Lazily: the upstream flow holds live
            // registrations (Room query listeners) that only unregister when
            // collection actually stops. Lazily would keep these registrations
            // running for the ViewModel's whole lifetime even with zero active
            // screens collecting it; WhileSubscribed(5000) tears them down
            // shortly after the last collector goes away and cheaply re-subscribes
            // on return.
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = FavoritesUiState.Loading,
        )

    fun onToggleFavorite(trackId: Long) {
        viewModelScope.launch {
            favoriteRepository.toggleFavorite(trackId)
        }
    }

    class Factory(
        private val favoriteRepository: FavoriteRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return FavoritesViewModel(favoriteRepository = favoriteRepository) as T
        }
    }
}
