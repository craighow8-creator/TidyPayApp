package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.ui.TidyPayDashboardData

object TidyPayWidgetUpdater {

    fun syncAndNotify(context: Context, data: TidyPayDashboardData) {
        val preferredChildId = TidyPayWidgetStore.getPreferredChildId(context)
        val snapshot = TidyPayWidgetSnapshotEngine.buildSnapshot(
            data = data,
            preferredChildId = preferredChildId
        )
        TidyPayWidgetStore.saveSnapshot(context, snapshot)
        notifyAllWidgets(context, snapshot)
    }

    fun clearAndNotify(context: Context) {
        TidyPayWidgetStore.clearSnapshot(context)
        notifyAllWidgets(context, TidyPayWidgetSnapshot())
    }

    fun notifyAllWidgets(
        context: Context,
        snapshot: TidyPayWidgetSnapshot = TidyPayWidgetStore.loadSnapshot(context)
    ) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return

        val kidIds = manager.getAppWidgetIds(ComponentName(appContext, TidyPayKidWidgetProvider::class.java))
        if (kidIds.isNotEmpty()) {
            val views = buildKidRemoteViews(appContext, snapshot)
            kidIds.forEach { widgetId -> manager.updateAppWidget(widgetId, views) }
        }

        val parentIds = manager.getAppWidgetIds(ComponentName(appContext, TidyPayParentWidgetProvider::class.java))
        if (parentIds.isNotEmpty()) {
            val views = buildParentRemoteViews(appContext, snapshot)
            parentIds.forEach { widgetId -> manager.updateAppWidget(widgetId, views) }
        }
    }

    fun requestPinKidWidget(context: Context): Boolean =
        requestPinWidget(context, TidyPayKidWidgetProvider::class.java)

    fun requestPinParentWidget(context: Context): Boolean =
        requestPinWidget(context, TidyPayParentWidgetProvider::class.java)

    private fun requestPinWidget(context: Context, providerClass: Class<out AppWidgetProvider>): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context) ?: return false
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, providerClass)
        return runCatching {
            manager.requestPinAppWidget(provider, null, null)
        }.getOrDefault(false)
    }

    fun buildKidRemoteViews(context: Context, snapshot: TidyPayWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_tidypay_kid)
        views.setTextViewText(R.id.widget_kid_name, snapshot.childName)
        views.setTextViewText(R.id.widget_kid_family, snapshot.familyName)

        val streakText = if (snapshot.streakDays > 0L) {
            "${snapshot.streakDays}d streak"
        } else {
            "Start streak"
        }
        views.setTextViewText(R.id.widget_kid_streak, streakText)

        val habitsText = if (snapshot.habitsTotal > 0) {
            "${snapshot.habitsDone} / ${snapshot.habitsTotal} done"
        } else {
            "No ${com.example.TidyTerms.TERM_DAILY_STANDARDS_LOWER} today"
        }
        views.setTextViewText(R.id.widget_kid_habits_count, habitsText)
        views.setProgressBar(R.id.widget_kid_habits_progress, 100, snapshot.habitsProgressPercent, false)

        views.setTextViewText(R.id.widget_kid_spendable, snapshot.spendableBalanceLabel)
        views.setTextViewText(R.id.widget_kid_vault, snapshot.savingsVaultLabel)

        val nextLabel = if (snapshot.hasNextChore) {
            "Next: ${snapshot.nextChoreTitle}"
        } else {
            snapshot.nextChoreTitle
        }
        views.setTextViewText(R.id.widget_kid_next_chore, nextLabel)
        views.setTextViewText(R.id.widget_kid_next_reward, snapshot.nextChoreRewardLabel)

        val homeIntent = buildLaunchPendingIntent(
            context = context,
            requestCode = 7101,
            destination = TidyPayWidgetDeepLink.DEST_HOME,
            childId = snapshot.childId
        )
        val savingsIntent = buildLaunchPendingIntent(
            context = context,
            requestCode = 7102,
            destination = TidyPayWidgetDeepLink.DEST_SAVINGS,
            childId = snapshot.childId
        )
        val tasksIntent = buildLaunchPendingIntent(
            context = context,
            requestCode = 7103,
            destination = TidyPayWidgetDeepLink.DEST_TASKS,
            childId = snapshot.childId
        )

        views.setOnClickPendingIntent(R.id.widget_kid_root, homeIntent)
        views.setOnClickPendingIntent(R.id.widget_kid_header, homeIntent)
        views.setOnClickPendingIntent(R.id.widget_kid_habits_row, homeIntent)
        views.setOnClickPendingIntent(R.id.widget_kid_balances_row, savingsIntent)
        views.setOnClickPendingIntent(R.id.widget_kid_next_chore_row, tasksIntent)
        return views
    }

    fun buildParentRemoteViews(context: Context, snapshot: TidyPayWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_tidypay_parent)
        views.setTextViewText(R.id.widget_parent_family, snapshot.familyName)
        views.setTextViewText(
            R.id.widget_parent_subtitle,
            if (snapshot.childrenCount > 0) {
                "${snapshot.childrenCount} ${if (snapshot.childrenCount == 1) "child" else "kids"} · Parent Glance"
            } else {
                "Admin HQ · Tap to set up"
            }
        )

        if (snapshot.pendingApprovalsCount > 0) {
            views.setTextViewText(
                R.id.widget_parent_pending_badge,
                "${snapshot.pendingApprovalsCount} Pending"
            )
            views.setInt(R.id.widget_parent_pending_badge, "setBackgroundResource", R.drawable.bg_widget_pill_amber)
            views.setTextColor(R.id.widget_parent_pending_badge, Color.rgb(146, 64, 14))
            views.setTextViewText(R.id.widget_parent_footer_cta, "Tap to review approvals in Admin HQ →")
        } else {
            views.setTextViewText(R.id.widget_parent_pending_badge, "All Caught Up")
            views.setInt(R.id.widget_parent_pending_badge, "setBackgroundResource", R.drawable.bg_widget_pill_emerald)
            views.setTextColor(R.id.widget_parent_pending_badge, Color.rgb(15, 81, 50))
            views.setTextViewText(R.id.widget_parent_footer_cta, "Tap to open Admin HQ →")
        }

        views.setTextViewText(
            R.id.widget_parent_habits,
            "${snapshot.householdHabitsDone} / ${snapshot.householdHabitsTotal}"
        )
        views.setTextViewText(R.id.widget_parent_weekly, snapshot.householdWeeklyEarnedLabel)
        views.setTextViewText(R.id.widget_parent_screentime, snapshot.householdScreenTimeLabel)
        views.setTextViewText(
            R.id.widget_parent_updated,
            if (snapshot.updatedAtLabel.isNotBlank()) "Updated ${snapshot.updatedAtLabel}" else ""
        )

        val adminIntent = buildLaunchPendingIntent(
            context = context,
            requestCode = 7201,
            destination = TidyPayWidgetDeepLink.DEST_ADMIN,
            childId = null
        )
        views.setOnClickPendingIntent(R.id.widget_parent_root, adminIntent)
        views.setOnClickPendingIntent(R.id.widget_parent_header, adminIntent)
        views.setOnClickPendingIntent(R.id.widget_parent_footer, adminIntent)
        return views
    }

    private fun buildLaunchPendingIntent(
        context: Context,
        requestCode: Int,
        destination: String,
        childId: String?
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.example.tidypay.widget.LAUNCH_$destination"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(TidyPayWidgetDeepLink.EXTRA_DESTINATION, destination)
            if (!childId.isNullOrBlank()) {
                putExtra(TidyPayWidgetDeepLink.EXTRA_CHILD_ID, childId)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class TidyPayKidWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snapshot = TidyPayWidgetStore.loadSnapshot(context)
        val views = TidyPayWidgetUpdater.buildKidRemoteViews(context, snapshot)
        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}

class TidyPayParentWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val snapshot = TidyPayWidgetStore.loadSnapshot(context)
        val views = TidyPayWidgetUpdater.buildParentRemoteViews(context, snapshot)
        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }
}
