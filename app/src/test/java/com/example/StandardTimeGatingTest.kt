package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.DailyStandard
import com.example.data.DayCalendarContext
import com.example.data.DayScheduleType
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.StandardPeriod
import com.example.data.StandardTimeWindowEngine
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.toDomain
import com.example.data.toEntity
import com.example.ui.TidyPayDashboardData
import com.example.ui.screens.ChildProfileDialog
import com.example.ui.screens.DailyStandardsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.theme.TidyPayTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StandardTimeGatingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var proofStore: LocalProofStore
    private lateinit var database: TidyPayDatabase
    private lateinit var repository: TidyPayRepository

    private val schoolDayContext = DayCalendarContext(
        isoDate = "2026-05-12",
        dayType = DayScheduleType.TERM_TIME,
        title = "Term Time",
        detail = "Standard school day",
        regionName = "England"
    )

    private val holidayContext = DayCalendarContext(
        isoDate = "2026-12-27",
        dayType = DayScheduleType.SCHOOL_HOLIDAY,
        title = "Christmas Holiday",
        detail = "Holiday Mode active",
        regionName = "England"
    )

    private val weekendContext = DayCalendarContext(
        isoDate = "2026-05-16",
        dayType = DayScheduleType.WEEKEND,
        title = "Weekend",
        detail = "Weekend schedule",
        regionName = "England"
    )

    private val insetDayContext = DayCalendarContext(
        isoDate = "2026-05-15",
        dayType = DayScheduleType.INSET_DAY,
        title = "INSET Day",
        detail = "No school today",
        regionName = "England"
    )

    @Before
    fun setUp(): Unit = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        proofStore = LocalProofStore(context)
        database = TidyPayDatabase.getInstance(context)
        repository = TidyPayRepository(context)
        repository.resetAllFamilyData()
    }

    @After
    fun tearDown(): Unit = runBlocking {
        repository.resetAllFamilyData()
    }

    @Test
    fun periodLabels_standardizeThreeAgeFriendlySlots() {
        assertEquals("Morning", StandardPeriod.MORNING.displayName)
        assertEquals("After-School / College", StandardPeriod.AFTER_SCHOOL.displayName)
        assertEquals("Evening / Bedtime", StandardPeriod.EVENING.displayName)
    }

    @Test
    fun engine_scalesEveningUnlockByAgeModeWithHalfHourPrecision() {
        val explorer = ChildProfile(id = "c_exp", name = "Maya", ageMode = ChildAgeMode.EXPLORER.name)
        val earner = ChildProfile(id = "c_earn", name = "Leo", ageMode = ChildAgeMode.EARNER.name)
        val teen = ChildProfile(id = "c_teen", name = "Sam", ageMode = ChildAgeMode.TEEN.name)

        val expSchedule = StandardTimeWindowEngine.resolveSchedule(explorer)
        val earnSchedule = StandardTimeWindowEngine.resolveSchedule(earner)
        val teenSchedule = StandardTimeWindowEngine.resolveSchedule(teen)

        assertEquals(18 * 60 + 30, expSchedule.eveningStartMinute) // 6:30 PM
        assertEquals(19 * 60 + 30, earnSchedule.eveningStartMinute) // 7:30 PM
        assertEquals(20 * 60 + 30, teenSchedule.eveningStartMinute) // 8:30 PM
        assertFalse(expSchedule.isCustom)
        assertFalse(earnSchedule.isCustom)
        assertFalse(teenSchedule.isCustom)

        val eveStd = DailyStandard(id = "s_eve", childId = "c", title = "Bedtime", period = StandardPeriod.EVENING.name)

        // Explorer: 6:29 PM locked -> 6:30 PM unlocked
        val expLocked = StandardTimeWindowEngine.evaluateStandard(eveStd, holidayContext, 18 * 60 + 29, explorer)
        val expUnlocked = StandardTimeWindowEngine.evaluateStandard(eveStd, holidayContext, 18 * 60 + 30, explorer)
        assertTrue(expLocked.isLocked)
        assertTrue(expLocked.inlineMessage.contains("Unlocks at 6:30 PM"))
        assertFalse(expUnlocked.isLocked)

        // Earner: 7:29 PM locked -> 7:30 PM unlocked
        val earnLocked = StandardTimeWindowEngine.evaluateStandard(eveStd, holidayContext, 19 * 60 + 29, earner)
        val earnUnlocked = StandardTimeWindowEngine.evaluateStandard(eveStd, holidayContext, 19 * 60 + 30, earner)
        assertTrue(earnLocked.isLocked)
        assertTrue(earnLocked.inlineMessage.contains("Unlocks at 7:30 PM"))
        assertFalse(earnUnlocked.isLocked)

        // Teen: 8:29 PM locked -> 8:30 PM unlocked (and After-School extends cleanly to 8:30 PM in School Mode)
        val teenLocked = StandardTimeWindowEngine.evaluateStandard(eveStd, schoolDayContext, 20 * 60 + 29, teen)
        val teenUnlocked = StandardTimeWindowEngine.evaluateStandard(eveStd, schoolDayContext, 20 * 60 + 30, teen)
        val teenAfterAt8 = StandardTimeWindowEngine.evaluate(StandardPeriod.AFTER_SCHOOL, schoolDayContext, 20 * 60, teenSchedule)
        assertTrue(teenLocked.isLocked)
        assertTrue(teenLocked.inlineMessage.contains("Unlocks at 8:30 PM"))
        assertFalse(teenUnlocked.isLocked)
        assertFalse("After-School / College should stay unlocked until 8:30 PM for Teen", teenAfterAt8.isLocked)
    }

    @Test
    fun engine_schoolMode_strictlyGatesMorningAfternoonAndEveningByLocalClock() {
        val earnerSchedule = StandardTimeWindowEngine.defaultScheduleForAgeMode(ChildAgeMode.EARNER)

        // 8:00 AM (Morning): only Morning unlocked
        val m8 = StandardTimeWindowEngine.evaluate(StandardPeriod.MORNING, schoolDayContext, 8 * 60, earnerSchedule)
        val a8 = StandardTimeWindowEngine.evaluate(StandardPeriod.AFTER_SCHOOL, schoolDayContext, 8 * 60, earnerSchedule)
        val e8 = StandardTimeWindowEngine.evaluate(StandardPeriod.EVENING, schoolDayContext, 8 * 60, earnerSchedule)
        assertFalse(m8.isLocked)
        assertTrue(a8.isLocked)
        assertTrue(a8.inlineMessage.contains("Unlocks at 12:00 PM"))
        assertTrue(e8.isLocked)
        assertTrue(e8.inlineMessage.contains("Unlocks at 7:30 PM"))

        // 3:00 PM (Afternoon): only After-School / College unlocked
        val m15 = StandardTimeWindowEngine.evaluate(StandardPeriod.MORNING, schoolDayContext, 15 * 60, earnerSchedule)
        val a15 = StandardTimeWindowEngine.evaluate(StandardPeriod.AFTER_SCHOOL, schoolDayContext, 15 * 60, earnerSchedule)
        val e15 = StandardTimeWindowEngine.evaluate(StandardPeriod.EVENING, schoolDayContext, 15 * 60, earnerSchedule)
        assertTrue(m15.isLocked)
        assertTrue(m15.inlineMessage.contains("Morning window ended"))
        assertFalse(a15.isLocked)
        assertTrue(e15.isLocked)
        assertTrue(e15.inlineMessage.contains("Unlocks at 7:30 PM"))

        // 8:00 PM (Evening): only Evening / Bedtime unlocked
        val m20 = StandardTimeWindowEngine.evaluate(StandardPeriod.MORNING, schoolDayContext, 20 * 60, earnerSchedule)
        val a20 = StandardTimeWindowEngine.evaluate(StandardPeriod.AFTER_SCHOOL, schoolDayContext, 20 * 60, earnerSchedule)
        val e20 = StandardTimeWindowEngine.evaluate(StandardPeriod.EVENING, schoolDayContext, 20 * 60, earnerSchedule)
        assertTrue(m20.isLocked)
        assertTrue(a20.isLocked)
        assertFalse(e20.isLocked)

        // 2:00 AM (Pre-dawn): all three periods locked
        val m2 = StandardTimeWindowEngine.evaluate(StandardPeriod.MORNING, schoolDayContext, 2 * 60, earnerSchedule)
        val a2 = StandardTimeWindowEngine.evaluate(StandardPeriod.AFTER_SCHOOL, schoolDayContext, 2 * 60, earnerSchedule)
        val e2 = StandardTimeWindowEngine.evaluate(StandardPeriod.EVENING, schoolDayContext, 2 * 60, earnerSchedule)
        assertTrue(m2.isLocked)
        assertTrue(m2.inlineMessage.contains("Unlocks at 5:00 AM"))
        assertTrue(a2.isLocked)
        assertTrue(e2.isLocked)
    }

    @Test
    fun engine_holidayAndNonSchoolModes_unlockMorningAndAfternoonAllDay_butStrictlyGateEvening() {
        val earnerSchedule = StandardTimeWindowEngine.defaultScheduleForAgeMode(ChildAgeMode.EARNER)
        val nonSchoolContexts = listOf(holidayContext, weekendContext, insetDayContext)
        val daytimeMinutes = listOf(2 * 60, 8 * 60, 12 * 60, 15 * 60, 19 * 60 + 29)

        nonSchoolContexts.forEach { ctx ->
            daytimeMinutes.forEach { minute ->
                val morning = StandardTimeWindowEngine.evaluate(StandardPeriod.MORNING, ctx, minute, earnerSchedule)
                val afternoon = StandardTimeWindowEngine.evaluate(StandardPeriod.AFTER_SCHOOL, ctx, minute, earnerSchedule)
                val evening = StandardTimeWindowEngine.evaluate(StandardPeriod.EVENING, ctx, minute, earnerSchedule)

                assertFalse("Morning should be unlocked at $minute in ${ctx.dayType}", morning.isLocked)
                assertFalse("After-School should be unlocked at $minute in ${ctx.dayType}", afternoon.isLocked)
                assertTrue("Evening must stay strictly locked at $minute in ${ctx.dayType}", evening.isLocked)
                assertTrue(evening.inlineMessage.contains("Unlocks at 7:30 PM"))
            }

            // At 7:30 PM and 9:00 PM, all three are unlocked in Holiday / non-school mode
            listOf(19 * 60 + 30, 21 * 60).forEach { eveningMinute ->
                assertFalse(StandardTimeWindowEngine.evaluate(StandardPeriod.MORNING, ctx, eveningMinute, earnerSchedule).isLocked)
                assertFalse(StandardTimeWindowEngine.evaluate(StandardPeriod.AFTER_SCHOOL, ctx, eveningMinute, earnerSchedule).isLocked)
                assertFalse(StandardTimeWindowEngine.evaluate(StandardPeriod.EVENING, ctx, eveningMinute, earnerSchedule).isLocked)
            }
        }
    }

    @Test
    fun repository_persistsCustomPerChildTimeWindowsAndSupportsResetToAgeDefault(): Unit = runBlocking {
        database.dao().upsertSettings(FamilySettings(familyName = "Clarke", onboarded = true).toEntity())
        val childId = repository.addChildProfile(
            name = "Alex",
            avatarColorHex = "#1A46A0",
            ageMode = ChildAgeMode.TEEN,
            morningStartMinute = 6 * 60,
            afterSchoolStartMinute = 15 * 60,
            eveningStartMinute = 21 * 60
        ).getOrThrow()

        val saved = database.dao().getChildById(childId)!!.toDomain()
        val resolved = StandardTimeWindowEngine.resolveSchedule(saved)
        assertTrue(resolved.isCustom)
        assertEquals(6 * 60, resolved.morningStartMinute)
        assertEquals(15 * 60, resolved.afterSchoolStartMinute)
        assertEquals(21 * 60, resolved.eveningStartMinute)

        // Reset back to age default (-1) -> Teen default 8:30 PM
        val resetChild = repository.updateChildTimeWindows(
            childId = childId,
            morningStartMinute = StandardTimeWindowEngine.USE_AGE_DEFAULT,
            afterSchoolStartMinute = StandardTimeWindowEngine.USE_AGE_DEFAULT,
            eveningStartMinute = StandardTimeWindowEngine.USE_AGE_DEFAULT
        ).getOrThrow()
        val resetResolved = StandardTimeWindowEngine.resolveSchedule(resetChild)
        assertFalse(resetResolved.isCustom)
        assertEquals(5 * 60, resetResolved.morningStartMinute)
        assertEquals(12 * 60, resetResolved.afterSchoolStartMinute)
        assertEquals(20 * 60 + 30, resetResolved.eveningStartMinute)
    }

    @Test
    fun engine_completedStandardRemainsUnlockedAndSummaryHandlesLockedTasks() {
        val child = ChildProfile(id = "c1", name = "Maya", ageMode = ChildAgeMode.EXPLORER.name)
        val completedEvening = DailyStandard(
            id = "std_eve_done",
            childId = "c1",
            title = "Brush teeth & bedtime routine",
            period = StandardPeriod.EVENING.name,
            completedToday = true
        )
        val incompleteEvening = completedEvening.copy(
            id = "std_eve_todo",
            completedToday = false
        )

        assertFalse(StandardTimeWindowEngine.evaluateStandard(completedEvening, holidayContext, 10 * 60, child).isLocked)
        assertTrue(StandardTimeWindowEngine.evaluateStandard(incompleteEvening, holidayContext, 10 * 60, child).isLocked)

        val lockedMsg = StandardTimeWindowEngine.summarizeLockedStandardsMessage(
            standards = listOf(incompleteEvening),
            dayCalendarContext = holidayContext,
            currentMinuteOfDay = 10 * 60,
            child = child
        )
        assertNotNull(lockedMsg)
        assertTrue(lockedMsg!!.contains("Unlocks at 6:30 PM"))

        val unlockedMsg = StandardTimeWindowEngine.summarizeLockedStandardsMessage(
            standards = listOf(incompleteEvening),
            dayCalendarContext = holidayContext,
            currentMinuteOfDay = 18 * 60 + 30,
            child = child
        )
        assertNull(unlockedMsg)
    }

    @Test
    fun homeDashboardAndDetailSheet_enforceSchoolVsHolidayTimeGatingForAgeScaledChild() {
        val child = ChildProfile(
            id = "child_clock",
            name = "Sam",
            initial = "S",
            balancePence = 500L,
            ageMode = ChildAgeMode.TEEN.name // 8:30 PM Evening/Bedtime default
        )
        val morningStd = DailyStandard(
            id = "std_morn",
            childId = child.id,
            title = "Make bed",
            period = StandardPeriod.MORNING.name,
            rewardPence = 50L,
            completedToday = false
        )
        val afterStd = DailyStandard(
            id = "std_after",
            childId = child.id,
            title = "Organise college notes",
            period = StandardPeriod.AFTER_SCHOOL.name,
            rewardPence = 50L,
            completedToday = false
        )
        val eveningStd = DailyStandard(
            id = "std_eve",
            childId = child.id,
            title = "Brush teeth & bedtime routine",
            period = StandardPeriod.EVENING.name,
            rewardPence = 50L,
            completedToday = false
        )

        var activeContext by mutableStateOf(schoolDayContext)
        var activeMinute by mutableIntStateOf(19 * 60) // 7:00 PM (still After-School/College for Teen!)
        val toggledIds = mutableListOf<String>()

        composeRule.setContent {
            val dashboard = buildDashboardData(
                child = child,
                standards = listOf(morningStd, afterStd, eveningStd),
                dayContext = activeContext,
                minuteOfDay = activeMinute
            )
            TidyPayTheme {
                HomeDashboardScreen(
                    data = dashboard,
                    canEditActiveChild = true,
                    proofStore = proofStore,
                    proofVersion = 0,
                    onProofUpdated = {},
                    onSwitchChildClick = {},
                    onParentLockClick = {},
                    onToggleStandard = { toggledIds.add(it.id) },
                    onSetStandardState = { std, _ -> toggledIds.add(std.id) },
                    onOpenDailyStandards = {},
                    onOpenCalendarHistory = {},
                    onOpenEarningsBreakdown = {},
                    onOpenEarnTab = {},
                    onSharePaydaySummary = {},
                    onSubmitSpotCheck = { _, _ -> },
                    onSubmitIssueAppeal = { _, _ -> },
                    onDismissNotice = {}
                )
            }
        }
        composeRule.waitForIdle()

        // School Mode at 7:00 PM for Teen (8:30 PM evening unlock):
        // - Morning is locked (window ended)
        // - After-School / College is STILL unlocked until 8:30 PM!
        // - Evening / Bedtime is locked with "Unlocks at 8:30 PM"
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_standard_action_${morningStd.id}"))
        composeRule.onNodeWithTag("home_standard_action_${morningStd.id}").assertIsNotEnabled()
        composeRule.onNodeWithTag("home_standard_locked_${morningStd.id}", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("Morning window ended", substring = true, useUnmergedTree = true)
            .assertIsDisplayed()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_standard_action_${afterStd.id}"))
        composeRule.onNodeWithTag("home_standard_action_${afterStd.id}").assertIsEnabled()
        composeRule.onNodeWithTag("home_standard_start_${afterStd.id}", useUnmergedTree = true)
            .assertIsDisplayed()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_standard_action_${eveningStd.id}"))
        composeRule.onNodeWithTag("home_standard_action_${eveningStd.id}").assertIsNotEnabled()
        composeRule.onNodeWithTag("home_standard_locked_${eveningStd.id}", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("Unlocks at 8:30 PM", substring = true, useUnmergedTree = true)
            .assertIsDisplayed()

        // Open HabitDetailBottomSheet on locked Evening task -> shows locked notice & disables Start button
        composeRule.onNodeWithTag("home_standard_body_${eveningStd.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("habit_detail_locked_notice", useUnmergedTree = true)
            .assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("Unlocks at 8:30 PM", substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        composeRule.onNodeWithTag("habit_detail_action_start").assertIsNotEnabled()
        composeRule.onNodeWithTag("habit_detail_open_checklist").performClick()
        composeRule.waitForIdle()

        // Switch to Holiday Mode at 7:00 PM:
        // - Morning AND After-School are BOTH unlocked!
        // - Evening stays strictly locked until 8:30 PM!
        composeRule.runOnIdle { activeContext = holidayContext }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_standard_action_${morningStd.id}"))
        composeRule.onNodeWithTag("home_standard_action_${morningStd.id}").assertIsEnabled()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_standard_action_${afterStd.id}"))
        composeRule.onNodeWithTag("home_standard_action_${afterStd.id}").assertIsEnabled()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_standard_action_${eveningStd.id}"))
        composeRule.onNodeWithTag("home_standard_action_${eveningStd.id}").assertIsNotEnabled()
        composeRule.onNodeWithText("Unlocks at 8:30 PM", substring = true, useUnmergedTree = true)
            .assertIsDisplayed()
        assertEquals(0, toggledIds.size)
    }

    @Test
    fun dailyStandardsScreen_disablesLockedEveningTaskAndBulkClaimUntilChildBedtimeWindow() {
        val child = ChildProfile(
            id = "child_std",
            name = "Leo",
            initial = "L",
            balancePence = 300L,
            ageMode = ChildAgeMode.EARNER.name // 7:30 PM Evening/Bedtime default
        )
        val morningStd = DailyStandard(
            id = "std_m1",
            childId = child.id,
            title = "Make bed",
            period = StandardPeriod.MORNING.name,
            completedToday = false
        )
        val eveningStd = DailyStandard(
            id = "std_e1",
            childId = child.id,
            title = "Brush teeth & bedtime routine",
            period = StandardPeriod.EVENING.name,
            completedToday = false
        )

        var activeMinute by mutableIntStateOf(19 * 60 + 29) // 7:29 PM in Holiday Mode
        var bulkClaimClicks = 0

        composeRule.setContent {
            val dashboard = buildDashboardData(
                child = child,
                standards = listOf(morningStd, eveningStd),
                dayContext = holidayContext,
                minuteOfDay = activeMinute
            )
            TidyPayTheme {
                DailyStandardsScreen(
                    data = dashboard,
                    canEdit = true,
                    proofStore = proofStore,
                    proofVersion = 0,
                    onProofUpdated = {},
                    onBack = {},
                    onToggleStandard = {},
                    onCompleteAllToday = { bulkClaimClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        // At 7:29 PM in Holiday Mode for Earner (7:30 PM bedtime unlock):
        // Morning checkbox enabled, Evening checkbox disabled with "Unlocks at 7:30 PM", bulk claim disabled
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("std_check_${morningStd.id}"))
        composeRule.onNodeWithTag("std_check_${morningStd.id}").assertIsEnabled()

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("std_check_${eveningStd.id}"))
        composeRule.onNodeWithTag("std_check_${eveningStd.id}").assertIsNotEnabled()
        composeRule.onNodeWithTag("std_locked_msg_${eveningStd.id}", useUnmergedTree = true)
            .assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("Unlocks at 7:30 PM", substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("standards_complete_all_button"))
        composeRule.onNodeWithTag("standards_complete_all_button").assertIsNotEnabled()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("standards_complete_all_locked_hint"))
        composeRule.onNodeWithTag("standards_complete_all_locked_hint")
            .assertIsDisplayed()
            .assertTextContains("Unlocks at 7:30 PM", substring = true)

        // Advance clock by 1 minute to 7:30 PM -> Evening task & bulk claim unlock cleanly!
        composeRule.runOnIdle { activeMinute = 19 * 60 + 30 }
        composeRule.waitForIdle()

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("std_check_${eveningStd.id}"))
        composeRule.onNodeWithTag("std_check_${eveningStd.id}").assertIsEnabled()
        composeRule.onNodeWithTag("std_locked_msg_${eveningStd.id}", useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("standards_complete_all_button"))
        composeRule.onNodeWithTag("standards_complete_all_button")
            .assertIsEnabled()
            .performClick()
        assertEquals(1, bulkClaimClicks)
    }

    @Test
    fun parentChildProfileDialog_scalesWithAgeModeAllowsCustomSteppingAndReset() {
        val child = ChildProfile(
            id = "child_edit_sched",
            name = "Ella",
            initial = "E",
            ageMode = ChildAgeMode.EARNER.name
        )
        var savedMorning = -99
        var savedAfter = -99
        var savedEvening = -99

        composeRule.setContent {
            TidyPayTheme {
                ChildProfileDialog(
                    initial = child,
                    currencySymbol = "£",
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> },
                    onSaveWithSchedule = { _, _, _, _, _, _, _, morningMin, afterMin, eveningMin ->
                        savedMorning = morningMin
                        savedAfter = afterMin
                        savedEvening = eveningMin
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Initially Age Default (Earner -> 7:30 PM)
        composeRule.onNodeWithTag("child_schedule_status_badge")
            .performScrollTo()
            .assertTextContains("Age Default")
        composeRule.onNodeWithText("7:30 PM – 12:00 AM", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()

        // Switch Experience Mode to Teen -> Evening / Bedtime live-scales to 8:30 PM while staying Age Default
        composeRule.onNodeWithTag("child_age_mode_chip_row").performScrollTo()
        composeRule.onNodeWithTag("age_mode_chip_teen").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("child_schedule_status_badge")
            .performScrollTo()
            .assertTextContains("Age Default")
        composeRule.onNodeWithText("8:30 PM – 12:00 AM", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()

        // Step Evening / Bedtime +30m -> 9:00 PM, badge flips to Custom, Reset button appears
        composeRule.onNodeWithTag("child_schedule_evening_inc").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("child_schedule_status_badge")
            .performScrollTo()
            .assertTextContains("Custom")
        composeRule.onNodeWithText("9:00 PM – 12:00 AM", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("child_schedule_reset_button").performScrollTo().assertIsDisplayed()

        // Save -> persists custom 9:00 PM (1260 min)
        composeRule.onNodeWithTag("child_profile_save_button").performClick()
        composeRule.waitForIdle()
        assertEquals(5 * 60, savedMorning)
        assertEquals(12 * 60, savedAfter)
        assertEquals(21 * 60, savedEvening)

        // Reset to Age Default -> restores 8:30 PM and persists USE_AGE_DEFAULT (-1)
        composeRule.onNodeWithTag("child_schedule_reset_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("child_schedule_status_badge")
            .performScrollTo()
            .assertTextContains("Age Default")
        composeRule.onNodeWithTag("child_profile_save_button").performClick()
        composeRule.waitForIdle()
        assertEquals(StandardTimeWindowEngine.USE_AGE_DEFAULT, savedMorning)
        assertEquals(StandardTimeWindowEngine.USE_AGE_DEFAULT, savedAfter)
        assertEquals(StandardTimeWindowEngine.USE_AGE_DEFAULT, savedEvening)
    }

    private fun buildDashboardData(
        child: ChildProfile,
        standards: List<DailyStandard>,
        dayContext: DayCalendarContext,
        minuteOfDay: Int
    ): TidyPayDashboardData {
        return TidyPayDashboardData(
            settings = FamilySettings(familyName = "Clarke", onboarded = true),
            children = listOf(child),
            activeChild = child,
            standards = standards,
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "Tu",
            todayIsoDate = dayContext.isoDate,
            isPaydayDay = false,
            dayCalendarContext = dayContext,
            currentLocalMinuteOfDay = minuteOfDay
        )
    }
}
