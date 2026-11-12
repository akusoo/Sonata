package com.fadhli.sonata.data.online

import org.json.JSONObject

/**
 * Recorded MusicBrainz responses (`app/src/test/resources/musicbrainz/`), recorded on 2026-11-12 from the live
 * web service with a generic User-Agent, one request per second. Nothing here touches the network.
 *
 * - `search-abbey-road-beatles.json`: release search for release:"Abbey Road" AND artist:"The Beatles" (10 results).
 * - `search-thriller-michael-jackson.json`: release search for release:"Thriller" AND artist:"Michael Jackson" (10).
 * - `search-empty.json`: a search with no results (count 0).
 * - `front-art-lookups.json`: the release lookup (`/ws/2/release/<mbid>?fmt=json`) for each release in the two
 *   searches above, keyed by release id. Only its `cover-art-archive` block is used here.
 *
 * Variants that the recordings do not contain (a different score, a different release group, a different date) are
 * built in the tests with `copy(...)`, from a recorded release, and are named as such where they are used.
 */
internal object OnlineFixtures {

    fun read(name: String): String =
        checkNotNull(OnlineFixtures::class.java.getResourceAsStream("/musicbrainz/$name")) {
            "missing test resource musicbrainz/$name"
        }.bufferedReader().use { it.readText() }

    fun abbeyRoadSearch(): List<MusicBrainzRelease> = parseMusicBrainzReleases(read("search-abbey-road-beatles.json"))

    fun thrillerSearch(): List<MusicBrainzRelease> = parseMusicBrainzReleases(read("search-thriller-michael-jackson.json"))

    fun emptySearch(): List<MusicBrainzRelease> = parseMusicBrainzReleases(read("search-empty.json"))

    /**
     * [releases] with `hasFrontArt` copied from the recorded release lookup for each id. This is the step the
     * production flow does after a search, so the matcher tests see the same data it would.
     */
    fun withRecordedFrontArt(releases: List<MusicBrainzRelease>): List<MusicBrainzRelease> {
        val lookups = JSONObject(read("front-art-lookups.json"))
        return releases.map { release ->
            val front = lookups.getJSONObject(release.id).getJSONObject("cover-art-archive").getBoolean("front")
            release.copy(hasFrontArt = front)
        }
    }
}
