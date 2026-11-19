package com.fadhli.sonata.ui.sheets

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.size.Dimension
import coil3.size.Size
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.HalftonePlaceholder
import com.fadhli.sonata.ui.common.HalftoneTransformation
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.cellSizeForTile
import com.fadhli.sonata.ui.common.tornShapeIndex
import com.fadhli.sonata.ui.detail.CoverCandidate
import com.fadhli.sonata.ui.detail.CoverPickerState
import com.fadhli.sonata.ui.theme.JetBrainsMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors

private const val COVER_COLUMNS = 4
private val TILE_GAP = 8.dp

private val CaptionStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
)

/**
 * SHEET / CHANGE COVER (i116-c, decision 2): the other releases for an album as halftone thumbnails, four to a row.
 * The thumbnails arrive one by one from the view model ([CoverPickerState.loading] until the last one); a tile tap
 * calls [onPick], and the view model closes the sheet once the pick is stored. When nothing is
 * offered, the one line says so (no other covers, or offline). A failed pick keeps the sheet open with its line.
 */
@Composable
fun ChangeCoverSheet(
    picker: CoverPickerState,
    onPick: (releaseId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    BottomSheetFrame(onDismiss = onDismiss) {
        SheetTitle(text = stringResource(R.string.sheet_cover_title))
        Column(
            modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING),
            verticalArrangement = Arrangement.spacedBy(TILE_GAP),
        ) {
            picker.candidates.chunked(COVER_COLUMNS).forEachIndexed { row, chunk ->
                Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                    chunk.forEachIndexed { column, candidate ->
                        val number = row * COVER_COLUMNS + column + 1
                        key(candidate.releaseId) {
                            CoverCandidateTile(
                                candidate = candidate,
                                description = stringResource(
                                    R.string.sheet_cover_candidate_content_description,
                                    number,
                                    picker.candidates.size,
                                ),
                                onClick = { onPick(candidate.releaseId) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    // A short last row keeps the same tile width as the full ones.
                    repeat(COVER_COLUMNS - chunk.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (picker.loading) {
            Text(
                text = stringResource(R.string.sheet_cover_looking),
                style = CaptionStyle,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp),
            )
        } else if (picker.candidates.isEmpty()) {
            Text(
                text = stringResource(R.string.sheet_cover_none),
                style = CaptionStyle,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp),
            )
        }
        if (picker.pickFailed) {
            Text(
                text = stringResource(R.string.sheet_cover_pick_failed),
                style = CaptionStyle,
                // Text in accentStrong (primary), the contrast-safe accent; the tile grid itself stays neutral.
                color = colors.primary,
                modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

/**
 * One candidate: its 500 px front image halftoned with the same transformation as the album tiles (torn shape, paper
 * outside it). The square is a single tap target, far above 48dp. The bitmap is decoded and halftoned on
 * `Dispatchers.Default`; the halftone placeholder shows until then. No clip: the torn shape is drawn by the transform.
 */
@Composable
private fun CoverCandidateTile(
    candidate: CoverCandidate,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val paperArgb = LocalSonataExtraColors.current.paper2.toArgb()
    val shapeKey = candidate.releaseId.hashCode().toLong()
    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        val side: Dp = maxWidth
        val cellDp = cellSizeForTile(side)
        val bitmap by produceState<ImageBitmap?>(initialValue = null, candidate.releaseId, side) {
            value = withContext(Dispatchers.Default) {
                val sidePx = with(density) { side.toPx() }.toInt().coerceAtLeast(1)
                halftoneCover(
                    bytes = candidate.thumbnail,
                    cellPx = with(density) { cellDp.toPx() },
                    paperArgb = paperArgb,
                    shapeIndex = tornShapeIndex(shapeKey),
                    sidePx = sidePx,
                )
            }
        }
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            HalftonePlaceholder(cellSize = cellDp, shapeKey = shapeKey, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Decodes the candidate bytes and halftones them at [sidePx]. Null when the bytes do not decode. */
private suspend fun halftoneCover(
    bytes: ByteArray,
    cellPx: Float,
    paperArgb: Int,
    shapeIndex: Int,
    sidePx: Int,
): ImageBitmap? {
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val out = HalftoneTransformation(cellPx, paperArgb, shapeIndex).transform(
        decoded,
        Size(Dimension.Pixels(sidePx), Dimension.Pixels(sidePx)),
    )
    return out.asImageBitmap()
}
