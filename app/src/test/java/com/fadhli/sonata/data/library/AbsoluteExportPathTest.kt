package com.fadhli.sonata.data.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * [absoluteExportPath] (i55-a): the absolute path an exported `.m3u` line carries. A non-blank MediaStore
 * DATA path wins unchanged; otherwise the path is built from the emulated volume, the folder and the file name.
 */
class AbsoluteExportPathTest {

    @Test
    fun `a non-blank DATA path is used unchanged`() {
        assertThat(absoluteExportPath("/storage/1A2B-3C4D/Music/Rec/a.mp3", "Music/Rec/", "a.mp3"))
            .isEqualTo("/storage/1A2B-3C4D/Music/Rec/a.mp3")
    }

    @Test
    fun `DATA wins over folder and file name even when they disagree`() {
        assertThat(absoluteExportPath("/storage/emulated/0/Other/x.mp3", "Music/", "a.mp3"))
            .isEqualTo("/storage/emulated/0/Other/x.mp3")
    }

    @Test
    fun `an empty DATA path is built from the emulated volume, folder and file name`() {
        assertThat(absoluteExportPath("", "Music/Rec/", "a.mp3")).isEqualTo("/storage/emulated/0/Music/Rec/a.mp3")
    }

    @Test
    fun `a whitespace-only DATA path counts as blank`() {
        assertThat(absoluteExportPath("   ", "Music/", "a.mp3")).isEqualTo("/storage/emulated/0/Music/a.mp3")
    }

    @Test
    fun `a track in the storage root has no folder segment`() {
        assertThat(absoluteExportPath("", "", "a.mp3")).isEqualTo("/storage/emulated/0/a.mp3")
    }
}
