package com.starnook.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.starnook.app.data.local.entity.CollectionEntity
import com.starnook.app.data.local.entity.CollectionMembershipEntity
import com.starnook.app.data.local.entity.PlaceCommentEntity
import com.starnook.app.data.local.entity.PlaceEntity
import com.starnook.app.data.local.entity.SavedPlaceEntity
import com.starnook.app.data.local.entity.VisitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places ORDER BY name ASC")
    fun observeAllPlaces(): Flow<List<PlaceEntity>>

    @Query("SELECT * FROM places WHERE id = :id LIMIT 1")
    fun observePlaceById(id: String): Flow<PlaceEntity?>

    @Query("SELECT * FROM places WHERE id = :id LIMIT 1")
    suspend fun getPlaceById(id: String): PlaceEntity?

    @Query("SELECT COUNT(*) FROM places")
    suspend fun getPlaceCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissingPlaces(places: List<PlaceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlace(place: PlaceEntity)

    @Query("SELECT * FROM places WHERE source = 'USER_ADDED'")
    suspend fun getUserAddedPlaces(): List<PlaceEntity>

    @Query("DELETE FROM places WHERE source = 'USER_ADDED'")
    suspend fun deleteUserAddedPlaces()
}

@Dao
interface SavedPlaceDao {
    @Query("SELECT * FROM saved_places ORDER BY savedAtEpochMs DESC")
    fun observeAll(): Flow<List<SavedPlaceEntity>>

    @Query("SELECT * FROM saved_places")
    suspend fun getAll(): List<SavedPlaceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(saved: SavedPlaceEntity)

    @Query("DELETE FROM saved_places WHERE placeId = :placeId")
    suspend fun deleteByPlaceId(placeId: String)

    @Query("DELETE FROM saved_places")
    suspend fun deleteAll()
}

@Dao
interface VisitDao {
    @Query("SELECT * FROM visits ORDER BY visitedAtEpochMs DESC")
    fun observeAll(): Flow<List<VisitEntity>>

    @Query("SELECT * FROM visits")
    suspend fun getAll(): List<VisitEntity>

    @Query("SELECT * FROM visits WHERE placeId = :placeId ORDER BY visitedAtEpochMs DESC")
    fun observeForPlace(placeId: String): Flow<List<VisitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(visits: List<VisitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(visit: VisitEntity)

    @Query("DELETE FROM visits WHERE id = :visitId")
    suspend fun deleteById(visitId: String)

    @Query("DELETE FROM visits")
    suspend fun deleteAll()
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY updatedAtEpochMs DESC")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collections")
    suspend fun getCollections(): List<CollectionEntity>

    @Query("SELECT * FROM collection_memberships")
    fun observeMemberships(): Flow<List<CollectionMembershipEntity>>

    @Query("SELECT * FROM collection_memberships")
    suspend fun getMemberships(): List<CollectionMembershipEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCollection(collection: CollectionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCollections(collections: List<CollectionEntity>)

    @Query("DELETE FROM collections WHERE id = :collectionId")
    suspend fun deleteCollection(collectionId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMembership(membership: CollectionMembershipEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMemberships(memberships: List<CollectionMembershipEntity>)

    @Query("DELETE FROM collection_memberships WHERE collectionId = :collectionId AND placeId = :placeId")
    suspend fun removeMembership(collectionId: String, placeId: String)

    @Query("DELETE FROM collection_memberships")
    suspend fun deleteAllMemberships()

    @Query("DELETE FROM collections")
    suspend fun deleteAllCollections()

    @Transaction
    suspend fun clearAllUserTracking(
        savedPlaceDao: SavedPlaceDao,
        visitDao: VisitDao,
        placeDao: PlaceDao,
        commentDao: PlaceCommentDao,
    ) {
        deleteAllMemberships()
        deleteAllCollections()
        commentDao.deleteAll()
        visitDao.deleteAll()
        savedPlaceDao.deleteAll()
        placeDao.deleteUserAddedPlaces()
    }
}

@Dao
interface PlaceCommentDao {
    @Query("SELECT * FROM place_comments ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<PlaceCommentEntity>>

    @Query("SELECT * FROM place_comments ORDER BY createdAtEpochMs DESC")
    suspend fun getAll(): List<PlaceCommentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(comment: PlaceCommentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(comments: List<PlaceCommentEntity>)

    @Query("DELETE FROM place_comments WHERE id = :commentId")
    suspend fun deleteById(commentId: String)

    @Query("DELETE FROM place_comments")
    suspend fun deleteAll()
}
