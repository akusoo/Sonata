package com.fadhli.sonata.data.library

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.data.model.Genre
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.online.OnlineGenreOverlay
import com.fadhli.sonata.data.online.applyOnlineGenres
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Reads the device's local music library from [MediaStore].
 *
 * `MediaStore` is the single source of truth for what tracks exist — this
 * repository never keeps a list past its use: [allTracks] shares one live query among its subscribers and drops
 * it shortly after the last one leaves. It re-queries
 * whenever the audio media collection changes (via a [ContentObserver]), so
 * a collector's view of the library converges on what MediaStore currently
 * reports rather than drifting from it (see `docs/ARCHITECTURE.md`).
 *
 * [tracks] is the library the user sees: [allTracks] with the user's library filter (minimum length,
 * excluded folders) applied, once, here. Every screen and every derived list ([albums], [artists],
 * [tracksForAlbum], [tracksForArtist]) goes through it. [allTracks] is the raw list, only for looking up
 * something already playing that the filter may hide (Now Playing, the queue). The filter only hides: it
 * never touches the stored favorites, playlists or play counts.
 *
 * Manual constructor injection, no DI framework — matches
 * `docs/CONVENTIONS.md`. This class has no interface; it's the only
 * implementation and is exercised directly in tests.
 *
 * Callers are assumed to already hold `READ_MEDIA_AUDIO` /
 * `READ_EXTERNAL_STORAGE` — this repository does no permission checking.
 * Without it, [ContentResolver.query] typically throws [SecurityException]
 * (logged and ended: the shared flow stops instead of crashing the app) or returns an empty
 * cursor, depending on the OS version/OEM. The runtime permission request
 * flow is a separate roadmap item.
 */
class MediaLibraryRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    // ContentObserver needs a real Handler, and constructing one for real
    // requires a real Looper — both throw "not mocked" on the plain JVM unit
    // test classpath (no Robolectric here). Taking it as a constructor
    // param, defaulted to the real thing, means production code gets a real
    // main-looper Handler while tests inject a mock and never hit that
    // constructor at all — this default expression is only evaluated when
    // a caller doesn't supply one.
    private val observerHandler: Handler = Handler(Looper.getMainLooper()),
    // The scope the shared track flow lives in (see [tracks]); tests pass a virtual-time scope.
    private val sharingScope: CoroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher),
    // The user's library filter (a DataStore-backed flow in production), combined with the track list in
    // [tracks]. Defaults to "no filter" so tests and simple callers need not supply one.
    private val libraryFilter: Flow<LibraryFilter> = flowOf(LibraryFilter.NONE),
    // The online genre overlay (i117-a): the Online sources switch + the cached genres. The default, and the switch
    // OFF, leave the track list exactly as MediaStore reported it.
    private val onlineGenres: Flow<OnlineGenreOverlay> = flowOf(OnlineGenreOverlay.OFF),
) {

    /**
     * The music tracks the user sees: [allTracks] minus what the library filter hides (see
     * [applyLibraryFilter]). Emits once on subscribe, again every time MediaStore's external audio
     * collection changes, and again whenever the filter changes (a recombine, never a re-query).
     * Shared like [allTracks], so N screens run one filter, not N. Use this for anything that lists tracks.
     */
    fun tracks(): Flow<List<Track>> = filteredTracks

    /**
     * Every music track on the device, unfiltered. Only for resolving a track that is already playing or
     * queued, which the library filter may hide; anything that lists tracks uses [tracks].
     *
     * ONE query and ONE [ContentObserver] serve every subscriber (the Tracks, Albums and Artists tabs, Search,
     * the detail screens, playlists, favorites, the shuffle button): the flow is shared, with the latest list
     * replayed to a late subscriber. It keeps running for 5 seconds after the last subscriber leaves, so a quick
     * tab or screen switch does not tear the observer down and re-query; after that the upstream stops and the
     * cached list is dropped, so the next subscriber always starts from a fresh query, never a stale list.
     * Callers must hold the media permission before collecting: a failing query is not delivered to a collector
     * but to the sharing scope.
     */
    fun allTracks(): Flow<List<Track>> = sharedTracks

    private val filteredTracks: Flow<List<Track>> by lazy {
        // Fail open: if the filter setting cannot be read (DataStore I/O or corruption), show the whole library
        // rather than letting a preferences problem blank every screen.
        val filter = libraryFilter.catch { error ->
            Log.w("MediaLibraryRepository", "Library filter unreadable, showing everything", error)
            emit(LibraryFilter.NONE)
        }
        combine(sharedTracks, filter, ::applyLibraryFilter)
            .flowOn(ioDispatcher)
            // Same failure handling as sharedTracks, and one filter pass for all subscribers. No grace period of
            // its own: sharedTracks already holds the 5 s, so stacking a second one here would keep the
            // observer registered for 10 s. Re-starting this cheap combine inside that window re-queries nothing.
            .catch { error -> Log.w("MediaLibraryRepository", "Track filter failed", error) }
            .shareIn(
                scope = sharingScope,
                started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0),
                replay = 1,
            )
    }

    private val sharedTracks: Flow<List<Track>> by lazy {
        withOnlineGenres(observeTracks())
            // The sharing scope has no collector to hand a failure to, so an uncaught one would kill the process.
            // Log it and end the flow; a later subscriber after the grace period starts a fresh attempt.
            .catch { error -> Log.w("MediaLibraryRepository", "Track query failed", error) }
            .shareIn(
            scope = sharingScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000, replayExpirationMillis = 0),
            replay = 1,
        )
    }

    /**
     * Applies [applyOnlineGenres] to the MediaStore list (i117-a). The plain list is emitted as soon as it is read, even
     * while the overlay (a database read) has not loaded; the fill follows as a later emission. A switch change or a new
     * cached genre re-applies the overlay to the list already read, with no MediaStore query. With the switch OFF the
     * overlay is the same as none and the list passes through untouched.
     */
    private fun withOnlineGenres(source: Flow<List<Track>>): Flow<List<Track>> = channelFlow {
        val mutex = Mutex()
        var latest: List<Track>? = null
        var overlay = OnlineGenreOverlay.OFF
        launch {
            onlineGenres
                .map { if (it.enabled) it else OnlineGenreOverlay.OFF }
                .catch { error -> Log.w("MediaLibraryRepository", "Online genre overlay unreadable, ignoring it", error) }
                .collect { next ->
                    mutex.withLock {
                        if (next == overlay) return@withLock
                        overlay = next
                        latest?.let { send(applyOnlineGenres(it, next)) }
                    }
                }
        }
        source.collect { tracks ->
            mutex.withLock {
                latest = tracks
                send(applyOnlineGenres(tracks, overlay))
            }
        }
    }.flowOn(ioDispatcher)

    private fun observeTracks(): Flow<List<Track>> = callbackFlow {
        val resolver = context.contentResolver

        // ContentObserver only takes a Handler, not an arbitrary Executor/
        // CoroutineDispatcher (there's no such constructor) — its callback
        // runs on whatever Looper that Handler is bound to, the main looper
        // in production. The actual query stays off the main thread anyway
        // by launching onto ioDispatcher from inside onChange rather than
        // querying synchronously on the callback's own thread.
        val observer = object : ContentObserver(observerHandler) {
            override fun onChange(selfChange: Boolean) {
                launch(ioDispatcher) { trySend(queryTracks(resolver)) }
            }
        }
        resolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            /* notifyForDescendants = */ true,
            observer,
        )

        trySend(queryTracks(resolver))

        awaitClose { resolver.unregisterContentObserver(observer) }
    }.flowOn(ioDispatcher)

    /** Albums derived from [tracks], grouped by MediaStore `ALBUM_ID`. */
    fun albums(): Flow<List<Album>> = tracks().map(::deriveAlbums).distinctUntilChanged()

    /** Artists derived from [tracks], grouped by each split artist name (synthetic id), see [splitArtists]. */
    fun artists(): Flow<List<Artist>> = tracks().map(::deriveArtists).distinctUntilChanged()

    /** Genres derived from [tracks] (normalized once in `toTrack`), "No genre" last, see [deriveGenres]. */
    fun genres(): Flow<List<Genre>> = tracks().map(::deriveGenres).distinctUntilChanged()

    /** Folders that directly hold songs, derived from the filtered [tracks], see [deriveFolders]. */
    fun folders(): Flow<List<Folder>> = tracks().map(::deriveFolders).distinctUntilChanged()

    /**
     * Tracks in a single album, filtered and sorted per [tracksOfAlbum].
     * For use in Album detail screens.
     */
    fun tracksForAlbum(albumId: Long): Flow<List<Track>> =
        tracks().map { tracksOfAlbum(it, albumId) }.distinctUntilChanged()

    /**
     * Tracks by a single artist, filtered and sorted per [tracksOfArtist].
     * For use in Artist detail screens.
     */
    fun tracksForArtist(artistId: Long): Flow<List<Track>> =
        tracks().map { tracksOfArtist(it, artistId) }.distinctUntilChanged()

    /** Tracks of one genre, sorted per [tracksOfGenre]. For use in Genre detail screens. */
    fun tracksForGenre(genreId: Long): Flow<List<Track>> =
        tracks().map { tracksOfGenre(it, genreId) }.distinctUntilChanged()

    /** Songs directly in one folder, sorted per [tracksOfFolder]. For use in Folder detail screens. */
    fun tracksForFolder(folderId: Long): Flow<List<Track>> =
        tracks().map { tracksOfFolder(it, folderId) }.distinctUntilChanged()

    private fun queryTracks(resolver: ContentResolver): List<Track> {
        val tracks = mutableListOf<Track>()
        // API 26-29 have no GENRE column: one shared Genres-table scan inside this same query, never per screen.
        val legacyGenres = if (Build.VERSION.SDK_INT in MIN_LEGACY_GENRE_SDK until Build.VERSION_CODES.R) legacyGenreMap(resolver) else emptyMap()
        resolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            trackProjection(Build.VERSION.SDK_INT),
            MUSIC_ONLY_SELECTION,
            null,
            DEFAULT_SORT_ORDER,
        )?.use { cursor ->
            val columns = TrackColumns(cursor, Build.VERSION.SDK_INT)
            while (cursor.moveToNext()) {
                tracks += cursor.toTrack(columns, legacyGenres)
            }
        }
        return tracks
    }
}

/** minSdk: the legacy Genres-table scan only exists for 26-29 (also keeps the plain-JVM SDK 0 from scanning). */
private const val MIN_LEGACY_GENRE_SDK = 26

// Only actual music files — filters out ringtones/notifications/alarms/podcasts
// that MediaStore also surfaces through the same table.
private const val MUSIC_ONLY_SELECTION = "${MediaStore.Audio.Media.IS_MUSIC} != 0"

private const val DEFAULT_SORT_ORDER = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

private val BASE_PROJECTION = arrayOf(
    MediaStore.Audio.Media._ID,
    MediaStore.Audio.Media.TITLE,
    MediaStore.Audio.Media.ARTIST,
    MediaStore.Audio.Media.ARTIST_ID,
    MediaStore.Audio.Media.ALBUM,
    MediaStore.Audio.Media.ALBUM_ID,
    MediaStore.Audio.Media.DURATION,
    MediaStore.Audio.Media.TRACK,
    MediaStore.Audio.Media.DATE_ADDED,
    MediaStore.Audio.Media.YEAR,
)

private val ALBUM_ART_BASE_URI: Uri = Uri.parse("content://media/external/audio/albumart")

internal const val UNKNOWN_TAG = "Unknown"

/** API 29 added `RELATIVE_PATH`; before it the folder has to come from the absolute `DATA` path. */
private fun usesRelativePath(sdkInt: Int): Boolean = sdkInt >= Build.VERSION_CODES.Q

/** The columns to query at [sdkInt]: [BASE_PROJECTION], the file identity columns, and what that level adds. */
@Suppress("DEPRECATION") // DATA is deprecated from API 29 but is the folder source on 26-28 and the export path everywhere.
internal fun trackProjection(sdkInt: Int): Array<String> {
    // DISPLAY_NAME (the file name) and DATA (the absolute path export writes) are asked for on every level, in
    // the same ONE query. DATA is also the folder source on 26-28, so it is listed once, never twice.
    val columns = BASE_PROJECTION + MediaStore.Audio.Media.DISPLAY_NAME + MediaStore.Audio.Media.DATA
    val withFolder = if (usesRelativePath(sdkInt)) columns + MediaStore.Audio.Media.RELATIVE_PATH else columns
    // GENRE exists on API 30+ only; below that the genre comes from the Genres table (see legacyGenreMap).
    return if (hasGenreColumn(sdkInt)) withFolder + MediaStore.Audio.Media.GENRE else withFolder
}

private fun hasGenreColumn(sdkInt: Int): Boolean = sdkInt >= Build.VERSION_CODES.R

/**
 * [trackProjection] column indices, resolved once per query rather than once per row. [sdkInt] picks which
 * folder column is resolved (and later read), passed in so the JVM tests can cover both branches.
 */
internal class TrackColumns(cursor: Cursor, sdkInt: Int) {
    val id = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
    val title = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
    val artist = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
    val artistId = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
    val album = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
    val albumId = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
    val duration = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
    val track = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
    val dateAdded = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
    val year = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
    /** Index of the raw GENRE column, or -1 below API 30 (where the legacy map supplies the genre). */
    val genre = if (hasGenreColumn(sdkInt)) cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.GENRE) else -1
    /** MediaStore `DISPLAY_NAME`: the file name, on every API level (i55-a). */
    val displayName = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
    /** MediaStore `DATA`: the absolute path, on every API level; the folder source below API 29 (i55-a). */
    @Suppress("DEPRECATION")
    val data = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
    val folderFromRelativePath = usesRelativePath(sdkInt)
    val folder = if (folderFromRelativePath) cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH) else data
}

/** Maps the cursor's current row to a [Track]. Internal (not private) so tests can call it directly. */
internal fun Cursor.toTrack(columns: TrackColumns, legacyGenres: Map<Long, String> = emptyMap()): Track {
    val id = getLong(columns.id)
    val albumId = getLong(columns.albumId)
    return Track(
        id = id,
        title = getString(columns.title) ?: UNKNOWN_TAG,
        artist = getString(columns.artist) ?: UNKNOWN_TAG,
        artistId = getLong(columns.artistId),
        album = getString(columns.album) ?: UNKNOWN_TAG,
        albumId = albumId,
        durationMs = getLong(columns.duration),
        trackNumber = trackNumberFrom(getInt(columns.track)),
        dateAddedSeconds = getLong(columns.dateAdded),
        contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
        albumArtUri = albumArtUriFor(albumId),
        year = yearOrNull(getInt(columns.year)),
        folder = getString(columns.folder).let { raw ->
            if (columns.folderFromRelativePath) folderFromRelativePath(raw) else folderFromDataPath(raw)
        },
        genre = normalizeGenre(if (columns.genre >= 0) getString(columns.genre) else legacyGenres[id]),
        fileName = getString(columns.displayName).orEmpty(),
        dataPath = getString(columns.data).orEmpty(),
    )
}

/**
 * MediaStore's `TRACK` column packs disc number and track number together as
 * `disc * 1000 + track` (when a disc number is tagged at all). Strip the
 * disc prefix back out; anything non-positive means "not set".
 */
internal fun trackNumberFrom(rawTrack: Int): Int? {
    if (rawTrack <= 0) return null
    val number = rawTrack % 1000
    return number.takeIf { it > 0 }
}

internal fun albumArtUriFor(albumId: Long): Uri = ContentUris.withAppendedId(ALBUM_ART_BASE_URI, albumId)

/**
 * Orders an album's tracks by how well they stand in for the album: lowest
 * track number first (untagged track numbers last), then title
 * (case-insensitive, like the derived lists' own sorts), then id so the pick
 * is fully deterministic. The minimum under this order is the album's
 * "representative" track, whose content URI the art tiles load from.
 */
internal val REPRESENTATIVE_TRACK_ORDER: Comparator<Track> =
    compareBy<Track, Int?>(nullsLast()) { it.trackNumber }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        .thenBy { it.id }

/**
 * Groups [tracks] into one [Album] per distinct `ALBUM_ID`, sorted by title.
 *
 * Also fills the derived fields: representative track ([REPRESENTATIVE_TRACK_ORDER]),
 * total duration, and year (most common non-null year among the tracks, ties
 * to the earliest, null if none). Always passes the real track URI explicitly
 * rather than relying on the constructor default.
 */
internal fun deriveAlbums(tracks: List<Track>): List<Album> =
    tracks.groupBy { it.albumId }
        .map { (albumId, tracksInAlbum) ->
            val first = tracksInAlbum.first()
            var representative = first
            var durationMs = 0L
            var yearCounts: HashMap<Int, Int>? = null
            for (track in tracksInAlbum) {
                durationMs += track.durationMs
                if (REPRESENTATIVE_TRACK_ORDER.compare(track, representative) < 0) representative = track
                track.year?.let { year ->
                    val counts = yearCounts ?: HashMap<Int, Int>().also { yearCounts = it }
                    counts[year] = (counts[year] ?: 0) + 1
                }
            }
            Album(
                id = albumId,
                title = first.album,
                artist = first.artist,
                artistId = first.artistId,
                trackCount = tracksInAlbum.size,
                albumArtUri = first.albumArtUri,
                representativeTrackId = representative.id,
                representativeTrackUri = representative.contentUri,
                durationMs = durationMs,
                year = yearCounts?.let(::mostCommonEarliestYear),
            )
        }
        .sortedBy { it.title.lowercase() }

/** Most frequent year in [counts] (year -> occurrences); ties resolve to the earliest year. */
private fun mostCommonEarliestYear(counts: Map<Int, Int>): Int? =
    counts.entries.minWithOrNull(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })?.key

/**
 * Groups [tracks] into one [Artist] per distinct split artist name (3c-14), sorted by name.
 * A collaboration track ("A & B") counts for, and is listed under, every artist it credits;
 * identity is `syntheticArtistId(name)`, never MediaStore's `ARTIST_ID`. The name shown is
 * the first spelling encountered.
 *
 * Also fills the derived fields: total duration, and the representative track,
 * which is that of the artist's first album by title (case-insensitive; ties
 * by album id). Always passes the real track URI explicitly rather than
 * relying on the constructor default.
 */
internal fun deriveArtists(tracks: List<Track>): List<Artist> {
    val builders = LinkedHashMap<Long, ArtistBuilder>()
    for (track in tracks) {
        for (name in track.artists) {
            builders.getOrPut(syntheticArtistId(name)) { ArtistBuilder(name) }.add(track)
        }
    }
    return builders.map { (artistId, builder) -> builder.build(artistId) }.sortedBy { it.name.lowercase() }
}

/** Accumulates one artist's tracks for [deriveArtists]. */
private class ArtistBuilder(val name: String) {
    private var trackCount = 0
    private var durationMs = 0L

    // Per album: its title as first seen (matches deriveAlbums) and its representative track so far.
    private val albums = HashMap<Long, AlbumPick>()

    fun add(track: Track) {
        trackCount++
        durationMs += track.durationMs
        val pick = albums[track.albumId]
        if (pick == null) {
            albums[track.albumId] = AlbumPick(track.albumId, track.album.lowercase(), track)
        } else if (REPRESENTATIVE_TRACK_ORDER.compare(track, pick.representative) < 0) {
            pick.representative = track
        }
    }

    fun build(artistId: Long): Artist {
        val firstAlbum = albums.values.minWith(compareBy<AlbumPick> { it.lowercaseTitle }.thenBy { it.albumId })
        return Artist(
            id = artistId,
            name = name,
            trackCount = trackCount,
            albumCount = albums.size,
            representativeTrackId = firstAlbum.representative.id,
            representativeTrackUri = firstAlbum.representative.contentUri,
            durationMs = durationMs,
        )
    }
}

/** Scratch state for [deriveArtists]: one album's sort key and its best representative track so far. */
private class AlbumPick(val albumId: Long, val lowercaseTitle: String, var representative: Track)

/**
 * Converts zero or negative year values (from MediaStore) to null.
 * A value of 0 or less indicates the year tag was not set or is invalid.
 */
internal fun yearOrNull(raw: Int): Int? = raw.takeIf { it > 0 }

/**
 * Filters [tracks] to those in the album [albumId], sorted by track number
 * (nulls last) then title (case-insensitive) then id. The sort order matches
 * [REPRESENTATIVE_TRACK_ORDER] so the album's representative track is always first.
 */
internal fun tracksOfAlbum(tracks: List<Track>, albumId: Long): List<Track> =
    tracks.filter { it.albumId == albumId }.sortedWith(REPRESENTATIVE_TRACK_ORDER)

/**
 * Filters [tracks] to those crediting the artist [artistId] (a `syntheticArtistId`; collaboration
 * tracks are included for each participant), grouped by album and sorted:
 * by album title (case-insensitive), then album id, then within each album by track
 * number (nulls last), title (case-insensitive), and id.
 */
internal fun tracksOfArtist(tracks: List<Track>, artistId: Long): List<Track> =
    tracks.filter { track -> track.artists.any { syntheticArtistId(it) == artistId } }.sortedWith(ARTIST_TRACK_ORDER)

/** An artist's tracks grouped by album (title, then id), each album in [REPRESENTATIVE_TRACK_ORDER]. */
internal val ARTIST_TRACK_ORDER: Comparator<Track> =
    compareBy<Track, String>(String.CASE_INSENSITIVE_ORDER) { it.album }
        .thenBy { it.albumId }
        .then(REPRESENTATIVE_TRACK_ORDER)
