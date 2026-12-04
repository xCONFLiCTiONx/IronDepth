package com.xfalloutbunker.irondepth.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEngine {
    @Volatile
    var enabled: Boolean = true
    private val scope = CoroutineScope(Dispatchers.Default)
    private val sampleRate = 22050

    fun playClick() = playTone(freqStart = 520f, freqEnd = 360f, durationMs = 45, volume = 0.16f)
    fun playCollect() = playArpeggio(listOf(587f, 880f, 1175f), stepMs = 55, volume = 0.22f)
    fun playBuild() = playTone(freqStart = 180f, freqEnd = 95f, durationMs = 150, volume = 0.26f)
    fun playLevelUp() = playArpeggio(listOf(523f, 659f, 784f, 1046f), stepMs = 70, volume = 0.24f)
    fun playAlarm() = playArpeggio(listOf(640f, 440f, 640f, 440f), stepMs = 110, volume = 0.24f)
    fun playCrate() = playArpeggio(listOf(440f, 554f, 659f, 880f, 1108f), stepMs = 65, volume = 0.25f)

    private fun playTone(freqStart: Float, freqEnd: Float, durationMs: Int, volume: Float) {
        if (!enabled) return
        scope.launch {
            runCatching {
                val count = (sampleRate * durationMs) / 1000
                val samples = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val t = i.toFloat() / count.coerceAtLeast(1)
                    val freq = freqStart + (freqEnd - freqStart) * t
                    val env = exp(-t * 4.5f) * (1f - t * 0.2f)
                    phase += 2.0 * PI * freq / sampleRate
                    val v = (sin(phase) * env * volume * Short.MAX_VALUE).toInt()
                    samples[i] = v.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                emitPcm(samples)
            }
        }
    }

    private fun playArpeggio(freqs: List<Float>, stepMs: Int, volume: Float) {
        if (!enabled) return
        scope.launch {
            runCatching {
                val stepSamples = (sampleRate * stepMs) / 1000
                val total = stepSamples * freqs.size
                val samples = ShortArray(total)
                var phase = 0.0
                for (n in freqs.indices) {
                    val f = freqs[n]
                    for (i in 0 until stepSamples) {
                        val t = i.toFloat() / stepSamples.coerceAtLeast(1)
                        val env = exp(-t * 3.0f)
                        phase += 2.0 * PI * f / sampleRate
                        val v = (sin(phase) * env * volume * Short.MAX_VALUE).toInt()
                        samples[n * stepSamples + i] =
                            v.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                }
                emitPcm(samples)
            }
        }
    }

    private fun emitPcm(samples: ShortArray) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(samples.size * 2)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(samples, 0, samples.size)
        track.play()
        val sleepMs = (samples.size * 1000L / sampleRate) + 40L
        Thread.sleep(sleepMs)
        track.stop()
        track.release()
    }
}
