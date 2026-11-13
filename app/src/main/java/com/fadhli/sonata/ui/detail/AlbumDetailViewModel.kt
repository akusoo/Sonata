package com.fadhli.sonata.ui.detail

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.online.OnlineArtRepository
import com.fadhli.sonata.data.online.OnlineFetchOutcome
import com.fadhli.sonata.data.online.onlineAlbumKey
import com.fadhli.sonata.data.online.shouldShowCoverActions
import com.fadhli.sonata.playback.PlaybackController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The change-cover sheet offers at most this many other releases (i116-c, decision 2). */
private const val MAX_COVER_CANDIDATES = 8

/**
 * The Online sources hooks the album's cover actions use (i116-c). Everything is supplied lazily: while the switch
 * is off, [repository] is never called, so no repository, database or network object is built for this screen.
 */
class OnlineCovers(
    val switchOn: Flow<Boolean>,
    val repository: () -> OnlineArtRepository,
    val gateOpen: () -> Boolean,
    val hasEmbeddedArt: suspend (Uri) -> Boolean,
) {
    companion object {
        /** No Online sources wiring: the cover actions are never offered. The default, for tests and previews. */
        val Off = OnlineCovers(
            switchOn = flowOf(false),
            repository = { error("Online sources is not wired into this screen") },
            gateOpen = { false },
            hasEmbeddedArt = { false },
        )
    }
}

/**
 * Drives the Album detail screen: the album row (picked from `albums()` by id,
 * the same way the Albums grid gets it), its tracks in track order, and the
 * play all / shuffle / row-tap actions. Also the album's cover actions (i116-c):
 * whether they are offered, the change-cover sheet and "remove online cover".
 *
 * Loading until both flows have emitted; NotFound if no album has [albumId]
 * (including one that disappears later, e.g. its files were deleted).
 */
class AlbumDetailViewModel(
    private val albumId: Long,
    private val mediaLibraryRepository: MediaLibraryRepository,
    favoriteRepository: FavoriteRepository,
    playbackController: PlaybackController,
    private val onlineCovers: OnlineCovers = OnlineCovers.Off,
    // Overridable only so tests can pass the TestDispatcher backing MainDispatcherRule (like
    // LibraryViewModel's sortDispatcher).
    derivationDispatcher: CoroutineDispatcher = Dispatchers.Default,
    // The cover actions' file and database work (candidate lookups, downloads, writes), injected like the above.
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val playback = DetailPlayback(playbackController)

    /** The change-cover sheet: null while it is closed. */
    private val coverPicker = MutableStateFlow<CoverPickerState?>(null)
    private var pickerJob: Job? = null

    /** The last embedded-art probe, so the probe runs once per album rather than on every library emission. */
    private var lastProbe: Pair<Uri, Boolean>? = null

    val uiState: StateFlow<AlbumDetailUiState> = combine(
        mediaLibraryRepository.albums(),
        mediaLibraryRepository.tracksForAlbum(albumId),
        favoriteRepository.favoriteTrackIds(),
        onlineCovers.switchOn,
        coverPicker,
    ) { albums, tracks, favoriteTrackIds, switchOn, picker ->
        val album = albums.firstOrNull { it.id == albumId }
        if (album != null) {
            AlbumDetailUiState.Loaded(
                album = album,
                tracks = tracks,
                favoriteTrackIds = favoriteTrackIds,
                coverActions = coverActionsFor(album, switchOn),
                coverPicker = picker,
            )
        } else {
            AlbumDetailUiState.NotFound
        }
    }
        // The repository derives albums/artists and orders tracks downstream of its own IO flowOn, so
        // without this that work would run on Main.immediate (viewModelScope) on every MediaStore change.
        .flowOn(derivationDispatcher)
        .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AlbumDetailUiState.Loading,
    )

    private fun loadedTracks() = (uiState.value as? AlbumDetailUiState.Loaded)?.tracks.orEmpty()

    /** Play the album in order, shuffle off. */
    fun onPlayAll() = playback.playAll(loadedTracks())

    /** Shuffle the album, starting at a random track. */
    fun onShuffle() = playback.shuffle(loadedTracks())

    /** Play from the tapped row. */
    fun onTrackClick(index: Int) = playback.playFrom(loadedTracks(), index)

    /**
     * Whether "change cover" and "remove online cover" are offered for [album] (i116-c, decision 1): the switch is on,
     * the album has an online key (a real title and artist) and no embedded art. Off means no probe at all.
     */
    private suspend fun coverActionsFor(album: Album, switchOn: Boolean): Boolean {
        if (!switchOn || onlineAlbumKey(album.title, album.artist) == null) return false
        val uri = album.representativeTrackUri
        val earlier = lastProbe
        val embedded = if (earlier != null && earlier.first == uri) {
            earlier.second
        } else {
            onlineCovers.hasEmbeddedArt(uri).also { lastProbe = uri to it }
        }
        return shouldShowCoverActions(switchOn = true, hasEmbeddedArt = embedded)
    }

    /** The album's online key, or null when there is no loaded album or no key (then nothing happens). */
    private fun loadedAlbumKey(): String? {
        val album = (uiState.value as? AlbumDetailUiState.Loaded)?.album ?: return null
        return onlineAlbumKey(album.title, album.artist)
    }

    /**
     * "Change cover" (i116-c, decision 2): opens the sheet and loads the other candidates' thumbnails one at a time,
     * on [ioDispatcher]. A thumbnail that fails is left out. The current release is not listed. It works on a REMOVED
     * album too, because its candidate ids are kept.
     */
    fun onChangeCoverOpened() {
        val key = loadedAlbumKey() ?: return
        pickerJob?.cancel()
        coverPicker.value = CoverPickerState(loading = true)
        pickerJob = viewModelScope.launch(ioDispatcher) {
            val repository = onlineCovers.repository()
            val current = repository.currentReleaseIdFor(key)
            val ids = repository.candidateIdsFor(key).filter { it != current }.take(MAX_COVER_CANDIDATES)
            for (id in ids) {
                val thumbnail = repository.candidateThumbnail(id, onlineCovers.gateOpen) ?: continue
                coverPicker.update { picker -> picker?.copy(candidates = picker.candidates + CoverCandidate(id, thumbnail)) }
            }
            coverPicker.update { picker -> picker?.copy(loading = false) }
        }
    }

    /**
     * A candidate was tapped: stores it as the album's cover. The sheet stays open while the download runs; it closes
     * on success, and on failure it stays with the one-line failure message and the old cover.
     */
    fun onCoverPicked(releaseId: String) {
        val key = loadedAlbumKey() ?: return
        viewModelScope.launch(ioDispatcher) {
            val outcome = onlineCovers.repository().chooseCover(key, releaseId, onlineCovers.gateOpen)
            if (outcome == OnlineFetchOutcome.Done) {
                pickerJob?.cancel()
                coverPicker.value = null
            } else {
                coverPicker.update { picker -> picker?.copy(pickFailed = true) }
            }
        }
    }

    /** The change-cover sheet was closed (scrim, back, or the close action). */
    fun onCoverPickerDismissed() {
        pickerJob?.cancel()
        pickerJob = null
        coverPicker.value = null
    }

    /** "Remove online cover" (i116-c, decision 3): deletes the cached image and keeps the album REMOVED. */
    fun onRemoveCover() {
        val key = loadedAlbumKey() ?: return
        viewModelScope.launch(ioDispatcher) {
            onlineCovers.repository().removeCover(key)
        }
    }

    class Factory(
        private val albumId: Long,
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val favoriteRepository: FavoriteRepository,
        private val playbackController: PlaybackController,
        private val onlineCovers: OnlineCovers = OnlineCovers.Off,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return AlbumDetailViewModel(
                albumId,
                mediaLibraryRepository,
                favoriteRepository,
                playbackController,
                onlineCovers,
            ) as T
        }
    }
}
