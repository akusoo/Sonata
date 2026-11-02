package com.fadhli.sonata.data.crash

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * [CrashReportStore] keeps exactly one report, `last-crash.txt`, inside the
 * directory it is given. The directory is created on demand, so a store
 * pointed at a folder that does not exist yet still works. Real files on a JVM
 * temp folder; no Android APIs involved.
 */
class CrashReportStoreTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `read returns null when no report has been written`() {
        val store = CrashReportStore(temporaryFolder.newFolder("crash"))

        assertThat(store.read()).isNull()
    }

    @Test
    fun `read returns null when the directory does not exist yet`() {
        val store = CrashReportStore(File(temporaryFolder.root, "missing"))

        assertThat(store.read()).isNull()
    }

    @Test
    fun `write then read returns the same text`() {
        val store = CrashReportStore(temporaryFolder.root.resolve("crash"))

        store.write("Sonata crash report\nthread: main\n")

        assertThat(store.read()).isEqualTo("Sonata crash report\nthread: main\n")
    }

    @Test
    fun `write creates the directory on demand and stores the report as last-crash txt`() {
        val dir = temporaryFolder.root.resolve("crash")
        val store = CrashReportStore(dir)

        store.write("hello")

        assertThat(File(dir, "last-crash.txt").readText()).isEqualTo("hello")
    }

    @Test
    fun `a second write overwrites the first and leaves exactly one file behind`() {
        val dir = temporaryFolder.root.resolve("crash")
        val store = CrashReportStore(dir)

        store.write("first crash")
        store.write("second crash")

        assertThat(store.read()).isEqualTo("second crash")
        assertThat(dir.listFiles()!!.map { it.name }).containsExactly("last-crash.txt")
    }

    @Test
    fun `delete then read returns null`() {
        val store = CrashReportStore(temporaryFolder.root.resolve("crash"))
        store.write("to be removed")

        store.delete()

        assertThat(store.read()).isNull()
    }

    @Test
    fun `delete when nothing was written does not throw`() {
        val store = CrashReportStore(temporaryFolder.root.resolve("crash"))

        store.delete()

        assertThat(store.read()).isNull()
    }
}
