package com.starnook.app.data.repository

import android.content.Context
import android.net.Uri
import com.starnook.app.data.local.ImageStorageManager
import com.starnook.app.data.local.PreferencesStore
import com.starnook.app.data.local.StarNookDatabase
import com.starnook.app.data.local.entity.CollectionEntity
import com.starnook.app.data.local.entity.CollectionMembershipEntity
import com.starnook.app.data.local.entity.PlaceCommentEntity
import com.starnook.app.data.local.entity.PlaceEntity
import com.starnook.app.data.local.entity.SavedPlaceEntity
import com.starnook.app.data.local.entity.VisitEntity
import com.starnook.app.data.seed.SeedDataLoader
import com.starnook.app.domain.model.CollectionMembership
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceCollection
import com.starnook.app.domain.model.PlaceComment
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.model.SavedPlace
import com.starnook.app.domain.model.StarNookBackupPayload
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.domain.model.UserPreferences
import com.starnook.app.domain.model.Visit
import com.starnook.app.domain.ranking.RankingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class StarNookRepository(
    private val context: Context,
    private val database: StarNookDatabase,
    private val preferencesStore: PreferencesStore,
    private val imageStorage: ImageStorageManager,
) {
    private val placeDao = database.placeDao()
    private val savedPlaceDao = database.savedPlaceDao()
    private val visitDao = database.visitDao()
    private val collectionDao = database.collectionDao()
    private val commentDao = database.placeCommentDao()

    private val backupJson = Json {
        prettyPrint = true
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

    suspend fun ensureSeeded() {
        val bundled = SeedDataLoader.loadBundledPlaces(context)
        if (bundled.isNotEmpty()) {
            placeDao.insertMissingPlaces(bundled.map { PlaceEntity.fromDomain(it) })
        }
    }

    suspend fun completeOnboarding(
        displayName: String,
        homeCity: String,
        categories: Set<PlaceCategory>,
    ) {
        preferencesStore.update { current ->
            val sanitizedName = displayName.trim().ifEmpty { current.displayName }
            val derivedHandle = "@" + sanitizedName.lowercase()
                .replace(Regex("[^a-z0-9]+"), "")
                .ifEmpty { "explorer" }
            current.copy(
                onboardingCompleted = true,
                displayName = sanitizedName,
                handle = if (current.handle == "@explorer") derivedHandle else current.handle,
                homeCity = homeCity,
                preferredCategories = categories,
            )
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
        preferencesStore.update { current ->
            current.copy(
                displayName = displayName.trim().ifEmpty { "Food Explorer" },
                handle = handle.trim().let { if (it.startsWith("@")) it else "@$it" },
                bio = bio.trim(),
                homeCity = homeCity.trim().ifEmpty { "Casablanca" },
                preferredCategories = preferredCategories,
                avatarPath = avatarPath,
            )
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        preferencesStore.update { it.copy(themeMode = mode) }
    }

    suspend fun toggleWantToTry(placeId: String) {
        val existing = savedPlaceDao.getAll().any { it.placeId == placeId }
        if (existing) {
            savedPlaceDao.deleteByPlaceId(placeId)
        } else {
            savedPlaceDao.upsert(SavedPlaceEntity(placeId = placeId, savedAtEpochMs = System.currentTimeMillis()))
        }
    }

    suspend fun addCustomPlace(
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
    ): Place {
        val now = System.currentTimeMillis()
        val accents = listOf(0xFFC85A32, 0xFF3E6B52, 0xFFD98A2B, 0xFF7A4B3A, 0xFF4C6A78)
        val place = Place(
            id = "user-${UUID.randomUUID()}",
            name = name.trim(),
            category = category,
            cuisines = cuisines.ifEmpty { listOf(category.displayName) },
            tags = listOf("Personal Find"),
            countryCode = "MA",
            city = city.trim(),
            neighborhood = neighborhood.trim().ifEmpty { city.trim() },
            address = address?.trim()?.takeIf { it.isNotEmpty() },
            latitude = latitude,
            longitude = longitude,
            priceTier = priceTier,
            description = description.trim().ifEmpty { "${category.displayName} in ${city.trim()}" },
            openingHours = null,
            website = null,
            phone = null,
            signatureItems = emptyList(),
            accentColorHex = accents[(now % accents.size).toInt()],
            source = PlaceSource.USER_ADDED,
            createdAtEpochMs = now,
            photoPaths = photoPaths,
        )
        placeDao.upsertPlace(PlaceEntity.fromDomain(place))
        return place
    }

    suspend fun addComment(placeId: String, body: String) {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return
        val prefs = preferencesFlow.first()
        val comment = PlaceComment(
            id = "cmt-${UUID.randomUUID()}",
            placeId = placeId,
            authorName = prefs.displayName,
            authorHandle = prefs.handle,
            body = trimmed,
            createdAtEpochMs = System.currentTimeMillis(),
        )
        commentDao.upsert(PlaceCommentEntity.fromDomain(comment))
    }

    suspend fun deleteComment(commentId: String) {
        commentDao.deleteById(commentId)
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
    ) {
        val now = System.currentTimeMillis()
        val visitId = existingVisitId ?: "visit-${UUID.randomUUID()}"
        val allVisits = visitDao.getAll().map { it.toDomain() }
        val previousVisit = allVisits.firstOrNull { it.id == visitId }

        val draftVisit = Visit(
            id = visitId,
            placeId = placeId,
            visitedAtEpochMs = visitedAtEpochMs,
            tier = tier,
            rankPositionInTier = null,
            personalScore = null,
            favoriteDishes = favoriteDishes.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            privateNote = privateNote.trim(),
            photoPaths = photoPaths,
            companions = companions.trim(),
            updatedAtEpochMs = now,
        )

        val toUpsert = mutableListOf<Visit>()

        // If the visit previously lived in another tier, recalibrate that old tier first.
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
        // Moving to Visited naturally clears Want to Try for that spot.
        savedPlaceDao.deleteByPlaceId(placeId)
    }

    suspend fun moveRankedVisit(visitId: String, moveUp: Boolean) {
        val allVisits = visitDao.getAll().map { it.toDomain() }
        val target = allVisits.firstOrNull { it.id == visitId } ?: return
        val tier = target.tier ?: return
        val ordered = allVisits.filter { it.tier == tier }
            .sortedWith(compareBy<Visit>({ it.rankPositionInTier ?: Int.MAX_VALUE }, { -(it.personalScore ?: 0.0) }))
            .toMutableList()
        val currentIdx = ordered.indexOfFirst { it.id == visitId }
        if (currentIdx == -1) return
        val newIdx = if (moveUp) currentIdx - 1 else currentIdx + 1
        if (newIdx !in ordered.indices) return
        val moved = ordered.removeAt(currentIdx)
        ordered.add(newIdx, moved)
        val recalibrated = RankingEngine.scoreOrderedList(tier, ordered)
        visitDao.upsertAll(recalibrated.map { VisitEntity.fromDomain(it) })
    }

    suspend fun deleteVisit(visitId: String) {
        val allVisits = visitDao.getAll().map { it.toDomain() }
        val target = allVisits.firstOrNull { it.id == visitId } ?: return
        visitDao.deleteById(visitId)
        target.photoPaths.forEach { imageStorage.deletePhoto(it) }
        val tier = target.tier ?: return
        val remaining = allVisits.filter { it.tier == tier && it.id != visitId }
            .sortedBy { it.rankPositionInTier ?: Int.MAX_VALUE }
        val recalibrated = RankingEngine.scoreOrderedList(tier, remaining)
        if (recalibrated.isNotEmpty()) {
            visitDao.upsertAll(recalibrated.map { VisitEntity.fromDomain(it) })
        }
    }

    suspend fun createCollection(title: String, description: String, accentColorHex: Long): PlaceCollection {
        val now = System.currentTimeMillis()
        val collection = PlaceCollection(
            id = "col-${UUID.randomUUID()}",
            title = title.trim(),
            description = description.trim(),
            accentColorHex = accentColorHex,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        collectionDao.upsertCollection(CollectionEntity.fromDomain(collection))
        return collection
    }

    suspend fun renameCollection(collection: PlaceCollection, newTitle: String, newDescription: String) {
        val updated = collection.copy(
            title = newTitle.trim(),
            description = newDescription.trim(),
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        collectionDao.upsertCollection(CollectionEntity.fromDomain(updated))
    }

    suspend fun deleteCollection(collectionId: String) {
        collectionDao.deleteCollection(collectionId)
    }

    suspend fun toggleCollectionMembership(collectionId: String, placeId: String) {
        val existing = collectionDao.getMemberships().any {
            it.collectionId == collectionId && it.placeId == placeId
        }
        if (existing) {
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

    suspend fun importCompressedPhoto(uri: Uri): String? = imageStorage.importAndCompress(uri)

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
        )
        backupJson.encodeToString(payload)
    }

    suspend fun importBackupJson(rawJson: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = backupJson.decodeFromString<StarNookBackupPayload>(rawJson)
            if (payload.customPlaces.isNotEmpty()) {
                placeDao.insertMissingPlaces(payload.customPlaces.map { PlaceEntity.fromDomain(it) })
            }
            payload.savedPlaces.forEach { savedPlaceDao.upsert(SavedPlaceEntity.fromDomain(it)) }
            if (payload.visits.isNotEmpty()) {
                visitDao.upsertAll(payload.visits.map { VisitEntity.fromDomain(it) })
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
            preferencesStore.update { payload.preferences.copy(onboardingCompleted = true) }
        }
    }

    suspend fun deleteAllUserData() {
        collectionDao.clearAllUserTracking(savedPlaceDao, visitDao, placeDao, commentDao)
        preferencesStore.resetAll()
        imageStorage.clearAllPhotos()
    }
}
