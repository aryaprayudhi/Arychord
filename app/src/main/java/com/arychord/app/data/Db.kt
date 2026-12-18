package com.arychord.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

/** Satu baris = satu lagu YouTube + semua data buatan pengguna (chord, sinkron, lirik tersimpan). */
@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val channel: String,
    val thumbnail: String,
    val isFavorite: Boolean = false,
    val lastPlayed: Long = 0,
    val chordJson: String = "[]",
    val offsetMs: Int = 0,
    val transpose: Int = 0,
    val lrc: String = "",
    val lyricsLabel: String = ""
)

@Entity(tableName = "search_history")
data class SearchEntity(@PrimaryKey val query: String, val time: Long)

@Dao
interface SongDao {
    @Query("SELECT * FROM songs WHERE videoId = :id")
    suspend fun get(id: String): SongEntity?

    @Upsert
    suspend fun upsert(s: SongEntity)

    @Query("SELECT * FROM songs WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE")
    fun favorites(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE lastPlayed > 0 ORDER BY lastPlayed DESC LIMIT 50")
    fun recent(): Flow<List<SongEntity>>

    @Query("UPDATE songs SET lastPlayed = 0")
    suspend fun clearHistory()

    @Query("SELECT * FROM search_history ORDER BY time DESC LIMIT 15")
    fun searches(): Flow<List<SearchEntity>>

    @Upsert
    suspend fun upsertSearch(s: SearchEntity)

    @Query("DELETE FROM search_history")
    suspend fun clearSearches()
}

@Database(entities = [SongEntity::class, SearchEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): SongDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "arychord.db").build()
    }
}

/** Satu penanda chord pada waktu audio [t] (detik). */
data class ChordEvent(val t: Float, val name: String)

object ChordJson {
    fun encode(list: List<ChordEvent>): String {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("t", it.t.toDouble()).put("c", it.name)) }
        return a.toString()
    }

    fun decode(s: String): List<ChordEvent> = try {
        val a = JSONArray(s)
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            ChordEvent(o.getDouble("t").toFloat(), o.getString("c"))
        }.sortedBy { it.t }
    } catch (e: Exception) {
        emptyList()
    }
}
