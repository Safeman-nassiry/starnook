package com.starnook.app.core

import android.content.Context
import android.net.Uri

data class GrowthFunnelSnapshot(
    val firstUtmSource: String?,
    val firstUtmMedium: String?,
    val firstUtmCampaign: String?,
    val lastUtmSource: String?,
    val lastUtmCampaign: String?,
    val milestoneCounts: Map<String, Int>,
    val firstMilestoneTimestamps: Map<String, Long>,
)

/**
 * Privacy-first local funnel & ad-campaign attribution tracker.
 * - Captures sanitized `utm_source`, `utm_medium`, `utm_campaign` from incoming deep links.
 * - Preserves immutable first-touch attribution while updating last-touch attribution.
 * - Tracks local conversion milestones without PII or third-party ad SDKs.
 */
class GrowthAnalyticsTracker(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun recordDeepLinkAttribution(uri: Uri?) {
        if (uri == null) return
        val source = sanitizeUtm(uri.getQueryParameter("utm_source"))
        val medium = sanitizeUtm(uri.getQueryParameter("utm_medium"))
        val campaign = sanitizeUtm(uri.getQueryParameter("utm_campaign"))
        if (source == null && medium == null && campaign == null) return

        val editor = prefs.edit()
        if (source != null) {
            if (!prefs.contains(KEY_FIRST_UTM_SOURCE)) {
                editor.putString(KEY_FIRST_UTM_SOURCE, source)
            }
            editor.putString(KEY_LAST_UTM_SOURCE, source)
        }
        if (medium != null && !prefs.contains(KEY_FIRST_UTM_MEDIUM)) {
            editor.putString(KEY_FIRST_UTM_MEDIUM, medium)
        }
        if (campaign != null) {
            if (!prefs.contains(KEY_FIRST_UTM_CAMPAIGN)) {
                editor.putString(KEY_FIRST_UTM_CAMPAIGN, campaign)
            }
            editor.putString(KEY_LAST_UTM_CAMPAIGN, campaign)
        }
        editor.apply()
    }

    fun recordMilestone(name: String, nowEpochMs: Long = System.currentTimeMillis()) {
        val safeName = sanitizeUtm(name) ?: return
        val countKey = "$PREFIX_COUNT$safeName"
        val tsKey = "$PREFIX_FIRST_TS$safeName"
        val nextCount = prefs.getInt(countKey, 0) + 1
        val editor = prefs.edit().putInt(countKey, nextCount)
        if (!prefs.contains(tsKey)) {
            editor.putLong(tsKey, nowEpochMs)
        }
        editor.apply()
    }

    fun readSnapshot(): GrowthFunnelSnapshot {
        val all = prefs.all
        val counts = linkedMapOf<String, Int>()
        val timestamps = linkedMapOf<String, Long>()
        for ((key, value) in all) {
            when {
                key.startsWith(PREFIX_COUNT) && value is Int ->
                    counts[key.removePrefix(PREFIX_COUNT)] = value
                key.startsWith(PREFIX_FIRST_TS) && value is Long ->
                    timestamps[key.removePrefix(PREFIX_FIRST_TS)] = value
            }
        }
        return GrowthFunnelSnapshot(
            firstUtmSource = prefs.getString(KEY_FIRST_UTM_SOURCE, null),
            firstUtmMedium = prefs.getString(KEY_FIRST_UTM_MEDIUM, null),
            firstUtmCampaign = prefs.getString(KEY_FIRST_UTM_CAMPAIGN, null),
            lastUtmSource = prefs.getString(KEY_LAST_UTM_SOURCE, null),
            lastUtmCampaign = prefs.getString(KEY_LAST_UTM_CAMPAIGN, null),
            milestoneCounts = counts,
            firstMilestoneTimestamps = timestamps,
        )
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val PREFS_NAME = "starnook_growth_prefs"
        const val APP_OPEN = "app_open"
        const val ONBOARDING_COMPLETED = "onboarding_completed"
        const val PLACE_SAVED = "place_saved"
        const val VISIT_RANKED = "visit_ranked"
        const val STORY_SHARED = "story_shared"
        const val REVIEW_PROMPT_SHOWN = "review_prompt_shown"
        const val ACCOUNT_SIGNED_IN = "account_signed_in"

        private const val KEY_FIRST_UTM_SOURCE = "first_utm_source"
        private const val KEY_FIRST_UTM_MEDIUM = "first_utm_medium"
        private const val KEY_FIRST_UTM_CAMPAIGN = "first_utm_campaign"
        private const val KEY_LAST_UTM_SOURCE = "last_utm_source"
        private const val KEY_LAST_UTM_CAMPAIGN = "last_utm_campaign"
        private const val PREFIX_COUNT = "count_"
        private const val PREFIX_FIRST_TS = "first_ts_"

        internal fun sanitizeUtm(raw: String?): String? {
            val cleaned = raw
                ?.trim()
                ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
                ?.take(48)
                ?.trim('_')
                .orEmpty()
            return cleaned.takeIf { it.isNotEmpty() }
        }
    }
}
