package com.starnook.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.starnook.app.data.repository.StarNookRepository
import com.starnook.app.domain.model.CollectionMembership
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceCollection
import com.starnook.app.domain.model.PlaceComment
import com.starnook.app.domain.model.PlaceRecommendation
import com.starnook.app.domain.model.PlaceWithUserState
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.model.TasteProfileSummary
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.domain.model.UserPreferences
import com.starnook.app.domain.model.Visit
import com.starnook.app.domain.recommendation.RecommendationEngine
import com.starnook.app.domain.taste.TasteProfileCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    val rankedVisits: List<Visit> = emptyList(),
    val collections: List<PlaceCollection> = emptyList(),
    val memberships: List<CollectionMembership> = emptyList(),
    val comments: List<PlaceComment> = emptyList(),
    val recommendations: List<PlaceRecommendation> = emptyList(),
    val tasteProfile: TasteProfileSummary = TasteProfileCalculator.compute(emptyMap(), emptyList(), 0, 0),
    val filter: DiscoverFilterState = DiscoverFilterState(),
    val availableCities: List<String> = emptyList(),
) {
    fun stateFor(place: Place): PlaceWithUserState {
        val placeVisits = visits.filter { it.placeId == place.id }
        val colIds = memberships.filter { it.placeId == place.id }.map { it.collectionId }
        return PlaceWithUserState(
            place = place,
            isWantToTry = place.id in savedPlaceIds,
            latestVisit = placeVisits.maxByOrNull { it.visitedAtEpochMs },
            visitCount = placeVisits.size,
            collectionIds = colIds,
        )
    }

    fun filteredPlaces(): List<Place> {
        val q = filter.query.trim().lowercase()
        return places.filter { place ->
            val matchesQuery = q.isEmpty() ||
                place.name.lowercase().contains(q) ||
                place.city.lowercase().contains(q) ||
                place.neighborhood.lowercase().contains(q) ||
                place.cuisines.any { it.lowercase().contains(q) } ||
                place.tags.any { it.lowercase().contains(q) }
            val matchesCat = filter.selectedCategory == null || place.category == filter.selectedCategory
            val matchesCity = filter.selectedCity == null || place.city.equals(filter.selectedCity, ignoreCase = true)
            val matchesPrice = filter.selectedPriceTier == null || place.priceTier == filter.selectedPriceTier
            matchesQuery && matchesCat && matchesCity && matchesPrice
        }
    }
}

class StarNookViewModel(
    private val repository: StarNookRepository,
) : ViewModel() {

    private val filterFlow = MutableStateFlow(DiscoverFilterState())
    private val readyFlow = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            readyFlow.value = true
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

    val uiState: StateFlow<StarNookUiState> = combine(
        readyFlow,
        coreDataFlow,
        repository.membershipsFlow,
        repository.commentsFlow,
        filterFlow,
    ) { ready, core, memberships, comments, filter ->
        val placesById = core.places.associateBy { it.id }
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

        StarNookUiState(
            isReady = ready,
            preferences = core.prefs,
            places = core.places,
            placesById = placesById,
            savedPlaceIds = core.savedIds,
            visits = core.visits,
            rankedVisits = ranked,
            collections = core.collections,
            memberships = memberships,
            comments = comments,
            recommendations = recommendations,
            tasteProfile = tasteProfile,
            filter = filter,
            availableCities = cities,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StarNookUiState(),
    )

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
        viewModelScope.launch {
            repository.completeOnboarding(displayName, homeCity, categories)
        }
    }

    fun toggleWantToTry(placeId: String) {
        viewModelScope.launch {
            repository.toggleWantToTry(placeId)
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
        viewModelScope.launch {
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
            onComplete()
        }
    }

    fun moveRankedVisit(visitId: String, moveUp: Boolean) {
        viewModelScope.launch {
            repository.moveRankedVisit(visitId, moveUp)
        }
    }

    fun deleteVisit(visitId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteVisit(visitId)
            onComplete()
        }
    }

    fun createCollection(title: String, description: String, accentColorHex: Long) {
        viewModelScope.launch {
            repository.createCollection(title, description, accentColorHex)
        }
    }

    fun renameCollection(collection: PlaceCollection, title: String, description: String) {
        viewModelScope.launch {
            repository.renameCollection(collection, title, description)
        }
    }

    fun deleteCollection(collectionId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCollection(collectionId)
            onComplete()
        }
    }

    fun toggleCollectionMembership(collectionId: String, placeId: String) {
        viewModelScope.launch {
            repository.toggleCollectionMembership(collectionId, placeId)
        }
    }

    fun addCustomPlace(
        name: String,
        category: PlaceCategory,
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
        viewModelScope.launch {
            val place = repository.addCustomPlace(
                name = name,
                category = category,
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
            onCreated(place)
        }
    }

    fun addComment(placeId: String, body: String) {
        viewModelScope.launch {
            repository.addComment(placeId, body)
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(commentId)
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
        viewModelScope.launch {
            repository.updateProfile(displayName, handle, bio, homeCity, preferredCategories, avatarPath)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    suspend fun importPhoto(uri: Uri): String? = repository.importCompressedPhoto(uri)

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun importBackupJson(rawJson: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = repository.importBackupJson(rawJson)
            onResult(result)
        }
    }

    fun deleteAllUserData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllUserData()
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

    class Factory(private val repository: StarNookRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StarNookViewModel(repository) as T
        }
    }
}
