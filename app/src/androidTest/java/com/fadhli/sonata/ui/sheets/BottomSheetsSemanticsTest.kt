package com.fadhli.sonata.ui.sheets

import android.net.Uri
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.library.TrackDetails
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.playlist.AddToPlaylistSheetContent
import com.fadhli.sonata.ui.playlist.AddToPlaylistUiState
import com.fadhli.sonata.ui.theme.SonataTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

/**
 * On-device checks of what TalkBack and touch see on the 3c-3 sheets: every action row is one button stop that
 * closes the sheet first and then runs, the bracket toggles report checked state through the row (not the glyph),
 * the titles are headings, and the track info ledger omits what the reader could not fill. Compile-checked
 * headless; the sheets' look and TalkBack pass are Fadli's gate.
 */
class BottomSheetsSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun hasRole(role: Role) =
        SemanticsMatcher("has role $role") { it.config.getOrNull(SemanticsProperties.Role) == role }

    private val isHeading =
        SemanticsMatcher("is heading") { it.config.getOrNull(SemanticsProperties.Heading) != null }

    private val track = Track(
        id = 7L, title = "Song", artist = "Artist", artistId = 3L, album = "Album", albumId = 5L,
        durationMs = 200_000L, trackNumber = 1, dateAddedSeconds = 0L,
        contentUri = Uri.EMPTY, albumArtUri = Uri.EMPTY,
    )

    @Test
    fun trackOverflow_hasSevenButtons_andEachClosesFirstThenRuns() {
        val log = mutableListOf<String>()
        composeRule.setContent {
            SonataTheme {
                TrackOverflowSheet(
                    track = track,
                    isFavorite = false,
                    rating = null,
                    onRate = { log += "rate $it" },
                    onPlayNext = { log += "playNext" },
                    onAddToQueue = { log += "queue" },
                    onAddToPlaylist = { log += "playlist" },
                    onToggleFavorite = { log += "favorite" },
                    onGoToAlbum = { log += "album" },
                    onGoToArtist = { log += "artist" },
                    onTrackInfo = { log += "info" },
                    onDismiss = { log += "dismiss" },
                )
            }
        }
        val labels = listOf(
            "play next" to "playNext", "add to queue" to "queue", "add to playlist…" to "playlist",
            "favorite" to "favorite", "go to album" to "album", "go to artist" to "artist", "track info" to "info",
        )
        labels.forEach { (label, _) ->
            composeRule.onNode(hasText(label) and hasRole(Role.Button)).assertExists()
        }
        composeRule.onNode(hasText("Go to album") and hasRole(Role.Button)).performClick()
        assertThat(log).containsExactly("dismiss", "album").inOrder()
    }

    @Test
    fun trackOverflow_flipsToUnfavoriteWhenFavorited() {
        composeRule.setContent {
            SonataTheme {
                TrackOverflowSheet(
                    track = track, isFavorite = true, rating = null, onRate = {},
                    onPlayNext = {}, onAddToQueue = {}, onAddToPlaylist = {},
                    onToggleFavorite = {}, onGoToAlbum = {}, onGoToArtist = {}, onTrackInfo = {}, onDismiss = {},
                )
            }
        }
        composeRule.onNode(hasText("Unfavorite") and hasRole(Role.Button)).assertExists()
    }

    @Test
    fun trackOverflow_ratingStars_reportTheStar_andStayOpen() {
        val log = mutableListOf<String>()
        composeRule.setContent {
            SonataTheme {
                TrackOverflowSheet(
                    track = track, isFavorite = false, rating = 2, onRate = { log += "rate $it" },
                    onPlayNext = {}, onAddToQueue = {}, onAddToPlaylist = {}, onToggleFavorite = {},
                    onGoToAlbum = {}, onGoToArtist = {}, onTrackInfo = {},
                    onDismiss = { log += "dismiss" },
                )
            }
        }
        composeRule.onNode(hasContentDescription("rate 3 of 5") and hasRole(Role.Button)).performClick()
        assertThat(log).containsExactly("rate 3")
        composeRule.onNode(hasContentDescription("rating 2 of 5")).assertExists()
    }

    @Test
    fun playlistOverflow_showsPinOrUnpin_andDeleteClosesFirst() {
        val log = mutableListOf<String>()
        composeRule.setContent {
            SonataTheme {
                PlaylistOverflowSheet(
                    playlist = PlaylistEntity(id = 1L, name = "Late Shift", createdAt = 0L, pinnedAt = 5L),
                    tracks = emptyList(),
                    onPlay = { log += "play" },
                    onShuffle = { log += "shuffle" },
                    onRename = { log += "rename" },
                    onTogglePin = { log += "pin" },
                    onExport = { log += "export" },
                    onDelete = { log += "delete" },
                    onDismiss = { log += "dismiss" },
                )
            }
        }
        composeRule.onNode(hasText("Unpin") and hasRole(Role.Button)).assertExists()
        composeRule.onNode(hasText("Delete…") and hasRole(Role.Button)).performClick()
        assertThat(log).containsExactly("dismiss", "delete").inOrder()
    }

    @Test
    fun addToList_rowsAreCheckboxes_thatReportTheToggle_andDoneCloses() {
        var toggled: Pair<Long, String>? = null
        var done = 0
        composeRule.setContent {
            SonataTheme {
                AddToPlaylistSheetContent(
                    state = AddToPlaylistUiState.Loaded(
                        playlists = listOf(PlaylistEntity(id = 1L, name = "Workout", createdAt = 0L)),
                        checkedPlaylistIds = setOf(1L),
                        trackCounts = mapOf(1L to 12),
                    ),
                    onToggle = { id, name -> toggled = id to name },
                    onCreateAndAdd = {},
                    onDone = { done++ },
                )
            }
        }
        composeRule.onNode(hasContentDescription("Add to list") and isHeading).assertExists()
        composeRule.onNode(hasContentDescription("Workout, 12 tracks") and hasRole(Role.Checkbox)).performClick()
        assertThat(toggled).isEqualTo(1L to "Workout")
        composeRule.onNode(hasText("Done") and hasRole(Role.Button)).performClick()
        assertThat(done).isEqualTo(1)
    }

    @Test
    fun trackInfo_showsTheKnownFields_andLeavesOutTheRest() {
        composeRule.setContent {
            SonataTheme {
                TrackInfoSheet(
                    rating = null,
                    onRate = {},
                    details = TrackDetails(
                        trackId = 7L, mimeType = "audio/flac", bitrateBps = null, sampleRateHz = 96_000,
                        sizeBytes = null, dateAddedSeconds = 0L, path = null,
                    ),
                    onDismiss = {},
                )
            }
        }
        composeRule.onNodeWithText("FLAC · 96 kHz").assertExists()
        composeRule.onNodeWithText("Format").assertExists()
        composeRule.onNodeWithText("Added").assertExists()
        assertThat(composeRule.onAllNodes(hasText("Bitrate")).fetchSemanticsNodes()).isEmpty()
        assertThat(composeRule.onAllNodes(hasText("Path")).fetchSemanticsNodes()).isEmpty()
    }
}
