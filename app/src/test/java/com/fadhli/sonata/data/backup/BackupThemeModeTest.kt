package com.fadhli.sonata.data.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.fadhli.sonata.data.prefs.ThemeMode
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Theme choice (i125-b) in the backup's settings block: it is written and read back as the stored `ThemeMode`
 * name, a file without the field still reads (and imports as LIGHT), and a block holding only a theme is not "empty"
 * (so it is restored). The committed `backup-v1.json` fixture predates the field and must keep parsing with
 * `themeMode == null`.
 *
 * Runs under Robolectric because [BackupJson] uses Android's built-in `org.json`, a stub on the plain JVM.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupThemeModeTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun successOf(result: BackupReadResult): BackupData {
        assertThat(result).isInstanceOf(BackupReadResult.Success::class.java)
        return (result as BackupReadResult.Success).data
    }

    private fun committedV1Fixture(): ByteArray =
        javaClass.getResourceAsStream("/backup-v1.json")
            ?.use { it.readBytes() }
            ?: throw AssertionError("backup-v1.json is missing from the test resources")

    @Test
    fun `a theme mode is written to the file and read back by its name`() {
        val data = backupData(settings = noSettings().copy(themeMode = "DARK"))

        val read = successOf(BackupJson.read(BackupJson.write(data)))

        assertThat(read.settings.themeMode).isEqualTo("DARK")
    }

    @Test
    fun `a file without the theme field reads with no theme mode`() {
        val data = successOf(BackupJson.read(committedV1Fixture()))

        assertThat(data.settings.themeMode).isNull()
    }

    @Test
    fun `a settings block holding only a theme is not empty, so it is restored`() {
        assertThat(noSettings().copy(themeMode = "DARK").isEmpty()).isFalse()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `an old backup without the theme field imports with LIGHT`() = runTest {
        val settings = successOf(BackupJson.read(committedV1Fixture())).settings
        val store = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = { tempFolder.newFile("theme_import.preferences_pb") },
        )
        val repository = PreferencesRepository(store)

        repository.restore(settings)

        assertThat(repository.themeMode.first()).isEqualTo(ThemeMode.LIGHT)
    }
}
