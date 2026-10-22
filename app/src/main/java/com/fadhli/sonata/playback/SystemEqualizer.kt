package com.fadhli.sonata.playback

import android.content.Intent
import android.content.pm.PackageManager
import android.media.audiofx.AudioEffect

/**
 * Hands off to the phone's own audio effects panel (OEM / system equalizer). Sonata has no
 * equalizer of its own. Needs the `<queries>` intent entry in the manifest for [isAvailable] to
 * see the panel on Android 11+.
 */
object SystemEqualizer {

    /** Intent that opens the system effects panel for [audioSessionId], on behalf of [packageName]. */
    fun openPanelIntent(audioSessionId: Int, packageName: String): Intent =
        Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        }

    /** True when some activity on this device resolves the effects-panel action. */
    fun isAvailable(packageManager: PackageManager): Boolean =
        Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
            .resolveActivity(packageManager) != null
}
