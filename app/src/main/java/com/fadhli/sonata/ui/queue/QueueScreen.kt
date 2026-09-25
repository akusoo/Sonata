package com.fadhli.sonata.ui.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.fadhli.sonata.R
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.ConfirmationDialog
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.common.EqualizerBars
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.UnderlineButton
import com.fadhli.sonata.ui.common.UnderlineButtonStyle
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.common.contentUriForArt
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataTheme
import kotlin.math.roundToInt

private val NOW_PLAYING_ART = 46.dp
private val UP_NEXT_ART = 40.dp

private val SectionLabelStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 10.5.sp,
    letterSpacing = 0.12.em,
)

private val HandleStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 16.sp,
)

/**
 * Queue management screen: [PlaybackUiState.queue] in actual play order (see
 * `PlaybackStateMapper.queueInPlayOrder`: the list already follows shuffle
 * order when shuffle is on, so an index here always means "the Nth thing
 * skip-next will play"), split into two sections. Fully stateless.
 *
 * - Empty queue: [EmptyState].
 * - NOW PLAYING: the current item (at [PlaybackUiState.currentMediaItemIndex]),
 *   with the EQ bars in front of its art. It is not draggable, removable or
 *   tappable: it is already playing.
 * - UP NEXT: everything after it, with `clear` on the label's line. Rows are
 *   reorderable (drag the `≡` handle) and removable, and tapping one skips to
 *   it. The list shows only the rows AFTER the current item, so every index
 *   handed to [onQueueItemClick] / [onReorder] / [onRemove] is mapped back to
 *   the REAL queue index with [upNextQueueIndex]; a drag can only land inside
 *   UP NEXT.
 * - `clear` opens a confirmation dialog; confirming calls [onClear] (which
 *   removes everything but the current item and keeps it playing).
 *
 * Known trade-offs:
 * - The `key` mixes the real queue index in with `trackId`: a track can be
 *   queued more than once, so `trackId` alone is not unique, and a reordered
 *   row is treated as a new item at its position (there is no local animation
 *   to preserve, [onReorder] recomputes the whole [PlaybackUiState]).
 * - Only the dragged row moves during a drag; the target index is still
 *   computed correctly at drop time (see [dragTargetIndex]).
 * - The drag maths uses the dragged row's own height (measured when the drag starts) as
 *   the step per item, so a much taller neighbour can make the drop feel off by one.
 */
@Composable
fun QueueScreen(
    state: PlaybackUiState,
    onQueueItemClick: (index: Int) -> Unit,
    onReorder: (from: Int, to: Int) -> Unit,
    onRemove: (index: Int) -> Unit,
    onClear: () -> Unit = {},
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        header()

        if (state.queue.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.QueueMusic,
                title = stringResource(R.string.queue_empty_title),
                body = stringResource(R.string.queue_empty_body),
                modifier = Modifier.weight(1f),
            )
            return@Column
        }

        val queue = state.queue
        val currentIndex = state.currentMediaItemIndex
        val hasCurrent = hasCurrentRow(queue.size, currentIndex)
        val upNextSize = upNextCount(queue.size, currentIndex)

        var showClearDialog by rememberSaveable { mutableStateOf(false) }
        // Nothing left to clear (the last up-next row went, or the queue ended): close the dialog.
        LaunchedEffect(upNextSize == 0) { if (upNextSize == 0) showClearDialog = false }

        // Drag-to-reorder state. The dragged row is remembered by its REAL queue index, not its position
        // in UP NEXT: positions shift when the current item advances mid-drag, the real index does not.
        // Transient interaction state, not business state, like NowPlayingScreen's scrub-drag value.
        var draggedRealIndex by remember { mutableStateOf<Int?>(null) }
        var dragOffsetPx by remember { mutableFloatStateOf(0f) }
        var itemHeightPx by remember { mutableFloatStateOf(0f) }

        // The current item advancing cancels an in-flight drag's gesture without a callback: reset.
        LaunchedEffect(currentIndex) {
            draggedRealIndex = null
            dragOffsetPx = 0f
        }

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            if (hasCurrent) {
                item(key = "nowPlayingLabel") {
                    SectionLabel(text = stringResource(R.string.queue_section_now_playing))
                }
                item(key = "nowPlaying") {
                    NowPlayingRow(item = queue[currentIndex], isPlaying = state.isPlaying)
                }
            }
            if (upNextSize > 0) {
                item(key = "upNextLabel") {
                    SectionLabel(
                        text = stringResource(R.string.queue_section_up_next),
                        trailing = {
                            UnderlineButton(
                                text = stringResource(R.string.queue_clear),
                                onClick = { showClearDialog = true },
                                style = UnderlineButtonStyle.Destructive,
                                contentDescription = stringResource(R.string.queue_clear_content_description),
                            )
                        },
                    )
                }
                itemsIndexed(
                    items = queue.subList(upNextQueueIndex(0, currentIndex), queue.size),
                    key = { position, item -> "${upNextQueueIndex(position, currentIndex)}-${item.trackId}" },
                ) { position, item ->
                    val realIndex = upNextQueueIndex(position, currentIndex)
                    val isDragged = draggedRealIndex == realIndex
                    UpNextRow(
                        item = item,
                        showDivider = showsDividerAfter(position, upNextSize) && !isDragged,
                        onClick = { onQueueItemClick(realIndex) },
                        onRemoveClick = { onRemove(realIndex) },
                        onDragStart = { rowHeightPx ->
                            draggedRealIndex = realIndex
                            dragOffsetPx = 0f
                            itemHeightPx = rowHeightPx
                        },
                        onDrag = { delta -> dragOffsetPx += delta },
                        onDragEnd = {
                            val from = draggedRealIndex
                            // Only a row still in UP NEXT can be dropped (it may have become the current item).
                            if (from != null && from > currentIndex && from < queue.size) {
                                val fromPosition = from - (currentIndex.coerceAtLeast(-1) + 1)
                                val target = dragTargetIndex(
                                    draggedIndex = fromPosition,
                                    dragOffsetPx = dragOffsetPx,
                                    itemHeightPx = itemHeightPx,
                                    itemCount = upNextSize,
                                )
                                if (target != fromPosition) onReorder(from, upNextQueueIndex(target, currentIndex))
                            }
                            draggedRealIndex = null
                            dragOffsetPx = 0f
                        },
                        // A cancelled gesture (the system took the touch) must not reorder.
                        onDragCancel = {
                            draggedRealIndex = null
                            dragOffsetPx = 0f
                        },
                        onMoveUp = if (position > 0) {
                            { onReorder(realIndex, upNextQueueIndex(position - 1, currentIndex)) }
                        } else {
                            null
                        },
                        onMoveDown = if (position < upNextSize - 1) {
                            { onReorder(realIndex, upNextQueueIndex(position + 1, currentIndex)) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .graphicsLayer { translationY = if (isDragged) dragOffsetPx else 0f }
                            .zIndex(if (isDragged) 1f else 0f)
                            .then(if (isDragged) Modifier.background(MaterialTheme.colorScheme.surfaceVariant) else Modifier),
                    )
                }
            }
        }

        if (showClearDialog) {
            ConfirmationDialog(
                title = stringResource(R.string.queue_clear_title),
                body = stringResource(R.string.queue_clear_body),
                dismissLabel = stringResource(R.string.queue_clear_cancel),
                confirmLabel = stringResource(R.string.queue_clear_confirm),
                onDismissRequest = { showClearDialog = false },
                onConfirm = {
                    showClearDialog = false
                    onClear()
                },
                destructive = true,
            )
        }
    }
}

/**
 * A section label: [text] in mono bold 10.5sp, uppercase, ink-soft, a 1dp rule (ink-soft at 35%)
 * filling the row, and an optional [trailing] control at the end (the UP NEXT `clear`).
 * Local to the queue for now: the shared `SectionHeader` is being built in 3c-5a and does not exist
 * on this branch, so the two are to be unified after both merge. TalkBack reads the natural-case
 * text once, as a heading; the trailing control stays its own stop.
 */
@Composable
private fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .fillMaxWidth()
            // The trailing UnderlineButton pads its label by 8dp, so pull the row's end in by that much.
            .padding(start = SCREEN_SIDE_PADDING, end = if (trailing != null) SCREEN_SIDE_PADDING - 8.dp else SCREEN_SIDE_PADDING)
            .sizeIn(minHeight = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text.uppercase(),
            style = SectionLabelStyle,
            color = color,
            modifier = Modifier.clearAndSetSemantics {
                heading()
                contentDescription = text
            },
        )
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(color.copy(alpha = 0.35f)),
        )
        if (trailing != null) {
            Spacer(Modifier.width(4.dp))
            trailing()
        }
    }
}

/** The current item: EQ bars in front of a 46dp art tile, title and artist. Static, no controls. */
@Composable
private fun NowPlayingRow(item: QueueItem, isPlaying: Boolean) {
    LedgerRow(
        title = item.title,
        secondary = item.artist,
        onClick = null,
        showDivider = false,
        // Not clickable, so nothing merges the title and artist by itself: make them one TalkBack stop.
        modifier = Modifier.semantics(mergeDescendants = true) {},
        leading = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Decorative (hidden by EqualizerBars itself); it sits where a track number would.
                EqualizerBars(isPlaying = isPlaying, height = 16.dp)
                Spacer(Modifier.width(10.dp))
                AlbumArt(
                    contentUri = item.contentUriForArt(),
                    shapeKey = item.trackId,
                    cellSize = cellSizeForTile(NOW_PLAYING_ART),
                    contentDescription = null,
                    modifier = Modifier.size(NOW_PLAYING_ART),
                )
            }
        },
    )
}

/**
 * An UP NEXT row: `≡` drag handle, 40dp art, title and artist, `remove`. Tapping it skips to it. The
 * handle is the one place to touch-drag; for TalkBack the row is one merged stop that carries the
 * move up / move down actions (the handle's semantics merge into it), with `remove` its own button. The drag callbacks are read through [rememberUpdatedState]: the handle's
 * pointerInput coroutine is not relaunched when a reorder shifts positions or the list size.
 */
@Composable
private fun UpNextRow(
    item: QueueItem,
    showDivider: Boolean,
    onClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onDragStart: (rowHeightPx: Float) -> Unit,
    onDrag: (deltaY: Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val moveUpLabel = stringResource(R.string.move_up_action_label)
    val moveDownLabel = stringResource(R.string.move_down_action_label)
    val removeDescription = stringResource(R.string.queue_remove_named_content_description, item.title)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    var rowHeightPx by remember { mutableFloatStateOf(0f) }

    LedgerRow(
        title = item.title,
        secondary = item.artist,
        onClick = onClick,
        showDivider = showDivider,
        modifier = modifier.onGloballyPositioned { rowHeightPx = it.size.height.toFloat() },
        leading = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { currentOnDragStart(rowHeightPx) },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    currentOnDrag(dragAmount.y)
                                },
                                onDragEnd = { currentOnDragEnd() },
                                onDragCancel = { currentOnDragCancel() },
                            )
                        }
                        // The row is clickable, so it merges this handle into ONE stop: the move actions end up on
                        // the row (as before the restyle), and a description here would be read inside the row's
                        // speech. So the handle carries the actions only, no description.
                        .semantics {
                            customActions = buildList {
                                if (onMoveUp != null) add(CustomAccessibilityAction(moveUpLabel) { onMoveUp(); true })
                                if (onMoveDown != null) add(CustomAccessibilityAction(moveDownLabel) { onMoveDown(); true })
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "≡",
                        style = HandleStyle,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
                AlbumArt(
                    contentUri = item.contentUriForArt(),
                    shapeKey = item.trackId,
                    cellSize = QUEUE_ART_CELL,
                    contentDescription = null,
                    modifier = Modifier.padding(start = 4.dp).size(UP_NEXT_ART),
                )
            }
        },
        trailing = {
            UnderlineButton(
                text = stringResource(R.string.queue_remove_label),
                onClick = onRemoveClick,
                style = UnderlineButtonStyle.Destructive,
                contentDescription = removeDescription,
            )
        },
        // The handle has its own 48dp box, so the row's own start padding is trimmed to keep it on the margin.
        contentPadding = PaddingValues(
            start = SCREEN_SIDE_PADDING - 12.dp,
            end = SCREEN_SIDE_PADDING - 8.dp,
            top = 8.dp,
            bottom = 8.dp,
        ),
    )
}

/**
 * Halftone cell for the 40dp queue-row thumbnails: the 48dp rows' cell scaled
 * with the tile (4.5dp * 40/48 = 3.75dp, rounded down to 3.5dp) so it keeps
 * about the same ~11 dots across as the rows.
 */
private val QUEUE_ART_CELL = 3.5.dp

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

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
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

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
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

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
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
