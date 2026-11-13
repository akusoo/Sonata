package com.fadhli.sonata.data.online

/*
 * The pure decisions behind showing online art (i116-b). The Android side (ui/common/AlbumArtFetcher.kt,
 * ui/common/OnlineArtTiles.kt) only wires these to Coil; see docs/ARCHITECTURE.md, "Online sources".
 */

/**
 * Whether the online cached image may be shown for an album whose embedded art is missing: the switch is on AND the
 * `online_album_art` row is FOUND AND the cached file exists.
 */
fun shouldShowOnlineArt(switchOn: Boolean, status: OnlineArtStatus?, fileExists: Boolean): Boolean =
    switchOn && status == OnlineArtStatus.FOUND && fileExists

/**
 * The Coil memory-cache key for an album's online art, or null while the switch is off (then no online request is
 * made and no online bitmap is read from or written to the memory cache). [cacheEpoch] changes on every "clear online
 * data" so a bitmap cached before a clear is never shown again. Never starts with `content:` (the key embedded art
 * uses, see AlbumArtKeyer in ui/common/AlbumArtFetcher.kt).
 */
fun onlineArtCacheKey(switchOn: Boolean, albumKey: String, cacheEpoch: Int): String? =
    if (switchOn) "online-art/$cacheEpoch/$albumKey" else null

/** Whether an album tile should ask the queue for its online art: the switch is on and there is no embedded art. */
fun shouldRequestOnlineArt(switchOn: Boolean, hasEmbeddedArt: Boolean): Boolean = switchOn && !hasEmbeddedArt

/**
 * The fetcher's side: when [shouldRequestOnlineArt] says so, asks [queue] to look [album] up first
 * (`requestVisible`, once). Does nothing otherwise.
 */
fun requestOnlineArtIfNoEmbedded(
    switchOn: Boolean,
    hasEmbeddedArt: Boolean,
    album: OnlineQueueAlbum,
    queue: OnlineArtQueue,
) {
    if (shouldRequestOnlineArt(switchOn, hasEmbeddedArt)) queue.requestVisible(album)
}
