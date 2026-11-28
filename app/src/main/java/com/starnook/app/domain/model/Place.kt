package com.starnook.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class PlaceCategory(
    val displayName: String,
    val pluralName: String,
    val iconKey: String,
) {
    CAFE("Café", "Cafés", "coffee"),
    RESTAURANT("Restaurant", "Restaurants", "restaurant"),
    BAKERY("Bakery", "Bakeries", "bakery"),
    DESSERT("Dessert & Gelato", "Desserts", "icecream"),
    BRUNCH("Brunch", "Brunch Spots", "brunch"),
    STREET_FOOD("Street Food", "Street Food", "fastfood"),
    ROOFTOP("Rooftop & Lounge", "Rooftops", "nightlife"),
}

@Serializable
enum class PriceTier(val symbol: String, val label: String) {
    BUDGET("$", "Budget-friendly"),
    MODERATE("$$", "Moderate"),
    UPSCALE("$$$", "Upscale"),
    FINE_DINING("$$$$", "Special occasion"),
}

@Serializable
enum class PlaceSource(val badgeLabel: String, val attributionText: String) {
    CURATED_OSM("Curated · OSM", "Place metadata derived from OpenStreetMap (ODbL)"),
    OPENSTREETMAP("OpenStreetMap", "Data © OpenStreetMap contributors (ODbL)"),
    USER_ADDED("Added by you", "Created locally on this device"),
}

@Serializable
data class Place(
    val id: String,
    val name: String,
    val category: PlaceCategory,
    val categories: List<PlaceCategory> = emptyList(),
    val cuisines: List<String>,
    val tags: List<String>,
    val countryCode: String,
    val city: String,
    val neighborhood: String,
    val address: String?,
    val latitude: Double,
    val longitude: Double,
    val priceTier: PriceTier,
    val description: String,
    val openingHours: String?,
    val website: String?,
    val phone: String?,
    val signatureItems: List<String>,
    val accentColorHex: Long,
    val source: PlaceSource,
    val sourceExternalId: String? = null,
    val createdAtEpochMs: Long = 0L,
    val photoPaths: List<String> = emptyList(),
    val communityRating: Double? = null,
    val communityReviewCount: Int? = null,
    val ratingSource: String? = null,
) {
    fun allCategories(): List<PlaceCategory> =
        if (categories.isNotEmpty()) categories else listOf(category)

    fun categoryLabel(): String =
        allCategories().joinToString(" · ") { it.displayName }

    fun locationLabel(): String =
        if (neighborhood.isBlank() || neighborhood.equals(city, ignoreCase = true)) {
            city
        } else {
            "$neighborhood, $city"
        }
}

@Serializable
data class PlaceRecommendation(
    val place: Place,
    val reason: String,
    val relevanceScore: Int,
)

@Serializable
data class CityPreset(
    val name: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
)
