package com.fadhli.sonata.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.theme.ArchivoBlack
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataTheme

private val ICON_SIZE = 40.dp
private val BODY_MAX_WIDTH = 280.dp

private val HeadlineStyle = TextStyle(
    fontFamily = ArchivoBlack,
    fontWeight = FontWeight.Black,
    fontSize = 22.sp,
    lineHeight = 24.sp,
    textAlign = TextAlign.Center,
)

private val BodyStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 12.5.sp,
    lineHeight = 19.sp,
    textAlign = TextAlign.Center,
)

/**
 * The Concept C "Empty Block": what a screen shows when it has nothing to
 * show (empty, permission, no results). Centered in the space it is given:
 * a 40dp icon, headline, body and an optional action.
 *
 * - [icon] is tinted with the theme's `primary` (accentStrong, the
 *   contrast-safe accent; the pure #FF2F6B accent is never used for icons)
 *   and hidden from TalkBack.
 * - [title] is natural case ("No tracks found"); it is drawn uppercase in
 *   Archivo Black and TalkBack reads it as a heading in the natural case.
 * - [body] is not line-capped, so no information is hidden; it is only
 *   width-capped to keep the lines short.
 * - Pass [actionLabel] and [onAction] together for a state with an in-app
 *   fix (lowercase label, drawn as an underlined [UnderlineButton]); leave
 *   both null when there is nothing to do about it.
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    /** False greys the action out (e.g. while a rescan is running) without removing it, so the layout holds. */
    actionEnabled: Boolean = true,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = SCREEN_SIDE_PADDING),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(ICON_SIZE),
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = title.uppercase(),
            style = HeadlineStyle,
            color = MaterialTheme.colorScheme.onBackground,
            // TalkBack reads the natural-case string, not an all-caps one.
            modifier = Modifier.semantics {
                heading()
                contentDescription = title
            },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = BodyStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(max = BODY_MAX_WIDTH),
        )
        if (actionLabel != null && onAction != null) {
            // 18dp to the label: the button's 48dp target already adds ~12dp above its text.
            Spacer(Modifier.height(6.dp))
            UnderlineButton(
                text = actionLabel,
                onClick = onAction,
                style = UnderlineButtonStyle.Neutral,
                enabled = actionEnabled,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF, heightDp = 480)
@Composable
private fun EmptyStateWithActionPreview() {
    SonataTheme {
        EmptyState(
            icon = SonataIcons.FolderOff,
            title = "Library access needed",
            body = "Sonata reads your device's music library to build your collection. Grant access to continue.",
            actionLabel = "grant access",
            onAction = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF, heightDp = 480)
@Composable
private fun EmptyStateWithoutActionPreview() {
    SonataTheme {
        EmptyState(
            icon = SonataIcons.FolderOff,
            title = "No tracks found",
            body = "We looked, but your library came up empty. Add some audio files to your device and they will show up here.",
        )
    }
}
