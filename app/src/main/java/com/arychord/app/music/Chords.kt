package com.arychord.app.music

/** Posisi jari. Urutan senar: E A D G B e (indeks 0..5). fret -1 = tidak dimainkan, 0 = senar terbuka. */
data class ChordShape(
    val name: String,
    val frets: List<Int>,
    val fingers: List<Int>,
    val baseFret: Int,
    val approx: Boolean
)

data class ParsedChord(val root: Int, val quality: String, val approx: Boolean, val bass: Int?)

object Notes {
    val SHARP = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val FLAT = listOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")
    private val base = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)

    fun parse(s: String): Int? {
        if (s.isEmpty()) return null
        val b = base[s[0].uppercaseChar()] ?: return null
        val acc = when (s.getOrNull(1)) {
            '#' -> 1
            'b' -> -1
            else -> 0
        }
        return ((b + acc) % 12 + 12) % 12
    }

    fun name(idx: Int, flat: Boolean): String = (if (flat) FLAT else SHARP)[((idx % 12) + 12) % 12]
}

object Chords {
    private val re = Regex("""^([A-Ga-g][#b]?)([^/]*)(?:/([A-Ga-g][#b]?))?$""")

    fun parse(name: String): ParsedChord? {
        val m = re.matchEntire(name.trim()) ?: return null
        val root = Notes.parse(m.groupValues[1]) ?: return null
        val bass = m.groupValues[3].takeIf { it.isNotEmpty() }?.let { Notes.parse(it) }
        val (q, approx) = normalize(m.groupValues[2])
        return ParsedChord(root, q, approx, bass)
    }

    /** Kembalikan kualitas yang punya diagram + penanda apakah itu aproksimasi. */
    private fun normalize(q: String): Pair<String, Boolean> = when (q) {
        "", "maj", "M" -> "" to false
        "m", "min", "-" -> "m" to false
        "7", "dom7" -> "7" to false
        "m7", "min7", "-7" -> "m7" to false
        "maj7", "M7", "ma7", "Δ", "Δ7" -> "maj7" to false
        "sus4", "sus" -> "sus4" to false
        "sus2" -> "sus2" to false
        "dim", "°", "o" -> "dim" to false
        "5" -> "5" to false
        else -> when {
            q.startsWith("maj") || q.startsWith("M") -> "maj7" to true
            q.startsWith("m") -> (if (q.any { it in "79" } || q.contains("11") || q.contains("13")) "m7" else "m") to true
            q.contains("sus2") -> "sus2" to true
            q.contains("sus") -> "sus4" to true
            q.contains("dim") -> "dim" to true
            q.startsWith("9") || q.startsWith("11") || q.startsWith("13") -> "7" to true
            else -> "" to true // add9, 6, aug, 2, dst -> bentuk mayor sebagai pendekatan
        }
    }

    fun transpose(name: String, semis: Int): String {
        if (semis == 0) return name
        val m = re.matchEntire(name.trim()) ?: return name
        val rootStr = m.groupValues[1]
        val r = Notes.parse(rootStr) ?: return name
        val newRoot = Notes.name(r + semis, rootStr.length == 2 && rootStr[1] == 'b')
        val bassStr = m.groupValues[3]
        val bass = if (bassStr.isEmpty()) "" else {
            val b = Notes.parse(bassStr)
            if (b == null) "/$bassStr" else "/" + Notes.name(b + semis, bassStr.length == 2 && bassStr[1] == 'b')
        }
        return newRoot + m.groupValues[2] + bass
    }

    // --- Kamus bentuk chord ------------------------------------------------------------------

    private fun o(key: String, frets: String, fingers: String) =
        key to (frets.map { if (it == 'x') -1 else it.digitToInt() } to fingers.map { it.digitToInt() })

    private val openShapes: Map<String, Pair<List<Int>, List<Int>>> = mapOf(
        o("C", "x32010", "032010"), o("D", "xx0232", "000132"), o("E", "022100", "023100"),
        o("G", "320003", "021003"), o("A", "x02220", "001230"),
        o("Am", "x02210", "002310"), o("Dm", "xx0231", "000231"), o("Em", "022000", "023000"),
        o("C7", "x32310", "032410"), o("D7", "xx0212", "000213"), o("E7", "020100", "020100"),
        o("G7", "320001", "320001"), o("A7", "x02020", "002030"), o("B7", "x21202", "021304"),
        o("Em7", "020000", "020000"), o("Am7", "x02010", "002010"), o("Dm7", "xx0211", "000211"),
        o("Cmaj7", "x32000", "032000"), o("Dmaj7", "xx0222", "000123"), o("Emaj7", "021100", "031200"),
        o("Fmaj7", "xx3210", "003210"), o("Gmaj7", "320002", "021003"), o("Amaj7", "x02120", "002130"),
        o("Dsus4", "xx0233", "000123"), o("Dsus2", "xx0230", "000120"),
        o("Asus4", "x02230", "001230"), o("Asus2", "x02200", "001200"), o("Esus4", "022200", "012300"),
        o("E5", "022xxx", "023000"), o("A5", "x022xx", "003400"), o("D5", "xx023x", "000120")
    )

    /** Bentuk yang bisa digeser: [rel] fret relatif terhadap barre, [fing] jari untuk senar yang rel > 0. */
    private class Mov(val rel: List<Int>, val fing: List<Int>)

    private val eShapes = mapOf(
        "" to Mov(listOf(0, 2, 2, 1, 0, 0), listOf(0, 3, 4, 2, 0, 0)),
        "m" to Mov(listOf(0, 2, 2, 0, 0, 0), listOf(0, 3, 4, 0, 0, 0)),
        "7" to Mov(listOf(0, 2, 0, 1, 0, 0), listOf(0, 3, 0, 2, 0, 0)),
        "m7" to Mov(listOf(0, 2, 0, 0, 0, 0), listOf(0, 3, 0, 0, 0, 0)),
        "maj7" to Mov(listOf(0, 2, 1, 1, 0, 0), listOf(0, 4, 2, 3, 0, 0)),
        "5" to Mov(listOf(0, 2, 2, -1, -1, -1), listOf(0, 3, 4, 0, 0, 0))
    )

    private val aShapes = mapOf(
        "" to Mov(listOf(-1, 0, 2, 2, 2, 0), listOf(0, 0, 2, 3, 4, 0)),
        "m" to Mov(listOf(-1, 0, 2, 2, 1, 0), listOf(0, 0, 3, 4, 2, 0)),
        "7" to Mov(listOf(-1, 0, 2, 0, 2, 0), listOf(0, 0, 3, 0, 4, 0)),
        "m7" to Mov(listOf(-1, 0, 2, 0, 1, 0), listOf(0, 0, 3, 0, 2, 0)),
        "maj7" to Mov(listOf(-1, 0, 2, 1, 2, 0), listOf(0, 0, 3, 2, 4, 0)),
        "sus4" to Mov(listOf(-1, 0, 2, 2, 3, 0), listOf(0, 0, 2, 3, 4, 0)),
        "sus2" to Mov(listOf(-1, 0, 2, 2, 0, 0), listOf(0, 0, 3, 4, 0, 0)),
        "dim" to Mov(listOf(-1, 0, 1, 2, 1, -1), listOf(0, 0, 2, 4, 3, 0)),
        "5" to Mov(listOf(-1, 0, 2, 2, -1, -1), listOf(0, 0, 3, 4, 0, 0))
    )

    private fun make(name: String, frets: List<Int>, fingers: List<Int>, approx: Boolean): ChordShape {
        val pos = frets.filter { it > 0 }
        val base = if (pos.isEmpty() || pos.max() <= 5) 1 else pos.min()
        return ChordShape(name, frets, fingers, base, approx)
    }

    private fun moved(name: String, mv: Mov, n: Int, approx: Boolean): ChordShape {
        val frets = mv.rel.map { if (it < 0) -1 else it + n }
        val fingers = mv.rel.mapIndexed { i, r -> if (r < 0) 0 else if (r == 0) 1 else mv.fing[i] }
        return make(name, frets, fingers, approx)
    }

    fun shape(name: String): ChordShape? {
        val p = parse(name) ?: return null
        openShapes[Notes.SHARP[p.root] + p.quality]?.let { (f, g) -> return make(name, f, g, p.approx) }

        val e = eShapes[p.quality]
        val a = aShapes[p.quality]
        val eN = ((p.root - 4) + 12) % 12
        val aN = ((p.root - 9) + 12) % 12
        val candE = if (e != null) (if (eN == 0) 12 else eN) else Int.MAX_VALUE
        val candA = if (a != null) (if (aN == 0) 12 else aN) else Int.MAX_VALUE
        return when {
            e != null && candE < candA -> moved(name, e, candE, p.approx)
            a != null -> moved(name, a, candA, p.approx)
            else -> null
        }
    }
}

private val STRING_NAMES = listOf("E", "A", "D", "G", "B", "e")

fun ChordShape.describe(): String {
    val played = frets.indices.filter { frets[it] >= 0 }.joinToString(" ") { STRING_NAMES[it] }
    val muted = frets.indices.filter { frets[it] < 0 }.joinToString(" ") { STRING_NAMES[it] }
    return buildString {
        append("Dimainkan: $played")
        if (muted.isNotEmpty()) append("  •  Jangan dimainkan: $muted")
        if (baseFret > 1) append("  •  Mulai dari fret $baseFret")
        if (approx) append("\n≈ Bentuk dasar (ekstensi chord disederhanakan)")
    }
}
