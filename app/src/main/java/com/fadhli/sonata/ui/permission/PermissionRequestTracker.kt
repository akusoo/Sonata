package com.fadhli.sonata.ui.permission

import android.content.Context

/**
 * Tracks whether we've ever launched the system permission dialog for the
 * library-read permission. `ActivityCompat.shouldShowRequestPermissionRationale`
 * alone can't distinguish "never asked" from "permanently denied" — both
 * report `false` — so [LibraryPermissionUiState.resolve] needs this
 * persisted separately.
 *
 * An interface (rather than CONVENTIONS.md's usual "no interface for a
 * single impl" default) because [LibraryPermissionViewModel]'s tests need to
 * control [hasRequestedBefore] directly without touching real
 * `SharedPreferences`.
 */
interface PermissionRequestTracker {
    val hasRequestedBefore: Boolean
    fun markRequested()
}

/**
 * [PermissionRequestTracker] backed by a dedicated `SharedPreferences` file
 * — this is a one-shot internal flag, not a user-facing setting, so it
 * doesn't belong in the general DataStore preferences layer that Phase 2
 * ("DataStore-backed preferences") introduces. Revisit if that layer ends up
 * being a more natural home once it exists.
 */
class SharedPrefsPermissionRequestTracker(context: Context) : PermissionRequestTracker {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override val hasRequestedBefore: Boolean
        get() = prefs.getBoolean(KEY_HAS_REQUESTED, false)

    override fun markRequested() {
        prefs.edit().putBoolean(KEY_HAS_REQUESTED, true).apply()
    }

    private companion object {
        const val PREFS_NAME = "sonata_permission_state"
        const val KEY_HAS_REQUESTED = "library_audio_permission_requested"
    }
}
