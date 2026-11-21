package com.starnook.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "starnook_prefs")

class PreferencesStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val HANDLE = stringPreferencesKey("handle")
        val BIO = stringPreferencesKey("bio")
        val HOME_CITY = stringPreferencesKey("home_city")
        val AVATAR_PATH = stringPreferencesKey("avatar_path")
        val PREFERRED_CATEGORIES = stringSetPreferencesKey("preferred_categories")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val categories = (prefs[Keys.PREFERRED_CATEGORIES] ?: emptySet())
            .mapNotNull { runCatching { PlaceCategory.valueOf(it) }.getOrNull() }
            .toSet()

        val themeMode = prefs[Keys.THEME_MODE]
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM

        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            displayName = prefs[Keys.DISPLAY_NAME] ?: "Food Explorer",
            handle = prefs[Keys.HANDLE] ?: "@explorer",
            bio = prefs[Keys.BIO] ?: "Collecting favorite cafés, bakeries, and hidden tables.",
            homeCity = prefs[Keys.HOME_CITY] ?: "Casablanca",
            avatarPath = prefs[Keys.AVATAR_PATH]?.takeIf { it.isNotBlank() },
            preferredCategories = categories,
            themeMode = themeMode,
        )
    }

    suspend fun update(transform: (UserPreferences) -> UserPreferences) {
        context.dataStore.edit { mutable ->
            val current = UserPreferences(
                onboardingCompleted = mutable[Keys.ONBOARDING_COMPLETED] ?: false,
                displayName = mutable[Keys.DISPLAY_NAME] ?: "Food Explorer",
                handle = mutable[Keys.HANDLE] ?: "@explorer",
                bio = mutable[Keys.BIO] ?: "Collecting favorite cafés, bakeries, and hidden tables.",
                homeCity = mutable[Keys.HOME_CITY] ?: "Casablanca",
                avatarPath = mutable[Keys.AVATAR_PATH]?.takeIf { it.isNotBlank() },
                preferredCategories = (mutable[Keys.PREFERRED_CATEGORIES] ?: emptySet())
                    .mapNotNull { runCatching { PlaceCategory.valueOf(it) }.getOrNull() }
                    .toSet(),
                themeMode = mutable[Keys.THEME_MODE]
                    ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.SYSTEM,
            )
            val updated = transform(current)
            mutable[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
            mutable[Keys.DISPLAY_NAME] = updated.displayName
            mutable[Keys.HANDLE] = updated.handle
            mutable[Keys.BIO] = updated.bio
            mutable[Keys.HOME_CITY] = updated.homeCity
            if (updated.avatarPath.isNullOrBlank()) {
                mutable.remove(Keys.AVATAR_PATH)
            } else {
                mutable[Keys.AVATAR_PATH] = updated.avatarPath
            }
            mutable[Keys.PREFERRED_CATEGORIES] = updated.preferredCategories.map { it.name }.toSet()
            mutable[Keys.THEME_MODE] = updated.themeMode.name
        }
    }

    suspend fun resetAll() {
        context.dataStore.edit { it.clear() }
    }
}
