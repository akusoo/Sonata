package com.fadhli.sonata.playback

import android.media.AudioDeviceInfo
import android.os.Build

/**
 * Whether Sonata should resume the queue because a headset output just appeared.
 * True only on a real none -> at least-one transition, with the preference on, a
 * non-empty queue, nothing already playing, and no other app playing.
 */
fun shouldAutoPlay(
    enabled: Boolean,
    headsetWasConnected: Boolean,
    headsetIsConnected: Boolean,
    queueSize: Int,
    isPlaying: Boolean,
    otherAppPlaying: Boolean,
): Boolean =
    enabled &&
        !headsetWasConnected && headsetIsConnected &&
        queueSize > 0 &&
        !isPlaying &&
        !otherAppPlaying

/** Whether an output device of [type] counts as a headset on a device running API [sdkInt]. */
fun isHeadsetOutput(type: Int, sdkInt: Int): Boolean = when (type) {
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    -> true
    // TYPE_BLE_HEADSET only exists from API 31. SCO alone is the call link, so it is not listed.
    AudioDeviceInfo.TYPE_BLE_HEADSET -> sdkInt >= Build.VERSION_CODES.S
    else -> false
}

/**
 * Tracks whether a headset output is connected, from successive output-device lists.
 *
 * The first [update] is the starting state (the callback's initial call lists devices already connected),
 * never a connection. Later updates return true only on the update where no headset was connected and at
 * least one now is; further device entries for the same connection return false.
 */
class HeadsetConnectionTracker(private val sdkInt: Int) {

    private var hasStartingState = false
    private var connected = false

    /** Whether a headset output was connected as of the last [update]. */
    val isConnected: Boolean
        get() = connected

    /** [outputDeviceTypes] are the `AudioDeviceInfo.type` values of the current output devices. */
    fun update(outputDeviceTypes: List<Int>): Boolean {
        val now = outputDeviceTypes.any { isHeadsetOutput(it, sdkInt) }
        val wasConnected = connected
        val isStartingState = !hasStartingState
        hasStartingState = true
        connected = now
        return !isStartingState && !wasConnected && now
    }
}
