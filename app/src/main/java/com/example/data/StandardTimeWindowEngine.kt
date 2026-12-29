package com.example.data

import java.util.Calendar
import java.util.Locale

data class ChildTimeWindowSchedule(
    val morningStartMinute: Int,
    val afterSchoolStartMinute: Int,
    val eveningStartMinute: Int,
    val isCustom: Boolean = false
) {
    val morningRangeLabel: String
        get() = "${StandardTimeWindowEngine.formatMinuteOfDay(morningStartMinute)} – ${
            StandardTimeWindowEngine.formatMinuteOfDay(afterSchoolStartMinute)
        }"

    val afterSchoolRangeLabel: String
        get() = "${StandardTimeWindowEngine.formatMinuteOfDay(afterSchoolStartMinute)} – ${
            StandardTimeWindowEngine.formatMinuteOfDay(eveningStartMinute)
        }"

    val eveningRangeLabel: String
        get() = "${StandardTimeWindowEngine.formatMinuteOfDay(eveningStartMinute)} – 12:00 AM"
}

data class StandardTimeGateStatus(
    val period: StandardPeriod,
    val isLocked: Boolean,
    val isSchoolMode: Boolean,
    val windowLabel: String,
    val inlineMessage: String,
    val shortBadgeLabel: String
)

/**
 * Device-clock-only conditional time-gating evaluator for Daily Standards.
 * Uses only the local system clock in minutes-since-midnight (zero location permissions).
 *
 * 3 daily slots:
 * - Morning (default 5:00 AM – 12:00 PM)
 * - After-School / College (default 12:00 PM – Evening/Bedtime start)
 * - Evening / Bedtime (age-scaled default: 6:30 PM Explorer 4–7, 7:30 PM Earner 8–11, 8:30 PM Teen 12–16)
 *
 * Household mode rules:
 * - School Mode (Term Time): strict time-window gating across all 3 slots.
 * - Holiday / Non-School Mode (School Holiday, INSET Day, Weekend): Morning and
 *   After-School / College tasks are unlocked all day; Evening / Bedtime tasks remain
 *   strictly time-gated to evening hours.
 *
 * Parents can override any child's 3 window start times in Admin/Parent Mode or reset to age default.
 */
object StandardTimeWindowEngine {

    const val USE_AGE_DEFAULT = -1

    const val DEFAULT_MORNING_START_MINUTE = 5 * 60          // 5:00 AM (300)
    const val DEFAULT_AFTER_SCHOOL_START_MINUTE = 12 * 60    // 12:00 PM (720)

    const val EXPLORER_EVENING_START_MINUTE = 18 * 60 + 30   // 6:30 PM (1110) — Ages 4–7
    const val EARNER_EVENING_START_MINUTE = 19 * 60 + 30     // 7:30 PM (1170) — Ages 8–11
    const val TEEN_EVENING_START_MINUTE = 20 * 60 + 30       // 8:30 PM (1230) — Ages 12–16

    const val END_OF_DAY_MINUTE = 24 * 60                    // 12:00 AM (1440)
    const val STEP_MINUTES = 30
    const val MIN_SLOT_GAP_MINUTES = 60

    const val MIN_MORNING_START_MINUTE = 4 * 60              // 4:00 AM
    const val MAX_MORNING_START_MINUTE = 10 * 60             // 10:00 AM
    const val MIN_AFTER_SCHOOL_START_MINUTE = 11 * 60        // 11:00 AM
    const val MAX_AFTER_SCHOOL_START_MINUTE = 17 * 60        // 5:00 PM
    const val MIN_EVENING_START_MINUTE = 17 * 60             // 5:00 PM
    const val MAX_EVENING_START_MINUTE = 23 * 60             // 11:00 PM

    fun currentLocalMinuteOfDay(nowMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun defaultScheduleForAgeMode(ageMode: ChildAgeMode): ChildTimeWindowSchedule {
        val eveningStart = when (ageMode) {
            ChildAgeMode.EXPLORER -> EXPLORER_EVENING_START_MINUTE
            ChildAgeMode.EARNER -> EARNER_EVENING_START_MINUTE
            ChildAgeMode.TEEN -> TEEN_EVENING_START_MINUTE
        }
        return ChildTimeWindowSchedule(
            morningStartMinute = DEFAULT_MORNING_START_MINUTE,
            afterSchoolStartMinute = DEFAULT_AFTER_SCHOOL_START_MINUTE,
            eveningStartMinute = eveningStart,
            isCustom = false
        )
    }

    fun resolveSchedule(child: ChildProfile?): ChildTimeWindowSchedule {
        val defaults = defaultScheduleForAgeMode(child?.ageModeEnum ?: ChildAgeMode.EARNER)
        if (child == null) return defaults
        val hasCustom = child.morningStartMinute >= 0 ||
            child.afterSchoolStartMinute >= 0 ||
            child.eveningStartMinute >= 0
        if (!hasCustom) return defaults
        return normalizeSchedule(
            morningStartMinute = if (child.morningStartMinute >= 0) child.morningStartMinute else defaults.morningStartMinute,
            afterSchoolStartMinute = if (child.afterSchoolStartMinute >= 0) child.afterSchoolStartMinute else defaults.afterSchoolStartMinute,
            eveningStartMinute = if (child.eveningStartMinute >= 0) child.eveningStartMinute else defaults.eveningStartMinute,
            isCustom = true
        )
    }

    fun normalizeSchedule(
        morningStartMinute: Int,
        afterSchoolStartMinute: Int,
        eveningStartMinute: Int,
        isCustom: Boolean = true
    ): ChildTimeWindowSchedule {
        val morning = morningStartMinute.coerceIn(MIN_MORNING_START_MINUTE, MAX_MORNING_START_MINUTE)
        val afterMin = maxOf(MIN_AFTER_SCHOOL_START_MINUTE, morning + MIN_SLOT_GAP_MINUTES)
        val after = afterSchoolStartMinute.coerceIn(afterMin, MAX_AFTER_SCHOOL_START_MINUTE)
        val eveningMin = maxOf(MIN_EVENING_START_MINUTE, after + MIN_SLOT_GAP_MINUTES)
        val evening = eveningStartMinute.coerceIn(eveningMin, MAX_EVENING_START_MINUTE)
        return ChildTimeWindowSchedule(
            morningStartMinute = morning,
            afterSchoolStartMinute = after,
            eveningStartMinute = evening,
            isCustom = isCustom
        )
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, END_OF_DAY_MINUTE)
        if (clamped == 0 || clamped == END_OF_DAY_MINUTE) return "12:00 AM"
        val hour24 = clamped / 60
        val minute = clamped % 60
        val suffix = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.UK, "%d:%02d %s", hour12, minute, suffix)
    }

    fun evaluate(
        period: StandardPeriod,
        dayCalendarContext: DayCalendarContext,
        currentMinuteOfDay: Int = currentLocalMinuteOfDay(),
        schedule: ChildTimeWindowSchedule = defaultScheduleForAgeMode(ChildAgeMode.EARNER)
    ): StandardTimeGateStatus {
        val minute = currentMinuteOfDay.coerceIn(0, END_OF_DAY_MINUTE - 1)
        val isSchoolMode = dayCalendarContext.isSchoolDay
        val morningLabel = formatMinuteOfDay(schedule.morningStartMinute)
        val afterSchoolLabel = formatMinuteOfDay(schedule.afterSchoolStartMinute)
        val eveningLabel = formatMinuteOfDay(schedule.eveningStartMinute)

        return when (period) {
            StandardPeriod.MORNING -> {
                if (!isSchoolMode) {
                    StandardTimeGateStatus(
                        period = period,
                        isLocked = false,
                        isSchoolMode = false,
                        windowLabel = "Anytime in ${dayCalendarContext.dayType.badgeLabel}",
                        inlineMessage = "",
                        shortBadgeLabel = ""
                    )
                } else if (minute in schedule.morningStartMinute until schedule.afterSchoolStartMinute) {
                    StandardTimeGateStatus(
                        period = period,
                        isLocked = false,
                        isSchoolMode = true,
                        windowLabel = schedule.morningRangeLabel,
                        inlineMessage = "",
                        shortBadgeLabel = ""
                    )
                } else if (minute < schedule.morningStartMinute) {
                    StandardTimeGateStatus(
                        period = period,
                        isLocked = true,
                        isSchoolMode = true,
                        windowLabel = schedule.morningRangeLabel,
                        inlineMessage = "Unlocks at $morningLabel · Morning hours",
                        shortBadgeLabel = morningLabel
                    )
                } else {
                    StandardTimeGateStatus(
                        period = period,
                        isLocked = true,
                        isSchoolMode = true,
                        windowLabel = schedule.morningRangeLabel,
                        inlineMessage = "Morning window ended · Unlocks at $morningLabel tomorrow",
                        shortBadgeLabel = "Locked"
                    )
                }
            }

            StandardPeriod.AFTER_SCHOOL -> {
                if (!isSchoolMode) {
                    StandardTimeGateStatus(
                        period = period,
                        isLocked = false,
                        isSchoolMode = false,
                        windowLabel = "Anytime in ${dayCalendarContext.dayType.badgeLabel}",
                        inlineMessage = "",
                        shortBadgeLabel = ""
                    )
                } else if (minute in schedule.afterSchoolStartMinute until schedule.eveningStartMinute) {
                    StandardTimeGateStatus(
                        period = period,
                        isLocked = false,
                        isSchoolMode = true,
                        windowLabel = schedule.afterSchoolRangeLabel,
                        inlineMessage = "",
                        shortBadgeLabel = ""
                    )
                } else if (minute < schedule.afterSchoolStartMinute) {
                    StandardTimeGateStatus(
                        period = period,
                        isLocked = true,
                        isSchoolMode = true,
                        windowLabel = schedule.afterSchoolRangeLabel,
                        inlineMessage = "Unlocks at $afterSchoolLabel · After-school / college hours",
                        shortBadgeLabel = afterSchoolLabel
                    )
                } else {
                    StandardTimeGateStatus(
                        period = period,
                        isLocked = true,
                        isSchoolMode = true,
                        windowLabel = schedule.afterSchoolRangeLabel,
                        inlineMessage = "After-school window ended · ${schedule.afterSchoolRangeLabel}",
                        shortBadgeLabel = "Locked"
                    )
                }
            }

            StandardPeriod.EVENING -> {
                if (minute in schedule.eveningStartMinute until END_OF_DAY_MINUTE) {
                    StandardTimeGateStatus(
                        period = period,
                        isLocked = false,
                        isSchoolMode = isSchoolMode,
                        windowLabel = schedule.eveningRangeLabel,
                        inlineMessage = "",
                        shortBadgeLabel = ""
                    )
                } else {
                    StandardTimeGateStatus(
                        period = period,
                        isLocked = true,
                        isSchoolMode = isSchoolMode,
                        windowLabel = schedule.eveningRangeLabel,
                        inlineMessage = "Unlocks at $eveningLabel · Available this evening",
                        shortBadgeLabel = eveningLabel
                    )
                }
            }
        }
    }

    fun evaluateStandard(
        standard: DailyStandard,
        dayCalendarContext: DayCalendarContext,
        currentMinuteOfDay: Int = currentLocalMinuteOfDay(),
        child: ChildProfile? = null
    ): StandardTimeGateStatus {
        val raw = evaluate(
            period = standard.periodEnum,
            dayCalendarContext = dayCalendarContext,
            currentMinuteOfDay = currentMinuteOfDay,
            schedule = resolveSchedule(child)
        )
        // Already completed tasks remain Done and are not overridden into a locked state
        return if (standard.completedToday) {
            raw.copy(isLocked = false, inlineMessage = "", shortBadgeLabel = "")
        } else {
            raw
        }
    }

    fun summarizeLockedStandardsMessage(
        standards: List<DailyStandard>,
        dayCalendarContext: DayCalendarContext,
        currentMinuteOfDay: Int = currentLocalMinuteOfDay(),
        child: ChildProfile? = null
    ): String? {
        val schedule = resolveSchedule(child)
        val lockedIncomplete = standards
            .filter { !it.completedToday }
            .map { evaluate(it.periodEnum, dayCalendarContext, currentMinuteOfDay, schedule) }
            .filter { it.isLocked }
        if (lockedIncomplete.isEmpty()) return null

        val distinctMessages = lockedIncomplete.map { it.inlineMessage }.distinct()
        return if (distinctMessages.size == 1) {
            distinctMessages.first()
        } else {
            val nextUnlock = lockedIncomplete.firstOrNull { it.inlineMessage.startsWith("Unlocks at") }
            nextUnlock?.inlineMessage ?: "Some ${com.example.TidyTerms.TERM_DAILY_STANDARDS} are outside their time window"
        }
    }
}
