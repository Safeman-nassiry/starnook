package com.starnook.app.core

import com.starnook.app.BuildConfig
import com.starnook.app.data.update.AppUpdateManager
import com.starnook.app.domain.model.Place
import java.util.Locale

/**
 * Formats rich, human-readable share text for places and creator profiles using only
 * verified HTTPS links (Google Maps coordinates + flavor-aware Play Store or GitHub Releases)
 * so recipients never encounter dead-domain SSL certificate errors.
 */
object PlaceShareFormatter {

    fun defaultDownloadUrl(): String =
        if (BuildConfig.ALLOW_DIRECT_APK_INSTALL) {
            AppUpdateManager.DEFAULT_RELEASES_PAGE_URL
        } else {
            AppUpdateManager.DEFAULT_PLAY_STORE_URL
        }

    fun formatPlaceShare(
        place: Place,
        categoryLabel: String,
        personalScore: Double? = null,
        highlightCaption: String? = null,
        appDownloadUrl: String = defaultDownloadUrl(),
    ): String = buildString {
        appendLine(place.name)
        val location = place.locationLabel().ifBlank { place.city }
        val ratingPart = when {
            personalScore != null -> " · My Score: ${String.format(Locale.US, "%.1f", personalScore)}/10"
            place.communityRating != null -> " · ★ ${String.format(Locale.US, "%.1f", place.communityRating)}"
            else -> ""
        }
        appendLine("$categoryLabel · $location$ratingPart")

        val snippet = (highlightCaption ?: place.description)
            .trim()
            .replace(Regex("\\s+"), " ")
            .take(180)
        if (snippet.isNotBlank()) {
            appendLine()
            appendLine("\"$snippet\"")
        }

        if (place.latitude != 0.0 || place.longitude != 0.0) {
            val latStr = String.format(Locale.US, "%.6f", place.latitude)
            val lngStr = String.format(Locale.US, "%.6f", place.longitude)
            appendLine()
            appendLine("Map: https://www.google.com/maps/search/?api=1&query=$latStr,$lngStr")
        }

        append("StarNook: $appDownloadUrl")
    }

    fun formatCreatorProfileShare(
        authorName: String,
        authorHandle: String,
        cityFocus: String,
        spotCount: Int,
        appDownloadUrl: String = defaultDownloadUrl(),
    ): String = buildString {
        appendLine("$authorName ($authorHandle) on StarNook")
        if (cityFocus.isNotBlank()) {
            appendLine("$cityFocus · $spotCount curated spots")
        } else {
            appendLine("$spotCount curated spots")
        }
        append("StarNook: $appDownloadUrl")
    }
}
