package com.fadhli.sonata.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * The app's loading state: [EqualizerBars] centered in its container, in
 * place of a stock spinner. The caller sizes the container through
 * [modifier] (`fillMaxSize()` for a screen, `fillMaxWidth().padding(...)`
 * for a sheet); the bars sit in its center.
 *
 * Always drawn as "playing", never paused: paused bars rest flat and low,
 * which reads as an empty widget. With system animations off, [EqualizerBars]
 * holds the bars static at 60% height instead of animating, so the
 * indicator is still visible (just not moving).
 *
 * The bars themselves are hidden from accessibility; this node carries the
 * "Loading" description instead.
 */
@Composable
fun LoadingIndicator(modifier: Modifier = Modifier) {
    val description = stringResource(R.string.loading_description)
    Box(
        modifier = modifier.semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        EqualizerBars(isPlaying = true, height = 32.dp)
    }
}

@Preview(showBackground = true)
@Composable
private fun LoadingIndicatorPreview() {
    SonataTheme {
        LoadingIndicator(modifier = Modifier.fillMaxSize())
    }
}
