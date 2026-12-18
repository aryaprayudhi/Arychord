package com.arychord.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Pengaturan sederhana (SharedPreferences) yang bisa diamati Compose. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("arychord_prefs", Context.MODE_PRIVATE)

    var apiKey by mutableStateOf(sp.getString("api_key", "").orEmpty())
        private set
    var textScale by mutableFloatStateOf(sp.getFloat("text_scale", 1f))
        private set
    var keepScreenOn by mutableStateOf(sp.getBoolean("keep_on", true))
        private set

    fun setApiKey(v: String) {
        apiKey = v.trim()
        sp.edit().putString("api_key", apiKey).apply()
    }

    fun setTextScale(v: Float) {
        textScale = v.coerceIn(0.7f, 2.0f)
        sp.edit().putFloat("text_scale", textScale).apply()
    }

    fun setKeepScreenOn(v: Boolean) {
        keepScreenOn = v
        sp.edit().putBoolean("keep_on", v).apply()
    }
}
