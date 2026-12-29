package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyRolloverPlan(
    val needsDailyReset: Boolean,
    val needsWeeklyReset: Boolean,
    val standardsToResetIds: List<String>,
    val recurringChoresToReopenIds: List<String>,
    val childUpdates: Map<String, ChildRolloverUpdate>
)

data class ChildRolloverUpdate(
    val excusedToday: Boolean,
    val currentStreakDays: Long,
    val weeklyEarnedPence: Long,
    val weekCompletedDays: List<String>,
    val sickFreezeUntilIsoDate: String = "",
    val excusedDateKeys: List<String> = emptyList(),
    val auditBlockedDateKey: String = "",
    val auditBlockedReason: String = "",
    val auditBlockedItemId: String = ""
)

/**
 * Pure deterministic calculator for automatic midnight daily rollovers and Monday weekly rollovers.
 */
object RolloverCalculator {

    fun formatIsoDateKey(epochMs: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(Date(epochMs))
    }

    fun formatYesterdayIsoDateKey(epochMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return formatIsoDateKey(cal.timeInMillis)
    }

    fun formatIsoWeekKey(epochMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(Locale.UK).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = epochMs
        }
        val weekYear = cal.weekYear
        val weekOfYear = cal.get(Calendar.WEEK_OF_YEAR)
        return "$weekYear-W${weekOfYear.toString().padStart(2, '0')}"
    }

    fun appendCompletedDateKey(existing: List<String>, todayDateKey: String): List<String> {
        return (existing + todayDateKey).distinct().sorted().takeLast(62)
    }

    fun computeRolloverPlan(
        settings: FamilySettings,
        children: List<ChildProfile>,
        standards: List<DailyStandard>,
        chores: List<ChoreJob>,
        todayDateKey: String,
        yesterdayDateKey: String,
        currentWeekKey: String,
        forceDailyReset: Boolean = false
    ): DailyRolloverPlan {
        val staleStandardIds = standards
            .filter { it.id.isNotBlank() && it.hasStaleProgressForDate(todayDateKey) }
            .map { it.id }

        val staleAuditBlockUpdates = buildMap {
            children.forEach { child ->
                if (child.id.isBlank()) return@forEach
                if (child.auditBlockedDateKey.isNotBlank() && child.auditBlockedDateKey != todayDateKey) {
                    put(
                        child.id,
                        ChildRolloverUpdate(
                            excusedToday = child.excusedToday,
                            currentStreakDays = child.currentStreakDays,
                            weeklyEarnedPence = child.weeklyEarnedPence,
                            weekCompletedDays = child.weekCompletedDays,
                            sickFreezeUntilIsoDate = child.sickFreezeUntilIsoDate,
                            excusedDateKeys = child.excusedDateKeys,
                            auditBlockedDateKey = "",
                            auditBlockedReason = "",
                            auditBlockedItemId = ""
                        )
                    )
                }
            }
        }

        val isFirstTrackingInit = settings.lastDailyResetDate.isBlank() && settings.lastWeeklyResetKey.isBlank()
        if (isFirstTrackingInit && !forceDailyReset) {
            return DailyRolloverPlan(
                needsDailyReset = false,
                needsWeeklyReset = false,
                standardsToResetIds = staleStandardIds,
                recurringChoresToReopenIds = emptyList(),
                childUpdates = staleAuditBlockUpdates
            )
        }

        val needsDaily = forceDailyReset ||
            (settings.lastDailyResetDate.isNotBlank() && settings.lastDailyResetDate != todayDateKey)
        val needsWeekly = settings.lastWeeklyResetKey.isNotBlank() && settings.lastWeeklyResetKey != currentWeekKey

        if (!needsDaily && !needsWeekly) {
            return DailyRolloverPlan(
                needsDailyReset = false,
                needsWeeklyReset = false,
                standardsToResetIds = staleStandardIds,
                recurringChoresToReopenIds = emptyList(),
                childUpdates = staleAuditBlockUpdates
            )
        }

        val standardsToReset = if (needsDaily) {
            standards.filter {
                it.completedToday ||
                    it.inProgressToday ||
                    it.verifiedByParent ||
                    it.flaggedNote.isNotBlank() ||
                    it.auditStatusEnum != AuditStatus.NONE ||
                    it.auditNote.isNotBlank() ||
                    it.auditDateKey.isNotBlank() ||
                    it.hasStaleProgressForDate(todayDateKey)
            }
                .map { it.id }
                .filter { it.isNotBlank() }
        } else {
            staleStandardIds
        }

        val choresToReopen = chores.filter { chore ->
            chore.id.isNotBlank() &&
                chore.statusEnum == ChoreStatus.APPROVED &&
                (
                    (needsDaily && chore.scheduleTypeEnum == ChoreScheduleType.DAILY) ||
                        (needsWeekly && chore.scheduleTypeEnum == ChoreScheduleType.WEEKLY)
                )
        }.map { it.id }

        val childUpdates = mutableMapOf<String, ChildRolloverUpdate>()
        children.forEach { child ->
            if (child.id.isBlank()) return@forEach

            var nextStreak = child.currentStreakDays
            if (needsDaily && !forceDailyReset) {
                val childStandards = standards.filter { it.childId == child.id }
                val finishedLastCycle = child.excusedToday ||
                    child.isSickFrozenOn(yesterdayDateKey) ||
                    child.completedDateKeys.contains(yesterdayDateKey) ||
                    child.completedDateKeys.contains(todayDateKey) ||
                    (childStandards.isNotEmpty() && childStandards.all { it.completedToday })
                if (!finishedLastCycle && nextStreak > 0L) {
                    nextStreak = 0L
                }
            }

            val freezeActiveToday = child.sickFreezeUntilIsoDate.isNotBlank() &&
                todayDateKey <= child.sickFreezeUntilIsoDate
            val nextExcused = if (needsDaily) freezeActiveToday else child.excusedToday
            val nextSickFreezeUntil = if (needsDaily && !freezeActiveToday) "" else child.sickFreezeUntilIsoDate
            val nextExcusedDateKeys = if (needsDaily && freezeActiveToday) {
                appendCompletedDateKey(child.excusedDateKeys, todayDateKey)
            } else {
                child.excusedDateKeys
            }
            val nextWeeklyEarned = if (needsWeekly) 0L else child.weeklyEarnedPence
            val nextWeekDays = if (needsWeekly) emptyList() else child.weekCompletedDays
            val clearAuditBlock = needsDaily ||
                (child.auditBlockedDateKey.isNotBlank() && child.auditBlockedDateKey != todayDateKey)
            val nextAuditBlockedDateKey = if (clearAuditBlock) "" else child.auditBlockedDateKey
            val nextAuditBlockedReason = if (clearAuditBlock) "" else child.auditBlockedReason
            val nextAuditBlockedItemId = if (clearAuditBlock) "" else child.auditBlockedItemId

            val changed = nextExcused != child.excusedToday ||
                nextStreak != child.currentStreakDays ||
                nextWeeklyEarned != child.weeklyEarnedPence ||
                nextWeekDays != child.weekCompletedDays ||
                nextSickFreezeUntil != child.sickFreezeUntilIsoDate ||
                nextExcusedDateKeys != child.excusedDateKeys ||
                nextAuditBlockedDateKey != child.auditBlockedDateKey ||
                nextAuditBlockedReason != child.auditBlockedReason ||
                nextAuditBlockedItemId != child.auditBlockedItemId

            if (changed) {
                childUpdates[child.id] = ChildRolloverUpdate(
                    excusedToday = nextExcused,
                    currentStreakDays = nextStreak,
                    weeklyEarnedPence = nextWeeklyEarned,
                    weekCompletedDays = nextWeekDays,
                    sickFreezeUntilIsoDate = nextSickFreezeUntil,
                    excusedDateKeys = nextExcusedDateKeys,
                    auditBlockedDateKey = nextAuditBlockedDateKey,
                    auditBlockedReason = nextAuditBlockedReason,
                    auditBlockedItemId = nextAuditBlockedItemId
                )
            }
        }

        return DailyRolloverPlan(
            needsDailyReset = needsDaily,
            needsWeeklyReset = needsWeekly,
            standardsToResetIds = standardsToReset,
            recurringChoresToReopenIds = choresToReopen,
            childUpdates = childUpdates
        )
    }
}
