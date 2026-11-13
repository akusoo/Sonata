package com.fadhli.sonata.data.online

/*
 * CONTRACT STUB (i116-c): signature only, written so the tests compile. The implementer replaces the body and
 * may adjust the signature if the tests still hold. See docs/handoffs/i116-c-online-cover-actions.md.
 */

/**
 * Whether the album detail offers "change cover" and "remove online cover": the switch is on AND the album has no
 * embedded art (an album with its own art never shows them). Status does not matter: a REMOVED album still gets
 * "change cover".
 */
fun shouldShowCoverActions(switchOn: Boolean, hasEmbeddedArt: Boolean): Boolean = TODO("i116-c: not implemented yet")
