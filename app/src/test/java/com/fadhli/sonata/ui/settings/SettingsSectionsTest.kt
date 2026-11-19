package com.fadhli.sonata.ui.settings

import com.fadhli.sonata.data.prefs.ThemeMode
import com.fadhli.sonata.playback.ReplayGainMode
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/**
 * The pure section builder (i15-a): order, About rows from a given version, Library track count. The Audio section
 * (i49-b) is always present: its first row is the volume normalization row, then the equalizer row when a panel exists.
 */
class SettingsSectionsTest {

    private val version = AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L)

    /** The section with [title]; a missing section fails as an assertion, not a NoSuchElementException. */
    private fun List<SettingsSection>.section(title: SettingsSectionTitle): SettingsSection {
        val found = firstOrNull { it.title == title }
        assertWithMessage("section $title").that(found).isNotNull()
        return found!!
    }

    @Test
    fun sections_areAppearanceAboutLibraryDataAudioThenLicenses_inOrder() {
        // The Audio section is there even without an equalizer panel (i49-b): it holds the normalization row.
        // The Data section (i99) sits directly after Library.
        val sections = buildSettingsSections(version, trackCount = 42)
        assertThat(sections.map { it.title })
            .containsExactly(
                SettingsSectionTitle.APPEARANCE,
                SettingsSectionTitle.ABOUT,
                SettingsSectionTitle.LIBRARY,
                SettingsSectionTitle.DATA,
                SettingsSectionTitle.ONLINE,
                SettingsSectionTitle.AUDIO,
                SettingsSectionTitle.LICENSES,
            )
            .inOrder()
    }

    @Test
    fun licensesSection_hasOnlyTheLicensesRow() {
        val licenses = buildSettingsSections(version, trackCount = 42).section(SettingsSectionTitle.LICENSES)
        assertThat(licenses.rows).containsExactly(SettingsRow.Licenses)
    }

    @Test
    fun aboutRows_areAppName_versionName_versionCode() {
        val about = buildSettingsSections(version, trackCount = 0).section(SettingsSectionTitle.ABOUT)
        assertThat(about.rows).containsExactly(
            SettingsRow.Info(SettingsLabel.APP_NAME, "Sonata"),
            SettingsRow.Info(SettingsLabel.VERSION_NAME, "0.2.31"),
            SettingsRow.Info(SettingsLabel.VERSION_CODE, "131"),
            SettingsRow.CopyDeviceInfo,
        ).inOrder()
    }

    @Test
    fun aboutRows_reflectTheGivenVersion_notAHardcodedOne() {
        // A release-style version from the workflow (0.2.<run>, versionCode 100+run), not the debug defaults.
        val release = AppVersion(appName = "Sonata", versionName = "0.2.7", versionCode = 107L)
        val about = buildSettingsSections(release, trackCount = 0).section(SettingsSectionTitle.ABOUT)
        assertThat(about.rows).containsExactly(
            SettingsRow.Info(SettingsLabel.APP_NAME, "Sonata"),
            SettingsRow.Info(SettingsLabel.VERSION_NAME, "0.2.7"),
            SettingsRow.Info(SettingsLabel.VERSION_CODE, "107"),
            SettingsRow.CopyDeviceInfo,
        ).inOrder()
    }

    @Test
    fun libraryTrackCount_isShownWhenLoaded() {
        val library = buildSettingsSections(version, trackCount = 42).section(SettingsSectionTitle.LIBRARY)
        assertThat(library.rows.first()).isEqualTo(SettingsRow.TrackCount(42))
    }

    @Test
    fun libraryTrackCount_zeroIsARealCount_notTheLoadingPlaceholder() {
        val library = buildSettingsSections(version, trackCount = 0).section(SettingsSectionTitle.LIBRARY)
        assertThat(library.rows.first()).isEqualTo(SettingsRow.TrackCount(0))
    }

    @Test
    fun libraryTrackCount_nullMeansLoading() {
        val library = buildSettingsSections(version, trackCount = null).section(SettingsSectionTitle.LIBRARY)
        assertThat(library.rows.first()).isEqualTo(SettingsRow.TrackCount(null))
    }

    @Test
    fun libraryRows_areTrackCountThenListeningHistoryThenRescan() {
        // The listening-history row (i52) sits directly after the track count; Rescan (i14) follows it, and the
        // two i50-b filter rows come after Rescan. The Audio section is not part of the Library section.
        val library = buildSettingsSections(version, trackCount = 42, listenedCount = 7)
            .section(SettingsSectionTitle.LIBRARY)
        assertThat(library.rows)
            .containsExactly(
                SettingsRow.TrackCount(42),
                SettingsRow.ListenedPlays(7),
                SettingsRow.Rescan,
                SettingsRow.MinimumLength(30),
                SettingsRow.ExcludedFolders(0),
            )
            .inOrder()
    }

    @Test
    fun listeningHistory_carriesTheListenedCount() {
        val library = buildSettingsSections(version, trackCount = 42, listenedCount = 7)
            .section(SettingsSectionTitle.LIBRARY)
        assertThat(library.rows[1]).isEqualTo(SettingsRow.ListenedPlays(7))
    }

    @Test
    fun listeningHistory_zeroIsARealCount_notTheLoadingPlaceholder() {
        val library = buildSettingsSections(version, trackCount = 42, listenedCount = 0)
            .section(SettingsSectionTitle.LIBRARY)
        assertThat(library.rows[1]).isEqualTo(SettingsRow.ListenedPlays(0))
    }

    @Test
    fun listeningHistory_nullMeansLoading() {
        val library = buildSettingsSections(version, trackCount = null, listenedCount = null)
            .section(SettingsSectionTitle.LIBRARY)
        assertThat(library.rows[1]).isEqualTo(SettingsRow.ListenedPlays(null))
    }

    @Test
    fun listeningHistory_keepsItsPlaceAfterTheTrackCountWhileLoading() {
        // Both count rows are placeholders together until their sources answer; the filter rows follow Rescan.
        val library = buildSettingsSections(version, trackCount = null, listenedCount = null)
            .section(SettingsSectionTitle.LIBRARY)
        assertThat(library.rows)
            .containsExactly(
                SettingsRow.TrackCount(null),
                SettingsRow.ListenedPlays(null),
                SettingsRow.Rescan,
                SettingsRow.MinimumLength(30),
                SettingsRow.ExcludedFolders(0),
            )
            .inOrder()
    }

    /** The Audio section's rows (i49-b). */
    private fun audioRows(sections: List<SettingsSection>): List<SettingsRow> =
        sections.section(SettingsSectionTitle.AUDIO).rows

    @Test
    fun audioSection_isAlwaysPresent_betweenLibraryAndLicenses_withOrWithoutTheEqualizer() {
        // i49-b: the Audio section no longer depends on the equalizer panel; the normalization row is always there.
        listOf(false, true).forEach { equalizer ->
            val sections = buildSettingsSections(version, trackCount = 42, equalizerAvailable = equalizer)
            assertWithMessage("section order, equalizerAvailable=$equalizer")
                .that(sections.map { it.title })
                .containsExactly(
                    SettingsSectionTitle.APPEARANCE,
                    SettingsSectionTitle.ABOUT,
                    SettingsSectionTitle.LIBRARY,
                    SettingsSectionTitle.DATA,
                    SettingsSectionTitle.ONLINE,
                    SettingsSectionTitle.AUDIO,
                    SettingsSectionTitle.LICENSES,
                )
                .inOrder()
        }
    }

    @Test
    fun audioSection_withoutEqualizer_holdsVolumeNormalizationThenHeadsetThenSmartShuffle_defaultingToTrackOffAndBalanced() {
        // No replayGainMode, headsetAutoPlay or similarity given: the defaults (TRACK, off, BALANCED) are what the rows
        // carry. No equalizer row without a panel. The headset row (i51-b) and the smart shuffle row (i67-b) are always there.
        val audio = audioRows(buildSettingsSections(version, trackCount = 42, equalizerAvailable = false))
        assertThat(audio).containsExactly(
            SettingsRow.VolumeNormalization(ReplayGainMode.TRACK),
            SettingsRow.HeadsetAutoPlay(false),
            SettingsRow.SmartShuffle(SmartShuffleSimilarity.BALANCED),
        ).inOrder()
    }

    @Test
    fun audioSection_withEqualizer_holdsVolumeNormalizationThenHeadsetThenSmartShuffleThenEqualizerRow() {
        val audio = audioRows(buildSettingsSections(version, trackCount = 42, equalizerAvailable = true))
        assertThat(audio).containsExactly(
            SettingsRow.VolumeNormalization(ReplayGainMode.TRACK),
            SettingsRow.HeadsetAutoPlay(false),
            SettingsRow.SmartShuffle(SmartShuffleSimilarity.BALANCED),
            SettingsRow.Equalizer,
        ).inOrder()
    }

    @Test
    fun volumeNormalizationRow_carriesTheGivenMode_offTrackAlbum_withAndWithoutEqualizer() {
        // The row carries the saved mode unchanged; its label ("off", "track", "album") is the composable's job.
        ReplayGainMode.values().forEach { mode ->
            listOf(false, true).forEach { equalizer ->
                val audio = audioRows(
                    buildSettingsSections(
                        version,
                        trackCount = 42,
                        equalizerAvailable = equalizer,
                        replayGainMode = mode,
                    ),
                )
                assertWithMessage("normalization row for $mode, equalizerAvailable=$equalizer")
                    .that(audio.firstOrNull())
                    .isEqualTo(SettingsRow.VolumeNormalization(mode))
            }
        }
    }

    // --- i99: the Data section, directly after Library: "Create backup" and "Restore backup" ---

    /** The Data section's rows; a missing section fails as an assertion via [section]. */
    private fun dataRows(sections: List<SettingsSection>): List<SettingsRow> =
        sections.section(SettingsSectionTitle.DATA).rows

    @Test
    fun dataSection_isDirectlyAfterLibrary_andHoldsCreateBackupThenRestoreBackup() {
        val sections = buildSettingsSections(version, trackCount = 42)
        val titles = sections.map { it.title }
        assertThat(titles.indexOf(SettingsSectionTitle.DATA))
            .isEqualTo(titles.indexOf(SettingsSectionTitle.LIBRARY) + 1)
        assertThat(dataRows(sections))
            .containsExactly(SettingsRow.CreateBackup, SettingsRow.RestoreBackup)
            .inOrder()
    }

    @Test
    fun dataSection_isThereWhateverTheLibraryCountOrEqualizerSay() {
        // Like the Audio section, it does not depend on the library answering or on the equalizer panel.
        listOf<Int?>(null, 0, 42).forEach { count ->
            listOf(false, true).forEach { equalizer ->
                val sections = buildSettingsSections(version, trackCount = count, equalizerAvailable = equalizer)
                assertWithMessage("data rows for trackCount=$count, equalizerAvailable=$equalizer")
                    .that(dataRows(sections))
                    .containsExactly(SettingsRow.CreateBackup, SettingsRow.RestoreBackup)
                    .inOrder()
            }
        }
    }

    @Test
    fun backupRows_appearOnlyInTheDataSection() {
        val sections = buildSettingsSections(version, trackCount = 42, equalizerAvailable = true)
        sections.filter { it.title != SettingsSectionTitle.DATA }.forEach { section ->
            assertWithMessage("no backup row in ${section.title}")
                .that(section.rows.filter { it == SettingsRow.CreateBackup || it == SettingsRow.RestoreBackup })
                .isEmpty()
        }
    }

    // --- i50-b: the two library filter rows (minimum length, excluded folders) ---

    private fun libraryRows(sections: List<SettingsSection>): List<SettingsRow> =
        sections.section(SettingsSectionTitle.LIBRARY).rows

    @Test
    fun libraryRows_endWithMinimumLengthThenExcludedFolders_afterTrackCountAndRescan() {
        val library = libraryRows(
            buildSettingsSections(
                version,
                trackCount = 42,
                listenedCount = 7,
                minDurationSeconds = 30,
                excludedFolderCount = 0,
            ),
        )
        assertThat(library).containsExactly(
            SettingsRow.TrackCount(42),
            SettingsRow.ListenedPlays(7),
            SettingsRow.Rescan,
            SettingsRow.MinimumLength(30),
            SettingsRow.ExcludedFolders(0),
        ).inOrder()
    }

    @Test
    fun minimumLength_defaultsToThirtySeconds_whenNotGiven() {
        val library = libraryRows(buildSettingsSections(version, trackCount = 42))
        assertThat(library).contains(SettingsRow.MinimumLength(30))
    }

    @Test
    fun minimumLength_carriesEachOfTheFiveChoices_zeroIsOff() {
        // off, 15 s, 30 s, 1 min, 2 min. The row's text ("off", "15 s", "1 min") is the composable's job; the row carries seconds.
        listOf(0, 15, 30, 60, 120).forEach { seconds ->
            val library = libraryRows(buildSettingsSections(version, trackCount = 42, minDurationSeconds = seconds))
            assertWithMessage("minimum length $seconds s row").that(library).contains(SettingsRow.MinimumLength(seconds))
        }
    }

    @Test
    fun excludedFolders_carriesTheCount_none_oneFolder_manyFolders() {
        // none, 1 folder, N folders. The row's text is the composable's job; the row carries the saved count.
        listOf(0, 1, 2, 5).forEach { count ->
            val library = libraryRows(buildSettingsSections(version, trackCount = 42, excludedFolderCount = count))
            assertWithMessage("excluded folders $count row").that(library).contains(SettingsRow.ExcludedFolders(count))
        }
    }

    @Test
    fun libraryFilterRows_addNoNewSection_theyLiveInLibrary() {
        val sections = buildSettingsSections(version, trackCount = 42, minDurationSeconds = 15, excludedFolderCount = 2)
        assertThat(sections.map { it.title })
            .containsExactly(
                SettingsSectionTitle.APPEARANCE,
                SettingsSectionTitle.ABOUT,
                SettingsSectionTitle.LIBRARY,
                SettingsSectionTitle.DATA,
                SettingsSectionTitle.ONLINE,
                SettingsSectionTitle.AUDIO,
                SettingsSectionTitle.LICENSES,
            )
            .inOrder()
        assertThat(libraryRows(sections)).containsAtLeast(
            SettingsRow.MinimumLength(15),
            SettingsRow.ExcludedFolders(2),
        )
    }

    // --- i51-b: the "play on headphones" row, in the Audio section after volume normalization, before the equalizer ---

    /** The headset rows in the Audio section; a missing row shows as an empty list, not an exception. */
    private fun headsetRowsOf(sections: List<SettingsSection>): List<SettingsRow.HeadsetAutoPlay> =
        audioRows(sections).filterIsInstance<SettingsRow.HeadsetAutoPlay>()

    @Test
    fun headsetAutoPlayRow_isPresentInTheAudioSection_withOrWithoutTheEqualizer() {
        listOf(false, true).forEach { equalizer ->
            val audio = audioRows(
                buildSettingsSections(
                    version,
                    trackCount = 42,
                    equalizerAvailable = equalizer,
                    headsetAutoPlay = true,
                ),
            )
            assertWithMessage("headset row, equalizerAvailable=$equalizer").that(audio)
                .contains(SettingsRow.HeadsetAutoPlay(true))
        }
    }

    @Test
    fun headsetAutoPlayRow_defaultsToOff_whenNotGiven() {
        // Fresh install: the preference has not answered, so the row shows off, never absent.
        val audio = audioRows(buildSettingsSections(version, trackCount = 42))
        assertThat(audio).contains(SettingsRow.HeadsetAutoPlay(false))
    }

    @Test
    fun headsetAutoPlayRow_carriesTheGivenValue_onAndOff() {
        // The row carries the saved switch unchanged; its label and "on"/"off" text are the composable's job.
        listOf(false, true).forEach { value ->
            listOf(false, true).forEach { equalizer ->
                val sections = buildSettingsSections(
                    version,
                    trackCount = 42,
                    equalizerAvailable = equalizer,
                    headsetAutoPlay = value,
                )
                assertWithMessage("headset row for enabled=$value, equalizerAvailable=$equalizer")
                    .that(headsetRowsOf(sections))
                    .containsExactly(SettingsRow.HeadsetAutoPlay(value))
            }
        }
    }

    @Test
    fun headsetAutoPlayRow_isAfterVolumeNormalization_andBeforeTheEqualizer() {
        val audio = audioRows(
            buildSettingsSections(
                version,
                trackCount = 42,
                equalizerAvailable = true,
                replayGainMode = ReplayGainMode.ALBUM,
                headsetAutoPlay = true,
            ),
        )
        assertThat(audio).containsExactly(
            SettingsRow.VolumeNormalization(ReplayGainMode.ALBUM),
            SettingsRow.HeadsetAutoPlay(true),
            SettingsRow.SmartShuffle(SmartShuffleSimilarity.BALANCED),
            SettingsRow.Equalizer,
        ).inOrder()
    }

    @Test
    fun headsetAutoPlayRow_isOnlyInTheAudioSection_theLibraryRowsDoNotChange() {
        val sections = buildSettingsSections(
            version,
            trackCount = 42,
            listenedCount = 7,
            minDurationSeconds = 30,
            excludedFolderCount = 0,
            headsetAutoPlay = true,
        )
        sections.filter { it.title != SettingsSectionTitle.AUDIO }.forEach { section ->
            assertWithMessage("no headset row in ${section.title}")
                .that(section.rows.filterIsInstance<SettingsRow.HeadsetAutoPlay>())
                .isEmpty()
        }
        assertThat(libraryRows(sections)).containsExactly(
            SettingsRow.TrackCount(42),
            SettingsRow.ListenedPlays(7),
            SettingsRow.Rescan,
            SettingsRow.MinimumLength(30),
            SettingsRow.ExcludedFolders(0),
        ).inOrder()
    }

    // --- i67-b: the smart shuffle "how similar" row, in the Audio section after the headset row, before the equalizer ---

    /** The smart shuffle rows in the Audio section; a missing row shows as an empty list, not an exception. */
    private fun smartShuffleRowsOf(sections: List<SettingsSection>): List<SettingsRow.SmartShuffle> =
        audioRows(sections).filterIsInstance<SettingsRow.SmartShuffle>()

    @Test
    fun smartShuffleRow_isInTheAudioSection_withOrWithoutTheEqualizer() {
        listOf(false, true).forEach { equalizer ->
            val sections = buildSettingsSections(
                version,
                trackCount = 42,
                equalizerAvailable = equalizer,
                smartShuffleSimilarity = SmartShuffleSimilarity.FREE,
            )
            assertWithMessage("smart shuffle row, equalizerAvailable=$equalizer")
                .that(smartShuffleRowsOf(sections))
                .containsExactly(SettingsRow.SmartShuffle(SmartShuffleSimilarity.FREE))
        }
    }

    @Test
    fun smartShuffleRow_defaultsToBalanced_whenNotGiven() {
        // Fresh install: the preference has not answered, so the row shows balanced, never absent.
        val sections = buildSettingsSections(version, trackCount = 42)
        assertThat(smartShuffleRowsOf(sections)).containsExactly(SettingsRow.SmartShuffle(SmartShuffleSimilarity.BALANCED))
    }

    @Test
    fun smartShuffleRow_carriesEachOfTheThreeLevels() {
        // strict, balanced, free. The row's label and the "strict" / "balanced" / "free" text are the composable's job.
        SmartShuffleSimilarity.values().forEach { level ->
            val sections = buildSettingsSections(version, trackCount = 42, smartShuffleSimilarity = level)
            assertWithMessage("smart shuffle row for $level")
                .that(smartShuffleRowsOf(sections))
                .containsExactly(SettingsRow.SmartShuffle(level))
        }
    }

    @Test
    fun smartShuffleRow_isAfterTheHeadsetRow_andBeforeTheEqualizer() {
        val audio = audioRows(
            buildSettingsSections(
                version,
                trackCount = 42,
                equalizerAvailable = true,
                replayGainMode = ReplayGainMode.OFF,
                headsetAutoPlay = false,
                smartShuffleSimilarity = SmartShuffleSimilarity.STRICT,
            ),
        )
        assertThat(audio).containsExactly(
            SettingsRow.VolumeNormalization(ReplayGainMode.OFF),
            SettingsRow.HeadsetAutoPlay(false),
            SettingsRow.SmartShuffle(SmartShuffleSimilarity.STRICT),
            SettingsRow.Equalizer,
        ).inOrder()
    }

    @Test
    fun smartShuffleRow_isOnlyInTheAudioSection_theLibraryRowsDoNotChange() {
        val sections = buildSettingsSections(
            version,
            trackCount = 42,
            listenedCount = 7,
            minDurationSeconds = 30,
            excludedFolderCount = 0,
            smartShuffleSimilarity = SmartShuffleSimilarity.FREE,
        )
        sections.filter { it.title != SettingsSectionTitle.AUDIO }.forEach { section ->
            assertWithMessage("no smart shuffle row in ${section.title}")
                .that(section.rows.filterIsInstance<SettingsRow.SmartShuffle>())
                .isEmpty()
        }
        assertThat(libraryRows(sections)).containsExactly(
            SettingsRow.TrackCount(42),
            SettingsRow.ListenedPlays(7),
            SettingsRow.Rescan,
            SettingsRow.MinimumLength(30),
            SettingsRow.ExcludedFolders(0),
        ).inOrder()
    }

    @Test
    fun appearance_isTheFirstSection_withTheThemeRow_carryingTheMode() {
        // i125-b: the Theme row is the only row of the first section; LIGHT unless the preference says otherwise.
        val sections = buildSettingsSections(version, trackCount = 42, themeMode = ThemeMode.SYSTEM)
        assertThat(sections.first().title).isEqualTo(SettingsSectionTitle.APPEARANCE)
        assertThat(sections.first().rows).containsExactly(SettingsRow.Theme(ThemeMode.SYSTEM))
        assertThat(buildSettingsSections(version, trackCount = 42).first().rows)
            .containsExactly(SettingsRow.Theme(ThemeMode.LIGHT))
    }
}
