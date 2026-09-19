package com.fadhli.sonata.ui.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.EqualizerBars
import com.fadhli.sonata.ui.common.contentUriForArt
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * Persistent mini-player shown in the Scaffold's bottomBar across all screens
 * except the Now Playing screen itself. Displays the currently-playing track
 * with play/pause control, and expands to the full Now Playing screen on tap.
 *
 * Layout (left to right):
 * - Small album art placeholder (rounded square, 48dp)
 * - Track title + artist (single-line, ellipsized)
 * - Play/pause button (trailing edge)
 *
 * Tapping anywhere except the play/pause button calls [onClick] to navigate
 * to the full Now Playing screen. Tapping the play/pause button calls
 * [onPlayPauseClick] and does NOT trigger expand.
 */
@Composable
fun MiniPlayer(
    state: PlaybackUiState,
    onPlayPauseClick: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Only render if there's a current track — the call site in MainActivity
    // checks this, but defend against null anyway.
    state.currentTrack?.let { track ->
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clickable(enabled = true, onClick = onClick),
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumArt(
                    contentUri = track.contentUriForArt(),
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    placeholder = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    },
                )

                // Track info: title and artist, ellipsized on one line. No
                // clickable of its own — the outer Surface already covers
                // this whole region with the same onClick; a second
                // identical clickable here would just duplicate the
                // accessibility focus stop for no reason.
                Box(
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = buildString {
                            append(track.title)
                            if (track.artist.isNotEmpty()) {
                                append(" • ")
                                append(track.artist)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }

                EqualizerBars(isPlaying = state.isPlaying, height = 16.dp)

                // Play/pause button — a Row sibling of the track-info Box
                // above, not nested inside it, so Compose routes a tap here
                // to this button's own gesture detector and never bubbles
                // up to the outer Surface's onClick. Disabled while
                // !isConnected, matching NowPlayingScreen's TransportControls
                // (same reasoning: don't let the user tap a control that
                // can't do anything yet). No explicit tint override, so
                // IconButton's built-in disabled-alpha styling applies —
                // same fix a real bug in TransportControls needed.
                IconButton(
                    onClick = onPlayPauseClick,
                    enabled = state.isConnected,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) {
                            Icons.Filled.Pause
                        } else {
                            Icons.Filled.PlayArrow
                        },
                        contentDescription = stringResource(
                            if (state.isPlaying) {
                                R.string.playback_pause_content_description
                            } else {
                                R.string.playback_play_content_description
                            },
                        ),
                    )
                }
            }
        }
    }
}

// Previews

@Preview(showBackground = true)
@Composable
private fun MiniPlayerPlayingPreview() {
    SonataTheme {
        MiniPlayer(
            state = PlaybackUiState(
                isConnected = true,
                currentTrack = QueueItem(
                    trackId = 1,
                    title = "Song Title",
                    artist = "Artist Name",
                    album = "Album Name",
                    artworkUri = null,
                ),
                isPlaying = true,
            ),
            onPlayPauseClick = {},
            onClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MiniPlayerPausedPreview() {
    SonataTheme {
        MiniPlayer(
            state = PlaybackUiState(
                isConnected = true,
                currentTrack = QueueItem(
                    trackId = 1,
                    title = "Another Track",
                    artist = "Different Artist",
                    album = "Different Album",
                    artworkUri = null,
                ),
                isPlaying = false,
            ),
            onPlayPauseClick = {},
            onClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MiniPlayerDisconnectedPreview() {
    SonataTheme {
        MiniPlayer(
            state = PlaybackUiState(
                isConnected = false,
                currentTrack = QueueItem(
                    trackId = 1,
                    title = "Long Track Title That Might Exceed Available Space",
                    artist = "Very Long Artist Name",
                    album = "Album",
                    artworkUri = null,
                ),
                isPlaying = true,
            ),
            onPlayPauseClick = {},
            onClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MiniPlayerLongTitlePreview() {
    SonataTheme {
        MiniPlayer(
            state = PlaybackUiState(
                isConnected = true,
                currentTrack = QueueItem(
                    trackId = 1,
                    title = "A Very Long Song Title That Definitely Should Ellipsize",
                    artist = "Artist",
                    album = "Album",
                    artworkUri = null,
                ),
                isPlaying = false,
            ),
            onPlayPauseClick = {},
            onClick = {},
        )
    }
}
