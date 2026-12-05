package com.starnook.app.data.sync

import com.starnook.app.data.local.entity.SyncOutboxEntity
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceComment
import java.io.File

/**
 * Snapshot of local contributions queued on-device and ready for cloud synchronization
 * once Supabase PostgreSQL backend credentials are linked.
 */
data class CloudSyncSummary(
    val isCloudConnected: Boolean,
    val providerLabel: String,
    val customPlacesCount: Int,
    val visitsCount: Int,
    val commentsCount: Int,
    val interactionsCount: Int,
    val followedHandlesCount: Int,
    val outboxPendingCount: Int = 0,
) {
    val totalPendingItems: Int
        get() = customPlacesCount + visitsCount + commentsCount + interactionsCount
}

data class SyncItemOutcome(
    val outboxId: String,
    val success: Boolean,
    val retryable: Boolean = true,
    val errorMessage: String? = null,
)

data class CloudFeedPage(
    val places: List<Place>,
    val comments: List<PlaceComment>,
    val nextCursorEpochMs: Long?,
    val hasMore: Boolean,
)

data class CloudUserProfile(
    val userId: String,
    val handle: String,
    val displayName: String,
    val bio: String = "",
    val homeCity: String = "Rabat",
    val avatarPath: String? = null,
    val preferredCategories: Set<com.starnook.app.domain.model.PlaceCategory> = emptySet(),
    val isPrivate: Boolean = false,
    val showTasteScore: Boolean = true,
)

interface CloudSyncGateway {
    val isCloudConnected: Boolean
    val providerLabel: String

    suspend fun syncOutboxBatch(items: List<SyncOutboxEntity>): List<SyncItemOutcome>

    suspend fun uploadMediaFile(localFile: File, subFolder: String): Result<String> =
        Result.failure(IllegalStateException("Cloud storage is not configured"))

    suspend fun pullUserProfile(): Result<CloudUserProfile?> = Result.success(null)

    suspend fun pullCommunityFeedPage(
        city: String? = null,
        beforeEpochMs: Long? = null,
        limit: Int = 50,
        includeComments: Boolean = true,
    ): Result<CloudFeedPage> = Result.success(
        CloudFeedPage(
            places = emptyList(),
            comments = emptyList(),
            nextCursorEpochMs = null,
            hasMore = false,
        ),
    )

    suspend fun pullPlacesInBounds(
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        limit: Int = 200,
    ): Result<List<Place>> = Result.success(emptyList())

    suspend fun pullCommentsForPlace(
        placeId: String,
        beforeEpochMs: Long? = null,
        limit: Int = 50,
    ): Result<List<PlaceComment>> = Result.success(emptyList())

    suspend fun deleteRemoteAccountData(): Result<Unit> = Result.success(Unit)
}

class LocalOnlySyncGateway : CloudSyncGateway {
    override val isCloudConnected: Boolean = false
    override val providerLabel: String = "Local Device Storage (Room + DataStore)"

    override suspend fun syncOutboxBatch(items: List<SyncOutboxEntity>): List<SyncItemOutcome> =
        emptyList()
}
