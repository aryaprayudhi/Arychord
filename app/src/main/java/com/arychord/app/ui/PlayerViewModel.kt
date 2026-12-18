package com.arychord.app.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.arychord.app.ArychordApp
import com.arychord.app.audio.ChordDetector
import com.arychord.app.audio.Metronome
import com.arychord.app.data.ChordEvent
import com.arychord.app.data.ChordJson
import com.arychord.app.data.LyricsResult
import com.arychord.app.data.Net
import com.arychord.app.data.SongEntity
import com.arychord.app.music.Chords
import com.arychord.app.music.Lrc
import com.arychord.app.music.LyricLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

data class Word(val text: String, val chord: String?)
data class DisplayLine(val time: Float?, val words: List<Word>)

private val wordRegex = Regex("""\S+""")

/**
 * Menyusun baris tampilan: tiap chord diletakkan di atas kata yang sedang dinyanyikan,
 * berdasarkan posisi waktunya di dalam baris lirik (proporsional terhadap panjang baris).
 * [offsetSec] menggeser waktu lirik terhadap waktu audio.
 */
fun buildDisplay(
    lines: List<LyricLine>,
    synced: Boolean,
    events: List<ChordEvent>,
    transpose: Int,
    offsetSec: Float
): List<DisplayLine> {
    if (lines.isEmpty()) return emptyList()
    if (!synced) return lines.map { l -> DisplayLine(null, wordRegex.findAll(l.text).map { Word(it.value, null) }.toList()) }

    val ev = events.map { ChordEvent(it.t + offsetSec, Chords.transpose(it.name, transpose)) }.sortedBy { it.t }
    val out = ArrayList<DisplayLine>()
    val first = lines.first().time ?: 0f
    val intro = ev.filter { it.t < first }
    if (intro.isNotEmpty()) out += DisplayLine(0f, intro.map { Word("♪", it.name) })

    for (i in lines.indices) {
        val start = lines[i].time ?: 0f
        val next = lines.getOrNull(i + 1)?.time ?: Float.MAX_VALUE
        val text = lines[i].text
        val mine = ev.filter { it.t >= start && it.t < next }
        if (text.isBlank()) {
            out += DisplayLine(start, if (mine.isEmpty()) listOf(Word("♪", null)) else mine.map { Word("♪", it.name) })
            continue
        }
        val dur = min(next - start, 6f).coerceAtLeast(0.5f)
        val ws = wordRegex.findAll(text).toList()
        val acc = arrayOfNulls<String>(ws.size)
        for (e in mine) {
            val frac = ((e.t - start) / dur).coerceIn(0f, 1f)
            val idx = (frac * text.length).toInt().coerceIn(0, text.length - 1)
            val wi = ws.indexOfLast { it.range.first <= idx }.coerceAtLeast(0)
            acc[wi] = if (acc[wi] == null) e.name else acc[wi] + " " + e.name
        }
        out += DisplayLine(start, ws.mapIndexed { k, m -> Word(m.value, acc[k]) })
    }
    return out
}

class PlayerViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    val videoId: String = checkNotNull(handle["videoId"])
    private val dao = (app as ArychordApp).db.dao()

    var song by mutableStateOf<SongEntity?>(null)
        private set

    // Lirik
    var lines by mutableStateOf<List<LyricLine>>(emptyList())
        private set
    var lyricsSynced by mutableStateOf(false)
        private set
    var lyricsStatus by mutableStateOf("Memuat lirik…")
        private set
    var lyricsLabel by mutableStateOf("")
        private set
    var lyricResults by mutableStateOf<List<LyricsResult>>(emptyList())
        private set
    var searchingLyrics by mutableStateOf(false)
        private set

    // Chord
    var events by mutableStateOf<List<ChordEvent>>(emptyList())
        private set
    var transpose by mutableIntStateOf(0)
        private set
    var offsetMs by mutableIntStateOf(0)
        private set

    // Pemutaran
    var position by mutableFloatStateOf(0f)
        private set
    var duration by mutableFloatStateOf(0f)
    var speed by mutableFloatStateOf(1f)
        private set
    var loopA by mutableStateOf<Float?>(null)
        private set
    var loopB by mutableStateOf<Float?>(null)
        private set
    var loopOn by mutableStateOf(false)
        private set
    var playerError by mutableStateOf<String?>(null)

    // Analisis audio
    var analyzing by mutableStateOf(false)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    var analysisMsg by mutableStateOf<String?>(null)
        private set

    // Metronom
    private val metronome = Metronome()
    var metronomeOn by mutableStateOf(false)
        private set
    var bpm by mutableIntStateOf(100)
        private set

    /** Waktu pada skala lirik (waktu audio + geseran sinkron). */
    val lyricTime: Float get() = position + offsetMs / 1000f

    val display by derivedStateOf {
        buildDisplay(lines, lyricsSynced, events, transpose, offsetMs / 1000f)
    }
    val activeLine by derivedStateOf {
        val t = lyricTime
        display.indexOfLast { val dt = it.time; dt != null && dt <= t }
    }
    val currentChord by derivedStateOf {
        events.lastOrNull { it.t <= position }?.let { Chords.transpose(it.name, transpose) }
    }
    val nextChord by derivedStateOf {
        events.firstOrNull { it.t > position }?.let { Chords.transpose(it.name, transpose) }
    }

    init {
        viewModelScope.launch {
            val s = dao.get(videoId)
            song = s
            if (s != null) {
                events = ChordJson.decode(s.chordJson)
                offsetMs = s.offsetMs
                transpose = s.transpose
                if (s.lrc.isNotBlank()) setLyrics(s.lrc, s.lyricsLabel)
                else findLyrics(Net.cleanTitle(s.title), autoApply = true)
            } else {
                lyricsStatus = "Lagu tidak ditemukan di pustaka."
            }
        }
    }

    private fun persist() {
        val s = song ?: return
        val upd = s.copy(chordJson = ChordJson.encode(events), offsetMs = offsetMs, transpose = transpose)
        song = upd
        viewModelScope.launch { dao.upsert(upd) }
    }

    // --- Pemutaran -----------------------------------------------------------------------------

    /** Dipanggil dari pemutar YouTube. Mengembalikan detik tujuan bila loop harus lompat. */
    fun onPosition(sec: Float): Float? {
        position = sec
        val a = loopA
        val b = loopB
        return if (loopOn && a != null && b != null && b > a && sec >= b) a else null
    }

    fun setSpeed(v: Float) { speed = v }

    fun markLoopA() { loopA = position; if (loopB != null && loopB!! <= position) loopB = null }
    fun markLoopB() { if (loopA != null && position > loopA!!) { loopB = position; loopOn = true } }
    fun toggleLoop() { if (loopA != null && loopB != null) loopOn = !loopOn }
    fun clearLoop() { loopA = null; loopB = null; loopOn = false }

    // --- Pengaturan lagu -----------------------------------------------------------------------

    fun changeTranspose(d: Int) { transpose = (transpose + d).coerceIn(-11, 11); persist() }
    fun nudgeOffset(dMs: Int) { offsetMs = (offsetMs + dMs).coerceIn(-15000, 15000); persist() }
    fun toggleFavorite() { song = song?.let { it.copy(isFavorite = !it.isFavorite) }; persist() }

    // --- Metronom ------------------------------------------------------------------------------

    fun toggleMetronome() {
        if (metronomeOn) { metronome.stop(); metronomeOn = false }
        else { metronome.bpm = bpm; metronome.start(viewModelScope); metronomeOn = true }
    }

    fun changeBpm(d: Int) { bpm = (bpm + d).coerceIn(30, 260); metronome.bpm = bpm }

    // --- Chord ---------------------------------------------------------------------------------

    /** [shown] adalah nama chord seperti yang tampil (sudah ditranspos); disimpan dalam nada asli. */
    fun addChordAt(t: Float, shown: String) {
        val n = shown.trim()
        if (Chords.parse(n) == null) return
        val stored = Chords.transpose(n, -transpose)
        val tt = (t * 10f).roundToInt() / 10f
        events = (events + ChordEvent(tt, stored)).sortedBy { it.t }
        persist()
    }

    fun addChordHere(shown: String) = addChordAt(position, shown)
    fun removeEvent(e: ChordEvent) { events = events - e; persist() }
    fun clearEvents() { events = emptyList(); persist() }
    fun shiftChords(dSec: Float) {
        events = events.map { ChordEvent(maxOf(0f, ((it.t + dSec) * 10f).roundToInt() / 10f), it.name) }
        persist()
    }

    fun analyze(uri: Uri) {
        if (analyzing) return
        analyzing = true
        progress = 0f
        analysisMsg = null
        viewModelScope.launch {
            try {
                val res = withContext(Dispatchers.Default) {
                    ChordDetector.analyze(getApplication<Application>(), uri) { progress = it }
                }
                if (res.isEmpty()) {
                    analysisMsg = "Tidak ada chord yang terdeteksi. Pastikan file audio benar."
                } else {
                    events = res
                    persist()
                    analysisMsg = "Selesai: ${res.size} perubahan chord. Ini perkiraan — periksa dan koreksi bila perlu."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                analysisMsg = "Gagal menganalisis: ${e.message ?: "format audio tidak didukung"}"
            } finally {
                analyzing = false
            }
        }
    }

    // --- Lirik ---------------------------------------------------------------------------------

    private fun setLyrics(raw: String, label: String) {
        val synced = Lrc.parseSynced(raw)
        if (synced.isNotEmpty()) {
            lines = synced
            lyricsSynced = true
            lyricsStatus = ""
        } else {
            lines = Lrc.parsePlain(raw)
            lyricsSynced = false
            lyricsStatus = "Lirik ini tidak punya penanda waktu, jadi tidak bisa berjalan otomatis dan chord tidak bisa ditempel di atas kata. Coba cari versi lain yang bertimestamp."
        }
        lyricsLabel = label
        song = song?.copy(lrc = raw, lyricsLabel = label)
    }

    fun applyLyrics(r: LyricsResult) {
        val raw = if (r.synced.isNotBlank()) r.synced else r.plain
        if (raw.isBlank()) return
        setLyrics(raw, "${r.artist} – ${r.title}")
        persist()
    }

    /** Cari lirik di LRCLIB. [autoApply] true = langsung pakai hasil terbaik (yang bertimestamp lebih dulu). */
    fun findLyrics(query: String, autoApply: Boolean) {
        viewModelScope.launch {
            searchingLyrics = true
            if (autoApply) lyricsStatus = "Memuat lirik…"
            try {
                val res = Net.searchLyrics(query)
                lyricResults = res
                if (res.isEmpty()) {
                    if (autoApply) lyricsStatus = "Lirik tidak ditemukan. Coba cari manual dengan judul/penyanyi lain."
                } else if (autoApply) {
                    val best = res.firstOrNull { it.synced.isNotBlank() } ?: res.firstOrNull { it.plain.isNotBlank() }
                    if (best != null) applyLyrics(best)
                    else lyricsStatus = "Lirik tidak ditemukan. Coba cari manual."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (autoApply) lyricsStatus = "Gagal memuat lirik. Periksa koneksi internet lalu coba cari manual."
            } finally {
                searchingLyrics = false
            }
        }
    }

    override fun onCleared() {
        metronome.stop()
        super.onCleared()
    }
}
