package io.github.figrov.tictactoe.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import io.github.figrov.tictactoe.domain.audio.SoundEvent
import io.github.figrov.tictactoe.domain.audio.SoundPlayer
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

/**
 * FEAT-09 (SPEC §7.1): production-плеер тонов — PCM генерируется кодом через AudioTrack.
 * Внешние аудиофайлы (.mp3/.wav) НЕ используются и не добавляются в ресурсы.
 *
 * Каждый тон — синусоида с ADSR-огибающей (плавно, без щелчков); «свуш» — затухающий
 * шум с.lowpass-сглаживанием; аккорды/фанфары — суммы/последовательности тонов.
 * Любая ошибка аудиоустройства гасится вызывающей стороной (SoundManager.play).
 *
 * FEAT-10 (SPEC §5.4): единый executor (SingleThreadExecutor) вместо нового
 * Thread на каждый звук — без джангла потоков при серии кликов; AudioTrack строится через
 * [AudioTrack.Builder] (API 26+, minSdk проекта = 26), deprecated-конструктор не используется.
 * 
 * FEAT-15 (SPEC §3.3): executor — ЛЕНИВЫЙ СИНГЛТОН в companion object, переиспользуется
 * для всех звуков и всех recreated-инстансов (поворот экрана не плодит новые потоки).
 */
class AndroidSoundPlayer : SoundPlayer {

    override fun play(event: SoundEvent) {
        val sampleRate = SAMPLE_RATE
        // Каждый звук — короткая буферизация в background-потоке единого executor'а,
        // чтобы не блокировать UI и не плодить потоки на каждый клик
        val samples: DoubleArray = when (event) {
            SoundEvent.CLICK_X -> sineTone(TONE_X_HZ, CLICK_MS, sampleRate)
            SoundEvent.CLICK_O -> sineTone(TONE_O_HZ, CLICK_MS, sampleRate)
            SoundEvent.VANISH_SWOOSH -> swoosh(VANISH_MS, sampleRate)
            SoundEvent.LEVEL_WIN -> chord(winChordHz(), WIN_MS, sampleRate)
            SoundEvent.LIFE_LOSS -> chord(lossChordHz(), LOSS_MS, sampleRate)
            SoundEvent.GAME_LOSS -> chord(gameLossChordHz(), GAME_LOSS_MS, sampleRate)
            SoundEvent.L7_FINALE -> fanfare(sampleRate)
        }
        executor.execute {
            runCatching {
                val minBuffer = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                // FEAT-10 (SPEC §5.4): AudioTrack.Builder вместо deprecated-конструктора
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuffer, samples.size * 2))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                try {
                    val pcm = ShortArray(samples.size) { i ->
                        (samples[i] * Short.MAX_VALUE).toInt().coerceIn(-Short.MAX_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    // Даём буферу доиграть до конца (короткие тоны)
                    Thread.sleep((samples.size * 1000L / sampleRate) + 60L)
                } finally {
                    runCatching { track.stop(); track.release() }
                }
            }
        }
    }

    private fun sineTone(freqHz: Double, durationMs: Int, sampleRate: Int): DoubleArray {
        val n = sampleRate * durationMs / 1000
        return DoubleArray(n) { i ->
            val t = i.toDouble() / sampleRate
            sineToneSample(t, freqHz, n, i)
        }
    }

    private fun sineToneSample(t: Double, freqHz: Double, total: Int, index: Int): Double {
        val envelope = envelope(index, total)
        return sin(2.0 * PI * freqHz * t) * envelope * AMPLITUDE
    }

    /** Плавно нарастающая/затухающая огибающая — без щелчков на краях (game feel). */
    private fun envelope(index: Int, total: Int): Double {
        val attack = (total * 0.08).toInt().coerceAtLeast(1)
        val release = (total * 0.35).toInt().coerceAtLeast(1)
        return when {
            index < attack -> index.toDouble() / attack
            index > total - release -> (total - index).toDouble() / release
            else -> 1.0
        }
    }

    private fun chord(freqs: DoubleArray, durationMs: Int, sampleRate: Int): DoubleArray {
        val n = sampleRate * durationMs / 1000
        return DoubleArray(n) { i ->
            val t = i.toDouble() / sampleRate
            var v = 0.0
            for (f in freqs) v += sin(2.0 * PI * f * t)
            v / freqs.size * envelope(i, n) * AMPLITUDE
        }
    }

    /** Мягкий «свуш»: затухающий шум со сглаживанием (эмуляция low-pass). */
    private fun swoosh(durationMs: Int, sampleRate: Int): DoubleArray {
        val n = sampleRate * durationMs / 1000
        var last = 0.0
        return DoubleArray(n) { i ->
            val noise = (Math.random() * 2.0 - 1.0)
            last = last * 0.82 + noise * 0.18 // low-pass
            val fade = 1.0 - i.toDouble() / n // линейный fade-out
            last * fade * AMPLITUDE * 0.8
        }
    }

    /** Фанфары L7: восходящая последовательность мажорных тонов. */
    private fun fanfare(sampleRate: Int): DoubleArray {
        val noteMs = 140
        val tones = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
        val total = sampleRate * noteMs * tones.size / 1000
        val out = DoubleArray(total)
        tones.forEachIndexed { idx, freq ->
            val start = idx * sampleRate * noteMs / 1000
            val n = sampleRate * noteMs / 1000
            for (i in 0 until n) {
                if (start + i >= total) break
                val t = i.toDouble() / sampleRate
                val env = envelope(i, n)
                out[start + i] += sin(2.0 * PI * freq * t) * env * AMPLITUDE
                // Суб-октава для «масштабности»
                out[start + i] += sin(2.0 * PI * freq / 2 * t) * env * AMPLITUDE * 0.4
            }
        }
        return out
    }

    private fun winChordHz() = doubleArrayOf(523.25, 659.25, 783.99) // C5-E5-G5 мажор
    private fun lossChordHz() = doubleArrayOf(415.30, 440.00) // минорный диссонанс (G#4+A4)
    private fun gameLossChordHz() = doubleArrayOf(311.13, 329.63, 349.23) // тяжёлый минор

    companion object {
        // FEAT-15 (SPEC §3.3, AC-15-05): ЛЕНИВЫЙ СИНГЛТОН executor'а — создаётся один раз на
        // процесс и переиспользуется всеми инстансами (поворот экрана НЕ плодит потоки
        // «sound-player»: новый AndroidSoundPlayer берёт тот же executor).
        private val executor: ExecutorService by lazy {
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "sound-player").apply { isDaemon = true }
            }
        }

        private const val SAMPLE_RATE = 22050
        private const val AMPLITUDE = 0.35
        private const val TONE_X_HZ = 440.0
        private const val TONE_O_HZ = 523.25
        private const val CLICK_MS = 90
        private const val VANISH_MS = 260
        private const val WIN_MS = 450
        private const val LOSS_MS = 400
        private const val GAME_LOSS_MS = 650
    }
}