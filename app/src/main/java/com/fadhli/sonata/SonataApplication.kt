package com.fadhli.sonata

import android.app.Application
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.os.Environment
import androidx.core.content.ContextCompat
import coil3.ImageLoader
import coil3.SingletonImageLoader
import androidx.core.content.pm.PackageInfoCompat
import androidx.room.withTransaction
import android.os.Build
import com.fadhli.sonata.data.crash.CrashEnvironment
import com.fadhli.sonata.data.crash.CrashHandler
import com.fadhli.sonata.data.crash.CrashReportStore
import com.fadhli.sonata.data.db.SonataDatabase
import java.io.File
import java.time.ZonedDateTime
import com.fadhli.sonata.data.backup.BackupRepository
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.LibraryRescanner
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.library.TrackDetailsReader
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.m3u.M3uExporter
import com.fadhli.sonata.data.m3u.M3uImporter
import com.fadhli.sonata.data.online.AndroidOnlineNetworkMonitor
import com.fadhli.sonata.data.online.OnlineHttpClient
import com.fadhli.sonata.data.online.EmbeddedArtProbe
import com.fadhli.sonata.data.online.HttpOnlineArtApi
import com.fadhli.sonata.data.online.LocalAlbumForMatch
import com.fadhli.sonata.data.online.MusicBrainzRateLimiter
import com.fadhli.sonata.data.online.OnlineArtQueue
import com.fadhli.sonata.data.online.OnlineArtRepository
import com.fadhli.sonata.data.online.OnlineGenreOverlay
import com.fadhli.sonata.data.library.deriveAlbums
import com.fadhli.sonata.data.online.OnlineQueueAlbum
import com.fadhli.sonata.data.online.OnlineSourcesCoordinator
import com.fadhli.sonata.data.online.OnlineSweepAlbum
import com.fadhli.sonata.ui.detail.OnlineCovers
import com.fadhli.sonata.data.online.buildOnlineTrackIndex
import com.fadhli.sonata.data.online.onlineAlbumKey
import com.fadhli.sonata.data.online.onlineUserAgent
import com.fadhli.sonata.data.remote.HttpSubsonicApi
import com.fadhli.sonata.data.remote.KeystoreSecretCipher
import com.fadhli.sonata.data.remote.RemoteLibrarySync
import com.fadhli.sonata.data.remote.RemoteSettingsRepository
import com.fadhli.sonata.data.remote.RemoteTrackRepository
import com.fadhli.sonata.data.onthisday.OnThisDayRepository
import com.fadhli.sonata.data.playcount.PlayCountRepository
import com.fadhli.sonata.data.playlist.PlaylistRepository
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.fadhli.sonata.data.rating.RatingRepository
import com.fadhli.sonata.data.smartshuffle.SmartShuffleSignalsSource
import com.fadhli.sonata.data.stats.StatsRepository
import android.media.AudioManager
import com.fadhli.sonata.playback.AudioSessionProvider
import com.fadhli.sonata.playback.PlaybackController
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import com.fadhli.sonata.ui.library.LibraryRescanCoordinator
import com.fadhli.sonata.ui.settings.BackupActions
import com.fadhli.sonata.ui.settings.BackupRepositoryActions
import com.fadhli.sonata.ui.settings.PackageVersionProvider
import com.fadhli.sonata.ui.permission.libraryAudioPermission
import com.fadhli.sonata.ui.common.AlbumArtFetcher
import com.fadhli.sonata.ui.common.AlbumArtKeyer
import com.fadhli.sonata.ui.common.OnlineArtTiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Application entry point and a minimal manual service locator — per
 * `docs/CONVENTIONS.md`, no DI framework until manual wiring here genuinely
 * gets painful.
 *
 * Hosts the two process-scoped singletons screens need:
 *  - [mediaLibraryRepository]: cheap to construct, but sharing one instance
 *    means every screen's [MediaLibraryRepository.tracks] collector reads
 *    from (and re-queries via) the same `ContentObserver` registration
 *    lifecycle rather than each screen standing up its own.
 *  - [playbackController]: must be a singleton — it owns the single
 *    `MediaController` binding to `PlaybackService`, per
 *    `docs/ARCHITECTURE.md`'s "UI never talks to ExoPlayer directly"
 *    boundary. Connects once here at process start ([onCreate]); Android
 *    doesn't reliably call `Application.onTerminate()` outside a test
 *    harness, so this deliberately doesn't try to [PlaybackController.release]
 *    — the binding is meant to outlive individual Activities and live with
 *    the process.
 *  - [database]: the Room database for user-generated data (playlists,
 *    playlist membership/ordering, favorites) — one connection for the
 *    process, per Room's own guidance.
 *  - [playlistRepository]: joins [database]'s playlist membership/ordering
 *    rows with [mediaLibraryRepository]'s live track list — see
 *    `data/playlist/PlaylistRepository`'s kdoc.
 *  - [favoriteRepository]: joins [database]'s favorited-track IDs with
 *    [mediaLibraryRepository]'s live track list — see
 *    `data/favorites/FavoriteRepository`'s kdoc.
 *  - [preferencesRepository]: library sort/filter choices and the
 *    last-played queue/position/shuffle/repeat state, via Jetpack
 *    DataStore — see `data/prefs/PreferencesRepository`'s kdoc.
 *    [playbackController] depends on it (for persisting/restoring
 *    last-played state), so it's constructed first.
 */
class SonataApplication : Application() {

    /** The one stored crash report (i97-a); read and cleared by the crash dialog (i97-b). */
    val crashReportStore: CrashReportStore by lazy { CrashReportStore(File(noBackupFilesDir, "crash")) }

    val mediaLibraryRepository: MediaLibraryRepository by lazy {
        MediaLibraryRepository(
            applicationContext,
            libraryFilter = preferencesRepository.libraryFilter,
            onlineGenres = onlineGenreOverlay,
        )
    }

    /**
     * The online genre overlay (i117-a): the "Online sources" switch and the cached genres. While the switch is OFF this
     * is just that one flag, the database is not read, and the overlay is [OnlineGenreOverlay.OFF].
     */
    private val onlineGenreOverlay: Flow<OnlineGenreOverlay> by lazy {
        preferencesRepository.onlineSourcesEnabled
            .distinctUntilChanged()
            .flatMapLatest { enabled ->
                if (!enabled) {
                    flowOf(OnlineGenreOverlay.OFF)
                } else {
                    database.onlineGenreDao().all().map { rows ->
                        OnlineGenreOverlay(true, rows.mapNotNull { row -> row.genre?.let { row.key to it } }.toMap())
                    }
                }
            }
            .flowOn(Dispatchers.Default)
    }

    /** Manual library rescan (i14): asks the system scanner to index the public Music folder. */
    val libraryRescanner: LibraryRescanner by lazy {
        LibraryRescanner(
            musicDir = { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC) },
            scan = { paths, onScanned ->
                MediaScannerConnection.scanFile(applicationContext, paths, null) { path, _ -> onScanned(path) }
            },
        )
    }

    /**
     * The one manual-rescan path (i14), shared by Library and Settings (i15-a): one in-flight guard, so a scan
     * started from either screen is not duplicated by the other, and it outlives both screens (application scope).
     */
    val libraryRescanCoordinator: LibraryRescanCoordinator by lazy {
        LibraryRescanCoordinator(libraryRescanner, applicationScope)
    }

    /** Reads a track's format details on demand, for the track info sheet. */
    val trackDetailsReader: TrackDetailsReader by lazy {
        TrackDetailsReader(applicationContext)
    }

    val preferencesRepository: PreferencesRepository by lazy {
        PreferencesRepository(applicationContext)
    }

    /**
     * The one audio session id for the process (i16): `PlaybackService` plays into it and the UI
     * passes it to the system equalizer. Same process, so no IPC.
     */
    val audioSessionProvider: AudioSessionProvider by lazy {
        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        AudioSessionProvider { audioManager.generateAudioSessionId() }
    }

    val playbackController: PlaybackController by lazy {
        PlaybackController(
            applicationContext,
            preferencesRepository,
            smartShuffleSignals = { smartShuffleSignalsSource.signals.value },
            smartShuffleSimilarity = { smartShuffleSimilarityState.value },
        )
    }

    val database: SonataDatabase by lazy {
        SonataDatabase.build(applicationContext)
    }

    val playlistRepository: PlaylistRepository by lazy {
        PlaylistRepository(database.playlistDao(), mediaLibraryRepository)
    }

    /**
     * Backup export and restore (i99). Library metadata comes from the UNFILTERED library, so a backup keeps
     * favorites and history for songs a hidden folder or the minimum length currently hides.
     */
    val backupRepository: BackupRepository by lazy {
        BackupRepository(
            database = database,
            libraryTracks = { mediaLibraryRepository.allTracks() },
            preferences = preferencesRepository,
        )
    }

    /** The Settings backup rows' actions (i99): the repository with this app's version code. */
    val backupActions: BackupActions by lazy {
        BackupRepositoryActions(
            repository = backupRepository,
            appVersionCode = PackageVersionProvider(this).appVersion().versionCode.toInt(),
        )
    }

    /** M3U playlist import/export (i55-a); the UI that uses them is i55-b. */
    val m3uImporter: M3uImporter by lazy { M3uImporter(playlistRepository, mediaLibraryRepository) }

    val m3uExporter: M3uExporter by lazy { M3uExporter(playlistRepository) }

    val playCountRepository: PlayCountRepository by lazy {
        PlayCountRepository(database.playCountDao(), mediaLibraryRepository)
    }

    val listenRepository: ListenRepository by lazy {
        ListenRepository(database.listenDao())
    }

    val statsRepository: StatsRepository by lazy {
        StatsRepository(listenRepository, mediaLibraryRepository)
    }

    /** "On this day" (i57): tracks listened to around today's date in earlier years; real history only. */
    val onThisDayRepository: OnThisDayRepository by lazy {
        OnThisDayRepository(listenRepository, mediaLibraryRepository)
    }

    val favoriteRepository: FavoriteRepository by lazy {
        FavoriteRepository(database.favoriteDao(), mediaLibraryRepository)
    }

    /** 1 to 5 star track ratings (i66-a), keyed by MediaStore track ID; separate from favorites. */
    val ratingRepository: RatingRepository by lazy { RatingRepository(database.ratingDao()) }

    /** The one MusicBrainz limiter for the process (one request per second); i117-a shares it. */
    val musicBrainzRateLimiter: MusicBrainzRateLimiter by lazy { MusicBrainzRateLimiter() }

    /** Online sources (i116-a): match + download + cache. Built only when the switch is first ON. */
    val onlineArtRepository: OnlineArtRepository by lazy {
        OnlineArtRepository(
            dao = database.onlineAlbumArtDao(),
            api = HttpOnlineArtApi(
                userAgent = onlineUserAgent(PackageVersionProvider(this).appVersion().versionName),
                limiter = musicBrainzRateLimiter,
                allowed = onlineSourcesCoordinator::requestsAllowed,
            ),
            artDir = File(cacheDir, "online-art"),
            onCleared = { onlineArtQueue.onCleared() },
            genreDao = database.onlineGenreDao(),
        )
    }

    /** Whether an album's files carry their own art (the queue's sweep and the album detail's cover actions). */
    val embeddedArtProbe: EmbeddedArtProbe by lazy { EmbeddedArtProbe(applicationContext) }

    /**
     * The album detail's cover actions (i116-c). Only the switch is read until it is ON: the repository, the gate and
     * the probe are reached through these lambdas, and only when the screen offers an action.
     */
    val onlineCovers: OnlineCovers by lazy {
        OnlineCovers(
            switchOn = preferencesRepository.onlineSourcesEnabled,
            repository = { onlineArtRepository },
            gateOpen = { onlineSourcesCoordinator.requestsAllowed() },
            hasEmbeddedArt = { uri -> embeddedArtProbe.hasEmbeddedArt(uri) },
        )
    }

    /** The background queue for Online sources; started by [onlineSourcesCoordinator] only while the switch is ON. */
    val onlineArtQueue: OnlineArtQueue by lazy {
        val probe = embeddedArtProbe
        OnlineArtQueue(
            backend = onlineArtRepository,
            gate = onlineSourcesCoordinator::requestsAllowed,
            sweepSource = {
                if (!mediaPermissionGranted.value) {
                    emptyList()
                } else {
                    val tracks = mediaLibraryRepository.tracks().first()
                    // Albums with at least one track with no genre (after any online fill): the genre lookups' candidates.
                    val albumsWithEmptyGenre = tracks.filter { it.genre == null }.mapTo(HashSet()) { it.albumId }
                    deriveAlbums(tracks).mapNotNull { album ->
                        val key = onlineAlbumKey(album.title, album.artist) ?: return@mapNotNull null
                        OnlineSweepAlbum(
                            album = OnlineQueueAlbum(key, LocalAlbumForMatch(album.title, album.artist, album.trackCount)),
                            hasEmptyGenre = album.id in albumsWithEmptyGenre,
                            hasEmbeddedArt = { probe.hasEmbeddedArt(album.representativeTrackUri) },
                        )
                    }
                }
            },
            scope = applicationScope,
            dispatcher = Dispatchers.Default,
        )
    }

    /**
     * Watches the "Online sources" switch (i116-a). While it is OFF, the default, this only reads that one flag: no
     * network monitor, no queue, no database, no request.
     */
    val onlineSourcesCoordinator: OnlineSourcesCoordinator by lazy {
        OnlineSourcesCoordinator(
            enabled = preferencesRepository.onlineSourcesEnabled,
            wifiOnly = preferencesRepository.onlineWifiOnly,
            network = { AndroidOnlineNetworkMonitor(applicationContext) },
            worker = { onlineArtQueue },
            scope = applicationScope,
        )
    }

    /** The remote library credential store (i135-a): DataStore plus a Keystore-backed cipher for the password. */
    val remoteSettings: RemoteSettingsRepository by lazy {
        RemoteSettingsRepository(preferencesRepository, KeystoreSecretCipher())
    }

    /** The remote catalog (i135-a): `remote_track` rows with stable negative ids; one page is one transaction. */
    val remoteTrackRepository: RemoteTrackRepository by lazy {
        RemoteTrackRepository(database.remoteTrackDao(), inTransaction = { block -> database.withTransaction { block() } })
    }

    /**
     * Remote library sync and reachability (i135-a). Switch OFF (default): [RemoteLibrarySync.start] only reads that one
     * flag, no request, no network callback. Uses its OWN network monitor, not the Online sources one.
     */
    val remoteLibrarySync: RemoteLibrarySync by lazy {
        RemoteLibrarySync(
            settings = remoteSettings,
            api = HttpSubsonicApi(OnlineHttpClient(onlineUserAgent(PackageVersionProvider(this).appVersion().versionName))),
            catalog = remoteTrackRepository,
            network = AndroidOnlineNetworkMonitor(applicationContext),
            scope = applicationScope,
        )
    }

    /**
     * What album tiles read to show online art (i116-b). Built eagerly but cheap: while the switch is off it only
     * collects that one flag; the library, the database and the repository are touched only after it turns on.
     */
    val onlineArtTiles: OnlineArtTiles by lazy {
        OnlineArtTiles(
            scope = applicationScope,
            switchOn = preferencesRepository.onlineSourcesEnabled,
            albumIndex = {
                mediaPermissionGranted.flatMapLatest { granted ->
                    if (granted) mediaLibraryRepository.tracks().map(::buildOnlineTrackIndex).flowOn(Dispatchers.Default) else flowOf(emptyMap())
                }
            },
            found = { onlineArtRepository.foundArt() },
            epoch = { onlineArtRepository.cacheEpoch },
        )
    }

    private val _mediaPermissionGranted by lazy {
        MutableStateFlow(
            ContextCompat.checkSelfPermission(applicationContext, libraryAudioPermission()) == PackageManager.PERMISSION_GRANTED,
        )
    }

    /**
     * Whether the media permission is held right now. Seeded from `checkSelfPermission`, then kept current by
     * [onMediaPermissionChecked], which `MainActivity` calls with every fresh check (the dialog result and each
     * resume). Anything that collects [MediaLibraryRepository.allTracks] outside a permission-gated screen waits on it.
     */
    val mediaPermissionGranted: StateFlow<Boolean> get() = _mediaPermissionGranted

    /** Called by `MainActivity` with the result of every media-permission check. */
    fun onMediaPermissionChecked(granted: Boolean) {
        _mediaPermissionGranted.value = granted
    }

    /**
     * Smart shuffle's history snapshot (i67-a). Collects from the moment it is constructed, in [applicationScope]; it subscribes to the
     * library only while [mediaPermissionGranted] is true. [onCreate] constructs it off the main thread so the snapshot
     * is usually loaded before the first pick.
     */
    val smartShuffleSignalsSource: SmartShuffleSignalsSource by lazy {
        SmartShuffleSignalsSource(
            ratingRepository = ratingRepository,
            favoriteRepository = favoriteRepository,
            playCountRepository = playCountRepository,
            listenRepository = listenRepository,
            allTracks = mediaLibraryRepository.allTracks(),
            mediaPermissionGranted = mediaPermissionGranted,
            scope = applicationScope,
        )
    }

    /**
     * Smart shuffle's "how similar" level (i67-b) as a value the playback controller reads at each pick. Collected
     * eagerly in [applicationScope] (DataStore reads happen off the main thread); BALANCED, the default, until the
     * first read lands, so nothing on the cold-start path waits for it.
     */
    val smartShuffleSimilarityState: StateFlow<SmartShuffleSimilarity> by lazy {
        preferencesRepository.smartShuffleSimilarity
            .stateIn(applicationScope, SharingStarted.Eagerly, SmartShuffleSimilarity.BALANCED)
    }

    /** Process-wide scope for work that must outlive any screen or the playback service (e.g. listen writes). */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Best-effort background warm-up. A failure here is not fatal (the lazy retries on its next real access, and a
     * real error then surfaces where it is used), and it must never reach the uncaught handler: under Robolectric the
     * Application is torn down while this still runs, and the leaked error would fail whichever test starts next.
     */
    private fun launchWarmUp(block: suspend () -> Unit) {
        applicationScope.launch {
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Intentionally ignored, see above.
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        // First, before anything else is built, so a crash during the rest of startup is captured too.
        CrashHandler.install(crashReportStore, ::crashEnvironment, ZonedDateTime::now)
        playbackController.connect()
        // The one place a deliberate track tap becomes a play count (see PlaybackController.playQueue).
        playbackController.onUserPick = { track ->
            applicationScope.launch { playCountRepository.recordTap(track.id) }
        }

        // Starts the smart-shuffle signals collection without making cold start wait for it: the lazy builds the
        // repositories (and so the database object) on a background thread; nothing here or later blocks on it.
        launchWarmUp { smartShuffleSignalsSource }
        // Same for the "how similar" preference: the lazy starts its collection, off the main thread.
        launchWarmUp { smartShuffleSimilarityState }

        // Online sources (i116-a): one collector on the switch, off the main thread. Switch OFF (default) = nothing else runs.
        launchWarmUp { onlineSourcesCoordinator.start() }
        // Remote library (i135-a): reads one flag; switch OFF (default) = no request. First sync 10 s later if ON.
        launchWarmUp { remoteLibrarySync.start() }
        // Online art tiles (i116-b): the same single switch collector; nothing else until the switch is on.
        launchWarmUp { onlineArtTiles }

        // Registers AlbumArtFetcher/AlbumArtKeyer on the singleton ImageLoader
        // that coil-compose's AsyncImage uses by default (see ui/common/AlbumArt.kt).
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components {
                    add(AlbumArtFetcher.Factory(onlineQueue = { onlineArtQueue }))
                    add(AlbumArtKeyer())
                }
                .build()
        }
    }

    /** Read at crash time only; no heavy objects involved. */
    private fun crashEnvironment(): CrashEnvironment {
        val info = packageManager.getPackageInfo(packageName, 0)
        return CrashEnvironment(
            versionName = info.versionName ?: "unknown",
            versionCode = PackageInfoCompat.getLongVersionCode(info),
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            androidRelease = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            databaseVersion = SonataDatabase.VERSION,
        )
    }
}
