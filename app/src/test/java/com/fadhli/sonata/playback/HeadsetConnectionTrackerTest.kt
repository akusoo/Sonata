package com.fadhli.sonata.playback

import android.media.AudioDeviceInfo
import android.os.Build
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [HeadsetConnectionTracker] (i51-a): turns successive output-device lists into "a headset
 * connected just now". The real AudioDeviceCallback can't run on the JVM, so the callback's rules
 * live here: the first list is the starting state, and a connection fires at most once.
 */
class HeadsetConnectionTrackerTest {

    @Test
    fun `first update with a headset already connected is the starting state, not a connection`() {
        // Opening the app with earphones in: the callback's initial call reports the device.
        val tracker = HeadsetConnectionTracker(sdkInt = 34)

        assertThat(tracker.update(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_WIRED_HEADSET))).isFalse()
        assertThat(tracker.isConnected).isTrue()
    }

    @Test
    fun `first update with no headset is the starting state and records none connected`() {
        val tracker = HeadsetConnectionTracker(sdkInt = 34)

        assertThat(tracker.update(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))).isFalse()
        assertThat(tracker.isConnected).isFalse()
    }

    @Test
    fun `empty first update then a headset is a connection`() {
        val tracker = HeadsetConnectionTracker(sdkInt = 34)
        tracker.update(emptyList())

        assertThat(tracker.update(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))).isTrue()
        assertThat(tracker.isConnected).isTrue()
    }

    @Test
    fun `a headset added after a none starting state fires exactly once`() {
        val tracker = HeadsetConnectionTracker(sdkInt = 34)
        tracker.update(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))

        assertThat(tracker.update(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_WIRED_HEADSET))).isTrue()
        // The same list again (an unrelated device callback while the headset stays in) is not a second connection.
        assertThat(tracker.update(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_WIRED_HEADSET))).isFalse()
    }

    @Test
    fun `Bluetooth reporting A2DP then BLE within one connection fires only for the first entry`() {
        val tracker = HeadsetConnectionTracker(sdkInt = Build.VERSION_CODES.S)
        tracker.update(emptyList())

        assertThat(tracker.update(listOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))).isTrue()
        assertThat(
            tracker.update(listOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET)),
        ).isFalse()
        assertThat(tracker.isConnected).isTrue()
    }

    @Test
    fun `a second headset added while one is already connected is not a connection`() {
        val tracker = HeadsetConnectionTracker(sdkInt = 34)
        tracker.update(emptyList())
        tracker.update(listOf(AudioDeviceInfo.TYPE_WIRED_HEADSET))

        assertThat(
            tracker.update(listOf(AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)),
        ).isFalse()
    }

    @Test
    fun `a headset disconnecting is not a connection and clears the connected state`() {
        val tracker = HeadsetConnectionTracker(sdkInt = 34)
        tracker.update(emptyList())
        tracker.update(listOf(AudioDeviceInfo.TYPE_WIRED_HEADSET))

        assertThat(tracker.update(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))).isFalse()
        assertThat(tracker.isConnected).isFalse()
    }

    @Test
    fun `reconnecting after a disconnect is a new connection`() {
        val tracker = HeadsetConnectionTracker(sdkInt = 34)
        tracker.update(emptyList())
        tracker.update(listOf(AudioDeviceInfo.TYPE_WIRED_HEADSET))
        tracker.update(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))

        assertThat(tracker.update(listOf(AudioDeviceInfo.TYPE_WIRED_HEADSET))).isTrue()
    }

    @Test
    fun `a headset already present at the starting state does not fire when a second one is added`() {
        val tracker = HeadsetConnectionTracker(sdkInt = 34)
        tracker.update(listOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))

        assertThat(
            tracker.update(listOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_USB_HEADSET)),
        ).isFalse()
    }

    @Test
    fun `non-headset outputs alone never count as a connection`() {
        val tracker = HeadsetConnectionTracker(sdkInt = 34)
        tracker.update(emptyList())

        assertThat(
            tracker.update(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_HDMI)),
        ).isFalse()
        assertThat(tracker.isConnected).isFalse()
    }

    @Test
    fun `BLE headset does not count as a connection below API 31`() {
        val tracker = HeadsetConnectionTracker(sdkInt = Build.VERSION_CODES.R)
        tracker.update(emptyList())

        assertThat(tracker.update(listOf(AudioDeviceInfo.TYPE_BLE_HEADSET))).isFalse()
        assertThat(tracker.isConnected).isFalse()
    }
}
