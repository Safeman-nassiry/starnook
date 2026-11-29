package com.starnook.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.starnook.app.domain.model.AppLanguage
import com.starnook.app.domain.model.AuthProvider
import com.starnook.app.domain.model.ImageQualityMode
import com.starnook.app.domain.model.LinkedAccount
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.ProfessionalAccountType
import com.starnook.app.domain.model.ProfessionalProfile
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.domain.model.UserPreferences
import com.starnook.app.domain.model.ViolationReport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "starnook_prefs")

class PreferencesStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val AUTH_PROVIDER = stringPreferencesKey("auth_provider")
        val AUTH_IDENTIFIER = stringPreferencesKey("auth_identifier")
        val IS_VERIFIED = booleanPreferencesKey("is_verified")
        val VERIFIED_AT = longPreferencesKey("verified_at")
        val TWO_FACTOR_ENABLED = booleanPreferencesKey("two_factor_enabled")
        val LINKED_ACCOUNTS = stringPreferencesKey("linked_accounts")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val HANDLE = stringPreferencesKey("handle")
        val BIO = stringPreferencesKey("bio")
        val HOME_COUNTRY = stringPreferencesKey("home_country")
        val HOME_CITY = stringPreferencesKey("home_city")
        val AVATAR_PATH = stringPreferencesKey("avatar_path")
        val PREFERRED_CATEGORIES = stringSetPreferencesKey("preferred_categories")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val IS_PRIVATE_ACCOUNT = booleanPreferencesKey("is_private_account")
        val SHOW_TASTE_SCORE = booleanPreferencesKey("show_taste_score")
        val NOTIFY_NEARBY = booleanPreferencesKey("notify_nearby")
        val NOTIFY_REACTIONS = booleanPreferencesKey("notify_reactions")
        val NOTIFY_WEEKLY = booleanPreferencesKey("notify_weekly")
        val LABS_TASTE_INSIGHTS = booleanPreferencesKey("labs_taste_insights")
        val LABS_MAP_HEATMAP = booleanPreferencesKey("labs_map_heatmap")
        val LABS_SPARKLE_EFFECTS = booleanPreferencesKey("labs_sparkle_effects")
        val FOLLOWED_HANDLES = stringSetPreferencesKey("followed_handles")
        val BLOCKED_HANDLES = stringSetPreferencesKey("blocked_handles")
        val HIDDEN_PLACE_IDS = stringSetPreferencesKey("hidden_place_ids")
        val VIOLATION_REPORTS = stringPreferencesKey("violation_reports")
        val COMMUNITY_SEED_VERSION = intPreferencesKey("community_seed_version")
        val HAS_PROMPTED_PROFILE_SETUP = booleanPreferencesKey("has_prompted_profile_setup")
        val MEDIA_IMAGE_QUALITY = stringPreferencesKey("media_image_quality")
        val MEDIA_AUTOPLAY = booleanPreferencesKey("media_autoplay")
        val DATA_SAVER_MODE = booleanPreferencesKey("data_saver_mode")
        val BUSINESS_ACCOUNT_NAME = stringPreferencesKey("business_account_name")
        val BUSINESS_ACCOUNT_CITY = stringPreferencesKey("business_account_city")
        val PROFESSIONAL_PROFILE = stringPreferencesKey("professional_profile")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        decodePreferences(prefs)
    }

    suspend fun update(transform: (UserPreferences) -> UserPreferences) {
        context.dataStore.edit { mutable ->
            val current = decodePreferences(mutable)
            val updated = transform(current)
            mutable[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
            mutable[Keys.AUTH_PROVIDER] = updated.authProvider.name
            if (updated.authIdentifier.isNullOrBlank()) {
                mutable.remove(Keys.AUTH_IDENTIFIER)
            } else {
                mutable[Keys.AUTH_IDENTIFIER] = updated.authIdentifier
            }
            mutable[Keys.IS_VERIFIED] = updated.isVerified
            if (updated.verifiedAtEpochMs == null) {
                mutable.remove(Keys.VERIFIED_AT)
            } else {
                mutable[Keys.VERIFIED_AT] = updated.verifiedAtEpochMs
            }
            mutable[Keys.TWO_FACTOR_ENABLED] = updated.twoFactorEnabled
            mutable[Keys.LINKED_ACCOUNTS] = json.encodeToString(updated.linkedAccounts)
            mutable[Keys.DISPLAY_NAME] = updated.displayName
            mutable[Keys.HANDLE] = updated.handle
            mutable[Keys.BIO] = updated.bio
            mutable[Keys.HOME_COUNTRY] = updated.homeCountry
            mutable[Keys.HOME_CITY] = updated.homeCity
            if (updated.avatarPath.isNullOrBlank()) {
                mutable.remove(Keys.AVATAR_PATH)
            } else {
                mutable[Keys.AVATAR_PATH] = updated.avatarPath
            }
            mutable[Keys.PREFERRED_CATEGORIES] = updated.preferredCategories.map { it.name }.toSet()
            mutable[Keys.THEME_MODE] = updated.themeMode.name
            mutable[Keys.APP_LANGUAGE] = updated.appLanguage.name
            mutable[Keys.IS_PRIVATE_ACCOUNT] = updated.isPrivateAccount
            mutable[Keys.SHOW_TASTE_SCORE] = updated.showTasteScoreOnProfile
            mutable[Keys.NOTIFY_NEARBY] = updated.notifyNearbySpots
            mutable[Keys.NOTIFY_REACTIONS] = updated.notifyReactionsAndComments
            mutable[Keys.NOTIFY_WEEKLY] = updated.notifyWeeklyRecap
            mutable[Keys.LABS_TASTE_INSIGHTS] = updated.labsSmartTasteInsights
            mutable[Keys.LABS_MAP_HEATMAP] = updated.labsMapHeatmapPreview
            mutable[Keys.LABS_SPARKLE_EFFECTS] = updated.labsSparkleEffects
            mutable[Keys.FOLLOWED_HANDLES] = updated.followedHandles
            mutable[Keys.BLOCKED_HANDLES] = updated.blockedHandles
            mutable[Keys.HIDDEN_PLACE_IDS] = updated.hiddenPlaceIds
            mutable[Keys.VIOLATION_REPORTS] = json.encodeToString(updated.reports)
            mutable[Keys.COMMUNITY_SEED_VERSION] = updated.communitySeedVersion
            mutable[Keys.HAS_PROMPTED_PROFILE_SETUP] = updated.hasPromptedProfileSetup
            mutable[Keys.MEDIA_IMAGE_QUALITY] = updated.mediaImageQuality.name
            mutable[Keys.MEDIA_AUTOPLAY] = updated.mediaAutoplay
            mutable[Keys.DATA_SAVER_MODE] = updated.dataSaverMode
            if (updated.businessAccountName.isNullOrBlank()) {
                mutable.remove(Keys.BUSINESS_ACCOUNT_NAME)
            } else {
                mutable[Keys.BUSINESS_ACCOUNT_NAME] = updated.businessAccountName
            }
            if (updated.businessAccountCity.isNullOrBlank()) {
                mutable.remove(Keys.BUSINESS_ACCOUNT_CITY)
            } else {
                mutable[Keys.BUSINESS_ACCOUNT_CITY] = updated.businessAccountCity
            }
            mutable[Keys.PROFESSIONAL_PROFILE] = json.encodeToString(updated.professionalProfile)
        }
    }

    suspend fun resetAll() {
        context.dataStore.edit { it.clear() }
    }

    private fun decodePreferences(prefs: Preferences): UserPreferences {
        val categories = (prefs[Keys.PREFERRED_CATEGORIES] ?: emptySet())
            .mapNotNull { runCatching { PlaceCategory.valueOf(it) }.getOrNull() }
            .toSet()

        val themeMode = prefs[Keys.THEME_MODE]
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM

        val appLanguage = prefs[Keys.APP_LANGUAGE]
            ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
            ?: AppLanguage.SYSTEM

        val imageQualityMode = prefs[Keys.MEDIA_IMAGE_QUALITY]
            ?.let { runCatching { ImageQualityMode.valueOf(it) }.getOrNull() }
            ?: ImageQualityMode.HIGH

        val authProvider = prefs[Keys.AUTH_PROVIDER]
            ?.let { runCatching { AuthProvider.valueOf(it) }.getOrNull() }
            ?: AuthProvider.GUEST

        val linkedAccounts = prefs[Keys.LINKED_ACCOUNTS]
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString<List<LinkedAccount>>(it) }.getOrNull() }
            ?: emptyList()

        val reports = prefs[Keys.VIOLATION_REPORTS]
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString<List<ViolationReport>>(it) }.getOrNull() }
            ?: emptyList()

        val legacyBizName = prefs[Keys.BUSINESS_ACCOUNT_NAME]?.takeIf { it.isNotBlank() }
        val legacyBizCity = prefs[Keys.BUSINESS_ACCOUNT_CITY]?.takeIf { it.isNotBlank() }
        val professionalProfile = prefs[Keys.PROFESSIONAL_PROFILE]
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString<ProfessionalProfile>(it) }.getOrNull() }
            ?: if (legacyBizName != null) {
                ProfessionalProfile(
                    accountType = ProfessionalAccountType.VENUE,
                    businessName = legacyBizName,
                    city = legacyBizCity ?: (prefs[Keys.HOME_CITY] ?: "Rabat"),
                )
            } else {
                ProfessionalProfile()
            }

        return UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            authProvider = authProvider,
            authIdentifier = prefs[Keys.AUTH_IDENTIFIER]?.takeIf { it.isNotBlank() },
            isVerified = prefs[Keys.IS_VERIFIED] ?: false,
            verifiedAtEpochMs = prefs[Keys.VERIFIED_AT],
            twoFactorEnabled = prefs[Keys.TWO_FACTOR_ENABLED] ?: false,
            linkedAccounts = linkedAccounts,
            displayName = prefs[Keys.DISPLAY_NAME] ?: "Food Explorer",
            handle = prefs[Keys.HANDLE] ?: "@explorer",
            bio = prefs[Keys.BIO] ?: "Collecting favorite cafés, bakeries, and hidden tables.",
            homeCountry = prefs[Keys.HOME_COUNTRY] ?: "",
            homeCity = prefs[Keys.HOME_CITY] ?: "Rabat",
            avatarPath = prefs[Keys.AVATAR_PATH]?.takeIf { it.isNotBlank() },
            preferredCategories = categories,
            themeMode = themeMode,
            appLanguage = appLanguage,
            isPrivateAccount = prefs[Keys.IS_PRIVATE_ACCOUNT] ?: false,
            showTasteScoreOnProfile = prefs[Keys.SHOW_TASTE_SCORE] ?: true,
            notifyNearbySpots = prefs[Keys.NOTIFY_NEARBY] ?: true,
            notifyReactionsAndComments = prefs[Keys.NOTIFY_REACTIONS] ?: true,
            notifyWeeklyRecap = prefs[Keys.NOTIFY_WEEKLY] ?: false,
            labsSmartTasteInsights = prefs[Keys.LABS_TASTE_INSIGHTS] ?: true,
            labsMapHeatmapPreview = prefs[Keys.LABS_MAP_HEATMAP] ?: false,
            labsSparkleEffects = prefs[Keys.LABS_SPARKLE_EFFECTS] ?: true,
            followedHandles = prefs[Keys.FOLLOWED_HANDLES] ?: emptySet(),
            blockedHandles = prefs[Keys.BLOCKED_HANDLES] ?: emptySet(),
            hiddenPlaceIds = prefs[Keys.HIDDEN_PLACE_IDS] ?: emptySet(),
            reports = reports,
            communitySeedVersion = prefs[Keys.COMMUNITY_SEED_VERSION] ?: 0,
            hasPromptedProfileSetup = prefs[Keys.HAS_PROMPTED_PROFILE_SETUP] ?: false,
            mediaImageQuality = imageQualityMode,
            mediaAutoplay = prefs[Keys.MEDIA_AUTOPLAY] ?: true,
            dataSaverMode = prefs[Keys.DATA_SAVER_MODE] ?: false,
            businessAccountName = legacyBizName,
            businessAccountCity = legacyBizCity,
            professionalProfile = professionalProfile,
        )
    }
}
