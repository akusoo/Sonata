package com.fadhli.sonata.ui.nowplaying

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import com.fadhli.sonata.R
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.playback.RepeatMode
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.EqualizerBars
import com.fadhli.sonata.ui.common.HalftonePlaceholder
import com.fadhli.sonata.ui.common.contentUriForArt
import com.fadhli.sonata.ui.common.rememberAnimationsEnabled
import com.fadhli.sonata.ui.theme.SonataTheme
import java.util.Locale

/**
 * Now Playing screen: displays the currently-playing track, album art
 * placeholder, transport controls (play/pause, skip), and a scrub bar for
 * seeking. Fully stateless — takes [NowPlayingUiState] and forwards intent
 * callbacks to the ViewModel.
 *
 * Layout (top to bottom):
 * - Album art tile (square, torn edges, halftone art or halftone placeholder)
 * - Track info (title, artist) with favorite heart toggle
 * - Scrub bar (position/duration labels, slider)
 * - Transport controls (previous, play/pause, next)
 * - Shuffle and repeat toggles
 */
@Composable
fun NowPlayingScreen(
    state: NowPlayingUiState,
    onPlayPauseClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onSkipPreviousClick: () -> Unit,
    onSeek: (positionMs: Long) -> Unit,
    onShuffleClick: () -> Unit,
    onRepeatClick: () -> Unit,
    onToggleFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Album art, falling back to a placeholder when there's no track or
        // no art resolves for it.
        val currentTrack = state.playback.currentTrack
        if (currentTrack != null) {
            AlbumArt(
                contentUri = currentTrack.contentUriForArt(),
                shapeKey = currentTrack.trackId,
                cellSize = NOW_PLAYING_ART_CELL,
                // padding before size so the tile is a true 240dp square; the
                // wobble goes last so it rotates the whole tile (the torn shape
                // is drawn into the tile, not clipped, so nothing fights it).
                modifier = Modifier
                    .padding(bottom = 32.dp)
                    .size(240.dp)
                    .artworkWobble(isPlaying = state.playback.isPlaying),
            )
        } else {
            HalftonePlaceholder(
                cellSize = NOW_PLAYING_ART_CELL,
                shapeKey = NO_TRACK_SHAPE_KEY,
                modifier = Modifier
                    .padding(bottom = 32.dp)
                    .size(240.dp),
            )
        }

        // Track info with favorite toggle
        TrackInfoWithFavorite(
            state = state,
            onToggleFavoriteClick = onToggleFavoriteClick,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp),
        )

        // Scrub bar
        ScrubBar(
            state = state.playback,
            onSeek = onSeek,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp),
        )

        // Transport controls
        TransportControls(
            state = state.playback,
            onSkipPreviousClick = onSkipPreviousClick,
            onPlayPauseClick = onPlayPauseClick,
            onSkipNextClick = onSkipNextClick,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        )

        // Shuffle and repeat buttons
        ShuffleRepeatControls(
            state = state.playback,
            onShuffleClick = onShuffleClick,
            onRepeatClick = onRepeatClick,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Slow -2 to +2 degree rock (6s each way, ease-in-out, reversing), applied to
 * the real artwork only. The transition only exists while playing, so pausing
 * disposes it and the art returns to level; it is also skipped when the user
 * has turned system animations off. The angle is read inside `graphicsLayer`,
 * so it animates in the draw phase without recomposing the screen.
 */
@Composable
private fun Modifier.artworkWobble(isPlaying: Boolean): Modifier {
    val animationsEnabled = rememberAnimationsEnabled()
    if (!isPlaying || !animationsEnabled) return this

    val angle by rememberInfiniteTransition(label = "artworkWobble").animateFloat(
        initialValue = -2f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = FastOutSlowInEasing),
            repeatMode = AnimationRepeatMode.Reverse,
        ),
        label = "artworkWobbleAngle",
    )
    return graphicsLayer { rotationZ = angle }
}

/**
 * Halftone cell for the 240dp Now Playing tile — the size the spec's 5-6dp cell
 * was written for (~44 dots across). Checked against 3.5 and 4.5dp on the
 * emulator: all three read, 5.5dp is the boldest halftone, so the spec value stays.
 */
private val NOW_PLAYING_ART_CELL = 5.5.dp

/** No track means no id to key a torn shape on; every no-track tile uses the first variant. */
private const val NO_TRACK_SHAPE_KEY = 0L

/**
 * Track info with favorite toggle: displays title and artist, or "Nothing playing"
 * if no track is loaded. Includes a heart icon to toggle favorite status.
 */
@Composable
private fun TrackInfoWithFavorite(
    state: NowPlayingUiState,
    onToggleFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animationsEnabled = rememberAnimationsEnabled()
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Heart icon toggle, above track title
        if (state.playback.currentTrack != null) {
            IconButton(
                onClick = onToggleFavoriteClick,
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                Icon(
                    imageVector = if (state.isCurrentTrackFavorite) {
                        Icons.Filled.Favorite
                    } else {
                        Icons.Filled.FavoriteBorder
                    },
                    contentDescription = stringResource(
                        if (state.isCurrentTrackFavorite) {
                            R.string.track_unfavorite_content_description
                        } else {
                            R.string.track_favorite_content_description
                        },
                    ),
                    tint = if (state.isCurrentTrackFavorite) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        Row(
            modifier = Modifier.padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.playback.currentTrack?.title ?: "Nothing playing",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // fill = false: a long title shrinks to leave room for the
                // bars instead of pushing them off the row. The marquee
                // scrolls inside that same weighted slot (it clips to its own
                // bounds), so it never runs under or over the bars; a title
                // that fits stays static. Animations off: plain ellipsis.
                modifier = Modifier
                    .weight(1f, fill = false)
                    .then(if (animationsEnabled) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier),
            )
            if (state.playback.currentTrack != null) {
                EqualizerBars(isPlaying = state.playback.isPlaying, height = 20.dp)
            }
        }
        // No second line at all when there's no track, rather than a
        // permanently-reserved blank one under "Nothing playing".
        state.playback.currentTrack?.let { track ->
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Scrub bar: displays current position and duration, with a slider for seeking.
 * Handles [C.TIME_UNSET] duration by disabling the slider.
 */
@Composable
private fun ScrubBar(
    state: PlaybackUiState,
    onSeek: (positionMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val durationMs = state.durationMs
    val isKnownDuration = durationMs != C.TIME_UNSET
    val baseSliderValue = if (isKnownDuration && durationMs > 0) {
        state.currentPositionMs.toFloat() / durationMs.toFloat()
    } else {
        0f
    }

    // Track slider value during dragging for visual feedback
    val (dragValue, setDragValue) = remember { mutableStateOf<Float?>(null) }
    // Use dragged value if currently dragging, otherwise use current playback position
    val displayValue = dragValue ?: baseSliderValue

    Column(
        modifier = modifier,
    ) {
        // Slider
        Slider(
            value = displayValue,
            onValueChange = { newValue ->
                setDragValue(newValue) // Update visual position during drag
            },
            onValueChangeFinished = {
                if (isKnownDuration && durationMs > 0) {
                    val positionMs = (displayValue * durationMs).toLong()
                    onSeek(positionMs)
                }
                setDragValue(null) // Reset so slider follows playback position
            },
            enabled = isKnownDuration && durationMs > 0,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.onBackground,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        // Position and duration labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Show the dragged position if slider is being dragged, otherwise current position
            val displayPositionMs = if (isKnownDuration && durationMs > 0) {
                (displayValue * durationMs).toLong()
            } else {
                state.currentPositionMs
            }
            Text(
                text = formatDuration(displayPositionMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (isKnownDuration) {
                    formatDuration(durationMs)
                } else {
                    "--:--"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Transport controls: previous, play/pause, next buttons.
 * Enabled/disabled based on [PlaybackUiState.isConnected].
 */
@Composable
private fun TransportControls(
    state: PlaybackUiState,
    onSkipPreviousClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // No explicit `tint` here — IconButton communicates its `enabled`
        // state by adjusting LocalContentColor's alpha for its content, so
        // overriding tint per-icon (as ShuffleRepeatControls does further
        // down, deliberately, for its on/off toggle styling) would make a
        // disconnected transport button look identical in style to an
        // active-but-toggled-off control elsewhere on this screen, instead
        // of visibly disabled.
        IconButton(
            onClick = onSkipPreviousClick,
            enabled = state.isConnected,
        ) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.now_playing_previous_content_description),
            )
        }

        Spacer(modifier = Modifier.size(24.dp))

        IconButton(
            onClick = onPlayPauseClick,
            enabled = state.isConnected,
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

        Spacer(modifier = Modifier.size(24.dp))

        IconButton(
            onClick = onSkipNextClick,
            enabled = state.isConnected,
        ) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.now_playing_next_content_description),
            )
        }
    }
}

/**
 * Shuffle and repeat buttons with visual state indication.
 * Shuffle: enabled/disabled via tint.
 * Repeat: shows OFF (Repeat icon), ALL (Repeat icon), or ONE (RepeatOne icon).
 */
@Composable
private fun ShuffleRepeatControls(
    state: PlaybackUiState,
    onShuffleClick: () -> Unit,
    onRepeatClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Shuffle button
        IconButton(onClick = onShuffleClick) {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = stringResource(
                    if (state.shuffleModeEnabled) {
                        R.string.now_playing_shuffle_on_content_description
                    } else {
                        R.string.now_playing_shuffle_off_content_description
                    },
                ),
                tint = if (state.shuffleModeEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        Spacer(modifier = Modifier.size(24.dp))

        // Repeat button
        IconButton(onClick = onRepeatClick) {
            Icon(
                imageVector = when (state.repeatMode) {
                    RepeatMode.ONE -> Icons.Filled.RepeatOne
                    else -> Icons.Filled.Repeat
                },
                contentDescription = stringResource(
                    when (state.repeatMode) {
                        RepeatMode.OFF -> R.string.now_playing_repeat_off_content_description
                        RepeatMode.ALL -> R.string.now_playing_repeat_all_content_description
                        RepeatMode.ONE -> R.string.now_playing_repeat_one_content_description
                    },
                ),
                tint = if (state.repeatMode != RepeatMode.OFF) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

/**
 * Formats duration in milliseconds as "m:ss" (e.g., "3:45").
 * Matches [LibraryScreen]'s pattern with explicit [Locale.US] to avoid
 * rendering non-ASCII digit glyphs.
 */
private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

// Previews

@Preview(showBackground = true)
@Composable
private fun NowPlayingScreenDisconnectedPreview() {
    SonataTheme {
        NowPlayingScreen(
            state = NowPlayingUiState(
                playback = PlaybackUiState.DISCONNECTED,
                isCurrentTrackFavorite = false,
            ),
            onPlayPauseClick = {},
            onSkipNextClick = {},
            onSkipPreviousClick = {},
            onSeek = {},
            onShuffleClick = {},
            onRepeatClick = {},
            onToggleFavoriteClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun NowPlayingScreenPlayingPreview() {
    SonataTheme {
        NowPlayingScreen(
            state = NowPlayingUiState(
                playback = PlaybackUiState(
                    isConnected = true,
                    currentTrack = QueueItem(
                        trackId = 1,
                        title = "Song Title",
                        artist = "Artist Name",
                        album = "Album Name",
                        artworkUri = null,
                    ),
                    isPlaying = true,
                    currentPositionMs = 125000, // 2:05
                    durationMs = 225000, // 3:45
                    shuffleModeEnabled = false,
                    repeatMode = RepeatMode.OFF,
                ),
                isCurrentTrackFavorite = true,
            ),
            onPlayPauseClick = {},
            onSkipNextClick = {},
            onSkipPreviousClick = {},
            onSeek = {},
            onShuffleClick = {},
            onRepeatClick = {},
            onToggleFavoriteClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun NowPlayingScreenPausedPreview() {
    SonataTheme {
        NowPlayingScreen(
            state = NowPlayingUiState(
                playback = PlaybackUiState(
                    isConnected = true,
                    currentTrack = QueueItem(
                        trackId = 1,
                        title = "Another Track",
                        artist = "Different Artist",
                        album = "Different Album",
                        artworkUri = null,
                    ),
                    isPlaying = false,
                    currentPositionMs = 45000, // 0:45
                    durationMs = 300000, // 5:00
                    shuffleModeEnabled = true,
                    repeatMode = RepeatMode.ALL,
                ),
                isCurrentTrackFavorite = false,
            ),
            onPlayPauseClick = {},
            onSkipNextClick = {},
            onSkipPreviousClick = {},
            onSeek = {},
            onShuffleClick = {},
            onRepeatClick = {},
            onToggleFavoriteClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun NowPlayingScreenUnknownDurationPreview() {
    SonataTheme {
        NowPlayingScreen(
            state = NowPlayingUiState(
                playback = PlaybackUiState(
                    isConnected = true,
                    currentTrack = QueueItem(
                        trackId = 1,
                        title = "Streaming Track",
                        artist = "Artist Name",
                        album = "Album Name",
                        artworkUri = null,
                    ),
                    isPlaying = true,
                    currentPositionMs = 30000, // 0:30
                    durationMs = C.TIME_UNSET, // Duration not yet known
                    shuffleModeEnabled = false,
                    repeatMode = RepeatMode.ONE,
                ),
                isCurrentTrackFavorite = true,
            ),
            onPlayPauseClick = {},
            onSkipNextClick = {},
            onSkipPreviousClick = {},
            onSeek = {},
            onShuffleClick = {},
            onRepeatClick = {},
            onToggleFavoriteClick = {},
        )
    }
}
