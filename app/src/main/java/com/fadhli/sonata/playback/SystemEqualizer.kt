package com.fadhli.sonata.playback

import android.content.Intent
import android.content.pm.PackageManager

/**
 * CONTRACT STUB (i16, tests-first). Only the shape is established so the tests compile; the
 * implementing subagent owns the real behaviour and may change the signatures as long as the
 * tests in `SystemEqualizerTest` still hold.
 *
 * Hands off to the phone's own audio effects panel (OEM / system equalizer). Sonata has no
 * equalizer of its own.
 */
object SystemEqualizer {

    /** Intent that opens the system effects panel for [audioSessionId], on behalf of [packageName]. */
    fun openPanelIntent(audioSessionId: Int, packageName: String): Intent =
        TODO("i16: SystemEqualizer.openPanelIntent not implemented")

    /** True when some activity on this device resolves the effects-panel action. */
    fun isAvailable(packageManager: PackageManager): Boolean =
        TODO("i16: SystemEqualizer.isAvailable not implemented")
}
