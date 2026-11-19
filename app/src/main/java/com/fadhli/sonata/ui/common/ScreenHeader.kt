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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.navigation.NavTab
import com.fadhli.sonata.ui.theme.ArchivoBlack
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors
import com.fadhli.sonata.ui.theme.SonataTheme

/** Minimum touch target on every interactive header element. */
private val TOUCH_TARGET = 48.dp

/** The big Archivo Black title: 32sp, uppercase with a trailing period. [title] is natural-case ("Library"). */
@Composable
private fun HeaderTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title.uppercase() + ".",
        style = TextStyle(
            fontFamily = ArchivoBlack,
            fontWeight = FontWeight.Black,
            fontSize = 32.sp,
            lineHeight = 34.sp,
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
 * One link of the level-1 tab row (Library, Lists). Archivo Bold 15 (labelLarge): ink with a 2dp accent underline
 * when [selected], ink-soft and no underline when not. The whole 48dp-tall box is the tap target and carries the
 * tab role and selected state for TalkBack; the visible text is hidden from semantics so TalkBack reads the
 * natural-case [text] once.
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
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.onBackground else colors.onSurfaceVariant,
            modifier = Modifier
                .clearAndSetSemantics {}
                // drawBehind before padding: draws against the text box, so the underline lands just under the
                // word. The shock accent is decorative-only, which an underline is.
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
 * The "Settings" text link at the title row's right (i15-a), set as a text link: Archivo Bold 15 in ink with a
 * dashed underline. Not a tab: no selected state, no accent. The whole 48dp box is the tap target; the visible
 * text is hidden from semantics so TalkBack reads "Settings" once.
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
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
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
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                    )
                }
                .padding(bottom = 6.dp),
        )
    }
}

/**
 * Header of Library, Lists and Search: the big title on the left, then (on Library and Lists) the Search icon
 * button and the "Settings" text link at the right of the title row. Below it, the Library / Lists tab row with
 * [searchField] at its end on Search (the active field), and a 1dp ink rule under the row. Fixed above the
 * scrolling content; the caller applies the status-bar inset (the Scaffold does).
 *
 * [title] is natural-case ("Library"); uppercase and the period are added here.
 *
 * [searchField] is the one Search Field: an icon button when idle (Library, Lists: [activeTab] non-null, it goes in
 * the title row) and the active field on Search ([activeTab] null, it goes in the tab row).
 *
 * [onSettingsClick] non-null shows the "Settings" link in the title row (Library and Lists only; Search passes
 * null). The title row is the same height either way, so the headers do not shift between tabs.
 */
@Composable
fun NavHeader(
    title: String,
    activeTab: NavTab?,
    onTabClick: (NavTab) -> Unit,
    searchField: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onSettingsClick: (() -> Unit)? = null,
) {
    val libraryLabel = stringResource(R.string.nav_tab_library)
    val listsLabel = stringResource(R.string.nav_tab_lists)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = TOUCH_TARGET)
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderTitle(
                title = title,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = SCREEN_SIDE_PADDING),
            )
            if (activeTab != null) {
                searchField()
            }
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
            if (activeTab == null) {
                searchField()
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.onBackground),
        )
    }
}

/**
 * Header of Queue, Playlist detail, Settings and the other back-linked screens: a back link (Archivo Bold 15, ink,
 * no underline, as on the PSettings and PAlbumDetail boards) and an optional big [title] under it.
 *
 * [label] is the visible link text (with its `‹` glyph); [contentDescription] is what TalkBack says ("Back to
 * Playlists"). [title] is natural-case.
 */
@Composable
fun BackHeader(
    label: String,
    contentDescription: String,
    onBackClick: () -> Unit,
    title: String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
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
            style = MaterialTheme.typography.labelLarge,
            color = ink,
            modifier = Modifier.clearAndSetSemantics {},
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
            activeTab = NavTab.LIBRARY,
            onTabClick = {},
            searchField = { SearchField(query = "", active = false, onQueryChange = {}, onClick = {}) },
            onSettingsClick = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun BackHeaderPreview() {
    SonataTheme {
        BackHeader(
            label = "‹ Now playing",
            contentDescription = "Back to Now Playing",
            onBackClick = {},
            title = "Queue",
        )
    }
}
