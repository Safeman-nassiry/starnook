package com.starnook.app.domain.ranking

import com.starnook.app.domain.model.RankingTier
import com.starnook.app.domain.model.Visit
import kotlin.math.roundToInt

/**
 * Pure, deterministic Beli-inspired comparative ranking engine.
 *
 * Places within each [RankingTier] are ordered from index 0 (favorite in tier)
 * to index N-1 (least favorite in tier), then mapped cleanly onto the tier's
 * personal score band so scores stay calibrated and free of 5-star inflation.
 */
object RankingEngine {

    data class ComparisonSession(
        val tier: RankingTier,
        val orderedExistingIds: List<String>,
        val lowIndex: Int,
        val highIndex: Int,
    ) {
        val isComplete: Boolean get() = lowIndex > highIndex

        val currentPivotIndex: Int
            get() = (lowIndex + highIndex) / 2

        val currentCandidateVisitId: String?
            get() = if (isComplete) null else orderedExistingIds.getOrNull(currentPivotIndex)

        val insertionIndex: Int
            get() = lowIndex.coerceIn(0, orderedExistingIds.size)

        val remainingEstimatedSteps: Int
            get() {
                if (isComplete) return 0
                val span = (highIndex - lowIndex + 1).coerceAtLeast(1)
                var steps = 0
                var s = span
                while (s > 0) {
                    steps++
                    s /= 2
                }
                return steps
            }
    }

    enum class ComparisonChoice {
        PREFER_NEW,
        PREFER_EXISTING,
        ABOUT_THE_SAME,
    }

    fun startSession(
        tier: RankingTier,
        existingVisitsInTier: List<Visit>,
        excludingVisitId: String? = null,
    ): ComparisonSession {
        val ordered = existingVisitsInTier
            .filter { it.tier == tier && it.id != excludingVisitId }
            .sortedWith(
                compareBy<Visit>(
                    { it.rankPositionInTier ?: Int.MAX_VALUE },
                    { -(it.personalScore ?: 0.0) },
                    { -it.visitedAtEpochMs },
                ),
            )
            .map { it.id }

        return ComparisonSession(
            tier = tier,
            orderedExistingIds = ordered,
            lowIndex = 0,
            highIndex = ordered.lastIndex,
        )
    }

    fun applyChoice(
        session: ComparisonSession,
        choice: ComparisonChoice,
    ): ComparisonSession {
        if (session.isComplete) return session
        val mid = session.currentPivotIndex
        return when (choice) {
            ComparisonChoice.PREFER_NEW -> session.copy(highIndex = mid - 1)
            ComparisonChoice.PREFER_EXISTING -> session.copy(lowIndex = mid + 1)
            ComparisonChoice.ABOUT_THE_SAME -> session.copy(
                lowIndex = mid + 1,
                highIndex = mid,
            )
        }
    }

    /**
     * Recalculates [rankPositionInTier] and [personalScore] for every visit in [tier]
     * after inserting or moving [targetVisit] at [targetIndex].
     */
    fun recalibrateTier(
        tier: RankingTier,
        existingTierVisits: List<Visit>,
        targetVisit: Visit,
        targetIndex: Int,
    ): List<Visit> {
        val remaining = existingTierVisits
            .filter { it.id != targetVisit.id && it.tier == tier }
            .sortedWith(
                compareBy<Visit>(
                    { it.rankPositionInTier ?: Int.MAX_VALUE },
                    { -(it.personalScore ?: 0.0) },
                    { -it.visitedAtEpochMs },
                ),
            )
            .toMutableList()

        val clampedIndex = targetIndex.coerceIn(0, remaining.size)
        remaining.add(clampedIndex, targetVisit.copy(tier = tier))
        return scoreOrderedList(tier, remaining)
    }

    /**
     * Re-scores an ordered list of visits in [tier] after a deletion or manual reorder.
     */
    fun scoreOrderedList(
        tier: RankingTier,
        orderedVisits: List<Visit>,
    ): List<Visit> {
        val count = orderedVisits.size
        if (count == 0) return emptyList()
        if (count == 1) {
            return listOf(
                orderedVisits.first().copy(
                    tier = tier,
                    rankPositionInTier = 0,
                    personalScore = tier.defaultAnchorScore,
                ),
            )
        }
        val span = tier.maxScore - tier.minScore
        return orderedVisits.mapIndexed { index, visit ->
            val fractionFromTop = index.toDouble() / (count - 1).toDouble()
            val rawScore = tier.maxScore - (fractionFromTop * span)
            val rounded = (rawScore * 10.0).roundToInt() / 10.0
            visit.copy(
                tier = tier,
                rankPositionInTier = index,
                personalScore = rounded.coerceIn(tier.minScore, tier.maxScore),
            )
        }
    }
}
