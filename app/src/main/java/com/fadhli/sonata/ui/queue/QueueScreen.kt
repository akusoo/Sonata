package com.fadhli.sonata.ui.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.fadhli.sonata.R
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.common.contentUriForArt
import com.fadhli.sonata.ui.theme.SonataTheme
import kotlin.math.roundToInt

/**
 * Queue management screen: shows [PlaybackUiState.queue] in actual play
 * order (see `PlaybackStateMapper.queueInPlayOrder` — this list already
 * follows shuffle order when shuffle is on, so indices here always mean
 * "the Nth thing skip-next will play," which is what [onQueueItemClick]/
 * [onReorder]/[onRemove] target). Fully stateless — takes [PlaybackUiState]
 * and forwards intent callbacks, same shape as
 * [com.fadhli.sonata.ui.nowplaying.NowPlayingScreen].
 *
 * - Empty queue: [EmptyState].
 * - Non-empty: [LazyColumn] of rows. The row at
 *   [PlaybackUiState.currentMediaItemIndex] is tinted with
 *   `primaryContainer` to show what's currently playing.
 * - Tap a row -> [onQueueItemClick]. A trailing delete [IconButton] ->
 *   [onRemove] (chosen over swipe-to-dismiss specifically so it can't
 *   conflict with the drag-handle gesture below — both live in the same
 *   row). A leading drag handle, dragged with [detectDragGestures] ->
 *   [onReorder] on drop.
 *
 * Known trade-offs (see this task's report for the full writeup):
 * - [itemsIndexed]'s `key` mixes in `index` alongside `trackId` — a track
 *   can legitimately appear more than once in a queue, so `trackId` alone
 *   isn't unique across rows. Keying on index means Compose treats a
 *   reordered row as a "new" item at its old position rather than animating
 *   the same identity to a new position; acceptable since [onReorder] causes
 *   a full [PlaybackUiState] recompute upstream anyway (no local animation
 *   to preserve).
 * - Only the dragged row moves during a drag (via `graphicsLayer`); sibling
 *   rows don't live-shift to preview the drop position. The target index is
 *   still computed correctly at drop time (see [dragTargetIndex]), this is
 *   a visual simplification, not a correctness gap.
 * - Item height is measured from whichever row lays out first and assumed
 *   uniform across all rows for the drag math — true today (every row is a
 *   single-line title/artist layout), would need per-row measurement if a
 *   future row height ever varies.
 */
@Composable
fun QueueScreen(
    state: PlaybackUiState,
    onQueueItemClick: (index: Int) -> Unit,
    onReorder: (from: Int, to: Int) -> Unit,
    onRemove: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.queue.isEmpty()) {
        EmptyState(
            icon = Icons.Filled.QueueMusic,
            title = stringResource(R.string.queue_empty_title),
            body = stringResource(R.string.queue_empty_body),
            modifier = modifier,
        )
        return
    }

    // Drag-to-reorder state. Transient interaction state, not business
    // state — same pattern as NowPlayingScreen's ScrubBar drag value.
    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var itemHeightPx by remember { mutableFloatStateOf(0f) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
    ) {
        itemsIndexed(
            items = state.queue,
            // index folded into the key: a track can be queued more than
            // once, so `trackId` alone can collide across rows. See the
            // class kdoc's trade-off note.
            key = { index, item -> "$index-${item.trackId}" },
        ) { index, item ->
            val isDragged = draggedIndex == index
            QueueRow(
                item = item,
                isCurrent = index == state.currentMediaItemIndex,
                onClick = { onQueueItemClick(index) },
                onRemoveClick = { onRemove(index) },
                onDragStart = {
                    draggedIndex = index
                    dragOffsetPx = 0f
                },
                onDrag = { delta -> dragOffsetPx += delta },
                onDragEnd = {
                    val from = draggedIndex
                    if (from != null) {
                        val target = dragTargetIndex(
                            draggedIndex = from,
                            dragOffsetPx = dragOffsetPx,
                            itemHeightPx = itemHeightPx,
                            itemCount = state.queue.size,
                        )
                        if (target != from) onReorder(from, target)
                    }
                    draggedIndex = null
                    dragOffsetPx = 0f
                },
                onMoveUp = if (index > 0) ({ onReorder(index, index - 1) }) else null,
                onMoveDown = if (index < state.queue.lastIndex) ({ onReorder(index, index + 1) }) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coordinates ->
                        itemHeightPx = coordinates.size.height.toFloat()
                    }
                    .graphicsLayer {
                        translationY = if (isDragged) dragOffsetPx else 0f
                    }
                    .zIndex(if (isDragged) 1f else 0f),
            )
        }
    }
}

@Composable
private fun QueueRow(
    item: QueueItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (deltaY: Float) -> Unit,
    onDragEnd: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val moveUpLabel = stringResource(R.string.move_up_action_label)
    val moveDownLabel = stringResource(R.string.move_down_action_label)

    Row(
        modifier = modifier
            .background(
                if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background,
            )
            .clickable(onClick = onClick)
            .semantics {
                customActions = buildList {
                    if (onMoveUp != null) {
                        add(CustomAccessibilityAction(moveUpLabel) { onMoveUp(); true })
                    }
                    if (onMoveDown != null) {
                        add(CustomAccessibilityAction(moveDownLabel) { onMoveDown(); true })
                    }
                }
            }
            // Start padding is 4dp, not 16dp: the drag handle below is a 48dp
            // touch target with the 24dp icon centered in it, so its own 12dp
            // inset puts the icon back at the same 16dp x-position as before.
            .padding(start = 4.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { onDragStart() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDrag(dragAmount.y)
                        },
                        onDragEnd = onDragEnd,
                        onDragCancel = onDragEnd,
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.DragHandle,
                contentDescription = stringResource(R.string.queue_drag_handle_content_description),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        AlbumArt(
            contentUri = item.contentUriForArt(),
            contentDescription = null,
            modifier = Modifier
                .size(40.dp)
                .padding(end = 12.dp),
            placeholder = { ArtworkPlaceholder(isCurrent = isCurrent, modifier = Modifier.fillMaxSize()) },
        )

        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = item.artist,
                style = MaterialTheme.typography.bodySmall,
                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconButton(onClick = onRemoveClick) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.queue_remove_content_description),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Small artwork placeholder, matching `NowPlayingScreen.AlbumArtPlaceholder`'s
 * style at queue-row scale. Shown underneath
 * [com.fadhli.sonata.ui.common.AlbumArt]'s async image until/unless art
 * resolves for the row's track.
 */
@Composable
private fun ArtworkPlaceholder(
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(6.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Converts a drag's accumulated vertical offset into a target queue index,
 * pulled out as a pure function so this arithmetic is unit-testable without
 * a real drag gesture or `LazyColumn` layout pass (see `QueueDragMathTest`).
 *
 * Rounds the offset to the nearest whole item ([itemHeightPx]) moved, then
 * clamps into `[0, itemCount - 1]` so a drag released past either end of the
 * list lands on the nearest valid index instead of overshooting. An
 * unmeasured (`<= 0`) [itemHeightPx] or an empty list is a safe no-op —
 * returns [draggedIndex] unchanged rather than dividing by zero or producing
 * a nonsensical target.
 */
internal fun dragTargetIndex(draggedIndex: Int, dragOffsetPx: Float, itemHeightPx: Float, itemCount: Int): Int {
    if (itemHeightPx <= 0f || itemCount <= 0) return draggedIndex
    val indexDelta = (dragOffsetPx / itemHeightPx).roundToInt()
    return (draggedIndex + indexDelta).coerceIn(0, itemCount - 1)
}

// Previews

@Preview(showBackground = true)
@Composable
private fun QueueScreenEmptyPreview() {
    SonataTheme {
        QueueScreen(
            state = PlaybackUiState.DISCONNECTED,
            onQueueItemClick = {},
            onReorder = { _, _ -> },
            onRemove = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun QueueScreenLoadedPreview() {
    SonataTheme {
        QueueScreen(
            state = PlaybackUiState(
                isConnected = true,
                currentMediaItemIndex = 1,
                queue = listOf(
                    QueueItem(trackId = 1, title = "Sunspot", artist = "Warp", album = "Waves", artworkUri = null),
                    QueueItem(trackId = 2, title = "Song Title Two", artist = "Artist Two", album = "Album Two", artworkUri = null),
                    QueueItem(trackId = 3, title = "Song Title Three", artist = "Artist Three", album = "Album Three", artworkUri = null),
                    QueueItem(trackId = 4, title = "Song Title Four", artist = "Artist Four", album = "Album Four", artworkUri = null),
                ),
            ),
            onQueueItemClick = {},
            onReorder = { _, _ -> },
            onRemove = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun QueueScreenShuffleHighlightedPreview() {
    SonataTheme {
        QueueScreen(
            state = PlaybackUiState(
                isConnected = true,
                currentMediaItemIndex = 0,
                shuffleModeEnabled = true,
                queue = listOf(
                    // Deliberately not id-ascending, to preview what a
                    // shuffle-order queue (see PlaybackStateMapper's fix)
                    // actually looks like on screen: the highlighted
                    // "currently playing" row is whichever one is actually
                    // playing, not necessarily the first-added track.
                    QueueItem(trackId = 3, title = "Currently Playing (shuffled)", artist = "Artist Three", album = "Album Three", artworkUri = null),
                    QueueItem(trackId = 1, title = "Sunspot", artist = "Warp", album = "Waves", artworkUri = null),
                    QueueItem(trackId = 4, title = "Song Title Four", artist = "Artist Four", album = "Album Four", artworkUri = null),
                    QueueItem(trackId = 2, title = "Song Title Two", artist = "Artist Two", album = "Album Two", artworkUri = null),
                ),
            ),
            onQueueItemClick = {},
            onReorder = { _, _ -> },
            onRemove = {},
        )
    }
}
