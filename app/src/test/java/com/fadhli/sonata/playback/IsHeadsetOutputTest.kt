package com.fadhli.sonata.playback

import android.media.AudioDeviceInfo
import android.os.Build
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [isHeadsetOutput] (i51-a): which `AudioDeviceInfo` output types count as a headset.
 * Uses the real `AudioDeviceInfo.TYPE_*` and `Build.VERSION_CODES` constants (compile-time
 * values, so no Robolectric is needed).
 */
class IsHeadsetOutputTest {

    @Test
    fun `wired headset is a headset`() {
        assertThat(isHeadsetOutput(AudioDeviceInfo.TYPE_WIRED_HEADSET, sdkInt = 26)).isTrue()
    }

    @Test
    fun `wired headphones are a headset`() {
        assertThat(isHeadsetOutput(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, sdkInt = 26)).isTrue()
    }

    @Test
    fun `USB headset is a headset`() {
        assertThat(isHeadsetOutput(AudioDeviceInfo.TYPE_USB_HEADSET, sdkInt = 26)).isTrue()
    }

    @Test
    fun `Bluetooth A2DP is a headset`() {
        assertThat(isHeadsetOutput(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, sdkInt = 26)).isTrue()
    }

    @Test
    fun `BLE headset is a headset on API 31 and up`() {
        assertThat(isHeadsetOutput(AudioDeviceInfo.TYPE_BLE_HEADSET, sdkInt = Build.VERSION_CODES.S)).isTrue()
        assertThat(isHeadsetOutput(AudioDeviceInfo.TYPE_BLE_HEADSET, sdkInt = 34)).isTrue()
    }

    @Test
    fun `BLE headset is not a headset below API 31`() {
        assertThat(isHeadsetOutput(AudioDeviceInfo.TYPE_BLE_HEADSET, sdkInt = Build.VERSION_CODES.R)).isFalse()
        assertThat(isHeadsetOutput(AudioDeviceInfo.TYPE_BLE_HEADSET, sdkInt = 26)).isFalse()
    }

    @Test
    fun `phone speaker is not a headset`() {
        assertThat(isHeadsetOutput(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, sdkInt = 34)).isFalse()
    }

    @Test
    fun `phone earpiece is not a headset`() {
        assertThat(isHeadsetOutput(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE, sdkInt = 34)).isFalse()
    }

    @Test
    fun `Bluetooth SCO alone is not a headset`() {
        // SCO is the hands-free call link; it is not a music output on its own.
        assertThat(isHeadsetOutput(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, sdkInt = 34)).isFalse()
    }

    @Test
    fun `HDMI is not a headset`() {
        assertThat(isHeadsetOutput(AudioDeviceInfo.TYPE_HDMI, sdkInt = 34)).isFalse()
    }
}
