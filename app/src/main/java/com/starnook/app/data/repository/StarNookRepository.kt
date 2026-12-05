package com.starnook.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.withTransaction
import com.starnook.app.core.ErrorTracker
import com.starnook.app.core.SlidingWindowRateLimiter
import com.starnook.app.data.local.ImageStorageManager
import com.starnook.app.data.local.PreferencesStore
import com.starnook.app.data.local.StarNookDatabase
import com.starnook.app.data.local.entity.CollectionEntity
import com.starnook.app.data.local.entity.CollectionMembershipEntity
import com.starnook.app.data.local.entity.PlaceCommentEntity
import com.starnook.app.data.local.entity.PlaceEntity
import com.starnook.app.data.local.entity.PostInteractionEntity
import com.starnook.app.data.local.entity.SavedPlaceEntity
import com.starnook.app.data.local.entity.SyncOutboxEntity
import com.starnook.app.data.local.entity.VisitEntity
import com.starnook.app.data.remote.GlobalCatalogPinStub
import com.starnook.app.data.remote.GlobalCatalogShardService
import com.starnook.app.data.remote.LivePlaceDiscoveryService
import com.starnook.app.data.seed.RabatCommunitySeed
import com.starnook.app.data.seed.SeedDataLoader
import com.starnook.app.data.sync.CloudFeedPage
import com.starnook.app.data.sync.CloudUserProfile
import com.starnook.app.domain.model.AppLanguage
import com.starnook.app.domain.model.AuthProvider
import com.starnook.app.domain.model.CollectionMembership
import com.starnook.app.domain.model.LinkedAccount
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceCollection
import com.starnook.app.domain.model.PlaceComment
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PostInteraction
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.model.SavedPlace
import com.starnook.app.domain.model.StarNookBackupPayload
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.domain.model.UserPreferences
import com.starnook.app.domain.model.ViolationReport
import com.starnook.app.domain.model.Visit
import com.starnook.app.domain.ranking.RankingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.util.UUID

@Serializable
data class VerifiedBackupEnvelope(
    val format: String = "starnook-backup-v2",
    val sha256Hex: String,
    val payloadJson: String,
)

class StarNookRepository(
    private val context: Context,
    private val database: StarNookDatabase,
    private val preferencesStore: PreferencesStore,
    private val imageStorage: ImageStorageManager,
    private val liveDiscoveryService: LivePlaceDiscoveryService = LivePlaceDiscoveryService(),
    private val placeEnrichmentService: com.starnook.app.data.remote.PlaceEnrichmentService = com.starnook.app.data.remote.PlaceEnrichmentService(),
    private val globalCatalogShardService: GlobalCatalogShardService? = null,
    private val rateLimiter: SlidingWindowRateLimiter = SlidingWindowRateLimiter(),
    private val errorTracker: ErrorTracker? = null,
) {
    private val placeDao = database.placeDao()
    private val savedPlaceDao = database.savedPlaceDao()
    private val visitDao = database.visitDao()
    private val collectionDao = database.collectionDao()
    private val commentDao = database.placeCommentDao()
    private val postInteractionDao = database.postInteractionDao()
    private val syncOutboxDao = database.syncOutboxDao()

    private val seedMutex = Mutex()
    private val rankingMutex = Mutex()
    private val interactionMutex = Mutex()
    private val cloudHydratedPlaceIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private val backupJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val compactJson = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
    }

    val preferencesFlow: Flow<UserPreferences> = preferencesStore.preferencesFlow

    val placesFlow: Flow<List<Place>> = placeDao.observeAllPlaces()
        .map { list -> list.map { it.toDomain() } }

    val savedPlacesFlow: Flow<List<SavedPlace>> = savedPlaceDao.observeAll()
        .map { list -> list.map { it.toDomain() } }

    val visitsFlow: Flow<List<Visit>> = visitDao.observeAll()
        .map { list -> list.map { it.toDomain() } }

    val collectionsFlow: Flow<List<PlaceCollection>> = collectionDao.observeCollections()
        .map { list -> list.map { it.toDomain() } }

    val membershipsFlow: Flow<List<CollectionMembership>> = collectionDao.observeMemberships()
        .map { list -> list.map { it.toDomain() } }

    val commentsFlow: Flow<List<PlaceComment>> = commentDao.observeAll()
        .map { list -> list.map { it.toDomain() } }

    val postInteractionsFlow: Flow<List<PostInteraction>> = postInteractionDao.observeAll()
        .map { list -> list.map { it.toDomain() } }

    val pendingOutboxCountFlow: Flow<Int> = syncOutboxDao.observePendingCount()

    suspend fun ensureSeeded() = seedMutex.withLock {
        val bundled = SeedDataLoader.loadBundledPlaces(context)
        database.withTransaction {
            if (bundled.isNotEmpty()) {
                // Uses @Upsert (ON CONFLICT DO UPDATE) so existing visits/comments/saves are preserved!
                placeDao.upsertPlaces(bundled.map { PlaceEntity.fromDomain(it) })
            }
            val prefs = preferencesFlow.first()
            if (prefs.communitySeedVersion < RabatCommunitySeed.CURRENT_SEED_VERSION) {
                if (placeDao.getPlaceCount() > 0) {
                    val seedComments = RabatCommunitySeed.initialRabatComments()
                        .map { PlaceCommentEntity.fromDomain(it) }
                    commentDao.insertMissingComments(seedComments)
                    preferencesStore.update {
                        it.copy(communitySeedVersion = RabatCommunitySeed.CURRENT_SEED_VERSION)
                    }
                }
            }
        }
    }

    suspend fun completeOnboarding(
        displayName: String,
        homeCity: String,
        categories: Set<PlaceCategory>,
    ) {
        preferencesStore.update { current ->
            val sanitizedName = displayName.trim().take(60).ifEmpty { current.displayName }
            val derivedHandle = "@" + sanitizedName.lowercase()
                .replace(Regex("[^a-z0-9]+"), "")
                .take(24)
                .ifEmpty { "explorer" }
            current.copy(
                onboardingCompleted = true,
                displayName = sanitizedName,
                handle = if (current.handle == "@explorer") derivedHandle else current.handle,
                homeCity = homeCity.trim().take(48).ifEmpty { "Rabat" },
                preferredCategories = categories,
            )
        }
    }

    private fun snapshotActiveAccountIntoLinked(current: UserPreferences): List<LinkedAccount> {
        if (!current.isSignedIn) return current.linkedAccounts
        val activeId = current.authIdentifier?.takeIf { it.isNotBlank() } ?: current.handle
        val snapshot = LinkedAccount(
            provider = current.authProvider,
            identifier = activeId,
            displayName = current.displayName,
            handle = current.handle,
            avatarPath = current.avatarPath,
            isVerified = current.isVerified,
            linkedAtEpochMs = current.verifiedAtEpochMs ?: System.currentTimeMillis(),
            bio = current.bio,
            homeCountry = current.homeCountry,
            homeCity = current.homeCity,
            preferredCategories = current.preferredCategories,
            professionalProfile = current.professionalProfile,
            hasPromptedProfileSetup = current.hasPromptedProfileSetup,
        )
        return current.linkedAccounts.filterNot {
            it.provider == current.authProvider && it.identifier.equals(activeId, ignoreCase = true)
        } + snapshot
    }

    private suspend fun enqueueProfileSync(prefs: UserPreferences) {
        if (!prefs.isSignedIn) return
        val payload = kotlinx.serialization.json.buildJsonObject {
            put("handle", kotlinx.serialization.json.JsonPrimitive(prefs.handle))
            put("displayName", kotlinx.serialization.json.JsonPrimitive(prefs.displayName))
            put("bio", kotlinx.serialization.json.JsonPrimitive(prefs.bio))
            put("homeCity", kotlinx.serialization.json.JsonPrimitive(prefs.homeCity))
            prefs.avatarPath?.let { put("avatarPath", kotlinx.serialization.json.JsonPrimitive(it)) }
            put(
                "preferredCategories",
                kotlinx.serialization.json.JsonArray(
                    prefs.preferredCategories.map { kotlinx.serialization.json.JsonPrimitive(it.name) },
                ),
            )
            put("isPrivate", kotlinx.serialization.json.JsonPrimitive(prefs.isPrivateAccount))
            put("showTasteScore", kotlinx.serialization.json.JsonPrimitive(prefs.showTasteScoreOnProfile))
        }
        enqueueOutbox(
            entityType = "PROFILE",
            entityId = prefs.handle,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = compactJson.encodeToString(payload),
        )
    }

    suspend fun signIn(
        provider: AuthProvider,
        displayName: String,
        handle: String,
        identifier: String,
        avatarPath: String? = null,
        homeCity: String? = null,
        preferredCategories: Set<PlaceCategory>? = null,
        verifiedAtEpochMs: Long = System.currentTimeMillis(),
        isBackendVerified: Boolean = false,
        remoteProfile: CloudUserProfile? = null,
    ) {
        var latestPrefs: UserPreferences? = null
        var shouldPushProfileToCloud = true
        preferencesStore.update { current ->
            // 1. Always preserve the outgoing active account's own avatar, bio, city & pro profile
            val preservedAccounts = snapshotActiveAccountIntoLinked(current)

            val cleanIdentifier = identifier.trim().take(120)
            // 2. Check if this email/account was previously linked on this device (even across Google/Gmail providers)
            val existingAccount = preservedAccounts.firstOrNull {
                it.identifier.equals(cleanIdentifier, ignoreCase = true) && it.provider == provider
            } ?: preservedAccounts.firstOrNull {
                cleanIdentifier.isNotBlank() && it.identifier.equals(cleanIdentifier, ignoreCase = true)
            } ?: remoteProfile?.handle?.let { remoteHandle ->
                preservedAccounts.firstOrNull { it.handle.equals(remoteHandle, ignoreCase = true) }
            }

            val existingHasCustomizedProfile = existingAccount != null && (
                existingAccount.hasPromptedProfileSetup ||
                    !existingAccount.avatarPath.isNullOrBlank() ||
                    existingAccount.bio.isNotBlank() ||
                    (
                        existingAccount.displayName.isNotBlank() &&
                            !existingAccount.displayName.equals("Food Explorer", ignoreCase = true) &&
                            !existingAccount.displayName.equals("StarNook Explorer", ignoreCase = true) &&
                            !existingAccount.handle.equals("@explorer", ignoreCase = true)
                        )
                )

            val remoteHasProfile = remoteProfile != null && remoteProfile.displayName.isNotBlank()

            val cleanName = remoteProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: existingAccount?.displayName?.takeIf { it.isNotBlank() }
                ?: displayName.trim().take(60).ifEmpty {
                    cleanIdentifier.substringBefore("@").trim().take(60).ifEmpty { "StarNook Explorer" }
                }
            val cleanHandle = remoteProfile?.handle?.takeIf { it.isNotBlank() }
                ?: existingAccount?.handle?.takeIf { it.isNotBlank() }
                ?: run {
                    val rawHandle = handle.trim().removePrefix("@").lowercase()
                        .replace(Regex("[^a-z0-9._]+"), "")
                        .take(30)
                        .ifEmpty {
                            cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "").take(24).ifEmpty { "explorer" }
                        }
                    "@$rawHandle"
                }

            // 3. Strictly isolate avatar, bio, city, professional profile & setup prompt per account:
            //    NEVER inherit a different account's data, while ALWAYS restoring this returning account's
            //    local or cloud-synced avatar, bio, city, and setup completion state!
            val existingValidAvatar = existingAccount?.avatarPath?.takeIf { path ->
                imageStorage.isAllowedAvatarPath(path) &&
                    (path.startsWith("https://", ignoreCase = true) || java.io.File(path).exists())
            }
            val remoteValidAvatar = remoteProfile?.avatarPath?.takeIf { imageStorage.isAllowedAvatarPath(it) }
            val incomingValidAvatar = avatarPath?.takeIf { imageStorage.isAllowedAvatarPath(it) }
            val resolvedAvatar = existingValidAvatar ?: remoteValidAvatar ?: incomingValidAvatar

            val resolvedBio = remoteProfile?.bio?.takeIf { it.isNotBlank() }
                ?: existingAccount?.bio
                ?: ""
            val resolvedCountry = existingAccount?.homeCountry ?: ""
            val resolvedCity = remoteProfile?.homeCity?.takeIf { it.isNotBlank() }
                ?: homeCity?.trim()?.take(48)?.takeIf { it.isNotBlank() }
                ?: existingAccount?.homeCity?.takeIf { it.isNotBlank() }
                ?: "Rabat"
            val resolvedCats = remoteProfile?.preferredCategories?.takeIf { it.isNotEmpty() }
                ?: preferredCategories?.takeIf { it.isNotEmpty() }
                ?: existingAccount?.preferredCategories
                ?: emptySet()
            val resolvedPro = existingAccount?.professionalProfile ?: com.starnook.app.domain.model.ProfessionalProfile()
            // Returning accounts (from cloud or local device history) must NOT re-prompt profile setup!
            val resolvedPrompted = remoteHasProfile || existingHasCustomizedProfile
            shouldPushProfileToCloud = !remoteHasProfile

            val newAccount = LinkedAccount(
                provider = provider,
                identifier = cleanIdentifier,
                displayName = cleanName,
                handle = cleanHandle,
                avatarPath = resolvedAvatar,
                isVerified = isBackendVerified,
                linkedAtEpochMs = verifiedAtEpochMs,
                bio = resolvedBio,
                homeCountry = resolvedCountry,
                homeCity = resolvedCity,
                preferredCategories = resolvedCats,
                professionalProfile = resolvedPro,
                hasPromptedProfileSetup = resolvedPrompted,
            )
            val updatedAccounts = preservedAccounts
                .filterNot {
                    (it.provider == provider && it.identifier.equals(cleanIdentifier, ignoreCase = true)) ||
                        (cleanIdentifier.isNotBlank() && it.identifier.equals(cleanIdentifier, ignoreCase = true))
                } + newAccount
            val next = current.copy(
                onboardingCompleted = true,
                authProvider = provider,
                authIdentifier = cleanIdentifier.takeIf { it.isNotEmpty() },
                isVerified = isBackendVerified,
                verifiedAtEpochMs = verifiedAtEpochMs,
                linkedAccounts = updatedAccounts,
                displayName = cleanName,
                handle = cleanHandle,
                bio = resolvedBio,
                homeCountry = resolvedCountry,
                homeCity = resolvedCity,
                avatarPath = resolvedAvatar,
                preferredCategories = resolvedCats,
                isPrivateAccount = remoteProfile?.isPrivate ?: current.isPrivateAccount,
                showTasteScoreOnProfile = remoteProfile?.showTasteScore ?: current.showTasteScoreOnProfile,
                professionalProfile = resolvedPro,
                businessAccountName = if (resolvedPro.isProfessional) resolvedPro.businessName.ifBlank { cleanName } else null,
                businessAccountCity = if (resolvedPro.isProfessional) resolvedPro.city.ifBlank { resolvedCity } else null,
                hasPromptedProfileSetup = resolvedPrompted,
            )
            latestPrefs = next
            next
        }
        if (shouldPushProfileToCloud) {
            latestPrefs?.let { enqueueProfileSync(it) }
        }
    }

    suspend fun switchAccount(account: LinkedAccount) {
        preferencesStore.update { current ->
            val preservedAccounts = snapshotActiveAccountIntoLinked(current)
            val target = preservedAccounts.firstOrNull {
                it.provider == account.provider && it.identifier.equals(account.identifier, ignoreCase = true)
            } ?: account
            val targetAvatar = target.avatarPath?.takeIf { imageStorage.isAllowedAvatarPath(it) }
            val targetPro = target.professionalProfile
            val targetAlreadySetup = target.hasPromptedProfileSetup ||
                !targetAvatar.isNullOrBlank() ||
                target.bio.isNotBlank() ||
                (!target.handle.equals("@explorer", ignoreCase = true))
            current.copy(
                authProvider = target.provider,
                authIdentifier = target.identifier,
                isVerified = target.isVerified,
                verifiedAtEpochMs = target.linkedAtEpochMs,
                linkedAccounts = preservedAccounts,
                displayName = target.displayName,
                handle = target.handle,
                bio = target.bio,
                homeCountry = target.homeCountry,
                homeCity = target.homeCity,
                avatarPath = targetAvatar,
                preferredCategories = target.preferredCategories,
                professionalProfile = targetPro,
                businessAccountName = if (targetPro.isProfessional) targetPro.businessName.ifBlank { target.displayName } else null,
                businessAccountCity = if (targetPro.isProfessional) targetPro.city.ifBlank { target.homeCity } else null,
                hasPromptedProfileSetup = targetAlreadySetup,
            )
        }
    }

    suspend fun signOut() {
        preferencesStore.update { current ->
            val preservedAccounts = snapshotActiveAccountIntoLinked(current)
            current.copy(
                authProvider = AuthProvider.GUEST,
                authIdentifier = null,
                isVerified = false,
                verifiedAtEpochMs = null,
                linkedAccounts = preservedAccounts,
                displayName = "Food Explorer",
                handle = "@explorer",
                bio = "",
                avatarPath = null,
                professionalProfile = com.starnook.app.domain.model.ProfessionalProfile(),
                businessAccountName = null,
                businessAccountCity = null,
            )
        }
    }

    suspend fun setTwoFactorEnabled(enabled: Boolean) {
        preferencesStore.update { it.copy(twoFactorEnabled = enabled) }
    }

    suspend fun updateLabsSettings(
        smartTasteInsights: Boolean? = null,
        mapHeatmapPreview: Boolean? = null,
        sparkleEffects: Boolean? = null,
    ) {
        preferencesStore.update { current ->
            current.copy(
                labsSmartTasteInsights = smartTasteInsights ?: current.labsSmartTasteInsights,
                labsMapHeatmapPreview = mapHeatmapPreview ?: current.labsMapHeatmapPreview,
                labsSparkleEffects = sparkleEffects ?: current.labsSparkleEffects,
            )
        }
    }

    suspend fun submitViolationReport(
        targetName: String,
        reason: String,
        details: String,
    ): Boolean {
        val decision = rateLimiter.tryAcquire("report_submit", SlidingWindowRateLimiter.Policies.REPORT_SUBMIT)
        if (decision is SlidingWindowRateLimiter.Decision.Denied) return false

        val now = System.currentTimeMillis()
        val report = ViolationReport(
            id = "rep-${UUID.randomUUID()}",
            targetName = targetName.trim().take(120).ifEmpty { "General Content" },
            reason = reason.trim().take(100),
            details = details.trim().take(600),
            createdAtEpochMs = now,
            status = "Submitted · Under review",
        )
        preferencesStore.update { current ->
            current.copy(reports = (listOf(report) + current.reports).take(100))
        }
        enqueueOutbox(
            entityType = "REPORT",
            entityId = report.id,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = compactJson.encodeToString(report),
        )
        return true
    }

    suspend fun markProfileSetupPrompted() {
        preferencesStore.update { current ->
            val updated = current.copy(hasPromptedProfileSetup = true)
            updated.copy(linkedAccounts = snapshotActiveAccountIntoLinked(updated))
        }
    }

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        homeCity: String,
        preferredCategories: Set<PlaceCategory>,
        avatarPath: String?,
    ) {
        val safeAvatar = avatarPath?.takeIf { imageStorage.isAllowedAvatarPath(it) }
        var latestPrefs: UserPreferences? = null
        preferencesStore.update { current ->
            val sanitizedHandle = handle.trim().removePrefix("@").lowercase()
                .replace(Regex("[^a-z0-9._]+"), "")
                .take(30)
                .ifEmpty { current.handle.removePrefix("@") }
            val updated = current.copy(
                displayName = displayName.trim().take(60).ifEmpty { "Food Explorer" },
                handle = "@$sanitizedHandle",
                bio = bio.trim().take(240),
                homeCity = homeCity.trim().take(48).ifEmpty { current.homeCity },
                preferredCategories = preferredCategories,
                avatarPath = safeAvatar,
                hasPromptedProfileSetup = true,
            )
            val withSnapshot = updated.copy(linkedAccounts = snapshotActiveAccountIntoLinked(updated))
            latestPrefs = withSnapshot
            withSnapshot
        }
        latestPrefs?.let { enqueueProfileSync(it) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        preferencesStore.update { it.copy(themeMode = mode) }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        preferencesStore.update { it.copy(appLanguage = language) }
    }

    suspend fun toggleFollowHandle(handle: String) {
        val normalized = handle.trim().let { if (it.startsWith("@")) it else "@$it" }
        if (normalized.length <= 1 || normalized.length > 32) return
        preferencesStore.update { current ->
            val next = if (normalized in current.followedHandles) {
                current.followedHandles - normalized
            } else {
                current.followedHandles + normalized
            }
            current.copy(followedHandles = next)
        }
    }

    suspend fun blockHandle(handle: String) {
        val normalized = handle.trim().let { if (it.startsWith("@")) it else "@$it" }
        if (normalized.length <= 1 || normalized.length > 32) return
        preferencesStore.update { current ->
            current.copy(
                blockedHandles = current.blockedHandles + normalized,
                followedHandles = current.followedHandles - normalized,
            )
        }
    }

    suspend fun unblockHandle(handle: String) {
        val normalized = handle.trim().let { if (it.startsWith("@")) it else "@$it" }
        preferencesStore.update { current ->
            current.copy(blockedHandles = current.blockedHandles - normalized)
        }
    }

    suspend fun hidePlace(placeId: String) {
        if (placeId.isBlank()) return
        preferencesStore.update { current ->
            current.copy(hiddenPlaceIds = current.hiddenPlaceIds + placeId)
        }
    }

    suspend fun restoreHiddenPlaces() {
        preferencesStore.update { current ->
            current.copy(hiddenPlaceIds = emptySet())
        }
    }

    suspend fun geocodeCityCenter(cityName: String): Pair<Double, Double>? =
        liveDiscoveryService.geocodeCityCenter(cityName)

    /**
     * Hydrates a tapped global PMTiles vector-tile pin into local Room SQLite:
     * 1. Immediately inserts a lightweight placeholder if absent so the map preview opens in < 30ms.
     * 2. Fetches the full place record from Cloudflare R2 `detail_shards` (cached in-memory LRU)
     *    and merges rich details (address, hours, website, phone, photo, cuisines, tags) into Room.
     *
     * Note: Purely read-only browsing NEVER writes to Supabase. Cloud hydration only happens on
     * actual user interaction (`Insert-on-Touch`) via [ensureCatalogPlaceEnqueuedForCloud].
     */
    suspend fun hydrateGlobalCatalogPin(stub: GlobalCatalogPinStub): Place {
        val existing = placeDao.getPlaceById(stub.id)?.toDomain()
        if (existing == null) {
            placeDao.insertMissingPlaces(listOf(PlaceEntity.fromDomain(stub.toPlaceholderPlace())))
        }
        val shardService = globalCatalogShardService ?: return existing ?: stub.toPlaceholderPlace()
        val hydrated = runCatching {
            shardService.fetchPlaceById(
                placeId = stub.id,
                countryCode = stub.countryCode,
                latitude = stub.latitude,
                longitude = stub.longitude,
            )
        }.getOrNull() ?: return existing ?: stub.toPlaceholderPlace()

        database.withTransaction {
            mergeCloudPlacesInternal(listOf(hydrated))
        }
        return placeDao.getPlaceById(stub.id)?.toDomain() ?: hydrated
    }

    /**
     * Pulls up to [limit] places from Cloudflare R2 `detail_shards` for a visible map viewport
     * and merges them into Room SQLite (zero Supabase DB load, instant on supported 11 countries).
     */
    suspend fun syncGlobalCatalogArea(
        south: Double,
        north: Double,
        west: Double,
        east: Double,
        countryHint: String? = null,
        limit: Int = 80,
    ): Int {
        val shardService = globalCatalogShardService ?: return 0
        if (!shardService.isConfigured) return 0
        val places = runCatching {
            shardService.fetchPlacesInBounds(
                south = south,
                north = north,
                west = west,
                east = east,
                countryHint = countryHint,
                limit = limit,
            )
        }.getOrDefault(emptyList())
        if (places.isEmpty()) return 0
        return mergeCloudPlaces(places)
    }

    suspend fun syncLivePlacesAround(
        latitude: Double,
        longitude: Double,
        cityHint: String,
        radiusMeters: Int = 3500,
    ): Result<Int> = syncLivePlacesAroundWithDetails(latitude, longitude, cityHint, radiusMeters).map { it.first }

    suspend fun syncLivePlacesAroundWithDetails(
        latitude: Double,
        longitude: Double,
        cityHint: String,
        radiusMeters: Int = 3500,
    ): Result<Pair<Int, List<String>>> {
        val fetched = liveDiscoveryService.fetchPlacesAround(
            latitude = latitude,
            longitude = longitude,
            radiusMeters = radiusMeters,
            cityHint = cityHint,
        )
        return fetched.map { places ->
            if (places.isEmpty()) {
                0 to emptyList()
            } else {
                // Single batch INSERT OR IGNORE; rowId == -1L means already present (zero N+1 SELECTs)
                val insertedRowIds = placeDao.insertMissingPlaces(places.map { PlaceEntity.fromDomain(it) })
                val addedCount = insertedRowIds.count { it != -1L }
                // Prioritize venues with websites or missing photos for immediate background enrichment
                val enrichCandidates = places
                    .filter { it.photoPaths.isEmpty() || it.communityRating == null }
                    .sortedByDescending { if (!it.website.isNullOrBlank()) 2 else 1 }
                    .map { it.id }
                addedCount to enrichCandidates
            }
        }
    }

    suspend fun enrichPlace(placeId: String): Boolean = withContext(Dispatchers.IO) {
        val existingEntity = placeDao.getPlaceById(placeId) ?: return@withContext false
        val place = existingEntity.toDomain()
        // Skip already-rich user-created places
        if (place.source == PlaceSource.USER_ADDED && place.photoPaths.isNotEmpty()) return@withContext false
        if (place.photoPaths.isNotEmpty() && place.communityRating != null && !place.openingHours.isNullOrBlank()) {
            return@withContext false
        }
        val patch = placeEnrichmentService.enrichPlace(place)
        if (!patch.hasUsefulData) return@withContext false

        val mergedPhotos = (place.photoPaths + patch.photoUrls).distinct().take(6)
        val mergedRating = place.communityRating ?: patch.communityRating
        val mergedReviewCount = if (place.communityRating == null && patch.communityRating != null) {
            patch.communityReviewCount ?: place.communityReviewCount
        } else {
            place.communityReviewCount
        }
        val mergedRatingSource = if (place.communityRating == null && patch.communityRating != null) {
            patch.ratingSource ?: place.ratingSource
        } else {
            place.ratingSource
        }

        val updated = place.copy(
            photoPaths = mergedPhotos,
            communityRating = mergedRating,
            communityReviewCount = mergedReviewCount,
            ratingSource = mergedRatingSource,
            website = place.website ?: patch.website,
            phone = place.phone ?: patch.phone,
            openingHours = place.openingHours ?: patch.openingHours,
            description = if (place.description.length < 48 && !patch.description.isNullOrBlank()) patch.description else place.description,
            priceTier = patch.priceTier ?: place.priceTier,
        )
        placeDao.upsertPlace(PlaceEntity.fromDomain(updated))
        true
    }

    suspend fun enrichPlacesBatch(placeIds: List<String>) = withContext(Dispatchers.IO) {
        // Bounded concurrency (chunked by 3) so network & battery stay polite
        placeIds.distinct().take(12).chunked(3).forEach { chunk ->
            chunk.forEach { id ->
                runCatching { enrichPlace(id) }
            }
        }
    }

    suspend fun searchLivePlacesOnline(
        query: String,
        cityHint: String,
    ): Result<Int> {
        val preset = SeedDataLoader.moroccoCities.firstOrNull {
            it.name.equals(cityHint, ignoreCase = true)
        }
        val coords = if (preset != null) {
            preset.latitude to preset.longitude
        } else {
            liveDiscoveryService.geocodeCityCenter(cityHint)
                ?: (SeedDataLoader.moroccoCities.first().latitude to SeedDataLoader.moroccoCities.first().longitude)
        }
        val fetched = liveDiscoveryService.searchPlacesOnline(
            queryText = query,
            centerLatitude = coords.first,
            centerLongitude = coords.second,
            cityHint = cityHint.ifBlank { preset?.name ?: "World" },
        )
        return fetched.map { places ->
            if (places.isEmpty()) {
                0
            } else {
                val insertedRowIds = placeDao.insertMissingPlaces(places.map { PlaceEntity.fromDomain(it) })
                insertedRowIds.count { it != -1L }
            }
        }
    }

    /**
     * Merges a paginated cloud community page (places + batched comments) into local Room cache.
     * Inserts new places AND upgrades existing cached places when Supabase has fresher photos,
     * ratings, opening hours, website, phone, or richer descriptions — enabling zero-reinstall
     * live catalog updates while preserving user-added local edits.
     * Returns (insertedPlacesCount, mergedCommentsCount).
     */
    suspend fun mergeCloudFeedPage(page: CloudFeedPage): Pair<Int, Int> {
        if (page.places.isEmpty() && page.comments.isEmpty()) return 0 to 0
        return database.withTransaction {
            val insertedPlaces = mergeCloudPlacesInternal(page.places)
            val mergedComments = if (page.comments.isNotEmpty()) {
                val referencedIds = page.comments.map { it.placeId }.distinct()
                val validPlaceIds = referencedIds
                    .chunked(500)
                    .flatMap { chunk -> placeDao.getExistingPlaceIds(chunk) }
                    .toHashSet()
                val eligible = page.comments.filter { it.placeId in validPlaceIds }
                if (eligible.isNotEmpty()) {
                    commentDao.insertMissingComments(eligible.map { PlaceCommentEntity.fromDomain(it) })
                        .count { it != -1L }
                } else {
                    0
                }
            } else {
                0
            }
            insertedPlaces to mergedComments
        }
    }

    suspend fun mergeCloudPlaces(places: List<Place>): Int {
        if (places.isEmpty()) return 0
        return database.withTransaction {
            mergeCloudPlacesInternal(places)
        }
    }

    private suspend fun mergeCloudPlacesInternal(cloudPlaces: List<Place>): Int {
        if (cloudPlaces.isEmpty()) return 0
        val existingById = cloudPlaces.map { it.id }
            .distinct()
            .chunked(500)
            .flatMap { chunk -> placeDao.getPlacesByIds(chunk) }
            .associateBy { it.id }

        val toInsert = mutableListOf<PlaceEntity>()
        val toUpgrade = mutableListOf<PlaceEntity>()

        for (remote in cloudPlaces) {
            val localEntity = existingById[remote.id]
            if (localEntity == null) {
                toInsert += PlaceEntity.fromDomain(remote)
            } else {
                val local = localEntity.toDomain()
                if (local.source == PlaceSource.USER_ADDED) continue
                val mergedPhotos = (local.photoPaths + remote.photoPaths).distinct().take(6)
                val mergedRating = remote.communityRating ?: local.communityRating
                val mergedReviewCount = maxOf(remote.communityReviewCount ?: 0, local.communityReviewCount ?: 0)
                    .takeIf { it > 0 }
                val mergedHours = local.openingHours?.takeIf { it.isNotBlank() } ?: remote.openingHours
                val mergedWebsite = local.website?.takeIf { it.isNotBlank() } ?: remote.website
                val mergedPhone = local.phone?.takeIf { it.isNotBlank() } ?: remote.phone
                val mergedAddress = local.address?.takeIf { it.isNotBlank() } ?: remote.address
                val mergedNeighborhood = local.neighborhood.takeIf { it.isNotBlank() } ?: remote.neighborhood
                val mergedCity = if (local.city.length <= 2 && remote.city.length > 2) remote.city else local.city
                val mergedCuisines = if (remote.cuisines.size > local.cuisines.size || (local.cuisines.size <= 1 && remote.cuisines.isNotEmpty() && remote.cuisines != local.cuisines)) {
                    remote.cuisines
                } else {
                    local.cuisines
                }
                val mergedTags = (local.tags + remote.tags).distinct().take(8)
                val mergedDescription = if (remote.description.length > local.description.length) {
                    remote.description
                } else {
                    local.description
                }
                val changed = mergedPhotos != local.photoPaths ||
                    mergedRating != local.communityRating ||
                    mergedReviewCount != local.communityReviewCount ||
                    mergedHours != local.openingHours ||
                    mergedWebsite != local.website ||
                    mergedPhone != local.phone ||
                    mergedAddress != local.address ||
                    mergedNeighborhood != local.neighborhood ||
                    mergedCity != local.city ||
                    mergedCuisines != local.cuisines ||
                    mergedTags != local.tags ||
                    mergedDescription != local.description
                if (changed) {
                    toUpgrade += PlaceEntity.fromDomain(
                        local.copy(
                            photoPaths = mergedPhotos,
                            communityRating = mergedRating,
                            communityReviewCount = mergedReviewCount,
                            ratingSource = remote.ratingSource ?: local.ratingSource,
                            openingHours = mergedHours,
                            website = mergedWebsite,
                            phone = mergedPhone,
                            address = mergedAddress,
                            neighborhood = mergedNeighborhood,
                            city = mergedCity,
                            cuisines = mergedCuisines,
                            tags = mergedTags,
                            description = mergedDescription,
                        ),
                    )
                }
            }
        }

        val insertedCount = if (toInsert.isNotEmpty()) {
            placeDao.insertMissingPlaces(toInsert).count { it != -1L }
        } else {
            0
        }
        if (toUpgrade.isNotEmpty()) {
            placeDao.upsertPlaces(toUpgrade)
        }
        return insertedCount
    }

    suspend fun mergeCloudComments(comments: List<PlaceComment>): Int {
        if (comments.isEmpty()) return 0
        return database.withTransaction {
            val referencedIds = comments.map { it.placeId }.distinct()
            val validPlaceIds = referencedIds
                .chunked(500)
                .flatMap { chunk -> placeDao.getExistingPlaceIds(chunk) }
                .toHashSet()
            val eligible = comments.filter { it.placeId in validPlaceIds }
            if (eligible.isNotEmpty()) {
                commentDao.insertMissingComments(eligible.map { PlaceCommentEntity.fromDomain(it) })
                    .count { it != -1L }
            } else {
                0
            }
        }
    }

    suspend fun updatePrivacyAndNotificationSettings(
        isPrivateAccount: Boolean? = null,
        showTasteScoreOnProfile: Boolean? = null,
        notifyNearbySpots: Boolean? = null,
        notifyReactionsAndComments: Boolean? = null,
        notifyWeeklyRecap: Boolean? = null,
        homeCity: String? = null,
        preferredCategories: Set<PlaceCategory>? = null,
        homeCountry: String? = null,
    ) {
        preferencesStore.update { current ->
            current.copy(
                isPrivateAccount = isPrivateAccount ?: current.isPrivateAccount,
                showTasteScoreOnProfile = showTasteScoreOnProfile ?: current.showTasteScoreOnProfile,
                notifyNearbySpots = notifyNearbySpots ?: current.notifyNearbySpots,
                notifyReactionsAndComments = notifyReactionsAndComments ?: current.notifyReactionsAndComments,
                notifyWeeklyRecap = notifyWeeklyRecap ?: current.notifyWeeklyRecap,
                homeCountry = homeCountry?.trim()?.take(60) ?: current.homeCountry,
                homeCity = homeCity?.trim()?.take(48)?.ifEmpty { current.homeCity } ?: current.homeCity,
                preferredCategories = preferredCategories ?: current.preferredCategories,
            )
        }
    }

    suspend fun saveProfessionalProfile(profile: com.starnook.app.domain.model.ProfessionalProfile) {
        preferencesStore.update { current ->
            val sanitized = profile.copy(
                businessName = profile.businessName.trim().take(80),
                creatorSpecialty = profile.creatorSpecialty.trim().take(60),
                country = profile.country.trim().take(60),
                city = profile.city.trim().take(48),
                address = profile.address.trim().take(140),
                openingHours = profile.openingHours.trim().take(120),
                phone = profile.phone.trim().take(32),
                website = profile.website.trim().take(140),
                venuePhotoPaths = profile.venuePhotoPaths.take(10),
                menuItems = profile.menuItems.take(40),
            )
            val updated = current.copy(
                professionalProfile = sanitized,
                businessAccountName = if (sanitized.isProfessional) sanitized.businessName.ifBlank { current.displayName } else null,
                businessAccountCity = if (sanitized.isProfessional) sanitized.city.ifBlank { current.homeCity } else null,
            )
            updated.copy(linkedAccounts = snapshotActiveAccountIntoLinked(updated))
        }
    }

    suspend fun updateMediaAndDataSettings(
        imageQuality: com.starnook.app.domain.model.ImageQualityMode? = null,
        autoplay: Boolean? = null,
        dataSaver: Boolean? = null,
    ) {
        preferencesStore.update { current ->
            val nextDataSaver = dataSaver ?: current.dataSaverMode
            val nextQuality = when {
                imageQuality != null -> imageQuality
                dataSaver == true -> com.starnook.app.domain.model.ImageQualityMode.DATA_SAVER
                else -> current.mediaImageQuality
            }
            val nextAutoplay = when {
                autoplay != null -> autoplay
                dataSaver == true -> false
                else -> current.mediaAutoplay
            }
            current.copy(
                mediaImageQuality = nextQuality,
                mediaAutoplay = nextAutoplay,
                dataSaverMode = nextDataSaver,
            )
        }
    }

    suspend fun registerBusinessAccount(venueName: String, city: String) {
        val cleanVenue = venueName.trim().take(80)
        val cleanCity = city.trim().take(48)
        if (cleanVenue.isBlank()) return
        preferencesStore.update { current ->
            current.copy(
                businessAccountName = cleanVenue,
                businessAccountCity = cleanCity.ifBlank { current.homeCity },
            )
        }
    }

    suspend fun toggleWantToTry(placeId: String) = interactionMutex.withLock {
        val decision = rateLimiter.tryAcquire("save:$placeId", SlidingWindowRateLimiter.Policies.INTERACTION_TOGGLE)
        if (decision is SlidingWindowRateLimiter.Decision.Denied) return@withLock

        val now = System.currentTimeMillis()
        var savedEntity: SavedPlaceEntity? = null
        database.withTransaction {
            if (savedPlaceDao.exists(placeId)) {
                savedPlaceDao.deleteByPlaceId(placeId)
            } else {
                val entity = SavedPlaceEntity(placeId = placeId, savedAtEpochMs = now)
                savedPlaceDao.upsert(entity)
                savedEntity = entity
            }
        }
        if (savedEntity != null) {
            ensureCatalogPlaceEnqueuedForCloud(placeId, now)
            enqueueOutbox(
                entityType = "SAVED_PLACE",
                entityId = placeId,
                operation = SyncOutboxEntity.OP_UPSERT,
                payloadJson = compactJson.encodeToString(savedEntity!!.toDomain()),
            )
        } else {
            enqueueOutbox(
                entityType = "SAVED_PLACE",
                entityId = placeId,
                operation = SyncOutboxEntity.OP_DELETE,
                payloadJson = """{"placeId":"$placeId"}""",
            )
        }
    }

    suspend fun toggleFavorite(placeId: String) = interactionMutex.withLock {
        val decision = rateLimiter.tryAcquire("fav:$placeId", SlidingWindowRateLimiter.Policies.INTERACTION_TOGGLE)
        if (decision is SlidingWindowRateLimiter.Decision.Denied) return@withLock

        val updated = database.withTransaction {
            val current = postInteractionDao.getByPlaceId(placeId)?.toDomain() ?: PostInteraction(placeId = placeId)
            val nextFav = !current.isFavorited
            val nextEmoji = if (nextFav && current.reactionEmoji == null) {
                "❤️"
            } else if (!nextFav && current.reactionEmoji == "❤️") {
                null
            } else {
                current.reactionEmoji
            }
            val next = current.copy(
                isFavorited = nextFav,
                reactionEmoji = nextEmoji,
                updatedAtEpochMs = System.currentTimeMillis(),
            )
            postInteractionDao.upsert(PostInteractionEntity.fromDomain(next))
            next
        }
        ensureCatalogPlaceEnqueuedForCloud(placeId, updated.updatedAtEpochMs)
        enqueueOutbox(
            entityType = "INTERACTION",
            entityId = placeId,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = compactJson.encodeToString(updated),
        )
    }

    suspend fun setReactionEmoji(placeId: String, emoji: String?) = interactionMutex.withLock {
        val updated = database.withTransaction {
            val current = postInteractionDao.getByPlaceId(placeId)?.toDomain() ?: PostInteraction(placeId = placeId)
            val toggled = if (current.reactionEmoji == emoji) null else emoji
            val favorited = if (toggled == "❤️") true else current.isFavorited
            val next = current.copy(
                isFavorited = favorited,
                reactionEmoji = toggled,
                updatedAtEpochMs = System.currentTimeMillis(),
            )
            postInteractionDao.upsert(PostInteractionEntity.fromDomain(next))
            next
        }
        ensureCatalogPlaceEnqueuedForCloud(placeId, updated.updatedAtEpochMs)
        enqueueOutbox(
            entityType = "INTERACTION",
            entityId = placeId,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = compactJson.encodeToString(updated),
        )
    }

    suspend fun setStarRating(placeId: String, stars: Int?, isSuperstar: Boolean) = interactionMutex.withLock {
        val updated = database.withTransaction {
            val current = postInteractionDao.getByPlaceId(placeId)?.toDomain() ?: PostInteraction(placeId = placeId)
            val normalizedStars = if (isSuperstar) 5 else stars?.coerceIn(1, 5)
            val next = current.copy(
                starRating = normalizedStars,
                isSuperstar = isSuperstar,
                isFavorited = if (isSuperstar) true else current.isFavorited,
                updatedAtEpochMs = System.currentTimeMillis(),
            )
            postInteractionDao.upsert(PostInteractionEntity.fromDomain(next))
            next
        }
        ensureCatalogPlaceEnqueuedForCloud(placeId, updated.updatedAtEpochMs)
        enqueueOutbox(
            entityType = "INTERACTION",
            entityId = placeId,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = compactJson.encodeToString(updated),
        )
    }

    suspend fun toggleRepost(placeId: String) = interactionMutex.withLock {
        val decision = rateLimiter.tryAcquire("repost:$placeId", SlidingWindowRateLimiter.Policies.INTERACTION_TOGGLE)
        if (decision is SlidingWindowRateLimiter.Decision.Denied) return@withLock

        val updated = database.withTransaction {
            val current = postInteractionDao.getByPlaceId(placeId)?.toDomain() ?: PostInteraction(placeId = placeId)
            val next = current.copy(
                isReposted = !current.isReposted,
                updatedAtEpochMs = System.currentTimeMillis(),
            )
            postInteractionDao.upsert(PostInteractionEntity.fromDomain(next))
            next
        }
        ensureCatalogPlaceEnqueuedForCloud(placeId, updated.updatedAtEpochMs)
        enqueueOutbox(
            entityType = "INTERACTION",
            entityId = placeId,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = compactJson.encodeToString(updated),
        )
    }

    suspend fun addCustomPlace(
        name: String,
        categories: List<PlaceCategory>,
        city: String,
        neighborhood: String,
        address: String?,
        priceTier: PriceTier,
        cuisines: List<String>,
        description: String,
        latitude: Double,
        longitude: Double,
        photoPaths: List<String> = emptyList(),
    ): Result<Place> {
        val decision = rateLimiter.tryAcquire("place_create", SlidingWindowRateLimiter.Policies.PLACE_CREATE)
        if (decision is SlidingWindowRateLimiter.Decision.Denied) {
            return Result.failure(IllegalStateException("Please wait a moment before publishing another place"))
        }
        val cleanName = name.trim().take(120)
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Place name must be at least 2 characters"))
        }
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            return Result.failure(IllegalArgumentException("Invalid coordinates"))
        }

        val now = System.currentTimeMillis()
        val accents = listOf(0xFF0C4137, 0xFF06D6A0, 0xFF135E4F, 0xFF287363, 0xFF1B4D43)
        val safePhotos = photoPaths.filter { imageStorage.isOwnedPhotoPath(it) }.take(5)
        val place = buildCustomPlace(
            id = "user-${UUID.randomUUID()}",
            createdAtEpochMs = now,
            accentColorHex = accents[(now % accents.size).toInt()],
            name = cleanName,
            categories = categories,
            city = city,
            neighborhood = neighborhood,
            address = address,
            priceTier = priceTier,
            cuisines = cuisines,
            description = description,
            latitude = latitude,
            longitude = longitude,
            photoPaths = safePhotos,
        )
        database.withTransaction {
            placeDao.upsertPlace(PlaceEntity.fromDomain(place))
        }
        enqueueOutbox(
            entityType = "PLACE",
            entityId = place.id,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = compactJson.encodeToString(place),
        )
        return Result.success(place)
    }

    suspend fun updateCustomPlace(
        placeId: String,
        name: String,
        categories: List<PlaceCategory>,
        city: String,
        neighborhood: String,
        address: String?,
        priceTier: PriceTier,
        cuisines: List<String>,
        description: String,
        latitude: Double,
        longitude: Double,
        photoPaths: List<String>,
    ): Place? {
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        val safePhotos = photoPaths.filter { imageStorage.isOwnedPhotoPath(it) }.take(5)
        var removedPhotos: List<String> = emptyList()
        val updated = database.withTransaction {
            val existing = placeDao.getPlaceById(placeId)?.toDomain() ?: return@withTransaction null
            if (existing.source != PlaceSource.USER_ADDED) return@withTransaction null
            removedPhotos = existing.photoPaths.filterNot { it in safePhotos }
            val next = buildCustomPlace(
                id = existing.id,
                createdAtEpochMs = existing.createdAtEpochMs,
                accentColorHex = existing.accentColorHex,
                name = name.trim().take(120),
                categories = categories,
                city = city,
                neighborhood = neighborhood,
                address = address,
                priceTier = priceTier,
                cuisines = cuisines,
                description = description,
                latitude = latitude,
                longitude = longitude,
                photoPaths = safePhotos,
                existing = existing,
            )
            placeDao.upsertPlace(PlaceEntity.fromDomain(next))
            next
        } ?: return null

        removedPhotos.forEach { imageStorage.deletePhoto(it) }
        enqueueOutbox(
            entityType = "PLACE",
            entityId = updated.id,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = compactJson.encodeToString(updated),
        )
        return updated
    }

    suspend fun deleteCustomPlace(placeId: String): Boolean = rankingMutex.withLock {
        var photosToDelete: List<String> = emptyList()
        val deleted = database.withTransaction {
            val existing = placeDao.getPlaceById(placeId)?.toDomain() ?: return@withTransaction false
            if (existing.source != PlaceSource.USER_ADDED) return@withTransaction false

            val allVisits = visitDao.getAll().map { it.toDomain() }
            val placeVisits = allVisits.filter { it.placeId == placeId }
            val affectedTiers = placeVisits.mapNotNull { it.tier }.toSet()

            photosToDelete = placeVisits.flatMap { it.photoPaths } + existing.photoPaths

            visitDao.deleteByPlaceId(placeId)
            savedPlaceDao.deleteByPlaceId(placeId)
            collectionDao.removeMembershipsForPlace(placeId)
            commentDao.deleteByPlaceId(placeId)
            postInteractionDao.deleteByPlaceId(placeId)
            placeDao.deleteUserAddedPlaceById(placeId)

            if (affectedTiers.isNotEmpty()) {
                val remainingAll = visitDao.getAll().map { it.toDomain() }
                val recalibrated = affectedTiers.flatMap { tier ->
                    val inTier = remainingAll.filter { it.tier == tier }
                        .sortedBy { it.rankPositionInTier ?: Int.MAX_VALUE }
                    RankingEngine.scoreOrderedList(tier, inTier)
                }
                if (recalibrated.isNotEmpty()) {
                    visitDao.upsertAll(recalibrated.map { VisitEntity.fromDomain(it) })
                }
            }
            true
        }
        if (deleted) {
            photosToDelete.forEach { imageStorage.deletePhoto(it) }
            enqueueOutbox(
                entityType = "PLACE",
                entityId = placeId,
                operation = SyncOutboxEntity.OP_DELETE,
                payloadJson = """{"id":"$placeId"}""",
            )
        }
        deleted
    }

    private fun buildCustomPlace(
        id: String,
        createdAtEpochMs: Long,
        accentColorHex: Long,
        name: String,
        categories: List<PlaceCategory>,
        city: String,
        neighborhood: String,
        address: String?,
        priceTier: PriceTier,
        cuisines: List<String>,
        description: String,
        latitude: Double,
        longitude: Double,
        photoPaths: List<String>,
        existing: Place? = null,
    ): Place {
        val normalizedCats = categories.distinct().ifEmpty { listOf(PlaceCategory.CAFE) }
        val trimmedCity = city.trim().take(48).ifEmpty { "Rabat" }
        return Place(
            id = id,
            name = name.trim().take(120),
            category = normalizedCats.first(),
            categories = normalizedCats,
            cuisines = cuisines.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(8)
                .ifEmpty { normalizedCats.map { it.displayName } },
            tags = existing?.tags ?: listOf("Personal Find"),
            countryCode = existing?.countryCode ?: "MA",
            city = trimmedCity,
            neighborhood = neighborhood.trim().take(64).ifEmpty { trimmedCity },
            address = address?.trim()?.take(160)?.takeIf { it.isNotEmpty() },
            latitude = latitude,
            longitude = longitude,
            priceTier = priceTier,
            description = description.trim().take(600).ifEmpty {
                "${normalizedCats.joinToString(" & ") { it.displayName }} in $trimmedCity"
            },
            openingHours = existing?.openingHours,
            website = existing?.website,
            phone = existing?.phone,
            signatureItems = existing?.signatureItems ?: emptyList(),
            accentColorHex = accentColorHex,
            source = PlaceSource.USER_ADDED,
            createdAtEpochMs = createdAtEpochMs,
            photoPaths = photoPaths,
        )
    }

    suspend fun addComment(placeId: String, body: String, parentCommentId: String? = null): Boolean {
        val trimmed = body.trim().take(500)
        if (trimmed.isEmpty()) return false
        val decision = rateLimiter.tryAcquire("comment:$placeId", SlidingWindowRateLimiter.Policies.COMMENT_POST)
        if (decision is SlidingWindowRateLimiter.Decision.Denied) return false

        val prefs = preferencesFlow.first()
        val comment = PlaceComment(
            id = "cmt-${UUID.randomUUID()}",
            placeId = placeId,
            authorName = prefs.displayName,
            authorHandle = prefs.handle,
            body = trimmed,
            createdAtEpochMs = System.currentTimeMillis(),
            parentCommentId = parentCommentId,
            likeCount = 0,
            isLikedByMe = false,
        )
        database.withTransaction {
            commentDao.upsert(PlaceCommentEntity.fromDomain(comment))
        }
        ensureCatalogPlaceEnqueuedForCloud(placeId, comment.createdAtEpochMs)
        enqueueOutbox(
            entityType = "COMMENT",
            entityId = comment.id,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = compactJson.encodeToString(comment),
        )
        return true
    }

    suspend fun toggleCommentLike(commentId: String) {
        val decision = rateLimiter.tryAcquire("comment_like:$commentId", SlidingWindowRateLimiter.Policies.INTERACTION_TOGGLE)
        if (decision is SlidingWindowRateLimiter.Decision.Denied) return
        commentDao.toggleLikeAtomic(commentId)
    }

    suspend fun deleteComment(commentId: String): Boolean {
        val prefs = preferencesFlow.first()
        val ownedHandles = (setOf(prefs.handle) + prefs.linkedAccounts.map { it.handle })
            .map { it.lowercase() }
            .toSet()

        val deleted = database.withTransaction {
            val existing = commentDao.getById(commentId) ?: return@withTransaction false
            if (existing.authorHandle.lowercase() !in ownedHandles) {
                return@withTransaction false
            }
            commentDao.deleteThreadById(commentId)
            true
        }
        if (deleted) {
            enqueueOutbox(
                entityType = "COMMENT",
                entityId = commentId,
                operation = SyncOutboxEntity.OP_DELETE,
                payloadJson = """{"id":"$commentId"}""",
            )
        }
        return deleted
    }

    suspend fun saveVisitWithRanking(
        existingVisitId: String?,
        placeId: String,
        visitedAtEpochMs: Long,
        tier: RankingTier?,
        insertionIndexInTier: Int?,
        favoriteDishes: List<String>,
        tags: List<String>,
        privateNote: String,
        photoPaths: List<String>,
        companions: String,
    ) = rankingMutex.withLock {
        val now = System.currentTimeMillis()
        val visitId = existingVisitId ?: "visit-${UUID.randomUUID()}"
        val safePhotos = photoPaths.filter { imageStorage.isOwnedPhotoPath(it) }.take(5)

        val savedVisits = database.withTransaction {
            val allVisits = visitDao.getAll().map { it.toDomain() }
            val previousVisit = allVisits.firstOrNull { it.id == visitId }

            val draftVisit = Visit(
                id = visitId,
                placeId = placeId,
                visitedAtEpochMs = visitedAtEpochMs,
                tier = tier,
                rankPositionInTier = null,
                personalScore = null,
                favoriteDishes = favoriteDishes.map { it.trim().take(60) }.filter { it.isNotEmpty() }.distinct().take(10),
                tags = tags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(10),
                privateNote = privateNote.trim().take(1000),
                photoPaths = safePhotos,
                companions = companions.trim().take(120),
                updatedAtEpochMs = now,
            )

            val toUpsert = mutableListOf<Visit>()

            val oldTier = previousVisit?.tier
            if (oldTier != null && oldTier != tier) {
                val remainingInOldTier = allVisits.filter { it.tier == oldTier && it.id != visitId }
                    .sortedBy { it.rankPositionInTier ?: Int.MAX_VALUE }
                toUpsert += RankingEngine.scoreOrderedList(oldTier, remainingInOldTier)
            }

            if (tier != null) {
                val existingInTargetTier = allVisits.filter { it.tier == tier && it.id != visitId }
                val index = insertionIndexInTier ?: 0
                toUpsert += RankingEngine.recalibrateTier(
                    tier = tier,
                    existingTierVisits = existingInTargetTier,
                    targetVisit = draftVisit,
                    targetIndex = index,
                )
            } else {
                toUpsert += draftVisit.copy(tier = null, rankPositionInTier = null, personalScore = null)
            }

            visitDao.upsertAll(toUpsert.map { VisitEntity.fromDomain(it) })
            savedPlaceDao.deleteByPlaceId(placeId)
            toUpsert.firstOrNull { it.id == visitId }
        }
        if (savedVisits != null) {
            ensureCatalogPlaceEnqueuedForCloud(placeId, now)
            enqueueOutbox(
                entityType = "VISIT",
                entityId = savedVisits.id,
                operation = SyncOutboxEntity.OP_UPSERT,
                payloadJson = compactJson.encodeToString(savedVisits),
            )
        }
    }

    suspend fun moveRankedVisit(visitId: String, moveUp: Boolean) = rankingMutex.withLock {
        database.withTransaction {
            val allVisits = visitDao.getAll().map { it.toDomain() }
            val target = allVisits.firstOrNull { it.id == visitId } ?: return@withTransaction
            val tier = target.tier ?: return@withTransaction
            val ordered = allVisits.filter { it.tier == tier }
                .sortedWith(compareBy<Visit>({ it.rankPositionInTier ?: Int.MAX_VALUE }, { -(it.personalScore ?: 0.0) }))
                .toMutableList()
            val currentIdx = ordered.indexOfFirst { it.id == visitId }
            if (currentIdx == -1) return@withTransaction
            val newIdx = if (moveUp) currentIdx - 1 else currentIdx + 1
            if (newIdx !in ordered.indices) return@withTransaction
            val moved = ordered.removeAt(currentIdx)
            ordered.add(newIdx, moved)
            val recalibrated = RankingEngine.scoreOrderedList(tier, ordered)
            visitDao.upsertAll(recalibrated.map { VisitEntity.fromDomain(it) })
        }
    }

    suspend fun deleteVisit(visitId: String) = rankingMutex.withLock {
        var photosToDelete: List<String> = emptyList()
        val deleted = database.withTransaction {
            val allVisits = visitDao.getAll().map { it.toDomain() }
            val target = allVisits.firstOrNull { it.id == visitId } ?: return@withTransaction false
            photosToDelete = target.photoPaths
            visitDao.deleteById(visitId)
            val tier = target.tier
            if (tier != null) {
                val remaining = allVisits.filter { it.tier == tier && it.id != visitId }
                    .sortedBy { it.rankPositionInTier ?: Int.MAX_VALUE }
                val recalibrated = RankingEngine.scoreOrderedList(tier, remaining)
                if (recalibrated.isNotEmpty()) {
                    visitDao.upsertAll(recalibrated.map { VisitEntity.fromDomain(it) })
                }
            }
            true
        }
        if (deleted) {
            photosToDelete.forEach { imageStorage.deletePhoto(it) }
            enqueueOutbox(
                entityType = "VISIT",
                entityId = visitId,
                operation = SyncOutboxEntity.OP_DELETE,
                payloadJson = """{"id":"$visitId"}""",
            )
        }
    }

    suspend fun createCollection(title: String, description: String, accentColorHex: Long): PlaceCollection {
        val now = System.currentTimeMillis()
        val collection = PlaceCollection(
            id = "col-${UUID.randomUUID()}",
            title = title.trim().take(80),
            description = description.trim().take(240),
            accentColorHex = accentColorHex,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        collectionDao.upsertCollection(CollectionEntity.fromDomain(collection))
        enqueueOutbox(
            entityType = "COLLECTION",
            entityId = collection.id,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = compactJson.encodeToString(collection),
        )
        return collection
    }

    suspend fun renameCollection(collection: PlaceCollection, newTitle: String, newDescription: String) {
        val updated = collection.copy(
            title = newTitle.trim().take(80),
            description = newDescription.trim().take(240),
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        collectionDao.upsertCollection(CollectionEntity.fromDomain(updated))
        enqueueOutbox(
            entityType = "COLLECTION",
            entityId = updated.id,
            operation = SyncOutboxEntity.OP_UPSERT,
            payloadJson = compactJson.encodeToString(updated),
        )
    }

    suspend fun deleteCollection(collectionId: String) {
        collectionDao.deleteCollection(collectionId)
        enqueueOutbox(
            entityType = "COLLECTION",
            entityId = collectionId,
            operation = SyncOutboxEntity.OP_DELETE,
            payloadJson = """{"id":"$collectionId"}""",
        )
    }

    suspend fun toggleCollectionMembership(collectionId: String, placeId: String) = interactionMutex.withLock {
        database.withTransaction {
            if (collectionDao.membershipExists(collectionId, placeId)) {
                collectionDao.removeMembership(collectionId, placeId)
            } else {
                collectionDao.addMembership(
                    CollectionMembershipEntity(
                        collectionId = collectionId,
                        placeId = placeId,
                        addedAtEpochMs = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    suspend fun importCompressedPhoto(uri: Uri): String? = imageStorage.importAndCompress(uri)

    suspend fun decodePreviewBitmap(uri: Uri): Bitmap? = imageStorage.decodePreviewBitmap(uri)

    suspend fun importCroppedAvatar(
        uri: Uri,
        zoom: Float,
        normOffsetX: Float,
        normOffsetY: Float,
        rotationDegrees: Float,
    ): String? = imageStorage.importAndCropAvatar(
        uri = uri,
        zoom = zoom,
        normOffsetX = normOffsetX,
        normOffsetY = normOffsetY,
        rotationDegrees = rotationDegrees,
    )

    suspend fun clearImageCache() {
        val prefs = preferencesFlow.first()
        val activePaths = buildSet {
            prefs.avatarPath?.let(::add)
            prefs.linkedAccounts.mapNotNull { it.avatarPath }.forEach(::add)
            placeDao.getUserAddedPlaces().forEach { addAll(it.photoPaths) }
            visitDao.getAll().forEach { addAll(it.photoPaths) }
        }
        imageStorage.clearNonActiveCaches(activePaths)
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val payload = StarNookBackupPayload(
            exportedAtEpochMs = System.currentTimeMillis(),
            preferences = preferencesFlow.first(),
            customPlaces = placeDao.getUserAddedPlaces().map { it.toDomain() },
            savedPlaces = savedPlaceDao.getAll().map { it.toDomain() },
            visits = visitDao.getAll().map { it.toDomain() },
            collections = collectionDao.getCollections().map { it.toDomain() },
            collectionMemberships = collectionDao.getMemberships().map { it.toDomain() },
            comments = commentDao.getAll().map { it.toDomain() },
            postInteractions = postInteractionDao.getAll().map { it.toDomain() },
        )
        val payloadStr = backupJson.encodeToString(payload)
        val envelope = VerifiedBackupEnvelope(
            sha256Hex = sha256Hex(payloadStr),
            payloadJson = payloadStr,
        )
        backupJson.encodeToString(envelope)
    }

    suspend fun importBackupJson(rawJson: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (rawJson.length > MAX_BACKUP_JSON_CHARS) {
                error("Backup archive exceeds 10 MB limit")
            }

            val payloadStr = if (rawJson.contains("\"starnook-backup-v2\"")) {
                val envelope = backupJson.decodeFromString<VerifiedBackupEnvelope>(rawJson)
                val expected = sha256Hex(envelope.payloadJson)
                if (!MessageDigest.isEqual(expected.toByteArray(), envelope.sha256Hex.lowercase().toByteArray())) {
                    error("Backup archive checksum verification failed (corrupted or modified file)")
                }
                envelope.payloadJson
            } else {
                rawJson
            }

            val payload = backupJson.decodeFromString<StarNookBackupPayload>(payloadStr)
            if (payload.schemaVersion !in 1..3) {
                error("Unsupported backup schemaVersion=${payload.schemaVersion}")
            }

            // Sanitize imported file paths to block path-traversal references outside owned photosDir
            val sanitizedPlaces = payload.customPlaces.filter {
                it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 && it.name.isNotBlank()
            }.map { place ->
                place.copy(
                    name = place.name.trim().take(120),
                    source = PlaceSource.USER_ADDED,
                    photoPaths = sanitizeImportedPhotoPaths(place.photoPaths),
                )
            }
            val sanitizedVisits = payload.visits.map { visit ->
                visit.copy(photoPaths = sanitizeImportedPhotoPaths(visit.photoPaths))
            }
            val sanitizedPrefs = payload.preferences.copy(
                onboardingCompleted = true,
                avatarPath = payload.preferences.avatarPath?.takeIf { imageStorage.isAllowedAvatarPath(it) },
                // Imported backups from untrusted JSON must not grant unverified cloud-verified badges
                isVerified = false,
            )

            database.withTransaction {
                if (sanitizedPlaces.isNotEmpty()) {
                    placeDao.insertMissingPlaces(sanitizedPlaces.map { PlaceEntity.fromDomain(it) })
                }
                if (payload.savedPlaces.isNotEmpty()) {
                    savedPlaceDao.upsertAll(payload.savedPlaces.map { SavedPlaceEntity.fromDomain(it) })
                }
                if (sanitizedVisits.isNotEmpty()) {
                    visitDao.upsertAll(sanitizedVisits.map { VisitEntity.fromDomain(it) })
                }
                if (payload.collections.isNotEmpty()) {
                    collectionDao.upsertCollections(payload.collections.map { CollectionEntity.fromDomain(it) })
                }
                if (payload.collectionMemberships.isNotEmpty()) {
                    collectionDao.addMemberships(
                        payload.collectionMemberships.map { CollectionMembershipEntity.fromDomain(it) },
                    )
                }
                if (payload.comments.isNotEmpty()) {
                    commentDao.upsertAll(payload.comments.map { PlaceCommentEntity.fromDomain(it) })
                }
                if (payload.postInteractions.isNotEmpty()) {
                    postInteractionDao.upsertAll(payload.postInteractions.map { PostInteractionEntity.fromDomain(it) })
                }
                preferencesStore.update { sanitizedPrefs }
            }
            Unit
        }.onFailure { err ->
            errorTracker?.recordError("backup_import", err)
        }
    }

    suspend fun deleteAllUserData() = rankingMutex.withLock {
        database.withTransaction {
            collectionDao.clearAllUserTracking(
                savedPlaceDao = savedPlaceDao,
                visitDao = visitDao,
                placeDao = placeDao,
                commentDao = commentDao,
                postInteractionDao = postInteractionDao,
                syncOutboxDao = syncOutboxDao,
            )
            preferencesStore.resetAll()
        }
        imageStorage.clearAllPhotos()
    }

    /**
     * Insert-on-Touch: when a user actually interacts (save, visit, rate, comment) with a global
     * R2 catalog place (`ov:*`, `osm:*`, `michelin:*`), enqueue a `CATALOG_PLACE` hydration RPC
     * strictly BEFORE the child row (`createdAtEpochMs = beforeEpochMs - 1`) so Supabase foreign
     * keys always succeed even for the ~4.9M venues outside the initial 120k Supabase seed.
     */
    private suspend fun ensureCatalogPlaceEnqueuedForCloud(placeId: String, beforeEpochMs: Long) {
        if (!GlobalCatalogShardService.isGlobalCatalogPlaceId(placeId)) return
        if (!cloudHydratedPlaceIds.add(placeId)) return
        val local = placeDao.getPlaceById(placeId)?.toDomain() ?: run {
            cloudHydratedPlaceIds.remove(placeId)
            return
        }
        runCatching {
            val item = SyncOutboxEntity(
                id = "sync-cat-${UUID.randomUUID()}",
                entityType = "CATALOG_PLACE",
                entityId = local.id,
                operation = SyncOutboxEntity.OP_UPSERT,
                payloadJson = compactJson.encodeToString(local),
                idempotencyKey = "CATALOG_PLACE:${local.id}",
                createdAtEpochMs = (beforeEpochMs - 1L).coerceAtLeast(1L),
            )
            syncOutboxDao.enqueue(item)
        }.onFailure { err ->
            cloudHydratedPlaceIds.remove(placeId)
            errorTracker?.recordError("catalog_place_outbox_enqueue", err, severity = "warning")
        }
    }

    private suspend fun enqueueOutbox(
        entityType: String,
        entityId: String,
        operation: String,
        payloadJson: String,
    ) {
        runCatching {
            val now = System.currentTimeMillis()
            val item = SyncOutboxEntity(
                id = "sync-${UUID.randomUUID()}",
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payloadJson = payloadJson,
                idempotencyKey = "$entityType:$entityId:$operation:$now:${UUID.randomUUID().toString().take(8)}",
                createdAtEpochMs = now,
            )
            syncOutboxDao.enqueue(item)
        }.onFailure { err ->
            errorTracker?.recordError("sync_outbox_enqueue", err, severity = "warning")
        }
    }

    private fun sanitizeImportedPhotoPaths(paths: List<String>): List<String> =
        paths.filter { path ->
            path.startsWith("https://", ignoreCase = true) || imageStorage.isOwnedPhotoPath(path)
        }.take(5)

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MAX_BACKUP_JSON_CHARS = 10 * 1024 * 1024
    }
}
