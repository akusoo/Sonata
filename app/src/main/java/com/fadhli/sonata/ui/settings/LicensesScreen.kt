package com.fadhli.sonata.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * The Licenses screen (i15-b): one [LedgerRow] per [LicenseEntry], title = component name, secondary line = its
 * license name. Tapping a row calls [onEntryClick] (the host opens that license's text). A footer says that
 * transitive dependencies are under their own licenses. Stateless: it draws whatever [entries] it is given.
 */
@Composable
fun LicensesScreen(
    entries: List<LicenseEntry>,
    onEntryClick: (LicenseEntry) -> Unit,
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        header()
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            itemsIndexed(
                items = entries,
                key = { _, entry -> entry.name },
            ) { index, entry ->
                LedgerRow(
                    title = entry.name,
                    secondary = entry.licenseName,
                    onClick = { onEntryClick(entry) },
                    showDivider = showsDividerAfter(index, entries.size),
                )
            }
            item(key = "footer") {
                Text(
                    text = stringResource(R.string.licenses_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 16.dp),
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LicensesScreenPreview() {
    SonataTheme {
        LicensesScreen(entries = OpenSourceLicenses.entries, onEntryClick = {})
    }
}
