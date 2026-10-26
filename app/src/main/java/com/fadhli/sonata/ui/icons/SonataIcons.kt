package com.fadhli.sonata.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The app's one icon set (3c-7): feather-style line icons, replacing every stock Material glyph. Each is a
 * 24x24 [ImageVector] drawn as an OUTLINE: 2px stroke, round caps and joins, no fill (the filled heart is the
 * one exception). They are tinted by the call site through `Icon(tint = ...)`, exactly like the Material icons
 * they replace, so the artboard colour below (black) is never shown.
 *
 * Deliberately not in the set (bespoke drawing, not glyphs): the equalizer bars, the scrub-line playhead, the
 * mini-player's torn edge, and Now Playing's and the mini-player's play/pause shapes.
 */
object SonataIcons {

    /** `‹` back chevron. */
    val Back: ImageVector by lazy {
        icon("Back") {
            moveTo(15f, 18f); lineTo(9f, 12f); lineTo(15f, 6f)
        }
    }

    val Play: ImageVector by lazy {
        icon("Play") {
            moveTo(6f, 4f); lineTo(20f, 12f); lineTo(6f, 20f); close()
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            moveTo(8f, 5f); lineTo(8f, 19f)
            moveTo(16f, 5f); lineTo(16f, 19f)
        }
    }

    val SkipPrev: ImageVector by lazy {
        icon("SkipPrev") {
            moveTo(19f, 20f); lineTo(9f, 12f); lineTo(19f, 4f); close()
            moveTo(5f, 19f); lineTo(5f, 5f)
        }
    }

    val SkipNext: ImageVector by lazy {
        icon("SkipNext") {
            moveTo(5f, 4f); lineTo(15f, 12f); lineTo(5f, 20f); close()
            moveTo(19f, 5f); lineTo(19f, 19f)
        }
    }

    val Shuffle: ImageVector by lazy {
        icon("Shuffle") {
            moveTo(16f, 3f); lineTo(21f, 3f); lineTo(21f, 8f)
            moveTo(4f, 20f); lineTo(21f, 3f)
            moveTo(21f, 16f); lineTo(21f, 21f); lineTo(16f, 21f)
            moveTo(15f, 15f); lineTo(21f, 21f)
            moveTo(4f, 4f); lineTo(9f, 9f)
        }
    }

    val Repeat: ImageVector by lazy {
        icon("Repeat") { repeatLoop() }
    }

    /** The repeat loop with a small `1` in the middle. */
    val RepeatOne: ImageVector by lazy {
        icon("RepeatOne") {
            repeatLoop()
            moveTo(11f, 10f); lineTo(12.5f, 9f); lineTo(12.5f, 15f)
        }
    }

    val HeartOutline: ImageVector by lazy {
        icon("HeartOutline") { heart() }
    }

    /** The heart, filled (the ink of the stroke is the fill too). */
    val HeartFilled: ImageVector by lazy {
        icon("HeartFilled", filled = true) { heart() }
    }

    /** A five-point star, outlined: an unrated or unfilled step of a track's 1 to 5 rating (i66-a). */
    val StarOutline: ImageVector by lazy {
        icon("StarOutline") { star() }
    }

    /** The same star, filled: a step at or below the track's rating (i66-a). */
    val StarFilled: ImageVector by lazy {
        icon("StarFilled", filled = true) { star() }
    }

    /** `⋯` kebab: three small rings in a row (r=1 with the 2px stroke: solid discs about 4 units across). */
    val Kebab: ImageVector by lazy {
        icon("Kebab") {
            circle(5f, 12f, 1f); circle(12f, 12f, 1f); circle(19f, 12f, 1f)
        }
    }

    val Plus: ImageVector by lazy {
        icon("Plus") {
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            moveTo(20f, 6f); lineTo(9f, 17f); lineTo(4f, 12f)
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            circle(11f, 11f, 8f)
            moveTo(21f, 21f); lineTo(16.65f, 16.65f)
        }
    }

    /** `✕` clear. */
    val Clear: ImageVector by lazy {
        icon("Clear") {
            moveTo(18f, 6f); lineTo(6f, 18f)
            moveTo(6f, 6f); lineTo(18f, 18f)
        }
    }

    /** Three stacked lines and a small play arrow. */
    val Queue: ImageVector by lazy {
        icon("Queue") {
            moveTo(3f, 6f); lineTo(15f, 6f)
            moveTo(3f, 12f); lineTo(15f, 12f)
            moveTo(3f, 18f); lineTo(10f, 18f)
            moveTo(17f, 14f); lineTo(22f, 18f); lineTo(17f, 22f); close()
        }
    }

    /** `≡` drag handle. */
    val DragHandle: ImageVector by lazy {
        icon("DragHandle") {
            moveTo(4f, 8f); lineTo(20f, 8f)
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(4f, 16f); lineTo(20f, 16f)
        }
    }

    /** Two arrows, one down and one up. */
    val Sort: ImageVector by lazy {
        icon("Sort") {
            moveTo(7f, 4f); lineTo(7f, 20f)
            moveTo(3f, 16f); lineTo(7f, 20f); lineTo(11f, 16f)
            moveTo(17f, 20f); lineTo(17f, 4f)
            moveTo(13f, 8f); lineTo(17f, 4f); lineTo(21f, 8f)
        }
    }

    /** Two circular arrows, chasing each other: rescan. */
    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            moveTo(23f, 4f); lineTo(23f, 10f); lineTo(17f, 10f)
            moveTo(1f, 20f); lineTo(1f, 14f); lineTo(7f, 14f)
            moveTo(3.51f, 9f)
            arcToRelative(9f, 9f, 0f, false, true, 14.85f, -3.36f)
            lineTo(23f, 10f)
            moveTo(1f, 14f)
            lineTo(5.64f, 18.36f)
            arcTo(9f, 9f, 0f, false, false, 20.49f, 15f)
        }
    }

    /** Three lines, shortening. */
    val Filter: ImageVector by lazy {
        icon("Filter") {
            moveTo(4f, 6f); lineTo(20f, 6f)
            moveTo(7f, 12f); lineTo(17f, 12f)
            moveTo(10f, 18f); lineTo(14f, 18f)
        }
    }

    val Trash: ImageVector by lazy {
        icon("Trash") {
            moveTo(3f, 6f); lineTo(21f, 6f)
            moveTo(19f, 6f); lineTo(19f, 20f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            lineTo(7f, 22f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            lineTo(5f, 6f)
            moveTo(8f, 6f); lineTo(8f, 4f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            lineToRelative(4f, 0f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            lineTo(16f, 6f)
        }
    }

    /** Pencil, for rename. */
    val Pencil: ImageVector by lazy {
        icon("Pencil") {
            moveTo(17f, 3f)
            arcToRelative(2.828f, 2.828f, 0f, true, true, 4f, 4f)
            lineTo(7.5f, 20.5f); lineTo(2f, 22f); lineTo(3.5f, 16.5f); close()
        }
    }

    /** Push-pin, for pin / unpin. */
    val Pin: ImageVector by lazy {
        icon("Pin") {
            moveTo(9f, 3f); lineTo(15f, 3f)
            moveTo(10f, 3f); lineTo(10f, 10f); lineTo(6f, 15f); lineTo(18f, 15f); lineTo(14f, 10f); lineTo(14f, 3f)
            moveTo(12f, 15f); lineTo(12f, 21f)
        }
    }

    /** A tray with an arrow leaving it, for export (the playlist's `export .m3u` row). */
    val Export: ImageVector by lazy {
        icon("Export") {
            moveTo(21f, 15f); lineToRelative(0f, 4f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            lineTo(5f, 21f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            lineToRelative(0f, -4f)
            moveTo(17f, 8f); lineTo(12f, 3f); lineTo(7f, 8f)
            moveTo(12f, 3f); lineTo(12f, 15f)
        }
    }

    /** A square with a circle in it. */
    val Album: ImageVector by lazy {
        icon("Album") {
            roundedRect(3f, 3f, 18f, 18f, 2f)
            circle(12f, 12f, 4f)
        }
    }

    /** A head and shoulders. */
    val Artist: ImageVector by lazy {
        icon("Artist") {
            circle(12f, 7f, 4f)
            moveTo(20f, 21f); lineTo(20f, 19f)
            arcToRelative(4f, 4f, 0f, false, false, -4f, -4f)
            lineTo(8f, 15f)
            arcToRelative(4f, 4f, 0f, false, false, -4f, 4f)
            lineTo(4f, 21f)
        }
    }

    val Info: ImageVector by lazy {
        icon("Info") {
            circle(12f, 12f, 10f)
            moveTo(12f, 16f); lineTo(12f, 12f)
            dot(12f, 8f)
        }
    }

    /** A folder struck through, for the empty library. */
    /** A closed folder (feather `folder`), for the Folders tab rows. Same outline as [FolderOff] without the slash. */
    val Folder: ImageVector by lazy {
        icon("Folder") {
            moveTo(22f, 19f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            lineTo(4f, 21f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            lineTo(2f, 5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            lineToRelative(5f, 0f)
            lineToRelative(2f, 3f)
            lineToRelative(9f, 0f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            close()
        }
    }

    val FolderOff: ImageVector by lazy {
        icon("FolderOff") {
            moveTo(22f, 19f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            lineTo(4f, 21f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            lineTo(2f, 5f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            lineToRelative(5f, 0f)
            lineToRelative(2f, 3f)
            lineToRelative(9f, 0f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            close()
            moveTo(2f, 2f); lineTo(22f, 22f)
        }
    }

    /** An open padlock, for the permission state. */
    val LockOpen: ImageVector by lazy {
        icon("LockOpen") {
            roundedRect(3f, 11f, 18f, 11f, 2f)
            moveTo(7f, 11f); lineTo(7f, 7f)
            arcToRelative(5f, 5f, 0f, false, true, 9.9f, -1f)
        }
    }

    /** Three bars of rising height (a histogram), for the stats page's empty state. */
    val Stats: ImageVector by lazy {
        icon("Stats") {
            moveTo(6f, 20f); lineTo(6f, 14f)
            moveTo(12f, 20f); lineTo(12f, 4f)
            moveTo(18f, 20f); lineTo(18f, 10f)
        }
    }
}

private fun icon(
    name: String,
    filled: Boolean = false,
    build: PathBuilder.() -> Unit,
): ImageVector = ImageVector.Builder(
    name = "Sonata.$name",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).path(
    fill = if (filled) SolidColor(Color.Black) else null,
    stroke = SolidColor(Color.Black),
    strokeLineWidth = 2f,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
    pathBuilder = build,
).build()

/** A dot: a zero-length line, which a round cap draws as a 2px disc. */
private fun PathBuilder.dot(x: Float, y: Float) {
    moveTo(x, y); lineTo(x + 0.01f, y)
}

private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcToRelative(r, r, 0f, true, true, 2 * r, 0f)
    arcToRelative(r, r, 0f, true, true, -2 * r, 0f)
    close()
}

private fun PathBuilder.roundedRect(x: Float, y: Float, w: Float, h: Float, r: Float) {
    moveTo(x + r, y)
    lineTo(x + w - r, y)
    arcTo(r, r, 0f, false, true, x + w, y + r)
    lineTo(x + w, y + h - r)
    arcTo(r, r, 0f, false, true, x + w - r, y + h)
    lineTo(x + r, y + h)
    arcTo(r, r, 0f, false, true, x, y + h - r)
    lineTo(x, y + r)
    arcTo(r, r, 0f, false, true, x + r, y)
    close()
}

/** Two arrows chasing round a rounded loop. */
private fun PathBuilder.repeatLoop() {
    moveTo(17f, 1f); lineTo(21f, 5f); lineTo(17f, 9f)
    moveTo(3f, 11f); lineTo(3f, 9f)
    arcToRelative(4f, 4f, 0f, false, true, 4f, -4f)
    lineTo(21f, 5f)
    moveTo(7f, 23f); lineTo(3f, 19f); lineTo(7f, 15f)
    moveTo(21f, 13f); lineTo(21f, 15f)
    arcToRelative(4f, 4f, 0f, false, true, -4f, 4f)
    lineTo(3f, 19f)
}

/** Feather's `star`: a five-point star on the 24 grid, round joins from the shared stroke. */
private fun PathBuilder.star() {
    moveTo(12f, 2f)
    lineTo(15.09f, 8.26f); lineTo(22f, 9.27f); lineTo(17f, 14.14f); lineTo(18.18f, 21.02f)
    lineTo(12f, 17.77f); lineTo(5.82f, 21.02f); lineTo(7f, 14.14f); lineTo(2f, 9.27f); lineTo(8.91f, 8.26f)
    close()
}

private fun PathBuilder.heart() {
    moveTo(20.84f, 4.61f)
    arcToRelative(5.5f, 5.5f, 0f, false, false, -7.78f, 0f)
    lineTo(12f, 5.67f)
    lineToRelative(-1.06f, -1.06f)
    arcToRelative(5.5f, 5.5f, 0f, false, false, -7.78f, 7.78f)
    lineToRelative(1.06f, 1.06f)
    lineTo(12f, 21.23f)
    lineToRelative(7.78f, -7.78f)
    lineToRelative(1.06f, -1.06f)
    arcToRelative(5.5f, 5.5f, 0f, false, false, 0f, -7.78f)
    close()
}
