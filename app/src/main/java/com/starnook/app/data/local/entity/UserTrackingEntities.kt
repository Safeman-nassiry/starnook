package com.starnook.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.starnook.app.domain.model.CollectionMembership
import com.starnook.app.domain.model.PlaceCollection
import com.starnook.app.domain.model.PlaceComment
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.model.SavedPlace
import com.starnook.app.domain.model.Visit

@Entity(
    tableName = "saved_places",
    foreignKeys = [
        ForeignKey(
            entity = PlaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["placeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SavedPlaceEntity(
    @PrimaryKey val placeId: String,
    val savedAtEpochMs: Long,
) {
    fun toDomain() = SavedPlace(placeId = placeId, savedAtEpochMs = savedAtEpochMs)

    companion object {
        fun fromDomain(saved: SavedPlace) = SavedPlaceEntity(
            placeId = saved.placeId,
            savedAtEpochMs = saved.savedAtEpochMs,
        )
    }
}

@Entity(
    tableName = "visits",
    foreignKeys = [
        ForeignKey(
            entity = PlaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["placeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["placeId"]),
        Index(value = ["tier", "rankPositionInTier"]),
    ],
)
data class VisitEntity(
    @PrimaryKey val id: String,
    val placeId: String,
    val visitedAtEpochMs: Long,
    val tier: RankingTier?,
    val rankPositionInTier: Int?,
    val personalScore: Double?,
    val favoriteDishes: List<String>,
    val tags: List<String>,
    val privateNote: String,
    val photoPaths: List<String>,
    val companions: String,
    val updatedAtEpochMs: Long,
) {
    fun toDomain() = Visit(
        id = id,
        placeId = placeId,
        visitedAtEpochMs = visitedAtEpochMs,
        tier = tier,
        rankPositionInTier = rankPositionInTier,
        personalScore = personalScore,
        favoriteDishes = favoriteDishes,
        tags = tags,
        privateNote = privateNote,
        photoPaths = photoPaths,
        companions = companions,
        updatedAtEpochMs = updatedAtEpochMs,
    )

    companion object {
        fun fromDomain(visit: Visit) = VisitEntity(
            id = visit.id,
            placeId = visit.placeId,
            visitedAtEpochMs = visit.visitedAtEpochMs,
            tier = visit.tier,
            rankPositionInTier = visit.rankPositionInTier,
            personalScore = visit.personalScore,
            favoriteDishes = visit.favoriteDishes,
            tags = visit.tags,
            privateNote = visit.privateNote,
            photoPaths = visit.photoPaths,
            companions = visit.companions,
            updatedAtEpochMs = visit.updatedAtEpochMs,
        )
    }
}

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val accentColorHex: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
) {
    fun toDomain() = PlaceCollection(
        id = id,
        title = title,
        description = description,
        accentColorHex = accentColorHex,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )

    companion object {
        fun fromDomain(collection: PlaceCollection) = CollectionEntity(
            id = collection.id,
            title = collection.title,
            description = collection.description,
            accentColorHex = collection.accentColorHex,
            createdAtEpochMs = collection.createdAtEpochMs,
            updatedAtEpochMs = collection.updatedAtEpochMs,
        )
    }
}

@Entity(
    tableName = "collection_memberships",
    primaryKeys = ["collectionId", "placeId"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PlaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["placeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["placeId"])],
)
data class CollectionMembershipEntity(
    val collectionId: String,
    val placeId: String,
    val addedAtEpochMs: Long,
) {
    fun toDomain() = CollectionMembership(
        collectionId = collectionId,
        placeId = placeId,
        addedAtEpochMs = addedAtEpochMs,
    )

    companion object {
        fun fromDomain(m: CollectionMembership) = CollectionMembershipEntity(
            collectionId = m.collectionId,
            placeId = m.placeId,
            addedAtEpochMs = m.addedAtEpochMs,
        )
    }
}

@Entity(
    tableName = "place_comments",
    foreignKeys = [
        ForeignKey(
            entity = PlaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["placeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["placeId", "createdAtEpochMs"])],
)
data class PlaceCommentEntity(
    @PrimaryKey val id: String,
    val placeId: String,
    val authorName: String,
    val authorHandle: String,
    val body: String,
    val createdAtEpochMs: Long,
) {
    fun toDomain() = PlaceComment(
        id = id,
        placeId = placeId,
        authorName = authorName,
        authorHandle = authorHandle,
        body = body,
        createdAtEpochMs = createdAtEpochMs,
    )

    companion object {
        fun fromDomain(comment: PlaceComment) = PlaceCommentEntity(
            id = comment.id,
            placeId = comment.placeId,
            authorName = comment.authorName,
            authorHandle = comment.authorHandle,
            body = comment.body,
            createdAtEpochMs = comment.createdAtEpochMs,
        )
    }
}
