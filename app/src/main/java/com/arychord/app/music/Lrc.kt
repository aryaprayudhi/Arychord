package com.arychord.app.music

data class LyricLine(val time: Float?, val text: String)

object Lrc {
    private val tag = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    /** Parse format LRC ("[01:23.45] teks"). Hasil kosong bila tidak ada timestamp. */
    fun parseSynced(lrc: String): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        for (raw in lrc.lines()) {
            val matches = tag.findAll(raw).toList()
            if (matches.isEmpty()) continue
            val text = raw.substring(matches.last().range.last + 1).trim()
            for (m in matches) {
                val min = m.groupValues[1].toInt()
                val sec = m.groupValues[2].toInt()
                val frac = m.groupValues[3]
                val f = if (frac.isEmpty()) 0f else ("0.$frac").toFloat()
                out += LyricLine(min * 60f + sec + f, text)
            }
        }
        return out.sortedBy { it.time }
    }

    fun parsePlain(text: String): List<LyricLine> =
        text.lines().map { LyricLine(null, it.trim()) }.dropWhile { it.text.isEmpty() }
}
