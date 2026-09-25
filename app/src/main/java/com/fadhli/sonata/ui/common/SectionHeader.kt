package com.fadhli.sonata.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataTheme

private val SectionHeaderStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 10.5.sp,
    letterSpacing = 0.12.em,
)

/**
 * A section label: [text] in mono bold 10.5sp, uppercase, ink-soft, then a 1dp
 * rule (ink-soft at 35%) filling the rest of the row. Static: no touch target.
 * Used by the artist detail's ALBUMS / TRACKS and grouped Search's SONGS /
 * ARTISTS / ALBUMS. TalkBack reads the natural-case [text] as a heading.
 */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp)
            // clearAndSetSemantics: the visible text is uppercase, so it is hidden and the natural-case
            // description is read once, as a heading.
            .clearAndSetSemantics {
                heading()
                contentDescription = text
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = text.uppercase(), style = SectionHeaderStyle, color = color)
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(color.copy(alpha = 0.35f)),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SectionHeaderPreview() {
    SonataTheme { SectionHeader("Albums") }
}
