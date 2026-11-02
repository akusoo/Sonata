package com.fadhli.sonata.data.crash

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Keeps exactly one crash report, `last-crash.txt`, in [dir]. Pure file I/O; synchronous on purpose. */
open class CrashReportStore(private val dir: File) {

    private val file get() = File(dir, FILE_NAME)

    /** Writes via a temp file and rename, so a half-written report is never read. Overwrites any earlier report. */
    open fun write(text: String) {
        dir.mkdirs()
        val tmp = File(dir, "$FILE_NAME.tmp")
        tmp.writeText(text)
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /** The stored report, or null when there is none. */
    open fun read(): String? = file.takeIf { it.isFile }?.readText()

    open fun delete() {
        file.delete()
    }

    private companion object {
        const val FILE_NAME = "last-crash.txt"
    }
}
