package com.fadhli.sonata.data.db

/**
 * Pure position-assignment math for [PlaylistTrackEntity.position], pulled
 * out of [PlaylistDao]'s default methods so this logic has JVM unit test
 * coverage without Robolectric or a real Room database — see
 * `docs/ROADMAP.md`'s Phase 2 Room entry for the test-strategy rationale
 * (option 3: thin DAO, pure functions for the real logic, manual/real-device
 * verification for the actual Room round-trip).
 */

/**
 * The position a newly-appended track should get: one past the current
 * highest position in the playlist, or `0` for an empty playlist.
 *
 * Doesn't assume [existingPositions] is contiguous or sorted — taking the
 * max rather than `size` is deliberate so a gap (e.g. left behind by a bug
 * or a future partial-delete feature) can't cause a duplicate position.
 */
internal fun nextAppendPosition(existingPositions: List<Int>): Int =
    (existingPositions.maxOrNull() ?: -1) + 1

/**
 * Moves the item at [fromIndex] to [toIndex], shifting everything between
 * the two indices over by one — the standard "drag this row to here"
 * reorder semantics a `LazyColumn` drag-and-drop gesture reports.
 *
 * Returns [items] unchanged (not a copy) when the indices are equal, or
 * when either index is out of bounds, rather than throwing — a stray
 * out-of-range index from a UI drag gesture should be a no-op, not a crash.
 */
internal fun <T> reordered(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex == toIndex) return items
    if (fromIndex !in items.indices || toIndex !in items.indices) return items
    val mutable = items.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    return mutable
}
