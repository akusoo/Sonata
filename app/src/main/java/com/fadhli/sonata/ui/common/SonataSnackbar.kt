package com.fadhli.sonata.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.ui.theme.SonataData
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * The identity snackbar (2026-11): an ink (inverse) surface, square, no shadow, the [message] at the left and an
 * optional [detail] at the right in the data face ("Playing next" / "Paper Cranes"). Not tappable, so there is no
 * action; at least 48dp tall.
 */
@Composable
fun SonataSnackbar(message: String, modifier: Modifier = Modifier, detail: String? = null) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.inverseSurface)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.inverseOnSurface,
            modifier = Modifier.weight(1f),
        )
        if (detail != null) {
            Text(text = detail, style = SonataData, color = colors.inverseOnSurface.copy(alpha = 0.7f))
        }
    }
}

/**
 * A [SnackbarHost] that draws [SonataSnackbar]. The host's `actionLabel`, when a caller sets one, is shown as the
 * right-hand detail text (it is not an action: nothing in the app uses snackbar actions). Margins of 16dp.
 */
@Composable
fun SonataSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data: SnackbarData ->
        SonataSnackbar(
            message = data.visuals.message,
            detail = data.visuals.actionLabel,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SonataSnackbarPreview() {
    SonataTheme { SonataSnackbar(message = "Playing next", detail = "Paper Cranes") }
}
