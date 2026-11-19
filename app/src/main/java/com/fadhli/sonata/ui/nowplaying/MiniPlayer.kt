package com.fadhli.sonata.ui.nowplaying

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.fadhli.sonata.ui.common.tornEdgeCycleLength
import com.fadhli.sonata.ui.common.scrolledSmoothTornBarPath
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.playback.RepeatMode
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.common.EqualizerBars
import com.fadhli.sonata.ui.common.contentUriForArt
import com.fadhli.sonata.ui.common.rememberAnimationsEnabled
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors
import com.fadhli.sonata.ui.theme.SonataPaper
import com.fadhli.sonata.ui.theme.SonataTheme

private val BAR_HEIGHT = 81.2.dp

/** Depth of the wave along the bar's top edge; the content sits below it. */
private val WAVE_AMPLITUDE = 8.4.dp

/** How fast the torn edge drifts while playing: unhurried, one full pattern repeat takes about 78 seconds. */
private val EDGE_SCROLL_SPEED = 24.dp

/** Mean peak-to-peak distance of the wave (the design's 40 to 55dp, scaled 1.4x with the bar). */
private val WAVE_PERIOD = 67.2.dp

private val SIDE_PADDING = 22.dp

/** The info block's slide-and-fade on a track change, and its crossfade when system animations are off. */
private const val INFO_SLIDE_MS = 280
private const val INFO_CROSSFADE_MS = 160

/** Remembers the queue position between track changes so the slide's direction follows it. */
private class TrackDirectionTracker(private var index: Int, private var trackId: Long) {
    var direction = WipeDirection.FORWARD
        private set

    fun update(trackId: Long, index: Int, queueSize: Int, repeatAll: Boolean) {
        if (trackId != this.trackId) direction = wipeDirection(this.index, index, queueSize, repeatAll)
        this.trackId = trackId
        this.index = index
    }
}

/** The marquee: 12dp/s with a 2s pause at each end (the design's M-04 values). */
private val MARQUEE_VELOCITY = 12.dp
private const val MARQUEE_PAUSE_MS = 2000
private val THUMBNAIL_SIZE = 47.6.dp
private val TOUCH_TARGET = 67.2.dp
private val PLAY_CIRCLE_SIZE = 33.6.dp

/** Artist line: paper at 70% on ink is about 7.8:1, well over AA for small text. */
private const val ARTIST_ALPHA = 0.7f
private const val DISABLED_ALPHA = 0.4f

private val TitleStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 16.8.sp,
    lineHeight = 21.sp,
)

private val ArtistStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 18.2.sp,
)

/**
 * Persistent mini-player shown in the Scaffold's bottomBar on every screen
 * except Now Playing: a dark ink bar with a torn top edge, a halftone
 * thumbnail, title over artist, the 3-bar EQ and an accent play/pause circle.
 *
 * Structure and TalkBack: the info area (thumbnail, text, EQ) is ONE clickable
 * focus stop that opens Now Playing ([onClick]) and reads an explicit
 * description; the play/pause control is its own sibling focus stop, so a tap
 * on it never reaches [onClick].
 *
 * The bar body is one filled path (see `TornEdge.kt`), not a clipped shape.
 */
@Composable
fun MiniPlayer(
    state: PlaybackUiState,
    onPlayPauseClick: () -> Unit,
    onClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onSkipPreviousClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Only render if there's a current track — the call site in MainActivity
    // checks this, but defend against null anyway.
    val track = state.currentTrack ?: return
    val description = if (track.artist.isNotBlank()) {
        stringResource(R.string.mini_player_with_artist_content_description, track.title, track.artist)
    } else {
        stringResource(R.string.mini_player_content_description, track.title)
    }

    val animate = rememberAnimationsEnabled()
    // Which way the info block slides: decided from the queue position going up or down (see wipeDirection),
    // remembered per track change so the transition spec can read it. A plain holder, not snapshot state: it is
    // only rewritten when the track id changes, so recomposition repeats the same write.
    val tracker = remember { TrackDirectionTracker(state.currentMediaItemIndex, track.trackId) }
    tracker.update(
        trackId = track.trackId,
        index = state.currentMediaItemIndex,
        queueSize = state.queue.size,
        repeatAll = state.repeatMode == RepeatMode.ALL,
    )

    // The torn top edge drifts sideways while a track plays and stands still when paused (or with system
    // animations off): the pattern's scroll offset in px, advanced by wall-clock time, kept when playback stops.
    val scrollOffset = rememberTornEdgeScroll(playing = state.isPlaying)

    // The bar is the inverse surface (light ink in dark); its content is the inverse-on color. Ripples follow
    // LocalContentColor, which would otherwise be the ink on the ink bar.
    val barText = MaterialTheme.colorScheme.inverseOnSurface
    CompositionLocalProvider(LocalContentColor provides barText) {
        Row(
            modifier = modifier
                // Clear of the 3-button navigation bar: the tappable-element inset is the bar's height on
                // 3-button navigation and 0 on gesture navigation, so the bar looks exactly as before there
                // (navigationBars would add the gesture handle's ~24dp there too).
                .windowInsetsPadding(WindowInsets.tappableElement.only(WindowInsetsSides.Bottom))
                .fillMaxWidth()
                .height(BAR_HEIGHT)
                .tornBarBackground(scrollOffset, MaterialTheme.colorScheme.inverseSurface),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Info area: spans the full bar height (the wave strip included) so the
            // whole bar, bar the play/pause control, opens Now Playing.
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClick = onClick)
                    // A left swipe skips to the next track, a right swipe to the previous one; a tap still opens
                    // Now Playing (the drag only starts past the touch slop and only counts past 64dp).
                    .swipeToSkip(onSkipNext = onSkipNextClick, onSkipPrevious = onSkipPreviousClick)
                    .semantics { contentDescription = description }
                    .padding(top = WAVE_AMPLITUDE),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Only the info block (thumbnail and text) slides on a track change; the bar, the EQ and the
                // play/pause control stay put. The rect clip is the block's own bounds (not the torn edge).
                AnimatedContent(
                    targetState = track,
                    contentKey = { it.trackId },
                    transitionSpec = {
                        if (animate) {
                            val sign = if (tracker.direction == WipeDirection.FORWARD) 1 else -1
                            (
                                slideInHorizontally(tween(INFO_SLIDE_MS, easing = FastOutSlowInEasing)) { it * sign } +
                                    fadeIn(tween(INFO_SLIDE_MS, easing = FastOutSlowInEasing))
                                ) togetherWith (
                                slideOutHorizontally(tween(INFO_SLIDE_MS, easing = FastOutSlowInEasing)) { -it * sign } +
                                    fadeOut(tween(INFO_SLIDE_MS, easing = FastOutSlowInEasing))
                                ) using SizeTransform(clip = true) { _, _ -> snap() }
                        } else {
                            fadeIn(tween(INFO_CROSSFADE_MS)) togetherWith fadeOut(tween(INFO_CROSSFADE_MS)) using
                                SizeTransform(clip = true) { _, _ -> snap() }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    label = "miniPlayerInfo",
                ) { shown ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = SIDE_PADDING),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AlbumArt(
                            contentUri = shown.contentUriForArt(),
                            shapeKey = shown.trackId,
                            cellSize = cellSizeForTile(THUMBNAIL_SIZE),
                            contentDescription = null,
                            modifier = Modifier
                                .size(THUMBNAIL_SIZE)
                                .clearAndSetSemantics {},
                        )
                        Spacer(Modifier.width(14.dp))
                        TrackText(
                            lines = miniPlayerTextLines(shown.title, shown.artist),
                            modifier = Modifier
                                .weight(1f)
                                .clearAndSetSemantics {},
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                EqualizerBars(
                    isPlaying = state.isPlaying,
                    height = 19.6.dp,
                    baseColor = barText,
                )
                Spacer(Modifier.width(5.6.dp))
            }

            // A sibling of the info area, not nested in it, so its taps never bubble up to
            // the bar's onClick. Placed by offset so the 33.6dp CIRCLE, not the 67.2dp target, sits 22dp
            // from the screen edge: 5.2dp inside the margin here. (Offset rather than end padding
            // because that arithmetic goes negative at some sizes, and Modifier.padding throws on a
            // negative value; it did at 2x.)
            PlayPauseButton(
                isPlaying = state.isPlaying,
                enabled = state.isConnected,
                onClick = onPlayPauseClick,
                modifier = Modifier
                    .padding(top = WAVE_AMPLITUDE)
                    .offset(x = playPauseOffset(SIDE_PADDING, TOUCH_TARGET, PLAY_CIRCLE_SIZE)),
            )
        }
    }
}

/**
 * Paints the ink bar, with its wave along the top, as one filled path built
 * once per size. No Modifier.clip: it would cost a clip layer on every frame.
 */
private fun Modifier.tornBarBackground(scrollOffset: State<Float>, barColor: Color): Modifier = drawWithCache {
    // A zero-width draw pass (transient during layout) must not reach the path builder's require.
    if (size.width <= 0f) return@drawWithCache onDrawBehind {}
    val amplitudePx = WAVE_AMPLITUDE.toPx()
    val periodPx = WAVE_PERIOD.toPx()
    onDrawBehind {
        // The scroll offset is read here, in the draw phase, so it redraws without recomposing. The path is
        // rebuilt every frame while it scrolls: about a dozen points, one bar on screen, so this is cheap.
        val path = scrolledSmoothTornBarPath(
            widthPx = size.width,
            heightPx = size.height,
            amplitudePx = amplitudePx,
            basePeriodPx = periodPx,
            offsetPx = scrollOffset.value,
        )
        drawPath(path, barColor)
    }
}

/**
 * The scroll offset of the torn edge, in px, as a [State] read only at draw time. While [playing] (and system
 * animations are on) it advances every frame at [EDGE_SCROLL_SPEED] so the pattern drifts left to right;
 * otherwise it is left where it is, so the edge freezes in place and carries on from there. Wrapped to one
 * pattern cycle so the number stays small.
 */
@Composable
private fun rememberTornEdgeScroll(playing: Boolean): State<Float> {
    val offset = remember { mutableFloatStateOf(0f) }
    val animate = playing && rememberAnimationsEnabled()
    val density = LocalDensity.current
    LaunchedEffect(animate, density) {
        if (!animate) return@LaunchedEffect
        val speedPx = with(density) { EDGE_SCROLL_SPEED.toPx() }
        val cycle = tornEdgeCycleLength(with(density) { WAVE_PERIOD.toPx() })
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            // Decreasing offset slides the pattern to the right.
            offset.floatValue = ((offset.floatValue - speedPx * (now - last) / 1_000_000_000f) % cycle + cycle) % cycle
            last = now
        }
    }
    return offset
}

@Composable
private fun TrackText(lines: List<String>, modifier: Modifier = Modifier) {
    // One line (artist empty) is centered vertically by the parent Row.
    val barText = MaterialTheme.colorScheme.inverseOnSurface
    Column(modifier = modifier) {
        // A title that does not fit scrolls (12dp/s, 2s pause at each end); one that fits sits still. With system
        // animations off it falls back to the ellipsis.
        val animate = rememberAnimationsEnabled()
        Text(
            text = lines[0],
            style = TitleStyle,
            color = barText,
            maxLines = 1,
            softWrap = false,
            overflow = if (animate) TextOverflow.Clip else TextOverflow.Ellipsis,
            modifier = if (animate) {
                Modifier.basicMarquee(
                    iterations = Int.MAX_VALUE,
                    initialDelayMillis = MARQUEE_PAUSE_MS,
                    repeatDelayMillis = MARQUEE_PAUSE_MS,
                    velocity = MARQUEE_VELOCITY,
                )
            } else {
                Modifier
            },
        )
        if (lines.size > 1) {
            Text(
                text = lines[1],
                style = ArtistStyle,
                color = barText.copy(alpha = ARTIST_ALPHA),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The accent circle with an ink glyph, drawn by hand (no Material icons). A
 * real button with a 67.2dp touch target around the 33.6dp circle; dimmed while
 * disabled (playback not connected yet).
 */
@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(
        if (isPlaying) R.string.playback_pause_content_description else R.string.playback_play_content_description,
    )
    val extra = LocalSonataExtraColors.current
    Box(
        modifier = modifier
            .size(TOUCH_TARGET)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(PLAY_CIRCLE_SIZE)) {
            val alpha = if (enabled) 1f else DISABLED_ALPHA
            drawCircle(color = extra.shock, alpha = alpha)
            val centerX = size.width / 2f
            val centerY = size.height / 2f
            if (isPlaying) {
                // Two bars, 2.8dp x 19.6dp, 7dp apart.
                val barWidth = 2.8.dp.toPx()
                val barHeight = 19.6.dp.toPx()
                val gap = 7.dp.toPx()
                val left = centerX - (barWidth * 2 + gap) / 2f
                val top = centerY - barHeight / 2f
                drawRect(extra.onAccent, Offset(left, top), Size(barWidth, barHeight), alpha = alpha)
                drawRect(extra.onAccent, Offset(left + barWidth + gap, top), Size(barWidth, barHeight), alpha = alpha)
            } else {
                // Triangle 12.6dp x 16.8dp, nudged 1.4dp right: a triangle's visual weight sits left of its box.
                val triangleWidth = 12.6.dp.toPx()
                val triangleHeight = 16.8.dp.toPx()
                val left = centerX - triangleWidth / 2f + 1.4.dp.toPx()
                val top = centerY - triangleHeight / 2f
                val triangle = Path().apply {
                    moveTo(left, top)
                    lineTo(left + triangleWidth, centerY)
                    lineTo(left, top + triangleHeight)
                    close()
                }
                drawPath(triangle, extra.onAccent, alpha = alpha)
            }
        }
    }
}

/**
 * The lines of text the bar shows: the title alone when the artist is empty
 * or blank (the Row centers it), otherwise the title over the artist.
 */
internal fun miniPlayerTextLines(title: String, artist: String): List<String> =
    if (artist.isBlank()) listOf(title) else listOf(title, artist)

// Previews: on a paper background so the torn edge shows.

@Composable
private fun MiniPlayerPreview(
    title: String,
    artist: String,
    isPlaying: Boolean,
    isConnected: Boolean = true,
) {
    SonataTheme {
        Box(Modifier.background(SonataPaper).padding(top = 24.dp)) {
            MiniPlayer(
                state = PlaybackUiState(
                    isConnected = isConnected,
                    currentTrack = QueueItem(
                        trackId = 1,
                        title = title,
                        artist = artist,
                        album = "Album",
                        artworkUri = null,
                    ),
                    isPlaying = isPlaying,
                ),
                onPlayPauseClick = {},
                onClick = {},
                onSkipNextClick = {},
                onSkipPreviousClick = {},
            )
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun MiniPlayerPlayingPreview() = MiniPlayerPreview("Song Title", "Artist Name", isPlaying = true)

@Preview(widthDp = 390)
@Composable
private fun MiniPlayerPausedPreview() = MiniPlayerPreview("Another Track", "Different Artist", isPlaying = false)

@Preview(widthDp = 390)
@Composable
private fun MiniPlayerDisconnectedPreview() =
    MiniPlayerPreview("Song Title", "Artist Name", isPlaying = false, isConnected = false)

@Preview(widthDp = 390)
@Composable
private fun MiniPlayerLongTitlePreview() = MiniPlayerPreview(
    title = "A Very Long Song Title That Definitely Should Ellipsize",
    artist = "An Artist With A Long Name Too",
    isPlaying = true,
)

@Preview(widthDp = 390)
@Composable
private fun MiniPlayerEmptyArtistPreview() = MiniPlayerPreview("Song Title", "", isPlaying = true)

/**
 * How far to shift the play/pause touch target horizontally so the circle's own
 * right edge (not the target's) sits [sidePadding] from the screen edge. The
 * target is [touchTarget] wide with the [circle] centred in it, so the circle
 * edge is `(touchTarget - circle) / 2` inside the target's edge. Negative
 * shifts left (the target sits inside the margin), positive shifts right (the
 * target reaches past the screen edge, which is harmless: it is just clipped).
 */
internal fun playPauseOffset(sidePadding: Dp, touchTarget: Dp, circle: Dp): Dp =
    (touchTarget - circle) / 2 - sidePadding
