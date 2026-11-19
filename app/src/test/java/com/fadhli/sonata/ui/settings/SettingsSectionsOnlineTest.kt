package com.fadhli.sonata.ui.settings

import com.fadhli.sonata.playback.ReplayGainMode
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/**
 * The "Online" section of the Settings screen (i116-b), from the pure builder. Section order decision: Online sits
 * directly after Data (the handoff says "after Data"); see the summary for the About/Online wording question.
 *
 * Rows: "Online sources" (switch, default off), "Wi-Fi only" (switch, default on, disabled while Online sources is
 * off), "Clear online data" (action, always enabled).
 */
class SettingsSectionsOnlineTest {

    private val version = AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L)

    private fun List<SettingsSection>.section(title: SettingsSectionTitle): SettingsSection {
        val found = firstOrNull { it.title == title }
        assertWithMessage("section $title").that(found).isNotNull()
        return found!!
    }

    private fun onlineRows(sections: List<SettingsSection>): List<SettingsRow> =
        sections.section(SettingsSectionTitle.ONLINE).rows

    @Test
    fun onlineSection_isDirectlyAfterData_andBeforeAudio() {
        val titles = buildSettingsSections(version, trackCount = 42).map { it.title }
        assertThat(titles).containsExactly(
            SettingsSectionTitle.APPEARANCE,
            SettingsSectionTitle.ABOUT,
            SettingsSectionTitle.LIBRARY,
            SettingsSectionTitle.DATA,
            SettingsSectionTitle.ONLINE,
            SettingsSectionTitle.AUDIO,
            SettingsSectionTitle.LICENSES,
        ).inOrder()
    }

    @Test
    fun onlineSection_isAlwaysThere_whateverTheOtherInputsSay() {
        listOf(false, true).forEach { equalizer ->
            listOf(false, true).forEach { online ->
                listOf(false, true).forEach { wifi ->
                    val sections = buildSettingsSections(
                        version,
                        trackCount = null,
                        equalizerAvailable = equalizer,
                        onlineSourcesEnabled = online,
                        onlineWifiOnly = wifi,
                    )
                    assertWithMessage("Online section for equalizer=$equalizer, online=$online, wifi=$wifi")
                        .that(sections.map { it.title })
                        .contains(SettingsSectionTitle.ONLINE)
                }
            }
        }
    }

    @Test
    fun onlineSection_holdsSourcesThenWifiOnlyThenClear_inOrder() {
        val rows = onlineRows(buildSettingsSections(version, trackCount = 42))
        assertThat(rows).containsExactly(
            SettingsRow.OnlineSources(false),
            SettingsRow.OnlineWifiOnly(wifiOnly = true, rowEnabled = false),
            SettingsRow.ClearOnlineData,
        ).inOrder()
    }

    @Test
    fun onlineSources_defaultsToOff_whenNotGiven() {
        // Fresh install: the preference has not answered, so the switch shows off (never absent).
        val rows = onlineRows(buildSettingsSections(version, trackCount = 42))
        assertThat(rows.filterIsInstance<SettingsRow.OnlineSources>()).containsExactly(SettingsRow.OnlineSources(false))
    }

    @Test
    fun wifiOnly_defaultsToOn_andIsDisabledWhileOnlineSourcesIsOff() {
        val rows = onlineRows(buildSettingsSections(version, trackCount = 42))
        assertThat(rows.filterIsInstance<SettingsRow.OnlineWifiOnly>())
            .containsExactly(SettingsRow.OnlineWifiOnly(wifiOnly = true, rowEnabled = false))
    }

    @Test
    fun onlineSourcesOn_carriesTheSwitchOn_andEnablesWifiOnly() {
        val rows = onlineRows(buildSettingsSections(version, trackCount = 42, onlineSourcesEnabled = true))
        assertThat(rows).containsExactly(
            SettingsRow.OnlineSources(true),
            SettingsRow.OnlineWifiOnly(wifiOnly = true, rowEnabled = true),
            SettingsRow.ClearOnlineData,
        ).inOrder()
    }

    @Test
    fun wifiOnly_carriesItsSavedValue_butStaysDisabledWhileOff() {
        // Off: whatever the saved Wi-Fi only value, the row is greyed out.
        listOf(false, true).forEach { wifi ->
            val rows = onlineRows(
                buildSettingsSections(version, trackCount = 42, onlineSourcesEnabled = false, onlineWifiOnly = wifi),
            )
            assertWithMessage("Wi-Fi only row with saved wifiOnly=$wifi while off")
                .that(rows.filterIsInstance<SettingsRow.OnlineWifiOnly>())
                .containsExactly(SettingsRow.OnlineWifiOnly(wifiOnly = wifi, rowEnabled = false))
        }
    }

    @Test
    fun wifiOnly_carriesItsSavedValue_andIsEnabledWhileOn() {
        listOf(false, true).forEach { wifi ->
            val rows = onlineRows(
                buildSettingsSections(version, trackCount = 42, onlineSourcesEnabled = true, onlineWifiOnly = wifi),
            )
            assertWithMessage("Wi-Fi only row with saved wifiOnly=$wifi while on")
                .that(rows.filterIsInstance<SettingsRow.OnlineWifiOnly>())
                .containsExactly(SettingsRow.OnlineWifiOnly(wifiOnly = wifi, rowEnabled = true))
        }
    }

    @Test
    fun clearOnlineData_isThereWhetherSourcesIsOnOrOff_neverDisabled() {
        // Always enabled: the row is an action with no enabled flag, present in both states.
        listOf(false, true).forEach { online ->
            val rows = onlineRows(buildSettingsSections(version, trackCount = 42, onlineSourcesEnabled = online))
            assertWithMessage("clear row while online=$online").that(rows).contains(SettingsRow.ClearOnlineData)
        }
    }

    @Test
    fun onlineRows_appearOnlyInTheOnlineSection() {
        val sections = buildSettingsSections(
            version,
            trackCount = 42,
            equalizerAvailable = true,
            onlineSourcesEnabled = true,
            onlineWifiOnly = false,
            replayGainMode = ReplayGainMode.ALBUM,
            smartShuffleSimilarity = SmartShuffleSimilarity.FREE,
        )
        sections.filter { it.title != SettingsSectionTitle.ONLINE }.forEach { section ->
            assertWithMessage("no online row in ${section.title}")
                .that(section.rows.filter { it is SettingsRow.OnlineSources || it is SettingsRow.OnlineWifiOnly || it == SettingsRow.ClearOnlineData })
                .isEmpty()
        }
    }

    @Test
    fun existingSections_keepTheirRows_whenTheOnlineSectionIsAdded() {
        val sections = buildSettingsSections(version, trackCount = 42, onlineSourcesEnabled = true)
        assertThat(sections.section(SettingsSectionTitle.DATA).rows)
            .containsExactly(SettingsRow.CreateBackup, SettingsRow.RestoreBackup).inOrder()
        assertThat(sections.section(SettingsSectionTitle.LICENSES).rows).containsExactly(SettingsRow.Licenses)
    }
}
