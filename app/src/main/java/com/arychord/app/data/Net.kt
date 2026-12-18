package com.arychord.app.data

import android.text.Html
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class VideoItem(val id: String, val title: String, val channel: String, val thumb: String)

data class LyricsResult(
    val id: Long,
    val title: String,
    val artist: String,
    val synced: String,
    val plain: String,
    val duration: Double
)

/**
 * Semua akses jaringan ada di sini, dipisah per layanan:
 *  - YouTube Data API v3  (cari video, butuh API key milik pengguna, gratis)
 *  - YouTube oEmbed       (judul dari link, tanpa key)
 *  - LRCLIB               (lirik bertimestamp, gratis, tanpa key)
 */
object Net {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun JSONObject.str(k: String): String = if (isNull(k)) "" else optString(k, "")

    private fun httpGet(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "ARYCHORD/1.0 (Android; gratis, tanpa iklan)")
        try {
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("HTTP $code: ${body.take(600)}")
            return body
        } finally {
            c.disconnect()
        }
    }

    private fun decodeHtml(s: String): String =
        Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString()

    suspend fun searchYouTube(query: String, key: String): List<VideoItem> = withContext(Dispatchers.IO) {
        val url = "https://www.googleapis.com/youtube/v3/search?part=snippet&type=video" +
            "&videoEmbeddable=true&maxResults=25&q=${enc(query)}&key=${enc(key)}"
        val items = JSONObject(httpGet(url)).optJSONArray("items") ?: JSONArray()
        (0 until items.length()).mapNotNull { i ->
            val o = items.getJSONObject(i)
            val id = o.optJSONObject("id")?.str("videoId").orEmpty()
            if (id.isEmpty()) {
                null
            } else {
                val sn = o.getJSONObject("snippet")
                val thumb = sn.optJSONObject("thumbnails")?.optJSONObject("medium")?.str("url").orEmpty()
                VideoItem(
                    id = id,
                    title = decodeHtml(sn.str("title")),
                    channel = decodeHtml(sn.str("channelTitle")),
                    thumb = thumb.ifEmpty { "https://i.ytimg.com/vi/$id/mqdefault.jpg" }
                )
            }
        }
    }

    /** Info dasar video dari link (tanpa API key). */
    suspend fun videoInfo(id: String): VideoItem? = withContext(Dispatchers.IO) {
        try {
            val watch = enc("https://www.youtube.com/watch?v=$id")
            val j = JSONObject(httpGet("https://www.youtube.com/oembed?format=json&url=$watch"))
            VideoItem(id, j.str("title"), j.str("author_name"), "https://i.ytimg.com/vi/$id/mqdefault.jpg")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    suspend fun searchLyrics(query: String): List<LyricsResult> = withContext(Dispatchers.IO) {
        val arr = JSONArray(httpGet("https://lrclib.net/api/search?q=${enc(query)}"))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            LyricsResult(
                id = o.optLong("id"),
                title = o.str("trackName"),
                artist = o.str("artistName"),
                synced = o.str("syncedLyrics"),
                plain = o.str("plainLyrics"),
                duration = o.optDouble("duration", 0.0)
            )
        }
    }

    private val idRegex = Regex("""(?:youtu\.be/|[?&]v=|/embed/|/shorts/|/live/)([A-Za-z0-9_-]{11})""")

    fun extractVideoId(text: String): String? = idRegex.find(text)?.groupValues?.get(1)

    /** "Artist - Judul (Official Video) [HD]" -> "Artist Judul" untuk pencarian lirik. */
    fun cleanTitle(title: String): String =
        title
            .replace(Regex("""\(.*?\)|\[.*?]|【.*?】"""), " ")
            .replace(Regex("""(?i)\b(ft|feat)\b\.?.*$"""), " ")
            .replace(Regex("""(?i)\b(official|music video|video|lyrics?|lirik|audio|mv|hd|4k|chord|kunci gitar)\b"""), " ")
            .replace(Regex("""[|"“”]"""), " ")
            .replace(" - ", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
}
