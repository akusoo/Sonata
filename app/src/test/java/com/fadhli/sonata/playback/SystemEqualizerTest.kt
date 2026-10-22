package com.fadhli.sonata.playback

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.media.audiofx.AudioEffect
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Covers the system equalizer hand-off (i16): the panel intent's action and extras, and the
 * availability check against what the package manager resolves. Robolectric, so the real
 * `Intent`/`AudioEffect` constants are used rather than copies of their strings.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SystemEqualizerTest {

    private val packageManager = RuntimeEnvironment.getApplication().packageManager

    @Test
    fun `panel intent uses the display audio effect control panel action`() {
        val intent = SystemEqualizer.openPanelIntent(audioSessionId = 321, packageName = SONATA_PACKAGE)

        assertThat(intent.action).isEqualTo(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
    }

    @Test
    fun `panel intent carries the audio session id`() {
        val intent = SystemEqualizer.openPanelIntent(audioSessionId = 321, packageName = SONATA_PACKAGE)

        assertThat(intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)).isEqualTo(321)
    }

    @Test
    fun `panel intent carries the app package name`() {
        val intent = SystemEqualizer.openPanelIntent(audioSessionId = 321, packageName = SONATA_PACKAGE)

        assertThat(intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME)).isEqualTo(SONATA_PACKAGE)
    }

    @Test
    fun `panel intent declares music as the content type`() {
        val intent = SystemEqualizer.openPanelIntent(audioSessionId = 321, packageName = SONATA_PACKAGE)

        assertThat(intent.getIntExtra(AudioEffect.EXTRA_CONTENT_TYPE, -1))
            .isEqualTo(AudioEffect.CONTENT_TYPE_MUSIC)
    }

    @Test
    fun `not available when no activity handles the panel intent`() {
        assertThat(SystemEqualizer.isAvailable(packageManager)).isFalse()
    }

    @Test
    fun `available when an activity handles the panel intent`() {
        // Simulates an OEM equalizer app registering for the panel action.
        val oemPanel = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = OEM_PACKAGE
                name = "$OEM_PACKAGE.EqualizerActivity"
                applicationInfo = ApplicationInfo().apply { packageName = OEM_PACKAGE }
                exported = true
            }
        }
        shadowOf(packageManager).addResolveInfoForIntent(
            Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL),
            oemPanel,
        )

        assertThat(SystemEqualizer.isAvailable(packageManager)).isTrue()
    }

    private companion object {
        const val SONATA_PACKAGE = "com.fadhli.sonata"
        const val OEM_PACKAGE = "com.example.oem.equalizer"
    }
}
