package com.fadhli.sonata.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataTheme

private val CaptionStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 10.5.sp,
    textAlign = TextAlign.Center,
)

/**
 * The app's loading state: [EqualizerBars] centered in its container, in
 * place of a stock spinner, with an optional [caption] 14dp below them. The
 * caller sizes the container through [modifier] (`fillMaxSize()` for a
 * screen, `fillMaxWidth().padding(...)` for a sheet); the bars sit in its
 * center.
 *
 * Always drawn as "playing", never paused: paused bars rest flat and low,
 * which reads as an empty widget. With system animations off, [EqualizerBars]
 * holds the bars static at 60% height instead of animating, so the
 * indicator is still visible (just not moving).
 *
 * The bars and the caption text are hidden from accessibility; this node
 * carries one description instead: the [caption] when there is one,
 * otherwise "Loading".
 */
@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier,
    caption: String? = null,
) {
    val description = caption ?: stringResource(R.string.loading_description)
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EqualizerBars(isPlaying = true, height = 32.dp)
        if (caption != null) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = caption,
                style = CaptionStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LoadingIndicatorPreview() {
    SonataTheme {
        LoadingIndicator(modifier = Modifier.fillMaxSize())
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LoadingIndicatorCaptionPreview() {
    SonataTheme {
        LoadingIndicator(modifier = Modifier.fillMaxSize(), caption = "scanning your library…")
    }
}
