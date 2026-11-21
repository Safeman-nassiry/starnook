package com.starnook.app

import android.app.Application
import org.maplibre.android.MapLibre

class StarNookApplication : Application() {
    lateinit var container: StarNookAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        container = StarNookAppContainer(this)
    }
}
