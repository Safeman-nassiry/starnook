package com.starnook.app.domain.recommendation

import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceRecommendation
import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.model.UserPreferences
import com.starnook.app.domain.model.Visit

/**
 * Transparent, deterministic rule-based recommendation engine.
 * Never fabricates ratings or claims AI behavior; provides explicit reasons
 * derived from user interests, home city, and ranked visits.
 */
object RecommendationEngine {

    fun recommendPlaces(
        allPlaces: List<Place>,
        preferences: UserPreferences,
        visits: List<Visit>,
        savedPlaceIds: Set<String>,
        limit: Int = 12,
    ): List<PlaceRecommendation> {
        val visitedPlaceIds = visits.map { it.placeId }.toSet()
        val placeById = allPlaces.associateBy { it.id }

        val lovedVisits = visits.filter { it.tier == RankingTier.LOVED }
        val lovedPlaces = lovedVisits.mapNotNull { placeById[it.placeId] }
        val lovedCuisines = lovedPlaces.flatMap { it.cuisines }.groupingBy { it.lowercase() }.eachCount()
        val lovedTags = lovedPlaces.flatMap { it.tags }.groupingBy { it.lowercase() }.eachCount()

        return allPlaces
            .asSequence()
            .filter { it.id !in visitedPlaceIds }
            .map { place ->
                var score = 0
                val reasons = mutableListOf<String>()

                if (place.category in preferences.preferredCategories) {
                    score += 35
                    reasons += "Matches your interest in ${place.category.pluralName}"
                }

                if (place.city.equals(preferences.homeCity, ignoreCase = true)) {
                    score += 25
                    reasons += "In ${place.city}"
                }

                val matchingLovedPlace = lovedPlaces.firstOrNull { loved ->
                    loved.category == place.category ||
                        loved.cuisines.any { c -> place.cuisines.any { it.equals(c, ignoreCase = true) } }
                }
                if (matchingLovedPlace != null) {
                    score += 22
                    reasons += "Similar vibe to ${matchingLovedPlace.name}"
                }

                val cuisineOverlap = place.cuisines.sumOf { lovedCuisines[it.lowercase()] ?: 0 }
                val tagOverlap = place.tags.sumOf { lovedTags[it.lowercase()] ?: 0 }
                score += (cuisineOverlap * 8) + (tagOverlap * 4)

                if (place.id in savedPlaceIds) {
                    score += 10
                    if (reasons.isEmpty()) reasons += "On your Want to Try list"
                }

                val primaryReason = reasons.firstOrNull()
                    ?: "${place.category.displayName} in ${place.city}"

                PlaceRecommendation(
                    place = place,
                    reason = primaryReason,
                    relevanceScore = score,
                )
            }
            .sortedWith(
                compareByDescending<PlaceRecommendation> { it.relevanceScore }
                    .thenBy { it.place.name },
            )
            .take(limit)
            .toList()
    }
}
