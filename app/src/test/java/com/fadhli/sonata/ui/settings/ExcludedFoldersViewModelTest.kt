package com.fadhli.sonata.ui.settings

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * [ExcludedFoldersViewModel] (i50-b): the Excluded folders screen's folders, derived from the UNFILTERED library
 * ([MediaLibraryRepository.allTracks]), with song counts, sorted by path, the saved exclusions reflected, and
 * toggles saved at once. Written first (TDD).
 *
 * [MediaLibraryRepository.tracks] is deliberately NOT stubbed anywhere in this file: the screen must read
 * `allTracks()`, so a call to the filtered list fails the test loudly.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExcludedFoldersViewModelTest {

    // viewModelScope.launch (the toggle saves) must run on the same scheduler as runTest; see MainDispatcherRule.
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    init {
        mockkStatic(Uri::class)
    }

    private fun track(id: Long, folder: String): Track = Track(
        id = id,
        title = "Song $id",
        artist = "Artist $id",
        artistId = 10L + id,
        album = "Album $id",
        albumId = 100L + id,
        durationMs = 180_000L,
        trackNumber = id.toInt(),
        dateAddedSeconds = 1_234_567_890L + id,
        contentUri = mockk<Uri>(),
        albumArtUri = mockk<Uri>(),
        folder = folder,
    )

    private fun library(vararg tracks: Track): MediaLibraryRepository = mockk {
        every { allTracks() } returns flowOf(tracks.toList())
    }

    /**
     * A stateful preferences fake: [excluded] is what the screen follows, and the add/remove setters write through
     * to it, as DataStore would.
     */
    private fun preferences(
        excluded: MutableStateFlow<Set<String>> = MutableStateFlow(emptySet()),
    ): PreferencesRepository = mockk {
        every { excludedFolders } returns excluded
        coEvery { addExcludedFolder(any()) } answers { excluded.value = excluded.value + firstArg<String>() }
        coEvery { removeExcludedFolder(any()) } answers { excluded.value = excluded.value - firstArg<String>() }
    }

    private fun row(folder: String, songCount: Int, isExcluded: Boolean, canExclude: Boolean = true) =
        ExcludedFolderRow(folder = folder, songCount = songCount, isExcluded = isExcluded, canExclude = canExclude)

    /** The folders of a Loaded state; a Loading state fails as an assertion, not a cast exception. */
    private fun loadedFolders(state: ExcludedFoldersUiState): List<ExcludedFolderRow> {
        assertWithMessage("Loaded state").that(state).isInstanceOf(ExcludedFoldersUiState.Loaded::class.java)
        return (state as ExcludedFoldersUiState.Loaded).folders
    }

    private fun rowFor(state: ExcludedFoldersUiState, folder: String): ExcludedFolderRow {
        val found = loadedFolders(state).firstOrNull { it.folder == folder }
        assertWithMessage("row for folder \"$folder\"").that(found).isNotNull()
        return found!!
    }

    @Test
    fun uiState_isLoading_untilTheUnfilteredLibraryAnswers() = runTest(mainDispatcherRule.dispatcher) {
        // Never emits: the library has not answered, so the screen shows Loading, not an empty list.
        val answer = MutableSharedFlow<List<Track>>()
        val repository = mockk<MediaLibraryRepository> {
            every { allTracks() } returns answer
        }
        val viewModel = ExcludedFoldersViewModel(repository, preferences())

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(ExcludedFoldersUiState.Loading)
            advanceUntilIdle()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun folders_areGroupedByFolder_withSongCounts_sortedByPath() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = ExcludedFoldersViewModel(
            library(
                track(1, "Podcasts/"),
                track(2, "Podcasts/"),
                track(3, "Podcasts/"),
                track(4, "Music/Rec/"),
                track(5, "Music/Rec/"),
                track(6, "Download/"),
            ),
            preferences(),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(loadedFolders(expectMostRecentItem())).containsExactly(
                row("Download/", 1, isExcluded = false),
                row("Music/Rec/", 2, isExcluded = false),
                row("Podcasts/", 3, isExcluded = false),
            ).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun savedExcludedFolders_areReflectedAsExcluded() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = ExcludedFoldersViewModel(
            library(track(1, "Podcasts/"), track(2, "Music/Rec/")),
            preferences(MutableStateFlow(setOf("Podcasts/"))),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            val folders = loadedFolders(expectMostRecentItem())
            assertThat(folders).containsExactly(
                row("Music/Rec/", 1, isExcluded = false),
                row("Podcasts/", 1, isExcluded = true),
            ).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun savedExcludedFolderWithNoTracksLeft_isStillListed_withZeroSongs() = runTest(mainDispatcherRule.dispatcher) {
        // "Old/" was excluded earlier; its tracks are gone from the phone. It must still show so it can be un-excluded.
        val viewModel = ExcludedFoldersViewModel(
            library(track(1, "Music/Rec/")),
            preferences(MutableStateFlow(setOf("Old/"))),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(loadedFolders(expectMostRecentItem())).containsExactly(
                row("Music/Rec/", 1, isExcluded = false),
                row("Old/", 0, isExcluded = true),
            ).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun emptyLibrary_isLoaded_withNoFolders() = runTest(mainDispatcherRule.dispatcher) {
        // An empty state line on screen, not a crash and not Loading forever.
        val viewModel = ExcludedFoldersViewModel(library(), preferences())

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(loadedFolders(expectMostRecentItem())).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun emptyLibrary_stillListsASavedExclusion_atZero() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = ExcludedFoldersViewModel(
            library(),
            preferences(MutableStateFlow(setOf("Old/"))),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(loadedFolders(expectMostRecentItem())).containsExactly(
                row("Old/", 0, isExcluded = true),
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun rootFolder_isListed_withItsCount_andCannotBeExcluded() = runTest(mainDispatcherRule.dispatcher) {
        // Root ("") is shown as "/ (storage root)" by the composable. Excluding it is not offered: a blank
        // exclusion is ignored by the filter (i50-a), so the row must not look toggleable.
        val viewModel = ExcludedFoldersViewModel(
            library(track(1, ""), track(2, ""), track(3, "Music/")),
            preferences(),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(loadedFolders(expectMostRecentItem())).containsExactly(
                row("", 2, isExcluded = false, canExclude = false),
                row("Music/", 1, isExcluded = false, canExclude = true),
            ).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun rootFolder_toggleIsIgnored_andSavesNothing() = runTest(mainDispatcherRule.dispatcher) {
        val preferences = preferences()
        val viewModel = ExcludedFoldersViewModel(library(track(1, "")), preferences)

        viewModel.onFolderExcludedChange("", true)
        advanceUntilIdle()

        coVerify(exactly = 0) { preferences.addExcludedFolder(any()) }
        coVerify(exactly = 0) { preferences.removeExcludedFolder(any()) }
    }

    @Test
    fun toggleOn_savesTheFolder_atOnce() = runTest(mainDispatcherRule.dispatcher) {
        val preferences = preferences()
        val viewModel = ExcludedFoldersViewModel(library(track(1, "Podcasts/")), preferences)

        viewModel.onFolderExcludedChange("Podcasts/", true)
        advanceUntilIdle()

        coVerify(exactly = 1) { preferences.addExcludedFolder("Podcasts/") }
        coVerify(exactly = 0) { preferences.removeExcludedFolder(any()) }
    }

    @Test
    fun toggleOff_removesTheFolder() = runTest(mainDispatcherRule.dispatcher) {
        val preferences = preferences(MutableStateFlow(setOf("Podcasts/")))
        val viewModel = ExcludedFoldersViewModel(library(track(1, "Podcasts/")), preferences)

        viewModel.onFolderExcludedChange("Podcasts/", false)
        advanceUntilIdle()

        coVerify(exactly = 1) { preferences.removeExcludedFolder("Podcasts/") }
        coVerify(exactly = 0) { preferences.addExcludedFolder(any()) }
    }

    @Test
    fun toggle_isReflectedInTheRows_atOnce() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = ExcludedFoldersViewModel(
            library(track(1, "Podcasts/")),
            preferences(MutableStateFlow(emptySet())),
        )

        viewModel.uiState.test {
            advanceUntilIdle()
            assertThat(rowFor(expectMostRecentItem(), "Podcasts/").isExcluded).isFalse()

            viewModel.onFolderExcludedChange("Podcasts/", true)
            advanceUntilIdle()
            assertThat(rowFor(expectMostRecentItem(), "Podcasts/").isExcluded).isTrue()

            viewModel.onFolderExcludedChange("Podcasts/", false)
            advanceUntilIdle()
            assertThat(rowFor(expectMostRecentItem(), "Podcasts/").isExcluded).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
