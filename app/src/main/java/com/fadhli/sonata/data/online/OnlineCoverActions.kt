package com.fadhli.sonata.data.online

/**
 * Whether the album detail offers "change cover" and "remove online cover" (i116-c): the switch is on AND the album
 * has no embedded art (an album with its own art never shows them). Status does not matter: a REMOVED album still
 * gets "change cover".
 */
fun shouldShowCoverActions(switchOn: Boolean, hasEmbeddedArt: Boolean): Boolean = switchOn && !hasEmbeddedArt
