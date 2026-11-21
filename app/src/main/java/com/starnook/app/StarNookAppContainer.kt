package com.starnook.app

import android.content.Context
import com.starnook.app.data.local.ImageStorageManager
import com.starnook.app.data.local.PreferencesStore
import com.starnook.app.data.local.StarNookDatabase
import com.starnook.app.data.repository.StarNookRepository

class StarNookAppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: StarNookDatabase by lazy { StarNookDatabase.build(appContext) }
    val preferencesStore: PreferencesStore by lazy { PreferencesStore(appContext) }
    val imageStorageManager: ImageStorageManager by lazy { ImageStorageManager(appContext) }
    val repository: StarNookRepository by lazy {
        StarNookRepository(
            context = appContext,
            database = database,
            preferencesStore = preferencesStore,
            imageStorage = imageStorageManager,
        )
    }
}
