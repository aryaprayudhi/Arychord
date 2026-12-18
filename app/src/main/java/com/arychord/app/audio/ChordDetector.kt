package com.arychord.app.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.arychord.app.data.ChordEvent
import com.arychord.app.music.Notes
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pengenal chord dari file audio LOKAL (mp3/m4a/wav/ogg/flac yang dipilih pengguna):
 *  1. decode ke PCM (MediaCodec) -> mono, diturunkan ke ~12 kHz
 *  2. FFT berjendela Hann -> chromagram 12 nada
 *  3. cocokkan dengan templat triad mayor/minor (cosine similarity)
 *  4. Viterbi supaya chord tidak "berkedip"
 * Ini heuristik: akurat untuk lagu dengan chord jelas, kurang untuk musik padat / 7th / sus.
 */
object ChordDetector {
    private const val N = 8192
    private const val HOP = 4096
    private const val SWITCH_PENALTY = 0.25
    private const val NO_CHORD_SCORE = 0.2

    private class FloatBuf {
        var a = FloatArray(1 shl 20)
        var n = 0
        fun add(v: Float) {
            if (n == a.size) a = a.copyOf(n * 2)
            a[n++] = v
        }
    }

    private class Pcm(val data: FloatArray, val size: Int, val sampleRate: Int)

    fun analyze(ctx: Context, uri: Uri, onProgress: (Float) -> Unit): List<ChordEvent> {
        val pcm = decode(ctx, uri, onProgress)
        onProgress(0.5f)
        return detect(pcm, onProgress)
    }

    // --- 1. Decode -------------------------------------------------------------------------

    private fun decode(ctx: Context, uri: Uri, onProgress: (Float) -> Unit): Pcm {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            ex.setDataSource(ctx, uri, null)
            var idx = -1
            var fmt: MediaFormat? = null
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    idx = i; fmt = f; break
                }
            }
            if (idx < 0 || fmt == null) throw IllegalArgumentException("File ini bukan audio yang bisa dibaca.")
            ex.selectTrack(idx)
            val mime = fmt.getString(MediaFormat.KEY_MIME)!!
            val durationUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(fmt, null, null, 0)
            codec.start()

            var channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var sr = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var factor = max(1, sr / 12000)
            var floatPcm = false

            val out = FloatBuf()
            var acc = 0f
            var accN = 0
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val maxOut = 12000L * 60 * 10 // batasi 10 menit

            while (!outputDone) {
                if (!inputDone) {
                    val ii = codec.dequeueInputBuffer(10_000)
                    if (ii >= 0) {
                        val buf = codec.getInputBuffer(ii)!!
                        val sz = ex.readSampleData(buf, 0)
                        if (sz < 0) {
                            codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(ii, 0, sz, ex.sampleTime, 0)
                            if (durationUs > 0) onProgress((0.5f * ex.sampleTime / durationUs).coerceIn(0f, 0.5f))
                            ex.advance()
                        }
                    }
                }
                val oi = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    oi >= 0 -> {
                        val ob = codec.getOutputBuffer(oi)!!
                        ob.order(ByteOrder.nativeOrder())
                        ob.position(info.offset)
                        ob.limit(info.offset + info.size)
                        val frames: Int
                        if (floatPcm) {
                            val fb = ob.asFloatBuffer()
                            frames = fb.remaining() / channels
                            for (f in 0 until frames) {
                                var s = 0f
                                for (c in 0 until channels) s += fb.get()
                                acc += s / channels; accN++
                                if (accN == factor) { out.add(acc / factor); acc = 0f; accN = 0 }
                            }
                        } else {
                            val sb = ob.asShortBuffer()
                            frames = sb.remaining() / channels
                            for (f in 0 until frames) {
                                var s = 0
                                for (c in 0 until channels) s += sb.get()
                                acc += s / (channels * 32768f); accN++
                                if (accN == factor) { out.add(acc / factor); acc = 0f; accN = 0 }
                            }
                        }
                        codec.releaseOutputBuffer(oi, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                        if (out.n >= maxOut) outputDone = true
                    }
                    oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val nf = codec.outputFormat
                        channels = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        sr = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        factor = max(1, sr / 12000)
                        floatPcm = nf.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            nf.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    }
                }
            }
            return Pcm(out.a, out.n, sr / factor)
        } finally {
            try { codec?.stop() } catch (e: Exception) {}
            try { codec?.release() } catch (e: Exception) {}
            ex.release()
        }
    }

    // --- 2-4. Analisis ---------------------------------------------------------------------

    private val templates: Array<DoubleArray> = Array(25) { s ->
        val t = DoubleArray(12)
        if (s < 24) {
            val root = s % 12
            val minor = s >= 12
            t[root] = 1.0
            t[(root + if (minor) 3 else 4) % 12] = 0.9
            t[(root + 7) % 12] = 0.8
            val norm = sqrt(t.sumOf { it * it })
            for (i in 0 until 12) t[i] /= norm
        }
        t // indeks 24 = "tidak ada chord" (semua nol)
    }

    private fun stateName(s: Int): String =
        Notes.SHARP[s % 12] + if (s >= 12) "m" else ""

    private fun detect(pcm: Pcm, onProgress: (Float) -> Unit): List<ChordEvent> {
        val sr = pcm.sampleRate
        val x = pcm.data
        val frames = (pcm.size - N) / HOP + 1
        if (frames <= 0) throw IllegalArgumentException("Audio terlalu pendek untuk dianalisis.")

        val window = DoubleArray(N) { 0.5 - 0.5 * cos(2 * PI * it / (N - 1)) }
        val kMin = ceil(65.0 * N / sr).toInt()
        val kMax = min(N / 2 - 1, floor(2000.0 * N / sr).toInt())
        val pc = IntArray(kMax + 1) { k ->
            if (k < kMin) 0 else {
                val freq = k.toDouble() * sr / N
                val midi = 69 + 12 * (ln(freq / 440.0) / ln(2.0))
                ((midi.roundToInt() % 12) + 12) % 12
            }
        }

        val chroma = Array(frames) { DoubleArray(12) }
        val energy = DoubleArray(frames)
        val re = DoubleArray(N)
        val im = DoubleArray(N)
        for (f in 0 until frames) {
            val off = f * HOP
            for (i in 0 until N) { re[i] = x[off + i] * window[i]; im[i] = 0.0 }
            fft(re, im)
            var total = 0.0
            for (k in kMin..kMax) {
                val mag = sqrt(re[k] * re[k] + im[k] * im[k])
                total += mag
                chroma[f][pc[k]] += sqrt(mag)
            }
            energy[f] = total
            val norm = sqrt(chroma[f].sumOf { it * it })
            if (norm > 0) for (i in 0 until 12) chroma[f][i] /= norm
            if (f % 20 == 0) onProgress(0.5f + 0.5f * f / frames)
        }

        val maxE = energy.max()
        val S = 25
        val delta = Array(frames) { DoubleArray(S) }
        val back = Array(frames) { IntArray(S) }
        fun emit(f: Int, s: Int): Double {
            if (energy[f] < 0.05 * maxE) return if (s == 24) 1.0 else 0.0
            if (s == 24) return NO_CHORD_SCORE
            var d = 0.0
            for (i in 0 until 12) d += chroma[f][i] * templates[s][i]
            return d
        }
        for (s in 0 until S) delta[0][s] = emit(0, s)
        for (f in 1 until frames) {
            for (s in 0 until S) {
                var best = Double.NEGATIVE_INFINITY
                var arg = 0
                for (p in 0 until S) {
                    val v = delta[f - 1][p] - if (p == s) 0.0 else SWITCH_PENALTY
                    if (v > best) { best = v; arg = p }
                }
                delta[f][s] = best + emit(f, s)
                back[f][s] = arg
            }
        }
        val path = IntArray(frames)
        var cur = 0
        for (s in 1 until S) if (delta[frames - 1][s] > delta[frames - 1][cur]) cur = s
        for (f in frames - 1 downTo 0) {
            path[f] = cur
            cur = back[f][cur]
        }

        val events = mutableListOf<ChordEvent>()
        var last = -1
        for (f in 0 until frames) {
            if (path[f] != last) {
                last = path[f]
                if (last != 24) {
                    val t = (f * HOP + N / 3).toFloat() / sr
                    val rounded = (t * 10f).roundToInt() / 10f
                    events += ChordEvent(if (events.isEmpty()) max(0f, rounded - 0.3f) else rounded, stateName(last))
                }
            }
        }
        return events
    }

    /** FFT radix-2 in-place. */
    private fun fft(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2 * PI / len
            val wr = cos(ang)
            val wi = sin(ang)
            val half = len / 2
            var i = 0
            while (i < n) {
                var cr = 1.0
                var ci = 0.0
                for (k in 0 until half) {
                    val a = i + k
                    val b = a + half
                    val vr = re[b] * cr - im[b] * ci
                    val vi = re[b] * ci + im[b] * cr
                    re[b] = re[a] - vr; im[b] = im[a] - vi
                    re[a] += vr; im[a] += vi
                    val ncr = cr * wr - ci * wi
                    ci = cr * wi + ci * wr
                    cr = ncr
                }
                i += len
            }
            len = len shl 1
        }
    }
}
