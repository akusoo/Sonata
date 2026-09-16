package com.fadhli.sonata

import android.app.Application
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.playback.PlaybackController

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
 */
class SonataApplication : Application() {

    val mediaLibraryRepository: MediaLibraryRepository by lazy {
        MediaLibraryRepository(applicationContext)
    }

    val playbackController: PlaybackController by lazy {
        PlaybackController(applicationContext)
    }

    override fun onCreate() {
        super.onCreate()
        playbackController.connect()
    }
}
