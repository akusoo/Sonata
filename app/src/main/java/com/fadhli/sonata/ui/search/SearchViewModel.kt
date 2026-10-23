package com.fadhli.sonata.ui.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.playback.PlaybackController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives [SearchUiState]. Collects tracks from [MediaLibraryRepository] and
 * favorited track IDs from [FavoriteRepository], exposing them as a
 * [StateFlow<SearchUiState>].
 *
 * Seeded with [SearchUiState.Loading] and transitions to
 * [SearchUiState.Loaded] on the first emission from the repositories,
 * avoiding a flash of wrong state on cold start. Combines the incoming
 * tracks with a locally-held query flow, filtering the tracks based on the
 * current query string.
 */
class SearchViewModel(
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val favoriteRepository: FavoriteRepository,
    private val playbackController: PlaybackController,
    // Overridable only so tests can pass the same TestDispatcher backing
    // MainDispatcherRule — see the flowOn call below and
    // MainDispatcherRule.kt's doc comment for why a real Dispatchers.Default
    // here would race a test's virtual-time scheduler and drop emissions.
    filterDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val query = MutableStateFlow("")

    /**
     * The text the search field displays. Compose snapshot state, set
     * synchronously inside [onQueryChange], so the field is handed its own
     * edit back on the very next recomposition.
     *
     * This must not be sourced from [uiState]. That flow round-trips through
     * `combine` + `flowOn(filterDispatcher)` + the substring filter, so it can
     * lag a keystroke; a text field whose value lags its edit resets the
     * cursor to position 0, and fast typing comes out scrambled ("Radiohead"
     * -> "aiheaR"). A `StateFlow` collected with `collectAsState` would still
     * hop through a coroutine dispatch before the field saw it, so this is
     * snapshot state rather than a flow. [SearchUiState.Loaded.query] stays for
     * the results pipeline and the no-results message.
     */
    var queryText: String by mutableStateOf("")
        private set

    val uiState: StateFlow<SearchUiState> = combine(
        mediaLibraryRepository.tracks(),
        favoriteRepository.favoriteTrackIds(),
        mediaLibraryRepository.artists(),
        mediaLibraryRepository.albums(),
        query,
    ) { tracks, favoriteIds, artists, albums, currentQuery ->
        SearchUiState.Loaded(
            query = currentQuery,
            // Each group is ranked by matchRank BEFORE the cap (so the best match is never cut), equal
            // rank keeps the repository order. Songs are never capped (the design has no "see all songs" screen, and tracks are
            // the group people search for); artists and albums are, so a query that happens to
            // match many names does not bury the songs.
            results = rankedTracks(tracks, currentQuery),
            favoriteTrackIds = favoriteIds,
            artistResults = rankedBy(artists, currentQuery, Artist::name).take(SEARCH_GROUP_CAP),
            albumResults = rankedBy(albums, currentQuery, Album::title).take(SEARCH_GROUP_CAP),
        ) as SearchUiState
    }
        // The filter above is CPU work (per-track lowercase + substring
        // checks across the whole library), not I/O, but it still shouldn't
        // run on Dispatchers.Main.immediate on every keystroke — this app's
        // whole premise is speed (see docs/ARCHITECTURE.md's performance
        // rules).
        .flowOn(filterDispatcher)
        .stateIn(
            scope = viewModelScope,
            // WhileSubscribed, not Lazily: the upstream flows hold live
            // registrations (MediaLibraryRepository.tracks() has a
            // ContentObserver; FavoriteRepository.favoriteTrackIds() has Room
            // query listeners) that only unregister when collection actually
            // stops. Lazily would keep these registrations running for the
            // ViewModel's whole lifetime even with zero active screens
            // collecting it; WhileSubscribed(5000) tears them down shortly
            // after the last collector goes away and cheaply re-subscribes
            // on return.
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SearchUiState.Loading,
        )

    fun onQueryChange(newQuery: String) {
        queryText = newQuery
        query.value = newQuery
    }

    fun onToggleFavorite(trackId: Long) {
        viewModelScope.launch {
            favoriteRepository.toggleFavorite(trackId)
        }
    }

    fun onPlayNextClick(index: Int) {
        val state = uiState.value
        if (state is SearchUiState.Loaded) {
            state.results.getOrNull(index)?.let { track ->
                playbackController.playNext(track)
            }
        }
    }

    class Factory(
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val favoriteRepository: FavoriteRepository,
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return SearchViewModel(
                mediaLibraryRepository = mediaLibraryRepository,
                favoriteRepository = favoriteRepository,
                playbackController = playbackController,
            ) as T
        }
    }
}

/**
 * Maximum number of results to show per group (Artists, Albums) in grouped search results.
 * Tracks are not capped — only Artists and Albums are, to keep the page from being
 * dominated by long lists.
 */
internal const val SEARCH_GROUP_CAP = 5

/**
 * True if [track] matches [query] by case-insensitive substring on title,
 * artist, or album. A blank (or all-whitespace) [query] matches nothing —
 * "show nothing, not everything" is the resting state, not "no filter."
 * [query]'s leading/trailing whitespace is trimmed before comparing.
 */
internal fun matchesQuery(track: Track, query: String): Boolean {
    val trimmedQuery = query.trim()
    if (trimmedQuery.isEmpty()) {
        return false
    }

    val lowerQuery = trimmedQuery.lowercase()
    return (
        track.title.lowercase().contains(lowerQuery) ||
            track.artist.lowercase().contains(lowerQuery) ||
            track.album.lowercase().contains(lowerQuery)
        )
}

/**
 * True if [artist] matches [query] by case-insensitive substring on the artist's name only.
 * A blank (or all-whitespace) [query] matches nothing.
 * [query]'s leading/trailing whitespace is trimmed before comparing.
 */
internal fun matchesArtist(artist: Artist, query: String): Boolean = containsQuery(artist.name, query)

/**
 * True if [album] matches [query] by case-insensitive substring on the album's title only
 * (not the album's artist). A blank (or all-whitespace) [query] matches nothing.
 * [query]'s leading/trailing whitespace is trimmed before comparing.
 */
internal fun matchesAlbum(album: Album, query: String): Boolean = containsQuery(album.title, query)

/** Case-insensitive substring match of the trimmed [query] in [text]; a blank query matches nothing. */
private fun containsQuery(text: String, query: String): Boolean {
    val trimmedQuery = query.trim()
    if (trimmedQuery.isEmpty()) return false
    return text.lowercase().contains(trimmedQuery.lowercase())
}

/** Items whose [name] matches [query], best [matchRank] first; equal ranks keep their input order (stable sort). */
private fun <T> rankedBy(items: List<T>, query: String, name: (T) -> String): List<T> =
    items.mapNotNull { item -> matchRank(name(item), query)?.let { item to it.ordinal } }
        .sortedBy { it.second }
        .map { it.first }

/**
 * Tracks matching [query] (title, artist or album per [matchesQuery]), ranked by title match
 * quality first; a track that matches only through its artist or album ranks after every title
 * match, ordered by that match's rank. Equal ranks keep the repository order.
 */
private fun rankedTracks(tracks: List<Track>, query: String): List<Track> =
    tracks.filter { matchesQuery(it, query) }
        .map { track -> track to trackRankKey(track, query) }
        .sortedBy { it.second }
        .map { it.first }

private fun trackRankKey(track: Track, query: String): Int {
    matchRank(track.title, query)?.let { return it.ordinal }
    val other = minOf(
        matchRank(track.album, query)?.ordinal ?: Int.MAX_VALUE,
        (track.artists.minOfOrNull { matchRank(it, query)?.ordinal ?: Int.MAX_VALUE } ?: Int.MAX_VALUE),
        matchRank(track.artist, query)?.ordinal ?: Int.MAX_VALUE,
    )
    return MatchRank.entries.size + if (other == Int.MAX_VALUE) 0 else other
}
