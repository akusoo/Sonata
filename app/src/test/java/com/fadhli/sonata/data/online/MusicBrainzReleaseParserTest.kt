package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The release search and release lookup parsers (i116-a, decision 6), on the recorded responses. Runs under
 * Robolectric because the implementation uses Android's built-in `org.json`, which is a stub on the plain JVM
 * (as in `BackupJsonTest`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MusicBrainzReleaseParserTest {

    @Test
    fun `a recorded search parses every release with its fields`() {
        val releases = parseMusicBrainzReleases(OnlineFixtures.read("search-abbey-road-beatles.json"))

        assertThat(releases).hasSize(10)
        val first = releases.first()
        assertThat(first.id).isEqualTo("982b992e-c783-43e3-a999-dae2123bd862")
        assertThat(first.title).isEqualTo("Abbey Road")
        assertThat(first.score).isEqualTo(100)
        assertThat(first.artistNames).containsExactly("The Beatles")
        assertThat(first.trackCount).isEqualTo(17)
        assertThat(first.date).isEqualTo("1992")
        assertThat(first.releaseGroupId).isEqualTo("9162580e-5df4-32de-80cc-f45a8d8a9b1d")
    }

    @Test
    fun `the 2019 remaster reports its own track count`() {
        val remaster = parseMusicBrainzReleases(OnlineFixtures.read("search-abbey-road-beatles.json"))
            .single { it.id == "cf754b8b-fc50-47b5-b460-a94c61b2fef3" }

        assertThat(remaster.trackCount).isEqualTo(18)
        assertThat(remaster.date).isEqualTo("2019-09-27")
    }

    @Test
    fun `an empty date reads as no date`() {
        val undated = parseMusicBrainzReleases(OnlineFixtures.read("search-abbey-road-beatles.json"))
            .single { it.id == "d4fba576-d0bb-4390-a267-7f39efbb2429" }

        assertThat(undated.date).isNull()
    }

    @Test
    fun `a search carries no cover-art block, so the front flag is unknown, not false`() {
        val releases = parseMusicBrainzReleases(OnlineFixtures.read("search-abbey-road-beatles.json"))

        assertThat(releases.map { it.hasFrontArt }).containsExactlyElementsIn(List<Boolean?>(10) { null })
    }

    @Test
    fun `a search with several artist credits keeps every credited name`() {
        val thriller = parseMusicBrainzReleases(OnlineFixtures.read("search-thriller-michael-jackson.json"))

        assertThat(thriller.first().artistNames).containsExactly("Michael Jackson")
        assertThat(thriller.first().releaseGroupId).isEqualTo("f32fab67-77dd-3937-addc-9062e28e4c37")
    }

    @Test
    fun `the single in the recorded Thriller search has one track`() {
        val single = parseMusicBrainzReleases(OnlineFixtures.read("search-thriller-michael-jackson.json"))
            .single { it.id == "a4ed857b-bc79-40a9-aa4f-bf55648770b3" }

        assertThat(single.trackCount).isEqualTo(1)
        assertThat(single.releaseGroupId).isEqualTo("3a7817b5-22cb-32c3-a31b-2c8309fbf92e")
    }

    @Test
    fun `a search with no results parses to an empty list`() {
        assertThat(parseMusicBrainzReleases(OnlineFixtures.read("search-empty.json"))).isEmpty()
    }

    @Test
    fun `the front flag of a release lookup is read from its cover-art block`() {
        val lookups = JSONObject(OnlineFixtures.read("front-art-lookups.json"))

        // Abbey Road (1992, Europe reissue) has front art; the 2016 Thriller reissue does not.
        assertThat(parseFrontArtFlag(lookups.getJSONObject("982b992e-c783-43e3-a999-dae2123bd862").toString())).isTrue()
        assertThat(parseFrontArtFlag(lookups.getJSONObject("b9328760-43e3-4d6c-87d3-0d36439230e8").toString())).isFalse()
    }

    @Test
    fun `a lookup with no cover-art block reads as no front art`() {
        assertThat(parseFrontArtFlag("{\"id\":\"x\",\"title\":\"Abbey Road\"}")).isFalse()
    }
}
