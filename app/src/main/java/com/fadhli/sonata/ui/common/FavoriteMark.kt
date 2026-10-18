package com.fadhli.sonata.ui.common

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.icons.SonataIcons

/**
 * The small filled heart on a favorite track's row, left of the duration. Display only (no touch target of its
 * own, so a tap still plays the row); tinted accentStrong, never the decorative accent, because it is an icon.
 */
@Composable
fun FavoriteMark(modifier: Modifier = Modifier) {
    Icon(
        imageVector = SonataIcons.HeartFilled,
        contentDescription = stringResource(R.string.favorite_mark_content_description),
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier.size(12.dp),
    )
}
