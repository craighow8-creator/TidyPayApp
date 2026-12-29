package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * 7-bit Monday-first weekday bitmask used for Custom Weekday Schedules
 * across Daily Standards and Extra Chores.
 * Bit 0 = Mon (1), Bit 1 = Tue (2), Bit 2 = Wed (4), Bit 3 = Thu (8),
 * Bit 4 = Fri (16), Bit 5 = Sat (32), Bit 6 = Sun (64).
 */
object WeekdayScheduleMask {
    const val MON = 1 shl 0
    const val TUE = 1 shl 1
    const val WED = 1 shl 2
    const val THU = 1 shl 3
    const val FRI = 1 shl 4
    const val SAT = 1 shl 5
    const val SUN = 1 shl 6

    const val ALL_DAYS = MON or TUE or WED or THU or FRI or SAT or SUN // 127
    const val WEEKDAYS = MON or TUE or WED or THU or FRI // 31
    const val WEEKENDS = SAT or SUN // 96
    const val MON_WED_FRI = MON or WED or FRI // 21

    val DAY_SHORT_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val DAY_SINGLE_LABELS = listOf("M", "T", "W", "T", "F", "S", "S")
    val DAY_BITS = listOf(MON, TUE, WED, THU, FRI, SAT, SUN)

    fun normalize(mask: Int): Int {
        val masked = mask and ALL_DAYS
        return if (masked == 0) ALL_DAYS else masked
    }

    fun isEveryDay(mask: Int): Boolean = normalize(mask) == ALL_DAYS

    fun isDaySelected(mask: Int, dayIndexMon0ToSun6: Int): Boolean {
        if (dayIndexMon0ToSun6 !in 0..6) return true
        return (normalize(mask) and DAY_BITS[dayIndexMon0ToSun6]) != 0
    }

    fun toggleDay(mask: Int, dayIndexMon0ToSun6: Int): Int {
        if (dayIndexMon0ToSun6 !in 0..6) return normalize(mask)
        val current = normalize(mask)
        val bit = DAY_BITS[dayIndexMon0ToSun6]
        val toggled = current xor bit
        // Never allow an empty 0-day schedule
        return if (toggled == 0) current else toggled
    }

    fun dayIndexFromCode(dayCode: String): Int {
        val idx = WEEK_DAY_CODES.indexOf(dayCode)
        return if (idx in 0..6) idx else 0
    }

    fun dayIndexFromCalendar(calendarDayOfWeek: Int): Int = when (calendarDayOfWeek) {
        Calendar.MONDAY -> 0
        Calendar.TUESDAY -> 1
        Calendar.WEDNESDAY -> 2
        Calendar.THURSDAY -> 3
        Calendar.FRIDAY -> 4
        Calendar.SATURDAY -> 5
        Calendar.SUNDAY -> 6
        else -> 0
    }

    fun isActiveOnDayCode(mask: Int, todayDayCode: String): Boolean {
        val idx = WEEK_DAY_CODES.indexOf(todayDayCode)
        if (idx !in 0..6) return true
        return isDaySelected(mask, idx)
    }

    fun isActiveOnCalendarDay(mask: Int, calendarDayOfWeek: Int): Boolean {
        return isDaySelected(mask, dayIndexFromCalendar(calendarDayOfWeek))
    }

    fun formatSummary(mask: Int): String {
        val norm = normalize(mask)
        return when (norm) {
            ALL_DAYS -> "Every day"
            WEEKDAYS -> "Weekdays"
            WEEKENDS -> "Weekends"
            MON_WED_FRI -> "Mon, Wed, Fri"
            else -> DAY_BITS.mapIndexedNotNull { idx, bit ->
                if ((norm and bit) != 0) DAY_SHORT_LABELS[idx] else null
            }.joinToString(", ")
        }
    }
}

/**
 * Optional budgeting category attached to IRL card spend transactions.
 * Historical untagged entries default gracefully to OTHER.
 */
enum class SpendCategory(val displayName: String) {
    SNACKS("Snacks"),
    GAMING("Gaming"),
    BOOKS("Books"),
    OUTINGS("Outings"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): SpendCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OTHER
    }
}

data class CategorySpendSummary(
    val category: SpendCategory,
    val totalPence: Long,
    val count: Int,
    val shareFraction: Float
)

data class SpendBreakdownReport(
    val totalSpendPence: Long,
    val totalTransactions: Int,
    val rows: List<CategorySpendSummary>
)

/**
 * Pure budgeting aggregation engine ensuring 100% reconciliation
 * between categorized spend rows and raw IRL card-spend ledger entries.
 */
object SpendBreakdownEngine {
    fun compute(
        transactions: List<WalletTransaction>,
        childId: String? = null,
        sinceEpochMs: Long = 0L
    ): SpendBreakdownReport {
        val eligible = transactions.filter { tx ->
            tx.typeEnum == TransactionType.IRL_CARD_SPEND &&
                tx.statusEnum != TransactionStatus.REFUNDED &&
                (childId == null || tx.childId == childId) &&
                (sinceEpochMs <= 0L || tx.createdAtEpochMs >= sinceEpochMs)
        }
        if (eligible.isEmpty()) {
            return SpendBreakdownReport(
                totalSpendPence = 0L,
                totalTransactions = 0,
                rows = emptyList()
            )
        }

        val totals = LinkedHashMap<SpendCategory, Long>()
        val counts = LinkedHashMap<SpendCategory, Int>()
        var grandTotal = 0L

        eligible.forEach { tx ->
            val cat = tx.spendCategoryEnum
            val debit = abs(tx.amountPence)
            grandTotal += debit
            totals[cat] = (totals[cat] ?: 0L) + debit
            counts[cat] = (counts[cat] ?: 0) + 1
        }

        val rows = totals.entries
            .map { (cat, sum) ->
                val share = if (grandTotal > 0L) (sum.toFloat() / grandTotal.toFloat()).coerceIn(0f, 1f) else 0f
                CategorySpendSummary(
                    category = cat,
                    totalPence = sum,
                    count = counts[cat] ?: 0,
                    shareFraction = share
                )
            }
            .sortedWith(
                compareByDescending<CategorySpendSummary> { it.totalPence }
                    .thenBy { it.category == SpendCategory.OTHER }
                    .thenBy { it.category.ordinal }
            )

        return SpendBreakdownReport(
            totalSpendPence = grandTotal,
            totalTransactions = eligible.size,
            rows = rows
        )
    }
}

/**
 * Child-submitted reward idea awaiting parent approval in Admin HQ Inbox.
 * Stored separately from active rewards so children can never bypass parent pricing.
 */
enum class PerkProposalStatus(val label: String) {
    PENDING("Pending Review"),
    APPROVED("Added to Shop"),
    DISMISSED("Dismissed");

    companion object {
        fun fromRaw(raw: String?): PerkProposalStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

data class PerkProposal(
    val id: String = "",
    val childId: String = "",
    val childName: String = "",
    val title: String = "",
    val category: String = RewardCategory.TREATS.name,
    val suggestedCostPence: Long = 200L,
    val note: String = "",
    val status: String = PerkProposalStatus.PENDING.name,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val categoryEnum: RewardCategory get() = RewardCategory.fromRaw(category)
    val statusEnum: PerkProposalStatus get() = PerkProposalStatus.fromRaw(status)
}

/**
 * Strict, pure policy gate for Google Play In-App Review.
 * Runs exclusively in Admin HQ (18+ Parents-Only context) with zero nagging.
 */
object InAppReviewPolicy {
    const val MIN_COMPLETED_PAYDAYS = 3
    const val COOLDOWN_DAYS = 90L
    const val COOLDOWN_MS = COOLDOWN_DAYS * 24L * 60L * 60L * 1000L

    fun isEligible(
        completedPaydaysCount: Int,
        sessionHadDisputeOrUndo: Boolean,
        lastReviewPromptEpochMs: Long,
        isAdminHqContext: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!isAdminHqContext) return false
        if (sessionHadDisputeOrUndo) return false
        if (completedPaydaysCount < MIN_COMPLETED_PAYDAYS) return false
        if (lastReviewPromptEpochMs > 0L && (nowMs - lastReviewPromptEpochMs) < COOLDOWN_MS) return false
        return true
    }
}

/**
 * Reversible batch metadata persisted after an opt-in Auto-Payday run,
 * enabling atomic 1-tap Undo directly inside Admin HQ Inbox.
 */
data class AutoPaydayChildDelta(
    val childId: String,
    val childName: String,
    val grossCreditedPence: Long,
    val spendDeltaPence: Long,
    val saveDeltaPence: Long,
    val giveDeltaPence: Long,
    val iouRepaidPence: Long,
    val transactionIds: List<String>
)

data class AutoPaydaySkippedChild(
    val childId: String,
    val childName: String,
    val reason: String
)

data class AutoPaydayBatchRecord(
    val periodKey: String,
    val executedAtEpochMs: Long,
    val totalCreditedPence: Long,
    val paidChildren: List<AutoPaydayChildDelta>,
    val skippedChildren: List<AutoPaydaySkippedChild>,
    val undone: Boolean = false
) {
    fun toJson(): String {
        val root = JSONObject().apply {
            put("periodKey", periodKey)
            put("executedAtEpochMs", executedAtEpochMs)
            put("totalCreditedPence", totalCreditedPence)
            put("undone", undone)
            put(
                "paidChildren",
                JSONArray().apply {
                    paidChildren.forEach { d ->
                        put(
                            JSONObject().apply {
                                put("childId", d.childId)
                                put("childName", d.childName)
                                put("grossCreditedPence", d.grossCreditedPence)
                                put("spendDeltaPence", d.spendDeltaPence)
                                put("saveDeltaPence", d.saveDeltaPence)
                                put("giveDeltaPence", d.giveDeltaPence)
                                put("iouRepaidPence", d.iouRepaidPence)
                                put("transactionIds", JSONArray().apply { d.transactionIds.forEach { put(it) } })
                            }
                        )
                    }
                }
            )
            put(
                "skippedChildren",
                JSONArray().apply {
                    skippedChildren.forEach { s ->
                        put(
                            JSONObject().apply {
                                put("childId", s.childId)
                                put("childName", s.childName)
                                put("reason", s.reason)
                            }
                        )
                    }
                }
            )
        }
        return root.toString()
    }

    companion object {
        fun fromJson(raw: String): AutoPaydayBatchRecord? {
            if (raw.isBlank()) return null
            return runCatching {
                val root = JSONObject(raw)
                val paidArr = root.optJSONArray("paidChildren") ?: JSONArray()
                val paidList = (0 until paidArr.length()).mapNotNull { i ->
                    val o = paidArr.optJSONObject(i) ?: return@mapNotNull null
                    val txArr = o.optJSONArray("transactionIds") ?: JSONArray()
                    val txIds = (0 until txArr.length()).mapNotNull { j ->
                        txArr.optString(j, "").takeIf { it.isNotBlank() }
                    }
                    AutoPaydayChildDelta(
                        childId = o.optString("childId"),
                        childName = o.optString("childName"),
                        grossCreditedPence = o.optLong("grossCreditedPence", 0L),
                        spendDeltaPence = o.optLong("spendDeltaPence", 0L),
                        saveDeltaPence = o.optLong("saveDeltaPence", 0L),
                        giveDeltaPence = o.optLong("giveDeltaPence", 0L),
                        iouRepaidPence = o.optLong("iouRepaidPence", 0L),
                        transactionIds = txIds
                    )
                }
                val skipArr = root.optJSONArray("skippedChildren") ?: JSONArray()
                val skipList = (0 until skipArr.length()).mapNotNull { i ->
                    val o = skipArr.optJSONObject(i) ?: return@mapNotNull null
                    AutoPaydaySkippedChild(
                        childId = o.optString("childId"),
                        childName = o.optString("childName"),
                        reason = o.optString("reason")
                    )
                }
                AutoPaydayBatchRecord(
                    periodKey = root.optString("periodKey"),
                    executedAtEpochMs = root.optLong("executedAtEpochMs", 0L),
                    totalCreditedPence = root.optLong("totalCreditedPence", 0L),
                    paidChildren = paidList,
                    skippedChildren = skipList,
                    undone = root.optBoolean("undone", false)
                )
            }.getOrNull()
        }
    }
}

/**
 * Pure schedule & period-key math for opt-in WorkManager Auto-Payday.
 * Day of week convention: 1 = Monday .. 6 = Saturday .. 7 = Sunday.
 */
object AutoPaydayScheduleHelper {
    val DAY_FULL_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    val DAY_SHORT_NAMES = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    fun dayName(dayOfWeek1To7: Int): String =
        DAY_FULL_NAMES[(dayOfWeek1To7 - 1).coerceIn(0, 6)]

    fun formatSchedule(dayOfWeek1To7: Int, hour0To23: Int): String {
        val h = hour0To23.coerceIn(0, 23).toString().padStart(2, '0')
        return "${dayName(dayOfWeek1To7)}s at $h:00"
    }

    fun toCalendarDayOfWeek(dayOfWeek1To7: Int): Int = when (dayOfWeek1To7.coerceIn(1, 7)) {
        1 -> Calendar.MONDAY
        2 -> Calendar.TUESDAY
        3 -> Calendar.WEDNESDAY
        4 -> Calendar.THURSDAY
        5 -> Calendar.FRIDAY
        6 -> Calendar.SATURDAY
        else -> Calendar.SUNDAY
    }

    fun fromCalendarDayOfWeek(calDay: Int): Int = when (calDay) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 6
    }

    fun periodKeyForTimestamp(epochMs: Long): String {
        val cal = Calendar.getInstance(Locale.UK).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = epochMs
        }
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        val year = cal.weekYear
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    /**
     * Returns true when `nowMs` has reached or passed the configured scheduled day/hour
     * for the current ISO week. Combined with persisted `lastAutoPaydayPeriodKey`,
     * this ensures late wake-ups still execute once and never double-credit.
     */
    fun isDueInCurrentWeek(dayOfWeek1To7: Int, hour0To23: Int, nowMs: Long): Boolean {
        val cal = Calendar.getInstance(Locale.UK).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMs
        }
        val currentDay = fromCalendarDayOfWeek(cal.get(Calendar.DAY_OF_WEEK))
        val targetDay = dayOfWeek1To7.coerceIn(1, 7)
        val currentHour = cal.get(Calendar.HOUR_OF_DAY)
        val targetHour = hour0To23.coerceIn(0, 23)
        return currentDay > targetDay || (currentDay == targetDay && currentHour >= targetHour)
    }

    /**
     * Computes milliseconds until the next scheduled Auto-Payday slot from `nowMs`.
     */
    fun computeDelayUntilNextRunMs(dayOfWeek1To7: Int, hour0To23: Int, nowMs: Long = System.currentTimeMillis()): Long {
        val targetCal = Calendar.getInstance(Locale.UK).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMs
            set(Calendar.DAY_OF_WEEK, toCalendarDayOfWeek(dayOfWeek1To7))
            set(Calendar.HOUR_OF_DAY, hour0To23.coerceIn(0, 23))
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (targetCal.timeInMillis <= nowMs) {
            targetCal.add(Calendar.WEEK_OF_YEAR, 1)
        }
        return (targetCal.timeInMillis - nowMs).coerceAtLeast(60_000L)
    }

    fun formatExecutedTime(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return SimpleDateFormat("EEE d MMM, HH:mm", Locale.UK).format(epochMs)
    }
}
