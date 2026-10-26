package com.fadhli.sonata.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * Multiplies PCM samples by [factor] (ReplayGain, i49-a). Active for 16-bit and float PCM only; any
 * other encoding makes it inactive so the sink passes audio through untouched.
 *
 * Threading: [factor] is written from the main thread and read on the playback thread, so it is a
 * plain `@Volatile` field. No locks in the audio path.
 */
@OptIn(UnstableApi::class)
class ReplayGainAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var factor: Float = 1.0f

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioFormat.NOT_SET
        }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val gain = factor
        val output = replaceOutputBuffer(remaining)
        if (gain == 1.0f) {
            output.put(inputBuffer)
        } else if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            while (inputBuffer.remaining() >= 4) output.putFloat(inputBuffer.getFloat() * gain)
        } else {
            while (inputBuffer.remaining() >= 2) {
                val scaled = Math.round(inputBuffer.getShort() * gain)
                output.putShort(scaled.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            }
        }
        output.flip()
    }
}
