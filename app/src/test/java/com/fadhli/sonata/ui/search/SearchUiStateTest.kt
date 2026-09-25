package com.fadhli.sonata.ui.search

import android.net.Uri
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import org.junit.Test

/** "No results" means all three groups are empty, not just the songs. */
class SearchUiStateTest {

    private val uri: Uri

    init {
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { mockk<Uri>() }
        uri = mockk()
    }

    private val track = Track(1, "T", "A", 1, "B", 1, 1000, 1, 0, uri, uri)
    private val artist = Artist(1, "A", 1, 1, representativeTrackUri = uri)
    private val album = Album(1, "B", "A", 1, 1, uri, representativeTrackUri = uri)

    @Test
    fun `no matches in any group means no results`() {
        assertThat(SearchUiState.Loaded("x", emptyList()).hasResults).isFalse()
    }

    @Test
    fun `a match in only one group is a result`() {
        assertThat(SearchUiState.Loaded("x", listOf(track)).hasResults).isTrue()
        assertThat(SearchUiState.Loaded("x", emptyList(), artistResults = listOf(artist)).hasResults).isTrue()
        assertThat(SearchUiState.Loaded("x", emptyList(), albumResults = listOf(album)).hasResults).isTrue()
    }
}
