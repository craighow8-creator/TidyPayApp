package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.google.android.play.core.review.ReviewInfo
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Safe wrapper around Google Play Core In-App Review API.
 * Strictly invoked from Admin HQ (18+ Parents-Only context) after passing [com.example.data.InAppReviewPolicy].
 * Never blocks navigation, never interrupts payday settlement, and gracefully no-ops in
 * Robolectric tests, debug builds, or sideloaded installations without Play Store services.
 */
object PlayReviewCoordinator {
    private const val TAG = "PlayReviewCoordinator"

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    /**
     * Attempts to launch the Play Store in-app review sheet.
     * Returns true if the review flow was dispatched without throwing, false if gracefully no-opped.
     */
    suspend fun requestAndLaunchIfPossible(context: Context): Boolean {
        val activity = findActivity(context) ?: return false
        return runCatching {
            val manager = ReviewManagerFactory.create(activity)
            val reviewInfo: ReviewInfo = suspendCancellableCoroutine<ReviewInfo?> { cont ->
                val task = manager.requestReviewFlow()
                task.addOnCompleteListener { completed ->
                    if (!cont.isActive) return@addOnCompleteListener
                    if (completed.isSuccessful) {
                        cont.resume(completed.result)
                    } else {
                        cont.resume(null)
                    }
                }
            } ?: return@runCatching false

            suspendCancellableCoroutine<Boolean> { cont ->
                val flowTask = manager.launchReviewFlow(activity, reviewInfo)
                flowTask.addOnCompleteListener {
                    if (cont.isActive) {
                        cont.resume(true)
                    }
                }
            }
        }.onFailure { err ->
            Log.d(TAG, "Play In-App Review gracefully no-opped: ${err.message}")
        }.getOrDefault(false)
    }
}
