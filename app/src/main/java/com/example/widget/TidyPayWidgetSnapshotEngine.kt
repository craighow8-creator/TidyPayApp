package com.example.widget

import android.content.Context
import com.example.data.ChoreStatus
import com.example.data.ScreenTimeBankEngine
import com.example.data.formatCurrencyPence
import com.example.ui.TidyPayDashboardData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TidyPayWidgetDeepLink {
    const val EXTRA_DESTINATION = "com.example.tidypay.widget.EXTRA_DESTINATION"
    const val EXTRA_CHILD_ID = "com.example.tidypay.widget.EXTRA_CHILD_ID"
    const val EXTRA_ITEM_TYPE = "com.example.tidypay.EXTRA_ITEM_TYPE"
    const val EXTRA_ITEM_ID = "com.example.tidypay.EXTRA_ITEM_ID"
    const val EXTRA_ALERT_KIND = "com.example.tidypay.EXTRA_ALERT_KIND"

    const val DEST_HOME = "home"
    const val DEST_TASKS = "tasks"
    const val DEST_SAVINGS = "savings"
    const val DEST_ADMIN = "admin"
    const val DEST_STANDARDS = "standards"

    const val ALERT_AUDIT_FAILED = "audit_failed"
    const val ALERT_SENT_BACK = "sent_back"
    const val ALERT_PROOF_REQUESTED = "proof_requested"
    const val ALERT_SIGN_OFF = "sign_off"
    const val ALERT_REWARD_APPROVED = "reward_approved"
}

data class TidyPayWidgetSnapshot(
    val hasChildren: Boolean = false,
    val familyName: String = "TidyPay Family",
    val currencySymbol: String = "£",
    val childId: String = "",
    val childName: String = "Add a child",
    val childInitial: String = "T",
    val habitsDone: Int = 0,
    val habitsTotal: Int = 0,
    val habitsProgressPercent: Int = 0,
    val streakDays: Long = 0L,
    val spendableBalanceLabel: String = "£0.00",
    val savingsVaultLabel: String = "£0.00",
    val nextChoreTitle: String = "All chores clear!",
    val nextChoreRewardLabel: String = "",
    val hasNextChore: Boolean = false,
    val pendingApprovalsCount: Int = 0,
    val householdHabitsDone: Int = 0,
    val householdHabitsTotal: Int = 0,
    val householdWeeklyEarnedLabel: String = "£0.00",
    val householdScreenTimeLabel: String = "0m",
    val childrenCount: Int = 0,
    val updatedAtLabel: String = ""
)

object TidyPayWidgetSnapshotEngine {

    fun buildSnapshot(
        data: TidyPayDashboardData,
        preferredChildId: String? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ): TidyPayWidgetSnapshot {
        val currency = data.settings.currencySymbol.ifBlank { "£" }
        val familyName = data.settings.familyName.ifBlank { "TidyPay Family" }
        val updatedLabel = SimpleDateFormat("HH:mm", Locale.UK).format(Date(nowEpochMs))
        val includeSchoolOnly = !data.dayCalendarContext.hideSchoolOnlyHabits

        val targetChild = preferredChildId
            ?.takeIf { it.isNotBlank() }
            ?.let { id -> data.children.firstOrNull { it.id == id } }
            ?: data.activeChild
            ?: data.children.firstOrNull()

        val allActiveStandards = data.standards.filter { std ->
            includeSchoolOnly || !std.schoolOnly
        }
        val householdDone = allActiveStandards.count { it.completedToday }
        val householdTotal = allActiveStandards.size
        val householdWeeklyPence = data.children.sumOf { it.weeklyEarnedPence }
        val householdScreenMins = data.children.sumOf { it.screenTimeBankMinutes }

        if (targetChild == null) {
            return TidyPayWidgetSnapshot(
                hasChildren = false,
                familyName = familyName,
                currencySymbol = currency,
                pendingApprovalsCount = data.pendingNotificationCount,
                householdHabitsDone = householdDone,
                householdHabitsTotal = householdTotal,
                householdWeeklyEarnedLabel = formatCurrencyPence(householdWeeklyPence, currency),
                householdScreenTimeLabel = ScreenTimeBankEngine.formatMinutesLabel(householdScreenMins),
                childrenCount = 0,
                updatedAtLabel = updatedLabel
            )
        }

        val childStandards = allActiveStandards.filter { it.childId == targetChild.id }
        val childDone = childStandards.count { it.completedToday }
        val childTotal = childStandards.size
        val pct = if (childTotal == 0) 0 else ((childDone * 100f) / childTotal).toInt().coerceIn(0, 100)

        val candidateChores = data.chores.filter { chore ->
            val status = chore.statusEnum
            val actionable = status == ChoreStatus.IN_PROGRESS ||
                status == ChoreStatus.CLAIMED ||
                status == ChoreStatus.AVAILABLE
            val forChild = chore.claimedByChildId == targetChild.id ||
                chore.assignedChildId == targetChild.id ||
                chore.assignedChildId.isBlank()
            actionable && forChild
        }.sortedWith(
            compareBy<com.example.data.ChoreJob>(
                {
                    when (it.statusEnum) {
                        ChoreStatus.IN_PROGRESS -> 0
                        ChoreStatus.CLAIMED -> 1
                        else -> 2
                    }
                },
                { it.assignedChildId != targetChild.id },
                { it.title }
            )
        )

        val nextChore = candidateChores.firstOrNull()
        val nextTitle = nextChore?.title ?: "All chores clear!"
        val nextReward = nextChore?.let { formatCurrencyPence(it.rewardPence, currency) } ?: ""

        return TidyPayWidgetSnapshot(
            hasChildren = true,
            familyName = familyName,
            currencySymbol = currency,
            childId = targetChild.id,
            childName = targetChild.name,
            childInitial = targetChild.displayInitial,
            habitsDone = childDone,
            habitsTotal = childTotal,
            habitsProgressPercent = pct,
            streakDays = targetChild.currentStreakDays,
            spendableBalanceLabel = formatCurrencyPence(targetChild.balancePence, currency),
            savingsVaultLabel = formatCurrencyPence(targetChild.savedGoalPence, currency),
            nextChoreTitle = nextTitle,
            nextChoreRewardLabel = nextReward,
            hasNextChore = nextChore != null,
            pendingApprovalsCount = data.pendingNotificationCount,
            householdHabitsDone = householdDone,
            householdHabitsTotal = householdTotal,
            householdWeeklyEarnedLabel = formatCurrencyPence(householdWeeklyPence, currency),
            householdScreenTimeLabel = ScreenTimeBankEngine.formatMinutesLabel(householdScreenMins),
            childrenCount = data.children.size,
            updatedAtLabel = updatedLabel
        )
    }
}

object TidyPayWidgetStore {
    private const val PREFS_NAME = "tidypay_home_widgets"
    private const val KEY_PREFERRED_CHILD_ID = "preferred_child_id"
    private const val KEY_HAS_CHILDREN = "has_children"
    private const val KEY_FAMILY_NAME = "family_name"
    private const val KEY_CURRENCY = "currency"
    private const val KEY_CHILD_ID = "child_id"
    private const val KEY_CHILD_NAME = "child_name"
    private const val KEY_CHILD_INITIAL = "child_initial"
    private const val KEY_HABITS_DONE = "habits_done"
    private const val KEY_HABITS_TOTAL = "habits_total"
    private const val KEY_HABITS_PCT = "habits_pct"
    private const val KEY_STREAK_DAYS = "streak_days"
    private const val KEY_SPENDABLE = "spendable"
    private const val KEY_VAULT = "vault"
    private const val KEY_NEXT_CHORE_TITLE = "next_chore_title"
    private const val KEY_NEXT_CHORE_REWARD = "next_chore_reward"
    private const val KEY_HAS_NEXT_CHORE = "has_next_chore"
    private const val KEY_PENDING_COUNT = "pending_count"
    private const val KEY_HOUSEHOLD_DONE = "household_done"
    private const val KEY_HOUSEHOLD_TOTAL = "household_total"
    private const val KEY_HOUSEHOLD_WEEKLY = "household_weekly"
    private const val KEY_HOUSEHOLD_SCREEN = "household_screen"
    private const val KEY_CHILDREN_COUNT = "children_count"
    private const val KEY_UPDATED_AT = "updated_at"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getPreferredChildId(context: Context): String? =
        prefs(context).getString(KEY_PREFERRED_CHILD_ID, null)?.takeIf { it.isNotBlank() }

    fun setPreferredChildId(context: Context, childId: String?) {
        prefs(context).edit()
            .putString(KEY_PREFERRED_CHILD_ID, childId?.trim().orEmpty())
            .apply()
    }

    fun saveSnapshot(context: Context, snapshot: TidyPayWidgetSnapshot) {
        prefs(context).edit()
            .putBoolean(KEY_HAS_CHILDREN, snapshot.hasChildren)
            .putString(KEY_FAMILY_NAME, snapshot.familyName)
            .putString(KEY_CURRENCY, snapshot.currencySymbol)
            .putString(KEY_CHILD_ID, snapshot.childId)
            .putString(KEY_CHILD_NAME, snapshot.childName)
            .putString(KEY_CHILD_INITIAL, snapshot.childInitial)
            .putInt(KEY_HABITS_DONE, snapshot.habitsDone)
            .putInt(KEY_HABITS_TOTAL, snapshot.habitsTotal)
            .putInt(KEY_HABITS_PCT, snapshot.habitsProgressPercent)
            .putLong(KEY_STREAK_DAYS, snapshot.streakDays)
            .putString(KEY_SPENDABLE, snapshot.spendableBalanceLabel)
            .putString(KEY_VAULT, snapshot.savingsVaultLabel)
            .putString(KEY_NEXT_CHORE_TITLE, snapshot.nextChoreTitle)
            .putString(KEY_NEXT_CHORE_REWARD, snapshot.nextChoreRewardLabel)
            .putBoolean(KEY_HAS_NEXT_CHORE, snapshot.hasNextChore)
            .putInt(KEY_PENDING_COUNT, snapshot.pendingApprovalsCount)
            .putInt(KEY_HOUSEHOLD_DONE, snapshot.householdHabitsDone)
            .putInt(KEY_HOUSEHOLD_TOTAL, snapshot.householdHabitsTotal)
            .putString(KEY_HOUSEHOLD_WEEKLY, snapshot.householdWeeklyEarnedLabel)
            .putString(KEY_HOUSEHOLD_SCREEN, snapshot.householdScreenTimeLabel)
            .putInt(KEY_CHILDREN_COUNT, snapshot.childrenCount)
            .putString(KEY_UPDATED_AT, snapshot.updatedAtLabel)
            .apply()
    }

    fun clearSnapshot(context: Context) {
        prefs(context).edit().clear().apply()
    }

    fun loadSnapshot(context: Context): TidyPayWidgetSnapshot {
        val p = prefs(context)
        val currency = p.getString(KEY_CURRENCY, "£") ?: "£"
        val zeroLabel = "${currency}0.00"
        return TidyPayWidgetSnapshot(
            hasChildren = p.getBoolean(KEY_HAS_CHILDREN, false),
            familyName = p.getString(KEY_FAMILY_NAME, "TidyPay Family") ?: "TidyPay Family",
            currencySymbol = currency,
            childId = p.getString(KEY_CHILD_ID, "") ?: "",
            childName = p.getString(KEY_CHILD_NAME, "Open TidyPay") ?: "Open TidyPay",
            childInitial = p.getString(KEY_CHILD_INITIAL, "T") ?: "T",
            habitsDone = p.getInt(KEY_HABITS_DONE, 0),
            habitsTotal = p.getInt(KEY_HABITS_TOTAL, 0),
            habitsProgressPercent = p.getInt(KEY_HABITS_PCT, 0),
            streakDays = p.getLong(KEY_STREAK_DAYS, 0L),
            spendableBalanceLabel = p.getString(KEY_SPENDABLE, zeroLabel) ?: zeroLabel,
            savingsVaultLabel = p.getString(KEY_VAULT, zeroLabel) ?: zeroLabel,
            nextChoreTitle = p.getString(KEY_NEXT_CHORE_TITLE, "Tap to view chores") ?: "Tap to view chores",
            nextChoreRewardLabel = p.getString(KEY_NEXT_CHORE_REWARD, "") ?: "",
            hasNextChore = p.getBoolean(KEY_HAS_NEXT_CHORE, false),
            pendingApprovalsCount = p.getInt(KEY_PENDING_COUNT, 0),
            householdHabitsDone = p.getInt(KEY_HOUSEHOLD_DONE, 0),
            householdHabitsTotal = p.getInt(KEY_HOUSEHOLD_TOTAL, 0),
            householdWeeklyEarnedLabel = p.getString(KEY_HOUSEHOLD_WEEKLY, zeroLabel) ?: zeroLabel,
            householdScreenTimeLabel = p.getString(KEY_HOUSEHOLD_SCREEN, "0m") ?: "0m",
            childrenCount = p.getInt(KEY_CHILDREN_COUNT, 0),
            updatedAtLabel = p.getString(KEY_UPDATED_AT, "") ?: ""
        )
    }
}
