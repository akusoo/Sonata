package com.fadhli.sonata.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.ui.common.tornBarPath
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors

/** Height of the sheet's torn top edge (peak to valley); the content starts below it. */
private val TORN_EDGE_AMPLITUDE = 6.dp

/** Mean peak-to-peak distance of the zigzag top edge: the tighter ~24dp teeth of the identity boards. */
private val TORN_EDGE_PERIOD = 24.dp

/**
 * The frame every bottom sheet in the app sits in (3c-3): a modal sheet with an ink scrim at 45%, a raised
 * surface with NO corner radius and NO elevation (a deliberate break from the usual rounded-top sheet),
 * and a zigzag top edge (24dp teeth, the polygon of `tornBarPath`), drawn as one filled path (never
 * `Modifier.clip`, see `TornEdge.kt`). The scrim, back-press and swipe-down dismissal, focus on open and
 * TalkBack's dismiss action all come from Material's [ModalBottomSheet]; only its visual chrome is replaced.
 * The sheet sizes to [content]; it opens fully expanded (no half-open stop).
 *
 * @param onDismiss called when the scrim is tapped, the sheet is swiped away or back is pressed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheetFrame(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // Transparent, square, flat: the paper surface (with its torn top) is drawn by the Column below,
        // so the scrim shows through the notches of the wave.
        containerColor = Color.Transparent,
        shape = RectangleShape,
        tonalElevation = 0.dp,
        scrimColor = LocalSonataExtraColors.current.scrim,
        dragHandle = null,
        // No inset padding around the surface: the paper runs behind the navigation bar and the column
        // below pads its own content clear of it.
        contentWindowInsets = { WindowInsets(0) },
    ) {
        TornSheetSurface(modifier = modifier, content = content)
    }
}

@Composable
private fun TornSheetSurface(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    // Sheets sit one step up from the ground: the raised tone (paper in light, paper-2 in dark).
    val paper = LocalSonataExtraColors.current.raised
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawWithCache {
                // A zero-size draw pass can happen while the sheet is measured; tornBarPath needs a width.
                if (size.width <= 0f) return@drawWithCache onDrawBehind {}
                val path = tornBarPath(
                    widthPx = size.width,
                    heightPx = size.height,
                    amplitudePx = TORN_EDGE_AMPLITUDE.toPx(),
                    basePeriodPx = TORN_EDGE_PERIOD.toPx(),
                )
                onDrawBehind { drawPath(path, paper) }
            }
            .padding(top = TORN_EDGE_AMPLITUDE)
            .navigationBarsPadding(),
    ) {
        SheetHandle()
        content()
    }
}

/** The grab handle under the zigzag: 40 x 4dp in ink-soft, square, centred. Decorative (swipe works on the whole sheet). */
@Composable
private fun SheetHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 8.dp)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 40.dp, height = 4.dp)
                .background(MaterialTheme.colorScheme.onSurfaceVariant),
        )
    }
}

