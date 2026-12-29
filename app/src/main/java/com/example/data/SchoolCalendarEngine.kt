package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class DayScheduleType(val badgeLabel: String) {
    TERM_TIME("Term Time"),
    WEEKEND("Weekend"),
    SCHOOL_HOLIDAY("Holiday Mode"),
    INSET_DAY("INSET Day")
}

data class DayCalendarContext(
    val isoDate: String,
    val dayType: DayScheduleType,
    val title: String,
    val detail: String,
    val regionName: String
) {
    val isSchoolDay: Boolean
        get() = dayType == DayScheduleType.TERM_TIME

    val hideSchoolOnlyHabits: Boolean
        get() = dayType != DayScheduleType.TERM_TIME
}

data class SchoolHolidayWindow(
    val name: String,
    val startIso: String,
    val endIso: String
) {
    fun contains(isoDate: String): Boolean =
        isoDate >= startIso && isoDate <= endIso
}

data class SchoolCalendarRegion(
    val id: String,
    val name: String,
    val nation: String,
    val holidayWindows: List<SchoolHolidayWindow>
)

/**
 * Offline UK Nations & Local Authority School Term Calendar Registry (2025–2027).
 * Allows TidyPay to stay 100% local-first while automatically distinguishing Term Time,
 * School Holidays, and parent-configured INSET days.
 */
object SchoolCalendarRegistry {

    const val DEFAULT_REGION_ID = "uk_england_standard"

    private val englandBaseWindows = listOf(
        // 2025-2026 academic year
        SchoolHolidayWindow("October Half-Term", "2025-10-27", "2025-10-31"),
        SchoolHolidayWindow("Christmas Holiday", "2025-12-22", "2026-01-02"),
        SchoolHolidayWindow("February Half-Term", "2026-02-16", "2026-02-20"),
        SchoolHolidayWindow("Easter Holiday", "2026-03-30", "2026-04-10"),
        SchoolHolidayWindow("Early May Bank Holiday", "2026-05-04", "2026-05-04"),
        SchoolHolidayWindow("May Half-Term", "2026-05-25", "2026-05-29"),
        SchoolHolidayWindow("Summer Holiday", "2026-07-23", "2026-09-01"),
        // 2026-2027 academic year
        SchoolHolidayWindow("October Half-Term", "2026-10-26", "2026-10-30"),
        SchoolHolidayWindow("Christmas Holiday", "2026-12-21", "2027-01-01"),
        SchoolHolidayWindow("February Half-Term", "2027-02-15", "2027-02-19"),
        SchoolHolidayWindow("Easter Holiday", "2027-03-29", "2027-04-09"),
        SchoolHolidayWindow("Early May Bank Holiday", "2027-05-03", "2027-05-03"),
        SchoolHolidayWindow("May Half-Term", "2027-05-31", "2027-06-04"),
        SchoolHolidayWindow("Summer Holiday", "2027-07-22", "2027-09-01")
    )

    private val walesBaseWindows = listOf(
        SchoolHolidayWindow("October Half-Term", "2025-10-27", "2025-10-31"),
        SchoolHolidayWindow("Christmas Holiday", "2025-12-22", "2026-01-02"),
        SchoolHolidayWindow("February Half-Term", "2026-02-16", "2026-02-20"),
        SchoolHolidayWindow("Easter Holiday", "2026-03-30", "2026-04-10"),
        SchoolHolidayWindow("Early May Bank Holiday", "2026-05-04", "2026-05-04"),
        SchoolHolidayWindow("May Half-Term", "2026-05-25", "2026-05-29"),
        SchoolHolidayWindow("Summer Holiday", "2026-07-21", "2026-08-31"),
        SchoolHolidayWindow("October Half-Term", "2026-10-26", "2026-10-30"),
        SchoolHolidayWindow("Christmas Holiday", "2026-12-21", "2027-01-01"),
        SchoolHolidayWindow("February Half-Term", "2027-02-15", "2027-02-19"),
        SchoolHolidayWindow("Easter Holiday", "2027-03-29", "2027-04-09"),
        SchoolHolidayWindow("May Half-Term", "2027-05-31", "2027-06-04"),
        SchoolHolidayWindow("Summer Holiday", "2027-07-20", "2027-08-31")
    )

    private val scotlandBaseWindows = listOf(
        SchoolHolidayWindow("October Break", "2025-10-13", "2025-10-20"),
        SchoolHolidayWindow("Christmas Holiday", "2025-12-22", "2026-01-05"),
        SchoolHolidayWindow("February Mid-Term", "2026-02-16", "2026-02-20"),
        SchoolHolidayWindow("Spring Holiday", "2026-04-06", "2026-04-17"),
        SchoolHolidayWindow("May Holiday", "2026-05-04", "2026-05-04"),
        SchoolHolidayWindow("Summer Holiday", "2026-06-29", "2026-08-14"),
        SchoolHolidayWindow("October Break", "2026-10-12", "2026-10-19"),
        SchoolHolidayWindow("Christmas Holiday", "2026-12-21", "2027-01-04"),
        SchoolHolidayWindow("February Mid-Term", "2027-02-15", "2027-02-19"),
        SchoolHolidayWindow("Spring Holiday", "2027-04-05", "2027-04-16"),
        SchoolHolidayWindow("Summer Holiday", "2027-06-28", "2027-08-13")
    )

    private val northernIrelandBaseWindows = listOf(
        SchoolHolidayWindow("Halloween Break", "2025-10-27", "2025-10-31"),
        SchoolHolidayWindow("Christmas Holiday", "2025-12-22", "2026-01-02"),
        SchoolHolidayWindow("February Half-Term", "2026-02-09", "2026-02-13"),
        SchoolHolidayWindow("St Patrick's Day", "2026-03-17", "2026-03-17"),
        SchoolHolidayWindow("Easter Holiday", "2026-04-02", "2026-04-10"),
        SchoolHolidayWindow("Summer Holiday", "2026-07-01", "2026-08-31"),
        SchoolHolidayWindow("Halloween Break", "2026-10-26", "2026-10-30"),
        SchoolHolidayWindow("Christmas Holiday", "2026-12-21", "2027-01-01"),
        SchoolHolidayWindow("February Half-Term", "2027-02-15", "2027-02-19"),
        SchoolHolidayWindow("St Patrick's Day", "2027-03-17", "2027-03-17"),
        SchoolHolidayWindow("Easter Holiday", "2027-03-25", "2027-04-02"),
        SchoolHolidayWindow("Summer Holiday", "2027-07-01", "2027-08-31")
    )

    private val kentTwoWeekOctWindows = englandBaseWindows.map { window ->
        if (window.name == "October Half-Term" && window.startIso == "2026-10-26") {
            SchoolHolidayWindow("October Half-Term", "2026-10-26", "2026-11-02")
        } else {
            window
        }
    }

    val regions: List<SchoolCalendarRegion> = listOf(
        SchoolCalendarRegion("uk_england_standard", "England (Standard Terms)", "England", englandBaseWindows),
        SchoolCalendarRegion("uk_wales_standard", "Wales (Standard Terms)", "Wales", walesBaseWindows),
        SchoolCalendarRegion("uk_scotland_standard", "Scotland (Standard Terms)", "Scotland", scotlandBaseWindows),
        SchoolCalendarRegion("uk_ni_standard", "Northern Ireland (Standard)", "Northern Ireland", northernIrelandBaseWindows),
        SchoolCalendarRegion("council_london", "Greater London Boroughs", "England", englandBaseWindows),
        SchoolCalendarRegion("council_manchester", "Manchester City Council", "England", englandBaseWindows),
        SchoolCalendarRegion("council_birmingham", "Birmingham City Council", "England", englandBaseWindows),
        SchoolCalendarRegion("council_leeds", "Leeds City Council", "England", englandBaseWindows),
        SchoolCalendarRegion("council_kent", "Kent County Council", "England", kentTwoWeekOctWindows),
        SchoolCalendarRegion("council_essex", "Essex County Council", "England", englandBaseWindows),
        SchoolCalendarRegion("council_hampshire", "Hampshire County Council", "England", englandBaseWindows),
        SchoolCalendarRegion("council_surrey", "Surrey County Council", "England", englandBaseWindows),
        SchoolCalendarRegion("council_bristol", "Bristol City Council", "England", englandBaseWindows),
        SchoolCalendarRegion("council_cardiff", "Cardiff Council", "Wales", walesBaseWindows),
        SchoolCalendarRegion("council_edinburgh", "City of Edinburgh Council", "Scotland", scotlandBaseWindows),
        SchoolCalendarRegion("council_glasgow", "Glasgow City Council", "Scotland", scotlandBaseWindows),
        SchoolCalendarRegion("council_belfast", "Belfast (EA Region)", "Northern Ireland", northernIrelandBaseWindows)
    )

    fun findRegion(regionId: String): SchoolCalendarRegion =
        regions.firstOrNull { it.id == regionId } ?: regions.first()
}

object SchoolCalendarEvaluator {

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun evaluateDate(
        isoDate: String,
        regionId: String,
        customInsetDates: List<String>
    ): DayCalendarContext {
        val region = SchoolCalendarRegistry.findRegion(regionId)
        val cleanDate = isoDate.trim()

        // 1) Parent-configured INSET day always takes explicit precedence on school weeks
        if (customInsetDates.any { it.trim() == cleanDate }) {
            return DayCalendarContext(
                isoDate = cleanDate,
                dayType = DayScheduleType.INSET_DAY,
                title = "School INSET Day",
                detail = "School-only habits are paused automatically today.",
                regionName = region.name
            )
        }

        // 2) Council holiday windows (half-terms, Christmas, Easter, Summer, Bank Holidays)
        val matchingHoliday = region.holidayWindows.firstOrNull { it.contains(cleanDate) }
        if (matchingHoliday != null) {
            return DayCalendarContext(
                isoDate = cleanDate,
                dayType = DayScheduleType.SCHOOL_HOLIDAY,
                title = matchingHoliday.name,
                detail = "${region.name} holiday — school-only habits hidden today.",
                regionName = region.name
            )
        }

        // 3) Weekend check
        val dayOfWeek = parseDayOfWeek(cleanDate)
        if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) {
            return DayCalendarContext(
                isoDate = cleanDate,
                dayType = DayScheduleType.WEEKEND,
                title = "Weekend Schedule",
                detail = "School-only habits rest over the weekend.",
                regionName = region.name
            )
        }

        // 4) Standard Term Time weekday
        return DayCalendarContext(
            isoDate = cleanDate,
            dayType = DayScheduleType.TERM_TIME,
            title = "Term Time",
            detail = "${region.name} · Full daily & school-day habits active.",
            regionName = region.name
        )
    }

    fun nextUpcomingHoliday(
        fromIsoDate: String,
        regionId: String
    ): SchoolHolidayWindow? {
        val region = SchoolCalendarRegistry.findRegion(regionId)
        return region.holidayWindows
            .filter { it.endIso >= fromIsoDate }
            .minByOrNull { it.startIso }
    }

    fun formatReadableIsoDate(isoDate: String): String {
        return try {
            val parsed = synchronized(isoFormat) { isoFormat.parse(isoDate) } ?: return isoDate
            SimpleDateFormat("EEE, d MMM yyyy", Locale.UK).format(parsed)
        } catch (_: Exception) {
            isoDate
        }
    }

    private fun parseDayOfWeek(isoDate: String): Int? {
        return try {
            val parsed = synchronized(isoFormat) { isoFormat.parse(isoDate) } ?: return null
            Calendar.getInstance().apply { time = parsed }.get(Calendar.DAY_OF_WEEK)
        } catch (_: Exception) {
            null
        }
    }
}
