/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.playback.audio

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Listens to what the player sends to the speaker, so that the screen can move with it.
 *
 * The playback thread writes and the screen's thread reads. Without a lock a picture can catch a few
 * samples of the next moment, which nobody sees, and the sound never has to wait.
 *
 * The spectrum follows the meter of 1-wave (GPL-3.0).
 */
@OptIn(UnstableApi::class)
object SoundMeter : TeeAudioProcessor.AudioBufferSink {
    private const val WINDOW = 2048

    // Has to stay a power of two, with room for the delay below at 96 kHz.
    private const val RING = 32_768

    /** Sound waits about this long in the audio track before it is heard. */
    private const val DELAY_MS = 250

    /** Without new sound for this long, it is playing somewhere else, such as on a Cast device. */
    private const val SILENT_AFTER_MS = 1_000L

    private val ring = FloatArray(RING)

    @Volatile private var written = 0

    @Volatile private var lastSoundAt = 0L

    @Volatile private var sampleRate = 48_000
    private var channels = 2
    private var encoding = C.ENCODING_INVALID

    private val watchers = AtomicInteger()

    private val real = FloatArray(WINDOW)
    private val imaginary = FloatArray(WINDOW)
    private val hann = FloatArray(WINDOW) { (0.5 - 0.5 * cos(2 * PI * it / WINDOW)).toFloat() }

    val hasSound: Boolean
        get() = SystemClock.elapsedRealtime() - lastSoundAt < SILENT_AFTER_MS

    /** Nothing is copied while nobody watches. Every call needs an [unwatch]. */
    fun watch() {
        watchers.incrementAndGet()
    }

    fun unwatch() {
        watchers.decrementAndGet()
    }

    /** Gives the player a moment to deliver its first sound before [hasSound] turns false. */
    fun expectSound() {
        lastSoundAt = SystemClock.elapsedRealtime()
    }

    override fun flush(
        sampleRateHz: Int,
        channelCount: Int,
        encoding: Int,
    ) {
        sampleRate = sampleRateHz
        channels = channelCount
        this.encoding = encoding
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (watchers.get() <= 0 || channels <= 0) return
        buffer.order(ByteOrder.nativeOrder())
        var at = written
        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                val frames = buffer.remaining() / (2 * channels)
                repeat(frames) {
                    var sum = 0f
                    repeat(channels) { sum += buffer.getShort() / 32_768f }
                    ring[at] = sum / channels
                    at = (at + 1) and (RING - 1)
                }
            }

            C.ENCODING_PCM_FLOAT -> {
                val frames = buffer.remaining() / (4 * channels)
                repeat(frames) {
                    var sum = 0f
                    repeat(channels) { sum += buffer.getFloat() }
                    ring[at] = sum / channels
                    at = (at + 1) and (RING - 1)
                }
            }

            else -> return
        }
        written = at
        lastSoundAt = SystemClock.elapsedRealtime()
    }

    /** Fills [out] with levels from 0 to 1, low tones first. Only for the screen's thread. */
    fun readBands(out: FloatArray) {
        val rate = sampleRate
        val from = written - WINDOW - (rate * DELAY_MS / 1000).coerceAtMost(RING - 2 * WINDOW)
        for (i in 0 until WINDOW) {
            real[i] = ring[(from + i) and (RING - 1)] * hann[i]
            imaginary[i] = 0f
        }
        transform(real, imaginary)

        var low = 1
        for (i in out.indices) {
            val hz = 40.0 * 350.0.pow((i + 1.0) / out.size)
            val high = max(low + 1, (hz * WINDOW / rate).toInt().coerceAtMost(WINDOW / 2 - 1))
            var power = 0f
            for (bin in low until high) {
                power = max(power, real[bin] * real[bin] + imaginary[bin] * imaginary[bin])
            }
            low = high.coerceAtMost(WINDOW / 2 - 2)
            // High tones carry less energy, so they are lifted a little.
            val decibels = 10 * log10(power / (WINDOW * WINDOW / 16f) + 1e-9f) + i * 14f / out.size
            out[i] = ((decibels + 56) / 56).coerceIn(0f, 1f)
        }
    }

    /** Fast Fourier transform in place. The size has to be a power of two. */
    private fun transform(
        re: FloatArray,
        im: FloatArray,
    ) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j or bit
            if (i < j) {
                val r = re[i]
                re[i] = re[j]
                re[j] = r
                val m = im[i]
                im[i] = im[j]
                im[j] = m
            }
        }
        var length = 2
        while (length <= n) {
            val half = length / 2
            val stepRe = cos(-2 * PI / length).toFloat()
            val stepIm = sin(-2 * PI / length).toFloat()
            for (start in 0 until n step length) {
                var turnRe = 1f
                var turnIm = 0f
                for (k in start until start + half) {
                    val r = re[k + half] * turnRe - im[k + half] * turnIm
                    val m = re[k + half] * turnIm + im[k + half] * turnRe
                    re[k + half] = re[k] - r
                    im[k + half] = im[k] - m
                    re[k] += r
                    im[k] += m
                    val next = turnRe * stepRe - turnIm * stepIm
                    turnIm = turnRe * stepIm + turnIm * stepRe
                    turnRe = next
                }
            }
            length = length shl 1
        }
    }
}
