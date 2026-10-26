package com.fadhli.sonata.ui.library

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Genre
import com.fadhli.sonata.ui.common.AlbumArt
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.ROW_ART_CELL
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.theme.JetBrainsMono

private val GenreNameStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 14.sp,
)

private val GenreCountStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 10.5.sp,
)

/**
 * The Genres tab: one ledger row per genre, square 48dp art from the genre's representative track (square
 * on purpose: round is the artist's shape), the name and "N tracks". The "No genre" entry (name null) is
 * labelled from the string resource and sits last. Keys are the genre ids, never the index.
 */
@Composable
fun GenresList(
    genres: List<Genre>,
    onGenreClick: (Genre) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        itemsIndexed(items = genres, key = { _, genre -> genre.id }) { index, genre ->
            GenreLedgerRow(
                genre = genre,
                showDivider = showsDividerAfter(index, genres.size),
                onClick = { onGenreClick(genre) },
            )
        }
    }
}

@Composable
private fun GenreLedgerRow(
    genre: Genre,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val name = genre.name ?: stringResource(R.string.library_genre_no_genre)
    LedgerRow(
        title = name,
        secondary = pluralStringResource(R.plurals.detail_track_count, genre.trackCount, genre.trackCount),
        titleStyle = GenreNameStyle,
        secondaryStyle = GenreCountStyle,
        onClick = onClick,
        showDivider = showDivider,
        leading = {
            AlbumArt(
                contentUri = genre.representativeTrackUri,
                shapeKey = genre.id,
                cellSize = ROW_ART_CELL,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
        },
    )
}
