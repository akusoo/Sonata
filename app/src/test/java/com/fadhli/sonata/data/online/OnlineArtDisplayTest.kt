package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.mockk
import io.mockk.verify
import org.junit.Test

/**
 * The pure decisions behind showing online art (i116-b): whether the cached image is shown (switch, row status, file),
 * the memory-cache key (so online art never shares a key with embedded art and a clear leaves no stale bitmap), and the
 * fetcher's side (no embedded art and switch on: ask the queue for this album, once).
 *
 * CONTRACT (stubs in data/online/OnlineArtDisplay.kt): shouldShowOnlineArt, onlineArtCacheKey,
 * shouldRequestOnlineArt, requestOnlineArtIfNoEmbedded. The Android fetcher itself (AlbumArtFetcher, Coil) is not
 * JVM-testable and is verified on a device.
 */
class OnlineArtDisplayTest {

    private val blueTrain = OnlineQueueAlbum(
        key = requireNotNull(onlineAlbumKey("Blue Train", "John Coltrane")),
        local = LocalAlbumForMatch(title = "Blue Train", artist = "John Coltrane", trackCount = 5),
    )
    private val kindOfBlue = OnlineQueueAlbum(
        key = requireNotNull(onlineAlbumKey("Kind of Blue", "Miles Davis")),
        local = LocalAlbumForMatch(title = "Kind of Blue", artist = "Miles Davis", trackCount = 5),
    )

    // --- shouldShowOnlineArt: switch on AND row FOUND AND file exists ---

    @Test
    fun switchOn_foundAndFileExists_showsTheOnlineArt() {
        assertThat(shouldShowOnlineArt(switchOn = true, status = OnlineArtStatus.FOUND, fileExists = true)).isTrue()
    }

    @Test
    fun switchOff_hidesTheOnlineArt_evenWhenFoundAndTheFileExists() {
        assertThat(shouldShowOnlineArt(switchOn = false, status = OnlineArtStatus.FOUND, fileExists = true)).isFalse()
    }

    @Test
    fun foundButFileMissing_showsNothing_theHalftonePlaceholderStays() {
        assertThat(shouldShowOnlineArt(switchOn = true, status = OnlineArtStatus.FOUND, fileExists = false)).isFalse()
    }

    @Test
    fun notFoundOrRemovedOrNoRow_showsNothing() {
        assertThat(shouldShowOnlineArt(switchOn = true, status = OnlineArtStatus.NOT_FOUND, fileExists = true)).isFalse()
        assertThat(shouldShowOnlineArt(switchOn = true, status = OnlineArtStatus.REMOVED, fileExists = true)).isFalse()
        assertThat(shouldShowOnlineArt(switchOn = true, status = null, fileExists = true)).isFalse()
    }

    @Test
    fun truthTable_onlyTheSwitchOnFoundFileExistsCombinationShowsArt() {
        val statuses: List<OnlineArtStatus?> = OnlineArtStatus.values().toList() + listOf(null)
        listOf(false, true).forEach { switchOn ->
            statuses.forEach { status ->
                listOf(false, true).forEach { fileExists ->
                    val expected = switchOn && status == OnlineArtStatus.FOUND && fileExists
                    assertWithMessage("switch=$switchOn status=$status file=$fileExists")
                        .that(shouldShowOnlineArt(switchOn, status, fileExists))
                        .isEqualTo(expected)
                }
            }
        }
    }

    // --- onlineArtCacheKey: the Coil memory-cache key for online art ---

    @Test
    fun switchOff_hasNoOnlineCacheKey_soNoOnlineBitmapIsReadOrWritten() {
        assertThat(onlineArtCacheKey(switchOn = false, albumKey = blueTrain.key, cacheEpoch = 0)).isNull()
    }

    @Test
    fun switchOn_sameAlbumSameEpoch_sameKey_soScrollingHitsTheMemoryCache() {
        val first = onlineArtCacheKey(switchOn = true, albumKey = blueTrain.key, cacheEpoch = 0)
        val again = onlineArtCacheKey(switchOn = true, albumKey = blueTrain.key, cacheEpoch = 0)
        assertThat(first).isNotNull()
        assertThat(again).isEqualTo(first)
    }

    @Test
    fun switchOn_differentAlbums_getDifferentKeys() {
        assertThat(onlineArtCacheKey(true, blueTrain.key, 0))
            .isNotEqualTo(onlineArtCacheKey(true, kindOfBlue.key, 0))
    }

    @Test
    fun afterClearOnlineData_theEpochChanges_soNoStaleBitmapIsShownForTheSameAlbum() {
        // "Clear online data" bumps the epoch: the bitmap cached before the clear has a different key now.
        val beforeClear = onlineArtCacheKey(switchOn = true, albumKey = blueTrain.key, cacheEpoch = 0)
        val afterClear = onlineArtCacheKey(switchOn = true, albumKey = blueTrain.key, cacheEpoch = 1)
        assertThat(afterClear).isNotEqualTo(beforeClear)
    }

    @Test
    fun onlineKey_neverLooksLikeAnEmbeddedArtKey_soTheTwoCachesCannotCollide() {
        // Embedded art is keyed by its content URI string (AlbumArtKeyer): content://media/... Online art must not be.
        val key = onlineArtCacheKey(switchOn = true, albumKey = blueTrain.key, cacheEpoch = 0)
        assertThat(key).isNotNull()
        assertThat(key!!).doesNotContain("content:")
        assertThat(key).doesNotContain("content://media")
    }

    // --- shouldRequestOnlineArt and the fetcher's side ---

    @Test
    fun switchOn_andNoEmbeddedArt_requestsTheOnlineArt() {
        assertThat(shouldRequestOnlineArt(switchOn = true, hasEmbeddedArt = false)).isTrue()
    }

    @Test
    fun embeddedArtAlwaysWins_noRequestEvenWithTheSwitchOn() {
        assertThat(shouldRequestOnlineArt(switchOn = true, hasEmbeddedArt = true)).isFalse()
    }

    @Test
    fun switchOff_noRequest() {
        assertThat(shouldRequestOnlineArt(switchOn = false, hasEmbeddedArt = false)).isFalse()
        assertThat(shouldRequestOnlineArt(switchOn = false, hasEmbeddedArt = true)).isFalse()
    }

    @Test
    fun switchOn_noEmbeddedArt_asksTheQueueForThisAlbum_exactlyOnce() {
        val queue = mockk<OnlineArtQueue>(relaxed = true)
        requestOnlineArtIfNoEmbedded(switchOn = true, hasEmbeddedArt = false, album = blueTrain, queue = queue)
        verify(exactly = 1) { queue.requestVisible(blueTrain) }
    }

    @Test
    fun embeddedArt_orSwitchOff_neverAsksTheQueue() {
        val queue = mockk<OnlineArtQueue>(relaxed = true)
        requestOnlineArtIfNoEmbedded(switchOn = true, hasEmbeddedArt = true, album = blueTrain, queue = queue)
        requestOnlineArtIfNoEmbedded(switchOn = false, hasEmbeddedArt = false, album = blueTrain, queue = queue)
        verify(exactly = 0) { queue.requestVisible(any()) }
    }
}
