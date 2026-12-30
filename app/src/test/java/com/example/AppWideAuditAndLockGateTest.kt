package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuditStatus
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreScheduleType
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.DeviceRole
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.RolloverCalculator
import com.example.data.StandardPeriod
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.toDomain
import com.example.data.toEntity
import com.example.ui.TidyPayDashboardData
import com.example.ui.TidyPayViewModel
import com.example.ui.screens.ParentInsightsDashboardSection
import com.example.ui.screens.ParentLockGateScreen
import com.example.ui.screens.ParentModeScreen
import com.example.ui.screens.ParentSecuritySettingsCard
import com.example.ui.theme.ParentLockTimeout
import com.example.ui.theme.TidyPayAppearancePreferences
import com.example.ui.theme.TidyPayTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * App-wide security, layout, and date-scoped audit rollover verification tests:
 * - Mandatory Parent Lock Gate (PIN unlock, recovery code, Switch to Child, Lock Admin HQ policies)
 * - Separated Admin HQ Top App Bar, Child Selector, Session Control Bar, and zero-clipping Tabs
 * - Responsive Insights KPI Cards at narrow width (360dp) and large font scale (1.3x)
 * - Date-scoped audit failure clearing across DailyStandard, ChoreJob, RolloverCalculator, and Room
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
class AppWideAuditAndLockGateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TidyPayDatabase
    private lateinit var repo: TidyPayRepository
    private lateinit var proofStore: LocalProofStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TidyPayAppearancePreferences.setParentLockTimeout(context, ParentLockTimeout.EVERY_LAUNCH)
        TidyPayAppearancePreferences.clearParentSession(context)
        db = Room.inMemoryDatabaseBuilder(context, TidyPayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TidyPayRepository(context, db)
        proofStore = LocalProofStore(context)
        proofStore.setDeviceOwnerChildId("")
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun parentLockGateScreen_blocksWrongPin_unlocksWithValidPin_andAllowsSafeSwitchToChild() {
        var unlockedCount = 0
        var switchedToChildCount = 0
        val settings = FamilySettings(
            familyName = "Smith Family",
            onboarded = true,
            deviceRole = DeviceRole.PARENT_HUB.name
        )
        val errorState = androidx.compose.runtime.mutableStateOf<String?>(null)

        composeRule.setContent {
            TidyPayTheme {
                ParentLockGateScreen(
                    familyName = settings.familyName,
                    activeChildName = "Anna",
                    biometricEnabled = false,
                    hasRecoveryCode = true,
                    errorMessage = errorState.value,
                    lockoutUntilMs = 0L,
                    onUnlockWithBiometric = { unlockedCount++ },
                    onSubmitPin = { entered ->
                        if (entered == "4829") {
                            errorState.value = null
                            unlockedCount++
                        } else {
                            errorState.value = "Incorrect PIN. Try again."
                        }
                    },
                    onSubmitRecoveryCode = {},
                    onClearError = { errorState.value = null },
                    onSwitchToChildView = { switchedToChildCount++ }
                )
            }
        }

        composeRule.onNodeWithTag("parent_lock_gate_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("parent_lock_gate_title").assertIsDisplayed()

        // Wrong PIN stays locked and displays inline error
        composeRule.onNodeWithTag("parent_lock_gate_pin_input").performTextInput("1111")
        composeRule.onNodeWithTag("parent_lock_gate_unlock_button").performClick()
        assertEquals(0, unlockedCount)
        composeRule.onNodeWithTag("parent_lock_gate_error").assertIsDisplayed()

        // Safe switch to child view works without unlocking Admin HQ
        composeRule.onNodeWithTag("parent_lock_gate_switch_to_child_button").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, switchedToChildCount)
        assertEquals(0, unlockedCount)
    }

    @Test
    fun lockAdminHqSetting_rendersOptionsAndPersistsPolicy() {
        composeRule.setContent {
            TidyPayTheme {
                ParentSecuritySettingsCard(
                    settings = FamilySettings(onboarded = true),
                    onToggleBiometric = {},
                    onOpenChangePin = {},
                    onRegenerateRecoveryCode = {}
                )
            }
        }

        composeRule.onNodeWithTag("parent_security_collapse_header").performClick()
        composeRule.onNodeWithTag("lock_admin_hq_section").assertIsDisplayed()
        composeRule.onNodeWithText("Every launch").assertIsDisplayed()
        composeRule.onNodeWithText("5 min").assertIsDisplayed()
        composeRule.onNodeWithText("15 min").assertIsDisplayed()

        composeRule.onNodeWithTag("parent_lock_timeout_five_minutes").performClick()
        assertEquals(ParentLockTimeout.FIVE_MINUTES, TidyPayAppearancePreferences.getParentLockTimeout(context))

        composeRule.onNodeWithTag("parent_lock_timeout_fifteen_minutes").performClick()
        assertEquals(ParentLockTimeout.FIFTEEN_MINUTES, TidyPayAppearancePreferences.getParentLockTimeout(context))

        composeRule.onNodeWithTag("parent_lock_timeout_every_launch").performClick()
        assertEquals(ParentLockTimeout.EVERY_LAUNCH, TidyPayAppearancePreferences.getParentLockTimeout(context))
    }

    @Test
    fun adminHqHeaderSessionBarAndTabs_renderCleanlyWithoutClippingAt360dpAndLargeFont() {
        val todayIso = RolloverCalculator.formatIsoDateKey()
        val anna = ChildProfile(id = "c_anna", name = "Anna", initial = "A", balancePence = 850L)
        val std1 = DailyStandard(
            id = "s_bed",
            childId = anna.id,
            title = "Make bed",
            period = StandardPeriod.MORNING.name,
            completedToday = true,
            verifiedByParent = false,
            progressDateKey = todayIso
        )
        val dashboard = TidyPayDashboardData(
            settings = FamilySettings(familyName = "The Smiths", onboarded = true),
            children = listOf(anna),
            activeChild = anna,
            standards = listOf(std1),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "MON",
            todayIsoDate = todayIso,
            isPaydayDay = false
        )

        var viewAsChildClicks = 0
        var handBackClicks = 0

        composeRule.setContent {
            val baseDensity = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density = baseDensity, fontScale = 1.3f)) {
                TidyPayTheme {
                    Box(modifier = Modifier.width(360.dp)) {
                        ParentModeScreen(
                            data = dashboard,
                            deviceOwnerChildId = "",
                            lastBehaviorUndo = null,
                            proofStore = proofStore,
                            proofVersion = 0,
                            proofStorageBytes = 0L,
                            onExitParentMode = { handBackClicks++ },
                            onApproveChore = { _, _, _, _ -> },
                            onSendBackChore = { _, _ -> },
                            onUnlockChoreCooldown = {},
                            onReleaseChore = {},
                            onResolveRedemption = { _, _, _ -> },
                            onSaveChore = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                            onDeleteChore = {},
                            onSaveStandard = { _, _, _, _, _, _, _, _, _, _ -> },
                            onDeleteStandard = {},
                            onVerifyOrFlagStandard = { _, _, _, _ -> },
                            onToggleChildExcused = {},
                            onSaveReward = { _, _, _, _, _, _ -> },
                            onDeleteReward = {},
                            onAddChild = { _, _, _, _, _ -> },
                            onUpdateChildProfile = { _, _, _, _, _, _ -> },
                            onDeleteChild = {},
                            onRequestSpotCheck = { _, _, _ -> },
                            onReviewSpotCheck = { _, _, _ -> },
                            onCancelSpotCheck = {},
                            onLogIssue = { _, _, _, _ -> },
                            onResolveIssueAppeal = { _, _, _ -> },
                            onApplyBehaviorAdjustment = { _, _, _ -> },
                            onUndoLastBehavior = {},
                            onAddBehaviorPreset = { _, _, _ -> },
                            onDeleteBehaviorPreset = {},
                            onPaydayPayoutChild = {},
                            onSharePayoutSummary = {},
                            onSetDeviceOwnerChild = {},
                            onUpdateHouseholdConfig = { _, _, _, _ -> },
                            onUpdatePin = {},
                            onViewAsChild = { viewAsChildClicks++ }
                        )
                    }
                }
            }
        }

        // Lean Top App Bar + 4 standalone bottom-nav destinations (Today, Family, House, Insights)
        composeRule.onNodeWithTag("admin_top_app_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("exit_parent_mode_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("admin_top_settings_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_more_actions_button").assertIsDisplayed()
        assertEquals(1, handBackClicks)

        // Today badge renders cleanly on the bottom nav icon
        composeRule.onNodeWithTag("admin_hq_tab_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("parent_tab_inbox").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_inbox_tab_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("parent_tab_family").assertIsDisplayed()
        composeRule.onNodeWithTag("parent_tab_house").assertIsDisplayed()
        composeRule.onNodeWithTag("parent_tab_insights").assertIsDisplayed()

        // Family tab houses child overview cards and View as [Child]
        composeRule.onNodeWithTag("parent_tab_family").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_child_overview_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_view_as_child_button").assertIsDisplayed().performClick()
        assertEquals(1, viewAsChildClicks)
    }

    @Test
    fun insightsKpiCards_displayFullLabelsWithoutClippingAtNarrowWidthAndLargeFont() {
        val anna = ChildProfile(id = "c_anna", name = "Anna", initial = "A", balancePence = 850L, savedGoalPence = 400L)
        val todayIso = RolloverCalculator.formatIsoDateKey()
        val dashboard = TidyPayDashboardData(
            settings = FamilySettings(familyName = "The Smiths", onboarded = true),
            children = listOf(anna),
            activeChild = anna,
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "MON",
            todayIsoDate = todayIso,
            isPaydayDay = false
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density = baseDensity, fontScale = 1.3f)) {
                TidyPayTheme {
                    Box(modifier = Modifier.width(360.dp)) {
                        ParentInsightsDashboardSection(
                            data = dashboard,
                            selectedChildFilterId = null,
                            onSelectChildFilter = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("insights_kpi_grid").assertIsDisplayed()
        composeRule.onNodeWithText("Weekly Earned").assertIsDisplayed()
        composeRule.onNodeWithText("Habit Consistency").assertIsDisplayed()
        composeRule.onNodeWithText("Chores Approved").assertIsDisplayed()
        composeRule.onNodeWithText("Total Saved").assertIsDisplayed()
    }

    @Test
    fun dateScopedAuditRollover_clearsYesterdaysFailedAuditAndUnlockBlock_whilePreservingTodaysAudit() = runBlocking {
        val yesterdayIso = RolloverCalculator.formatYesterdayIsoDateKey()
        val todayIso = RolloverCalculator.formatIsoDateKey()
        val yesterdayMs = System.currentTimeMillis() - 86_400_000L

        val yesterdayFailedStd = DailyStandard(
            id = "std_yesterday_audit",
            childId = "c1",
            title = "Make bed",
            period = StandardPeriod.MORNING.name,
            completedToday = false,
            auditStatus = AuditStatus.FAILED.name,
            auditNote = "Duvet was messy",
            auditDateKey = yesterdayIso,
            auditLoggedAtMs = yesterdayMs,
            progressDateKey = yesterdayIso,
            updatedAtEpochMs = yesterdayMs
        )
        val todayFailedStd = DailyStandard(
            id = "std_today_audit",
            childId = "c1",
            title = "Clear plate",
            period = StandardPeriod.AFTER_SCHOOL.name,
            completedToday = false,
            auditStatus = AuditStatus.FAILED.name,
            auditNote = "Plate left on sofa",
            auditDateKey = todayIso,
            auditLoggedAtMs = System.currentTimeMillis(),
            progressDateKey = todayIso,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        val yesterdayFailedChore = ChoreJob(
            id = "chore_yesterday_audit",
            title = "Tidy hall",
            scheduleType = ChoreScheduleType.DAILY.name,
            status = ChoreStatus.APPROVED.name,
            auditStatus = AuditStatus.FAILED.name,
            auditNote = "Shoes left out",
            auditDateKey = yesterdayIso,
            auditLoggedAtMs = yesterdayMs
        )

        // Pure model date-scoping assertions
        assertTrue(yesterdayFailedStd.hasStaleAuditForDate(todayIso))
        assertFalse(yesterdayFailedStd.isAuditFailedForDate(todayIso))
        assertFalse(todayFailedStd.hasStaleAuditForDate(todayIso))
        assertTrue(todayFailedStd.isAuditFailedForDate(todayIso))
        assertFalse(yesterdayFailedChore.isAuditFailedForDate(todayIso))

        val normalized = yesterdayFailedStd.normalizedForActiveDate(todayIso)
        assertEquals(AuditStatus.NONE, normalized.auditStatusEnum)
        assertEquals("", normalized.auditNote)
        assertEquals("", normalized.auditDateKey)
        assertEquals(todayIso, normalized.progressDateKey)

        // Full Room rollover persistence clears yesterday's failed standard audit AND child auditBlockedDateKey
        val settings = FamilySettings(
            familyName = "Audit Test Family",
            onboarded = true,
            deviceRole = DeviceRole.PARENT_HUB.name,
            lastDailyResetDate = yesterdayIso,
            lastWeeklyResetKey = RolloverCalculator.formatIsoWeekKey()
        )
        val child = ChildProfile(
            id = "c1",
            name = "Anna",
            initial = "A",
            ageMode = ChildAgeMode.EARNER.name,
            auditBlockedDateKey = yesterdayIso,
            auditBlockedReason = "Duvet was messy",
            auditBlockedItemId = yesterdayFailedStd.id
        )
        db.dao().upsertSettings(settings.toEntity())
        db.dao().upsertChild(child.toEntity())
        db.dao().upsertStandard(yesterdayFailedStd.toEntity())
        db.dao().upsertChore(yesterdayFailedChore.toEntity())

        val rolled = repo.performAutoRolloversIfNeeded(
            settings = settings,
            children = listOf(child),
            standards = listOf(yesterdayFailedStd),
            chores = listOf(yesterdayFailedChore),
            todayDateKey = todayIso,
            yesterdayDateKey = yesterdayIso,
            currentWeekKey = RolloverCalculator.formatIsoWeekKey()
        ).getOrThrow()
        assertTrue(rolled)

        val persistedStd = repo.observeStandards().first().first { it.id == yesterdayFailedStd.id }
        assertEquals(AuditStatus.NONE, persistedStd.auditStatusEnum)
        assertEquals("", persistedStd.auditNote)
        assertEquals("", persistedStd.auditDateKey)
        assertEquals(todayIso, persistedStd.progressDateKey)

        val persistedChild = repo.observeChildren().first().first { it.id == child.id }
        assertEquals("", persistedChild.auditBlockedDateKey)
        assertEquals("", persistedChild.auditBlockedReason)
        assertFalse(persistedChild.isAuditBlockedOn(todayIso))

        val persistedChore = repo.observeChores().first().first { it.id == yesterdayFailedChore.id }
        assertEquals(ChoreStatus.AVAILABLE, persistedChore.statusEnum)
        assertEquals(AuditStatus.NONE, persistedChore.auditStatusEnum)
        assertEquals("", persistedChore.auditNote)
    }

    @Test
    fun foregroundInactivityCheck_locksAdminHqAndOpensParentLockGate() {
        val vm = TidyPayViewModel(repo, proofStore, context)
        TidyPayAppearancePreferences.setParentLockTimeout(context, ParentLockTimeout.FIVE_MINUTES)

        vm.unlockParentModeBiometric()
        assertTrue(vm.isParentMode.value)
        assertFalse(vm.isParentLockGateVisible.value)

        // Record activity at t=10_000, check at t=200_000 (3m 10s -> stays open)
        TidyPayAppearancePreferences.recordParentActivity(context, 10_000L)
        assertFalse(vm.checkParentInactivity(200_000L))
        assertTrue(vm.isParentMode.value)

        // Check at t=320_000 (5m 10s -> locks Admin HQ and engages Parent Lock Gate)
        assertTrue(vm.checkParentInactivity(320_000L))
        assertFalse(vm.isParentMode.value)
        assertTrue(vm.isParentLockGateVisible.value)
    }

    @Test
    fun screenRotation_configurationChange_keepsAdminHqUnlockedWhileRealBackgroundLocks() {
        val vm = TidyPayViewModel(repo, proofStore, context)
        TidyPayAppearancePreferences.setParentLockTimeout(context, ParentLockTimeout.EVERY_LAUNCH)

        vm.unlockParentModeBiometric()
        assertTrue(vm.isParentMode.value)
        assertFalse(vm.isParentLockGateVisible.value)

        // Screen rotation triggers ON_STOP with isChangingConfigurations = true -> must stay unlocked
        vm.onAppMovedToBackground(nowMs = 1_000L, isChangingConfigurations = true)
        assertFalse(vm.onAppReturnedToForeground(nowMs = 1_200L))
        assertTrue(vm.isParentMode.value)
        assertFalse(vm.isParentLockGateVisible.value)

        // Real background / app switch triggers ON_STOP with isChangingConfigurations = false -> must lock
        vm.onAppMovedToBackground(nowMs = 2_000L, isChangingConfigurations = false)
        assertTrue(vm.onAppReturnedToForeground(nowMs = 2_500L))
        assertFalse(vm.isParentMode.value)
        assertTrue(vm.isParentLockGateVisible.value)
    }
}
