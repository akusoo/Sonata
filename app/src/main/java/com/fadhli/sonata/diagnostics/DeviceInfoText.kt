package com.fadhli.sonata.diagnostics

import com.fadhli.sonata.playback.ReplayGainMode
import com.fadhli.sonata.playback.SmartShuffleSimilarity

/**
 * The one device-info text format (i98). [formatDeviceBlock] is the shared four-line block; the crash report (i97)
 * reuses it and appends its own lines. The labels are report text, not UI, so they are not string resources.
 */

/** What identifies the app build and the phone. */
data class DeviceInfo(
    val versionName: String,
    val versionCode: Long,
    val databaseVersion: Int,
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val sdkInt: Int,
)

/**
 * The settings the report shows. Counts only, deliberately: no folder paths, no track titles can reach the text.
 * [trackCount] null = the library has not answered yet.
 */
data class SettingsSnapshot(
    val trackCount: Int?,
    val replayGainMode: ReplayGainMode,
    val minDurationSeconds: Int,
    val excludedFolderCount: Int,
    val smartShuffleSimilarity: SmartShuffleSimilarity,
)

/** Reads [DeviceInfo]. Production reads `Build.*` (not in the ViewModel, so JVM tests do not depend on it). */
fun interface DeviceInfoProvider {
    fun deviceInfo(): DeviceInfo
}

/** The four shared lines: app version, database version, phone, Android. */
fun formatDeviceBlock(info: DeviceInfo): String {
    val phone = if (info.model.startsWith(info.manufacturer, ignoreCase = true)) {
        info.model
    } else {
        "${info.manufacturer} ${info.model}"
    }
    return listOf(
        "Sonata ${info.versionName} (${info.versionCode})",
        "Database: v${info.databaseVersion}",
        "HP: $phone",
        "Android: ${info.androidRelease} (API ${info.sdkInt})",
    ).joinToString("\n")
}

/** The device block followed by the five settings lines. */
fun formatDeviceInfoReport(device: DeviceInfo, settings: SettingsSnapshot): String = listOf(
    formatDeviceBlock(device),
    "Lagu terdeteksi: ${settings.trackCount?.toString() ?: "?"}",
    "ReplayGain: ${settings.replayGainMode.name}",
    "Durasi minimum: ${if (settings.minDurationSeconds == 0) "mati" else "${settings.minDurationSeconds} dtk"}",
    "Folder dikecualikan: ${settings.excludedFolderCount}",
    "Smart shuffle: ${settings.smartShuffleSimilarity.name}",
).joinToString("\n")
