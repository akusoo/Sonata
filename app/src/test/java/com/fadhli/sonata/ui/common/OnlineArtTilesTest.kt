package com.fadhli.sonata.ui.common

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import com.fadhli.sonata.data.online.LocalAlbumForMatch
import com.fadhli.sonata.data.online.OnlineQueueAlbum
import com.fadhli.sonata.data.online.onlineAlbumKey
import com.fadhli.sonata.data.online.onlineArtCacheKey
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [OnlineArtTiles.modelFor] (i116-b): what an album tile's art request looks like with the switch off, for a FOUND
 * album, after a clear, and for an album that is known but has no FOUND row. The tile reads a snapshot built by a
 * background collector, so every change to the flows is followed by [runCurrent] before the tile is asked. The collector is a `backgroundScope` coroutine: `runCurrent` runs it, `advanceUntilIdle` does not.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineArtTilesTest {

    private val blueTrain = OnlineQueueAlbum(
        key = requireNotNull(onlineAlbumKey("Blue Train", "John Coltrane")),
        local = LocalAlbumForMatch(title = "Blue Train", artist = "John Coltrane", trackCount = 5),
    )
    private val trackUri: Uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, 42L)
    private val unindexedUri: Uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, 99L)
    private val image = File("online-art/blue-train.jpg")

    private val switch = MutableStateFlow(true)
    private val index = MutableStateFlow(mapOf(42L to blueTrain))
    private val found = MutableStateFlow<Map<String, File>>(emptyMap())
    private val epoch = MutableStateFlow(0)
    private var providerCalls = 0

    private fun tiles(scope: CoroutineScope) = OnlineArtTiles(
        scope = scope,
        switchOn = switch,
        albumIndex = { providerCalls++; index },
        found = { providerCalls++; found },
        epoch = { providerCalls++; epoch },
    )

    private fun keyAt(cacheEpoch: Int): String? = onlineArtCacheKey(switchOn = true, albumKey = blueTrain.key, cacheEpoch = cacheEpoch)

    @Test
    fun switchOff_everyTileGetsAPlainModel_evenForAFoundAlbum_andNoProviderIsCalled() = runTest {
        switch.value = false
        found.value = mapOf(blueTrain.key to image)
        val tiles = tiles(backgroundScope)
        runCurrent()

        assertThat(tiles.modelFor(trackUri)).isEqualTo(AlbumArtModel(trackUri))
        assertThat(providerCalls).isEqualTo(0)
    }

    @Test
    fun switchingOffAfterFound_putsEveryTileBackToAPlainModel() = runTest {
        found.value = mapOf(blueTrain.key to image)
        val tiles = tiles(backgroundScope)
        runCurrent()
        assertThat(tiles.modelFor(trackUri).online).isNotNull()

        switch.value = false
        runCurrent()

        assertThat(tiles.modelFor(trackUri)).isEqualTo(AlbumArtModel(trackUri))
    }

    @Test
    fun switchOn_foundAlbum_getsAnOnlineTargetWithItsFileAndThisEpochsCacheKey() = runTest {
        found.value = mapOf(blueTrain.key to image)
        val tiles = tiles(backgroundScope)
        runCurrent()

        assertThat(tiles.modelFor(trackUri)).isEqualTo(
            AlbumArtModel(trackUri, OnlineArtTarget(blueTrain, image, keyAt(0))),
        )
        assertThat(keyAt(0)).isNotNull()
    }

    @Test
    fun switchOn_foundAlbum_theCacheKeyChangesWithEveryEpoch_soABitmapFromBeforeAClearIsNotReused() = runTest {
        found.value = mapOf(blueTrain.key to image)
        val tiles = tiles(backgroundScope)
        runCurrent()
        val beforeClear = tiles.modelFor(trackUri).online?.cacheKey

        epoch.value = 1
        runCurrent()
        val afterClear = tiles.modelFor(trackUri).online?.cacheKey

        assertThat(beforeClear).isEqualTo(keyAt(0))
        assertThat(afterClear).isEqualTo(keyAt(1))
        assertThat(afterClear).isNotEqualTo(beforeClear)
    }

    @Test
    fun afterAClear_theAlbumHasNoOnlineFileAndNoCacheKey_soTheCachedImageIsNoLongerShown() = runTest {
        found.value = mapOf(blueTrain.key to image)
        val tiles = tiles(backgroundScope)
        runCurrent()

        // Same order as OnlineArtRepository.clearOnlineData: the rows go first, then the epoch is bumped.
        found.value = emptyMap()
        epoch.value = 1
        runCurrent()

        // The album is still known, so the tile keeps its queue target (the queue may look it up again) but carries no
        // file and no memory-cache key: nothing online is shown or cached.
        val model = tiles.modelFor(trackUri)
        assertThat(model).isEqualTo(AlbumArtModel(trackUri, OnlineArtTarget(blueTrain, null, null)))
        assertThat(model.online?.file).isNull()
        assertThat(model.online?.cacheKey).isNull()
    }

    @Test
    fun switchOn_albumWithNoFoundRow_getsAQueueTargetWithoutFileOrKey() = runTest {
        val tiles = tiles(backgroundScope)
        runCurrent()

        assertThat(tiles.modelFor(trackUri)).isEqualTo(AlbumArtModel(trackUri, OnlineArtTarget(blueTrain, null, null)))
    }

    @Test
    fun switchOn_trackWhoseAlbumHasNoUsableKey_getsAPlainModel() = runTest {
        found.value = mapOf(blueTrain.key to image)
        val tiles = tiles(backgroundScope)
        runCurrent()

        assertThat(tiles.modelFor(unindexedUri)).isEqualTo(AlbumArtModel(unindexedUri))
    }
}
