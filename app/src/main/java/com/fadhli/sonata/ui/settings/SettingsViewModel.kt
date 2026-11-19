package com.fadhli.sonata.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.library.DEFAULT_MIN_DURATION_SECONDS
import com.fadhli.sonata.diagnostics.DeviceInfoProvider
import com.fadhli.sonata.diagnostics.SettingsSnapshot
import com.fadhli.sonata.diagnostics.formatDeviceInfoReport
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.online.OnlineArtRepository
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.fadhli.sonata.data.prefs.ThemeMode
import com.fadhli.sonata.playback.ReplayGainMode
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Drives [SettingsUiState] (i15-a, i52). The About rows come from [versionProvider], synchronously, so they are
 * already there on the first state. The track count follows [MediaLibraryRepository.tracks] live (its
 * ContentObserver re-emits on MediaStore changes); until the library answers it is null, the loading
 * placeholder, not 0. The listened-plays count follows [ListenRepository.listenedCount] the same way.
 *
 * The two library filter rows (i50-b) follow the saved minimum length and excluded folders, so a value chosen
 * in a sheet or on the Excluded folders screen shows up here as soon as the store has it.
 *
 * The Audio section's volume normalization row (i49-b) follows [PreferencesRepository.replayGainMode]. It shows
 * TRACK (the default) until the store answers, never a blank; a choice in its sheet is saved through
 * [onVolumeNormalizationSelected] and shows up when the store emits it.
 *
 * The Audio section's "play on headphones" row (i51-b) follows [PreferencesRepository.autoPlayOnHeadset] the same
 * way: off until the store answers. [onHeadsetAutoPlayToggled] writes the opposite of the stored value.
 *
 * The Audio section's "smart shuffle" row (i67-b) follows [PreferencesRepository.smartShuffleSimilarity] the same
 * way: balanced (the default) until the store answers. [onSmartShuffleSimilarityChosen] saves the sheet's choice.
 *
 * The Online section (i116-b) follows the Online sources switch and Wi-Fi only. The first turn-on opens the explainer
 * ([SettingsUiState.onlineExplainerShowing]); its "Turn on" saves the one-time flag and the switch, its "Cancel" saves
 * nothing. Turning off is at once and deletes nothing. "Clear online data" calls [OnlineArtRepository.clearOnlineData]
 * and then emits [onlineDataCleared] once, for the snackbar.
 */
class SettingsViewModel(
    mediaLibraryRepository: MediaLibraryRepository,
    versionProvider: VersionProvider,
    listenRepository: ListenRepository,
    private val preferencesRepository: PreferencesRepository,
    equalizerAvailable: Boolean = false,
    private val deviceInfoProvider: DeviceInfoProvider = DeviceInfoProvider { error("no device info provider") },
    private val onlineArtRepository: OnlineArtRepository,
) : ViewModel() {

    private val version: AppVersion = versionProvider.appVersion()

    /** The explainer's open flag: screen state, not a preference. The one-time "shown" flag is saved separately. */
    private val onlineExplainerOpen = MutableStateFlow(false)

    /**
     * Serializes the Online sources taps, as the headset toggle does: a second tap reads what the first one saved,
     * so a double tap cannot write the same value twice or skip the explainer.
     */
    private val onlineToggleLock = Mutex()

    private val _onlineDataCleared = Channel<Unit>(Channel.BUFFERED)

    /** One-shot: emitted once "Clear online data" has finished, so the snackbar never reports a clear still running. */
    val onlineDataCleared: Flow<Unit> = _onlineDataCleared.receiveAsFlow()

    /**
     * Switch tap (i116-b). Reads the stored values at tap time. On -> off at once. Off -> on at once when the explainer
     * was shown before; otherwise the explainer opens first and nothing is saved yet.
     */
    fun onOnlineSourcesToggled() {
        viewModelScope.launch {
            onlineToggleLock.withLock {
                when {
                    preferencesRepository.onlineSourcesEnabled.first() ->
                        preferencesRepository.setOnlineSourcesEnabled(false)
                    preferencesRepository.onlineExplainerShown.first() ->
                        preferencesRepository.setOnlineSourcesEnabled(true)
                    else -> onlineExplainerOpen.value = true
                }
            }
        }
    }

    /** The explainer's "Turn on" (i116-b): the one-time flag and the switch are saved; the explainer closes. */
    fun onOnlineExplainerConfirmed() {
        onlineExplainerOpen.value = false
        viewModelScope.launch {
            onlineToggleLock.withLock {
                preferencesRepository.setOnlineExplainerShown(true)
                preferencesRepository.setOnlineSourcesEnabled(true)
            }
        }
    }

    /** The explainer's "Cancel" (i116-b): the switch stays off, nothing is saved. */
    fun onOnlineExplainerDismissed() {
        onlineExplainerOpen.value = false
    }

    /**
     * Wi-Fi only tap (i116-b). Ignored while Online sources is off (the row is disabled); otherwise flips the stored
     * value.
     */
    fun onOnlineWifiOnlyToggled() {
        viewModelScope.launch {
            onlineToggleLock.withLock {
                if (!preferencesRepository.onlineSourcesEnabled.first()) return@withLock
                preferencesRepository.setOnlineWifiOnly(!preferencesRepository.onlineWifiOnly.first())
            }
        }
    }

    /** The "Clear online data" confirmation's confirm (i116-b): clears, then emits [onlineDataCleared] once. */
    fun onClearOnlineDataConfirmed() {
        viewModelScope.launch {
            onlineArtRepository.clearOnlineData()
            _onlineDataCleared.send(Unit)
        }
    }

    /**
     * The "Copy device info" text (i98): device block plus the settings currently shown. Built from the latest
     * [uiState] (the screen collects it), so it matches what the rows show. Counts only; no paths or titles.
     */
    fun deviceInfoReport(): String {
        val rows = uiState.value.sections.flatMap { it.rows }
        return formatDeviceInfoReport(
            deviceInfoProvider.deviceInfo(),
            SettingsSnapshot(
                trackCount = rows.filterIsInstance<SettingsRow.TrackCount>().firstOrNull()?.count,
                replayGainMode = rows.filterIsInstance<SettingsRow.VolumeNormalization>().firstOrNull()?.mode
                    ?: ReplayGainMode.TRACK,
                minDurationSeconds = rows.filterIsInstance<SettingsRow.MinimumLength>().firstOrNull()?.seconds
                    ?: DEFAULT_MIN_DURATION_SECONDS,
                excludedFolderCount = rows.filterIsInstance<SettingsRow.ExcludedFolders>().firstOrNull()?.count ?: 0,
                smartShuffleSimilarity = rows.filterIsInstance<SettingsRow.SmartShuffle>().firstOrNull()?.similarity
                    ?: SmartShuffleSimilarity.BALANCED,
            ),
        )
    }

    /** Saves the Theme chosen in Settings > Appearance (i125-b); the live theme follows the stored value. */
    fun onThemeModeSelected(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    /** Saves the ReplayGain mode chosen in the volume normalization sheet (i49-b). */
    fun onVolumeNormalizationSelected(mode: ReplayGainMode) {
        viewModelScope.launch { preferencesRepository.setReplayGainMode(mode) }
    }

    /**
     * Serializes headset toggles: a second tap waits for the first write to land, so it reads the value the first
     * tap saved instead of the stale one (a double tap must not write the same value twice).
     */
    private val headsetToggleLock = Mutex()

    /**
     * Flips the headset auto-play preference (i51-b): reads the stored value at tap time (not the UI state, which
     * may lag a write in flight) and writes the opposite.
     */
    fun onHeadsetAutoPlayToggled() {
        viewModelScope.launch {
            headsetToggleLock.withLock {
                val current = preferencesRepository.autoPlayOnHeadset.first()
                preferencesRepository.setAutoPlayOnHeadset(!current)
            }
        }
    }

    /**
     * Saves the smart shuffle "how similar" level chosen in its sheet (i67-b). The row follows
     * [PreferencesRepository.smartShuffleSimilarity], so the new value shows when the store emits it. The value is
     * read at each smart-shuffle pick, so it applies from the next top-up.
     */
    fun onSmartShuffleSimilarityChosen(level: SmartShuffleSimilarity) {
        viewModelScope.launch { preferencesRepository.setSmartShuffleSimilarity(level) }
    }

    /** Saves the minimum track length (seconds, 0 = off) chosen in the minimum-length sheet. */
    fun onMinDurationSelected(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setMinDurationSeconds(seconds) }
    }

    private val trackCount: Flow<Int?> = mediaLibraryRepository.tracks()
        .map<_, Int?> { tracks -> tracks.size }
        .onStart { emit(null) }

    private val listenedCount: Flow<Int?> = listenRepository.listenedCount()
        .map<_, Int?> { count -> count }
        .onStart { emit(null) }

    // Eleven inputs: past the typed 5-flow combine overloads, so the vararg overload (values in an array), as in
    // LibraryViewModel.
    val uiState: StateFlow<SettingsUiState> = combine(
        trackCount,
        listenedCount,
        preferencesRepository.minDurationSeconds,
        preferencesRepository.excludedFolders,
        preferencesRepository.replayGainMode,
        preferencesRepository.autoPlayOnHeadset,
        preferencesRepository.smartShuffleSimilarity,
        preferencesRepository.onlineSourcesEnabled,
        preferencesRepository.onlineWifiOnly,
        onlineExplainerOpen,
        preferencesRepository.themeMode,
    ) { values ->
        val tracks = values[0] as Int?
        val listened = values[1] as Int?
        val minDuration = values[2] as Int
        @Suppress("UNCHECKED_CAST")
        val excluded = values[3] as Set<String>
        val replayGain = values[4] as ReplayGainMode
        val autoPlay = values[5] as Boolean
        val similarity = values[6] as SmartShuffleSimilarity
        val onlineOn = values[7] as Boolean
        val onlineWifi = values[8] as Boolean
        val explainerOpen = values[9] as Boolean
        val theme = values[10] as ThemeMode
        SettingsUiState(
            sections = buildSettingsSections(
                version = version,
                trackCount = tracks,
                listenedCount = listened,
                equalizerAvailable = equalizerAvailable,
                minDurationSeconds = minDuration,
                excludedFolderCount = excluded.size,
                replayGainMode = replayGain,
                headsetAutoPlay = autoPlay,
                smartShuffleSimilarity = similarity,
                onlineSourcesEnabled = onlineOn,
                onlineWifiOnly = onlineWifi,
                themeMode = theme,
            ),
            onlineExplainerShowing = explainerOpen,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(
            sections = buildSettingsSections(
                version,
                trackCount = null,
                listenedCount = null,
                equalizerAvailable = equalizerAvailable,
                minDurationSeconds = DEFAULT_MIN_DURATION_SECONDS,
                excludedFolderCount = 0,
                replayGainMode = ReplayGainMode.TRACK,
                headsetAutoPlay = false,
                smartShuffleSimilarity = SmartShuffleSimilarity.BALANCED,
            ),
        ),
    )

    class Factory(
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val versionProvider: VersionProvider,
        private val listenRepository: ListenRepository,
        private val preferencesRepository: PreferencesRepository,
        private val equalizerAvailable: Boolean = false,
        private val deviceInfoProvider: DeviceInfoProvider = DeviceInfoProvider { error("no device info provider") },
        private val onlineArtRepository: OnlineArtRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return SettingsViewModel(
                mediaLibraryRepository,
                versionProvider,
                listenRepository,
                preferencesRepository,
                equalizerAvailable,
                deviceInfoProvider,
                onlineArtRepository,
            ) as T
        }
    }
}
