package com.fadhli.sonata.ui.detail

import androidx.lifecycle.ViewModel
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.playback.PlaybackController
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random

/**
 * ViewModel for Album Detail screen. Manages loading an album's details and tracks,
 * and handling playback actions (play all, shuffle, track clicks).
 */
class AlbumDetailViewModel(
    private val albumId: Long,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val playbackController: PlaybackController,
    private val random: Random = Random.Default,
) : ViewModel() {

    /**
     * The current state of the album detail screen: loading, not found, or loaded
     * with the album and its tracks.
     */
    val uiState: StateFlow<AlbumDetailUiState>
        get() = TODO("not implemented")

    /**
     * User tapped "play all": play all tracks of the album in order,
     * with shuffle disabled.
     */
    fun onPlayAll() {
        TODO("not implemented")
    }

    /**
     * User tapped "shuffle": play all tracks of the album in a random order,
     * with shuffle enabled.
     */
    fun onShuffle() {
        TODO("not implemented")
    }

    /**
     * User tapped a track at the given index in the album's track list.
     * Play that track and all subsequent tracks.
     */
    fun onTrackClick(index: Int) {
        TODO("not implemented")
    }
}
