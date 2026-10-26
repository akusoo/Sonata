package com.fadhli.sonata.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.google.common.truth.Truth.assertThat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Test

class ReplayGainAudioProcessorTest {

    private fun processor(encoding: Int, factor: Float): ReplayGainAudioProcessor =
        ReplayGainAudioProcessor().also {
            it.factor = factor
            it.configure(AudioFormat(44100, 2, encoding))
            it.flush()
        }

    private fun run(p: ReplayGainAudioProcessor, input: ByteBuffer): ByteBuffer {
        p.queueInput(input)
        return p.output
    }

    private fun shorts(vararg v: Short): ByteBuffer =
        ByteBuffer.allocate(v.size * 2).order(ByteOrder.nativeOrder()).also { b -> v.forEach { b.putShort(it) }; b.flip() }

    @Test
    fun `16-bit samples are scaled`() {
        val out = run(processor(C.ENCODING_PCM_16BIT, 0.5f), shorts(1000, -1000))
        assertThat(out.short).isEqualTo(500.toShort())
        assertThat(out.short).isEqualTo((-500).toShort())
    }

    @Test
    fun `16-bit samples clamp to the short range`() {
        val out = run(processor(C.ENCODING_PCM_16BIT, 4f), shorts(30000, -30000))
        assertThat(out.short).isEqualTo(Short.MAX_VALUE)
        assertThat(out.short).isEqualTo(Short.MIN_VALUE)
    }

    @Test
    fun `factor 1 passes samples through unchanged`() {
        val out = run(processor(C.ENCODING_PCM_16BIT, 1f), shorts(123, -456))
        assertThat(out.short).isEqualTo(123.toShort())
        assertThat(out.short).isEqualTo((-456).toShort())
    }

    @Test
    fun `float samples are scaled`() {
        val input = ByteBuffer.allocate(8).order(ByteOrder.nativeOrder()).putFloat(0.5f).putFloat(-0.8f).also { it.flip() }
        val out = run(processor(C.ENCODING_PCM_FLOAT, 0.5f), input)
        assertThat(out.float).isWithin(1e-6f).of(0.25f)
        assertThat(out.float).isWithin(1e-6f).of(-0.4f)
    }

    @Test
    fun `other encodings leave the processor inactive`() {
        val p = ReplayGainAudioProcessor()
        p.configure(AudioFormat(44100, 2, C.ENCODING_PCM_24BIT))
        assertThat(p.isActive).isFalse()
    }
}
