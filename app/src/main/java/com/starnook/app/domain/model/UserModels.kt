package com.starnook.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val displayName: String = "Food Explorer",
    val handle: String = "@explorer",
    val bio: String = "Collecting favorite cafés, bakeries, and hidden tables.",
    val homeCity: String = "Casablanca",
    val avatarPath: String? = null,
    val preferredCategories: Set<PlaceCategory> = emptySet(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

data class CategoryBreakdownItem(
    val category: PlaceCategory,
    val count: Int,
    val averageScore: Double?,
)

data class CityBreakdownItem(
    val city: String,
    val count: Int,
)

data class TasteProfileSummary(
    val visitedCount: Int,
    val rankedCount: Int,
    val wantToTryCount: Int,
    val collectionsCount: Int,
    val averagePersonalScore: Double?,
    val topCategories: List<CategoryBreakdownItem>,
    val topCities: List<CityBreakdownItem>,
    val topDishes: List<Pair<String, Int>>,
    val tierCounts: Map<RankingTier, Int>,
)

@Serializable
data class StarNookBackupPayload(
    val schemaVersion: Int = 2,
    val exportedAtEpochMs: Long,
    val preferences: UserPreferences,
    val customPlaces: List<Place>,
    val savedPlaces: List<SavedPlace>,
    val visits: List<Visit>,
    val collections: List<PlaceCollection>,
    val collectionMemberships: List<CollectionMembership>,
    val comments: List<PlaceComment> = emptyList(),
)
