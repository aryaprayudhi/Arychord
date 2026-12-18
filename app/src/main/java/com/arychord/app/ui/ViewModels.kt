package com.arychord.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arychord.app.ArychordApp
import com.arychord.app.data.Net
import com.arychord.app.data.SearchEntity
import com.arychord.app.data.SongEntity
import com.arychord.app.data.VideoItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Pustaka: favorit, riwayat lagu, riwayat pencarian. Dipakai Home dan Library. */
class LibraryViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = (app as ArychordApp).db.dao()

    val recent = dao.recent().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favorites = dao.favorites().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val searches = dao.searches().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleFavorite(s: SongEntity) {
        viewModelScope.launch { dao.upsert(s.copy(isFavorite = !s.isFavorite)) }
    }

    fun clearHistory() { viewModelScope.launch { dao.clearHistory() } }
    fun clearSearches() { viewModelScope.launch { dao.clearSearches() } }
}

class SearchViewModel(app: Application) : AndroidViewModel(app) {
    private val a = app as ArychordApp
    private val dao = a.db.dao()
    private var job: Job? = null

    var loading by mutableStateOf(false)
        private set
    var searched by mutableStateOf(false)
        private set
    var needKey by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var results by mutableStateOf<List<VideoItem>>(emptyList())
        private set

    val history = dao.searches().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<SearchEntity>())

    fun search(q: String) {
        val query = q.trim()
        if (query.isEmpty()) return
        job?.cancel()
        job = viewModelScope.launch {
            loading = true
            searched = true
            error = null
            needKey = false
            try {
                dao.upsertSearch(SearchEntity(query, System.currentTimeMillis()))
                val id = Net.extractVideoId(query)
                if (id != null) {
                    results = listOfNotNull(Net.videoInfo(id))
                    if (results.isEmpty()) error = "Video dari link itu tidak bisa dibuka."
                } else {
                    val key = a.prefs.apiKey
                    if (key.isBlank()) {
                        needKey = true
                        results = emptyList()
                    } else {
                        results = Net.searchYouTube(query, key)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                results = emptyList()
                error = friendly(e)
            } finally {
                loading = false
            }
        }
    }

    fun open(v: VideoItem, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val old = dao.get(v.id)
            dao.upsert(
                (old ?: SongEntity(v.id, v.title, v.channel, v.thumb))
                    .copy(title = v.title, channel = v.channel, thumbnail = v.thumb, lastPlayed = System.currentTimeMillis())
            )
            onReady(v.id)
        }
    }

    private fun friendly(e: Exception): String {
        val m = e.message.orEmpty()
        return when {
            "quotaExceeded" in m -> "Kuota harian YouTube API habis (gratis 10.000 unit/hari ≈ 100 pencarian). Coba lagi besok, atau tempel link YouTube langsung."
            "keyInvalid" in m || "API key not valid" in m -> "API key tidak valid. Periksa lagi di Setelan."
            "accessNotConfigured" in m || "has not been used" in m || "SERVICE_DISABLED" in m ->
                "YouTube Data API v3 belum diaktifkan untuk project API key kamu. Aktifkan di Google Cloud Console."
            "UnknownHost" in e.javaClass.simpleName || "Unable to resolve" in m -> "Tidak ada koneksi internet."
            else -> "Gagal mencari: ${m.take(160)}"
        }
    }
}

/** Dipakai Home/Library untuk membuka lagu yang sudah ada di database lalu mencatat riwayat. */
fun AndroidViewModel.touchSong(s: SongEntity) {
    val dao = (getApplication<Application>() as ArychordApp).db.dao()
    viewModelScope.launch { dao.upsert(s.copy(lastPlayed = System.currentTimeMillis())) }
}
