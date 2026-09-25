package com.fadhli.sonata.ui.playlist

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.common.HalftonePlaceholder
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.UnderlineButton
import com.fadhli.sonata.ui.common.UnderlineButtonStyle
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.common.formatHoursMinutes
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.nowplaying.formatDuration
import com.fadhli.sonata.ui.queue.dragTargetIndex
import com.fadhli.sonata.ui.theme.ArchivoBlack
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataShock
import com.fadhli.sonata.ui.theme.SonataTheme

private val TILE_SIZE = 120.dp
private val COLLAGE_BACK_OFFSET_X = 8.dp
private val COLLAGE_BACK_OFFSET_Y = 6.dp
private val VIEW_ART_SIZE = 46.dp
private val EDIT_ART_SIZE = 40.dp

/** Shifts a lifted row 6dp right, per the edit-mode board. */
private val LIFT_OFFSET_X = 6.dp
private val INSERTION_RULE_HEIGHT = 2.dp

private val PlaylistTitleStyle = TextStyle(
    fontFamily = ArchivoBlack,
    fontWeight = FontWeight.Black,
    fontSize = 24.sp,
    lineHeight = 24.sp,
)

private val MetaStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 10.5.sp,
)

private val HandleStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 16.sp,
)

/**
 * Playlist detail: the header (a two-print collage of the first track's art,
 * name, `N tracks · Hh Mm`, and `unpin` when pinned), the `play all` /
 * `shuffle` / `edit` action row, and the tracks as ledger rows.
 *
 * Two modes, toggled by `edit` / `done` (plain saveable UI state, not owned by
 * the view model):
 * - View: a row plays from that track; no drag, no remove.
 * - Edit: each row is a `≡` drag handle, the art, the title and a `remove`
 *   button. Dragging the handle reorders on drop ([onReorder], the drop index
 *   from `dragTargetIndex`), with an accentStrong insertion rule where it will
 *   land. Rows are not tappable in edit mode.
 *
 * - [PlaylistDetailUiState.Loading]: centered [LoadingIndicator].
 * - [PlaylistDetailUiState.NotFound]: the playlist is gone. Renders nothing and
 *   calls [onNotFound] once so the caller can navigate back.
 * - [PlaylistDetailUiState.Loaded] with no tracks: the header and an [EmptyState].
 */
@Composable
fun PlaylistDetailScreen(
    state: PlaylistDetailUiState,
    onReorder: (fromIndex: Int, toIndex: Int) -> Unit,
    onNotFound: () -> Unit,
    onBrowseLibrary: () -> Unit = {},
    onPlayAll: () -> Unit = {},
    onShuffle: () -> Unit = {},
    onTrackClick: (index: Int) -> Unit = {},
    onRemove: (trackId: Long) -> Unit = {},
    onUnpin: () -> Unit = {},
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var editMode by rememberSaveable { mutableStateOf(false) }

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
                // Removing the last track leaves nothing to edit (and no `done` button on the empty
                // state), so leave edit mode.
                LaunchedEffect(state.tracks.isEmpty()) {
                    if (state.tracks.isEmpty()) editMode = false
                }
                if (state.tracks.isEmpty()) {
                    PlaylistHeader(state, onUnpin)
                    EmptyState(
                        icon = Icons.Filled.PlaylistAdd,
                        title = stringResource(R.string.playlist_detail_empty_title),
                        body = stringResource(R.string.playlist_detail_empty_body),
                        actionLabel = stringResource(R.string.playlist_detail_empty_button),
                        onAction = onBrowseLibrary,
                    )
                } else {
                    TrackList(
                        state = state,
                        editMode = editMode,
                        onEditModeChange = { editMode = it },
                        onReorder = onReorder,
                        onPlayAll = onPlayAll,
                        onShuffle = onShuffle,
                        onTrackClick = onTrackClick,
                        onRemove = onRemove,
                        onUnpin = onUnpin,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackList(
    state: PlaylistDetailUiState.Loaded,
    editMode: Boolean,
    onEditModeChange: (Boolean) -> Unit,
    onReorder: (fromIndex: Int, toIndex: Int) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (index: Int) -> Unit,
    onRemove: (trackId: Long) -> Unit,
    onUnpin: () -> Unit,
) {
    val tracks = state.tracks
    // Drag state lives here, above the rows: a row's own pointerInput coroutine is not relaunched
    // on recomposition, so it must read these through the state objects, at the point of use.
    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var itemHeightPx by remember { mutableFloatStateOf(0f) }
    // Where the dragged row would land if dropped now (the same maths as the drop itself). A derived
    // state, so the list recomposes when the TARGET changes, not on every pointer delta.
    val dropTarget by remember(tracks.size) {
        derivedStateOf {
            draggedIndex?.let { dragTargetIndex(it, dragOffsetPx, itemHeightPx, tracks.size) }
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "header") { PlaylistHeader(state, onUnpin) }
        item(key = "actions") {
            PlaylistActions(
                editMode = editMode,
                onEditModeChange = onEditModeChange,
                onPlayAll = onPlayAll,
                onShuffle = onShuffle,
            )
        }
        itemsIndexed(items = tracks, key = { _, track -> track.id }) { index, track ->
            if (!editMode) {
                LedgerRow(
                    title = track.title,
                    secondary = track.artist,
                    onClick = { onTrackClick(index) },
                    showDivider = showsDividerAfter(index, tracks.size),
                    leading = {
                        AlbumArt(
                            contentUri = track.contentUri,
                            shapeKey = track.id,
                            cellSize = cellSizeForTile(VIEW_ART_SIZE),
                            contentDescription = null,
                            modifier = Modifier.size(VIEW_ART_SIZE),
                        )
                    },
                    trailing = {
                        Text(
                            text = formatDuration(track.durationMs),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
            } else {
                // Read once, so the comparisons below smart-cast (these are delegated properties).
                val dragged = draggedIndex
                val target = dropTarget
                val isDragged = dragged == index
                val rule = when {
                    dragged == null || target == null || target == dragged -> null
                    index == target && target > dragged -> InsertionRule.Below
                    index == target && target < dragged -> InsertionRule.Above
                    else -> null
                }
                EditRow(
                    track = track,
                    isDragged = isDragged,
                    // The lifted row hides its own divider, per the board.
                    showDivider = showsDividerAfter(index, tracks.size) && !isDragged,
                    insertionRule = rule,
                    onRemove = { onRemove(track.id) },
                    onDragStart = { rowHeightPx ->
                        draggedIndex = index
                        dragOffsetPx = 0f
                        // The dragged row's own height (rows vary: a title can wrap to two lines).
                        itemHeightPx = rowHeightPx
                    },
                    onDrag = { delta -> dragOffsetPx += delta },
                    onDragEnd = {
                        val from = draggedIndex
                        if (from != null) {
                            val target = dragTargetIndex(from, dragOffsetPx, itemHeightPx, tracks.size)
                            if (target != from) onReorder(from, target)
                        }
                        draggedIndex = null
                        dragOffsetPx = 0f
                    },
                    // A cancelled gesture (the system took the touch) must not reorder.
                    onDragCancel = {
                        draggedIndex = null
                        dragOffsetPx = 0f
                    },
                    onMoveUp = if (index > 0) ({ onReorder(index, index - 1) }) else null,
                    onMoveDown = if (index < tracks.lastIndex) ({ onReorder(index, index + 1) }) else null,
                    modifier = Modifier
                        .graphicsLayer { translationY = if (isDragged) dragOffsetPx else 0f }
                        .zIndex(if (isDragged) 1f else 0f),
                )
            }
        }
    }
}

private enum class InsertionRule { Above, Below }

/**
 * The header: a collage tile (the first track's halftone art, printed twice, the
 * back one offset and fainter; when pinned a tape strip like the pinned tiles'),
 * the name, `N tracks · Hh Mm`, and `unpin` when pinned.
 */
@Composable
private fun PlaylistHeader(state: PlaylistDetailUiState.Loaded, onUnpin: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val first = state.tracks.firstOrNull()
    val meta = stringResource(
        R.string.playlist_detail_meta,
        pluralStringResource(R.plurals.playlist_detail_track_count, state.tracks.size, state.tracks.size),
        formatHoursMinutes(state.totalDurationMs),
    )
    Row(
        modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CollageTile(first = first, pinned = state.isPinned)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.playlistName.uppercase(),
                style = PlaylistTitleStyle,
                color = colors.onBackground,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                // TalkBack reads the natural-case name, as a heading.
                modifier = Modifier.semantics {
                    heading()
                    contentDescription = state.playlistName
                },
            )
            Spacer(Modifier.height(6.dp))
            Text(text = meta, style = MetaStyle, color = colors.onSurfaceVariant)
            if (state.isPinned) {
                val unpinDescription = stringResource(R.string.playlist_unpin_content_description, state.playlistName)
                UnpinButton(onUnpin = onUnpin, description = unpinDescription)
            }
        }
    }
}

@Composable
private fun UnpinButton(onUnpin: () -> Unit, description: String) {
    UnderlineButton(
        text = stringResource(R.string.playlist_unpin),
        onClick = onUnpin,
        style = UnderlineButtonStyle.Active,
        contentDescription = description,
        // The button pads its label by 8dp; pull it back so the label lines up with the text above.
        modifier = Modifier.offset(x = (-8).dp),
    )
}

/**
 * One track's art twice: the back print at (-8dp, +6dp) and 45% (like the pinned
 * tiles' back tile), the front print over it, and, when pinned, the tape. Only
 * the first track's art is used: nothing in this app blends art from several
 * tracks, so this is a simplification of the design's "mixed palette".
 */
@Composable
private fun CollageTile(first: Track?, pinned: Boolean) {
    val cell = cellSizeForTile(TILE_SIZE)
    val width = TILE_SIZE + COLLAGE_BACK_OFFSET_X
    Box(modifier = Modifier.size(width = width, height = TILE_TOP + TILE_SIZE + COLLAGE_BACK_OFFSET_Y)) {
        @Composable
        fun Print(modifier: Modifier) {
            if (first != null) {
                AlbumArt(
                    contentUri = first.contentUri,
                    shapeKey = first.id,
                    cellSize = cell,
                    contentDescription = null,
                    modifier = modifier.size(TILE_SIZE),
                )
            } else {
                HalftonePlaceholder(cellSize = cell, shapeKey = 0L, modifier = modifier.size(TILE_SIZE))
            }
        }
        Print(
            Modifier
                .offset(x = 0.dp, y = TILE_TOP + COLLAGE_BACK_OFFSET_Y)
                .alpha(PINNED_BACK_ALPHA),
        )
        Print(Modifier.offset(x = COLLAGE_BACK_OFFSET_X, y = TILE_TOP))
        if (pinned) {
            // Decorative accent (SonataShock is rules and fills only), the same strip as the pinned tiles.
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = COLLAGE_BACK_OFFSET_X + (TILE_SIZE - TAPE_WIDTH) / 2, y = TAPE_TILT_HEADROOM)
                    .size(width = TAPE_WIDTH, height = TAPE_HEIGHT)
                    .graphicsLayer { rotationZ = TAPE_ROTATION_DEGREES }
                    .background(SonataShock.copy(alpha = TAPE_ALPHA)),
            )
        }
    }
}

/** `play all` (solid), `shuffle` (dashed) on the left; `edit` (dashed) on the right, or `done` in edit mode. */
@Composable
private fun PlaylistActions(
    editMode: Boolean,
    onEditModeChange: (Boolean) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // UnderlineButton pads its label by 8dp; pull back so the text sits on the 22dp margin.
            .padding(horizontal = SCREEN_SIDE_PADDING - 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!editMode) {
            UnderlineButton(
                text = stringResource(R.string.playlist_detail_play_all),
                onClick = onPlayAll,
                style = UnderlineButtonStyle.Neutral,
            )
            UnderlineButton(
                text = stringResource(R.string.playlist_detail_shuffle),
                onClick = onShuffle,
                style = UnderlineButtonStyle.Muted,
            )
        }
        Spacer(Modifier.weight(1f))
        if (editMode) {
            UnderlineButton(
                text = stringResource(R.string.playlist_detail_done),
                onClick = { onEditModeChange(false) },
                style = UnderlineButtonStyle.Neutral,
                contentDescription = stringResource(R.string.playlist_detail_done_content_description),
            )
        } else {
            UnderlineButton(
                text = stringResource(R.string.playlist_detail_edit),
                onClick = { onEditModeChange(true) },
                style = UnderlineButtonStyle.Muted,
                contentDescription = stringResource(R.string.playlist_detail_edit_content_description),
            )
        }
    }
}

/**
 * An edit-mode row: `≡` drag handle, 40dp art, title and artist, `remove`. Not
 * tappable. The handle is the one place to drag and the one TalkBack stop for
 * reordering (it carries the move up / move down actions). Lifted (while
 * dragged): 6dp right, on the paper-2 fill, with no divider. The insertion rule,
 * drawn on the row the drop would land next to, is accentStrong (`primary`, not the
 * decorative accent): it tells you where the track will go, so it is information
 * rather than decoration.
 */
@Composable
private fun EditRow(
    track: Track,
    isDragged: Boolean,
    showDivider: Boolean,
    insertionRule: InsertionRule?,
    onRemove: () -> Unit,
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
    val handleDescription = stringResource(R.string.playlist_detail_reorder_content_description, track.title)
    val removeDescription = stringResource(R.string.playlist_detail_remove_content_description, track.title)
    val ruleColor = colors.primary
    // The handle's pointerInput coroutine is NOT relaunched when a reorder changes this row's index or
    // the list size (rows are keyed by track id, so a row survives a reorder), so it must read the
    // current callbacks through these states, at the point of use, or a later drag lifts the wrong row.
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    var rowHeightPx by remember { mutableFloatStateOf(0f) }

    LedgerRow(
        title = track.title,
        secondary = track.artist,
        onClick = null,
        showDivider = showDivider,
        modifier = modifier
            .onGloballyPositioned { rowHeightPx = it.size.height.toFloat() }
            // Offset first, fill second: the paper-2 fill moves with the lifted row.
            .then(if (isDragged) Modifier.offset(x = LIFT_OFFSET_X).background(colors.surfaceVariant) else Modifier)
            .drawWithContent {
                drawContent()
                val stroke = INSERTION_RULE_HEIGHT.toPx()
                when (insertionRule) {
                    InsertionRule.Above ->
                        drawLine(ruleColor, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
                    InsertionRule.Below ->
                        drawLine(ruleColor, Offset(0f, size.height - stroke / 2), Offset(size.width, size.height - stroke / 2), stroke)
                    null -> Unit
                }
            },
        leading = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        // Detect on the handle only (not the whole row), consuming so the list does not scroll.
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
                        .semantics {
                            contentDescription = handleDescription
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
                    contentUri = track.contentUri,
                    shapeKey = track.id,
                    cellSize = cellSizeForTile(EDIT_ART_SIZE),
                    contentDescription = null,
                    modifier = Modifier.padding(start = 4.dp).size(EDIT_ART_SIZE),
                )
            }
        },
        trailing = {
            UnderlineButton(
                text = stringResource(R.string.playlist_detail_remove),
                onClick = onRemove,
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

// Previews

private fun previewTrack(id: Long, title: String) = Track(
    id = id,
    title = title,
    artist = "Artist $id",
    artistId = 10 + id,
    album = "Album $id",
    albumId = 100 + id,
    durationMs = 200_000L + id * 7_000,
    trackNumber = id.toInt(),
    dateAddedSeconds = 0,
    contentUri = Uri.parse("content://media/external/audio/media/$id"),
    albumArtUri = Uri.parse("content://media/external/audio/albumart/${100 + id}"),
)

private val previewTracks = listOf(previewTrack(1, "First Song"), previewTrack(2, "Second Song"), previewTrack(3, "Third Song"))

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun PlaylistDetailScreenLoadingPreview() {
    SonataTheme {
        PlaylistDetailScreen(state = PlaylistDetailUiState.Loading, onReorder = { _, _ -> }, onNotFound = {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun PlaylistDetailScreenNotFoundPreview() {
    SonataTheme {
        PlaylistDetailScreen(state = PlaylistDetailUiState.NotFound, onReorder = { _, _ -> }, onNotFound = {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun PlaylistDetailScreenEmptyPreview() {
    SonataTheme {
        PlaylistDetailScreen(
            state = PlaylistDetailUiState.Loaded("Empty Mix", emptyList()),
            onReorder = { _, _ -> },
            onNotFound = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun PlaylistDetailScreenLoadedPreview() {
    SonataTheme {
        PlaylistDetailScreen(
            state = PlaylistDetailUiState.Loaded("Evening Mix", previewTracks, isPinned = true, totalDurationMs = 660_000),
            onReorder = { _, _ -> },
            onNotFound = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun PlaylistDetailScreenEditPreview() {
    SonataTheme {
        // Enter edit mode through the real toggle so the preview shows the edit rows.
        Column {
            EditRow(
                track = previewTracks[0], isDragged = false, showDivider = true, insertionRule = null,
                onRemove = {}, onDragStart = {}, onDrag = {}, onDragEnd = {}, onDragCancel = {},
                onMoveUp = null, onMoveDown = {},
            )
            EditRow(
                track = previewTracks[1], isDragged = true, showDivider = false, insertionRule = null,
                onRemove = {}, onDragStart = {}, onDrag = {}, onDragEnd = {}, onDragCancel = {},
                onMoveUp = {}, onMoveDown = {},
            )
            EditRow(
                track = previewTracks[2], isDragged = false, showDivider = false, insertionRule = InsertionRule.Above,
                onRemove = {}, onDragStart = {}, onDrag = {}, onDragEnd = {}, onDragCancel = {},
                onMoveUp = {}, onMoveDown = null,
            )
        }
    }
}
