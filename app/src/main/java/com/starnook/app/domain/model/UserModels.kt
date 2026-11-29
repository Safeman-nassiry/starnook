package com.starnook.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
enum class ImageQualityMode {
    HIGH,
    STANDARD,
    DATA_SAVER,
}

@Serializable
enum class ProfessionalAccountType {
    PERSONAL,
    VENUE,
    CREATOR,
}

@Serializable
data class MenuItemEntry(
    val id: String,
    val name: String,
    val price: String,
    val currency: String = "USD",
)

@Serializable
data class ProfessionalProfile(
    val accountType: ProfessionalAccountType = ProfessionalAccountType.PERSONAL,
    val businessName: String = "",
    val category: PlaceCategory = PlaceCategory.CAFE,
    val creatorSpecialty: String = "",
    val country: String = "",
    val city: String = "",
    val address: String = "",
    val openingHours: String = "",
    val phone: String = "",
    val website: String = "",
    val venuePhotoPaths: List<String> = emptyList(),
    val menuItems: List<MenuItemEntry> = emptyList(),
) {
    val isProfessional: Boolean
        get() = accountType != ProfessionalAccountType.PERSONAL
}

@Serializable
enum class AppLanguage(val languageTag: String?, val nativeLabel: String) {
    SYSTEM(null, "System"),
    ARABIC("ar", "العربية"),
    FRENCH("fr", "Français"),
    ENGLISH("en", "English"),
    SPANISH("es", "Español"),
    GERMAN("de", "Deutsch"),
    PORTUGUESE("pt", "Português"),
    ITALIAN("it", "Italiano"),
    TURKISH("tr", "Türkçe"),
}

@Serializable
enum class AuthProvider(val displayName: String) {
    GUEST("Guest"),
    GOOGLE("Google"),
    GMAIL("Gmail"),
    FACEBOOK("Facebook"),
    PHONE("Phone"),
}

@Serializable
data class LinkedAccount(
    val provider: AuthProvider,
    val identifier: String,
    val displayName: String,
    val handle: String,
    val avatarPath: String? = null,
    val isVerified: Boolean = true,
    val linkedAtEpochMs: Long = 0L,
    val bio: String = "",
    val homeCountry: String = "",
    val homeCity: String = "Rabat",
    val preferredCategories: Set<PlaceCategory> = emptySet(),
    val professionalProfile: ProfessionalProfile = ProfessionalProfile(),
    val hasPromptedProfileSetup: Boolean = false,
)

@Serializable
data class ViolationReport(
    val id: String,
    val targetName: String,
    val reason: String,
    val details: String,
    val createdAtEpochMs: Long,
    val status: String = "Under review",
)

@Serializable
data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val authProvider: AuthProvider = AuthProvider.GUEST,
    val authIdentifier: String? = null,
    val isVerified: Boolean = false,
    val verifiedAtEpochMs: Long? = null,
    val twoFactorEnabled: Boolean = false,
    val linkedAccounts: List<LinkedAccount> = emptyList(),
    val displayName: String = "Food Explorer",
    val handle: String = "@explorer",
    val bio: String = "Collecting favorite cafés, bakeries, and hidden tables.",
    val homeCountry: String = "",
    val homeCity: String = "Rabat",
    val avatarPath: String? = null,
    val preferredCategories: Set<PlaceCategory> = emptySet(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val isPrivateAccount: Boolean = false,
    val showTasteScoreOnProfile: Boolean = true,
    val notifyNearbySpots: Boolean = true,
    val notifyReactionsAndComments: Boolean = true,
    val notifyWeeklyRecap: Boolean = false,
    val labsSmartTasteInsights: Boolean = true,
    val labsMapHeatmapPreview: Boolean = false,
    val labsSparkleEffects: Boolean = true,
    val followedHandles: Set<String> = emptySet(),
    val blockedHandles: Set<String> = emptySet(),
    val hiddenPlaceIds: Set<String> = emptySet(),
    val reports: List<ViolationReport> = emptyList(),
    val communitySeedVersion: Int = 0,
    val hasPromptedProfileSetup: Boolean = false,
    val mediaImageQuality: ImageQualityMode = ImageQualityMode.HIGH,
    val mediaAutoplay: Boolean = true,
    val dataSaverMode: Boolean = false,
    val businessAccountName: String? = null,
    val businessAccountCity: String? = null,
    val professionalProfile: ProfessionalProfile = ProfessionalProfile(),
) {
    val isSignedIn: Boolean
        get() = authProvider != AuthProvider.GUEST
}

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
    val schemaVersion: Int = 3,
    val exportedAtEpochMs: Long,
    val preferences: UserPreferences,
    val customPlaces: List<Place>,
    val savedPlaces: List<SavedPlace>,
    val visits: List<Visit>,
    val collections: List<PlaceCollection>,
    val collectionMemberships: List<CollectionMembership>,
    val comments: List<PlaceComment> = emptyList(),
    val postInteractions: List<PostInteraction> = emptyList(),
)
