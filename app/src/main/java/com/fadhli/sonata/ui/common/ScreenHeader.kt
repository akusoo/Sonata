package com.fadhli.sonata.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.navigation.NavTab
import com.fadhli.sonata.ui.theme.ArchivoBlack
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors
import com.fadhli.sonata.ui.theme.SonataTheme

/** Minimum touch target on every interactive header element. */
private val TOUCH_TARGET = 48.dp

/**
 * Decorative giant word behind a header: Archivo Black 92sp, ink at 5% alpha.
 * Hidden from TalkBack, no touch handling. May overflow the screen edge (the
 * window crops it); the caller positions it.
 */
@Composable
fun GhostWord(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = ArchivoBlack,
            fontWeight = FontWeight.Black,
            fontSize = 92.sp,
        ),
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f),
        softWrap = false,
        maxLines = 1,
        overflow = TextOverflow.Visible,
        modifier = modifier
            // Measured unbounded (it may run past the screen edge) but reported as 0x0, so the
            // 92sp word never adds height to the header; it just paints, unclipped, over the space
            // around it. Positioned by the caller's align/offset.
            .layout { measurable, _ ->
                val placeable = measurable.measure(Constraints())
                layout(0, 0) { placeable.place(0, 0) }
            }
            .clearAndSetSemantics {},
    )
}

/** The big Archivo title: 36sp, 90% line height, uppercase with a trailing period. [title] is natural-case ("Library"). */
@Composable
private fun HeaderTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title.uppercase() + ".",
        style = TextStyle(
            fontFamily = ArchivoBlack,
            fontWeight = FontWeight.Black,
            fontSize = 36.sp,
            lineHeight = 32.4.sp,
        ),
        color = MaterialTheme.colorScheme.onBackground,
        // TalkBack reads the natural-case string, not "LIBRARY period".
        modifier = modifier.semantics {
            heading()
            contentDescription = title
        },
    )
}

/**
 * One link of the nav row. Ink text with a 2dp accent underline when
 * [selected], ink-soft and no underline when not. The whole 48dp-tall box is
 * the tap target and carries the tab role + selected state for TalkBack; the
 * visible uppercase text is hidden from semantics so TalkBack reads the
 * natural-case [text] instead of a possibly spelled-out all-caps word.
 */
@Composable
fun NavLink(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shock = LocalSonataExtraColors.current.shock
    Box(
        modifier = modifier
            .heightIn(min = TOUCH_TARGET)
            .widthIn(min = TOUCH_TARGET)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text = text.uppercase(),
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.04.em,
            ),
            color = if (selected) colors.onBackground else colors.onSurfaceVariant,
            modifier = Modifier
                .clearAndSetSemantics {}
                // drawBehind before padding: draws against the padded box, so the
                // underline lands on the box's bottom edge, just above the rule below.
                // The shock accent is decorative-only, which an underline is.
                .drawBehind {
                    if (selected) {
                        val stroke = 2.dp.toPx()
                        drawLine(
                            color = shock,
                            start = Offset(0f, size.height - stroke / 2),
                            end = Offset(size.width, size.height - stroke / 2),
                            strokeWidth = stroke,
                        )
                    }
                }
                .padding(bottom = 10.dp),
        )
    }
}

/**
 * The "settings" text link at the top-right of [NavHeader] (i15-a). Not a tab: no selected state, no accent.
 * Lowercase mono ink with a 2dp ink underline, like the nav links it sits beside. The whole 48dp box is the tap
 * target; the visible text is hidden from semantics so TalkBack reads "Settings" once.
 */
@Composable
private fun SettingsLink(
    text: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Box(
        modifier = modifier
            .heightIn(min = TOUCH_TARGET)
            .widthIn(min = TOUCH_TARGET)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.TopEnd,
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.04.em,
            ),
            color = ink,
            modifier = Modifier
                .clearAndSetSemantics {}
                .drawBehind {
                    val stroke = 2.dp.toPx()
                    drawLine(
                        color = ink,
                        start = Offset(0f, size.height - stroke / 2),
                        end = Offset(size.width, size.height - stroke / 2),
                        strokeWidth = stroke,
                    )
                }
                // Top-aligned in the 48dp target so the underline lands on the title's baseline (the title
                // row's top padding is 6dp, its 36sp line ends near 38dp).
                .padding(top = 18.dp, bottom = 4.dp),
        )
    }
}

/**
 * Header of Library, Lists and Search: ghost word behind, big title, the
 * Library / Lists nav row with the corner [searchField] at its right end, and
 * a 1dp ink rule under the row. Fixed above the scrolling content; the caller
 * applies the status-bar inset (the Scaffold does).
 *
 * [title] is natural-case ("Library"); uppercase and the period are added here.
 *
 * [onSettingsClick] non-null shows the "settings" link at the title row's top-right (Library and Lists only;
 * Search passes null). The title row is the same height either way, so the headers do not shift between tabs.
 */
@Composable
fun NavHeader(
    title: String,
    ghostWord: String,
    activeTab: NavTab?,
    onTabClick: (NavTab) -> Unit,
    searchField: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onSettingsClick: (() -> Unit)? = null,
) {
    val libraryLabel = stringResource(R.string.nav_tab_library)
    val listsLabel = stringResource(R.string.nav_tab_lists)
    Box(modifier = modifier.fillMaxWidth()) {
        GhostWord(
            text = ghostWord,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 12.dp, y = (-30).dp),
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = TOUCH_TARGET),
                verticalAlignment = Alignment.Top,
            ) {
                HeaderTitle(
                    title = title,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = SCREEN_SIDE_PADDING, top = 6.dp),
                )
                if (onSettingsClick != null) {
                    SettingsLink(
                        text = stringResource(R.string.header_settings_link),
                        contentDescription = stringResource(R.string.header_settings_link_content_description),
                        onClick = onSettingsClick,
                        modifier = Modifier.padding(end = SCREEN_SIDE_PADDING),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TOUCH_TARGET)
                    .padding(horizontal = SCREEN_SIDE_PADDING),
                verticalAlignment = Alignment.Bottom,
            ) {
                // Groups only the two tabs (not the search field) so TalkBack counts them as 1 of 2.
                Row(
                    modifier = Modifier.selectableGroup(),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    NavLink(
                        text = libraryLabel,
                        selected = activeTab == NavTab.LIBRARY,
                        onClick = { onTabClick(NavTab.LIBRARY) },
                    )
                    Spacer(Modifier.width(16.dp))
                    NavLink(
                        text = listsLabel,
                        selected = activeTab == NavTab.LISTS,
                        onClick = { onTabClick(NavTab.LISTS) },
                    )
                }
                Spacer(Modifier.weight(1f))
                searchField()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.onBackground),
            )
        }
    }
}

/**
 * Header of Queue, Playlist detail and the Now Playing interim: a back link
 * (ink, 2dp solid ink underline) with an optional ghost word behind and an
 * optional big [title] under it. No rule.
 *
 * [label] is the visible link text (with its `‹` glyph); [contentDescription]
 * is what TalkBack says ("Back to Playlists"). [title] is natural-case.
 */
@Composable
fun BackHeader(
    label: String,
    contentDescription: String,
    onBackClick: () -> Unit,
    ghostWord: String?,
    title: String?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        if (ghostWord != null) {
            GhostWord(
                text = ghostWord,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-20).dp, y = 8.dp),
            )
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            BackLink(
                label = label,
                contentDescription = contentDescription,
                onClick = onBackClick,
                modifier = Modifier.padding(start = SCREEN_SIDE_PADDING),
            )
            if (title != null) {
                HeaderTitle(
                    title = title,
                    modifier = Modifier.padding(start = SCREEN_SIDE_PADDING, top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun BackLink(
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Box(
        modifier = modifier
            .heightIn(min = TOUCH_TARGET)
            .widthIn(min = TOUCH_TARGET)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
            ),
            color = ink,
            modifier = Modifier
                .clearAndSetSemantics {}
                .drawBehind {
                    val stroke = 3.dp.toPx()
                    drawLine(
                        color = ink,
                        start = Offset(0f, size.height - stroke / 2),
                        end = Offset(size.width, size.height - stroke / 2),
                        strokeWidth = stroke,
                    )
                }
                .padding(bottom = 4.dp),
        )
    }
}

// Previews

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun NavHeaderPreview() {
    SonataTheme {
        NavHeader(
            title = "Library",
            ghostWord = "STACK",
            activeTab = NavTab.LIBRARY,
            onTabClick = {},
            searchField = { SearchField(query = "", active = false, onQueryChange = {}, onClick = {}) },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun BackHeaderPreview() {
    SonataTheme {
        BackHeader(
            label = "‹ now playing",
            contentDescription = "Back to Now Playing",
            onBackClick = {},
            ghostWord = "NEXT",
            title = "Queue",
        )
    }
}
