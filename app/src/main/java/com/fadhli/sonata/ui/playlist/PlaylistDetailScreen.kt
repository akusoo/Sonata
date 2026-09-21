package com.fadhli.sonata.ui.playlist

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.theme.SonataTheme
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Playlist detail screen: displays a single playlist's name and its reorderable
 * track list.
 *
 * - [PlaylistDetailUiState.Loading]: centered [LoadingIndicator].
 * - [PlaylistDetailUiState.NotFound]: the playlist is gone (deleted while
 *   this screen was open). Renders nothing — just paper, so the frames before
 *   the pop don't flash a spinner or an empty-list message — and calls
 *   [onNotFound] once so the caller can navigate back.
 * - [PlaylistDetailUiState.Loaded] with empty list: [EmptyState].
 * - [PlaylistDetailUiState.Loaded] with tracks: title + [LazyColumn] of
 *   reorderable track rows (long-press to pick up, drag to reorder).
 */
@Composable
fun PlaylistDetailScreen(
    state: PlaylistDetailUiState,
    onReorder: (fromIndex: Int, toIndex: Int) -> Unit,
    onNotFound: () -> Unit,
    onBrowseLibrary: () -> Unit = {},
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        header()

        when (state) {
            is PlaylistDetailUiState.Loading -> {
                LoadingIndicator(
                    modifier = Modifier.fillMaxSize(),
                    caption = stringResource(R.string.loading_caption),
                )
            }

            is PlaylistDetailUiState.NotFound -> {
                // Once per entry into NotFound, not per recomposition.
                val currentOnNotFound by rememberUpdatedState(onNotFound)
                LaunchedEffect(Unit) { currentOnNotFound() }
                Box(modifier = Modifier.fillMaxSize())
            }

            is PlaylistDetailUiState.Loaded -> {
                // Playlist name title
                Text(
                    text = state.playlistName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 16.dp),
                )

                // Track list
                if (state.tracks.isEmpty()) {
                    EmptyState(
                        icon = Icons.Filled.PlaylistAdd,
                        title = stringResource(R.string.playlist_detail_empty_title),
                        body = stringResource(R.string.playlist_detail_empty_body),
                        actionLabel = stringResource(R.string.playlist_detail_empty_button),
                        onAction = onBrowseLibrary,
                    )
                } else {
                    ReorderableTrackList(
                        tracks = state.tracks,
                        onReorder = onReorder,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = SCREEN_SIDE_PADDING),
                    )
                }
            }
        }
    }
}

/**
 * A reorderable list of tracks within a playlist. Long-press a row to pick it
 * up, drag to reorder, drop to finalize. Calls [onReorder] with the indices
 * when reordering completes.
 */
@Composable
private fun ReorderableTrackList(
    tracks: List<Track>,
    onReorder: (fromIndex: Int, toIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Track which item is being dragged and its current offset. Kept as the
    // MutableState objects themselves (not destructured into plain values)
    // — the drag gesture callbacks below live inside one long-running
    // pointerInput coroutine per row that Compose does NOT relaunch on every
    // recomposition (the key is Unit), so a destructured plain Int?/Float
    // would be frozen at whatever it was when that coroutine first started
    // (always null/0f, since a drag can't have begun yet at that point) —
    // every onDrag call would then be comparing against that same frozen
    // null forever, and onReorder would never actually fire. Reading
    // `.value` on the MutableState itself, at the point of use inside the
    // callback, always gets the current value instead.
    val draggedIndexState = remember { mutableStateOf<Int?>(null) }
    val dragOffsetState = remember { mutableStateOf(0f) }

    // Calculate which item should be swapped based on drag offset
    val itemHeights = remember { mutableStateOf<Map<Int, Float>>(emptyMap()) }

    val moveUpLabel = stringResource(R.string.move_up_action_label)
    val moveDownLabel = stringResource(R.string.move_down_action_label)

    LazyColumn(
        modifier = modifier,
    ) {
        itemsIndexed(
            items = tracks,
            key = { _, track -> track.id },
        ) { index, track ->
            val isDragging = draggedIndexState.value == index
            val height = itemHeights.value[index] ?: 48.dp.value

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        customActions = buildList {
                            if (index > 0) {
                                add(
                                    CustomAccessibilityAction(moveUpLabel) {
                                        onReorder(index, index - 1)
                                        true
                                    },
                                )
                            }
                            if (index < tracks.size - 1) {
                                add(
                                    CustomAccessibilityAction(moveDownLabel) {
                                        onReorder(index, index + 1)
                                        true
                                    },
                                )
                            }
                        }
                    }
                    .let {
                        if (isDragging) {
                            it.offset { IntOffset(0, dragOffsetState.value.roundToInt()) }
                        } else {
                            it
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggedIndexState.value = index
                                dragOffsetState.value = 0f
                            },
                            onDrag = { _, dragAmount ->
                                // The index of the item actually being
                                // dragged, not this row's own (possibly
                                // stale, once a swap has happened mid-drag)
                                // `index`.
                                val currentIndex = draggedIndexState.value ?: return@detectDragGesturesAfterLongPress
                                val newOffset = dragOffsetState.value + dragAmount.y
                                dragOffsetState.value = newOffset

                                // Calculate target index based on drag offset
                                val targetIndex = when {
                                    newOffset < -height / 2 && currentIndex > 0 -> currentIndex - 1
                                    newOffset > height / 2 && currentIndex < tracks.size - 1 -> currentIndex + 1
                                    else -> currentIndex
                                }

                                // If we've crossed into another item, perform the swap
                                if (targetIndex != currentIndex) {
                                    onReorder(currentIndex, targetIndex)
                                    draggedIndexState.value = targetIndex
                                    dragOffsetState.value = 0f
                                }
                            },
                            onDragEnd = {
                                draggedIndexState.value = null
                                dragOffsetState.value = 0f
                            },
                            onDragCancel = {
                                draggedIndexState.value = null
                                dragOffsetState.value = 0f
                            },
                        )
                    },
            ) {
                TrackRow(
                    track = track,
                    isDragging = isDragging,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    onLayout = { size ->
                        itemHeights.value = itemHeights.value + (index to size.height.toFloat())
                    },
                )
            }
        }
    }
}

/**
 * A single track row showing title, artist, and duration.
 */
@Composable
private fun TrackRow(
    track: Track,
    isDragging: Boolean = false,
    modifier: Modifier = Modifier,
    onLayout: (size: androidx.compose.ui.unit.IntSize) -> Unit = {},
) {
    Layout(
        content = {
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = formatDuration(track.durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val placeable = measurables[0].measure(constraints)
        val width = placeable.width
        val height = placeable.height
        onLayout(androidx.compose.ui.unit.IntSize(width, height))
        layout(width, height) {
            placeable.placeRelative(0, 0)
        }
    }
}

/**
 * Formats duration in milliseconds as "m:ss" (e.g., "3:45").
 */
private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun PlaylistDetailScreenLoadingPreview() {
    SonataTheme {
        PlaylistDetailScreen(
            state = PlaylistDetailUiState.Loading,
            onReorder = { _, _ -> },
            onNotFound = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun PlaylistDetailScreenNotFoundPreview() {
    SonataTheme {
        PlaylistDetailScreen(
            state = PlaylistDetailUiState.NotFound,
            onReorder = { _, _ -> },
            onNotFound = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun PlaylistDetailScreenEmptyPreview() {
    SonataTheme {
        PlaylistDetailScreen(
            state = PlaylistDetailUiState.Loaded("My Playlist", emptyList()),
            onReorder = { _, _ -> },
            onNotFound = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun PlaylistDetailScreenLoadedPreview() {
    SonataTheme {
        val fakeTracks = listOf(
            Track(
                id = 1,
                title = "Song Title One",
                artist = "Artist Name",
                artistId = 10,
                album = "Album Name",
                albumId = 100,
                durationMs = 225000, // 3:45
                trackNumber = 1,
                dateAddedSeconds = 1234567890,
                contentUri = Uri.parse("content://media/external/audio/media/1"),
                albumArtUri = Uri.parse("content://media/external/audio/albumart/100"),
            ),
            Track(
                id = 2,
                title = "Another Song",
                artist = "Different Artist",
                artistId = 11,
                album = "Different Album",
                albumId = 101,
                durationMs = 180000, // 3:00
                trackNumber = 2,
                dateAddedSeconds = 1234567900,
                contentUri = Uri.parse("content://media/external/audio/media/2"),
                albumArtUri = Uri.parse("content://media/external/audio/albumart/101"),
            ),
            Track(
                id = 3,
                title = "Yet Another Track",
                artist = "Yet Another Artist",
                artistId = 12,
                album = "Yet Another Album",
                albumId = 102,
                durationMs = 300000, // 5:00
                trackNumber = 3,
                dateAddedSeconds = 1234567910,
                contentUri = Uri.parse("content://media/external/audio/media/3"),
                albumArtUri = Uri.parse("content://media/external/audio/albumart/102"),
            ),
        )
        PlaylistDetailScreen(
            state = PlaylistDetailUiState.Loaded("My Playlist", fakeTracks),
            onReorder = { _, _ -> },
            onNotFound = {},
        )
    }
}
