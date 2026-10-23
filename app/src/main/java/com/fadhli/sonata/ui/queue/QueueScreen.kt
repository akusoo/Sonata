package com.fadhli.sonata.ui.queue

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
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
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.common.UnderlineButton
import com.fadhli.sonata.ui.common.UnderlineButtonStyle
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.common.contentUriForArt
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataTheme
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

private val NOW_PLAYING_ART = 46.dp
private val UP_NEXT_ART = 40.dp

private val MoreLineStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 11.sp,
)

/**
 * Queue management screen: [PlaybackUiState.queue] in actual play order (see
 * `PlaybackStateMapper.queueInPlayOrder`: the list already follows shuffle
 * order when shuffle is on, so an index here always means "the Nth thing
 * skip-next will play"), split into up to three sections, top to bottom HISTORY, NOW PLAYING, UP NEXT. Fully stateless.
 *
 * - Empty queue: [EmptyState].
 * - NOW PLAYING: the current item (at [PlaybackUiState.currentMediaItemIndex]),
 *   with the EQ bars in front of its art. It is not draggable, removable or
 *   tappable: it is already playing.
 * - UP NEXT: the first 20 items after it (a display cap; `+N more` under the last row says how many
 *   are not listed), with `clear` on the label's line. `clear` still removes every item. Rows are
 *   reorderable (drag the `≡` handle) and removable, and tapping one skips to
 *   it. The list shows only the rows AFTER the current item, so every index
 *   handed to [onQueueItemClick] / [onReorder] / [onRemove] is mapped back to
 *   the REAL queue index with [upNextQueueIndex]; a drag can only land inside
 *   UP NEXT's listed rows (reorder past row 20 is not supported).
 * - HISTORY (above NOW PLAYING): [PlaybackUiState.history] (up to 20 newest shown, oldest first so the
 *   latest is right above NOW PLAYING) as tappable rows (tap replays, see [onHistoryItemClick]) in a
 *   box five rows tall that scrolls on its own, opened at the bottom. Hidden when there is no history.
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
    onHistoryItemClick: (QueueItem) -> Unit = {},
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        header()

        if (state.queue.isEmpty()) {
            EmptyState(
                icon = SonataIcons.Queue,
                title = stringResource(R.string.queue_empty_title),
                body = stringResource(R.string.queue_empty_body),
                modifier = Modifier.weight(1f),
            )
            return@Column
        }

        val queue = state.queue
        val currentIndex = state.currentMediaItemIndex
        val hasCurrent = hasCurrentRow(queue.size, currentIndex)
        // upNextSize is every row after the current one (drives clear / the dialog); only the first
        // `shownCount` are drawn, the rest are summed up by a "+N more" line.
        val upNextSize = upNextCount(queue.size, currentIndex)
        val shownCount = displayedUpNextCount(queue.size, currentIndex)
        val hiddenCount = hiddenUpNextCount(queue.size, currentIndex)
        val history = historyDisplayOrder(state.history)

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
            // Hidden entirely when nothing has been played yet.
            if (history.isNotEmpty()) {
                item(key = "historyLabel") {
                    SectionHeader(text = stringResource(R.string.queue_section_history))
                }
                item(key = "history") {
                    HistoryBox(history = history, onItemClick = onHistoryItemClick)
                }
            }
            if (hasCurrent) {
                item(key = "nowPlayingLabel") {
                    SectionHeader(text = stringResource(R.string.queue_section_now_playing))
                }
                item(key = "nowPlaying") {
                    NowPlayingRow(item = queue[currentIndex], isPlaying = state.isPlaying)
                }
            }
            if (upNextSize > 0) {
                item(key = "upNextLabel") {
                    // The shared SectionHeader has no trailing slot, so `clear` sits beside it in a row.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionHeader(
                            text = stringResource(R.string.queue_section_up_next),
                            modifier = Modifier.weight(1f),
                        )
                        UnderlineButton(
                            text = stringResource(R.string.queue_clear),
                            onClick = { showClearDialog = true },
                            style = UnderlineButtonStyle.Destructive,
                            contentDescription = stringResource(R.string.queue_clear_content_description),
                            modifier = Modifier.padding(end = SCREEN_SIDE_PADDING - 8.dp),
                        )
                    }
                }
                itemsIndexed(
                    items = queue.subList(upNextQueueIndex(0, currentIndex), upNextQueueIndex(shownCount, currentIndex)),
                    key = { position, item -> "${upNextQueueIndex(position, currentIndex)}-${item.trackId}" },
                ) { position, item ->
                    val realIndex = upNextQueueIndex(position, currentIndex)
                    val isDragged = draggedRealIndex == realIndex
                    UpNextRow(
                        item = item,
                        showDivider = showsDividerAfter(position, shownCount) && !isDragged,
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
                                    itemCount = shownCount,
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
                        onMoveDown = if (position < shownCount - 1) {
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
                if (hiddenCount > 0) {
                    item(key = "upNextMore") {
                        Text(
                            text = stringResource(R.string.queue_up_next_more, hiddenCount),
                            style = MoreLineStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp),
                        )
                    }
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
 * The HISTORY rows (oldest first, so the newest touches NOW PLAYING) in a box exactly
 * [HISTORY_VISIBLE_ROWS] rows tall that scrolls on its own. It opens scrolled to the bottom and
 * returns there when a new track lands in history. Up to five rows it is as tall as its content.
 * The row height is measured (font scale changes it); 64dp (40dp art + 24dp padding) until then.
 */
@Composable
private fun HistoryBox(history: List<QueueItem>, onItemClick: (QueueItem) -> Unit) {
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    var rowHeightPx by remember { mutableFloatStateOf(0f) }
    val maxHeight = if (rowHeightPx > 0f) {
        with(density) { (rowHeightPx * HISTORY_VISIBLE_ROWS).toDp() }
    } else {
        64.dp * HISTORY_VISIBLE_ROWS
    }
    val newest = history.last()
    LaunchedEffect(newest.trackId, history.size) {
        // maxValue is Int.MAX_VALUE until the first layout pass has measured the content.
        val max = snapshotFlow { scrollState.maxValue }.first { it != Int.MAX_VALUE }
        scrollState.scrollTo(max)
    }
    Column(modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight).verticalScroll(scrollState)) {
        history.forEachIndexed { position, item ->
            HistoryRow(
                item = item,
                showDivider = showsDividerAfter(position, history.size),
                onClick = { onItemClick(item) },
                modifier = if (position == 0) {
                    Modifier.onSizeChanged { rowHeightPx = it.height.toFloat() }
                } else {
                    Modifier
                },
            )
        }
    }
}

/** A HISTORY row: 40dp art, title and artist. Tap replays it ([QueueViewModel.onHistoryItemClick]); no handle or remove. */
@Composable
private fun HistoryRow(item: QueueItem, showDivider: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    LedgerRow(
        modifier = modifier,
        title = item.title,
        secondary = item.artist,
        onClick = onClick,
        showDivider = showDivider,
        leading = {
            AlbumArt(
                contentUri = item.contentUriForArt(),
                shapeKey = item.trackId,
                cellSize = QUEUE_ART_CELL,
                contentDescription = null,
                modifier = Modifier.size(UP_NEXT_ART),
            )
        },
    )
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
                    Icon(
                        imageVector = SonataIcons.DragHandle,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp).clearAndSetSemantics {},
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
