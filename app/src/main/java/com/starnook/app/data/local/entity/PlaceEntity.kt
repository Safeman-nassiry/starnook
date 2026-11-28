package com.starnook.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier

@Entity(
    tableName = "places",
    indices = [
        Index(value = ["city"]),
        Index(value = ["category"]),
        Index(value = ["name"]),
        Index(value = ["source"]),
        Index(value = ["communityRating"]),
        Index(value = ["createdAtEpochMs"]),
        Index(value = ["city", "category"]),
    ],
)
data class PlaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: PlaceCategory,
    val categories: List<PlaceCategory> = emptyList(),
    val cuisines: List<String>,
    val tags: List<String>,
    val countryCode: String,
    val city: String,
    val neighborhood: String,
    val address: String?,
    val latitude: Double,
    val longitude: Double,
    val priceTier: PriceTier,
    val description: String,
    val openingHours: String?,
    val website: String?,
    val phone: String?,
    val signatureItems: List<String>,
    val accentColorHex: Long,
    val source: PlaceSource,
    val sourceExternalId: String?,
    val createdAtEpochMs: Long,
    val photoPaths: List<String> = emptyList(),
    val communityRating: Double? = null,
    val communityReviewCount: Int? = null,
    val ratingSource: String? = null,
) {
    fun toDomain(): Place = Place(
        id = id,
        name = name,
        category = category,
        categories = if (categories.isNotEmpty()) categories else listOf(category),
        cuisines = cuisines,
        tags = tags,
        countryCode = countryCode,
        city = city,
        neighborhood = neighborhood,
        address = address,
        latitude = latitude,
        longitude = longitude,
        priceTier = priceTier,
        description = description,
        openingHours = openingHours,
        website = website,
        phone = phone,
        signatureItems = signatureItems,
        accentColorHex = accentColorHex,
        source = source,
        sourceExternalId = sourceExternalId,
        createdAtEpochMs = createdAtEpochMs,
        photoPaths = photoPaths,
        communityRating = communityRating,
        communityReviewCount = communityReviewCount,
        ratingSource = ratingSource,
    )

    companion object {
        fun fromDomain(place: Place): PlaceEntity = PlaceEntity(
            id = place.id,
            name = place.name,
            category = place.category,
            categories = place.allCategories(),
            cuisines = place.cuisines,
            tags = place.tags,
            countryCode = place.countryCode,
            city = place.city,
            neighborhood = place.neighborhood,
            address = place.address,
            latitude = place.latitude,
            longitude = place.longitude,
            priceTier = place.priceTier,
            description = place.description,
            openingHours = place.openingHours,
            website = place.website,
            phone = place.phone,
            signatureItems = place.signatureItems,
            accentColorHex = place.accentColorHex,
            source = place.source,
            sourceExternalId = place.sourceExternalId,
            createdAtEpochMs = place.createdAtEpochMs,
            photoPaths = place.photoPaths,
            communityRating = place.communityRating,
            communityReviewCount = place.communityReviewCount,
            ratingSource = place.ratingSource,
        )
    }
}
