package com.arychord.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** Metronom sederhana: klik dibangkitkan sendiri (tanpa file suara), ketukan 1 dari 4 lebih tinggi. */
class Metronome {
    @Volatile
    var bpm: Int = 100

    private var job: Job? = null

    val running: Boolean get() = job?.isActive == true

    fun start(scope: CoroutineScope) {
        if (running) return
        job = scope.launch(Dispatchers.Default) {
            val sr = 44100
            val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, sr))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track.play()
            var beat = 0
            try {
                while (isActive) {
                    val len = sr * 60 / bpm.coerceIn(30, 260)
                    val buf = ShortArray(len)
                    val freq = if (beat % 4 == 0) 1700.0 else 1050.0
                    val n = minOf(len, sr / 22)
                    for (i in 0 until n) {
                        val env = 1.0 - i.toDouble() / n
                        buf[i] = (sin(2 * PI * freq * i / sr) * env * 0.85 * Short.MAX_VALUE).toInt().toShort()
                    }
                    track.write(buf, 0, len) // blocking: ini yang mengatur tempo
                    beat++
                }
            } finally {
                try { track.stop() } catch (e: Exception) {}
                track.release()
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}
