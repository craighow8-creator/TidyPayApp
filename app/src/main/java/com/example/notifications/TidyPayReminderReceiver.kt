package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.R
import com.example.data.FamilySettings
import com.example.data.TidyPayDatabase
import com.example.data.toDomain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Handles smart daily habit check-ins, due-soon chore alerts, weekly payday notifications,
 * quiet-hours suppression, and clean alarm restoration after device reboot.
 */
class TidyPayReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED) {
            TidyPayReminderManager.applyStoredSchedule(context)
            val pendingResult = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val settings = TidyPayDatabase.getInstance(appCtx).dao().getSettings()?.toDomain()
                    if (settings != null && settings.onboarded && settings.autoPaydayEnabled) {
                        AutoPaydayScheduler.syncSchedule(
                            context = appCtx,
                            enabled = true,
                            dayOfWeek = settings.autoPaydayDayOfWeek,
                            hour = settings.autoPaydayHour
                        )
                    }
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        val supported = action == TidyPayReminderManager.ACTION_MORNING_REMINDER ||
            action == TidyPayReminderManager.ACTION_EVENING_REMINDER ||
            action == TidyPayReminderManager.ACTION_DUE_SOON_REMINDER ||
            action == TidyPayReminderManager.ACTION_PAYDAY_REMINDER
        if (!supported) return

        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val config = TidyPayReminderManager.readStoredSchedule(appCtx)
                val nowHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                if (SmartReminderEngine.isWithinQuietHours(
                        hourOfDay = nowHour,
                        enabled = config.quietHoursEnabled,
                        startHour = config.quietStartHour,
                        endHour = config.quietEndHour
                    )
                ) {
                    return@launch
                }

                val dao = TidyPayDatabase.getInstance(appCtx).dao()
                val settings = dao.getSettings()?.toDomain() ?: FamilySettings()
                val children = dao.getAllChildren().map { it.toDomain() }
                val standards = dao.getAllStandards().map { it.toDomain() }
                val chores = dao.getAllChores().map { it.toDomain() }

                when (action) {
                    TidyPayReminderManager.ACTION_MORNING_REMINDER -> {
                        val copy = SmartReminderEngine.buildMorningDigest(
                            children = children,
                            standards = standards,
                            chores = chores,
                            settings = settings
                        ) ?: if (children.isEmpty()) {
                            SmartNotificationCopy(
                                title = appCtx.getString(R.string.reminder_morning_title),
                                body = appCtx.getString(R.string.reminder_morning_body)
                            )
                        } else {
                            null
                        }
                        if (copy != null) {
                            TidyPayReminderManager.postReminderNotification(
                                context = appCtx,
                                notificationId = TidyPayReminderManager.NOTIF_ID_MORNING,
                                title = copy.title,
                                body = copy.body,
                                destination = com.example.widget.TidyPayWidgetDeepLink.DEST_STANDARDS
                            )
                        }
                    }

                    TidyPayReminderManager.ACTION_EVENING_REMINDER -> {
                        val copy = SmartReminderEngine.buildEveningDigest(
                            children = children,
                            standards = standards,
                            chores = chores,
                            settings = settings
                        ) ?: if (children.isEmpty()) {
                            SmartNotificationCopy(
                                title = appCtx.getString(R.string.reminder_evening_title),
                                body = appCtx.getString(R.string.reminder_evening_body)
                            )
                        } else {
                            null
                        }
                        if (copy != null) {
                            TidyPayReminderManager.postReminderNotification(
                                context = appCtx,
                                notificationId = TidyPayReminderManager.NOTIF_ID_EVENING,
                                title = copy.title,
                                body = copy.body,
                                destination = com.example.widget.TidyPayWidgetDeepLink.DEST_STANDARDS
                            )
                        }
                    }

                    TidyPayReminderManager.ACTION_DUE_SOON_REMINDER -> {
                        val copy = SmartReminderEngine.buildDueSoonDigest(
                            children = children,
                            chores = chores,
                            settings = settings
                        )
                        if (copy != null) {
                            TidyPayReminderManager.postReminderNotification(
                                context = appCtx,
                                notificationId = TidyPayReminderManager.NOTIF_ID_DUE_SOON,
                                title = copy.title,
                                body = copy.body,
                                destination = com.example.widget.TidyPayWidgetDeepLink.DEST_TASKS
                            )
                        }
                    }

                    TidyPayReminderManager.ACTION_PAYDAY_REMINDER -> {
                        val copy = SmartReminderEngine.buildPaydayDigest(
                            children = children,
                            chores = chores,
                            settings = settings
                        )
                        TidyPayReminderManager.postReminderNotification(
                            context = appCtx,
                            notificationId = TidyPayReminderManager.NOTIF_ID_PAYDAY,
                            title = copy.title,
                            body = copy.body,
                            destination = com.example.widget.TidyPayWidgetDeepLink.DEST_ADMIN
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
