package com.fadhli.sonata.ui.common

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Horizontal padding of screen headers and list content (Library, Lists,
 * Search, Queue, Playlist detail). One constant so the 22dp trial (Concept C
 * boards use 22; the code used 16) can be flipped back in a single edit.
 * Now Playing (24dp) and the dialogs keep their own padding.
 */
val SCREEN_SIDE_PADDING: Dp = 22.dp
