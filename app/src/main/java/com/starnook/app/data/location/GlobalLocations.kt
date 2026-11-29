package com.starnook.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class GlobalCountry(
    val code: String,
    val name: String,
    val cities: List<String>,
)

data class DetectedLocation(
    val country: String,
    val city: String,
)

/**
 * Global country/city catalog + on-device GPS reverse geocoder so StarNook works
 * seamlessly in any country or city worldwide (never locked to a single region).
 */
object GlobalLocations {

    private val json = Json { ignoreUnknownKeys = true }

    val countries: List<GlobalCountry> = listOf(
        GlobalCountry("US", "United States", listOf("New York", "Los Angeles", "Chicago", "San Francisco", "Miami", "Austin", "Seattle")),
        GlobalCountry("GB", "United Kingdom", listOf("London", "Manchester", "Edinburgh", "Bristol", "Birmingham", "Oxford")),
        GlobalCountry("FR", "France", listOf("Paris", "Lyon", "Marseille", "Bordeaux", "Nice", "Toulouse", "Lille")),
        GlobalCountry("ES", "Spain", listOf("Madrid", "Barcelona", "Valencia", "Seville", "Málaga", "Bilbao", "Granada")),
        GlobalCountry("DE", "Germany", listOf("Berlin", "Munich", "Hamburg", "Frankfurt", "Cologne", "Stuttgart")),
        GlobalCountry("IT", "Italy", listOf("Rome", "Milan", "Florence", "Naples", "Venice", "Bologna", "Turin")),
        GlobalCountry("PT", "Portugal", listOf("Lisbon", "Porto", "Faro", "Coimbra", "Braga", "Funchal")),
        GlobalCountry("TR", "Turkey", listOf("Istanbul", "Ankara", "Izmir", "Antalya", "Bursa", "Bodrum")),
        GlobalCountry("MA", "Morocco", listOf("Rabat", "Casablanca", "Marrakech", "Tangier", "Fes", "Agadir", "Chefchaouen")),
        GlobalCountry("AE", "United Arab Emirates", listOf("Dubai", "Abu Dhabi", "Sharjah", "Al Ain")),
        GlobalCountry("SA", "Saudi Arabia", listOf("Riyadh", "Jeddah", "Dammam", "Al Khobar", "Medina")),
        GlobalCountry("EG", "Egypt", listOf("Cairo", "Alexandria", "Giza", "Sharm El Sheikh", "Luxor")),
        GlobalCountry("TN", "Tunisia", listOf("Tunis", "Sousse", "Sfax", "Hammamet", "Djerba")),
        GlobalCountry("DZ", "Algeria", listOf("Algiers", "Oran", "Constantine", "Annaba", "Tlemcen")),
        GlobalCountry("CA", "Canada", listOf("Toronto", "Montreal", "Vancouver", "Ottawa", "Calgary", "Quebec City")),
        GlobalCountry("BR", "Brazil", listOf("São Paulo", "Rio de Janeiro", "Brasília", "Curitiba", "Belo Horizonte", "Salvador")),
        GlobalCountry("MX", "Mexico", listOf("Mexico City", "Guadalajara", "Monterrey", "Oaxaca", "Cancún", "Puebla")),
        GlobalCountry("AR", "Argentina", listOf("Buenos Aires", "Córdoba", "Mendoza", "Rosario")),
        GlobalCountry("JP", "Japan", listOf("Tokyo", "Kyoto", "Osaka", "Fukuoka", "Sapporo", "Yokohama")),
        GlobalCountry("KR", "South Korea", listOf("Seoul", "Busan", "Incheon", "Jeju", "Daegu")),
        GlobalCountry("AU", "Australia", listOf("Sydney", "Melbourne", "Brisbane", "Perth", "Adelaide")),
        GlobalCountry("NL", "Netherlands", listOf("Amsterdam", "Rotterdam", "Utrecht", "The Hague")),
        GlobalCountry("BE", "Belgium", listOf("Brussels", "Antwerp", "Ghent", "Bruges")),
        GlobalCountry("CH", "Switzerland", listOf("Zurich", "Geneva", "Basel", "Bern", "Lausanne")),
        GlobalCountry("SE", "Sweden", listOf("Stockholm", "Gothenburg", "Malmö")),
        GlobalCountry("GR", "Greece", listOf("Athens", "Thessaloniki", "Santorini", "Heraklion")),
        GlobalCountry("SG", "Singapore", listOf("Singapore")),
        GlobalCountry("TH", "Thailand", listOf("Bangkok", "Chiang Mai", "Phuket")),
        GlobalCountry("IN", "India", listOf("Mumbai", "New Delhi", "Bengaluru", "Goa", "Hyderabad")),
        GlobalCountry("ZA", "South Africa", listOf("Cape Town", "Johannesburg", "Durban", "Pretoria")),
    )

    fun findCountryForCity(city: String): GlobalCountry? {
        val clean = city.trim()
        if (clean.isEmpty()) return null
        return countries.firstOrNull { country ->
            country.cities.any { it.equals(clean, ignoreCase = true) }
        }
    }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun detectCurrentCountryAndCity(context: Context): DetectedLocation? = withContext(Dispatchers.IO) {
        if (!hasLocationPermission(context)) return@withContext null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@withContext null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) {
                best = loc
            }
        }
        val location = best ?: return@withContext null
        reverseGeocode(context, location.latitude, location.longitude)
    }

    private suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): DetectedLocation? {
        // 1. Try Android native Geocoder first
        val androidResult = runCatching {
            if (!Geocoder.isPresent()) return@runCatching null
            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1) { list ->
                        val addr = list.firstOrNull()
                        val city = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
                        val country = addr?.countryName
                        if (!city.isNullOrBlank()) {
                            cont.resume(DetectedLocation(country = country.orEmpty(), city = city))
                        } else {
                            cont.resume(null)
                        }
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                val city = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
                val country = addr?.countryName
                if (!city.isNullOrBlank()) DetectedLocation(country = country.orEmpty(), city = city) else null
            }
        }.getOrNull()
        if (androidResult != null) return androidResult

        // 2. Fallback to OpenStreetMap Nominatim reverse geocoding (zero API key, worldwide)
        return runCatching {
            val client = OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .build()
            val req = Request.Builder()
                .url("https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&zoom=10")
                .header("User-Agent", "StarNook-Android/3.5.0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(raw).jsonObject
                val addr = root["address"]?.jsonObject ?: return@use null
                val city = addr["city"]?.jsonPrimitive?.content
                    ?: addr["town"]?.jsonPrimitive?.content
                    ?: addr["village"]?.jsonPrimitive?.content
                    ?: addr["state"]?.jsonPrimitive?.content
                val country = addr["country"]?.jsonPrimitive?.content.orEmpty()
                if (!city.isNullOrBlank()) DetectedLocation(country = country, city = city) else null
            }
        }.getOrNull()
    }
}
