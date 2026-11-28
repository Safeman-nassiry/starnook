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
        CityPreset("Sale", "MA", 34.0450, -6.7985),
        CityPreset("Temara", "MA", 33.9267, -6.9165),
        CityPreset("Kenitra", "MA", 34.2610, -6.5802),
        CityPreset("Meknes", "MA", 33.8935, -5.5473),
        CityPreset("Tetouan", "MA", 35.5889, -5.3626),
        CityPreset("Chefchaouen", "MA", 35.1688, -5.2636),
        CityPreset("Essaouira", "MA", 31.5085, -9.7595),
        CityPreset("El Jadida", "MA", 33.2316, -8.5007),
        CityPreset("Mohammedia", "MA", 33.6861, -7.3830),
        CityPreset("Oujda", "MA", 34.6814, -1.9086),
        CityPreset("Nador", "MA", 35.1681, -2.9335),
        CityPreset("Beni Mellal", "MA", 32.3373, -6.3498),
        CityPreset("Settat", "MA", 33.0010, -7.6166),
        CityPreset("Ifrane", "MA", 33.5228, -5.1110),
        CityPreset("Ouarzazate", "MA", 30.9189, -6.8934),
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
