package com.starnook.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.starnook.app.core.CostAndQuotaGuard
import com.starnook.app.core.ErrorTracker
import com.starnook.app.core.GrowthAnalyticsTracker
import com.starnook.app.data.auth.AuthGateway
import com.starnook.app.data.remote.GlobalCatalogPinStub
import com.starnook.app.data.repository.StarNookRepository
import com.starnook.app.data.seed.SeedDataLoader
import com.starnook.app.data.sync.CloudSyncGateway
import com.starnook.app.data.sync.CloudSyncSummary
import com.starnook.app.data.sync.LocalOnlySyncGateway
import com.starnook.app.domain.model.AppLanguage
import com.starnook.app.domain.model.AuthProvider
import com.starnook.app.domain.model.CollectionMembership
import com.starnook.app.domain.model.LinkedAccount
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceCollection
import com.starnook.app.domain.model.PlaceComment
import com.starnook.app.domain.model.PlaceRecommendation
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PlaceWithUserState
import com.starnook.app.domain.model.PostInteraction
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.model.TasteProfileSummary
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.domain.model.UserPreferences
import com.starnook.app.domain.model.Visit
import com.starnook.app.domain.recommendation.RecommendationEngine
import com.starnook.app.domain.taste.TasteProfileCalculator
import com.starnook.app.workers.WorkScheduler
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Collections

data class DiscoverFilterState(
    val query: String = "",
    val selectedCategory: PlaceCategory? = null,
    val selectedCity: String? = null,
    val selectedPriceTier: PriceTier? = null,
)

data class StarNookUiState(
    val isReady: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val places: List<Place> = emptyList(),
    val placesById: Map<String, Place> = emptyMap(),
    val savedPlaceIds: Set<String> = emptySet(),
    val visits: List<Visit> = emptyList(),
    val visitsByPlaceId: Map<String, List<Visit>> = emptyMap(),
    val rankedVisits: List<Visit> = emptyList(),
    val collections: List<PlaceCollection> = emptyList(),
    val memberships: List<CollectionMembership> = emptyList(),
    val collectionIdsByPlaceId: Map<String, List<String>> = emptyMap(),
    val comments: List<PlaceComment> = emptyList(),
    val postInteractionsByPlaceId: Map<String, PostInteraction> = emptyMap(),
    val recommendations: List<PlaceRecommendation> = emptyList(),
    val tasteProfile: TasteProfileSummary = TasteProfileCalculator.compute(emptyMap(), emptyList(), 0, 0),
    val filter: DiscoverFilterState = DiscoverFilterState(),
    val availableCities: List<String> = emptyList(),
    val isSyncingLivePlaces: Boolean = false,
    val liveSyncMessage: String? = null,
    val cloudSyncSummary: CloudSyncSummary = CloudSyncSummary(
        isCloudConnected = false,
        providerLabel = "Local Device Storage (Room + DataStore)",
        customPlacesCount = 0,
        visitsCount = 0,
        commentsCount = 0,
        interactionsCount = 0,
        followedHandlesCount = 0,
        outboxPendingCount = 0,
    ),
    val healthSnapshot: CostAndQuotaGuard.HealthSnapshot? = null,
    val recentDiagnosticErrorsCount: Int = 0,
) {
    /** O(1) lookup using pre-indexed maps built on Dispatchers.Default */
    fun stateFor(place: Place): PlaceWithUserState {
        val placeVisits = visitsByPlaceId[place.id].orEmpty()
        val colIds = collectionIdsByPlaceId[place.id].orEmpty()
        return PlaceWithUserState(
            place = place,
            isWantToTry = place.id in savedPlaceIds,
            latestVisit = placeVisits.maxByOrNull { it.visitedAtEpochMs },
            visitCount = placeVisits.size,
            collectionIds = colIds,
        )
    }

    fun interactionFor(placeId: String): PostInteraction =
        postInteractionsByPlaceId[placeId] ?: PostInteraction(placeId = placeId)

    fun userPublishedPosts(): List<Place> {
        return places
            .filter { it.source == PlaceSource.USER_ADDED || it.id in visitsByPlaceId }
            .sortedByDescending { place ->
                val latestVisitTs = visitsByPlaceId[place.id]?.maxOfOrNull { it.visitedAtEpochMs } ?: 0L
                maxOf(place.createdAtEpochMs, latestVisitTs)
            }
    }

    fun repostedPlaces(): List<Place> =
        postInteractionsByPlaceId.values
            .filter { it.isReposted }
            .sortedByDescending { it.updatedAtEpochMs }
            .mapNotNull { placesById[it.placeId] }

    fun favoritePlaces(): List<Place> =
        postInteractionsByPlaceId.values
            .filter { it.isFavorited || it.isSuperstar }
            .sortedByDescending { it.updatedAtEpochMs }
            .mapNotNull { placesById[it.placeId] }

    fun filteredPlaces(): List<Place> {
        val q = filter.query.trim().lowercase()
        return places.filter { place ->
            val matchesQuery = q.isEmpty() ||
                place.name.lowercase().contains(q) ||
                place.city.lowercase().contains(q) ||
                place.neighborhood.lowercase().contains(q) ||
                place.cuisines.any { it.lowercase().contains(q) } ||
                place.tags.any { it.lowercase().contains(q) }
            val matchesCat = filter.selectedCategory == null || filter.selectedCategory in place.allCategories()
            val matchesCity = filter.selectedCity == null || place.city.equals(filter.selectedCity, ignoreCase = true)
            val matchesPrice = filter.selectedPriceTier == null || place.priceTier == filter.selectedPriceTier
            matchesQuery && matchesCat && matchesCity && matchesPrice
        }
    }
}

data class MapViewportState(
    val latitude: Double,
    val longitude: Double,
    val zoom: Double,
    val selectedCity: String,
    val filterName: String = "ALL",
    val selectedPlaceId: String? = null,
)

class StarNookViewModel(
    private val repository: StarNookRepository,
    private val cloudSyncGateway: CloudSyncGateway = LocalOnlySyncGateway(),
    private val authGateway: AuthGateway? = null,
    private val quotaGuard: CostAndQuotaGuard? = null,
    private val errorTracker: ErrorTracker? = null,
    private val growthTracker: GrowthAnalyticsTracker? = null,
    private val appContext: Context? = null,
) : ViewModel() {

    private val filterFlow = MutableStateFlow(DiscoverFilterState())
    private val readyFlow = MutableStateFlow(false)
    private val liveSyncStateFlow = MutableStateFlow<Pair<Boolean, String?>>(false to null)
    private val syncedCityCache = Collections.synchronizedSet(mutableSetOf<String>())

    @Volatile
    var savedMapViewport: MapViewportState? = null
        private set

    fun saveMapViewport(viewport: MapViewportState) {
        savedMapViewport = viewport
    }

    private val safeHandler = errorTracker?.coroutineExceptionHandler ?: CoroutineExceptionHandler { _, _ -> }

    init {
        viewModelScope.launch(safeHandler) {
            repository.ensureSeeded()
            readyFlow.value = true
            if (cloudSyncGateway.isCloudConnected) {
                syncCloudCatalogInBackground()
            }
        }
    }

    /**
     * Pulls the live Supabase places catalog in paginated batches so any newly added or
     * enriched restaurants/cafés in Supabase appear automatically without updating the APK.
     */
    private fun syncCloudCatalogInBackground() {
        viewModelScope.launch(safeHandler) {
            var cursor: Long? = null
            var pagesFetched = 0
            while (pagesFetched < 6) {
                val page = cloudSyncGateway.pullCommunityFeedPage(
                    city = null,
                    beforeEpochMs = cursor,
                    limit = 250,
                    includeComments = pagesFetched == 0,
                ).getOrNull() ?: break
                if (page.places.isEmpty()) break
                repository.mergeCloudFeedPage(page)
                pagesFetched++
                if (!page.hasMore || page.nextCursorEpochMs == null || page.nextCursorEpochMs == cursor) break
                cursor = page.nextCursorEpochMs
            }
        }
    }

    private val coreDataFlow = combine(
        repository.preferencesFlow,
        repository.placesFlow,
        repository.savedPlacesFlow,
        repository.visitsFlow,
        repository.collectionsFlow,
    ) { prefs, places, saved, visits, collections ->
        CoreDataBundle(prefs, places, saved.map { it.placeId }.toSet(), visits, collections)
    }

    private val socialDataFlow = combine(
        repository.membershipsFlow,
        repository.commentsFlow,
        repository.postInteractionsFlow,
        repository.pendingOutboxCountFlow,
    ) { memberships, comments, interactions, outboxPending ->
        SocialDataBundle(memberships, comments, interactions.associateBy { it.placeId }, outboxPending)
    }

    /**
     * Heavy indexing, ranking, recommendations, and taste profile calculations run on
     * Dispatchers.Default ONLY when DB/preferences change — never on search keystrokes.
     */
    private val derivedBundleFlow = combine(
        coreDataFlow,
        socialDataFlow,
    ) { core, social ->
        val placesById = core.places.associateBy { it.id }
        val visitsByPlaceId = core.visits.groupBy { it.placeId }
        val collectionIdsByPlaceId = social.memberships
            .groupBy({ it.placeId }, { it.collectionId })

        val ranked = core.visits
            .filter { it.tier != null && it.personalScore != null }
            .sortedWith(
                compareBy<Visit>(
                    { it.tier?.ordinal ?: Int.MAX_VALUE },
                    { it.rankPositionInTier ?: Int.MAX_VALUE },
                    { -(it.personalScore ?: 0.0) },
                ),
            )

        val recommendations = RecommendationEngine.recommendPlaces(
            allPlaces = core.places,
            preferences = core.prefs,
            visits = core.visits,
            savedPlaceIds = core.savedIds,
        )

        val tasteProfile = TasteProfileCalculator.compute(
            placesById = placesById,
            visits = core.visits,
            wantToTryCount = core.savedIds.size,
            collectionsCount = core.collections.size,
        )

        val cities = core.places.map { it.city }.distinct().sorted()
        val syncSummary = CloudSyncSummary(
            isCloudConnected = cloudSyncGateway.isCloudConnected,
            providerLabel = cloudSyncGateway.providerLabel,
            customPlacesCount = core.places.count { it.source == PlaceSource.USER_ADDED },
            visitsCount = core.visits.size,
            commentsCount = social.comments.size,
            interactionsCount = social.interactionsByPlaceId.size,
            followedHandlesCount = core.prefs.followedHandles.size,
            outboxPendingCount = social.outboxPendingCount,
        )

        DerivedBundle(
            core = core,
            social = social,
            placesById = placesById,
            visitsByPlaceId = visitsByPlaceId,
            collectionIdsByPlaceId = collectionIdsByPlaceId,
            ranked = ranked,
            recommendations = recommendations,
            tasteProfile = tasteProfile,
            cities = cities,
            syncSummary = syncSummary,
            healthSnapshot = quotaGuard?.snapshot(),
            errorsCount = errorTracker?.readRecentEvents()?.size ?: 0,
        )
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<StarNookUiState> = combine(
        readyFlow,
        derivedBundleFlow,
        filterFlow,
        liveSyncStateFlow,
    ) { ready, derived, filter, liveSync ->
        StarNookUiState(
            isReady = ready,
            preferences = derived.core.prefs,
            places = derived.core.places,
            placesById = derived.placesById,
            savedPlaceIds = derived.core.savedIds,
            visits = derived.core.visits,
            visitsByPlaceId = derived.visitsByPlaceId,
            rankedVisits = derived.ranked,
            collections = derived.core.collections,
            memberships = derived.social.memberships,
            collectionIdsByPlaceId = derived.collectionIdsByPlaceId,
            comments = derived.social.comments,
            postInteractionsByPlaceId = derived.social.interactionsByPlaceId,
            recommendations = derived.recommendations,
            tasteProfile = derived.tasteProfile,
            filter = filter,
            availableCities = derived.cities,
            isSyncingLivePlaces = liveSync.first,
            liveSyncMessage = liveSync.second,
            cloudSyncSummary = derived.syncSummary,
            healthSnapshot = derived.healthSnapshot,
            recentDiagnosticErrorsCount = derived.errorsCount,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StarNookUiState(),
    )

    private fun triggerOutboxSyncIfConfigured() {
        val ctx = appContext ?: return
        if (cloudSyncGateway.isCloudConnected) {
            WorkScheduler.triggerImmediateOutboxSync(ctx, true)
        }
    }

    fun updateSearchQuery(query: String) {
        filterFlow.update { it.copy(query = query) }
    }

    fun selectCategoryFilter(category: PlaceCategory?) {
        filterFlow.update { current ->
            current.copy(selectedCategory = if (current.selectedCategory == category) null else category)
        }
    }

    fun selectCityFilter(city: String?) {
        filterFlow.update { current ->
            current.copy(selectedCity = if (current.selectedCity == city) null else city)
        }
    }

    fun selectPriceFilter(price: PriceTier?) {
        filterFlow.update { current ->
            current.copy(selectedPriceTier = if (current.selectedPriceTier == price) null else price)
        }
    }

    fun clearFilters() {
        filterFlow.value = DiscoverFilterState()
    }

    fun completeOnboarding(displayName: String, homeCity: String, categories: Set<PlaceCategory>) {
        viewModelScope.launch(safeHandler) {
            repository.completeOnboarding(displayName, homeCity, categories)
            growthTracker?.recordMilestone(GrowthAnalyticsTracker.ONBOARDING_COMPLETED)
        }
    }

    fun finishOnboardingIntro() {
        viewModelScope.launch(safeHandler) {
            repository.completeOnboarding("", "Rabat", setOf(PlaceCategory.CAFE, PlaceCategory.RESTAURANT))
            growthTracker?.recordMilestone(GrowthAnalyticsTracker.ONBOARDING_COMPLETED)
        }
    }

    fun markProfileSetupPrompted() {
        viewModelScope.launch(safeHandler) {
            repository.markProfileSetupPrompted()
        }
    }

    fun signIn(
        provider: AuthProvider,
        displayName: String,
        handle: String,
        identifier: String,
        avatarPath: String? = null,
        homeCity: String? = null,
        preferredCategories: Set<PlaceCategory>? = null,
        verifiedAtEpochMs: Long = System.currentTimeMillis(),
        isBackendVerified: Boolean = false,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch(safeHandler) {
            val remoteProfile = if (isBackendVerified && cloudSyncGateway.isCloudConnected) {
                kotlinx.coroutines.withTimeoutOrNull(4_000L) {
                    cloudSyncGateway.pullUserProfile().getOrNull()
                }
            } else {
                null
            }
            repository.signIn(
                provider = provider,
                displayName = displayName,
                handle = handle,
                identifier = identifier,
                avatarPath = avatarPath,
                homeCity = homeCity,
                preferredCategories = preferredCategories,
                verifiedAtEpochMs = verifiedAtEpochMs,
                isBackendVerified = isBackendVerified,
                remoteProfile = remoteProfile,
            )
            triggerOutboxSyncIfConfigured()
            growthTracker?.recordMilestone(GrowthAnalyticsTracker.ACCOUNT_SIGNED_IN)
            onComplete()
        }
    }

    fun switchAccount(account: LinkedAccount, onComplete: () -> Unit = {}) {
        viewModelScope.launch(safeHandler) {
            repository.switchAccount(account)
            onComplete()
        }
    }

    fun signOut() {
        viewModelScope.launch(safeHandler) {
            authGateway?.signOutRemote()
            repository.signOut()
        }
    }

    fun setTwoFactorEnabled(enabled: Boolean) {
        viewModelScope.launch(safeHandler) {
            repository.setTwoFactorEnabled(enabled)
        }
    }

    fun updateLabsSettings(
        smartTasteInsights: Boolean? = null,
        mapHeatmapPreview: Boolean? = null,
        sparkleEffects: Boolean? = null,
    ) {
        viewModelScope.launch(safeHandler) {
            repository.updateLabsSettings(
                smartTasteInsights = smartTasteInsights,
                mapHeatmapPreview = mapHeatmapPreview,
                sparkleEffects = sparkleEffects,
            )
        }
    }

    fun submitViolationReport(
        targetName: String,
        reason: String,
        details: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch(safeHandler) {
            val submitted = repository.submitViolationReport(targetName, reason, details)
            if (submitted) triggerOutboxSyncIfConfigured()
            onComplete()
        }
    }

    fun toggleWantToTry(placeId: String) {
        viewModelScope.launch(safeHandler) {
            repository.toggleWantToTry(placeId)
            growthTracker?.recordMilestone(GrowthAnalyticsTracker.PLACE_SAVED)
            triggerOutboxSyncIfConfigured()
        }
    }

    fun toggleFavorite(placeId: String) {
        viewModelScope.launch(safeHandler) {
            repository.toggleFavorite(placeId)
            triggerOutboxSyncIfConfigured()
        }
    }

    fun setReactionEmoji(placeId: String, emoji: String?) {
        viewModelScope.launch(safeHandler) {
            repository.setReactionEmoji(placeId, emoji)
            triggerOutboxSyncIfConfigured()
        }
    }

    fun setStarRating(placeId: String, stars: Int?, isSuperstar: Boolean) {
        viewModelScope.launch(safeHandler) {
            repository.setStarRating(placeId, stars, isSuperstar)
            triggerOutboxSyncIfConfigured()
        }
    }

    fun toggleRepost(placeId: String) {
        viewModelScope.launch(safeHandler) {
            repository.toggleRepost(placeId)
            triggerOutboxSyncIfConfigured()
        }
    }

    fun saveVisit(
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
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch(safeHandler) {
            repository.saveVisitWithRanking(
                existingVisitId = existingVisitId,
                placeId = placeId,
                visitedAtEpochMs = visitedAtEpochMs,
                tier = tier,
                insertionIndexInTier = insertionIndexInTier,
                favoriteDishes = favoriteDishes,
                tags = tags,
                privateNote = privateNote,
                photoPaths = photoPaths,
                companions = companions,
            )
            if (tier != null) {
                growthTracker?.recordMilestone(GrowthAnalyticsTracker.VISIT_RANKED)
            }
            triggerOutboxSyncIfConfigured()
            onComplete()
        }
    }

    fun moveRankedVisit(visitId: String, moveUp: Boolean) {
        viewModelScope.launch(safeHandler) {
            repository.moveRankedVisit(visitId, moveUp)
        }
    }

    fun deleteVisit(visitId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch(safeHandler) {
            repository.deleteVisit(visitId)
            triggerOutboxSyncIfConfigured()
            onComplete()
        }
    }

    fun createCollection(title: String, description: String, accentColorHex: Long) {
        viewModelScope.launch(safeHandler) {
            repository.createCollection(title, description, accentColorHex)
            triggerOutboxSyncIfConfigured()
        }
    }

    fun renameCollection(collection: PlaceCollection, title: String, description: String) {
        viewModelScope.launch(safeHandler) {
            repository.renameCollection(collection, title, description)
            triggerOutboxSyncIfConfigured()
        }
    }

    fun deleteCollection(collectionId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch(safeHandler) {
            repository.deleteCollection(collectionId)
            triggerOutboxSyncIfConfigured()
            onComplete()
        }
    }

    fun toggleCollectionMembership(collectionId: String, placeId: String) {
        viewModelScope.launch(safeHandler) {
            repository.toggleCollectionMembership(collectionId, placeId)
        }
    }

    fun addCustomPlace(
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
        onCreated: (Place) -> Unit,
    ) {
        viewModelScope.launch(safeHandler) {
            val result = repository.addCustomPlace(
                name = name,
                categories = categories,
                city = city,
                neighborhood = neighborhood,
                address = address,
                priceTier = priceTier,
                cuisines = cuisines,
                description = description,
                latitude = latitude,
                longitude = longitude,
                photoPaths = photoPaths,
            )
            result.onSuccess { place ->
                triggerOutboxSyncIfConfigured()
                onCreated(place)
            }.onFailure { err ->
                liveSyncStateFlow.value = false to (err.message ?: "Unable to save place right now")
            }
        }
    }

    fun updateCustomPlace(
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
        onUpdated: (Place?) -> Unit,
    ) {
        viewModelScope.launch(safeHandler) {
            val updated = repository.updateCustomPlace(
                placeId = placeId,
                name = name,
                categories = categories,
                city = city,
                neighborhood = neighborhood,
                address = address,
                priceTier = priceTier,
                cuisines = cuisines,
                description = description,
                latitude = latitude,
                longitude = longitude,
                photoPaths = photoPaths,
            )
            if (updated != null) triggerOutboxSyncIfConfigured()
            onUpdated(updated)
        }
    }

    fun deleteCustomPlace(placeId: String, onDeleted: () -> Unit) {
        viewModelScope.launch(safeHandler) {
            val deleted = repository.deleteCustomPlace(placeId)
            if (deleted) {
                triggerOutboxSyncIfConfigured()
                onDeleted()
            }
        }
    }

    fun addComment(placeId: String, body: String, parentCommentId: String? = null) {
        viewModelScope.launch(safeHandler) {
            val added = repository.addComment(placeId, body, parentCommentId)
            if (added) {
                triggerOutboxSyncIfConfigured()
            } else {
                liveSyncStateFlow.value = false to "Please wait a moment before posting another comment"
            }
        }
    }

    fun toggleCommentLike(commentId: String) {
        viewModelScope.launch(safeHandler) {
            repository.toggleCommentLike(commentId)
        }
    }

    fun toggleFollowHandle(handle: String) {
        viewModelScope.launch(safeHandler) {
            repository.toggleFollowHandle(handle)
        }
    }

    fun blockHandle(handle: String) {
        viewModelScope.launch(safeHandler) {
            repository.blockHandle(handle)
        }
    }

    fun unblockHandle(handle: String) {
        viewModelScope.launch(safeHandler) {
            repository.unblockHandle(handle)
        }
    }

    fun hidePlace(placeId: String) {
        viewModelScope.launch(safeHandler) {
            repository.hidePlace(placeId)
        }
    }

    fun restoreHiddenPlaces() {
        viewModelScope.launch(safeHandler) {
            repository.restoreHiddenPlaces()
        }
    }

    private val enrichedPlaceIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun enrichPlaceIfNeeded(placeId: String) {
        if (placeId.isBlank() || !enrichedPlaceIds.add(placeId)) return
        viewModelScope.launch(safeHandler) {
            repository.enrichPlace(placeId)
        }
    }

    /**
     * Hydrates a tapped PMTiles global catalog pin into Room immediately (instant stub + full
     * R2 `detail_shards` fetch) without touching Supabase until the user actually interacts.
     */
    fun selectGlobalCatalogPin(stub: GlobalCatalogPinStub) {
        viewModelScope.launch(safeHandler) {
            val place = repository.hydrateGlobalCatalogPin(stub)
            if (place.photoPaths.isEmpty() && enrichedPlaceIds.add(place.id)) {
                repository.enrichPlace(place.id)
            }
        }
    }

    /**
     * Loads up to 80 rich venues from R2 `detail_shards` for the visible map area
     * ("Search this area" button) into Room without hitting Overpass or Supabase.
     */
    fun syncGlobalCatalogForBounds(
        south: Double,
        north: Double,
        west: Double,
        east: Double,
        countryHint: String? = null,
    ) {
        viewModelScope.launch(safeHandler) {
            repository.syncGlobalCatalogArea(
                south = south,
                north = north,
                west = west,
                east = east,
                countryHint = countryHint,
                limit = 80,
            )
        }
    }

    fun syncLivePlacesForCity(cityName: String, autoOnlyIfSparse: Boolean = false) {
        val cleanCity = cityName.trim()
        if (cleanCity.isBlank()) return
        val normalized = cleanCity.lowercase()
        if (autoOnlyIfSparse) {
            val localCount = uiState.value.places.count { it.city.equals(cleanCity, ignoreCase = true) }
            if (localCount >= 14 || normalized in syncedCityCache) return
        }
        val preset = SeedDataLoader.moroccoCities.firstOrNull {
            it.name.equals(cleanCity, ignoreCase = true)
        }
        if (preset != null) {
            syncLivePlacesForArea(preset.latitude, preset.longitude, preset.name, radiusMeters = 4500, cityCacheKey = normalized)
        } else {
            viewModelScope.launch(safeHandler) {
                val coords = repository.geocodeCityCenter(cleanCity) ?: return@launch
                syncLivePlacesForArea(coords.first, coords.second, cleanCity, radiusMeters = 4500, cityCacheKey = normalized)
            }
        }
    }

    fun syncLivePlacesForArea(
        latitude: Double,
        longitude: Double,
        cityHint: String,
        radiusMeters: Int = 3500,
        cityCacheKey: String? = null,
    ) {
        if (liveSyncStateFlow.value.first) return
        viewModelScope.launch(safeHandler) {
            liveSyncStateFlow.value = true to null
            var cloudAdded = 0
            // 1. Fast $0 Cloudflare R2 detail shard load for the 11-country 5.05M catalog
            run {
                val effectiveRadiusKm = (maxOf(radiusMeters, 5500) / 1000.0)
                val deltaLat = effectiveRadiusKm / 111.0
                val cosLat = Math.cos(Math.toRadians(latitude)).coerceAtLeast(0.2)
                val deltaLng = effectiveRadiusKm / (111.0 * cosLat)
                cloudAdded += repository.syncGlobalCatalogArea(
                    south = latitude - deltaLat,
                    north = latitude + deltaLat,
                    west = longitude - deltaLng,
                    east = longitude + deltaLng,
                    limit = 80,
                )
            }
            if (cloudSyncGateway.isCloudConnected) {
                val effectiveRadiusKm = (maxOf(radiusMeters, 6500) / 1000.0)
                val deltaLat = effectiveRadiusKm / 111.0
                val cosLat = Math.cos(Math.toRadians(latitude)).coerceAtLeast(0.2)
                val deltaLng = effectiveRadiusKm / (111.0 * cosLat)
                cloudSyncGateway.pullPlacesInBounds(
                    minLat = latitude - deltaLat,
                    maxLat = latitude + deltaLat,
                    minLng = longitude - deltaLng,
                    maxLng = longitude + deltaLng,
                    limit = 200,
                ).onSuccess { cloudPlaces ->
                    cloudAdded += repository.mergeCloudPlaces(cloudPlaces)
                }
                if (cityHint.isNotBlank()) {
                    cloudSyncGateway.pullCommunityFeedPage(city = cityHint, limit = 150, includeComments = false)
                        .onSuccess { page ->
                            val (placesAdded, _) = repository.mergeCloudFeedPage(page)
                            cloudAdded += placesAdded
                        }
                }
            }
            val res = repository.syncLivePlacesAroundWithDetails(latitude, longitude, cityHint, radiusMeters)
            val msg = res.fold(
                onSuccess = { (added, candidateIds) ->
                    if (cityCacheKey != null) syncedCityCache += cityCacheKey
                    // Enrich photos & ratings for top map venues asynchronously in the background
                    val toEnrich = candidateIds.filter { enrichedPlaceIds.add(it) }.take(8)
                    if (toEnrich.isNotEmpty()) {
                        viewModelScope.launch(safeHandler) {
                            repository.enrichPlacesBatch(toEnrich)
                        }
                    }
                    val totalAdded = added + cloudAdded
                    if (totalAdded > 0) "Added $totalAdded live spots" else "Area is up to date"
                },
                onFailure = { err ->
                    if (cloudAdded > 0) {
                        "Synced $cloudAdded community spots"
                    } else {
                        err.message?.takeIf { "throttled" in it.lowercase() || "quota" in it.lowercase() }
                            ?: "Live sync unavailable offline"
                    }
                },
            )
            liveSyncStateFlow.value = false to msg
        }
    }

    fun refreshCloudCommunityFeed(city: String? = null, beforeEpochMs: Long? = null) {
        if (!cloudSyncGateway.isCloudConnected) return
        viewModelScope.launch(safeHandler) {
            cloudSyncGateway.pullCommunityFeedPage(city = city, beforeEpochMs = beforeEpochMs, limit = 30)
                .onSuccess { page -> repository.mergeCloudFeedPage(page) }
        }
    }

    fun refreshPlaceCommentsFromCloud(placeId: String) {
        if (!cloudSyncGateway.isCloudConnected || placeId.isBlank()) return
        viewModelScope.launch(safeHandler) {
            cloudSyncGateway.pullCommentsForPlace(placeId = placeId, limit = 50)
                .onSuccess { comments -> repository.mergeCloudComments(comments) }
        }
    }

    fun searchLivePlacesOnline(query: String, cityHint: String) {
        if (query.isBlank() || liveSyncStateFlow.value.first) return
        viewModelScope.launch(safeHandler) {
            liveSyncStateFlow.value = true to null
            val res = repository.searchLivePlacesOnline(query, cityHint)
            val msg = res.fold(
                onSuccess = { added ->
                    if (added > 0) "Found $added new spots on OpenStreetMap" else "No additional online spots matched \"$query\""
                },
                onFailure = { err ->
                    err.message?.takeIf { "throttled" in it.lowercase() || "quota" in it.lowercase() }
                        ?: "Live web search unavailable offline"
                },
            )
            liveSyncStateFlow.value = false to msg
        }
    }

    fun clearLiveSyncMessage() {
        liveSyncStateFlow.value = liveSyncStateFlow.value.copy(second = null)
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch(safeHandler) {
            val deleted = repository.deleteComment(commentId)
            if (deleted) triggerOutboxSyncIfConfigured()
        }
    }

    fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        homeCity: String,
        preferredCategories: Set<PlaceCategory>,
        avatarPath: String?,
    ) {
        viewModelScope.launch(safeHandler) {
            repository.updateProfile(displayName, handle, bio, homeCity, preferredCategories, avatarPath)
            triggerOutboxSyncIfConfigured()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch(safeHandler) {
            repository.setThemeMode(mode)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch(safeHandler) {
            repository.setAppLanguage(language)
        }
    }

    fun updateSettingsPreferences(
        isPrivateAccount: Boolean? = null,
        showTasteScoreOnProfile: Boolean? = null,
        notifyNearbySpots: Boolean? = null,
        notifyReactionsAndComments: Boolean? = null,
        notifyWeeklyRecap: Boolean? = null,
        homeCity: String? = null,
        preferredCategories: Set<PlaceCategory>? = null,
        homeCountry: String? = null,
    ) {
        viewModelScope.launch(safeHandler) {
            repository.updatePrivacyAndNotificationSettings(
                isPrivateAccount = isPrivateAccount,
                showTasteScoreOnProfile = showTasteScoreOnProfile,
                notifyNearbySpots = notifyNearbySpots,
                notifyReactionsAndComments = notifyReactionsAndComments,
                notifyWeeklyRecap = notifyWeeklyRecap,
                homeCity = homeCity,
                preferredCategories = preferredCategories,
                homeCountry = homeCountry,
            )
        }
    }

    fun saveProfessionalProfile(
        profile: com.starnook.app.domain.model.ProfessionalProfile,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch(safeHandler) {
            repository.saveProfessionalProfile(profile)
            onDone()
        }
    }

    fun updateMediaAndDataSettings(
        imageQuality: com.starnook.app.domain.model.ImageQualityMode? = null,
        autoplay: Boolean? = null,
        dataSaver: Boolean? = null,
    ) {
        viewModelScope.launch(safeHandler) {
            repository.updateMediaAndDataSettings(
                imageQuality = imageQuality,
                autoplay = autoplay,
                dataSaver = dataSaver,
            )
        }
    }

    fun registerBusinessAccount(venueName: String, city: String, onDone: () -> Unit = {}) {
        viewModelScope.launch(safeHandler) {
            repository.registerBusinessAccount(venueName, city)
            onDone()
        }
    }

    suspend fun importPhoto(uri: Uri): String? = repository.importCompressedPhoto(uri)

    suspend fun decodePreviewBitmap(uri: Uri): Bitmap? = repository.decodePreviewBitmap(uri)

    suspend fun importCroppedAvatar(
        uri: Uri,
        zoom: Float,
        normOffsetX: Float,
        normOffsetY: Float,
        rotationDegrees: Float,
    ): String? = repository.importCroppedAvatar(uri, zoom, normOffsetX, normOffsetY, rotationDegrees)

    fun clearImageCache(onDone: () -> Unit = {}) {
        viewModelScope.launch(safeHandler) {
            repository.clearImageCache()
            onDone()
        }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun importBackupJson(rawJson: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch(safeHandler) {
            val result = repository.importBackupJson(rawJson)
            onResult(result)
        }
    }

    fun recordStoryShared() {
        growthTracker?.recordMilestone(GrowthAnalyticsTracker.STORY_SHARED)
    }

    fun deleteAllUserData(onComplete: () -> Unit) {
        viewModelScope.launch(safeHandler) {
            runCatching { cloudSyncGateway.deleteRemoteAccountData() }
            authGateway?.signOutRemote()
            repository.deleteAllUserData()
            growthTracker?.clearAll()
            filterFlow.value = DiscoverFilterState()
            onComplete()
        }
    }

    private data class CoreDataBundle(
        val prefs: UserPreferences,
        val places: List<Place>,
        val savedIds: Set<String>,
        val visits: List<Visit>,
        val collections: List<PlaceCollection>,
    )

    private data class SocialDataBundle(
        val memberships: List<CollectionMembership>,
        val comments: List<PlaceComment>,
        val interactionsByPlaceId: Map<String, PostInteraction>,
        val outboxPendingCount: Int,
    )

    private data class DerivedBundle(
        val core: CoreDataBundle,
        val social: SocialDataBundle,
        val placesById: Map<String, Place>,
        val visitsByPlaceId: Map<String, List<Visit>>,
        val collectionIdsByPlaceId: Map<String, List<String>>,
        val ranked: List<Visit>,
        val recommendations: List<PlaceRecommendation>,
        val tasteProfile: TasteProfileSummary,
        val cities: List<String>,
        val syncSummary: CloudSyncSummary,
        val healthSnapshot: CostAndQuotaGuard.HealthSnapshot?,
        val errorsCount: Int,
    )

    class Factory(
        private val repository: StarNookRepository,
        private val cloudSyncGateway: CloudSyncGateway = LocalOnlySyncGateway(),
        private val authGateway: AuthGateway? = null,
        private val quotaGuard: CostAndQuotaGuard? = null,
        private val errorTracker: ErrorTracker? = null,
        private val growthTracker: GrowthAnalyticsTracker? = null,
        private val appContext: Context? = null,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StarNookViewModel(
                repository = repository,
                cloudSyncGateway = cloudSyncGateway,
                authGateway = authGateway,
                quotaGuard = quotaGuard,
                errorTracker = errorTracker,
                growthTracker = growthTracker,
                appContext = appContext,
            ) as T
        }
    }
}
