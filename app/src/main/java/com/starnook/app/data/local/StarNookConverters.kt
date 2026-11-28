package com.starnook.app.data.local

import androidx.room.TypeConverter
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PlaceSource
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.RankingTier
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class StarNookConverters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromStringList(list: List<String>): String = json.encodeToString(list)

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isBlank()) emptyList() else json.decodeFromString(value)

    @TypeConverter
    fun fromPlaceCategory(value: PlaceCategory): String = value.name

    @TypeConverter
    fun toPlaceCategory(value: String): PlaceCategory = PlaceCategory.valueOf(value)

    @TypeConverter
    fun fromPlaceCategoryList(list: List<PlaceCategory>): String =
        json.encodeToString(list.map { it.name })

    @TypeConverter
    fun toPlaceCategoryList(value: String): List<PlaceCategory> =
        if (value.isBlank()) {
            emptyList()
        } else {
            json.decodeFromString<List<String>>(value)
                .mapNotNull { runCatching { PlaceCategory.valueOf(it) }.getOrNull() }
        }

    @TypeConverter
    fun fromPriceTier(value: PriceTier): String = value.name

    @TypeConverter
    fun toPriceTier(value: String): PriceTier = PriceTier.valueOf(value)

    @TypeConverter
    fun fromPlaceSource(value: PlaceSource): String = value.name

    @TypeConverter
    fun toPlaceSource(value: String): PlaceSource = PlaceSource.valueOf(value)

    @TypeConverter
    fun fromRankingTier(value: RankingTier?): String? = value?.name

    @TypeConverter
    fun toRankingTier(value: String?): RankingTier? = value?.let { RankingTier.valueOf(it) }
}
