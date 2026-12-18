package com.arychord.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import com.arychord.app.data.AppDatabase
import com.arychord.app.data.Prefs

class ArychordApp : Application() {
    lateinit var db: AppDatabase
        private set
    lateinit var prefs: Prefs
        private set

    override fun onCreate() {
        super.onCreate()
        db = AppDatabase.build(this)
        prefs = Prefs(this)
    }
}

val Context.app: ArychordApp get() = applicationContext as ArychordApp

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
