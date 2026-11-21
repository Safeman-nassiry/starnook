package com.starnook.app.data.seed

import android.content.Context
import com.starnook.app.domain.model.CityPreset
import com.starnook.app.domain.model.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

object SeedDataLoader {

    private val json = Json { ignoreUnknownKeys = true }

    val moroccoCities: List<CityPreset> = listOf(
        CityPreset("Casablanca", "MA", 33.5731, -7.5898),
        CityPreset("Rabat", "MA", 34.0209, -6.8416),
        CityPreset("Marrakech", "MA", 31.6295, -7.9811),
        CityPreset("Tangier", "MA", 35.7595, -5.8340),
        CityPreset("Fes", "MA", 34.0181, -5.0078),
        CityPreset("Agadir", "MA", 30.4278, -9.5981),
    )

    suspend fun loadBundledPlaces(context: Context): List<Place> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.assets.open("morocco_places_seed.json")
                .bufferedReader()
                .use { it.readText() }
            if (raw.isBlank()) emptyList() else json.decodeFromString<List<Place>>(raw)
        }.getOrDefault(emptyList())
    }
}
