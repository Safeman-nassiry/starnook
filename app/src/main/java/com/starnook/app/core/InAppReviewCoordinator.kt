package com.starnook.app.core

import android.app.Activity
import android.content.Context

/**
 * Coordinates Google Play In-App Review prompts at natural happy moments
 * (after completing ranked visits) with strict milestone & 14-day cooldown gating.
 */
class InAppReviewCoordinator(
    context: Context,
    private val growthTracker: GrowthAnalyticsTracker? = null,
) {
    private val prefs = context.applicationContext
        .getSharedPreferences(GrowthAnalyticsTracker.PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun maybePromptAfterRanking(
        activity: Activity,
        rankedVisitsCount: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Boolean {
        val completed = prefs.getStringSet(KEY_COMPLETED_MILESTONES, emptySet())
            .orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()
        val lastPrompt = prefs.getLong(KEY_LAST_PROMPT_EPOCH_MS, 0L)

        val eligible = resolveEligibleMilestone(
            rankedVisitsCount = rankedVisitsCount,
            completedMilestones = completed,
            lastPromptEpochMs = lastPrompt,
            nowEpochMs = nowEpochMs,
        ) ?: return false

        val updatedMilestones = (completed + eligible).map { it.toString() }.toSet()
        prefs.edit()
            .putStringSet(KEY_COMPLETED_MILESTONES, updatedMilestones)
            .putLong(KEY_LAST_PROMPT_EPOCH_MS, nowEpochMs)
            .apply()

        growthTracker?.recordMilestone(GrowthAnalyticsTracker.REVIEW_PROMPT_SHOWN, nowEpochMs)
        return InAppReviewBridge.requestInAppReview(activity)
    }

    companion object {
        private const val KEY_COMPLETED_MILESTONES = "review_completed_milestones"
        private const val KEY_LAST_PROMPT_EPOCH_MS = "review_last_prompt_epoch_ms"
        private const val COOLDOWN_MS = 14L * 24L * 60L * 60L * 1000L
        private val MILESTONES = listOf(3, 8, 20)

        fun resolveEligibleMilestone(
            rankedVisitsCount: Int,
            completedMilestones: Set<Int>,
            lastPromptEpochMs: Long,
            nowEpochMs: Long,
        ): Int? {
            if (lastPromptEpochMs > 0L && (nowEpochMs - lastPromptEpochMs) < COOLDOWN_MS) {
                return null
            }
            return MILESTONES
                .filter { it <= rankedVisitsCount && it !in completedMilestones }
                .maxOrNull()
        }
    }
}
