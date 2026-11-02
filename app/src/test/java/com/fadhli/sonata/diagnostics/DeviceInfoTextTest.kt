package com.fadhli.sonata.diagnostics

import com.fadhli.sonata.playback.ReplayGainMode
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** The one device-info text format (i98); issue #97's crash report reuses [formatDeviceBlock]. */
class DeviceInfoTextTest {

    private val device = DeviceInfo(
        versionName = "0.2.31",
        versionCode = 131L,
        databaseVersion = 5,
        manufacturer = "samsung",
        model = "SM-A525F",
        androidRelease = "14",
        sdkInt = 34,
    )
    private val settings = SettingsSnapshot(
        trackCount = 1234,
        replayGainMode = ReplayGainMode.TRACK,
        minDurationSeconds = 30,
        excludedFolderCount = 2,
        smartShuffleSimilarity = SmartShuffleSimilarity.BALANCED,
    )

    @Test
    fun deviceBlock_isTheFourLinesInTheAgreedFormat() {
        assertThat(formatDeviceBlock(device)).isEqualTo(
            """
            Sonata 0.2.31 (131)
            Database: v5
            HP: samsung SM-A525F
            Android: 14 (API 34)
            """.trimIndent(),
        )
    }

    @Test
    fun report_isTheDeviceBlockThenTheFiveSettingsLines() {
        assertThat(formatDeviceInfoReport(device, settings)).isEqualTo(
            """
            Sonata 0.2.31 (131)
            Database: v5
            HP: samsung SM-A525F
            Android: 14 (API 34)
            Lagu terdeteksi: 1234
            ReplayGain: TRACK
            Durasi minimum: 30 dtk
            Folder dikecualikan: 2
            Smart shuffle: BALANCED
            """.trimIndent(),
        )
    }

    @Test
    fun model_alreadyStartingWithTheBrand_isShownAloneIgnoringCase() {
        val text = formatDeviceBlock(device.copy(manufacturer = "Google", model = "google Pixel 7"))
        assertThat(text).contains("HP: google Pixel 7\n")
        assertThat(text).doesNotContain("Google google")
    }

    @Test
    fun model_notStartingWithTheBrand_getsTheBrandInFront() {
        assertThat(formatDeviceBlock(device.copy(manufacturer = "Google", model = "Pixel 7")))
            .contains("HP: Google Pixel 7\n")
    }

    @Test
    fun minimumDurationZero_isWrittenAsMati() {
        assertThat(formatDeviceInfoReport(device, settings.copy(minDurationSeconds = 0)))
            .contains("Durasi minimum: mati\n")
    }

    @Test
    fun trackCountStillLoading_isAQuestionMark_notZero() {
        val text = formatDeviceInfoReport(device, settings.copy(trackCount = null))
        assertThat(text).contains("Lagu terdeteksi: ?\n")
        assertThat(text).doesNotContain("Lagu terdeteksi: 0")
    }

    @Test
    fun enumValues_areWrittenByTheirEnumNames() {
        val text = formatDeviceInfoReport(
            device,
            settings.copy(replayGainMode = ReplayGainMode.ALBUM, smartShuffleSimilarity = SmartShuffleSimilarity.STRICT),
        )
        assertThat(text).contains("ReplayGain: ALBUM\n")
        assertThat(text).endsWith("Smart shuffle: STRICT")
    }

    @Test
    fun settingsSnapshot_carriesOnlyCounts_notPathsOrTitles() {
        // The privacy rule is structural: the folder input is a count and the track input a count, so no path or
        // title can reach the text. This pins the field types.
        val types = SettingsSnapshot::class.java.declaredFields.associate { it.name to it.type.simpleName }
        assertThat(types["excludedFolderCount"]).isEqualTo("int")
        assertThat(types["trackCount"]).isEqualTo("Integer")
        assertThat(types.values).doesNotContain("Set")
        assertThat(types.values).doesNotContain("List")
        assertThat(types.values).doesNotContain("String")
    }
}
