package com.starnook.app.core

import android.app.Activity

internal object InAppReviewBridge {
    suspend fun requestInAppReview(activity: Activity): Boolean = false
}
