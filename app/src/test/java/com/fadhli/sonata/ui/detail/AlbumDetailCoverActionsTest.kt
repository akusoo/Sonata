package com.fadhli.sonata.ui.detail

import android.net.Uri
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.db.OnlineAlbumArtEntity
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.online.FakeOnlineAlbumArtDao
import com.fadhli.sonata.data.online.FakeOnlineGenreDao
import com.fadhli.sonata.data.online.MusicBrainzRelease
import com.fadhli.sonata.data.online.OnlineArtApi
import com.fadhli.sonata.data.online.OnlineArtRepository
import com.fadhli.sonata.data.online.OnlineArtStatus
import com.fadhli.sonata.data.online.onlineAlbumKey
import com.fadhli.sonata.playback.PlaybackController
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import java.io.File
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * "Change cover" and "remove online cover" on the album detail (i116-c, decisions 1 to 3): when the actions are
 * offered, the change-cover sheet's candidates (on demand, up to eight, failed thumbnails left out, nothing while
 * offline), picking a cover, removing one, and a removed album that can still be given a cover.
 *
 * The repository is the real [OnlineArtRepository] over an in-memory DAO and a scripted [OnlineArtApi], so the
 * state transitions are the production ones.
 */
class AlbumDetailCoverActionsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val temp = TemporaryFolder()

    init {
        // Uri is an Android class; the detail never reads it, only passes it to the probe.
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { mockk<Uri>() }
    }

    private val key = onlineAlbumKey("Abbey Road", "The Beatles")!!
    private val dao = FakeOnlineAlbumArtDao()
    private val api = ScriptedArtApi()
    private val repository by lazy {
        // File work on the test scheduler too, so advanceUntilIdle() waits for it.
        OnlineArtRepository(
            dao,
            api,
            File(temp.root, "online-art"),
            now = { 5_000L },
            io = mainDispatcherRule.dispatcher,
            genreDao = FakeOnlineGenreDao(),
        )
    }

    private fun album(title: String = "Abbey Road", artist: String = "The Beatles") = Album(
        id = 1L,
        title = title,
        artist = artist,
        artistId = 10L,
        trackCount = 17,
        albumArtUri = mockk<Uri>(),
        representativeTrackId = 101L,
        representativeTrackUri = mockk<Uri>(),
        durationMs = 0L,
        year = null,
    )

    private fun viewModel(
        album: Album = album(),
        switchOn: Boolean = true,
        embeddedArt: Boolean = false,
        gateOpen: Boolean = true,
    ): AlbumDetailViewModel {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { albums() } returns flowOf(listOf(album))
            every { tracksForAlbum(1L) } returns flowOf(emptyList<Track>())
        }
        return AlbumDetailViewModel(
            albumId = 1L,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = mockk<FavoriteRepository> { every { favoriteTrackIds() } returns flowOf(emptySet()) },
            playbackController = mockk<PlaybackController>(relaxed = true),
            onlineCovers = OnlineCovers(
                switchOn = flowOf(switchOn),
                repository = { repository },
                gateOpen = { gateOpen },
                hasEmbeddedArt = { embeddedArt },
            ),
            derivationDispatcher = mainDispatcherRule.dispatcher,
            ioDispatcher = mainDispatcherRule.dispatcher,
        )
    }

    /**
     * Keeps the VM's `uiState` subscribed (it is `WhileSubscribed`) and lets it load, as the screen does. The cover
     * actions only happen on a loaded screen, so every test settles the state before it acts.
     */
    private fun TestScope.observe(vm: AlbumDetailViewModel) {
        backgroundScope.launch(mainDispatcherRule.dispatcher) { vm.uiState.collect {} }
        advanceUntilIdle()
    }

    private fun TestScope.loaded(vm: AlbumDetailViewModel): AlbumDetailUiState.Loaded {
        observe(vm)
        return vm.uiState.value as AlbumDetailUiState.Loaded
    }

    private suspend fun seed(status: OnlineArtStatus, releaseId: String?, candidates: String?) {
        dao.upsert(OnlineAlbumArtEntity(key, status.name, releaseId, null, candidates, 1L))
    }

    // --- the actions' visibility (decision 1) -----------------------------------------------------

    @Test
    fun `the cover actions are off while the Online sources switch is off`() = runTest(mainDispatcherRule.dispatcher) {
        assertThat(loaded(viewModel(switchOn = false)).coverActions).isFalse()
    }

    @Test
    fun `the cover actions show for an album without embedded art while the switch is on`() = runTest(mainDispatcherRule.dispatcher) {
        assertThat(loaded(viewModel(switchOn = true, embeddedArt = false)).coverActions).isTrue()
    }

    @Test
    fun `the cover actions hide for an album with its own embedded art`() = runTest(mainDispatcherRule.dispatcher) {
        assertThat(loaded(viewModel(switchOn = true, embeddedArt = true)).coverActions).isFalse()
    }

    @Test
    fun `the cover actions hide for an album with no online key, such as an unknown artist`() = runTest(mainDispatcherRule.dispatcher) {
        assertThat(loaded(viewModel(album = album(artist = "<unknown>"))).coverActions).isFalse()
    }

    // --- change cover: the candidates (decision 2) ----------------------------------------------------

    @Test
    fun `opening change cover lists the other candidates in rank order, leaving out a failed thumbnail`() =
        runTest(mainDispatcherRule.dispatcher) {
            seed(OnlineArtStatus.FOUND, releaseId = "r1", candidates = "r1,r2,r3,r4")
            api.failing += "r3"
            val vm = viewModel()
            observe(vm)

            vm.onChangeCoverOpened()
            advanceUntilIdle()

            val picker = (vm.uiState.value as AlbumDetailUiState.Loaded).coverPicker!!
            assertThat(picker.loading).isFalse()
            assertThat(picker.candidates.map { it.releaseId }).containsExactly("r2", "r4").inOrder()
            assertThat(api.downloads).doesNotContain("r1")
        }

    @Test
    fun `the change cover sheet asks for at most eight candidates`() = runTest(mainDispatcherRule.dispatcher) {
        seed(OnlineArtStatus.FOUND, releaseId = "r1", candidates = (1..10).joinToString(",") { "r$it" })
        val vm = viewModel()
        observe(vm)

        vm.onChangeCoverOpened()
        advanceUntilIdle()

        val picker = (vm.uiState.value as AlbumDetailUiState.Loaded).coverPicker!!
        assertThat(picker.candidates).hasSize(8)
        assertThat(api.downloads).hasSize(8)
    }

    @Test
    fun `an album with no candidates opens a finished, empty sheet`() = runTest(mainDispatcherRule.dispatcher) {
        val vm = viewModel()
        observe(vm)

        vm.onChangeCoverOpened()
        advanceUntilIdle()

        val picker = (vm.uiState.value as AlbumDetailUiState.Loaded).coverPicker!!
        assertThat(picker.loading).isFalse()
        assertThat(picker.candidates).isEmpty()
        assertThat(api.downloads).isEmpty()
    }

    @Test
    fun `offline the sheet lists nothing and makes no request`() = runTest(mainDispatcherRule.dispatcher) {
        seed(OnlineArtStatus.FOUND, releaseId = "r1", candidates = "r1,r2")
        val vm = viewModel(gateOpen = false)
        observe(vm)

        vm.onChangeCoverOpened()
        advanceUntilIdle()

        val picker = (vm.uiState.value as AlbumDetailUiState.Loaded).coverPicker!!
        assertThat(picker.loading).isFalse()
        assertThat(picker.candidates).isEmpty()
        assertThat(api.requestCount).isEqualTo(0)
    }

    // --- change cover: picking (decision 2) and removing (decision 3) ----------------------------

    @Test
    fun `picking a candidate stores it as the album's cover and closes the sheet`() = runTest(mainDispatcherRule.dispatcher) {
        seed(OnlineArtStatus.FOUND, releaseId = "r1", candidates = "r1,r2,r4")
        val vm = viewModel()
        observe(vm)
        vm.onChangeCoverOpened()
        advanceUntilIdle()

        vm.onCoverPicked("r4")
        advanceUntilIdle()

        assertThat(dao.get(key)!!.releaseId).isEqualTo("r4")
        assertThat(dao.get(key)!!.status).isEqualTo("FOUND")
        assertThat((vm.uiState.value as AlbumDetailUiState.Loaded).coverPicker).isNull()
    }

    @Test
    fun `a pick whose download fails keeps the sheet open with the failure line and the old cover`() =
        runTest(mainDispatcherRule.dispatcher) {
            seed(OnlineArtStatus.FOUND, releaseId = "r1", candidates = "r1,r4")
            val vm = viewModel()
            observe(vm)
            vm.onChangeCoverOpened()
            advanceUntilIdle()
            api.failing += "r4"

            vm.onCoverPicked("r4")
            advanceUntilIdle()

            val picker = (vm.uiState.value as AlbumDetailUiState.Loaded).coverPicker
            assertThat(picker).isNotNull()
            assertThat(picker!!.pickFailed).isTrue()
            assertThat(dao.get(key)!!.releaseId).isEqualTo("r1")
        }

    @Test
    fun `remove online cover stores REMOVED, and the album can still be given a cover from the sheet`() =
        runTest(mainDispatcherRule.dispatcher) {
            seed(OnlineArtStatus.FOUND, releaseId = "r1", candidates = "r1,r2")
            val vm = viewModel()
            observe(vm)

            vm.onRemoveCover()
            advanceUntilIdle()
            assertThat(dao.get(key)!!.status).isEqualTo("REMOVED")

            vm.onChangeCoverOpened()
            advanceUntilIdle()
            val picker = (vm.uiState.value as AlbumDetailUiState.Loaded).coverPicker!!
            // Nothing is current any more, so the removed release is offered again with the others.
            assertThat(picker.candidates.map { it.releaseId }).containsExactly("r1", "r2").inOrder()
        }

    @Test
    fun `dismissing the change cover sheet clears it`() = runTest(mainDispatcherRule.dispatcher) {
        seed(OnlineArtStatus.FOUND, releaseId = "r1", candidates = "r1,r2")
        val vm = viewModel()
        observe(vm)
        vm.onChangeCoverOpened()
        advanceUntilIdle()

        vm.onCoverPickerDismissed()
        advanceUntilIdle()

        assertThat((vm.uiState.value as AlbumDetailUiState.Loaded).coverPicker).isNull()
    }
}

/**
 * A scripted [OnlineArtApi] for the album detail: every download writes a small image, except the release ids in
 * [failing], which fail. Nothing touches the network.
 */
private class ScriptedArtApi : OnlineArtApi {
    val failing = mutableSetOf<String>()
    val downloads = mutableListOf<String>()
    val requestCount get() = downloads.size

    override suspend fun searchReleases(albumTitle: String, albumArtist: String): List<MusicBrainzRelease>? = emptyList()

    override suspend fun frontArtFlag(releaseId: String): Boolean? = true

    override suspend fun downloadFront500(releaseId: String, target: File): Boolean {
        downloads += releaseId
        if (releaseId in failing) return false
        target.parentFile?.mkdirs()
        target.writeBytes(byteArrayOf(1, 2, 3))
        return true
    }
}
