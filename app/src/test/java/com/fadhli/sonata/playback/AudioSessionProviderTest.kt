package com.fadhli.sonata.playback

import androidx.media3.common.C
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Test

/**
 * Covers the process-scoped audio session id holder (i16). The real generator is
 * `AudioManager.generateAudioSessionId()`; these tests inject a fake one so the caching
 * behaviour is what's under test, not the platform.
 */
class AudioSessionProviderTest {

    @Test
    fun `returns the same id on repeated calls`() {
        // If the holder re-asked the generator, the second and third values would differ.
        val generate = mockk<() -> Int>()
        every { generate() } returnsMany listOf(4242, 9999, 1111)
        val provider = AudioSessionProvider(generate)

        val first = provider.audioSessionId()
        val second = provider.audioSessionId()
        val third = provider.audioSessionId()

        assertThat(first).isEqualTo(4242)
        assertThat(second).isEqualTo(first)
        assertThat(third).isEqualTo(first)
        verify(exactly = 1) { generate() }
    }

    @Test
    fun `handed-out id is never AUDIO_SESSION_ID_UNSET`() {
        val generate = mockk<() -> Int>()
        every { generate() } returns 7
        val provider = AudioSessionProvider(generate)

        assertThat(provider.audioSessionId()).isNotEqualTo(C.AUDIO_SESSION_ID_UNSET)
    }

    @Test
    fun `an UNSET generation is never handed out, and the next valid id is cached`() {
        // A failed generation (UNSET) must not become the process's session id. The next valid
        // id is what callers get, and it is then reused without asking the generator again.
        val generate = mockk<() -> Int>()
        every { generate() } returnsMany listOf(C.AUDIO_SESSION_ID_UNSET, 55)
        val provider = AudioSessionProvider(generate)

        val first = provider.audioSessionId()
        val second = provider.audioSessionId()

        assertThat(first).isNotEqualTo(C.AUDIO_SESSION_ID_UNSET)
        assertThat(first).isEqualTo(55)
        assertThat(second).isEqualTo(55)
        verify(exactly = 2) { generate() }
    }
}
