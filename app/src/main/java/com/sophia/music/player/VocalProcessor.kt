package com.sophia.music.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Sophia Sing: vocal reduction / karaoke mode.
 *
 * For stereo, output = (left − right) / 2. Vocals are almost always panned to
 * the centre, so they cancel; everything panned left or right survives.
 * For mono there's nothing to cancel, so it passes through untouched.
 *
 * An optional high-pass on the centre (the part that gets removed) keeps kick
 * drum and bass guitar — they're centred too, so L−R would strip them. The
 * amount dial controls how much centre to strip: 0 = off, 1 = full L−R.
 */
@UnstableApi
class VocalProcessor : BaseAudioProcessor() {

    /** How much centre to strip, 0 (off) .. 1 (full karaoke). */
    @Volatile var amount: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            dirty = true
        }

    @Volatile private var dirty = true
    private var sampleRate = 44_100
    private var channels = 2
    private var hp: Array<Biquad> = emptyArray()

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        sampleRate = inputAudioFormat.sampleRate
        channels = inputAudioFormat.channelCount
        hp = Array(channels) { Biquad() }
        dirty = true
    }

    override fun onReset() {
        hp = emptyArray()
    }

    private fun retune() {
        // High-pass at 120 Hz on the centre, so bass and kick survive the cut
        for (ch in 0 until channels) hp[ch].highPass(sampleRate, 120.0)
        dirty = false
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0 || amount == 0f) {
            if (amount == 0f) return // pass through untouched
        }
        if (dirty && channels > 0) retune()
        val out = replaceOutputBuffer(bytes)
        val input = inputBuffer.order(ByteOrder.nativeOrder())
        val float = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        out.order(ByteOrder.nativeOrder())
        val sampleBytes = if (float) 4 else 2
        val frameBytes = sampleBytes * channels
        val frame = DoubleArray(channels)
        if (channels >= 2 && amount > 0f) {
            val a = amount.toDouble()
            while (input.remaining() >= frameBytes) {
                var l = if (float) input.float.toDouble() else input.short / 32768.0
                input.remaining() // advance is done by reads below
                var r = if (float) input.float.toDouble() else input.short / 32768.0
                // Centre = (L+R)/2; side = (L-R)/2. Strip centre by 'amount'.
                val centre = (l + r) / 2
                val side = (l - r) / 2
                val stripped = hp[0].process(centre) // bass-preserving centre
                l = side + stripped * (1.0 - a)
                r = side + stripped * (1.0 - a)
                frame[0] = l
                frame[1] = r
                for (x in frame) {
                    if (float) out.putFloat(x.coerceIn(-1.0, 1.0).toFloat())
                    else out.putShort((x * 32768.0).coerceIn(-32768.0, 32767.0).toInt().toShort())
                }
            }
        } else {
            while (input.remaining() >= frameBytes) {
                for (ch in 0 until channels) {
                    var x = if (float) input.float.toDouble() else input.short / 32768.0
                    frame[ch] = x
                }
                for (x in frame) {
                    if (float) out.putFloat(x.coerceIn(-1.0, 1.0).toFloat())
                    else out.putShort((x * 32768.0).coerceIn(-32768.0, 32767.0).toInt().toShort())
                }
            }
        }
        // Leftover partial frame passes through
        while (input.remaining() >= sampleBytes) {
            if (float) out.putFloat(input.float) else out.putShort(input.short)
        }
        out.flip()
    }

    companion object {
        /** 120 Hz high-pass keeps kick and bass out of the vocal cut. */
        private class Biquad {
            private var b0 = 1.0
            private var b1 = 0.0
            private var b2 = 0.0
            private var a1 = 0.0
            private var a2 = 0.0
            private var z1 = 0.0
            private var z2 = 0.0

            fun process(x: Double): Double {
                val y = b0 * x + z1
                z1 = b1 * x - a1 * y + z2
                z2 = b2 * x - a2 * y
                return y
            }

            fun highPass(rate: Int, hz: Double) {
                val w = 2 * PI * hz.coerceAtMost(rate * 0.45) / rate
                val cw = cos(w)
                val sw = sin(w)
                val alpha = sw / 2 * Math.sqrt(2.0)
                val a0 = 1 + alpha
                b0 = (1 + cw) / 2 / a0
                b1 = -(1 + cw) / a0
                b2 = (1 + cw) / 2 / a0
                a1 = -2 * cw / a0
                a2 = (1 - alpha) / a0
            }
        }
    }
}
