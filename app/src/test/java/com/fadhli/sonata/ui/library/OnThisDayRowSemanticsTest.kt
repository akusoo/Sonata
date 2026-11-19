package com.fadhli.sonata.ui.library

import android.net.Uri
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import com.fadhli.sonata.ui.theme.SonataTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What TalkBack gets from the "on this day" strip (i57): the section title is a heading with its natural-case name,
 * each tile reads its title and artist, and a tap reports the tile's index so the caller can queue from there.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class OnThisDayRowSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun sectionTitleIsAHeadingNamedOnThisDay() {
        composeRule.setContent {
            SonataTheme { OnThisDayRow(tracks = listOf(track(1L)), onTrackClick = {}) }
        }

        composeRule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.Heading, Unit) and hasContentDescription("On this day"),
        ).assertIsDisplayed()
    }

    @Test
    fun tileReadsTitleThenArtist() {
        composeRule.setContent {
            SonataTheme { OnThisDayRow(tracks = listOf(track(1L)), onTrackClick = {}) }
        }

        composeRule.onNodeWithContentDescription("Track 1, Artist 1").assertIsDisplayed()
    }

    @Test
    fun tapReportsTheTappedTilesIndex() {
        val taps = mutableListOf<Int>()
        composeRule.setContent {
            SonataTheme {
                OnThisDayRow(
                    tracks = listOf(track(1L), track(2L), track(3L)),
                    onTrackClick = { taps += it },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Track 2, Artist 2").performClick()

        assertThat(taps).containsExactly(1)
    }

    private fun track(id: Long): Track = Track(
        id = id,
        title = "Track $id",
        artist = "Artist $id",
        artistId = id,
        album = "Album $id",
        albumId = id,
        durationMs = 180_000L,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = Uri.parse("content://media/external/audio/media/$id"),
        albumArtUri = Uri.parse("content://media/external/audio/albumart/$id"),
    )
}
