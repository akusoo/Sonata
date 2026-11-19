package com.fadhli.sonata.ui.settings

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.library.DEFAULT_MIN_DURATION_SECONDS
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.fadhli.sonata.playback.ReplayGainMode
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import com.fadhli.sonata.data.prefs.ThemeMode

/**
 * [SettingsViewModel]: About from the version provider, Library track count live from the repository (i15-a), the
 * Audio section's volume normalization row from the saved ReplayGain mode (i49-b).
 */
class SettingsViewModelTest {

    // viewModelScope.launch under stateIn needs Dispatchers.Main routed through the test scheduler
    // (see MainDispatcherRule's doc comment for the race this prevents).
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    init {
        mockkStatic(Uri::class)
    }

    private val fakeVersion = AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L)
    private val versionProvider = VersionProvider { fakeVersion }

    /** The listening history is not under test here; it answers with 0 plays so the count flow is not the blocker. */
    private fun listenRepository(): ListenRepository = mockk {
        every { listenedCount() } returns flowOf(0)
    }

    private fun fakeTracks(count: Int): List<Track> = (1..count).map { id ->
        Track(
            id = id.toLong(),
            title = "Title $id",
            artist = "Artist $id",
            artistId = 10L + id,
            album = "Album $id",
            albumId = 100L + id,
            durationMs = 180_000L,
            trackNumber = id,
            dateAddedSeconds = 1_234_567_890L + id,
            contentUri = mockk<Uri>(),
            albumArtUri = mockk<Uri>(),
        )
    }

    private fun libraryRowOf(state: SettingsUiState): SettingsRow {
        val library = state.sections.firstOrNull { it.title == SettingsSectionTitle.LIBRARY }
        assertWithMessage("Library section").that(library).isNotNull()
        return library!!.rows.first()
    }

    @Test
    fun aboutRows_comeFromTheVersionProvider() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(emptyList())
        }
        val viewModel = SettingsViewModel(repository, versionProvider, listenRepository(), preferencesFake(), onlineArtRepository = mockk(relaxed = true))

        viewModel.uiState.test {
            // About comes from the synchronous version provider, so it is there on the first state, before the library answers.
            val first = awaitItem()
            val about = first.sections.firstOrNull { it.title == SettingsSectionTitle.ABOUT }
            assertWithMessage("About section").that(about).isNotNull()
            assertThat(about!!.rows).containsExactly(
                SettingsRow.Info(SettingsLabel.APP_NAME, "Sonata"),
                SettingsRow.Info(SettingsLabel.VERSION_NAME, "0.2.31"),
                SettingsRow.Info(SettingsLabel.VERSION_CODE, "131"),
                SettingsRow.CopyDeviceInfo,
            ).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun trackCount_isLoadingPlaceholderBeforeTheRepositoryEmits() = runTest(mainDispatcherRule.dispatcher) {
        // Never emits: the library has not answered yet, so the count is the neutral placeholder, not 0.
        val repository = mockk<MediaLibraryRepository> {
            every { tracks() } returns MutableSharedFlow()
        }
        val viewModel = SettingsViewModel(repository, versionProvider, listenRepository(), preferencesFake(), onlineArtRepository = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(libraryRowOf(awaitItem())).isEqualTo(SettingsRow.TrackCount(null))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun trackCount_becomesZeroForAnEmptyLibrary() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(emptyList())
        }
        val viewModel = SettingsViewModel(repository, versionProvider, listenRepository(), preferencesFake(), onlineArtRepository = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(libraryRowOf(awaitItem())).isEqualTo(SettingsRow.TrackCount(null))
            assertThat(libraryRowOf(awaitItem())).isEqualTo(SettingsRow.TrackCount(0))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun trackCount_followsTheLiveTrackFlow() = runTest(mainDispatcherRule.dispatcher) {
        val tracks = MutableStateFlow<List<Track>>(emptyList())
        val repository = mockk<MediaLibraryRepository> {
            every { tracks() } returns tracks
        }
        val viewModel = SettingsViewModel(repository, versionProvider, listenRepository(), preferencesFake(), onlineArtRepository = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(libraryRowOf(awaitItem())).isEqualTo(SettingsRow.TrackCount(null))
            assertThat(libraryRowOf(awaitItem())).isEqualTo(SettingsRow.TrackCount(0))

            // A MediaStore change (ContentObserver) re-emits; the count updates without reopening the screen.
            tracks.value = fakeTracks(3)
            assertThat(libraryRowOf(awaitItem())).isEqualTo(SettingsRow.TrackCount(3))

            tracks.value = fakeTracks(1)
            assertThat(libraryRowOf(awaitItem())).isEqualTo(SettingsRow.TrackCount(1))
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun listenedRowOf(state: SettingsUiState): SettingsRow.ListenedPlays {
        val library = state.sections.first { it.title == SettingsSectionTitle.LIBRARY }
        return library.rows.filterIsInstance<SettingsRow.ListenedPlays>().single()
    }

    @Test
    fun listenedPlays_isLoadingPlaceholderBeforeTheHistoryEmits() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(emptyList())
        }
        // Never emits: the history has not answered yet, so the row shows the placeholder, not 0.
        val listens = mockk<ListenRepository> {
            every { listenedCount() } returns MutableSharedFlow()
        }
        val viewModel = SettingsViewModel(repository, versionProvider, listens, preferencesFake(), onlineArtRepository = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(listenedRowOf(awaitItem())).isEqualTo(SettingsRow.ListenedPlays(null))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun listenedPlays_followsTheLiveHistoryCount() = runTest(mainDispatcherRule.dispatcher) {
        val repository = mockk<MediaLibraryRepository> {
            every { tracks() } returns flowOf(emptyList())
        }
        val count = MutableStateFlow(0)
        val listens = mockk<ListenRepository> {
            every { listenedCount() } returns count
        }
        val viewModel = SettingsViewModel(repository, versionProvider, listens, preferencesFake(), onlineArtRepository = mockk(relaxed = true))

        viewModel.uiState.test {
            // The combine of two flows can emit intermediate states; skip until the row carries the value.
            while (listenedRowOf(awaitItem()).count != 0) Unit

            count.value = 7
            while (listenedRowOf(awaitItem()).count != 7) Unit
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- i50-b: minimum length and excluded folders, through the preference flows ---

    private fun emptyLibrary(): MediaLibraryRepository = mockk {
        every { tracks() } returns flowOf(emptyList())
    }

    /**
     * A stateful preferences fake. The screen follows [minDuration] and [excluded] (the flows the real
     * PreferencesRepository exposes); the setter writes through to [minDuration], as DataStore would.
     */
    private fun preferencesFake(
        minDuration: MutableStateFlow<Int> = MutableStateFlow(DEFAULT_MIN_DURATION_SECONDS),
        excluded: MutableStateFlow<Set<String>> = MutableStateFlow(emptySet()),
        replayGain: MutableStateFlow<ReplayGainMode> = MutableStateFlow(ReplayGainMode.TRACK),
        autoPlay: MutableStateFlow<Boolean> = MutableStateFlow(false),
        similarity: MutableStateFlow<SmartShuffleSimilarity> = MutableStateFlow(SmartShuffleSimilarity.BALANCED),
        // i116-b: the Online sources preferences (switch off, Wi-Fi only on, explainer not shown), written through.
        onlineSources: MutableStateFlow<Boolean> = MutableStateFlow(false),
        onlineWifi: MutableStateFlow<Boolean> = MutableStateFlow(true),
        onlineExplainer: MutableStateFlow<Boolean> = MutableStateFlow(false),
    ): PreferencesRepository = mockk {
        every { minDurationSeconds } returns minDuration
        every { excludedFolders } returns excluded
        every { replayGainMode } returns replayGain
        every { autoPlayOnHeadset } returns autoPlay
        every { smartShuffleSimilarity } returns similarity
        every { themeMode } returns MutableStateFlow(ThemeMode.LIGHT)
        every { onlineSourcesEnabled } returns onlineSources
        every { onlineWifiOnly } returns onlineWifi
        every { onlineExplainerShown } returns onlineExplainer
        coEvery { setOnlineSourcesEnabled(any()) } answers { onlineSources.value = firstArg() }
        coEvery { setOnlineWifiOnly(any()) } answers { onlineWifi.value = firstArg() }
        coEvery { setOnlineExplainerShown(any()) } answers { onlineExplainer.value = firstArg() }
        coEvery { setMinDurationSeconds(any()) } answers { minDuration.value = firstArg() }
        coEvery { setReplayGainMode(any()) } answers { replayGain.value = firstArg() }
        coEvery { setAutoPlayOnHeadset(any()) } answers { autoPlay.value = firstArg() }
        coEvery { setSmartShuffleSimilarity(any()) } answers { similarity.value = firstArg() }
    }

    private fun libraryRowsOf(state: SettingsUiState): List<SettingsRow> =
        state.sections.first { it.title == SettingsSectionTitle.LIBRARY }.rows

    private fun minimumLengthRowOf(state: SettingsUiState): SettingsRow.MinimumLength? =
        libraryRowsOf(state).filterIsInstance<SettingsRow.MinimumLength>().firstOrNull()

    private fun excludedFoldersRowOf(state: SettingsUiState): SettingsRow.ExcludedFolders? =
        libraryRowsOf(state).filterIsInstance<SettingsRow.ExcludedFolders>().firstOrNull()

    @Test
    fun minimumLength_startsAtTheSavedValue() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = SettingsViewModel(
            emptyLibrary(),
            versionProvider,
            listenRepository(),
            preferencesFake(minDuration = MutableStateFlow(15)),
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(minimumLengthRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.MinimumLength(15))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun minimumLength_followsThePreferenceFlow_includingOff() = runTest(mainDispatcherRule.dispatcher) {
        val minDuration = MutableStateFlow(30)
        val viewModel = SettingsViewModel(
            emptyLibrary(),
            versionProvider,
            listenRepository(),
            preferencesFake(minDuration = minDuration),
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(minimumLengthRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.MinimumLength(30))

            // 0 is "off": the row carries 0, not a missing value.
            minDuration.value = 0
            advanceUntilIdle()
            assertThat(minimumLengthRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.MinimumLength(0))

            minDuration.value = 120
            advanceUntilIdle()
            assertThat(minimumLengthRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.MinimumLength(120))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun choosingALength_savesThatExactValue_foreachOfTheFiveChoices() = runTest(mainDispatcherRule.dispatcher) {
        val preferences = preferencesFake()
        val viewModel = SettingsViewModel(emptyLibrary(), versionProvider, listenRepository(), preferences, onlineArtRepository = mockk(relaxed = true))

        // off, 15 s, 30 s, 1 min, 2 min.
        listOf(0, 15, 30, 60, 120).forEach { seconds ->
            viewModel.onMinDurationSelected(seconds)
            advanceUntilIdle()
            coVerify(exactly = 1) { preferences.setMinDurationSeconds(seconds) }
        }
    }

    @Test
    fun choosingALength_isShownThroughThePreferenceFlow() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = SettingsViewModel(
            emptyLibrary(),
            versionProvider,
            listenRepository(),
            preferencesFake(minDuration = MutableStateFlow(30)),
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(minimumLengthRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.MinimumLength(30))

            // The save goes to the store; the row updates because it follows the flow, not because the VM poked it.
            viewModel.onMinDurationSelected(60)
            advanceUntilIdle()
            assertThat(minimumLengthRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.MinimumLength(60))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun excludedFoldersRow_countsTheSavedFolders() = runTest(mainDispatcherRule.dispatcher) {
        val excluded = MutableStateFlow<Set<String>>(emptySet())
        val viewModel = SettingsViewModel(
            emptyLibrary(),
            versionProvider,
            listenRepository(),
            preferencesFake(excluded = excluded),
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(excludedFoldersRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.ExcludedFolders(0))

            excluded.value = setOf("Music/Rec/")
            advanceUntilIdle()
            assertThat(excludedFoldersRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.ExcludedFolders(1))

            excluded.value = setOf("Music/Rec/", "Podcasts/")
            advanceUntilIdle()
            assertThat(excludedFoldersRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.ExcludedFolders(2))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- i49-b: the volume normalization row in the Audio section, through the replay-gain preference ---

    /** The Audio section's rows; a missing section fails as an assertion, not a NoSuchElementException. */
    private fun audioRowsOf(state: SettingsUiState): List<SettingsRow> {
        val audio = state.sections.firstOrNull { it.title == SettingsSectionTitle.AUDIO }
        assertWithMessage("Audio section").that(audio).isNotNull()
        return audio!!.rows
    }

    private fun volumeNormalizationRowOf(state: SettingsUiState): SettingsRow.VolumeNormalization? =
        audioRowsOf(state).filterIsInstance<SettingsRow.VolumeNormalization>().firstOrNull()

    @Test
    fun volumeNormalization_isTrackBeforeThePreferenceAnswers_notBlankOrAbsent() = runTest(mainDispatcherRule.dispatcher) {
        // The mode flow never answers here: the very first state must already carry TRACK (the default).
        val preferences = mockk<PreferencesRepository> {
            every { minDurationSeconds } returns MutableStateFlow(DEFAULT_MIN_DURATION_SECONDS)
            every { excludedFolders } returns MutableStateFlow(emptySet())
            every { replayGainMode } returns MutableSharedFlow()
            every { autoPlayOnHeadset } returns MutableStateFlow(false)
            every { smartShuffleSimilarity } returns MutableStateFlow(SmartShuffleSimilarity.BALANCED)
            every { themeMode } returns MutableStateFlow(ThemeMode.LIGHT)
            every { onlineSourcesEnabled } returns MutableStateFlow(false)
            every { onlineWifiOnly } returns MutableStateFlow(true)
            every { onlineExplainerShown } returns MutableStateFlow(false)
        }
        val viewModel = SettingsViewModel(emptyLibrary(), versionProvider, listenRepository(), preferences, onlineArtRepository = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(volumeNormalizationRowOf(awaitItem()))
                .isEqualTo(SettingsRow.VolumeNormalization(ReplayGainMode.TRACK))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun volumeNormalization_showsAStoredAlbum() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = SettingsViewModel(
            emptyLibrary(),
            versionProvider,
            listenRepository(),
            preferencesFake(replayGain = MutableStateFlow(ReplayGainMode.ALBUM)),
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(volumeNormalizationRowOf(expectMostRecentItem()))
                .isEqualTo(SettingsRow.VolumeNormalization(ReplayGainMode.ALBUM))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun volumeNormalization_showsAStoredOff() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = SettingsViewModel(
            emptyLibrary(),
            versionProvider,
            listenRepository(),
            preferencesFake(replayGain = MutableStateFlow(ReplayGainMode.OFF)),
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(volumeNormalizationRowOf(expectMostRecentItem()))
                .isEqualTo(SettingsRow.VolumeNormalization(ReplayGainMode.OFF))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun volumeNormalization_followsThePreferenceFlow_throughEachMode() = runTest(mainDispatcherRule.dispatcher) {
        val replayGain = MutableStateFlow(ReplayGainMode.TRACK)
        val viewModel = SettingsViewModel(
            emptyLibrary(),
            versionProvider,
            listenRepository(),
            preferencesFake(replayGain = replayGain),
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(volumeNormalizationRowOf(expectMostRecentItem()))
                .isEqualTo(SettingsRow.VolumeNormalization(ReplayGainMode.TRACK))

            // A later emission from the store updates the row without reopening the screen.
            replayGain.value = ReplayGainMode.ALBUM
            advanceUntilIdle()
            assertThat(volumeNormalizationRowOf(expectMostRecentItem()))
                .isEqualTo(SettingsRow.VolumeNormalization(ReplayGainMode.ALBUM))

            replayGain.value = ReplayGainMode.OFF
            advanceUntilIdle()
            assertThat(volumeNormalizationRowOf(expectMostRecentItem()))
                .isEqualTo(SettingsRow.VolumeNormalization(ReplayGainMode.OFF))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun choosingAMode_savesThatExactMode_forEachOfTheThreeChoices() = runTest(mainDispatcherRule.dispatcher) {
        val preferences = preferencesFake()
        val viewModel = SettingsViewModel(emptyLibrary(), versionProvider, listenRepository(), preferences, onlineArtRepository = mockk(relaxed = true))

        ReplayGainMode.values().forEach { mode ->
            viewModel.onVolumeNormalizationSelected(mode)
            advanceUntilIdle()
            coVerify(exactly = 1) { preferences.setReplayGainMode(mode) }
        }
    }

    @Test
    fun choosingOff_isShownThroughThePreferenceFlow() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = SettingsViewModel(
            emptyLibrary(),
            versionProvider,
            listenRepository(),
            preferencesFake(replayGain = MutableStateFlow(ReplayGainMode.TRACK)),
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(volumeNormalizationRowOf(expectMostRecentItem()))
                .isEqualTo(SettingsRow.VolumeNormalization(ReplayGainMode.TRACK))

            // The save goes to the store; the row updates because it follows the flow, not because the VM poked it.
            viewModel.onVolumeNormalizationSelected(ReplayGainMode.OFF)
            advanceUntilIdle()
            assertThat(volumeNormalizationRowOf(expectMostRecentItem()))
                .isEqualTo(SettingsRow.VolumeNormalization(ReplayGainMode.OFF))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun audioSection_withTheEqualizer_showsTheSavedModeThenTheHeadsetRowThenTheEqualizerRow() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = SettingsViewModel(
                emptyLibrary(),
                versionProvider,
                listenRepository(),
                preferencesFake(replayGain = MutableStateFlow(ReplayGainMode.ALBUM)),
                equalizerAvailable = true,
                onlineArtRepository = mockk(relaxed = true),
            )

            viewModel.uiState.test {
                advanceUntilIdle()
                assertThat(audioRowsOf(expectMostRecentItem())).containsExactly(
                    SettingsRow.VolumeNormalization(ReplayGainMode.ALBUM),
                    SettingsRow.HeadsetAutoPlay(false),
                    SettingsRow.SmartShuffle(SmartShuffleSimilarity.BALANCED),
                    SettingsRow.Equalizer,
                ).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    // --- i51-b: the "play on headphones" row, through the headset auto-play preference ---

    private fun headsetRowOf(state: SettingsUiState): SettingsRow.HeadsetAutoPlay? =
        audioRowsOf(state).filterIsInstance<SettingsRow.HeadsetAutoPlay>().firstOrNull()

    @Test
    fun headsetAutoPlay_isOffBeforeThePreferenceAnswers_notBlankOrAbsent() = runTest(mainDispatcherRule.dispatcher) {
        // Fresh install: the switch flow never answers here, so the very first state must already carry off.
        val preferences = mockk<PreferencesRepository> {
            every { minDurationSeconds } returns MutableStateFlow(DEFAULT_MIN_DURATION_SECONDS)
            every { excludedFolders } returns MutableStateFlow(emptySet())
            every { replayGainMode } returns MutableStateFlow(ReplayGainMode.TRACK)
            every { autoPlayOnHeadset } returns MutableSharedFlow()
            every { smartShuffleSimilarity } returns MutableStateFlow(SmartShuffleSimilarity.BALANCED)
            every { themeMode } returns MutableStateFlow(ThemeMode.LIGHT)
            every { onlineSourcesEnabled } returns MutableStateFlow(false)
            every { onlineWifiOnly } returns MutableStateFlow(true)
            every { onlineExplainerShown } returns MutableStateFlow(false)
        }
        val viewModel = SettingsViewModel(emptyLibrary(), versionProvider, listenRepository(), preferences, onlineArtRepository = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(headsetRowOf(awaitItem())).isEqualTo(SettingsRow.HeadsetAutoPlay(false))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun headsetAutoPlay_showsAStoredOn() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = SettingsViewModel(
            emptyLibrary(),
            versionProvider,
            listenRepository(),
            preferencesFake(autoPlay = MutableStateFlow(true)),
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(headsetRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.HeadsetAutoPlay(true))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun headsetAutoPlay_followsThePreferenceFlow_throughOffAndOn() = runTest(mainDispatcherRule.dispatcher) {
        val autoPlay = MutableStateFlow(false)
        val viewModel = SettingsViewModel(
            emptyLibrary(),
            versionProvider,
            listenRepository(),
            preferencesFake(autoPlay = autoPlay),
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(headsetRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.HeadsetAutoPlay(false))

            // A later emission from the store updates the row without reopening the screen.
            autoPlay.value = true
            advanceUntilIdle()
            assertThat(headsetRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.HeadsetAutoPlay(true))

            autoPlay.value = false
            advanceUntilIdle()
            assertThat(headsetRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.HeadsetAutoPlay(false))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun toggle_fromOff_writesOn_andOnlyTheHeadsetPreference() = runTest(mainDispatcherRule.dispatcher) {
        val preferences = preferencesFake(autoPlay = MutableStateFlow(false))
        val viewModel = SettingsViewModel(emptyLibrary(), versionProvider, listenRepository(), preferences, onlineArtRepository = mockk(relaxed = true))

        viewModel.onHeadsetAutoPlayToggled()
        advanceUntilIdle()

        coVerify(exactly = 1) { preferences.setAutoPlayOnHeadset(true) }
        coVerify(exactly = 0) { preferences.setAutoPlayOnHeadset(false) }
        coVerify(exactly = 0) { preferences.setReplayGainMode(any()) }
        coVerify(exactly = 0) { preferences.setMinDurationSeconds(any()) }
    }

    @Test
    fun toggle_fromOn_writesOff_withNoScreenSubscribed() = runTest(mainDispatcherRule.dispatcher) {
        // Nobody is collecting uiState here, so a toggle that read the screen's state would see the default (off)
        // and wrongly write on. The write must come from the stored value.
        val preferences = preferencesFake(autoPlay = MutableStateFlow(true))
        val viewModel = SettingsViewModel(emptyLibrary(), versionProvider, listenRepository(), preferences, onlineArtRepository = mockk(relaxed = true))

        viewModel.onHeadsetAutoPlayToggled()
        advanceUntilIdle()

        coVerify(exactly = 1) { preferences.setAutoPlayOnHeadset(false) }
        coVerify(exactly = 0) { preferences.setAutoPlayOnHeadset(true) }
    }

    @Test
    fun toggle_isShownThroughThePreferenceFlow_offThenOnThenOff() = runTest(mainDispatcherRule.dispatcher) {
        val preferences = preferencesFake(autoPlay = MutableStateFlow(false))
        val viewModel = SettingsViewModel(emptyLibrary(), versionProvider, listenRepository(), preferences, onlineArtRepository = mockk(relaxed = true))

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(headsetRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.HeadsetAutoPlay(false))

            // The save goes to the store; the row updates because it follows the flow, not because the VM poked it.
            viewModel.onHeadsetAutoPlayToggled()
            advanceUntilIdle()
            assertThat(headsetRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.HeadsetAutoPlay(true))

            // Second tap reads the value the first tap saved, and flips it back.
            viewModel.onHeadsetAutoPlayToggled()
            advanceUntilIdle()
            assertThat(headsetRowOf(expectMostRecentItem())).isEqualTo(SettingsRow.HeadsetAutoPlay(false))

            coVerify(exactly = 1) { preferences.setAutoPlayOnHeadset(true) }
            coVerify(exactly = 1) { preferences.setAutoPlayOnHeadset(false) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- i67-b: the smart shuffle "how similar" row, through the similarity preference ---

    private fun smartShuffleRowOf(state: SettingsUiState): SettingsRow.SmartShuffle? =
        audioRowsOf(state).filterIsInstance<SettingsRow.SmartShuffle>().firstOrNull()

    @Test
    fun smartShuffle_isBalancedBeforeThePreferenceAnswers_notBlankOrAbsent() = runTest(mainDispatcherRule.dispatcher) {
        // The similarity flow never answers here: the very first state must already carry BALANCED (the default).
        val preferences = mockk<PreferencesRepository> {
            every { minDurationSeconds } returns MutableStateFlow(DEFAULT_MIN_DURATION_SECONDS)
            every { excludedFolders } returns MutableStateFlow(emptySet())
            every { replayGainMode } returns MutableStateFlow(ReplayGainMode.TRACK)
            every { autoPlayOnHeadset } returns MutableStateFlow(false)
            every { smartShuffleSimilarity } returns MutableSharedFlow()
            every { themeMode } returns MutableStateFlow(ThemeMode.LIGHT)
            every { onlineSourcesEnabled } returns MutableStateFlow(false)
            every { onlineWifiOnly } returns MutableStateFlow(true)
            every { onlineExplainerShown } returns MutableStateFlow(false)
        }
        val viewModel = SettingsViewModel(emptyLibrary(), versionProvider, listenRepository(), preferences, onlineArtRepository = mockk(relaxed = true))

        viewModel.uiState.test {
            assertThat(smartShuffleRowOf(awaitItem()))
                .isEqualTo(SettingsRow.SmartShuffle(SmartShuffleSimilarity.BALANCED))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun smartShuffle_showsAStoredLevel_strictAndFree() = runTest(mainDispatcherRule.dispatcher) {
        listOf(SmartShuffleSimilarity.STRICT, SmartShuffleSimilarity.FREE).forEach { level ->
            val viewModel = SettingsViewModel(
                emptyLibrary(),
                versionProvider,
                listenRepository(),
                preferencesFake(similarity = MutableStateFlow(level)),
                onlineArtRepository = mockk(relaxed = true),
            )

            viewModel.uiState.test {
                advanceUntilIdle()
                assertWithMessage("row for $level")
                    .that(smartShuffleRowOf(expectMostRecentItem()))
                    .isEqualTo(SettingsRow.SmartShuffle(level))
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Test
    fun smartShuffle_followsThePreferenceFlow_asTheStoreEmitsNewValues() = runTest(mainDispatcherRule.dispatcher) {
        val similarity = MutableStateFlow(SmartShuffleSimilarity.BALANCED)
        val viewModel = SettingsViewModel(
            emptyLibrary(),
            versionProvider,
            listenRepository(),
            preferencesFake(similarity = similarity),
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(smartShuffleRowOf(expectMostRecentItem()))
                .isEqualTo(SettingsRow.SmartShuffle(SmartShuffleSimilarity.BALANCED))

            // A later emission from the store updates the row without reopening the screen.
            similarity.value = SmartShuffleSimilarity.FREE
            advanceUntilIdle()
            assertThat(smartShuffleRowOf(expectMostRecentItem()))
                .isEqualTo(SettingsRow.SmartShuffle(SmartShuffleSimilarity.FREE))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun choosingALevel_savesThatExactLevel_forEachOfTheThreeChoices() = runTest(mainDispatcherRule.dispatcher) {
        val preferences = preferencesFake()
        val viewModel = SettingsViewModel(emptyLibrary(), versionProvider, listenRepository(), preferences, onlineArtRepository = mockk(relaxed = true))

        SmartShuffleSimilarity.values().forEach { level ->
            viewModel.onSmartShuffleSimilarityChosen(level)
            advanceUntilIdle()
            coVerify(exactly = 1) { preferences.setSmartShuffleSimilarity(level) }
        }
    }

    @Test
    fun choosingALevel_isShownThroughThePreferenceFlow() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = SettingsViewModel(
            emptyLibrary(),
            versionProvider,
            listenRepository(),
            preferencesFake(similarity = MutableStateFlow(SmartShuffleSimilarity.BALANCED)),
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(smartShuffleRowOf(expectMostRecentItem()))
                .isEqualTo(SettingsRow.SmartShuffle(SmartShuffleSimilarity.BALANCED))

            // The save goes to the store; the row updates because it follows the flow, not because the VM poked it.
            viewModel.onSmartShuffleSimilarityChosen(SmartShuffleSimilarity.STRICT)
            advanceUntilIdle()
            assertThat(smartShuffleRowOf(expectMostRecentItem()))
                .isEqualTo(SettingsRow.SmartShuffle(SmartShuffleSimilarity.STRICT))
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- i98: "Copy device info" text from the saved settings ---

    private val fakeDevice = com.fadhli.sonata.diagnostics.DeviceInfo(
        versionName = "0.2.31",
        versionCode = 131L,
        databaseVersion = 5,
        manufacturer = "samsung",
        model = "SM-A525F",
        androidRelease = "14",
        sdkInt = 34,
    )

    @Test
    fun deviceInfoReport_carriesTheSavedSettingsAndTheDeviceFromTheProvider() = runTest(mainDispatcherRule.dispatcher) {
        val library = mockk<MediaLibraryRepository> { every { tracks() } returns flowOf(fakeTracks(7)) }
        val viewModel = SettingsViewModel(
            library,
            versionProvider,
            listenRepository(),
            preferencesFake(
                minDuration = MutableStateFlow(60),
                excluded = MutableStateFlow(setOf("/storage/emulated/0/Secret", "/storage/emulated/0/Podcasts")),
                replayGain = MutableStateFlow(ReplayGainMode.ALBUM),
                similarity = MutableStateFlow(SmartShuffleSimilarity.FREE),
            ),
            deviceInfoProvider = com.fadhli.sonata.diagnostics.DeviceInfoProvider { fakeDevice },
            onlineArtRepository = mockk(relaxed = true),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            expectMostRecentItem()
            assertThat(viewModel.deviceInfoReport()).isEqualTo(
                """
                Sonata 0.2.31 (131)
                Database: v5
                Phone: samsung SM-A525F
                Android: 14 (API 34)
                Tracks found: 7
                ReplayGain: ALBUM
                Minimum length: 60 s
                Excluded folders: 2
                Smart shuffle: FREE
                """.trimIndent(),
            )
            assertThat(viewModel.deviceInfoReport()).doesNotContain("Secret")
            assertThat(viewModel.deviceInfoReport()).doesNotContain("Title")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deviceInfoReport_beforeTheLibraryAnswers_showsAQuestionMarkForTheCount() = runTest(mainDispatcherRule.dispatcher) {
        val library = mockk<MediaLibraryRepository> { every { tracks() } returns MutableSharedFlow() }
        val viewModel = SettingsViewModel(
            library,
            versionProvider,
            listenRepository(),
            preferencesFake(),
            deviceInfoProvider = com.fadhli.sonata.diagnostics.DeviceInfoProvider { fakeDevice },
            onlineArtRepository = mockk(relaxed = true),
        )
        viewModel.uiState.test {
            advanceUntilIdle()
            expectMostRecentItem()
            assertThat(viewModel.deviceInfoReport()).contains("Tracks found: ?")
            cancelAndIgnoreRemainingEvents()
        }
    }
}
