package com.starnook.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.starnook.app.data.local.entity.CollectionEntity
import com.starnook.app.data.local.entity.CollectionMembershipEntity
import com.starnook.app.data.local.entity.PlaceCommentEntity
import com.starnook.app.data.local.entity.PlaceEntity
import com.starnook.app.data.local.entity.PostInteractionEntity
import com.starnook.app.data.local.entity.SavedPlaceEntity
import com.starnook.app.data.local.entity.SyncOutboxEntity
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

    @Query("SELECT id FROM places WHERE id IN (:ids)")
    suspend fun getExistingPlaceIds(ids: List<String>): List<String>

    @Query("SELECT * FROM places WHERE id IN (:ids)")
    suspend fun getPlacesByIds(ids: List<String>): List<PlaceEntity>

    @Query("SELECT COUNT(*) FROM places")
    suspend fun getPlaceCount(): Int

    @Query("SELECT COUNT(*) FROM places WHERE LOWER(city) = LOWER(:city)")
    suspend fun getPlaceCountByCity(city: String): Int

    @Query("SELECT COUNT(*) FROM places WHERE source = 'USER_ADDED'")
    suspend fun getUserAddedPlaceCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissingPlaces(places: List<PlaceEntity>): List<Long>

    /**
     * Uses SQLite ON CONFLICT DO UPDATE via Room @Upsert instead of REPLACE so updating
     * bundled or user-added places never triggers ON DELETE CASCADE on child tables.
     */
    @Upsert
    suspend fun upsertPlaces(places: List<PlaceEntity>)

    @Upsert
    suspend fun upsertPlace(place: PlaceEntity)

    @Query("SELECT * FROM places WHERE source = 'USER_ADDED'")
    suspend fun getUserAddedPlaces(): List<PlaceEntity>

    @Query("DELETE FROM places WHERE id = :placeId AND source = 'USER_ADDED'")
    suspend fun deleteUserAddedPlaceById(placeId: String)

    @Query("DELETE FROM places WHERE source = 'USER_ADDED'")
    suspend fun deleteUserAddedPlaces()
}

@Dao
interface SavedPlaceDao {
    @Query("SELECT * FROM saved_places ORDER BY savedAtEpochMs DESC")
    fun observeAll(): Flow<List<SavedPlaceEntity>>

    @Query("SELECT * FROM saved_places")
    suspend fun getAll(): List<SavedPlaceEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_places WHERE placeId = :placeId)")
    suspend fun exists(placeId: String): Boolean

    @Query("SELECT COUNT(*) FROM saved_places")
    suspend fun getCount(): Int

    @Upsert
    suspend fun upsert(saved: SavedPlaceEntity)

    @Upsert
    suspend fun upsertAll(saved: List<SavedPlaceEntity>)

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

    @Query("SELECT * FROM visits WHERE id = :visitId LIMIT 1")
    suspend fun getById(visitId: String): VisitEntity?

    @Query("SELECT * FROM visits WHERE placeId = :placeId ORDER BY visitedAtEpochMs DESC")
    fun observeForPlace(placeId: String): Flow<List<VisitEntity>>

    @Query("SELECT * FROM visits WHERE placeId = :placeId")
    suspend fun getForPlace(placeId: String): List<VisitEntity>

    @Query("SELECT COUNT(*) FROM visits")
    suspend fun getCount(): Int

    @Upsert
    suspend fun upsertAll(visits: List<VisitEntity>)

    @Upsert
    suspend fun upsert(visit: VisitEntity)

    @Query("DELETE FROM visits WHERE id = :visitId")
    suspend fun deleteById(visitId: String)

    @Query("DELETE FROM visits WHERE placeId = :placeId")
    suspend fun deleteByPlaceId(placeId: String)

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

    @Query("SELECT EXISTS(SELECT 1 FROM collection_memberships WHERE collectionId = :collectionId AND placeId = :placeId)")
    suspend fun membershipExists(collectionId: String, placeId: String): Boolean

    /**
     * Uses @Upsert (ON CONFLICT DO UPDATE) so renaming a collection does NOT delete and
     * re-insert the collection row, preserving all collection_memberships rows.
     */
    @Upsert
    suspend fun upsertCollection(collection: CollectionEntity)

    @Upsert
    suspend fun upsertCollections(collections: List<CollectionEntity>)

    @Query("DELETE FROM collections WHERE id = :collectionId")
    suspend fun deleteCollection(collectionId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMembership(membership: CollectionMembershipEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMemberships(memberships: List<CollectionMembershipEntity>)

    @Query("DELETE FROM collection_memberships WHERE collectionId = :collectionId AND placeId = :placeId")
    suspend fun removeMembership(collectionId: String, placeId: String)

    @Query("DELETE FROM collection_memberships WHERE placeId = :placeId")
    suspend fun removeMembershipsForPlace(placeId: String)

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
        postInteractionDao: PostInteractionDao,
        syncOutboxDao: SyncOutboxDao,
    ) {
        deleteAllMemberships()
        deleteAllCollections()
        postInteractionDao.deleteAll()
        commentDao.deleteAll()
        visitDao.deleteAll()
        savedPlaceDao.deleteAll()
        placeDao.deleteUserAddedPlaces()
        syncOutboxDao.deleteAll()
    }
}

@Dao
interface PlaceCommentDao {
    @Query("SELECT * FROM place_comments ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<PlaceCommentEntity>>

    @Query("SELECT * FROM place_comments ORDER BY createdAtEpochMs DESC")
    suspend fun getAll(): List<PlaceCommentEntity>

    @Query("SELECT * FROM place_comments WHERE id = :commentId LIMIT 1")
    suspend fun getById(commentId: String): PlaceCommentEntity?

    @Query("SELECT COUNT(*) FROM place_comments")
    suspend fun getCount(): Int

    @Upsert
    suspend fun upsert(comment: PlaceCommentEntity)

    @Upsert
    suspend fun upsertAll(comments: List<PlaceCommentEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissingComments(comments: List<PlaceCommentEntity>): List<Long>

    @Query(
        """
        UPDATE place_comments
        SET isLikedByMe = CASE WHEN isLikedByMe = 1 THEN 0 ELSE 1 END,
            likeCount = CASE WHEN isLikedByMe = 1 THEN MAX(0, likeCount - 1) ELSE likeCount + 1 END
        WHERE id = :commentId
        """,
    )
    suspend fun toggleLikeAtomic(commentId: String): Int

    @Query("DELETE FROM place_comments WHERE id = :commentId OR parentCommentId = :commentId")
    suspend fun deleteThreadById(commentId: String)

    @Query("DELETE FROM place_comments WHERE id = :commentId")
    suspend fun deleteById(commentId: String)

    @Query("DELETE FROM place_comments WHERE placeId = :placeId")
    suspend fun deleteByPlaceId(placeId: String)

    @Query("DELETE FROM place_comments")
    suspend fun deleteAll()
}

@Dao
interface PostInteractionDao {
    @Query("SELECT * FROM post_interactions ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<PostInteractionEntity>>

    @Query("SELECT * FROM post_interactions")
    suspend fun getAll(): List<PostInteractionEntity>

    @Query("SELECT * FROM post_interactions WHERE placeId = :placeId LIMIT 1")
    suspend fun getByPlaceId(placeId: String): PostInteractionEntity?

    @Upsert
    suspend fun upsert(interaction: PostInteractionEntity)

    @Upsert
    suspend fun upsertAll(interactions: List<PostInteractionEntity>)

    @Query("DELETE FROM post_interactions WHERE placeId = :placeId")
    suspend fun deleteByPlaceId(placeId: String)

    @Query("DELETE FROM post_interactions")
    suspend fun deleteAll()
}

@Dao
interface SyncOutboxDao {
    @Query("SELECT COUNT(*) FROM sync_outbox WHERE status != 'FAILED_PERMANENT'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE status = 'PENDING'")
    suspend fun getPendingCount(): Int

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE status = 'FAILED_PERMANENT'")
    suspend fun getPermanentFailureCount(): Int

    @Query(
        """
        SELECT * FROM sync_outbox
        WHERE status = 'PENDING' AND nextRetryAtEpochMs <= :nowEpochMs
        ORDER BY createdAtEpochMs ASC
        LIMIT :limit
        """,
    )
    suspend fun getReadyBatch(nowEpochMs: Long, limit: Int = 25): List<SyncOutboxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncOutboxEntity)

    @Query("UPDATE sync_outbox SET status = 'IN_FLIGHT' WHERE id = :id")
    suspend fun markInFlight(id: String)

    @Query(
        """
        UPDATE sync_outbox
        SET status = :status,
            attemptCount = :attemptCount,
            lastError = :lastError,
            nextRetryAtEpochMs = :nextRetryAtEpochMs
        WHERE id = :id
        """,
    )
    suspend fun markFailed(
        id: String,
        status: String,
        attemptCount: Int,
        lastError: String?,
        nextRetryAtEpochMs: Long,
    )

    @Query("DELETE FROM sync_outbox WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE sync_outbox SET status = 'PENDING' WHERE status = 'IN_FLIGHT'")
    suspend fun resetInFlightToPending()

    @Query("DELETE FROM sync_outbox WHERE status = 'FAILED_PERMANENT' AND createdAtEpochMs < :olderThanEpochMs")
    suspend fun pruneOldFailures(olderThanEpochMs: Long)

    @Query("DELETE FROM sync_outbox")
    suspend fun deleteAll()
}
