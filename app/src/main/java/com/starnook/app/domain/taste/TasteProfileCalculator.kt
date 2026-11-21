package com.starnook.app.domain.taste

import com.starnook.app.domain.model.CategoryBreakdownItem
import com.starnook.app.domain.model.CityBreakdownItem
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.model.TasteProfileSummary
import com.starnook.app.domain.model.Visit
import kotlin.math.roundToInt

object TasteProfileCalculator {

    fun compute(
        placesById: Map<String, Place>,
        visits: List<Visit>,
        wantToTryCount: Int,
        collectionsCount: Int,
    ): TasteProfileSummary {
        val rankedVisits = visits.filter { it.personalScore != null && it.tier != null }
        val avgScore = if (rankedVisits.isEmpty()) {
            null
        } else {
            val mean = rankedVisits.mapNotNull { it.personalScore }.average()
            (mean * 10.0).roundToInt() / 10.0
        }

        val categoryGroups = visits.mapNotNull { visit ->
            placesById[visit.placeId]?.let { place -> place.category to visit }
        }.groupBy({ it.first }, { it.second })

        val topCategories = categoryGroups.entries
            .map { (category, catVisits) ->
                val scores = catVisits.mapNotNull { it.personalScore }
                CategoryBreakdownItem(
                    category = category,
                    count = catVisits.size,
                    averageScore = if (scores.isEmpty()) null else (scores.average() * 10.0).roundToInt() / 10.0,
                )
            }
            .sortedWith(compareByDescending<CategoryBreakdownItem> { it.count }.thenByDescending { it.averageScore ?: 0.0 })

        val topCities = visits
            .mapNotNull { placesById[it.placeId]?.city }
            .groupingBy { it }
            .eachCount()
            .entries
            .map { CityBreakdownItem(city = it.key, count = it.value) }
            .sortedByDescending { it.count }
            .take(5)

        val topDishes = visits
            .flatMap { it.favoriteDishes }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .map { it.key to it.value }
            .sortedByDescending { it.second }
            .take(8)

        val tierCounts = RankingTier.entries.associateWith { tier ->
            rankedVisits.count { it.tier == tier }
        }

        return TasteProfileSummary(
            visitedCount = visits.map { it.placeId }.distinct().size,
            rankedCount = rankedVisits.size,
            wantToTryCount = wantToTryCount,
            collectionsCount = collectionsCount,
            averagePersonalScore = avgScore,
            topCategories = topCategories,
            topCities = topCities,
            topDishes = topDishes,
            tierCounts = tierCounts,
        )
    }
}
