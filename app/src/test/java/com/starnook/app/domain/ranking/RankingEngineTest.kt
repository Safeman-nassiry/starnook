package com.starnook.app.domain.ranking

import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.model.Visit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RankingEngineTest {

    private fun visit(
        id: String,
        tier: RankingTier? = RankingTier.LOVED,
        pos: Int? = null,
        score: Double? = null,
    ) = Visit(
        id = id,
        placeId = "place-$id",
        visitedAtEpochMs = 1_000L,
        tier = tier,
        rankPositionInTier = pos,
        personalScore = score,
        favoriteDishes = emptyList(),
        tags = emptyList(),
        privateNote = "",
        photoPaths = emptyList(),
    )

    @Test
    fun firstVisitInTierGetsDefaultAnchorScore() {
        val session = RankingEngine.startSession(RankingTier.LOVED, emptyList())
        assertTrue(session.isComplete)
        assertEquals(0, session.insertionIndex)

        val recalibrated = RankingEngine.recalibrateTier(
            tier = RankingTier.LOVED,
            existingTierVisits = emptyList(),
            targetVisit = visit("v1"),
            targetIndex = session.insertionIndex,
        )
        assertEquals(1, recalibrated.size)
        assertEquals(0, recalibrated[0].rankPositionInTier)
        assertEquals(RankingTier.LOVED.defaultAnchorScore, recalibrated[0].personalScore!!, 0.001)
    }

    @Test
    fun binarySearchPlacesPreferredNewItemAtTop() {
        val existing = listOf(
            visit("v1", RankingTier.LOVED, pos = 0, score = 9.9),
            visit("v2", RankingTier.LOVED, pos = 1, score = 8.8),
            visit("v3", RankingTier.LOVED, pos = 2, score = 7.6),
        )
        var session = RankingEngine.startSession(RankingTier.LOVED, existing)
        while (!session.isComplete) {
            session = RankingEngine.applyChoice(session, RankingEngine.ComparisonChoice.PREFER_NEW)
        }
        assertEquals(0, session.insertionIndex)

        val updated = RankingEngine.recalibrateTier(
            tier = RankingTier.LOVED,
            existingTierVisits = existing,
            targetVisit = visit("v4"),
            targetIndex = session.insertionIndex,
        )
        assertEquals(listOf("v4", "v1", "v2", "v3"), updated.map { it.id })
        assertEquals(9.9, updated.first().personalScore!!, 0.001)
        assertEquals(7.6, updated.last().personalScore!!, 0.001)
    }

    @Test
    fun binarySearchPlacesLessPreferredItemAtBottom() {
        val existing = listOf(
            visit("v1", RankingTier.GOOD, pos = 0, score = 7.5),
            visit("v2", RankingTier.GOOD, pos = 1, score = 5.0),
        )
        var session = RankingEngine.startSession(RankingTier.GOOD, existing)
        while (!session.isComplete) {
            session = RankingEngine.applyChoice(session, RankingEngine.ComparisonChoice.PREFER_EXISTING)
        }
        assertEquals(2, session.insertionIndex)

        val updated = RankingEngine.recalibrateTier(
            tier = RankingTier.GOOD,
            existingTierVisits = existing,
            targetVisit = visit("v3"),
            targetIndex = session.insertionIndex,
        )
        assertEquals(listOf("v1", "v2", "v3"), updated.map { it.id })
        assertEquals(7.5, updated[0].personalScore!!, 0.001)
        assertEquals(5.0, updated[2].personalScore!!, 0.001)
    }

    @Test
    fun excludingSelfVisitDuringReRankDoesNotCompareAgainstItself() {
        val existing = listOf(
            visit("v1", RankingTier.LOVED, pos = 0, score = 9.9),
            visit("v2", RankingTier.LOVED, pos = 1, score = 7.6),
        )
        val session = RankingEngine.startSession(
            tier = RankingTier.LOVED,
            existingVisitsInTier = existing,
            excludingVisitId = "v1",
        )
        assertFalse(session.orderedExistingIds.contains("v1"))
        assertEquals(listOf("v2"), session.orderedExistingIds)
    }

    @Test
    fun scoreOrderedListRecalibratesAfterReorderOrDeletion() {
        val reordered = listOf(visit("v2"), visit("v1"))
        val scored = RankingEngine.scoreOrderedList(RankingTier.GOOD, reordered)
        assertEquals(listOf(0, 1), scored.map { it.rankPositionInTier })
        assertEquals(7.5, scored[0].personalScore!!, 0.001)
        assertEquals(5.0, scored[1].personalScore!!, 0.001)

        val singleRemaining = RankingEngine.scoreOrderedList(RankingTier.GOOD, listOf(visit("v2")))
        assertEquals(RankingTier.GOOD.defaultAnchorScore, singleRemaining.first().personalScore!!, 0.001)
    }
}
