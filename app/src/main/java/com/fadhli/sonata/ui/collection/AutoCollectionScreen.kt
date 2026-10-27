package com.fadhli.sonata.ui.collection

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.EmptyState
import com.fadhli.sonata.ui.common.LedgerTrackRow
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.common.formatHoursMinutes
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.detail.DetailActions
import com.fadhli.sonata.ui.detail.DetailMetaStyle
import com.fadhli.sonata.ui.detail.DetailTitleStyle
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * An automatic collection page (i53-a): the collection name as the title, `N tracks · Hh Mm`, `play` / `shuffle`,
 * then a TRACKS section of [LedgerTrackRow]s. A tap plays the collection from that row (the caller queues it with
 * `countAsUserPick`); the `⋯` opens the track overflow sheet, hosted by MainActivity like the other detail rows.
 *
 * Empty: the title and count line stay, and an [EmptyState] fills the rest. Play and shuffle are not drawn for an
 * empty collection, since there is nothing to play. [header] is the back header, drawn above the body in every state.
 */
@Composable
fun AutoCollectionScreen(
    kind: AutoCollection,
    state: AutoCollectionUiState,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (index: Int) -> Unit,
    onTrackOverflowClick: (index: Int) -> Unit,
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        header()
        when (state) {
            is AutoCollectionUiState.Loading -> LoadingIndicator(
                modifier = Modifier.fillMaxSize(),
                caption = stringResource(R.string.loading_caption),
            )

            is AutoCollectionUiState.Loaded -> if (state.tracks.isEmpty()) {
                AutoCollectionTitle(kind = kind, tracks = state.tracks)
                Box(modifier = Modifier.weight(1f)) {
                    EmptyState(
                        icon = emptyIcon(kind),
                        title = stringResource(kind.emptyTitleRes),
                        body = stringResource(kind.emptyBodyRes),
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item(key = "header") { AutoCollectionTitle(kind = kind, tracks = state.tracks) }
                    item(key = "actions") {
                        DetailActions(
                            onPlayAll = onPlayAll,
                            onShuffle = onShuffle,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    item(key = "tracksHeader") { SectionHeader(stringResource(R.string.detail_section_tracks)) }
                    itemsIndexed(items = state.tracks, key = { _, track -> track.id }) { index, track ->
                        LedgerTrackRow(
                            track = track,
                            showDivider = showsDividerAfter(index, state.tracks.size),
                            onClick = { onTrackClick(index) },
                            onOverflowClick = { onTrackOverflowClick(index) },
                            isFavorite = track.id in state.favoriteTrackIds,
                        )
                    }
                }
            }
        }
    }
}

/** The collection name (Archivo, uppercase) over its `N tracks · Hh Mm` count line. */
@Composable
private fun AutoCollectionTitle(kind: AutoCollection, tracks: List<Track>) {
    val colors = MaterialTheme.colorScheme
    val totalMs = remember(tracks) { tracks.sumOf { it.durationMs } }
    val meta = stringResource(
        R.string.detail_auto_meta,
        pluralStringResource(R.plurals.detail_track_count, tracks.size, tracks.size),
        formatHoursMinutes(totalMs),
    )
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = SCREEN_SIDE_PADDING, vertical = 8.dp)) {
        Text(
            text = stringResource(kind.titleRes).uppercase(),
            style = DetailTitleStyle,
            color = colors.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(text = meta, style = DetailMetaStyle, color = colors.onSurfaceVariant)
    }
}

/** The EmptyState icon per collection: recently added shows a plus (songs being added), most played a chart. */
private fun emptyIcon(kind: AutoCollection): ImageVector = when (kind) {
    AutoCollection.RECENTLY_ADDED -> SonataIcons.Plus
    // PLACEHOLDER icon (i53-b contract stub): the UI side picks the real one.
    AutoCollection.NEVER_PLAYED -> SonataIcons.Info
    AutoCollection.MOST_PLAYED -> SonataIcons.Stats
}

// Previews

private fun previewTrack(id: Long, title: String) = Track(
    id = id,
    title = title,
    artist = "Artist Name",
    artistId = 1,
    album = "Album $id",
    albumId = id,
    durationMs = 200_000L + id * 7_000,
    trackNumber = id.toInt(),
    dateAddedSeconds = 0,
    contentUri = Uri.parse("content://media/external/audio/media/$id"),
    albumArtUri = Uri.parse("content://media/external/audio/albumart/$id"),
    folder = "Music/Ambient/",
)

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun AutoCollectionLoadedPreview() {
    SonataTheme {
        AutoCollectionScreen(
            kind = AutoCollection.MOST_PLAYED,
            state = AutoCollectionUiState.Loaded(
                tracks = listOf(previewTrack(1, "First Song"), previewTrack(2, "Second Song")),
                favoriteTrackIds = setOf(2L),
            ),
            onPlayAll = {}, onShuffle = {}, onTrackClick = {}, onTrackOverflowClick = {},
            header = { Text("Back header") },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF, heightDp = 480)
@Composable
private fun AutoCollectionEmptyPreview() {
    SonataTheme {
        AutoCollectionScreen(
            kind = AutoCollection.RECENTLY_ADDED,
            state = AutoCollectionUiState.Loaded(tracks = emptyList(), favoriteTrackIds = emptySet()),
            onPlayAll = {}, onShuffle = {}, onTrackClick = {}, onTrackOverflowClick = {},
            header = { Text("Back header") },
        )
    }
}
