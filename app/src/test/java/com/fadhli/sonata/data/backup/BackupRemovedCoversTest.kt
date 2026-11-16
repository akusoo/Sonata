package com.fadhli.sonata.data.backup

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fadhli.sonata.data.db.OnlineAlbumArtEntity
import com.fadhli.sonata.data.db.SonataDatabase
import com.fadhli.sonata.data.online.onlineAlbumKey
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * i116-c decision 5: the REMOVED online covers ride along in the backup as an OPTIONAL list of album keys
 * (`removedOnlineCovers`). FOUND and NOT_FOUND rows, and the images, are never backed up.
 *
 * - [BackupJson]: the field round-trips, a v1 file without it still reads (as an empty list), and the format stays
 *   version 1 (older app versions ignore the unknown field, as they do today).
 * - [BackupRepository] on a real in-memory Room database: export writes only REMOVED keys; Merge (MERGE) adds
 *   them and keeps the device's own; Replace (REPLACE) makes the REMOVED set equal the file's; a failed apply rolls
 *   the online rows back with the rest.
 *
 * CONTRACT: BackupData.removedOnlineCovers (data/backup/BackupFormat.kt, default empty). The album keys come from
 * `onlineAlbumKey`. Decision not in the handoff, recorded here: a FOUND row on the device whose key the file lists as
 * REMOVED becomes REMOVED (the file's removal wins); an old file without the field under Replace clears the REMOVED
 * rows, the same way it clears the other data.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupRemovedCoversTest {

    private val abbeyRoad = onlineAlbumKey("Abbey Road", "The Beatles")!!
    private val thriller = onlineAlbumKey("Thriller", "Michael Jackson")!!
    private val deviceRemoved = onlineAlbumKey("Rumours", "Fleetwood Mac")!!
    private val blueTrain = onlineAlbumKey("Blue Train", "John Coltrane")!!
    private val kindOfBlue = onlineAlbumKey("Kind of Blue", "Miles Davis")!!

    private lateinit var database: SonataDatabase
    private lateinit var preferences: FakeBackupPreferences
    private lateinit var repository: BackupRepository

    @Before
    fun openInMemoryDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SonataDatabase::class.java,
        ).build()
        preferences = FakeBackupPreferences()
        repository = BackupRepository(
            database = database,
            libraryTracks = { flowOf(standardLibrary()) },
            preferences = preferences,
            ioDispatcher = Dispatchers.Unconfined,
        )
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    private fun onlineRows(): List<OnlineAlbumArtEntity> = runBlocking {
        database.onlineAlbumArtDao().allOnce().sortedBy { it.albumKey }
    }

    private fun seedOnline(vararg rows: OnlineAlbumArtEntity) = runBlocking {
        rows.forEach { database.onlineAlbumArtDao().upsert(it) }
    }

    /** The FOUND / NOT_FOUND / REMOVED rows every restore test starts from: only REMOVED may change. */
    private fun seedMixedOnline() = seedOnline(
        OnlineAlbumArtEntity(blueTrain, "FOUND", "rb", "gb", "rb,rc", 1L),
        OnlineAlbumArtEntity(kindOfBlue, "NOT_FOUND", null, null, null, 2L),
        OnlineAlbumArtEntity(deviceRemoved, "REMOVED", null, null, "rd1", 3L),
    )

    private fun removedKeysOnDevice(): List<String> =
        onlineRows().filter { it.status == "REMOVED" }.map { it.albumKey }

    private suspend fun restore(bytes: ByteArray, mode: BackupRestoreMode) {
        val result = repository.preview(bytes)
        val preview = (result as? BackupPreviewResult.Ready)?.preview
            ?: throw AssertionError("expected a readable backup but was $result")
        repository.apply(preview, mode)
    }

    private fun readBack(bytes: ByteArray): BackupData =
        (BackupJson.read(bytes) as? BackupReadResult.Success)?.data
            ?: throw AssertionError("expected a readable backup")

    // --- JSON: the optional field ------------------------------------------------------------------

    @Test
    fun `the removed covers round-trip through the file`() {
        val original = backupData(removedOnlineCovers = listOf(abbeyRoad, thriller))

        assertThat(BackupJson.read(BackupJson.write(original))).isEqualTo(BackupReadResult.Success(original))
    }

    @Test
    fun `the file lists the removed keys in order and still declares version 1`() {
        val json = JSONObject(String(BackupJson.write(backupData(removedOnlineCovers = listOf(abbeyRoad, thriller))), Charsets.UTF_8))

        assertThat(json.getInt("version")).isEqualTo(1)
        val written = json.getJSONArray("removedOnlineCovers")
        assertThat(List(written.length()) { written.getString(it) }).containsExactly(abbeyRoad, thriller).inOrder()
    }

    @Test
    fun `a v1 file written before the field existed still reads, with no removed covers`() {
        val bytes = javaClass.getResourceAsStream("/backup-v1.json")!!.readBytes()

        val data = readBack(bytes)

        assertThat(data.removedOnlineCovers).isEmpty()
        assertThat(data.tracks).hasSize(3)
    }

    @Test
    fun `a file with the field reads its keys`() {
        val text = """
            {"format": "sonata-backup", "version": 1, "createdAt": 1,
             "removedOnlineCovers": ["abbey road\u001fthe beatles", "thriller\u001fmichael jackson"]}
        """.trimIndent()

        val data = readBack(text.toByteArray(Charsets.UTF_8))

        assertThat(data.removedOnlineCovers).containsExactly("abbey road\u001fthe beatles", "thriller\u001fmichael jackson").inOrder()
    }

    // --- export ------------------------------------------------------------------------------------

    @Test
    fun `export writes the REMOVED keys and nothing else from the online cache`() = runBlocking<Unit> {
        seedMixedOnline()

        val data = readBack(repository.exportBackup(createdAt = 1L, appVersionCode = 12))

        assertThat(data.removedOnlineCovers).containsExactly(deviceRemoved)
    }

    @Test
    fun `export of a device with no removed covers writes an empty list`() = runBlocking<Unit> {
        seedOnline(OnlineAlbumArtEntity(blueTrain, "FOUND", "rb", "gb", "rb", 1L))

        val data = readBack(repository.exportBackup(createdAt = 1L, appVersionCode = 12))

        assertThat(data.removedOnlineCovers).isEmpty()
    }

    // --- Merge (MERGE) ----------------------------------------------------------------------------

    @Test
    fun `merge adds the file's removed covers and keeps the ones only the device has`() = runBlocking<Unit> {
        seedMixedOnline()
        val file = BackupJson.write(backupData(removedOnlineCovers = listOf(abbeyRoad)))

        restore(file, BackupRestoreMode.MERGE)

        assertThat(removedKeysOnDevice()).containsExactly(abbeyRoad, deviceRemoved)
    }

    @Test
    fun `merge leaves FOUND and NOT_FOUND rows exactly as they were`() = runBlocking<Unit> {
        seedMixedOnline()
        val before = onlineRows().filter { it.status != "REMOVED" }

        restore(BackupJson.write(backupData(removedOnlineCovers = listOf(abbeyRoad))), BackupRestoreMode.MERGE)

        assertThat(onlineRows().filter { it.status != "REMOVED" }).isEqualTo(before)
    }

    @Test
    fun `merge turns a FOUND cover the file lists as removed into REMOVED`() = runBlocking<Unit> {
        seedOnline(OnlineAlbumArtEntity(abbeyRoad, "FOUND", "ra", "ga", "ra,rb", 1L))

        restore(BackupJson.write(backupData(removedOnlineCovers = listOf(abbeyRoad))), BackupRestoreMode.MERGE)

        assertThat(onlineRows().single { it.albumKey == abbeyRoad }.status).isEqualTo("REMOVED")
    }

    @Test
    fun `merging the same file twice gives the same removed covers as once`() = runBlocking<Unit> {
        seedMixedOnline()
        val file = BackupJson.write(backupData(removedOnlineCovers = listOf(abbeyRoad, thriller)))

        restore(file, BackupRestoreMode.MERGE)
        val once = onlineRows()
        restore(file, BackupRestoreMode.MERGE)

        assertThat(onlineRows()).isEqualTo(once)
    }

    @Test
    fun `merge of an old file without the field keeps the device's removed covers`() = runBlocking<Unit> {
        seedMixedOnline()

        restore(BackupJson.write(backupData()), BackupRestoreMode.MERGE)

        assertThat(removedKeysOnDevice()).containsExactly(deviceRemoved)
    }

    // --- Replace (REPLACE) ---------------------------------------------------------------------------

    @Test
    fun `replace makes the removed covers exactly the file's, and leaves the cache alone`() = runBlocking<Unit> {
        seedMixedOnline()
        val before = onlineRows().filter { it.status != "REMOVED" }

        restore(BackupJson.write(backupData(removedOnlineCovers = listOf(abbeyRoad, thriller))), BackupRestoreMode.REPLACE)

        assertThat(removedKeysOnDevice()).containsExactly(abbeyRoad, thriller)
        assertThat(onlineRows().filter { it.status != "REMOVED" }).isEqualTo(before)
    }

    @Test
    fun `replace with an old file without the field clears the device's removed covers, like its other data`() = runBlocking<Unit> {
        seedMixedOnline()

        restore(BackupJson.write(backupData()), BackupRestoreMode.REPLACE)

        assertThat(removedKeysOnDevice()).isEmpty()
        assertThat(onlineRows().map { it.albumKey }).containsExactly(blueTrain, kindOfBlue)
    }

    // --- rollback ----------------------------------------------------------------------------------

    @Test
    fun `a failed apply leaves the removed covers as they were`() = runBlocking<Unit> {
        seedMixedOnline()
        val before = onlineRows()
        preferences.restoreFailure = IllegalStateException("disk full")
        val file = BackupJson.write(backupData(removedOnlineCovers = listOf(abbeyRoad), settings = fullSettings()))

        assertThrows(IllegalStateException::class.java) {
            runBlocking { restore(file, BackupRestoreMode.REPLACE) }
        }

        assertThat(onlineRows()).isEqualTo(before)
    }
}
