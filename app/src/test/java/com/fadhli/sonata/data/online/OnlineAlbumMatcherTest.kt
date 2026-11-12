package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [OnlineAlbumMatcher] (i116-a, decision 6), on the recorded MusicBrainz responses (see [OnlineFixtures]).
 *
 * Abbey Road search (all score 100, one release group 9162580e):
 *  - 17 tracks, front art, not the 2019 remaster: 1969, 1976, 1982, 1987, 1992, 2012 (six).
 *  - 18 tracks (2019 remaster, front art): one; a 17-track local album still matches it.
 *  - e50d234a (1992), e3e99a28 (2004) and d4fba576 (no date) have no front art and are never candidates.
 *
 * Thriller search (9-track album, one release group f32fab67):
 *  - 1982 repress and 1982 sticker edition (same date, same release group, so the same rank but not ambiguous).
 *  - the 1-track single is never a candidate for a 9-track album; b9328760 has no front art.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineAlbumMatcherTest {

    private val abbeyRoad = LocalAlbumForMatch(title = "Abbey Road", artist = "The Beatles", trackCount = 17)
    private val thriller = LocalAlbumForMatch(title = "Thriller", artist = "Michael Jackson", trackCount = 9)

    private val abbey1969 = "d6010be3-98f8-422c-a6c9-787e2e491e58"
    private val abbey1976 = "c15a59e7-194c-437d-b8b0-c2eaebd806c2"
    private val abbey1982 = "d22a8ade-c223-4550-9775-265e0788a4b2"
    private val abbey1987 = "630bce3e-cb1d-4e0c-bfd4-ba164cd2847a"
    private val abbey1992 = "982b992e-c783-43e3-a999-dae2123bd862"
    private val abbey2012 = "3c2cfb3b-063e-4742-bb88-6699ef674589"
    private val abbey2019Remaster = "cf754b8b-fc50-47b5-b460-a94c61b2fef3"
    private val abbey1992NoFront = "e50d234a-3737-4f57-a363-0ce3b083d80f"
    private val abbeyUndatedNoFront = "d4fba576-d0bb-4390-a267-7f39efbb2429"

    private val thriller1982Repress = "fc7cc7d9-7173-4db7-8d46-2b20a8953429"
    private val thriller1982Sticker = "ba72c286-9eb2-4d24-949e-39a50419383a"
    private val thriller1982Nov = "56e11eb9-a1a2-46e1-8919-dea0dadd21f9"
    private val thriller1982Nov30 = "39898f04-c6a6-45c7-a785-31b4143dd7e1"
    private val thriller1991 = "e9fd5395-94a3-4c0c-8c7e-edb8e131cdfa"
    private val thriller2014 = "bc1c76d5-1d82-49df-a6c3-139c44fae9d1"
    private val thriller2001Special = "de9eb6be-f876-4acb-a3c2-d7042397c449"
    private val thriller2008 = "f7dbf356-f83a-4643-942c-8c1682d31fa6"
    private val thrillerSingle = "a4ed857b-bc79-40a9-aa4f-bf55648770b3"

    private val thrillerReleaseGroup = "f32fab67-77dd-3937-addc-9062e28e4c37"
    private val abbeyReleaseGroup = "9162580e-5df4-32de-80cc-f45a8d8a9b1d"

    /** The seven Abbey Road candidates for 17 tracks, best first: exact count, then score (all 100), then date. */
    private val abbeyRoadCandidates = listOf(
        abbey1969, abbey1976, abbey1982, abbey1987, abbey1992, abbey2012,
        abbey2019Remaster,
    )

    private fun abbeyRoadReleases() = OnlineFixtures.withRecordedFrontArt(OnlineFixtures.abbeyRoadSearch())

    private fun thrillerReleases() = OnlineFixtures.withRecordedFrontArt(OnlineFixtures.thrillerSearch())

    private fun found(match: OnlineAlbumMatch): OnlineAlbumMatch.Found {
        assertThat(match).isInstanceOf(OnlineAlbumMatch.Found::class.java)
        return match as OnlineAlbumMatch.Found
    }

    private fun ids(releases: List<MusicBrainzRelease>) = releases.map { it.id }

    // --- Exact match, ordering and the best candidate ---

    @Test
    fun `an exact match on the recorded search finds the earliest-dated 17-track release with front art`() {
        val match = OnlineAlbumMatcher.match(abbeyRoad, abbeyRoadReleases())

        assertThat(match).isEqualTo(
            OnlineAlbumMatch.Found(
                releaseId = abbey1969,
                releaseGroupId = abbeyReleaseGroup,
                candidateIds = abbeyRoadCandidates,
            ),
        )
    }

    @Test
    fun `candidates are the filtered, ordered list, uncapped`() {
        assertThat(ids(OnlineAlbumMatcher.candidates(abbeyRoad, abbeyRoadReleases())))
            .containsExactlyElementsIn(abbeyRoadCandidates).inOrder()
    }

    @Test
    fun `the artist and title match ignores case and punctuation`() {
        val local = abbeyRoad.copy(title = "ABBEY ROAD!", artist = "the beatles.")

        assertThat(ids(OnlineAlbumMatcher.candidates(local, abbeyRoadReleases())))
            .containsExactlyElementsIn(abbeyRoadCandidates).inOrder()
    }

    @Test
    fun `a candidate with the local artist as a second credit matches`() {
        val releases = abbeyRoadReleases().map { if (it.id == abbey1969) it.copy(artistNames = listOf("Various", "The Beatles")) else it }

        assertThat(found(OnlineAlbumMatcher.match(abbeyRoad, releases)).releaseId).isEqualTo(abbey1969)
    }

    @Test
    fun `exact track count outranks a higher score`() {
        // The 2019 remaster has 18 tracks at score 100. This 17-track 1992 copy has score 90 and must still rank first.
        val releases = listOf(
            abbeyRoadReleases().single { it.id == abbey2019Remaster },
            abbeyRoadReleases().single { it.id == abbey1992 }.copy(score = 90),
        )

        val match = found(OnlineAlbumMatcher.match(abbeyRoad, releases))

        assertThat(match.candidateIds).containsExactly(abbey1992, abbey2019Remaster).inOrder()
        assertThat(match.releaseId).isEqualTo(abbey1992)
    }

    @Test
    fun `a higher score outranks an earlier date at the same track count`() {
        // 1992 (score 100) is later than this copy of 1969 (score 95), so score must decide, not the date.
        val releases = listOf(
            abbeyRoadReleases().single { it.id == abbey1992 },
            abbeyRoadReleases().single { it.id == abbey1969 }.copy(score = 95),
        )

        assertThat(found(OnlineAlbumMatcher.match(abbeyRoad, releases)).releaseId).isEqualTo(abbey1992)
    }

    @Test
    fun `a release with no date ranks after dated releases of the same count and score`() {
        val releases = listOf(
            abbeyRoadReleases().single { it.id == abbey1992 }.copy(id = "copy-undated", date = null),
            abbeyRoadReleases().single { it.id == abbey1992 },
        )

        assertThat(ids(OnlineAlbumMatcher.candidates(abbeyRoad, releases)))
            .containsExactly(abbey1992, "copy-undated").inOrder()
    }

    @Test
    fun `candidate ids are capped at eight, best first, and the cap keeps the earliest`() {
        val extra = listOf("1950", "1951", "1952").mapIndexed { i, date ->
            abbeyRoadReleases().single { it.id == abbey1992 }.copy(id = "copy-$i", date = date)
        }
        val releases = extra + abbeyRoadReleases()

        val match = found(OnlineAlbumMatcher.match(abbeyRoad, releases))

        assertThat(match.releaseId).isEqualTo("copy-0")
        assertThat(match.candidateIds).containsExactly(
            "copy-0", "copy-1", "copy-2", abbey1969, abbey1976, abbey1982, abbey1987, abbey1992,
        ).inOrder()
        assertThat(OnlineAlbumMatcher.candidates(abbeyRoad, releases)).hasSize(10)
        assertThat(OnlineAlbumMatcher.MAX_CANDIDATE_IDS).isEqualTo(8)
    }

    // --- Track count rule: local tracks <= release tracks ---

    @Test
    fun `a local album with more tracks than every release is not found`() {
        // The longest release has 18 tracks; we hold 19. A release with fewer tracks than we hold is the wrong one.
        val local = abbeyRoad.copy(trackCount = 19)

        assertThat(OnlineAlbumMatcher.match(local, abbeyRoadReleases())).isEqualTo(OnlineAlbumMatch.NotFound)
    }

    @Test
    fun `a local album with fewer tracks than a release still matches it`() {
        // 17 local tracks against the 18-track remaster: 17 <= 18, so it is a candidate, and the only one.
        val local = abbeyRoad.copy(trackCount = 18)

        val match = found(OnlineAlbumMatcher.match(local, abbeyRoadReleases()))

        assertThat(match.releaseId).isEqualTo(abbey2019Remaster)
        assertThat(match.candidateIds).containsExactly(abbey2019Remaster)
    }

    @Test
    fun `a release with an unknown track count is not a candidate`() {
        val releases = abbeyRoadReleases().map { if (it.id == abbey1969) it.copy(trackCount = null) else it }

        assertThat(ids(OnlineAlbumMatcher.candidates(abbeyRoad, releases))).doesNotContain(abbey1969)
    }

    // --- Front art rule ---

    @Test
    fun `a release without front art is never a candidate`() {
        val candidates = ids(OnlineAlbumMatcher.candidates(abbeyRoad, abbeyRoadReleases()))

        assertThat(candidates).doesNotContain(abbey1992NoFront)
        assertThat(candidates).doesNotContain("e3e99a28-628b-31a2-9579-36cd98d8bb64")
        assertThat(candidates).doesNotContain(abbeyUndatedNoFront)
    }

    @Test
    fun `without a front-art lookup nothing is a candidate, because front art is unknown`() {
        // A search alone never says whether front art exists, so nothing may match on the search alone.
        assertThat(OnlineAlbumMatcher.match(abbeyRoad, OnlineFixtures.abbeyRoadSearch()))
            .isEqualTo(OnlineAlbumMatch.NotFound)
    }

    // --- Score threshold ---

    @Test
    fun `a score of 89 is not a candidate`() {
        val releases = abbeyRoadReleases().map { it.copy(score = 89) }

        assertThat(OnlineAlbumMatcher.match(abbeyRoad, releases)).isEqualTo(OnlineAlbumMatch.NotFound)
    }

    @Test
    fun `a score of exactly 90 is a candidate`() {
        val releases = abbeyRoadReleases().map { it.copy(score = 90) }

        assertThat(ids(OnlineAlbumMatcher.candidates(abbeyRoad, releases)))
            .containsExactlyElementsIn(abbeyRoadCandidates).inOrder()
    }

    // --- Title and artist rules ---

    @Test
    fun `a wrong artist is not found, even with an exact title and a high score`() {
        // Janet Jackson's "Thriller" is not in the recording; the Michael Jackson releases must not match her.
        val local = thriller.copy(artist = "Janet Jackson")

        assertThat(OnlineAlbumMatcher.candidates(local, thrillerReleases())).isEmpty()
        assertThat(OnlineAlbumMatcher.match(local, thrillerReleases())).isEqualTo(OnlineAlbumMatch.NotFound)
    }

    @Test
    fun `an edition suffix on the local title is ignored`() {
        val plain = ids(OnlineAlbumMatcher.candidates(thriller, thrillerReleases()))
        val deluxe = thriller.copy(title = "Thriller (Deluxe Edition)")

        assertThat(ids(OnlineAlbumMatcher.candidates(deluxe, thrillerReleases()))).containsExactlyElementsIn(plain).inOrder()
        assertThat(found(OnlineAlbumMatcher.match(deluxe, thrillerReleases())).releaseGroupId).isEqualTo(thrillerReleaseGroup)
    }

    @Test
    fun `an edition suffix on the release title is ignored`() {
        val releases = thrillerReleases().map {
            if (it.id == thriller1982Repress) it.copy(title = "Thriller [Remastered]") else it
        }

        assertThat(ids(OnlineAlbumMatcher.candidates(thriller, releases))).contains(thriller1982Repress)
    }

    @Test
    fun `a live bracket is a different album, so it is not found`() {
        val live = thriller.copy(title = "Thriller (Live)")

        assertThat(OnlineAlbumMatcher.match(live, thrillerReleases())).isEqualTo(OnlineAlbumMatch.NotFound)
    }

    @Test
    fun `an empty search result is not found`() {
        assertThat(OnlineAlbumMatcher.candidates(abbeyRoad, OnlineFixtures.emptySearch())).isEmpty()
        assertThat(OnlineAlbumMatcher.match(abbeyRoad, OnlineFixtures.emptySearch())).isEqualTo(OnlineAlbumMatch.NotFound)
    }

    // --- Thriller ordering: the recorded 9-track album and its variants ---

    @Test
    fun `the nine-track Thriller candidates are ordered by count, score and date, with the single and the no-front reissue out`() {
        val candidates = ids(OnlineAlbumMatcher.candidates(thriller, thrillerReleases()))

        assertThat(candidates).doesNotContain(thrillerSingle)
        assertThat(candidates).doesNotContain("b9328760-43e3-4d6c-87d3-0d36439230e8")
        // Exact 9-track releases first, by date: 1982 (the two same-date releases in either order), 1982-11, 1982-11-30,
        // 1991, 2014. Then the non-exact ones (21 and 16 tracks) by date: 2001, 2008.
        assertThat(candidates.take(2)).containsExactly(thriller1982Repress, thriller1982Sticker)
        assertThat(candidates.drop(2)).containsExactly(
            thriller1982Nov, thriller1982Nov30, thriller1991, thriller2014, thriller2001Special, thriller2008,
        ).inOrder()
    }

    // --- Ambiguity ---

    @Test
    fun `two releases of the same rank from different release groups are ambiguous, so not found`() {
        // Two 1982 nine-track releases, same score and date; one copy is moved to another release group.
        val releases = thrillerReleases().map {
            if (it.id == thriller1982Sticker) it.copy(releaseGroupId = "00000000-0000-4000-8000-000000000001") else it
        }

        assertThat(OnlineAlbumMatcher.match(thriller, releases)).isEqualTo(OnlineAlbumMatch.NotFound)
    }

    @Test
    fun `two releases of the same rank from the same release group are not ambiguous`() {
        // The recorded 1982 repress and sticker edition: same date, same release group, so one album.
        val match = found(OnlineAlbumMatcher.match(thriller, thrillerReleases()))

        assertThat(match.releaseGroupId).isEqualTo(thrillerReleaseGroup)
        assertThat(match.releaseId).isIn(listOf(thriller1982Repress, thriller1982Sticker))
    }

    @Test
    fun `a lower-ranked release from another release group does not make the match ambiguous`() {
        val releases = thrillerReleases().map {
            if (it.id == thriller1982Sticker) it.copy(releaseGroupId = "00000000-0000-4000-8000-000000000001", date = "1991-01") else it
        }

        val match = found(OnlineAlbumMatcher.match(thriller, releases))

        assertThat(match.releaseId).isEqualTo(thriller1982Repress)
        assertThat(match.releaseGroupId).isEqualTo(thrillerReleaseGroup)
    }
}
