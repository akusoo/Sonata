package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * [shouldQueryOnlineAlbum] and [ONLINE_NOT_FOUND_RETRY_AGE_MS] (i116-a, decision 8): NOT_FOUND is retried after
 * 90 days, FOUND and REMOVED are never queried again automatically, and an album with no row is queried.
 */
class OnlineArtRetryTest {

    private val day = 24L * 60 * 60 * 1000
    private val fetchedAt = 1_000_000_000L

    @Test
    fun `the NOT_FOUND retry age is exactly 90 days`() {
        assertThat(ONLINE_NOT_FOUND_RETRY_AGE_MS).isEqualTo(90 * day)
    }

    @Test
    fun `an album with no row yet is queried`() {
        assertThat(shouldQueryOnlineAlbum(status = null, fetchedAt = null, now = fetchedAt)).isTrue()
    }

    @Test
    fun `a NOT_FOUND album fetched just now is not queried again`() {
        assertThat(shouldQueryOnlineAlbum(OnlineArtStatus.NOT_FOUND, fetchedAt, now = fetchedAt)).isFalse()
    }

    @Test
    fun `a NOT_FOUND album is not queried one millisecond before 90 days have passed`() {
        assertThat(shouldQueryOnlineAlbum(OnlineArtStatus.NOT_FOUND, fetchedAt, now = fetchedAt + 90 * day - 1))
            .isFalse()
    }

    @Test
    fun `a NOT_FOUND album is queried again at exactly 90 days`() {
        assertThat(shouldQueryOnlineAlbum(OnlineArtStatus.NOT_FOUND, fetchedAt, now = fetchedAt + 90 * day)).isTrue()
    }

    @Test
    fun `a NOT_FOUND album long past 90 days is queried again`() {
        assertThat(shouldQueryOnlineAlbum(OnlineArtStatus.NOT_FOUND, fetchedAt, now = fetchedAt + 400 * day)).isTrue()
    }

    @Test
    fun `a FOUND album is never queried again automatically, however old`() {
        assertThat(shouldQueryOnlineAlbum(OnlineArtStatus.FOUND, fetchedAt, now = fetchedAt + 400 * day)).isFalse()
    }

    @Test
    fun `a REMOVED album is never queried again automatically, however old`() {
        assertThat(shouldQueryOnlineAlbum(OnlineArtStatus.REMOVED, fetchedAt, now = fetchedAt + 400 * day)).isFalse()
    }
}
