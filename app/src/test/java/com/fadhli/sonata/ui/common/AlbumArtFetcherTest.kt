package com.fadhli.sonata.ui.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [calculateInSampleSize], the pure downsampling-factor math behind
 * [AlbumArtFetcher]'s `MediaMetadataRetriever` fallback. The rest of that
 * fallback chain touches `ContentResolver`/`MediaMetadataRetriever` directly
 * and isn't unit-testable without Robolectric (not in this project's test
 * stack, see `docs/CONVENTIONS.md`) — verified on-device instead. This
 * function has no such dependency, so it gets a real test.
 */
class AlbumArtFetcherTest {

    @Test
    fun `image already at or below requested size needs no downsampling`() {
        assertThat(calculateInSampleSize(rawWidth = 100, rawHeight = 100, reqWidth = 200, reqHeight = 200))
            .isEqualTo(1)
    }

    @Test
    fun `image larger than requested size is downsampled by a power of two`() {
        // 2000x2000 raw, 500x500 requested: halving twice (500x500) still
        // clears the requirement, halving a third time (250x250) would not.
        assertThat(calculateInSampleSize(rawWidth = 2000, rawHeight = 2000, reqWidth = 500, reqHeight = 500))
            .isEqualTo(4)
    }

    @Test
    fun `sample size is limited by whichever dimension has the least room to shrink`() {
        // Height alone would allow shrinking by 8x, but width is already at
        // the requested size — shrinking at all would push width below what
        // was asked for, so the conjoined check keeps this at 1x.
        assertThat(calculateInSampleSize(rawWidth = 100, rawHeight = 4000, reqWidth = 100, reqHeight = 500))
            .isEqualTo(1)
    }

    @Test
    fun `zero requested width falls back to no downsampling instead of looping forever`() {
        assertThat(calculateInSampleSize(rawWidth = 2000, rawHeight = 2000, reqWidth = 0, reqHeight = 500))
            .isEqualTo(1)
    }

    @Test
    fun `negative requested height falls back to no downsampling instead of looping forever`() {
        assertThat(calculateInSampleSize(rawWidth = 2000, rawHeight = 2000, reqWidth = 500, reqHeight = -1))
            .isEqualTo(1)
    }
}
