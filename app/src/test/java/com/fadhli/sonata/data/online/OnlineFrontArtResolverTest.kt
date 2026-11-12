package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The production step between a search and a match (i116-a): a search has no front-art flag, so the flag is looked up
 * per candidate in rank order through a fake lookup. Recorded searches; no network.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineFrontArtResolverTest {

    private val abbeyRoad = LocalAlbumForMatch("Abbey Road", "The Beatles", trackCount = 17)
    private val thriller = LocalAlbumForMatch("Thriller", "Michael Jackson", trackCount = 9)

    private val abbey1969 = "d6010be3-98f8-422c-a6c9-787e2e491e58"
    private val abbey1976 = "c15a59e7-194c-437d-b8b0-c2eaebd806c2"
    private val abbey1982 = "d22a8ade-c223-4550-9775-265e0788a4b2"
    private val abbey1987 = "630bce3e-cb1d-4e0c-bfd4-ba164cd2847a"

    private class Lookup(private val front: Map<String, Boolean?>, private val default: Boolean? = false) {
        val asked = mutableListOf<String>()
        suspend fun lookup(id: String): Boolean? {
            asked += id
            return if (id in front) front[id] else default
        }
    }

    private fun found(r: FrontArtResolution): OnlineAlbumMatch.Found {
        assertThat(r).isInstanceOf(FrontArtResolution.Resolved::class.java)
        val match = (r as FrontArtResolution.Resolved).match
        assertThat(match).isInstanceOf(OnlineAlbumMatch.Found::class.java)
        return match as OnlineAlbumMatch.Found
    }

    @Test
    fun `the best ranked candidate with front art wins and only one lookup is made when it has art`() = runTest {
        val lookup = Lookup(mapOf(abbey1969 to true), default = true)

        val match = found(resolveFrontArt(abbeyRoad, OnlineFixtures.abbeyRoadSearch(), lookup::lookup))

        assertThat(match.releaseId).isEqualTo(abbey1969)
        assertThat(lookup.asked.first()).isEqualTo(abbey1969)
    }

    @Test
    fun `a top candidate without front art is skipped for the next one in rank order`() = runTest {
        val lookup = Lookup(mapOf(abbey1969 to false, abbey1976 to true))

        val match = found(resolveFrontArt(abbeyRoad, OnlineFixtures.abbeyRoadSearch(), lookup::lookup))

        assertThat(match.releaseId).isEqualTo(abbey1976)
        assertThat(match.candidateIds).containsExactly(abbey1976)
    }

    @Test
    fun `at most three lookups are made per album, then not found`() = runTest {
        val lookup = Lookup(emptyMap(), default = false)

        val result = resolveFrontArt(abbeyRoad, OnlineFixtures.abbeyRoadSearch(), lookup::lookup)

        assertThat(result).isEqualTo(FrontArtResolution.Resolved(OnlineAlbumMatch.NotFound))
        assertThat(lookup.asked).containsExactly(abbey1969, abbey1976, abbey1982).inOrder()
    }

    @Test
    fun `a front-art release beyond the third lookup is not reached`() = runTest {
        val lookup = Lookup(mapOf(abbey1987 to true), default = false)

        val result = resolveFrontArt(abbeyRoad, OnlineFixtures.abbeyRoadSearch(), lookup::lookup)

        assertThat(result).isEqualTo(FrontArtResolution.Resolved(OnlineAlbumMatch.NotFound))
        assertThat(lookup.asked).doesNotContain(abbey1987)
    }

    @Test
    fun `a failed lookup is a temporary failure, not a not-found`() = runTest {
        val lookup = Lookup(mapOf(abbey1969 to null))

        val result = resolveFrontArt(abbeyRoad, OnlineFixtures.abbeyRoadSearch(), lookup::lookup)

        assertThat(result).isEqualTo(FrontArtResolution.Failed)
    }

    @Test
    fun `no candidate at all makes no lookup and is not found`() = runTest {
        val lookup = Lookup(emptyMap(), default = true)

        val result = resolveFrontArt(abbeyRoad, OnlineFixtures.emptySearch(), lookup::lookup)

        assertThat(result).isEqualTo(FrontArtResolution.Resolved(OnlineAlbumMatch.NotFound))
        assertThat(lookup.asked).isEmpty()
    }

    @Test
    fun `a wrong artist makes no lookup`() = runTest {
        val lookup = Lookup(emptyMap(), default = true)

        resolveFrontArt(thriller.copy(artist = "Janet Jackson"), OnlineFixtures.thrillerSearch(), lookup::lookup)

        assertThat(lookup.asked).isEmpty()
    }

    @Test
    fun `two same-rank releases from different release groups with front art are ambiguous`() = runTest {
        val sticker = "ba72c286-9eb2-4d24-949e-39a50419383a"
        val releases = OnlineFixtures.thrillerSearch().map {
            if (it.id == sticker) it.copy(releaseGroupId = "00000000-0000-4000-8000-000000000001") else it
        }
        val lookup = Lookup(emptyMap(), default = true)

        val result = resolveFrontArt(thriller, releases, lookup::lookup)

        assertThat(result).isEqualTo(FrontArtResolution.Resolved(OnlineAlbumMatch.NotFound))
    }

    @Test
    fun `lookups continue inside the winner's tier so a tied rival from another group is seen`() = runTest {
        // Repress and sticker tie (1982, 9 tracks). The first has no art; the second wins, and is alone in the tier.
        val repress = "fc7cc7d9-7173-4db7-8d46-2b20a8953429"
        val sticker = "ba72c286-9eb2-4d24-949e-39a50419383a"
        val lookup = Lookup(mapOf(repress to false, sticker to true), default = false)

        val match = found(resolveFrontArt(thriller, OnlineFixtures.thrillerSearch(), lookup::lookup))

        assertThat(match.releaseId).isEqualTo(sticker)
        // The next rank (1982-11) is a different tier, so lookups stop there.
        assertThat(lookup.asked).containsExactly(repress, sticker).inOrder()
    }
}
