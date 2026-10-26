package com.fadhli.sonata.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateDpAsState
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.rememberAnimationsEnabled
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataTheme
import kotlin.math.roundToInt

/** The Library screen's sub-tabs, in display order. */
enum class LibraryTab { TRACKS, ALBUMS, ARTISTS, GENRES, FOLDERS }

private val TAB_TARGET = 48.dp
private val TAB_GAP = 22.dp
private val UNDERLINE_HEIGHT = 2.dp
private const val SLIDE_MS = 220

/** Where one label sits in the row's content, in px (measured after layout). */
private data class TabBounds(val left: Int, val width: Int) {
    val right: Int get() = left + width
}

/**
 * Tracks / Albums / Artists / Genres / Folders, under the Library header. Selected label in ink
 * with a 2dp ink underline; the others in ink-soft. The underline is ink, NOT
 * the accent: accent is reserved for the top-level nav (Library / Lists), and
 * this is a sibling of `NavLink`, not a reuse of it.
 *
 * Switching slides the underline in x and morphs its width to the new label,
 * and crossfades the label colours, over 220ms FastOutSlowIn. With system
 * animations off it snaps.
 *
 * The labels scroll horizontally inside their own viewport when they do not fit
 * (at 1.3x font on a 390dp phone they do not). Nothing else changes size: the
 * labels, the 22dp gaps and the 48dp targets stay as they are. A programmatic
 * select scrolls the selected label fully into view ([subTabRevealScroll]); the
 * underline lives inside the scrolled content, so it stays under its label.
 *
 * An optional [trailing] control (the sort icon, when nothing is sorted or filtered) sits on the same
 * row, right aligned, outside the scrolling viewport, so it is always reachable.
 *
 * TalkBack: the row is a selectable group; each tab is a `Role.Tab` with a
 * selected state and reads its natural-case name (the visible uppercase text
 * is hidden so it is not spelled out).
 */
@Composable
fun LibrarySubTabRow(
    selected: LibraryTab,
    onSelect: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val animate = rememberAnimationsEnabled()
    val density = LocalDensity.current
    // Where each label sits, measured after layout, so the underline can slide between them and the row can scroll to them.
    val bounds = remember { mutableStateMapOf<LibraryTab, TabBounds>() }
    val scrollState = rememberScrollState()
    var viewportWidth by remember { mutableIntStateOf(0) }

    // The first measurement puts the underline under the selected label without a slide:
    // it is 0dp wide until the labels have been measured.
    val measured = bounds.size == LibraryTab.entries.size
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(measured) { if (measured) settled = true }

    val selectedBounds = bounds[selected]
    // A tap is on a label already on screen, so this only moves the row after a programmatic select
    // (or a select from a label cut off at the edge). The first placement snaps, it does not slide in.
    LaunchedEffect(selected, selectedBounds, viewportWidth) {
        if (selectedBounds != null) {
            val target = subTabRevealScroll(
                tabStart = selectedBounds.left,
                tabEnd = selectedBounds.right,
                currentScroll = scrollState.value,
                viewportWidth = viewportWidth,
                maxScroll = scrollState.maxValue,
            )
            if (target != scrollState.value) {
                if (animate && settled) scrollState.animateScrollTo(target) else scrollState.scrollTo(target)
            }
        }
    }

    val dpSpec: AnimationSpec<Dp> =
        if (animate && settled) tween(SLIDE_MS, easing = FastOutSlowInEasing) else snap()
    val underlineLeft by animateDpAsState(
        with(density) { (selectedBounds?.left ?: 0).toDp() },
        dpSpec,
        label = "subTabUnderlineLeft",
    )
    val underlineWidth by animateDpAsState(
        with(density) { (selectedBounds?.width ?: 0).toDp() },
        dpSpec,
        label = "subTabUnderlineWidth",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SCREEN_SIDE_PADDING),
        verticalAlignment = Alignment.Top,
    ) {
        // The scrolling viewport: takes the room the trailing control does not need.
        Box(
            modifier = Modifier
                .weight(1f)
                .onSizeChanged { viewportWidth = it.width }
                .horizontalScroll(scrollState),
        ) {
            // The tabs and their underline share one box so the underline's offsets stay relative to the tabs.
            Box {
                Row(
                    modifier = Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(TAB_GAP),
                ) {
                    LibraryTab.entries.forEach { tab ->
                        SubTab(
                            tab = tab,
                            selected = tab == selected,
                            animate = animate,
                            onClick = { onSelect(tab) },
                            modifier = Modifier.onGloballyPositioned { coordinates ->
                                bounds[tab] = TabBounds(
                                    left = coordinates.positionInParent().x.roundToInt(),
                                    width = coordinates.size.width,
                                )
                            },
                        )
                    }
                }
                // Ink, not the accent (see the class comment). Decorative, so no semantics.
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = underlineLeft)
                        .width(underlineWidth)
                        .height(UNDERLINE_HEIGHT)
                        .background(MaterialTheme.colorScheme.onBackground),
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun SubTab(
    tab: LibraryTab,
    selected: Boolean,
    animate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(
        when (tab) {
            LibraryTab.TRACKS -> R.string.library_tab_tracks
            LibraryTab.ALBUMS -> R.string.library_tab_albums
            LibraryTab.ARTISTS -> R.string.library_tab_artists
            LibraryTab.GENRES -> R.string.library_tab_genres
            LibraryTab.FOLDERS -> R.string.library_tab_folders
        },
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) colors.onBackground else colors.onSurfaceVariant,
        animationSpec = if (animate) tween(SLIDE_MS, easing = FastOutSlowInEasing) else snap(),
        label = "subTabColor",
    )
    Box(
        modifier = modifier
            .heightIn(min = TAB_TARGET)
            .widthIn(min = TAB_TARGET)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text = label.uppercase(),
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.04.em,
            ),
            color = textColor,
            modifier = Modifier
                .clearAndSetSemantics {}
                .padding(bottom = 10.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibrarySubTabRowPreview() {
    SonataTheme {
        LibrarySubTabRow(selected = LibraryTab.ALBUMS, onSelect = {})
    }
}
