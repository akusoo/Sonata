package com.fadhli.sonata.ui.detail

import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.theme.SonataData
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.FavoriteMark
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.common.formatMinutesSeconds
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.nowplaying.formatDuration
import com.fadhli.sonata.ui.sheets.AlbumOverflowSheet
import com.fadhli.sonata.ui.sheets.ChangeCoverSheet
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors
import com.fadhli.sonata.ui.theme.SonataTheme

private val ART_SIZE = 140.dp

private val IndexStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
)

/**
 * Album detail: the header (140dp art with a 3dp accent rule under it, title,
 * artist, `N tracks · Mm Ss`), `play all` / `shuffle`, and the tracks as
 * ledger rows with the track's position number in place of per-row art (the
 * album art is the header). [onNotFound] is called once if the album is gone
 * so the caller can navigate back. The cover actions (i116-c) show a `more` link
 * when the state offers them; its sheet and the change-cover sheet are hosted here.
 */
@Composable
fun AlbumDetailScreen(
    state: AlbumDetailUiState,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (index: Int) -> Unit,
    onNotFound: () -> Unit,
    header: @Composable () -> Unit = {},
    onChangeCover: () -> Unit = {},
    onRemoveCover: () -> Unit = {},
    onCoverPicked: (releaseId: String) -> Unit = {},
    onCoverPickerDismissed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Which sheet the `more` link opened: local and ephemeral, like the playlist overflow.
    var moreOpen by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxSize()) {
        header()
        when (state) {
            is AlbumDetailUiState.Loading -> LoadingIndicator(
                modifier = Modifier.fillMaxSize(),
                caption = stringResource(R.string.loading_caption),
            )

            is AlbumDetailUiState.NotFound -> {
                // Once per entry into NotFound, not per recomposition.
                val currentOnNotFound by rememberUpdatedState(onNotFound)
                LaunchedEffect(Unit) { currentOnNotFound() }
                Box(modifier = Modifier.fillMaxSize())
            }

            is AlbumDetailUiState.Loaded -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                item(key = "header") { AlbumHeader(state.album, state.tracks) }
                item(key = "actions") {
                    DetailActions(
                        onPlayAll = onPlayAll,
                        onShuffle = onShuffle,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                        onMoreClick = if (state.coverActions) ({ moreOpen = true }) else null,
                    )
                }
                itemsIndexed(items = state.tracks, key = { _, track -> track.id }) { index, track ->
                    LedgerRow(
                        title = track.title,
                        onClick = { onTrackClick(index) },
                        showDivider = showsDividerAfter(index, state.tracks.size),
                        leading = {
                            // The position is implied by the row's place in the list, so TalkBack skips it.
                            Text(
                                text = (index + 1).toString(),
                                style = IndexStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .widthIn(min = 24.dp)
                                    .clearAndSetSemantics {},
                            )
                        },
                        trailing = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (track.id in state.favoriteTrackIds) FavoriteMark()
                                Text(
                                    text = formatDuration(track.durationMs),
                                    style = SonataData,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                    )
                }
            }
        }
        // Sheets are window-level, so they sit after the list, not inside it.
        if (state is AlbumDetailUiState.Loaded) {
            if (state.coverActions && moreOpen) {
                AlbumOverflowSheet(
                    album = state.album,
                    onChangeCover = onChangeCover,
                    onRemoveCover = onRemoveCover,
                    onDismiss = { moreOpen = false },
                )
            }
            state.coverPicker?.let { picker ->
                ChangeCoverSheet(
                    picker = picker,
                    onPick = onCoverPicked,
                    onDismiss = onCoverPickerDismissed,
                )
            }
        }
    }
}

@Composable
private fun AlbumHeader(album: Album, tracks: List<Track>) {
    val colors = MaterialTheme.colorScheme
    val meta = stringResource(
        R.string.detail_album_meta,
        pluralStringResource(R.plurals.detail_track_count, tracks.size, tracks.size),
        formatMinutesSeconds(tracks.sumOf { it.durationMs }),
    )
    Row(
        modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column {
            AlbumArt(
                contentUri = album.representativeTrackUri,
                shapeKey = album.id,
                cellSize = cellSizeForTile(ART_SIZE),
                contentDescription = null,
                modifier = Modifier.size(ART_SIZE),
            )
            Spacer(Modifier.height(12.dp))
            // Decorative accent rule (the shock accent is fills and rules only), as wide as the art.
            Box(
                Modifier
                    .width(ART_SIZE)
                    .height(3.dp)
                    .background(LocalSonataExtraColors.current.shock),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.title.uppercase(),
                style = DetailTitleStyle,
                color = colors.onBackground,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = album.artist,
                style = DetailSubtitleStyle,
                color = colors.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = meta,
                style = DetailMetaStyle,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

// Previews

private fun previewTrack(id: Long, title: String) = Track(
    id = id,
    title = title,
    artist = "Artist Name",
    artistId = 1,
    album = "Album Title",
    albumId = 1,
    durationMs = 200_000L + id * 7_000,
    trackNumber = id.toInt(),
    dateAddedSeconds = 0,
    contentUri = Uri.parse("content://media/external/audio/media/$id"),
    albumArtUri = Uri.parse("content://media/external/audio/albumart/1"),
)

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun AlbumDetailLoadedPreview() {
    SonataTheme {
        AlbumDetailScreen(
            state = AlbumDetailUiState.Loaded(
                album = Album(
                    id = 1, title = "Album Title Here", artist = "Artist Name", artistId = 1, trackCount = 3,
                    albumArtUri = Uri.parse("content://media/external/audio/albumart/1"),
                    representativeTrackUri = Uri.parse("content://media/external/audio/media/1"),
                ),
                tracks = listOf(previewTrack(1, "First Song"), previewTrack(2, "Second Song"), previewTrack(3, "Third Song")),
                favoriteTrackIds = setOf(2L),
            ),
            onPlayAll = {}, onShuffle = {}, onTrackClick = {}, onNotFound = {},
            header = { Text("Back header") },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun AlbumDetailLoadingPreview() {
    SonataTheme {
        AlbumDetailScreen(
            state = AlbumDetailUiState.Loading,
            onPlayAll = {}, onShuffle = {}, onTrackClick = {}, onNotFound = {},
        )
    }
}
