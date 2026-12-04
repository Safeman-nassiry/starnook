package com.starnook.app.core

import android.app.Activity
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManagerFactory

internal object InAppReviewBridge {
    suspend fun requestInAppReview(activity: Activity): Boolean = runCatching {
        val manager = ReviewManagerFactory.create(activity.applicationContext)
        val info = manager.requestReview()
        manager.launchReview(activity, info)
        true
    }.getOrDefault(false)
}
