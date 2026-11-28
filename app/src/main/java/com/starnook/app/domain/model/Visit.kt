package com.starnook.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class RankingTier(
    val label: String,
    val subtitle: String,
    val minScore: Double,
    val maxScore: Double,
    val defaultAnchorScore: Double,
) {
    LOVED(
        label = "Loved it",
        subtitle = "Would happily go back anytime",
        minScore = 7.6,
        maxScore = 9.9,
        defaultAnchorScore = 8.8,
    ),
    GOOD(
        label = "It was good",
        subtitle = "Solid spot worth remembering",
        minScore = 5.0,
        maxScore = 7.5,
        defaultAnchorScore = 6.4,
    ),
    NOT_FOR_ME(
        label = "Wasn't for me",
        subtitle = "Not my style, good to note",
        minScore = 1.5,
        maxScore = 4.9,
        defaultAnchorScore = 3.5,
    ),
}

@Serializable
data class Visit(
    val id: String,
    val placeId: String,
    val visitedAtEpochMs: Long,
    val tier: RankingTier?,
    val rankPositionInTier: Int?,
    val personalScore: Double?,
    val favoriteDishes: List<String>,
    val tags: List<String>,
    val privateNote: String,
    val photoPaths: List<String>,
    val companions: String = "",
    val updatedAtEpochMs: Long = visitedAtEpochMs,
)

@Serializable
data class SavedPlace(
    val placeId: String,
    val savedAtEpochMs: Long,
)

@Serializable
data class PlaceCollection(
    val id: String,
    val title: String,
    val description: String,
    val accentColorHex: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Serializable
data class CollectionMembership(
    val collectionId: String,
    val placeId: String,
    val addedAtEpochMs: Long,
)

data class PlaceWithUserState(
    val place: Place,
    val isWantToTry: Boolean,
    val latestVisit: Visit?,
    val visitCount: Int,
    val collectionIds: List<String>,
) {
    val primaryPhotoPath: String?
        get() = place.photoPaths.firstOrNull() ?: latestVisit?.photoPaths?.firstOrNull()
}

@Serializable
data class PlaceComment(
    val id: String,
    val placeId: String,
    val authorName: String,
    val authorHandle: String,
    val body: String,
    val createdAtEpochMs: Long,
    val parentCommentId: String? = null,
    val likeCount: Int = 0,
    val isLikedByMe: Boolean = false,
)

@Serializable
data class PostInteraction(
    val placeId: String,
    val isFavorited: Boolean = false,
    val reactionEmoji: String? = null,
    val starRating: Int? = null,
    val isSuperstar: Boolean = false,
    val isReposted: Boolean = false,
    val updatedAtEpochMs: Long = 0L,
)
