package com.fadhli.sonata.ui.settings

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** The pure section builder (i15-a): order, About rows from a given version, Library track count, no Audio yet. */
class SettingsSectionsTest {

    private val version = AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L)

    /** The section with [title]; a missing section fails as an assertion, not a NoSuchElementException. */
    private fun List<SettingsSection>.section(title: SettingsSectionTitle): SettingsSection {
        val found = firstOrNull { it.title == title }
        assertWithMessage("section $title").that(found).isNotNull()
        return found!!
    }

    @Test
    fun sections_areAboutLibraryThenLicenses_inOrder() {
        val sections = buildSettingsSections(version, trackCount = 42)
        assertThat(sections.map { it.title })
            .containsExactly(SettingsSectionTitle.ABOUT, SettingsSectionTitle.LIBRARY, SettingsSectionTitle.LICENSES)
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
        // The listening-history row (i52) sits directly after the track count; Rescan (i14) stays last.
        // The Audio section is only added when the equalizer panel is available.
        val library = buildSettingsSections(version, trackCount = 42, listenedCount = 7)
            .section(SettingsSectionTitle.LIBRARY)
        assertThat(library.rows)
            .containsExactly(SettingsRow.TrackCount(42), SettingsRow.ListenedPlays(7), SettingsRow.Rescan)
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
        // Both rows of the library section are placeholders together until their sources answer.
        val library = buildSettingsSections(version, trackCount = null, listenedCount = null)
            .section(SettingsSectionTitle.LIBRARY)
        assertThat(library.rows)
            .containsExactly(SettingsRow.TrackCount(null), SettingsRow.ListenedPlays(null), SettingsRow.Rescan)
            .inOrder()
    }

    @Test
    fun noAudioSection_whileNoEqualizerIsAvailable() {
        val sections = buildSettingsSections(version, trackCount = 42)
        assertThat(sections.map { it.title })
            .containsExactly(SettingsSectionTitle.ABOUT, SettingsSectionTitle.LIBRARY, SettingsSectionTitle.LICENSES)
            .inOrder()
        assertWithMessage("no Audio section").that(sections.map { it.title.name }).doesNotContain("AUDIO")
    }

    @Test
    fun audioSection_isBetweenLibraryAndLicenses_whenEqualizerIsAvailable() {
        val sections = buildSettingsSections(version, trackCount = 42, equalizerAvailable = true)
        assertThat(sections.map { it.title })
            .containsExactly(
                SettingsSectionTitle.ABOUT,
                SettingsSectionTitle.LIBRARY,
                SettingsSectionTitle.AUDIO,
                SettingsSectionTitle.LICENSES,
            )
            .inOrder()
    }

    @Test
    fun audioSection_holdsOnlyTheEqualizerRow() {
        val audio = buildSettingsSections(version, trackCount = 42, equalizerAvailable = true)
            .section(SettingsSectionTitle.AUDIO)
        assertThat(audio.rows).containsExactly(SettingsRow.Equalizer)
    }
}
