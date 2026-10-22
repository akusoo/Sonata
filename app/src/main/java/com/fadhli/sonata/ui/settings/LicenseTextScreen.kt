package com.fadhli.sonata.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * One license's full text (i15-b), as a sub-screen under the Licenses list. [licenseName] is the section label,
 * [name] the component under it. The text is plain mono, verbatim from the bundled raw file, in a single
 * vertical scroll (no WebView). While [state] is Loading nothing is drawn below the labels.
 */
@Composable
fun LicenseTextScreen(
    name: String,
    licenseName: String,
    state: LicenseTextUiState,
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        header()
        SectionHeader(text = licenseName)
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 16.dp),
        ) {
            when (state) {
                LicenseTextUiState.Loading -> Unit
                LicenseTextUiState.Missing -> Text(
                    text = stringResource(R.string.licenses_text_missing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                is LicenseTextUiState.Loaded -> Text(
                    text = state.text,
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LicenseTextScreenPreview() {
    SonataTheme {
        LicenseTextScreen(
            name = "Coil",
            licenseName = "Apache License 2.0",
            state = LicenseTextUiState.Loaded("Apache License\nVersion 2.0, January 2004"),
        )
    }
}
