package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.PayoutSchedule
import java.util.Calendar

data class ReminderScheduleConfig(
    val enabled: Boolean = false,
    val morningHour: Int = 8,
    val eveningHour: Int = 19,
    val paydayEnabled: Boolean = false,
    val payoutScheduleName: String = PayoutSchedule.WEEKLY_FRIDAY.name,
    val approvalAlertsEnabled: Boolean = true,
    val dueSoonAlertsEnabled: Boolean = false,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 21,
    val quietEndHour: Int = 7,
    val mutedReminderChildIds: List<String> = emptyList()
)

/**
 * Play-policy-compliant local reminder & instant parent approval manager using
 * AlarmManager.setInexactRepeating (requires ZERO restricted SCHEDULE_EXACT_ALARM permissions)
 * and dual Android notification channels (Scheduled Reminders + High-Priority Parent Approvals).
 */
object TidyPayReminderManager {

    const val CHANNEL_ID_REMINDERS = "tidypay_daily_reminders"
    const val CHANNEL_ID_APPROVALS = "tidypay_parent_approvals"
    const val CHANNEL_ID_CHILD_ALERTS = "tidypay_child_alerts"

    const val ACTION_MORNING_REMINDER = "com.example.tidypay.ACTION_MORNING_REMINDER"
    const val ACTION_EVENING_REMINDER = "com.example.tidypay.ACTION_EVENING_REMINDER"
    const val ACTION_PAYDAY_REMINDER = "com.example.tidypay.ACTION_PAYDAY_REMINDER"
    const val ACTION_DUE_SOON_REMINDER = "com.example.tidypay.ACTION_DUE_SOON_REMINDER"

    private const val PREFS_NAME = "tidypay_reminder_prefs"
    private const val KEY_ENABLED = "reminders_enabled"
    private const val KEY_MORNING_HOUR = "morning_hour"
    private const val KEY_EVENING_HOUR = "evening_hour"
    private const val KEY_PAYDAY_ENABLED = "payday_enabled"
    private const val KEY_PAYOUT_SCHEDULE = "payout_schedule"
    private const val KEY_APPROVAL_ALERTS = "approval_alerts_enabled"
    private const val KEY_DUE_SOON_ALERTS = "due_soon_alerts_enabled"
    private const val KEY_QUIET_ENABLED = "quiet_hours_enabled"
    private const val KEY_QUIET_START = "quiet_start_hour"
    private const val KEY_QUIET_END = "quiet_end_hour"
    private const val KEY_MUTED_CHILDREN = "muted_child_ids"

    private const val REQ_MORNING = 3101
    private const val REQ_EVENING = 3102
    private const val REQ_PAYDAY = 3103
    private const val REQ_DUE_SOON = 3104

    const val NOTIF_ID_MORNING = 4101
    const val NOTIF_ID_EVENING = 4102
    const val NOTIF_ID_PAYDAY = 4103
    const val NOTIF_ID_DUE_SOON = 4104
    const val NOTIF_ID_APPROVAL_BASE = 4200
    const val NOTIF_ID_CHILD_BASE = 4400
    const val NOTIF_ID_TEST = 4999

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val remindersChannel = NotificationChannel(
                CHANNEL_ID_REMINDERS,
                context.getString(R.string.notification_channel_reminders_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_reminders_desc)
            }
            val approvalsChannel = NotificationChannel(
                CHANNEL_ID_APPROVALS,
                context.getString(R.string.notification_channel_approvals_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_approvals_desc)
            }
            val childAlertsChannel = NotificationChannel(
                CHANNEL_ID_CHILD_ALERTS,
                context.getString(R.string.notification_channel_child_alerts_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_child_alerts_desc)
            }
            manager.createNotificationChannel(remindersChannel)
            manager.createNotificationChannel(approvalsChannel)
            manager.createNotificationChannel(childAlertsChannel)
        }
    }

    fun saveAndApplySchedule(context: Context, config: ReminderScheduleConfig) {
        val appCtx = context.applicationContext
        val cleanMuted = config.mutedReminderChildIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putInt(KEY_MORNING_HOUR, config.morningHour.coerceIn(5, 11))
            .putInt(KEY_EVENING_HOUR, config.eveningHour.coerceIn(15, 22))
            .putBoolean(KEY_PAYDAY_ENABLED, config.paydayEnabled)
            .putString(KEY_PAYOUT_SCHEDULE, config.payoutScheduleName)
            .putBoolean(KEY_APPROVAL_ALERTS, config.approvalAlertsEnabled)
            .putBoolean(KEY_DUE_SOON_ALERTS, config.dueSoonAlertsEnabled)
            .putBoolean(KEY_QUIET_ENABLED, config.quietHoursEnabled)
            .putInt(KEY_QUIET_START, config.quietStartHour.coerceIn(18, 23))
            .putInt(KEY_QUIET_END, config.quietEndHour.coerceIn(5, 10))
            .putString(KEY_MUTED_CHILDREN, cleanMuted.joinToString(","))
            .apply()

        applyStoredSchedule(appCtx)
    }

    fun readStoredSchedule(context: Context): ReminderScheduleConfig {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawMuted = prefs.getString(KEY_MUTED_CHILDREN, "").orEmpty()
        val mutedList = rawMuted.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        return ReminderScheduleConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            morningHour = prefs.getInt(KEY_MORNING_HOUR, 8).coerceIn(5, 11),
            eveningHour = prefs.getInt(KEY_EVENING_HOUR, 19).coerceIn(15, 22),
            paydayEnabled = prefs.getBoolean(KEY_PAYDAY_ENABLED, false),
            payoutScheduleName = prefs.getString(KEY_PAYOUT_SCHEDULE, PayoutSchedule.WEEKLY_FRIDAY.name)
                ?: PayoutSchedule.WEEKLY_FRIDAY.name,
            approvalAlertsEnabled = prefs.getBoolean(KEY_APPROVAL_ALERTS, true),
            dueSoonAlertsEnabled = prefs.getBoolean(KEY_DUE_SOON_ALERTS, false),
            quietHoursEnabled = prefs.getBoolean(KEY_QUIET_ENABLED, false),
            quietStartHour = prefs.getInt(KEY_QUIET_START, 21).coerceIn(18, 23),
            quietEndHour = prefs.getInt(KEY_QUIET_END, 7).coerceIn(5, 10),
            mutedReminderChildIds = mutedList
        )
    }

    fun applyStoredSchedule(context: Context) {
        val appCtx = context.applicationContext
        val config = readStoredSchedule(appCtx)
        val alarmManager = appCtx.getSystemService(AlarmManager::class.java) ?: return

        ensureNotificationChannel(appCtx)

        val morningPending = buildPendingIntent(appCtx, ACTION_MORNING_REMINDER, REQ_MORNING)
        val eveningPending = buildPendingIntent(appCtx, ACTION_EVENING_REMINDER, REQ_EVENING)
        val paydayPending = buildPendingIntent(appCtx, ACTION_PAYDAY_REMINDER, REQ_PAYDAY)
        val dueSoonPending = buildPendingIntent(appCtx, ACTION_DUE_SOON_REMINDER, REQ_DUE_SOON)

        alarmManager.cancel(morningPending)
        alarmManager.cancel(eveningPending)
        alarmManager.cancel(paydayPending)
        alarmManager.cancel(dueSoonPending)

        if (config.enabled) {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                nextDailyTriggerMillis(config.morningHour),
                AlarmManager.INTERVAL_DAY,
                morningPending
            )
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                nextDailyTriggerMillis(config.eveningHour),
                AlarmManager.INTERVAL_DAY,
                eveningPending
            )
        }

        if (config.dueSoonAlertsEnabled) {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                nextDailyTriggerMillis(hourOfDay = 16),
                AlarmManager.INTERVAL_DAY,
                dueSoonPending
            )
        }

        if (config.paydayEnabled) {
            when (PayoutSchedule.fromRaw(config.payoutScheduleName)) {
                PayoutSchedule.WEEKLY_FRIDAY -> {
                    alarmManager.setInexactRepeating(
                        AlarmManager.RTC_WAKEUP,
                        nextWeeklyTriggerMillis(Calendar.FRIDAY, hourOfDay = 17),
                        AlarmManager.INTERVAL_DAY * 7L,
                        paydayPending
                    )
                }
                PayoutSchedule.WEEKLY_SUNDAY -> {
                    alarmManager.setInexactRepeating(
                        AlarmManager.RTC_WAKEUP,
                        nextWeeklyTriggerMillis(Calendar.SUNDAY, hourOfDay = 17),
                        AlarmManager.INTERVAL_DAY * 7L,
                        paydayPending
                    )
                }
                PayoutSchedule.MONTHLY -> {
                    alarmManager.setInexactRepeating(
                        AlarmManager.RTC_WAKEUP,
                        nextMonthlyEndTriggerMillis(hourOfDay = 17),
                        AlarmManager.INTERVAL_DAY * 30L,
                        paydayPending
                    )
                }
                PayoutSchedule.FLEXIBLE -> {
                    alarmManager.setInexactRepeating(
                        AlarmManager.RTC_WAKEUP,
                        nextWeeklyTriggerMillis(Calendar.SUNDAY, hourOfDay = 17),
                        AlarmManager.INTERVAL_DAY * 7L,
                        paydayPending
                    )
                }
            }
        }
    }

    fun postReminderNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        channelId: String = CHANNEL_ID_REMINDERS,
        priority: Int = NotificationCompat.PRIORITY_DEFAULT,
        destination: String? = null,
        childId: String? = null,
        itemType: String? = null,
        itemId: String? = null,
        alertKind: String? = null
    ) {
        if (!hasNotificationPermission(context)) return
        ensureNotificationChannel(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!destination.isNullOrBlank()) {
                putExtra(com.example.widget.TidyPayWidgetDeepLink.EXTRA_DESTINATION, destination)
            }
            if (!childId.isNullOrBlank()) {
                putExtra(com.example.widget.TidyPayWidgetDeepLink.EXTRA_CHILD_ID, childId)
            }
            if (!itemType.isNullOrBlank()) {
                putExtra(com.example.widget.TidyPayWidgetDeepLink.EXTRA_ITEM_TYPE, itemType)
            }
            if (!itemId.isNullOrBlank()) {
                putExtra(com.example.widget.TidyPayWidgetDeepLink.EXTRA_ITEM_ID, itemId)
            }
            if (!alertKind.isNullOrBlank()) {
                putExtra(com.example.widget.TidyPayWidgetDeepLink.EXTRA_ALERT_KIND, alertKind)
            }
        }
        val contentPending = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    /**
     * Fires an instant high-priority parent approval alert if enabled, the child is not muted,
     * and the current hour is outside configured quiet hours.
     */
    fun postApprovalAlertIfEnabled(
        context: Context,
        childId: String,
        copy: SmartNotificationCopy,
        notificationId: Int = NOTIF_ID_APPROVAL_BASE + (copy.title.hashCode() and 0xFF),
        currentHourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
        destination: String = com.example.widget.TidyPayWidgetDeepLink.DEST_ADMIN
    ): Boolean {
        val config = readStoredSchedule(context)
        if (!config.approvalAlertsEnabled) return false
        if (SmartReminderEngine.isChildMuted(childId, config.mutedReminderChildIds)) return false
        if (SmartReminderEngine.isWithinQuietHours(
                hourOfDay = currentHourOfDay,
                enabled = config.quietHoursEnabled,
                startHour = config.quietStartHour,
                endHour = config.quietEndHour
            )
        ) {
            return false
        }
        if (!hasNotificationPermission(context)) return false
        postReminderNotification(
            context = context,
            notificationId = notificationId,
            title = copy.title,
            body = copy.body,
            channelId = CHANNEL_ID_APPROVALS,
            priority = NotificationCompat.PRIORITY_HIGH,
            destination = destination,
            childId = childId
        )
        return true
    }

    /**
     * Posts a high-priority child-directed OS alert (sent back, audit voided, proof requested,
     * Evening Sign-Off completed, or reward approved) that deep-links directly to the child
     * dashboard and relevant task.
     */
    fun postChildAlert(
        context: Context,
        childId: String,
        copy: SmartNotificationCopy,
        alertKind: String,
        itemType: String? = null,
        itemId: String? = null,
        destination: String = com.example.widget.TidyPayWidgetDeepLink.DEST_HOME,
        notificationId: Int = NOTIF_ID_CHILD_BASE + ("${childId}_${alertKind}_${itemId.orEmpty()}".hashCode() and 0xFF)
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        postReminderNotification(
            context = context,
            notificationId = notificationId,
            title = copy.title,
            body = copy.body,
            channelId = CHANNEL_ID_CHILD_ALERTS,
            priority = NotificationCompat.PRIORITY_HIGH,
            destination = destination,
            childId = childId,
            itemType = itemType,
            itemId = itemId,
            alertKind = alertKind
        )
        return true
    }

    fun postTestNotification(context: Context): Boolean {
        if (!hasNotificationPermission(context)) return false
        postReminderNotification(
            context = context,
            notificationId = NOTIF_ID_TEST,
            title = context.getString(R.string.reminder_test_title),
            body = context.getString(R.string.reminder_test_body),
            channelId = CHANNEL_ID_APPROVALS,
            priority = NotificationCompat.PRIORITY_HIGH
        )
        return true
    }

    private fun buildPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, TidyPayReminderReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun nextDailyTriggerMillis(hourOfDay: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return target.timeInMillis
    }

    private fun nextWeeklyTriggerMillis(dayOfWeek: Int, hourOfDay: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, dayOfWeek)
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.WEEK_OF_YEAR, 1)
            }
        }
        return target.timeInMillis
    }

    private fun nextMonthlyEndTriggerMillis(hourOfDay: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.MONTH, 1)
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            }
        }
        return target.timeInMillis
    }
}
