package com.fadhli.sonata.playback

import android.content.Context
import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Test

/**
 * The "most played" count hook. [PlaybackController.playQueue] with
 * `countAsUserPick = true` reports the track the user tapped through
 * [PlaybackController.onUserPick]; nothing else reports a pick.
 *
 * These run disconnected, with no real MediaController, on purpose: the pick
 * is reported before the controller check, so a tap made before connect()
 * still counts exactly once. Auto-advance, smart-shuffle top-ups, play-all
 * shuffle, play-next and add-to-queue must never report a pick.
 */
class PlaybackControllerUserPickTest {

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun newDisconnectedController() = PlaybackController(
        context = mockk<Context>(relaxed = true),
        preferencesRepository = mockk<PreferencesRepository>(relaxed = true),
        scope = CoroutineScope(UnconfinedTestDispatcher()),
    )

    // --- countAsUserPick = true ---

    @Test
    fun `a counted tap reports the tapped track exactly once, even while disconnected`() {
        val controller = newDisconnectedController()
        val tracks = fakeTracks(3)
        val picks = mutableListOf<Track>()
        controller.onUserPick = { picks.add(it) }

        controller.playQueue(tracks, startIndex = 1, countAsUserPick = true)

        assertThat(picks).containsExactly(tracks[1])
    }

    @Test
    fun `a start index past the end reports the clamped last track`() {
        val controller = newDisconnectedController()
        val tracks = fakeTracks(3)
        val picks = mutableListOf<Track>()
        controller.onUserPick = { picks.add(it) }

        controller.playQueue(tracks, startIndex = 99, countAsUserPick = true)

        assertThat(picks).containsExactly(tracks[2])
    }

    @Test
    fun `a negative start index reports the clamped first track`() {
        val controller = newDisconnectedController()
        val tracks = fakeTracks(3)
        val picks = mutableListOf<Track>()
        controller.onUserPick = { picks.add(it) }

        controller.playQueue(tracks, startIndex = -4, countAsUserPick = true)

        assertThat(picks).containsExactly(tracks[0])
    }

    @Test
    fun `a counted tap on an empty list reports nothing`() {
        val controller = newDisconnectedController()
        val picks = mutableListOf<Track>()
        controller.onUserPick = { picks.add(it) }

        controller.playQueue(emptyList(), startIndex = 0, countAsUserPick = true)

        assertThat(picks).isEmpty()
    }

    @Test
    fun `a counted tap with no onUserPick callback set does not crash`() {
        val controller = newDisconnectedController()
        controller.onUserPick = null

        controller.playQueue(fakeTracks(2), startIndex = 0, countAsUserPick = true)

        assertThat(controller.state.value).isEqualTo(PlaybackUiState.DISCONNECTED)
    }

    // --- countAsUserPick = false (default) ---

    @Test
    fun `the default countAsUserPick never reports a pick`() {
        val controller = newDisconnectedController()
        val picks = mutableListOf<Track>()
        controller.onUserPick = { picks.add(it) }

        controller.playQueue(fakeTracks(3), startIndex = 1)

        assertThat(picks).isEmpty()
    }

    @Test
    fun `an explicit countAsUserPick of false never reports a pick`() {
        val controller = newDisconnectedController()
        val picks = mutableListOf<Track>()
        controller.onUserPick = { picks.add(it) }

        controller.playQueue(fakeTracks(3), startIndex = 1, countAsUserPick = false)

        assertThat(picks).isEmpty()
    }

    // --- other entry points never report a pick ---

    @Test
    fun `playQueueShuffled never reports a pick`() {
        val controller = newDisconnectedController()
        val picks = mutableListOf<Track>()
        controller.onUserPick = { picks.add(it) }

        controller.playQueueShuffled(fakeTracks(3))

        assertThat(picks).isEmpty()
    }

    @Test
    fun `playNext never reports a pick`() {
        val controller = newDisconnectedController()
        val picks = mutableListOf<Track>()
        controller.onUserPick = { picks.add(it) }

        controller.playNext(fakeTracks(1).single())

        assertThat(picks).isEmpty()
    }

    @Test
    fun `addToQueue never reports a pick`() {
        val controller = newDisconnectedController()
        val picks = mutableListOf<Track>()
        controller.onUserPick = { picks.add(it) }

        controller.addToQueue(fakeTracks(1).single())

        assertThat(picks).isEmpty()
    }

    // --- fixtures ---

    private fun fakeTracks(count: Int): List<Track> = (0 until count).map { index ->
        Track(
            id = index.toLong(),
            title = "Track $index",
            artist = "Artist",
            artistId = 1L,
            album = "Album",
            albumId = 1L,
            durationMs = 180_000L,
            trackNumber = null,
            dateAddedSeconds = 0L,
            contentUri = mockk<Uri>(relaxed = true),
            albumArtUri = mockk<Uri>(relaxed = true),
        )
    }
}
