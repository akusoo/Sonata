package com.fadhli.sonata.ui.collection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.theme.SonataTheme
import com.fadhli.sonata.ui.theme.SonataData

/**
 * The "auto" section of the Lists screen (i53-a): a [SectionHeader], then one [LedgerRow] per [AutoCollection] with
 * its current track count on the right. A tap opens the collection's page. A row has no `⋯` (a collection has no
 * track actions here), but its target is the full 48dp-or-taller row.
 *
 * [counts] holds only the collections whose count has loaded; a row without one shows its name alone.
 */
@Composable
fun AutoCollectionRows(
    counts: Map<AutoCollection, Int>,
    onCollectionClick: (AutoCollection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val kinds = AutoCollection.entries
    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(stringResource(R.string.auto_section_title))
        kinds.forEachIndexed { index, kind ->
            AutoCollectionRow(
                kind = kind,
                count = counts[kind],
                showDivider = showsDividerAfter(index, kinds.size),
                onClick = { onCollectionClick(kind) },
            )
        }
    }
}

/**
 * One collection row. The trailing column is the same one a track row uses for its duration: the count sits where
 * the duration sits, and a 48dp slot stands in for the `⋯` button a track row has, so the two line up.
 */
@Composable
private fun AutoCollectionRow(
    kind: AutoCollection,
    count: Int?,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val name = stringResource(kind.titleRes)
    val description = if (count == null) {
        name
    } else {
        stringResource(
            R.string.auto_collection_row_description,
            name,
            pluralStringResource(R.plurals.detail_track_count, count, count),
        )
    }
    LedgerRow(
        title = name,
        onClick = onClick,
        showDivider = showDivider,
        description = description,
        trailing = {
            // Nudged 12dp right, as LedgerTrackRow does, so the column sits on the same x as the track rows' duration.
            Row(
                modifier = Modifier.offset(x = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (count != null) {
                    Text(
                        text = count.toString(),
                        style = SonataData,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.size(48.dp))
            }
        },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun AutoCollectionRowsPreview() {
    SonataTheme {
        AutoCollectionRows(
            counts = mapOf(
                AutoCollection.RECENTLY_ADDED to 100,
                AutoCollection.NEVER_PLAYED to 37,
                AutoCollection.MOST_PLAYED to 12,
            ),
            onCollectionClick = {},
        )
    }
}
