package com.fadhli.sonata.ui.playlist

import com.fadhli.sonata.data.db.PlaylistEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NewPlaylistLinkTest {

    @Test
    fun shouldShowNewPlaylistLink_loading() {
        val result = shouldShowNewPlaylistLink(PlaylistsUiState.Loading)
        assertThat(result).isFalse()
    }

    @Test
    fun shouldShowNewPlaylistLink_loadedEmpty() {
        val state = PlaylistsUiState.Loaded(emptyList())
        val result = shouldShowNewPlaylistLink(state)
        assertThat(result).isFalse()
    }

    @Test
    fun shouldShowNewPlaylistLink_loadedOnePlaylist() {
        val playlist = PlaylistEntity(
            id = 1L,
            name = "My Playlist",
            createdAt = 1000L,
            pinnedAt = null
        )
        val state = PlaylistsUiState.Loaded(listOf(playlist))
        val result = shouldShowNewPlaylistLink(state)
        assertThat(result).isTrue()
    }

    @Test
    fun shouldShowNewPlaylistLink_loadedOnePinned() {
        val playlist = PlaylistEntity(
            id = 1L,
            name = "My Pinned Playlist",
            createdAt = 1000L,
            pinnedAt = 2000L
        )
        val state = PlaylistsUiState.Loaded(listOf(playlist))
        val result = shouldShowNewPlaylistLink(state)
        assertThat(result).isTrue()
    }

    @Test
    fun shouldShowNewPlaylistLink_loadedMultiplePlaylists() {
        val playlists = listOf(
            PlaylistEntity(
                id = 1L,
                name = "Playlist 1",
                createdAt = 1000L,
                pinnedAt = null
            ),
            PlaylistEntity(
                id = 2L,
                name = "Playlist 2",
                createdAt = 2000L,
                pinnedAt = null
            )
        )
        val state = PlaylistsUiState.Loaded(playlists)
        val result = shouldShowNewPlaylistLink(state)
        assertThat(result).isTrue()
    }

    @Test
    fun shouldShowNewPlaylistLink_loadedMixedPinnedUnpinned() {
        val playlists = listOf(
            PlaylistEntity(
                id = 1L,
                name = "Unpinned",
                createdAt = 1000L,
                pinnedAt = null
            ),
            PlaylistEntity(
                id = 2L,
                name = "Pinned",
                createdAt = 2000L,
                pinnedAt = 3000L
            )
        )
        val state = PlaylistsUiState.Loaded(playlists)
        val result = shouldShowNewPlaylistLink(state)
        assertThat(result).isTrue()
    }

    @Test
    fun shouldShowNewPlaylistLink_loadedOnlyPinned() {
        val playlists = listOf(
            PlaylistEntity(
                id = 1L,
                name = "Pinned 1",
                createdAt = 1000L,
                pinnedAt = 2000L
            ),
            PlaylistEntity(
                id = 2L,
                name = "Pinned 2",
                createdAt = 1500L,
                pinnedAt = 3000L
            )
        )
        val state = PlaylistsUiState.Loaded(playlists)
        val result = shouldShowNewPlaylistLink(state)
        assertThat(result).isTrue()
    }
}
