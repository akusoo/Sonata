package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Choosing the one online genre of an album (i117-a, PM decision 2): drop the names whose family is OTHER, take the
 * highest vote count, ties alphabetical, nothing usable is null. Plus the display name (title case) and which lookup
 * an album gets (PM decision 1). The JSON cases are the recorded artist and release-group lookups in
 * `app/src/test/resources/musicbrainz/`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineGenreChoiceTest {

    private fun genre(name: String, count: Int) = MusicBrainzGenre(name, count)

    // ---- chooseOnlineGenre: the family filter (OTHER is dropped, never guessed)

    @Test
    fun `an OTHER genre with more votes is dropped, the best family-mapped genre wins`() {
        // Recorded Björk lookup: "experimental" (32) is OTHER; "electronic" (27) is the top name that maps to a family.
        val genres = parseMusicBrainzGenres(OnlineFixtures.read("artist-genres-bjork.json"))

        assertThat(genres.single { it.name == "experimental" }.count).isEqualTo(32)
        assertThat(chooseOnlineGenre(genres)).isEqualTo("electronic")
    }

    @Test
    fun `when every name is OTHER there is no genre`() {
        val genres = listOf(genre("experimental", 9), genre("avant-garde", 4))

        assertThat(chooseOnlineGenre(genres)).isNull()
    }

    @Test
    fun `a blank name is never chosen`() {
        val genres = listOf(genre("   ", 50), genre("rock", 1))

        assertThat(chooseOnlineGenre(genres)).isEqualTo("rock")
    }

    // ---- chooseOnlineGenre: the vote count

    @Test
    fun `the highest count wins among names with a family`() {
        // Recorded Radiohead lookup: "alternative rock" (43) over "art rock" (30) and "rock" (19).
        val genres = parseMusicBrainzGenres(OnlineFixtures.read("artist-genres-radiohead.json"))

        assertThat(chooseOnlineGenre(genres)).isEqualTo("alternative rock")
    }

    @Test
    fun `a single name is chosen when it has a family`() {
        assertThat(chooseOnlineGenre(listOf(genre("jazz", 1)))).isEqualTo("jazz")
    }

    @Test
    fun `the release group lookup is chosen the same way`() {
        // Recorded Abbey Road release group: "rock" (25) over "pop rock" (13) and "pop" (10).
        val genres = parseMusicBrainzGenres(OnlineFixtures.read("release-group-genres-abbey-road.json"))

        assertThat(chooseOnlineGenre(genres)).isEqualTo("rock")
    }

    // ---- chooseOnlineGenre: ties and the empty cases

    @Test
    fun `a tie on count goes to the alphabetically first name`() {
        // Recorded Joni Mitchell lookup: "contemporary folk" (6) and "folk" (6).
        val genres = parseMusicBrainzGenres(OnlineFixtures.read("artist-genres-joni-mitchell.json"))

        assertThat(chooseOnlineGenre(genres)).isEqualTo("contemporary folk")
    }

    @Test
    fun `a tie of several one-vote names goes to the alphabetically first one`() {
        // Recorded Dewa 19 lookup: "alternative rock", "hard rock", "pop rock" and "rock", each with one vote.
        val genres = parseMusicBrainzGenres(OnlineFixtures.read("artist-genres-dewa-19.json"))

        assertThat(chooseOnlineGenre(genres)).isEqualTo("alternative rock")
    }

    @Test
    fun `the tie-break does not depend on the order of the list`() {
        val forward = listOf(genre("jazz", 2), genre("blues", 2))

        assertThat(chooseOnlineGenre(forward)).isEqualTo("blues")
        assertThat(chooseOnlineGenre(forward.reversed())).isEqualTo("blues")
    }

    @Test
    fun `an empty genre list gives no genre`() {
        assertThat(chooseOnlineGenre(emptyList())).isNull()
    }

    @Test
    fun `an artist lookup without a genres block gives an empty list and no genre`() {
        val genres = parseMusicBrainzGenres("""{"id":"x","name":"Nobody"}""")

        assertThat(genres).isEmpty()
        assertThat(chooseOnlineGenre(genres)).isNull()
    }

    // ---- onlineGenreDisplayName: title case, so it groups with a file tag of the same name

    @Test
    fun `the display name capitalises each word`() {
        assertThat(onlineGenreDisplayName("indie rock")).isEqualTo("Indie Rock")
        assertThat(onlineGenreDisplayName("rock")).isEqualTo("Rock")
    }

    @Test
    fun `a hyphenated name is capitalised per part, as the ID3 genre names are`() {
        assertThat(onlineGenreDisplayName("hip-hop")).isEqualTo("Hip-Hop")
    }

    // ---- genreLookupFor: which lookup an album gets (PM decision 1)

    @Test
    fun `an album with a release group id is looked up by its release group`() {
        assertThat(genreLookupFor("9162580e-5df4-32de-80cc-f45a8d8a9b1d"))
            .isEqualTo(GenreLookup.ReleaseGroup("9162580e-5df4-32de-80cc-f45a8d8a9b1d"))
    }

    @Test
    fun `an album with no release group id is looked up by its primary artist`() {
        assertThat(genreLookupFor(null)).isEqualTo(GenreLookup.Artist)
    }
}
