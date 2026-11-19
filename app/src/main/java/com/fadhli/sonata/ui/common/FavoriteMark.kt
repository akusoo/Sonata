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
 * The small filled heart that marks a favorite track in a row's trailing cluster, left of the duration.
 * Display only: no click and no touch target of its own, so a tap on it plays the row. It is tinted with
 * `primary` (accentStrong), never the decorative accent. The content description lets TalkBack read the row as a favorite.
 */
@Composable
fun FavoriteMark(modifier: Modifier = Modifier) {
    Icon(
        imageVector = SonataIcons.HeartFilled,
        contentDescription = stringResource(R.string.track_favorite_mark_content_description),
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier.size(13.dp),
    )
}
