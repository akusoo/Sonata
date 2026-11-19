package com.fadhli.sonata.ui.nowplaying

import androidx.compose.animation.core.animate
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlin.math.cos
import kotlin.math.PI
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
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
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.theme.ArchivoBlack
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataData
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors
import com.fadhli.sonata.ui.theme.SonataTheme
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Now Playing screen: displays the currently-playing track, album art
 * placeholder, transport controls (play/pause, skip), and a scrub bar for
 * seeking. Fully stateless — takes [NowPlayingUiState] and forwards intent
 * callbacks to the ViewModel.
 *
 * Layout (top to bottom):
 * - "< back" link (header slot) and the "NOW PLAYING" eyebrow
 * - Album art tile (square, torn edges, halftone art or halftone placeholder) with an accent rule under it
 * - Title (Archivo, up to two lines), artist with the EQ bars, accent divider
 * - Scrub bar (flat scrub line, elapsed / remaining labels)
 * - One transport row: shuffle, previous, play/pause, next, repeat
 * - `queue`, `save` and `more` text links
 *
 * Short screens: the art is the flexible part. It grows to [NOW_PLAYING_ART_MAX]
 * (480dp, capped to the screen's content width) when there's room and shrinks to whatever is left once the controls
 * are laid out, down to [NOW_PLAYING_ART_MIN], so the transport row and
 * the links stay on screen (see [ArtAndControlsLayout]). The whole thing
 * also scrolls vertically as a last resort, for when even the smallest art
 * doesn't fit (very large system font on a short screen).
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
    header: @Composable () -> Unit = {},
    onQueueClick: () -> Unit = {},
    onMoreClick: () -> Unit = {},
    onDismiss: () -> Boolean = { false },
    modifier: Modifier = Modifier,
) {
    val animate = rememberAnimationsEnabled()
    val dismissState = rememberDismissDrag(animate, onDismiss)
    val artSlide = rememberArtSlide(state.playback, animate)
    val wobblePhase = rememberWobblePhase(playing = state.playback.isPlaying)
    Column(
        modifier = modifier
            .fillMaxSize()
            // Swipe down to go back, same as the "< back" link. Content scrolls first; only the leftover downward
            // drag (scroll already at the top) moves the screen. Offset is a layer property: draw phase only.
            .nestedScroll(dismissState.connection)
            .graphicsLayer { translationY = dismissState.visualOffsetPx },
    ) {
        // The "< back" link (header slot) top left. The queue link that 3c-0 put top right
        // now lives in the queue / save row under the transport controls.
        Box(modifier = Modifier.fillMaxWidth()) {
            header()
        }
        Eyebrow()

        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val viewportHeight = maxHeight
            // Far enough to take the centred tile fully off either side of the screen.
            artSlide.distancePx = with(LocalDensity.current) { maxWidth.toPx() }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // A left swipe skips to the next track, a right swipe to the previous one, anywhere on the
                    // screen content. The scrub line consumes its own horizontal drags first, so scrubbing
                    // never skips.
                    .swipeToSkip(
                        onSkipNext = onSkipNextClick,
                        onSkipPrevious = onSkipPreviousClick,
                        // The art follows the finger and carries on off screen on a committed swipe; with system
                        // animations off it stays put and the track change crossfades.
                        onDragProgress = { if (animate) artSlide.drag(it) },
                        onRelease = { action ->
                            if (animate) artSlide.release(action)
                        },
                    )
                    .verticalScroll(rememberScrollState()),
            ) {
                ArtAndControlsLayout(
                    availableHeight = viewportHeight - SCREEN_PADDING * 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SCREEN_PADDING),
                    art = { artSize ->
                        // Album art, falling back to a placeholder when there's no
                        // track or no art resolves for it. The halftone cell scales
                        // with the tile so a shrunken tile keeps ~30 dots across.
                        val cellSize = NOW_PLAYING_ART_CELL * (artSize / NOW_PLAYING_ART_MAX)
                        val currentTrack = state.playback.currentTrack
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (animate) {
                                // The art lags the playing track while the old one slides out (see ArtSlideState).
                                val shown = artSlide.displayed ?: currentTrack
                                if (shown != null) {
                                    AlbumArt(
                                        contentUri = shown.contentUriForArt(),
                                        shapeKey = shown.trackId,
                                        cellSize = cellSize,
                                        // size before the layer so it moves and rotates the whole tile (the torn
                                        // shape is drawn into the tile, not clipped, so nothing fights it). Slide
                                        // offset and rotation are both layer properties, read in the draw phase.
                                        modifier = Modifier
                                            .size(artSize)
                                            .graphicsLayer {
                                                translationX = artSlide.offsetPx
                                                rotationZ = wobbleAngle(wobblePhase.value)
                                            },
                                    )
                                } else {
                                    HalftonePlaceholder(
                                        cellSize = cellSize,
                                        shapeKey = NO_TRACK_SHAPE_KEY,
                                        modifier = Modifier.size(artSize),
                                    )
                                }
                            } else {
                                // System animations off: level, no follow, a short crossfade on a track change.
                                Crossfade(
                                    targetState = currentTrack,
                                    animationSpec = tween(ART_CROSSFADE_MS),
                                    label = "artCrossfade",
                                ) { track ->
                                    if (track != null) {
                                        AlbumArt(
                                            contentUri = track.contentUriForArt(),
                                            shapeKey = track.trackId,
                                            cellSize = cellSize,
                                            modifier = Modifier.size(artSize),
                                        )
                                    } else {
                                        HalftonePlaceholder(
                                            cellSize = cellSize,
                                            shapeKey = NO_TRACK_SHAPE_KEY,
                                            modifier = Modifier.size(artSize),
                                        )
                                    }
                                }
                            }
                            // Decorative accent rule under the art (the shock accent is fills and
                            // rules only). It does not wobble with the tile.
                            Spacer(Modifier.height(NOW_PLAYING_RULE_GAP))
                            Box(
                                Modifier
                                    .width(artSize * NOW_PLAYING_RULE_WIDTH_FRACTION)
                                    .height(NOW_PLAYING_RULE_HEIGHT)
                                    .background(LocalSonataExtraColors.current.shock),
                            )
                        }
                    },
                    controls = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            TrackInfo(
                                state = state,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 20.dp),
                            )

                            ScrubBar(
                                state = state.playback,
                                onSeek = onSeek,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp),
                            )

                            TransportRow(
                                state = state.playback,
                                onShuffleClick = onShuffleClick,
                                onSkipPreviousClick = onSkipPreviousClick,
                                onPlayPauseClick = onPlayPauseClick,
                                onSkipNextClick = onSkipNextClick,
                                onRepeatClick = onRepeatClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                            )

                            QueueSaveRow(
                                hasTrack = state.playback.currentTrack != null,
                                isFavorite = state.isCurrentTrackFavorite,
                                onQueueClick = onQueueClick,
                                onToggleFavoriteClick = onToggleFavoriteClick,
                                onMoreClick = onMoreClick,
                            )
                        }
                    },
                )
            }
        }
    }
}

/**
 * "NOW PLAYING" under the back link, centered. The board's second line ("from
 * library") needs to know where the queue came from, which the app does not
 * track, so only the first line is drawn. Hidden from TalkBack: the screen and
 * the back link already say where you are.
 */
@Composable
private fun Eyebrow() {
    Text(
        text = stringResource(R.string.now_playing_eyebrow),
        style = TextStyle(
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            letterSpacing = 0.1.em,
            textAlign = TextAlign.Center,
        ),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clearAndSetSemantics {},
    )
}

private enum class NowPlayingSlot { Art, Controls }

/**
 * Lays out the art tile above the controls, vertically centred, with the art
 * sized to whatever height the controls leave: measured controls first, then
 * `art = clamp(available - controls - gap - rule, NOW_PLAYING_ART_MIN, NOW_PLAYING_ART_MAX)`
 * (the art slot is the tile plus the accent rule under it)
 * (also capped to the width). On a tall phone that is the full content width
 * (at most 480dp); on a 360x640dp screen the art gives up
 * the height the controls need. Needs a subcompose pass because the art's
 * size depends on the controls' measured height, which changes with the
 * system font scale.
 *
 * This sits inside a vertical scroll (infinite max height), so the visible
 * height is passed in as [availableHeight]; the layout is at least that tall
 * (content stays centred) and taller only when the smallest art plus the
 * controls still don't fit, which is what the scroll is for.
 */
@Composable
private fun ArtAndControlsLayout(
    availableHeight: Dp,
    art: @Composable (size: Dp) -> Unit,
    controls: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    SubcomposeLayout(modifier = modifier) { constraints ->
        val width = constraints.maxWidth
        val available = availableHeight.roundToPx()
        val gap = NOW_PLAYING_ART_GAP.roundToPx()
        val artAccessory = (NOW_PLAYING_RULE_GAP + NOW_PLAYING_RULE_HEIGHT).roundToPx()

        val controlPlaceables = subcompose(NowPlayingSlot.Controls, controls).map {
            it.measure(Constraints(minWidth = width, maxWidth = width))
        }
        val controlsHeight = controlPlaceables.sumOf { it.height }

        val artMax = minOf(NOW_PLAYING_ART_MAX.roundToPx(), width)
        val artMin = minOf(NOW_PLAYING_ART_MIN.roundToPx(), artMax)
        val artSize = (available - controlsHeight - gap - artAccessory).coerceIn(artMin, artMax)
        val artPlaceables = subcompose(NowPlayingSlot.Art) { art(artSize.toDp()) }.map {
            it.measure(Constraints(maxWidth = width))
        }
        val artHeight = artPlaceables.maxOfOrNull { it.height } ?: 0

        val contentHeight = artHeight + gap + controlsHeight
        val height = maxOf(available, contentHeight)
        val top = (height - contentHeight) / 2

        layout(width, height) {
            artPlaceables.forEach { it.placeRelative((width - it.width) / 2, top) }
            var y = top + artHeight + gap
            controlPlaceables.forEach {
                it.placeRelative(0, y)
                y += it.height
            }
        }
    }
}

/** Side/top/bottom padding of the whole screen. */
private val SCREEN_PADDING = 24.dp

/** Gap between the art tile's accent rule and the track info below it. */
private val NOW_PLAYING_ART_GAP = 20.dp

/** The accent rule under the art: 12dp below the tile, 3dp tall, 85% of the tile's width (190 of 224 on the board). */
private val NOW_PLAYING_RULE_GAP = 12.dp
private val NOW_PLAYING_RULE_HEIGHT = 3.dp
private const val NOW_PLAYING_RULE_WIDTH_FRACTION = 0.85f

/**
 * The art tile's size when there's room. Doubled from 240dp after Fadli's device look (3c-6a); on
 * any phone the tile is capped to the content width, so this only bites on wider screens. The
 * fixed gaps below are not proportional to it, so they read tighter around a bigger tile.
 */
private val NOW_PLAYING_ART_MAX = 480.dp

/** Smallest the art tile shrinks to on a short screen before the screen scrolls instead. */
private val NOW_PLAYING_ART_MIN = 96.dp

/** How far the artwork rocks either side of level, in degrees (3c-13 item 5). */
internal const val WOBBLE_DEGREES = 2f

/** Seconds from one end of the rock to the other: 6s each way, so a full cycle is 12s. */
internal const val WOBBLE_HALF_CYCLE_SECONDS = 6f

/**
 * Artwork angle in degrees at [phase] seconds of accumulated playing time: `-2 * cos(pi * phase / 6)`. Phase 0
 * is the start of the rock at -[WOBBLE_DEGREES]; the angle eases to +[WOBBLE_DEGREES] at
 * [WOBBLE_HALF_CYCLE_SECONDS], back at twice that, for any phase (it repeats every 12s, negative included).
 * A cosine is slowest at the turns, the same slow ease-in-out rock as before, not a linear sweep.
 */
internal fun wobbleAngle(phase: Float): Float =
    -WOBBLE_DEGREES * cos(PI.toFloat() * phase / WOBBLE_HALF_CYCLE_SECONDS)

/**
 * Seconds of playing time the rock has accumulated, as a [State] to be read in the draw phase only. It advances
 * with every frame while [playing] and animations are enabled, and stays exactly where it is otherwise, so a
 * pause freezes the art at its current angle and play carries on from it.
 */
@Composable
private fun rememberWobblePhase(playing: Boolean): State<Float> {
    // Starts level (0 degrees, a quarter of the way in) so art that has not played yet is not tilted.
    val phase = remember { mutableFloatStateOf(WOBBLE_HALF_CYCLE_SECONDS / 2f) }
    val animate = playing && rememberAnimationsEnabled()
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            // Wrapped to one full cycle so the float stays small and precise over a long listen.
            phase.floatValue = (phase.floatValue + (now - last) / 1_000_000_000f) % (2 * WOBBLE_HALF_CYCLE_SECONDS)
            last = now
        }
    }
    return phase
}

/** Crossfade of the art on a track change when system animations are off. */
private const val ART_CROSSFADE_MS = 200

/**
 * Halftone cell for the full-size ([NOW_PLAYING_ART_MAX]) Now Playing tile:
 * 8dp (about 60 dots across at 480dp; it was ~30 across when the max was 240dp). Same coarse colour-print look as the rows; checked on
 * the emulator, a face cover stays clearly a face and it isn't blocky (the
 * first build used 5.5dp).
 */
private val NOW_PLAYING_ART_CELL = 8.dp

/** No track means no id to key a torn shape on; every no-track tile uses the first variant. */
private const val NO_TRACK_SHAPE_KEY = 0L

/**
 * Title, artist (with the EQ bars right after the name) and the accent divider,
 * or "Nothing playing" alone if no track is loaded.
 *
 * The title is Archivo Black uppercase, centered, wrapping to at most two
 * lines. It replaces the old one-line marquee (3c-6 design default, not yet
 * confirmed by Fadli); the marquee was `Modifier.basicMarquee` on a one-line
 * Text, so it is easy to put back here.
 */
@Composable
private fun TrackInfo(
    state: NowPlayingUiState,
    modifier: Modifier = Modifier,
) {
    val track = state.playback.currentTrack
    val title = track?.title ?: stringResource(R.string.now_playing_nothing_playing)
    // Two lines of the title, always: a one-line title leaves the second line blank instead of pulling everything
    // below it up. Density-aware (the line height is in sp), so it follows the system font scale.
    val titleHeight = with(LocalDensity.current) { (TitleStyle.lineHeight * TITLE_MAX_LINES).toDp() }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title.uppercase(),
            style = TitleStyle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = TITLE_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            // TalkBack reads the natural-case string, as a heading (same as the screen headers).
            // heightIn(min): top-aligned, and never clipped if a font's lines run taller than the line height.
            modifier = Modifier
                .heightIn(min = titleHeight)
                .semantics {
                    heading()
                    contentDescription = title
                },
        )

        // No artist row, bars or divider when there's no track, rather than a
        // permanently reserved blank line under "Nothing playing".
        if (track != null) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = track.artist,
                    style = ArtistStyle,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // fill = false: a long name shrinks to leave room for the bars
                    // instead of pushing them off the row.
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .semantics { contentDescription = track.artist },
                )
                EqualizerBars(isPlaying = state.playback.isPlaying, height = 11.dp)
            }

            // Decorative accent rule (fills and rules only): 190dp, or the row's width if narrower.
            Box(
                Modifier
                    .padding(top = 16.dp)
                    .widthIn(max = 190.dp)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(LocalSonataExtraColors.current.shock),
            )
        }
    }
}

/** The title wraps to at most this many lines; its area is always this tall. */
private const val TITLE_MAX_LINES = 2

private val TitleStyle = TextStyle(
    fontFamily = ArchivoBlack,
    fontWeight = FontWeight.Black,
    fontSize = 28.sp,
    lineHeight = 26.6.sp, // 0.95 x the font size
    textAlign = TextAlign.Center,
)

private val ArtistStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 18.75.sp,
    letterSpacing = 0.04.em,
    textAlign = TextAlign.Center,
)

/**
 * Scrub bar: the [ScrubLine] with the position and duration labels under it.
 * A [ScrubSession] (one per track, so a track change starts clean) holds the
 * two bits of transient state and resolves which position to show:
 *  - the finger's position while dragging (shown on the line and in the time
 *    label; nothing seeks until release);
 *  - the released position, kept on screen until the player reports it (or
 *    [SCRUB_HOLD_TIMEOUT_MS] passes), so the line doesn't snap back to the
 *    pre-seek position while `PlaybackController.seekTo` is still in flight.
 * Handles [C.TIME_UNSET] duration by disabling the line.
 */
@Composable
private fun ScrubBar(
    state: PlaybackUiState,
    onSeek: (positionMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val durationMs = state.durationMs
    val isKnownDuration = isScrubbable(durationMs)
    val statePositionMs = state.currentPositionMs

    val trackKey = state.currentTrack?.trackId
    val session = remember(trackKey) { ScrubSession() }

    // Drop the hold as soon as the player catches up (it must not survive that:
    // see ScrubHold.settle), or when it times out because the seek never landed.
    LaunchedEffect(session, session.hold, statePositionMs) {
        session.settle(statePositionMs, SystemClock.elapsedRealtime())
        session.holdRemainingMs(SystemClock.elapsedRealtime())?.let { remainingMs ->
            delay(remainingMs)
            session.settle(statePositionMs, SystemClock.elapsedRealtime())
        }
    }

    // The duration going unknown mid-drag removes the line's gesture handling
    // without a callback; don't leave the drag preview stuck on screen.
    LaunchedEffect(session, isKnownDuration) {
        if (!isKnownDuration) session.cancelDrag()
    }

    val displayedPositionMs = session.displayedPositionMs(
        statePositionMs = statePositionMs,
        nowMs = SystemClock.elapsedRealtime(),
    )

    Column(
        modifier = modifier,
    ) {
        ScrubLine(
            positionMs = displayedPositionMs,
            durationMs = durationMs,
            onScrub = session::drag,
            onScrubFinished = { positionMs ->
                session.release(positionMs, SystemClock.elapsedRealtime())
                onSeek(positionMs)
            },
            onScrubCancelled = session::cancelDrag,
            gestureKey = trackKey,
        )

        // Elapsed on the left, time remaining (with a minus sign) on the right. The
        // line's own state description already reads "1:23 of 3:45", so these are
        // hidden from TalkBack rather than making it stop on them separately.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {},
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatElapsedLabel(if (isKnownDuration) displayedPositionMs else statePositionMs),
                style = TimeLabelStyle,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = formatRemainingLabel(displayedPositionMs, durationMs),
                style = TimeLabelStyle,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

private val LinkStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 16.5.sp,
)

private val TimeLabelStyle = SonataData

/** Size of the play/pause circle; it is the whole touch target. */
private val PLAY_PAUSE_SIZE = 62.dp

/** Side of the square touch target of every other transport control. */
private val TRANSPORT_TARGET = 48.dp

/** Widest gap between neighbouring controls (about 60 to 67dp between centres); narrower screens shrink it. */
private val TRANSPORT_GAP = 12.dp

/** Alpha of the play/pause circle and glyph while playback is not connected. */
private const val DISABLED_ALPHA = 0.4f

/**
 * One row: shuffle, previous, play/pause, next, repeat, centred. The board
 * puts the five centres only ~39dp apart at the ends, which would overlap the
 * 48dp targets, so the controls are spread by an equal [TRANSPORT_GAP] (about
 * 60dp between the outer centres, 67dp around the play button), shrinking on a
 * screen too narrow for it.
 *
 * Shuffle and repeat are ink when off and accentStrong (the theme's primary)
 * when on. All five controls follow [PlaybackUiState.isConnected]: before the controller connects a tap
 * would be dropped (transport taps are never replayed, so a late play/pause cannot flip the user's intent).
 */
@Composable
private fun TransportRow(
    state: PlaybackUiState,
    onShuffleClick: () -> Unit,
    onSkipPreviousClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onRepeatClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier = modifier) {
        val controlsWidth = TRANSPORT_TARGET * 4 + PLAY_PAUSE_SIZE
        val gap = ((maxWidth - controlsWidth) / 4).coerceIn(0.dp, TRANSPORT_GAP)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TransportIconButton(
                icon = SonataIcons.Shuffle,
                iconSize = 22.dp,
                description = stringResource(
                    if (state.shuffleModeEnabled) {
                        R.string.now_playing_shuffle_on_content_description
                    } else {
                        R.string.now_playing_shuffle_off_content_description
                    },
                ),
                tint = if (state.shuffleModeEnabled) colors.primary else colors.onBackground,
                enabled = state.isConnected,
                onClick = onShuffleClick,
            )
            TransportIconButton(
                icon = SonataIcons.SkipPrev,
                iconSize = 26.dp,
                description = stringResource(R.string.now_playing_previous_content_description),
                tint = colors.onBackground,
                enabled = state.isConnected,
                onClick = onSkipPreviousClick,
            )
            PlayPauseButton(
                isPlaying = state.isPlaying,
                enabled = state.isConnected,
                onClick = onPlayPauseClick,
            )
            TransportIconButton(
                icon = SonataIcons.SkipNext,
                iconSize = 26.dp,
                description = stringResource(R.string.now_playing_next_content_description),
                tint = colors.onBackground,
                enabled = state.isConnected,
                onClick = onSkipNextClick,
            )
            TransportIconButton(
                icon = when (state.repeatMode) {
                    RepeatMode.ONE -> SonataIcons.RepeatOne
                    else -> SonataIcons.Repeat
                },
                iconSize = 22.dp,
                description = stringResource(
                    when (state.repeatMode) {
                        RepeatMode.OFF -> R.string.now_playing_repeat_off_content_description
                        RepeatMode.ALL -> R.string.now_playing_repeat_all_content_description
                        RepeatMode.ONE -> R.string.now_playing_repeat_one_content_description
                    },
                ),
                tint = if (state.repeatMode != RepeatMode.OFF) colors.primary else colors.onBackground,
                enabled = state.isConnected,
                onClick = onRepeatClick,
            )
        }
    }
}

/**
 * A 48dp icon control with a plain ink (or accentStrong) glyph. The Material
 * icons stay until the icon set swap (3c-7). A disabled control dims its glyph
 * to 38% so it does not read as an "off" toggle.
 */
@Composable
private fun TransportIconButton(
    icon: ImageVector,
    iconSize: Dp,
    description: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(TRANSPORT_TARGET),
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = tint,
            disabledContentColor = tint.copy(alpha = 0.38f),
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * The 62dp ink circle with an accent glyph drawn by hand (no Material icons):
 * two 5x22dp bars 6dp apart while playing, a 19x24dp triangle nudged 4dp right
 * while paused. The two glyphs crossfade over 120ms (a cut when system
 * animations are off). The whole circle is the touch target; while playback is
 * not connected the circle and glyph drop to [DISABLED_ALPHA].
 */
@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalSonataExtraColors.current
    val description = stringResource(
        if (isPlaying) R.string.playback_pause_content_description else R.string.playback_play_content_description,
    )
    val animationsEnabled = rememberAnimationsEnabled()
    Box(
        modifier = modifier
            .size(PLAY_PAUSE_SIZE)
            .graphicsLayer { alpha = if (enabled) 1f else DISABLED_ALPHA }
            // The circle is behind the crossfade, so it never dips in opacity mid-fade.
            .drawBehind { drawCircle(extra.playDisc) }
            // Circular hit area: the square's corners outside the circle must not trigger. (A plain
            // circle, not a torn shape, so the clip costs nothing here.)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                // A round ripple on the disc; the background tone so it shows on the disc.
                indication = ripple(bounded = false, radius = PLAY_PAUSE_SIZE / 2, color = MaterialTheme.colorScheme.background),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = playPauseGlyph(isPlaying),
            animationSpec = if (animationsEnabled) tween(durationMillis = 120) else snap(),
            label = "playPauseGlyph",
        ) { glyph ->
            Canvas(Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                val centerY = size.height / 2f
                when (glyph) {
                    PlayPauseGlyph.PauseBars -> {
                        val barWidth = 5.dp.toPx()
                        val barHeight = 22.dp.toPx()
                        val gap = 6.dp.toPx()
                        val left = centerX - (barWidth * 2 + gap) / 2f
                        val top = centerY - barHeight / 2f
                        drawRect(extra.playGlyph, Offset(left, top), Size(barWidth, barHeight))
                        drawRect(extra.playGlyph, Offset(left + barWidth + gap, top), Size(barWidth, barHeight))
                    }
                    PlayPauseGlyph.PlayTriangle -> {
                        val triangleWidth = 19.dp.toPx()
                        val triangleHeight = 24.dp.toPx()
                        // Nudged right: a triangle's weight sits left of its box.
                        val left = centerX - triangleWidth / 2f + 4.dp.toPx()
                        val top = centerY - triangleHeight / 2f
                        val triangle = Path().apply {
                            moveTo(left, top)
                            lineTo(left + triangleWidth, centerY)
                            lineTo(left, top + triangleHeight)
                            close()
                        }
                        drawPath(triangle, extra.playGlyph)
                    }
                }
            }
        }
    }
}

/**
 * The `queue`, `save` and `more` text links, centred under the transport row. `more` opens the track overflow
 * sheet for the playing track. Save and more are hidden when there is no track (see [saveLinkSpec]).
 */
@Composable
private fun QueueSaveRow(
    hasTrack: Boolean,
    isFavorite: Boolean,
    onQueueClick: () -> Unit,
    onToggleFavoriteClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val queueLabel = stringResource(R.string.now_playing_queue_link)
    val save = saveLinkSpec(hasTrack, isFavorite)
    Row(
        modifier = modifier,
        // The links' 48dp boxes add about 12dp of air each side of the text, so 10dp lands near 22dp between the texts.
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextLink(
            text = queueLabel,
            description = queueLabel,
            textColor = colors.onBackground,
            underlineColor = colors.onSurfaceVariant,
            dashed = true,
            onClick = onQueueClick,
        )
        if (save != null) {
            TextLink(
                text = stringResource(save.labelRes),
                description = stringResource(save.descriptionRes),
                // accentStrong on paper is 4.53:1; the saved state stays on paper, never on paper-2.
                textColor = if (save.isSaved) colors.primary else colors.onBackground,
                underlineColor = if (save.isSaved) colors.primary else colors.onSurfaceVariant,
                dashed = !save.isSaved,
                onClick = onToggleFavoriteClick,
                leadingIcon = if (save.isSaved) SonataIcons.HeartFilled else SonataIcons.HeartOutline,
                iconTint = if (save.isSaved) colors.primary else colors.onBackground,
            )
            // `more` opens the same track overflow sheet the Library and Search rows use; like `save`, it needs a track.
            TextLink(
                text = stringResource(R.string.now_playing_more_link),
                description = stringResource(R.string.now_playing_more_content_description),
                textColor = colors.onBackground,
                underlineColor = colors.onSurfaceVariant,
                dashed = true,
                onClick = onMoreClick,
            )
        }
    }
}

/**
 * A mono text link with a 1.5dp underline right under the text (dashed, or solid
 * for the saved state) and a 48dp minimum touch target. The visible text is
 * hidden from TalkBack, which reads [description] as a button instead (the
 * glyphs in "♡ save" would otherwise be spoken).
 */
@Composable
private fun TextLink(
    text: String,
    description: String,
    textColor: Color,
    underlineColor: Color,
    dashed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** A small glyph before the text (the heart on the save link). Decorative: TalkBack reads [description] only. */
    leadingIcon: ImageVector? = null,
    iconTint: Color = textColor,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier
                        .size(13.dp)
                        .clearAndSetSemantics {},
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = text,
                style = LinkStyle,
                color = textColor,
                modifier = Modifier
                    .clearAndSetSemantics {}
                    .drawBehind {
                        val stroke = 1.5.dp.toPx()
                        val y = size.height - stroke / 2
                        drawLine(
                            color = underlineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke,
                            pathEffect = if (dashed) {
                                PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                            } else {
                                null
                            },
                        )
                    }
                    .padding(bottom = 3.dp),
            )
        }
    }
}

/**
 * Formats duration in milliseconds as "m:ss" (e.g., "3:45").
 * Matches [LibraryScreen]'s pattern with explicit [Locale.US] to avoid
 * rendering non-ASCII digit glyphs.
 */
internal fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

// Previews

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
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

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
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

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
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

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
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

@Composable
private fun rememberDismissDrag(animateOn: Boolean, onDismiss: () -> Boolean): DismissDragStateHolder {
    val scope = rememberCoroutineScope()
    val currentDismiss by rememberUpdatedState(onDismiss)
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val minPx = with(density) { DISMISS_MIN_DISTANCE.toPx() }
    val flingPx = with(density) { DISMISS_FLING_VELOCITY.toPx() }
    val thresholdPx = dismissThresholdPx(with(density) { config.screenHeightDp.dp.toPx() }, minPx)
    return remember(animateOn, thresholdPx, flingPx) {
        DismissDragStateHolder(scope, animateOn, thresholdPx, flingPx) { currentDismiss() }
    }
}

internal class DismissDragStateHolder(
    private val scope: CoroutineScope,
    private val animate: Boolean,
    private val thresholdPx: Float,
    private val flingPx: Float,
    private val dismiss: () -> Boolean,
) {
    var offsetPx by mutableFloatStateOf(0f)
        private set
    /** What is drawn: the screen follows the finger only with system animations on. */
    val visualOffsetPx: Float get() = if (animate) offsetPx else 0f
    private var springJob: Job? = null
    private var released = false

    val connection = DismissNestedScroll(
        onDrag = { delta ->
            run {
                released = false
                springJob?.cancel()
                val next = clampDismissDrag(offsetPx + delta)
                val used = next - offsetPx
                offsetPx = next
                used
            }
        },
        currentDrag = { offsetPx },
        onRelease = { velocity -> release(velocity) },
    )

    private fun release(velocity: Float) {
        // pre- and post-fling both report the same release; act once per gesture.
        if (released) return
        released = true
        // Keep the offset on a dismiss: the nav pop-exit slide starts from where the finger left the screen (it adds
        // to the drag instead of restarting from 0), so there is no jump.
        if (shouldDismiss(offsetPx, velocity, thresholdPx, flingPx) && dismiss()) return
        if (animate) {
            springJob?.cancel()
            springJob = scope.launch {
                animate(offsetPx, 0f) { value, _ -> offsetPx = value }
            }
        } else {
            offsetPx = 0f
        }
    }
}
