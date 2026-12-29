package com.example

import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreScheduleType
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.PayoutSchedule
import com.example.data.RolloverCalculator
import com.example.data.TidyPayEconomics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RolloverAndSyncTest {

    @Test
    fun dailyRollover_resetsStandardsAndReopensDailyChoresOnly() {
        val settings = FamilySettings(
            id = "local_family",
            lastDailyResetDate = "2026-12-21",
            lastWeeklyResetKey = "2026-W52"
        )
        val childA = ChildProfile(
            id = "c1",
            name = "Child A",
            currentStreakDays = 4L,
            excusedToday = false,
            completedDateKeys = listOf("2026-12-21"),
            weeklyEarnedPence = 750L,
            weekCompletedDays = listOf("M")
        )
        val childB = ChildProfile(
            id = "c2",
            name = "Child B",
            currentStreakDays = 3L,
            excusedToday = false,
            completedDateKeys = listOf("2026-12-19"),
            weeklyEarnedPence = 500L,
            weekCompletedDays = listOf("M")
        )
        val standards = listOf(
            DailyStandard(id = "s1", childId = "c1", title = "Room", completedToday = true, verifiedByParent = true),
            DailyStandard(id = "s2", childId = "c2", title = "Homework", completedToday = false, flaggedNote = "Please finish"),
            DailyStandard(id = "s3", childId = "c1", title = "Dishes", completedToday = false, inProgressToday = true)
        )
        val chores = listOf(
            ChoreJob(id = "ch_daily", scheduleType = ChoreScheduleType.DAILY.name, status = ChoreStatus.APPROVED.name),
            ChoreJob(id = "ch_weekly", scheduleType = ChoreScheduleType.WEEKLY.name, status = ChoreStatus.APPROVED.name),
            ChoreJob(id = "ch_once", scheduleType = ChoreScheduleType.ONE_TIME.name, status = ChoreStatus.APPROVED.name)
        )

        val plan = RolloverCalculator.computeRolloverPlan(
            settings = settings,
            children = listOf(childA, childB),
            standards = standards,
            chores = chores,
            todayDateKey = "2026-12-22",
            yesterdayDateKey = "2026-12-21",
            currentWeekKey = "2026-W52"
        )

        assertTrue(plan.needsDailyReset)
        assertFalse(plan.needsWeeklyReset)
        assertEquals(listOf("s1", "s2", "s3"), plan.standardsToResetIds)
        assertEquals(listOf("ch_daily"), plan.recurringChoresToReopenIds)
        // Child A completed yesterday so streak stays intact
        assertFalse(plan.childUpdates.containsKey("c1"))
        // Child B missed yesterday and was not excused -> streak resets to 0
        assertEquals(0L, plan.childUpdates["c2"]?.currentStreakDays)
        assertEquals(500L, plan.childUpdates["c2"]?.weeklyEarnedPence)
    }

    @Test
    fun weeklyRollover_resetsWeeklyEarningsAndReopensWeeklyChores() {
        val settings = FamilySettings(
            id = "local_family",
            lastDailyResetDate = "2026-12-27",
            lastWeeklyResetKey = "2026-W52"
        )
        val child = ChildProfile(
            id = "c1",
            name = "Child A",
            currentStreakDays = 5L,
            excusedToday = true,
            weeklyEarnedPence = 1200L,
            weekCompletedDays = listOf("M", "T", "W", "Th", "F")
        )
        val chores = listOf(
            ChoreJob(id = "ch_weekly", scheduleType = ChoreScheduleType.WEEKLY.name, status = ChoreStatus.APPROVED.name)
        )

        val plan = RolloverCalculator.computeRolloverPlan(
            settings = settings,
            children = listOf(child),
            standards = emptyList(),
            chores = chores,
            todayDateKey = "2026-12-28",
            yesterdayDateKey = "2026-12-27",
            currentWeekKey = "2026-W53"
        )

        assertTrue(plan.needsDailyReset)
        assertTrue(plan.needsWeeklyReset)
        assertEquals(listOf("ch_weekly"), plan.recurringChoresToReopenIds)
        val update = plan.childUpdates["c1"]!!
        // Excused yesterday protects streak, clears excused flag, resets weekly counters
        assertEquals(5L, update.currentStreakDays)
        assertFalse(update.excusedToday)
        assertEquals(0L, update.weeklyEarnedPence)
        assertTrue(update.weekCompletedDays.isEmpty())
    }

    @Test
    fun completedDateHistory_capsAt62RecentEntries() {
        val existing = (1..70).map { day -> "2026-01-${day.toString().padStart(2, '0')}" }
        val updated = RolloverCalculator.appendCompletedDateKey(existing, "2026-02-01")
        assertEquals(62, updated.size)
        assertEquals("2026-02-01", updated.last())
    }

    @Test
    fun economics_effectiveStreakNeverShowsZeroWhenDaysCompleted() {
        val child = ChildProfile(
            id = "c1",
            name = "Child A",
            currentStreakDays = 0L,
            weekCompletedDays = listOf("M", "T", "W"),
            completedDateKeys = listOf("2026-12-21", "2026-12-22")
        )
        val streak = TidyPayEconomics.effectiveStreakDays(
            child = child,
            todayDateKey = "2026-12-22",
            todayDayCode = "T"
        )
        assertTrue("Expected active completed days to yield non-zero streak", streak >= 2L)
    }

    @Test
    fun economics_weeklyCapAndPointsReconciliation() {
        assertEquals(15L, TidyPayEconomics.penceToPoints(150L, pointsPerPound = 10L))
        assertEquals(150L, TidyPayEconomics.pointsToPence(15L, pointsPerPound = 10L))

        val capResult = TidyPayEconomics.applyWeeklyCap(
            rawAwardPence = 500L,
            currentWeeklyEarnedPence = 1800L,
            weeklyBudgetPence = 2000L
        )
        assertEquals(200L, capResult.awardedPence)
        assertEquals(300L, capResult.cappedOutPence)
        assertTrue(capResult.hitWeeklyCap)

        assertFalse(
            TidyPayEconomics.isStandardsUnlockMet(
                completedDaysThisWeek = 4,
                requiredUnlockDays = 5L,
                payoutSchedule = PayoutSchedule.WEEKLY_FRIDAY
            )
        )
        assertTrue(
            TidyPayEconomics.isStandardsUnlockMet(
                completedDaysThisWeek = 5,
                requiredUnlockDays = 5L,
                payoutSchedule = PayoutSchedule.WEEKLY_FRIDAY
            )
        )
        assertTrue(
            TidyPayEconomics.isStandardsUnlockMet(
                completedDaysThisWeek = 1,
                requiredUnlockDays = 5L,
                payoutSchedule = PayoutSchedule.FLEXIBLE
            )
        )
    }

    @Test
    fun economics_paydayScheduleMatchesConfiguredCadence() {
        val friday = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 25) } // Friday
        val sunday = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 27) } // Sunday
        val monthEnd = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 31) } // Last day of month

        assertTrue(TidyPayEconomics.isPaydayToday(PayoutSchedule.WEEKLY_FRIDAY, friday))
        assertFalse(TidyPayEconomics.isPaydayToday(PayoutSchedule.WEEKLY_SUNDAY, friday))
        assertTrue(TidyPayEconomics.isPaydayToday(PayoutSchedule.WEEKLY_SUNDAY, sunday))
        assertTrue(TidyPayEconomics.isPaydayToday(PayoutSchedule.MONTHLY, monthEnd))
        assertTrue(TidyPayEconomics.isPaydayToday(PayoutSchedule.FLEXIBLE, friday))
    }

    @Test
    fun schoolCalendar_distinguishesTermTimeHolidaysWeekendsAndInsetDays() {
        val termWeekday = com.example.data.SchoolCalendarEvaluator.evaluateDate(
            isoDate = "2026-11-10", // Tuesday in term time
            regionId = "uk_england_standard",
            customInsetDates = emptyList()
        )
        assertEquals(com.example.data.DayScheduleType.TERM_TIME, termWeekday.dayType)
        assertFalse(termWeekday.hideSchoolOnlyHabits)

        val insetOverride = com.example.data.SchoolCalendarEvaluator.evaluateDate(
            isoDate = "2026-11-10",
            regionId = "uk_england_standard",
            customInsetDates = listOf("2026-11-10")
        )
        assertEquals(com.example.data.DayScheduleType.INSET_DAY, insetOverride.dayType)
        assertTrue(insetOverride.hideSchoolOnlyHabits)

        val scotlandSummer = com.example.data.SchoolCalendarEvaluator.evaluateDate(
            isoDate = "2026-07-06", // Summer holiday in Scotland, term time in England
            regionId = "council_edinburgh",
            customInsetDates = emptyList()
        )
        assertEquals(com.example.data.DayScheduleType.SCHOOL_HOLIDAY, scotlandSummer.dayType)
        assertTrue(scotlandSummer.hideSchoolOnlyHabits)

        val englandSameDay = com.example.data.SchoolCalendarEvaluator.evaluateDate(
            isoDate = "2026-07-06",
            regionId = "council_london",
            customInsetDates = emptyList()
        )
        assertEquals(com.example.data.DayScheduleType.TERM_TIME, englandSameDay.dayType)

        val weekendDay = com.example.data.SchoolCalendarEvaluator.evaluateDate(
            isoDate = "2026-11-14", // Saturday
            regionId = "uk_england_standard",
            customInsetDates = emptyList()
        )
        assertEquals(com.example.data.DayScheduleType.WEEKEND, weekendDay.dayType)
        assertTrue(weekendDay.hideSchoolOnlyHabits)
    }

    @Test
    fun nearbyPermissions_followPlayPolicyAcrossApiLevels() {
        val api33Perms = com.example.data.NearbyPermissionHelper.requiredPermissions(sdkInt = 33).toSet()
        assertTrue(api33Perms.contains(android.Manifest.permission.NEARBY_WIFI_DEVICES))
        assertTrue(api33Perms.contains(android.Manifest.permission.BLUETOOTH_SCAN))
        assertFalse(
            "Android 13+ must never request ACCESS_FINE_LOCATION for Nearby Connections",
            api33Perms.contains(android.Manifest.permission.ACCESS_FINE_LOCATION)
        )

        val api31Perms = com.example.data.NearbyPermissionHelper.requiredPermissions(sdkInt = 31).toSet()
        assertTrue(api31Perms.contains(android.Manifest.permission.BLUETOOTH_CONNECT))
        assertTrue(api31Perms.contains(android.Manifest.permission.ACCESS_FINE_LOCATION))
    }
}
