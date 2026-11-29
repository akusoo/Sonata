package com.fadhli.sonata.ui.common

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * The destructive action of a dialog (identity 2026-11): a square 2dp accent-strong outline, accent-strong label,
 * no fill, 48dp tall. Never a filled destructive button. [enabled] false mutes it and ignores taps.
 * The accent-strong tone (`primary`) is used, never the decorative shock pink, because the label is text.
 */
@Composable
fun DestructiveButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val tone = if (enabled) colors.primary else colors.onSurfaceVariant
    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .border(2.dp, tone)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = tone)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun DestructiveButtonPreview() {
    SonataTheme { DestructiveButton(text = "Delete playlist", onClick = {}) }
}
