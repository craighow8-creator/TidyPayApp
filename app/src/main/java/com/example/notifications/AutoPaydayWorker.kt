package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.AutoPaydayBatchRecord
import com.example.data.AutoPaydayScheduleHelper
import com.example.data.TidyPayRepository
import com.example.data.formatCurrencyPence
import com.example.widget.TidyPayWidgetDeepLink
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker for opt-in Scheduled Auto-Payday.
 * - Defaults to OFF (never runs unless parent explicitly enabled Auto-Payday).
 * - Completely idempotent per ISO week via persisted `lastAutoPaydayPeriodKey`.
 * - Posts a parent summary notification deep-linking to Admin HQ Inbox (where 1-tap Undo lives).
 * - Automatically schedules the next week's run after completing.
 */
class AutoPaydayWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repository = TidyPayRepository(applicationContext)
        val settings = repository.getFamilySettingsSnapshot()
        if (settings == null || !settings.onboarded || !settings.autoPaydayEnabled || repository.isLinkedChildDevice(settings)) {
            return Result.success()
        }

        val outcome = repository.runScheduledAutoPaydayIfDue().getOrNull()
        val batch = outcome?.batch
        if (outcome != null && outcome.executed && batch != null) {
            val copy = buildParentSummaryNotification(batch, settings.currencySymbol)
            TidyPayReminderManager.postReminderNotification(
                context = applicationContext,
                notificationId = NOTIF_ID_AUTO_PAYDAY,
                title = copy.title,
                body = copy.body,
                destination = TidyPayWidgetDeepLink.DEST_ADMIN
            )
        }

        // Re-arm for next week's scheduled slot
        AutoPaydayScheduler.syncSchedule(
            context = applicationContext,
            enabled = settings.autoPaydayEnabled,
            dayOfWeek = settings.autoPaydayDayOfWeek,
            hour = settings.autoPaydayHour
        )
        return Result.success()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "tidypay_scheduled_auto_payday"
        const val NOTIF_ID_AUTO_PAYDAY = 4155

        fun buildParentSummaryNotification(
            batch: AutoPaydayBatchRecord,
            currencySymbol: String
        ): SmartNotificationCopy {
            val paidCount = batch.paidChildren.size
            val skippedCount = batch.skippedChildren.size
            val totalLabel = formatCurrencyPence(batch.totalCreditedPence, currencySymbol)
            val title = if (paidCount > 0) {
                "Auto-Payday settled ($totalLabel)"
            } else {
                "Auto-Payday review needed"
            }
            val body = buildString {
                if (paidCount > 0) {
                    val names = batch.paidChildren.joinToString(", ") { it.childName }
                    append("Credited $names ($totalLabel).")
                } else {
                    append("No children qualified for automatic allowance.")
                }
                if (skippedCount > 0) {
                    val skippedNames = batch.skippedChildren.joinToString(", ") { it.childName }
                    append(" Skipped: $skippedNames — review in Admin HQ Inbox.")
                } else {
                    append(" Open Admin HQ Inbox for 1-tap Undo.")
                }
            }
            return SmartNotificationCopy(title = title, body = body)
        }
    }
}

/**
 * Schedules or cancels the unique WorkManager job for opt-in Auto-Payday.
 * Wrapped in runCatching so unit/Robolectric environments without WorkManager initialization stay safe.
 */
object AutoPaydayScheduler {
    private const val TAG = "AutoPaydayScheduler"

    fun syncSchedule(
        context: Context,
        enabled: Boolean,
        dayOfWeek: Int,
        hour: Int,
        nowMs: Long = System.currentTimeMillis()
    ) {
        runCatching {
            val workManager = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                workManager.cancelUniqueWork(AutoPaydayWorker.UNIQUE_WORK_NAME)
                return@runCatching
            }
            val delayMs = AutoPaydayScheduleHelper.computeDelayUntilNextRunMs(
                dayOfWeek1To7 = dayOfWeek,
                hour0To23 = hour,
                nowMs = nowMs
            )
            val request = OneTimeWorkRequestBuilder<AutoPaydayWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            workManager.enqueueUniqueWork(
                AutoPaydayWorker.UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }.onFailure { err ->
            Log.d(TAG, "Skipped WorkManager Auto-Payday schedule update: ${err.message}")
        }
    }
}
