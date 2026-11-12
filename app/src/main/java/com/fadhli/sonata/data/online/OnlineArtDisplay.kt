package com.fadhli.sonata.data.online

/*
 * CONTRACT STUBS (i116-b): signatures only, so the tests in OnlineArtDisplayTest compile and fail for the right reason
 * (NotImplementedError). The implementer replaces the bodies and may adjust the signatures as long as the tests hold.
 */

/**
 * Whether the online cached image may be shown for an album whose embedded art is missing: the switch is on AND the
 * `online_album_art` row is FOUND AND the cached file exists.
 */
fun shouldShowOnlineArt(switchOn: Boolean, status: OnlineArtStatus?, fileExists: Boolean): Boolean = TODO("i116-b")

/**
 * The Coil memory-cache key for an album's online art, or null while the switch is off (then no online request is
 * made and no online bitmap is read from or written to the memory cache). [cacheEpoch] changes on every "clear online
 * data" so a bitmap cached before a clear is never shown again. Never starts with `content:` (the key embedded art
 * uses, see AlbumArtKeyer in ui/common/AlbumArtFetcher.kt).
 */
fun onlineArtCacheKey(switchOn: Boolean, albumKey: String, cacheEpoch: Int): String? = TODO("i116-b")

/** Whether an album tile should ask the queue for its online art: the switch is on and there is no embedded art. */
fun shouldRequestOnlineArt(switchOn: Boolean, hasEmbeddedArt: Boolean): Boolean = TODO("i116-b")

/**
 * The fetcher's side: when [shouldRequestOnlineArt] says so, asks [queue] to look [album] up first
 * (`requestVisible`, once). Does nothing otherwise.
 */
fun requestOnlineArtIfNoEmbedded(
    switchOn: Boolean,
    hasEmbeddedArt: Boolean,
    album: OnlineQueueAlbum,
    queue: OnlineArtQueue,
): Unit = TODO("i116-b")
