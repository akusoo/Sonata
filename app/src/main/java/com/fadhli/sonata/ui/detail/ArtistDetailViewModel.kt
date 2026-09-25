package com.fadhli.sonata.ui.detail

import androidx.lifecycle.ViewModel
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.playback.PlaybackController
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random

/**
 * ViewModel for Artist Detail screen. Manages loading an artist's details, their albums,
 * and their tracks, and handling playback actions (play all, shuffle, track clicks).
 */
class ArtistDetailViewModel(
    private val artistId: Long,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val playbackController: PlaybackController,
    private val random: Random = Random.Default,
) : ViewModel() {

    /**
     * The current state of the artist detail screen: loading, not found, or loaded
     * with the artist, their albums, and their tracks.
     */
    val uiState: StateFlow<ArtistDetailUiState>
        get() = TODO("not implemented")

    /**
     * User tapped "play all": play all tracks of the artist in order,
     * with shuffle disabled.
     */
    fun onPlayAll() {
        TODO("not implemented")
    }

    /**
     * User tapped "shuffle": play all tracks of the artist in a random order,
     * with shuffle enabled.
     */
    fun onShuffle() {
        TODO("not implemented")
    }

    /**
     * User tapped a track at the given index in the artist's track list.
     * Play that track and all subsequent tracks.
     */
    fun onTrackClick(index: Int) {
        TODO("not implemented")
    }
}
