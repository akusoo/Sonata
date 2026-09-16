package com.fadhli.sonata

import android.app.Application

/**
 * Application entry point. Kept intentionally minimal for now.
 *
 * As features land, this is where we'll wire up:
 *  - a simple service locator / DI container for the library repository & player controller
 *  - WorkManager init for periodic library re-scans (Phase 2+)
 *
 * See docs/ARCHITECTURE.md for the module layout this is expected to grow into.
 */
class SonataApplication : Application() {
    override fun onCreate() {
        super.onCreate()
    }
}
