package com.fadhli.sonata.ui.common

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.ui.theme.SonataData
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * A section label (PLibrary, PLists, PSettings boards): [text] in the label face (labelSmall, JetBrains Mono Bold
 * 13sp), sentence case, ink-soft. An optional [trailing] value (a date, a count) sits at the right in the data face
 * ([SonataData]). Static: no touch target. Used by the strips, the artist detail's Albums / Tracks and grouped
 * Search's Songs / Artists / Albums. TalkBack reads only the natural-case [text] as a heading.
 */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp)
            // The visible texts are hidden, and the natural-case label is read once, as a heading.
            .clearAndSetSemantics {
                heading()
                contentDescription = text
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = color)
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            Text(text = trailing, style = SonataData, color = color)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SectionHeaderPreview() {
    SonataTheme {
        SectionHeader("On this day", trailing = "16 Nov")
    }
}
