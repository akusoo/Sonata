package com.fadhli.sonata.ui.detail

import android.net.Uri
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.search.SearchScreen
import com.fadhli.sonata.ui.search.SearchUiState
import com.fadhli.sonata.ui.theme.SonataTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

/**
 * On-device checks of what TalkBack sees on the album and artist detail screens
 * and grouped Search (3c-5a): play all / shuffle are 48dp buttons that reach
 * their callbacks, rows and album tiles are reachable and tap through, section
 * labels are headings, and a missing album or artist calls onNotFound once.
 * How they look is checked on a device, not here.
 */
class DetailScreensSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun hasRole(role: Role) =
        SemanticsMatcher("has role $role") { it.config.getOrNull(SemanticsProperties.Role) == role }

    private val isHeading =
        SemanticsMatcher("is heading") { it.config.getOrNull(SemanticsProperties.Heading) != null }

    private val uri = Uri.parse("content://media/external/audio/media/1")

    private fun track(id: Long, title: String) = Track(
        id = id, title = title, artist = "The Artist", artistId = 1, album = "The Album", albumId = 1,
        durationMs = 200_000, trackNumber = id.toInt(), dateAddedSeconds = 0, contentUri = uri, albumArtUri = Uri.EMPTY,
    )

    private val album = Album(
        id = 1, title = "The Album", artist = "The Artist", artistId = 1, trackCount = 2,
        albumArtUri = Uri.EMPTY, representativeTrackUri = uri, year = 1999,
    )

    private val artist = Artist(
        id = 1, name = "The Artist", trackCount = 2, albumCount = 1, representativeTrackUri = uri, durationMs = 400_000,
    )

    private val tracks = listOf(track(1, "First Song"), track(2, "Second Song"))

    @Test
    fun albumDetail_playAllAndShuffle_areButtons_thatReachTheirCallbacks() {
        var playAll = 0
        var shuffle = 0
        composeRule.setContent {
            SonataTheme {
                AlbumDetailScreen(
                    state = AlbumDetailUiState.Loaded(album, tracks, favoriteTrackIds = emptySet()),
                    onPlayAll = { playAll++ }, onShuffle = { shuffle++ }, onTrackClick = {}, onNotFound = {},
                )
            }
        }
        composeRule.onNode(hasRole(Role.Button) and androidx.compose.ui.test.hasText("Play all"))
            .assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNode(hasRole(Role.Button) and androidx.compose.ui.test.hasText("Shuffle")).performClick()
        assertThat(playAll).isEqualTo(1)
        assertThat(shuffle).isEqualTo(1)
    }

    @Test
    fun albumDetail_rowTap_playsThatIndex() {
        var tapped = -1
        composeRule.setContent {
            SonataTheme {
                AlbumDetailScreen(
                    state = AlbumDetailUiState.Loaded(album, tracks, favoriteTrackIds = emptySet()),
                    onPlayAll = {}, onShuffle = {}, onTrackClick = { tapped = it }, onNotFound = {},
                )
            }
        }
        composeRule.onNodeWithText("Second Song").performClick()
        assertThat(tapped).isEqualTo(1)
    }

    @Test
    fun albumDetail_notFound_callsOnNotFoundOnce() {
        var calls = 0
        composeRule.setContent {
            SonataTheme {
                AlbumDetailScreen(
                    state = AlbumDetailUiState.NotFound,
                    onPlayAll = {}, onShuffle = {}, onTrackClick = {}, onNotFound = { calls++ },
                )
            }
        }
        composeRule.waitForIdle()
        assertThat(calls).isEqualTo(1)
    }

    @Test
    fun artistDetail_sectionLabelsAreHeadings_andAnAlbumTileOpensThatAlbum() {
        var opened: Album? = null
        composeRule.setContent {
            SonataTheme {
                ArtistDetailScreen(
                    state = ArtistDetailUiState.Loaded(artist, listOf(album), tracks, favoriteTrackIds = emptySet()),
                    onPlayAll = {}, onShuffle = {}, onTrackClick = {}, onAlbumClick = { opened = it }, onNotFound = {},
                )
            }
        }
        composeRule.onNode(hasContentDescription("Albums") and isHeading).assertExists()
        composeRule.onNode(hasContentDescription("Tracks") and isHeading).assertExists()
        composeRule.onNode(hasRole(Role.Button) and androidx.compose.ui.test.hasText("The Album")).performClick()
        assertThat(opened?.id).isEqualTo(1L)
    }

    @Test
    fun groupedSearch_showsAllThreeSections_andArtistAndAlbumRowsTapThrough() {
        var artistTapped: Artist? = null
        var albumTapped: Album? = null
        composeRule.setContent {
            SonataTheme {
                SearchScreen(
                    state = SearchUiState.Loaded(
                        query = "the", results = tracks, artistResults = listOf(artist), albumResults = listOf(album),
                    ),
                    onTrackClick = {}, onTrackOverflowClick = {},
                    onArtistClick = { artistTapped = it }, onAlbumClick = { albumTapped = it },
                )
            }
        }
        composeRule.onNode(hasContentDescription("Songs") and isHeading).assertExists()
        composeRule.onNode(hasContentDescription("Artists") and isHeading).assertExists()
        composeRule.onNode(hasContentDescription("Albums") and isHeading).assertExists()
        composeRule.onNodeWithText("1 album · 2 tracks").performClick()
        composeRule.onNodeWithText("The Album").performClick()
        assertThat(artistTapped?.id).isEqualTo(1L)
        assertThat(albumTapped?.id).isEqualTo(1L)
    }
}
