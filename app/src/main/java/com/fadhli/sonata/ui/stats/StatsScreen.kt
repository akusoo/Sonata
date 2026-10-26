package com.fadhli.sonata.ui.stats

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.stats.BusiestDay
import com.fadhli.sonata.data.stats.StatsRange
import com.fadhli.sonata.data.stats.StatsResult
import com.fadhli.sonata.data.stats.TopAlbum
import com.fadhli.sonata.data.stats.TopArtist
import com.fadhli.sonata.data.stats.TopTrack
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.common.GhostWord
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.theme.ArchivoBlack
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataShock
import com.fadhli.sonata.ui.theme.SonataTheme
import java.time.LocalDate

/** Touch target of the range links (Concept C: 48dp on every interactive element). */
private val TOUCH_TARGET = 48.dp
private val RANGE_GAP = 20.dp
private val RANK_WIDTH = 28.dp
private val ACCENT_RULE_HEIGHT = 2.dp

private val MastheadStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 11.sp,
    letterSpacing = 0.04.em,
)

/** The lead number: Archivo Black, one line. Sized so "312 h" fits 390dp at 1.3x font scale. */
private val LeadStyle = TextStyle(
    fontFamily = ArchivoBlack,
    fontWeight = FontWeight.Black,
    fontSize = 64.sp,
    lineHeight = 64.sp,
)

/** Plays, rank and the count of the ledger rows: mono bold, like the Settings values. */
private val ValueStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
)

private val PlaysStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
)

/** The range links: the Library sub-tab style (mono bold, ink underline when selected). */
private val RangeLinkStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 12.sp,
    letterSpacing = 0.04.em,
)

/**
 * The stats ("edition") page (i59-b), a newspaper front page: a range picker (week, month, year, all time), then
 * for the picked range the masthead line, the lead total time with its plays, one decorative accent rule, the
 * busiest day, and the top tracks, artists and albums as display-only ledger rows.
 *
 * Stateless: it draws [state] and reports a picked range through [onRangeSelected]. [today] is the phone's local
 * date (the caller captures it once), which the masthead's dates run up to. [header] is the screen's header slot,
 * like the other screens. The picker stays on screen in every state; Loading and Empty fill the space below it.
 */
@Composable
fun StatsScreen(
    state: StatsUiState,
    today: LocalDate,
    onRangeSelected: (StatsRange) -> Unit,
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        header()
        RangePicker(selected = state.selectedRange, onRangeSelected = onRangeSelected)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (state) {
                is StatsUiState.Loading -> LoadingIndicator(modifier = Modifier.fillMaxSize())
                is StatsUiState.Empty -> EmptyPage(range = state.range)
                is StatsUiState.Loaded -> EditionPage(stats = state.stats, range = state.range, today = today)
            }
        }
    }
}

/** The range the state is about, whatever the state is. */
private val StatsUiState.selectedRange: StatsRange
    get() = when (this) {
        is StatsUiState.Loading -> this.range
        is StatsUiState.Empty -> this.range
        is StatsUiState.Loaded -> this.range
    }

/** Week, month, year, all time: four underline links in one selectable group, so TalkBack knows which one is on. */
@Composable
private fun RangePicker(
    selected: StatsRange,
    onRangeSelected: (StatsRange) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = SCREEN_SIDE_PADDING, end = SCREEN_SIDE_PADDING, top = 4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(RANGE_GAP),
    ) {
        StatsRange.entries.forEach { range ->
            RangeLink(
                text = stringResource(range.labelRes()),
                selected = range == selected,
                onClick = { onRangeSelected(range) },
            )
        }
    }
}

/**
 * One range link, drawn like the Library sub-tab: the visible text is uppercase mono, selected in ink with a 2dp ink
 * underline, the others in ink-soft with none. The underline is ink, never the accent. The whole 48dp box is the
 * target and carries the tab role and selected state; TalkBack reads the natural-case [text].
 */
@Composable
private fun RangeLink(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .heightIn(min = TOUCH_TARGET)
            .widthIn(min = TOUCH_TARGET)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = text },
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text = text.uppercase(),
            style = RangeLinkStyle,
            color = if (selected) colors.onBackground else colors.onSurfaceVariant,
            modifier = Modifier
                .clearAndSetSemantics {}
                // Before the padding: the underline sits on the text itself, the padding then lifts it off the row below.
                .drawBehind {
                    if (selected) {
                        val stroke = 2.dp.toPx()
                        val y = size.height - stroke / 2
                        drawLine(
                            color = colors.onBackground,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke,
                        )
                    }
                }
                .padding(bottom = 10.dp),
        )
    }
}

/** The empty state of a range with no counted listens: the existing empty block over a ghost word. */
@Composable
private fun EmptyPage(range: StatsRange) {
    Box(modifier = Modifier.fillMaxSize()) {
        GhostWord(
            text = stringResource(R.string.stats_empty_ghost_word),
            // Centred on the headline of the empty block (the block is centred in the space under the picker).
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 30.dp, y = 310.dp),
        )
        EmptyState(
            icon = SonataIcons.Stats,
            title = stringResource(R.string.stats_empty_title),
            body = stringResource(emptyBodyRes(range)),
        )
    }
}

/**
 * The page of a range with listens. One lazy column: masthead, lead, busiest day, then the three top lists. Each
 * list is skipped when it has no rows, and a dashed divider follows every row except the last one on the page.
 */
@Composable
private fun EditionPage(
    stats: StatsResult.Loaded,
    range: StatsRange,
    today: LocalDate,
) {
    val tracks = remember(stats) {
        stats.topTracks.map { it.toStatRow() }
    }
    val artists = remember(stats) {
        stats.topArtists.map { it.toStatRow() }
    }
    val albums = remember(stats) {
        stats.topAlbums.map { it.toStatRow() }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "masthead") {
            Text(
                // TODO(i59-b): "all time" should read "since <first listen>". StatsResult.Loaded does not carry the
                // first listen date yet, so all time reads "edition · all time" until it does.
                text = mastheadText(range = range, today = today, firstListen = null),
                style = MastheadStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = SCREEN_SIDE_PADDING, end = SCREEN_SIDE_PADDING, top = 12.dp),
            )
        }
        item(key = "lead") {
            Lead(totalMs = stats.totalMs, listenCount = stats.listenCount)
        }
        item(key = "busiest-day") {
            BusiestDayRow(busiest = stats.busiestDay)
        }
        rankedSection(
            sectionKey = "tracks",
            titleRes = R.string.stats_section_top_tracks,
            rows = tracks,
            dividerAfterLast = artists.isNotEmpty() || albums.isNotEmpty(),
        )
        rankedSection(
            sectionKey = "artists",
            titleRes = R.string.stats_section_top_artists,
            rows = artists,
            dividerAfterLast = albums.isNotEmpty(),
        )
        rankedSection(
            sectionKey = "albums",
            titleRes = R.string.stats_section_top_albums,
            rows = albums,
            dividerAfterLast = false,
        )
    }
}

/** The masthead's lead: the total listened time in big type, the plays under it, then the one accent rule. */
@Composable
private fun Lead(totalMs: Long, listenCount: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = SCREEN_SIDE_PADDING, end = SCREEN_SIDE_PADDING, top = 16.dp)
            // Time and plays read as one item.
            .semantics(mergeDescendants = true) {},
    ) {
        Text(
            text = formatListenTotal(totalMs),
            style = LeadStyle,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = playsText(listenCount),
            style = PlaysStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        AccentRule()
        Spacer(Modifier.height(4.dp))
    }
}

/**
 * The one decorative accent: a 2dp line in the shock accent, drawn as a line, never a fill and never text. Hidden
 * from TalkBack.
 */
@Composable
private fun AccentRule(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ACCENT_RULE_HEIGHT)
            .clearAndSetSemantics {}
            .drawBehind {
                val y = size.height / 2
                drawLine(
                    color = SonataShock,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = size.height,
                )
            },
    )
}

/** The busiest day: its date in words as the title, "busiest day" under it, and its time and plays on the right. */
@Composable
private fun BusiestDayRow(busiest: BusiestDay) {
    val label = stringResource(R.string.stats_busiest_day_label)
    val date = busiestDayText(busiest.date)
    val time = formatListenTotal(busiest.listenedMs)
    val plays = playsText(busiest.listenCount)
    val spoken = stringResource(R.string.stats_busiest_day_talkback, label, date, time, plays)
    LedgerRow(
        title = date,
        secondary = label,
        onClick = null,
        showDivider = true,
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
        trailing = {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = time,
                    style = ValueStyle,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = plays,
                    style = PlaysStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

/**
 * A top list: a section header, then one display-only ledger row per entry, numbered from 1. Empty lists add
 * nothing (no header without rows). Keys are the entries' ids, never their positions.
 */
private fun LazyListScope.rankedSection(
    sectionKey: String,
    titleRes: Int,
    rows: List<StatRow>,
    dividerAfterLast: Boolean,
) {
    if (rows.isEmpty()) return
    item(key = "$sectionKey-header") {
        SectionHeader(text = stringResource(titleRes))
    }
    itemsIndexed(
        items = rows,
        key = { _, row -> "$sectionKey-${row.key}" },
    ) { index, row ->
        RankedRow(
            rank = index + 1,
            row = row,
            showDivider = showsDividerAfter(index, rows.size) || (dividerAfterLast && index == rows.lastIndex),
        )
    }
}

/**
 * One ledger row: the mono rank, the name with its secondary line when it has one, the plays on the right. Display
 * only (no click). The whole row is one TalkBack item, e.g. "1, Song, Artist, 14 plays".
 */
@Composable
private fun RankedRow(
    rank: Int,
    row: StatRow,
    showDivider: Boolean,
) {
    val rankText = rank.toString()
    val plays = playsText(row.listenCount)
    val secondary = row.secondary
    val spoken = if (secondary == null) {
        stringResource(R.string.stats_row_talkback, rankText, row.title, plays)
    } else {
        stringResource(R.string.stats_row_talkback_with_secondary, rankText, row.title, secondary, plays)
    }
    LedgerRow(
        title = row.title,
        secondary = secondary,
        onClick = null,
        showDivider = showDivider,
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
        leading = {
            Text(
                text = rankText,
                style = ValueStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(RANK_WIDTH),
            )
        },
        trailing = {
            Text(
                text = plays,
                style = ValueStyle,
                color = MaterialTheme.colorScheme.onBackground,
            )
        },
    )
}

/** One row of a top list as the page draws it: [key] is the entry's id, [secondary] the optional second line. */
private data class StatRow(
    val key: String,
    val title: String,
    val secondary: String?,
    val listenCount: Int,
)

private fun TopTrack.toStatRow() = StatRow(
    key = trackId.toString(),
    title = title,
    secondary = artist,
    listenCount = listenCount,
)

private fun TopArtist.toStatRow() = StatRow(
    key = artistId.toString(),
    title = name,
    secondary = null,
    listenCount = listenCount,
)

private fun TopAlbum.toStatRow() = StatRow(
    key = albumId.toString(),
    title = title,
    secondary = artist,
    listenCount = listenCount,
)

@StringRes
private fun StatsRange.labelRes(): Int = when (this) {
    StatsRange.WEEK -> R.string.stats_range_week
    StatsRange.MONTH -> R.string.stats_range_month
    StatsRange.YEAR -> R.string.stats_range_year
    StatsRange.ALL_TIME -> R.string.stats_range_all_time
}

@StringRes
private fun emptyBodyRes(range: StatsRange): Int = when (range) {
    StatsRange.WEEK -> R.string.stats_empty_body_week
    StatsRange.MONTH -> R.string.stats_empty_body_month
    StatsRange.YEAR -> R.string.stats_empty_body_year
    StatsRange.ALL_TIME -> R.string.stats_empty_body
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF, heightDp = 720)
@Composable
private fun StatsScreenPreview() {
    SonataTheme {
        StatsScreen(
            state = StatsUiState.Loaded(
                range = StatsRange.MONTH,
                stats = StatsResult.Loaded(
                    listenCount = 14,
                    totalMs = 2_700_000L,
                    topTracks = listOf(TopTrack(1L, "Glass Harbour", "Mira Sol", 6, 900_000L)),
                    topArtists = listOf(TopArtist(9L, "Mira Sol", 6, 900_000L)),
                    topAlbums = listOf(TopAlbum(4L, "Harbour Sessions", "Mira Sol", 6, 900_000L)),
                    busiestDay = BusiestDay(LocalDate.of(2026, 10, 23), listenedMs = 900_000L, listenCount = 6),
                    firstListen = LocalDate.of(2026, 10, 1),
                ),
            ),
            today = LocalDate.of(2026, 10, 26),
            onRangeSelected = {},
        )
    }
}
