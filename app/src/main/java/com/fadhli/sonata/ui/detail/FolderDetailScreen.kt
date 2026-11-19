package com.fadhli.sonata.ui.detail

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.LedgerTrackRow
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.common.formatHoursMinutes
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.theme.SonataTheme
import com.fadhli.sonata.ui.theme.SonataData


/** The folder's square art in the header: torn like every other art tile, not clipped. */
private val FOLDER_ART_SIZE = 120.dp

/**
 * Folder detail (i54-b): a square 120dp art from the folder's representative track, the folder name (the root
 * gets the localized "storage root"), the full relative path under it, `N tracks · Hh Mm`, `play all` /
 * `shuffle`, then a TRACKS section of [LedgerTrackRow]s: a tap plays the folder from that row, the `⋯` opens the
 * track overflow sheet (hosted by MainActivity, like the Genre rows). [onNotFound] is called once if the folder
 * is gone so the caller can navigate back.
 */
@Composable
fun FolderDetailScreen(
    state: FolderDetailUiState,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (index: Int) -> Unit,
    onTrackOverflowClick: (index: Int) -> Unit,
    onNotFound: () -> Unit,
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        header()
        when (state) {
            is FolderDetailUiState.Loading -> LoadingIndicator(
                modifier = Modifier.fillMaxSize(),
                caption = stringResource(R.string.loading_caption),
            )

            is FolderDetailUiState.NotFound -> {
                val currentOnNotFound by rememberUpdatedState(onNotFound)
                LaunchedEffect(Unit) { currentOnNotFound() }
                Box(modifier = Modifier.fillMaxSize())
            }

            is FolderDetailUiState.Loaded -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                item(key = "header") { FolderHeader(state.folder) }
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

@Composable
private fun FolderHeader(folder: Folder) {
    val colors = MaterialTheme.colorScheme
    val name = folder.name.ifEmpty { stringResource(R.string.library_folder_storage_root) }
    // The full relative path, without its trailing slash; the storage root is shown as "/".
    val path = folder.path.trimEnd('/').ifEmpty { "/" }
    val meta = stringResource(
        R.string.detail_folder_meta,
        pluralStringResource(R.plurals.detail_track_count, folder.trackCount, folder.trackCount),
        formatHoursMinutes(folder.durationMs),
    )
    Row(
        modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(
            contentUri = folder.representativeTrackUri,
            shapeKey = folder.id,
            cellSize = cellSizeForTile(FOLDER_ART_SIZE),
            contentDescription = null,
            modifier = Modifier.size(FOLDER_ART_SIZE),
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name.uppercase(),
                style = DetailTitleStyle,
                color = colors.onBackground,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            // The path is shown whole (it wraps); it is the only place a folder's full location appears.
            Text(text = path, style = SonataData, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(text = meta, style = DetailMetaStyle, color = colors.onSurfaceVariant)
        }
    }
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
private fun FolderDetailLoadedPreview() {
    SonataTheme {
        FolderDetailScreen(
            state = FolderDetailUiState.Loaded(
                folder = Folder(
                    id = 2L, path = "Music/Ambient/Long Sessions/Disc 2/", name = "Disc 2", parentPath = "Music/Ambient/Long Sessions/",
                    trackCount = 3, durationMs = 1_200_000, representativeTrackId = 1L,
                    representativeTrackUri = Uri.parse("content://media/external/audio/media/1"),
                ),
                tracks = listOf(previewTrack(1, "First Song"), previewTrack(2, "Second Song"), previewTrack(3, "Third Song")),
                favoriteTrackIds = setOf(2L),
            ),
            onPlayAll = {}, onShuffle = {}, onTrackClick = {}, onTrackOverflowClick = {}, onNotFound = {},
            header = { Text("Back header") },
        )
    }
}
