package com.fadhli.sonata.playback

import androidx.media3.common.Player
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The pure rule behind the queue's HISTORY section: which media-item transitions
 * push the outgoing track onto the history. The listener glue in
 * [PlaybackController] (reading the outgoing track from state, calling this) needs a
 * real MediaController and is not covered here.
 */
class PlaybackHistoryTest {

    private fun item(id: Long) =
        QueueItem(trackId = id, title = "T$id", artist = "A$id", album = "Al", artworkUri = null)

    private val auto = Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
    private val seek = Player.MEDIA_ITEM_TRANSITION_REASON_SEEK
    private val repeat = Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
    private val playlistChanged = Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED

    @Test
    fun `the outgoing track goes on the front`() {
        val result = pushHistory(emptyList(), outgoing = item(1), incoming = item(2), reason = auto)
        assertThat(result).containsExactly(item(1))
    }

    @Test
    fun `history is most recent first`() {
        val first = pushHistory(emptyList(), item(1), item(2), auto)
        val second = pushHistory(first, item(2), item(3), auto)
        assertThat(second).containsExactly(item(2), item(1)).inOrder()
    }

    @Test
    fun `no outgoing track adds nothing`() {
        val before = listOf(item(9))
        assertThat(pushHistory(before, outgoing = null, incoming = item(1), reason = playlistChanged))
            .isEqualTo(before)
    }

    @Test
    fun `a repeat loop adds nothing`() {
        val before = listOf(item(9))
        assertThat(pushHistory(before, item(1), item(1), repeat)).isEqualTo(before)
    }

    @Test
    fun `landing on the same track again adds nothing whatever the reason`() {
        val before = listOf(item(9))
        assertThat(pushHistory(before, item(1), item(1), playlistChanged)).isEqualTo(before)
        assertThat(pushHistory(before, item(1), item(1), seek)).isEqualTo(before)
    }

    @Test
    fun `a repeat reason adds nothing even if the incoming track differs`() {
        val before = listOf(item(9))
        assertThat(pushHistory(before, item(1), item(2), repeat)).isEqualTo(before)
    }

    @Test
    fun `the queue running out still records the last track`() {
        val result = pushHistory(emptyList(), outgoing = item(4), incoming = null, reason = auto)
        assertThat(result).containsExactly(item(4))
    }

    @Test
    fun `seek and playlist changes to another track are recorded`() {
        assertThat(pushHistory(emptyList(), item(1), item(2), seek)).containsExactly(item(1))
        assertThat(pushHistory(emptyList(), item(1), item(2), playlistChanged)).containsExactly(item(1))
    }

    @Test
    fun `going back and forth keeps an honest log`() {
        val a = pushHistory(emptyList(), item(1), item(2), auto)
        val b = pushHistory(a, item(2), item(1), seek)
        val c = pushHistory(b, item(1), item(2), auto)
        assertThat(c).containsExactly(item(1), item(2), item(1)).inOrder()
    }

    @Test
    fun `the cap drops the oldest entries`() {
        var history = emptyList<QueueItem>()
        for (id in 1L..5L) history = pushHistory(history, item(id), item(id + 1), auto, cap = 3)
        assertThat(history).containsExactly(item(5), item(4), item(3)).inOrder()
    }

    @Test
    fun `the default cap is 50`() {
        assertThat(HISTORY_CAP).isEqualTo(50)
        var history = emptyList<QueueItem>()
        for (id in 1L..60L) history = pushHistory(history, item(id), item(id + 1), auto)
        assertThat(history).hasSize(50)
        assertThat(history.first()).isEqualTo(item(60))
        assertThat(history.last()).isEqualTo(item(11))
    }

    @Test
    fun `the input list is not mutated`() {
        val before = listOf(item(9))
        pushHistory(before, item(1), item(2), auto)
        assertThat(before).containsExactly(item(9))
    }
}
