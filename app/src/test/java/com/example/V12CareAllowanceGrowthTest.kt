package com.example

import android.content.Context
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.CareAndGrowthEngine
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.FamilyGoalAndAllowanceEngine
import com.example.data.FamilySettings
import com.example.data.GroundedDurationPreset
import com.example.data.LocalProofStore
import com.example.data.RewardCategory
import com.example.data.RewardItem
import com.example.data.RolloverCalculator
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.VaultSnapshot
import com.example.data.VaultSnapshotSerializer
import com.example.data.WalletTransaction
import com.example.data.toDomain
import com.example.data.toEntity
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.ParentInsightsCareAndGrowthCard
import com.example.ui.components.SavingsGrowthSimulatorCard
import com.example.ui.screens.AllowancePackSettingsCard
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.StandardsHistorySheet
import com.example.ui.screens.WalletAndShopScreen
import com.example.ui.theme.TidyPayTheme
import java.util.Calendar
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class V12CareAllowanceGrowthTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TidyPayDatabase
    private lateinit var repo: TidyPayRepository

    @Before
    fun setUp(): Unit = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = TidyPayDatabase.getInstance(context)
        repo = TidyPayRepository(context)
        repo.resetAllFamilyData()
    }

    @After
    fun tearDown(): Unit = runBlocking {
        repo.resetAllFamilyData()
    }

    @Test
    fun vaultSnapshot_roundTripsAllV12ChildFields() {
        val originalChild = ChildProfile(
            id = "child_v12",
            name = "Maya",
            initial = "M",
            balancePence = 1200L,
            savedGoalPence = 2500L,
            excusedToday = true,
            sickFreezeUntilIsoDate = "2026-12-28",
            excusedDateKeys = listOf("2026-12-26", "2026-12-27", "2026-12-28"),
            groundedUntilEpochMs = 1_900_000_000_000L,
            groundedReason = "Screen-Time Break",
            groundedLockRewards = true,
            groundedLockScreenTime = false,
            customWeeklyAllowancePence = 750L
        )
        val snapshot = VaultSnapshot(
            settings = FamilySettings(familyName = "Patel", onboarded = true),
            children = listOf(originalChild),
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )
        val json = VaultSnapshotSerializer.toJson(snapshot)
        val restored = VaultSnapshotSerializer.fromJson(json).getOrThrow()
        val restoredChild = restored.children.single()

        assertEquals("2026-12-28", restoredChild.sickFreezeUntilIsoDate)
        assertEquals(listOf("2026-12-26", "2026-12-27", "2026-12-28"), restoredChild.excusedDateKeys)
        assertEquals(1_900_000_000_000L, restoredChild.groundedUntilEpochMs)
        assertEquals("Screen-Time Break", restoredChild.groundedReason)
        assertTrue(restoredChild.groundedLockRewards)
        assertFalse(restoredChild.groundedLockScreenTime)
        assertEquals(750L, restoredChild.customWeeklyAllowancePence)
    }

    @Test
    fun sickDayMultiDayFreeze_preservesStreakAcrossRolloverAndHistorySheet(): Unit = runBlocking {
        val now = System.currentTimeMillis()
        val todayIso = RolloverCalculator.formatIsoDateKey(now)
        val todayDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        val child = ChildProfile(
            id = "child_sick",
            name = "Leo",
            initial = "L",
            currentStreakDays = 4L,
            createdAtEpochMs = now
        )
        db.dao().upsertSettings(FamilySettings(onboarded = true, lastDailyResetDate = todayIso, lastWeeklyResetKey = "2026-W52").toEntity())
        db.dao().upsertChild(child.toEntity())

        val updated = repo.setChildSickFreeze(
            childId = child.id,
            days = 3,
            todayDayCode = "Sa",
            todayIso = todayIso
        ).getOrThrow()

        assertTrue(updated.excusedToday)
        assertEquals(3, updated.excusedDateKeys.size)
        assertTrue(updated.isSickFrozenOn(todayIso))

        // Rollover into day 2 of the 3-day freeze must preserve streak and keep excusedToday = true
        val day2Iso = updated.excusedDateKeys[1]
        val plan = RolloverCalculator.computeRolloverPlan(
            settings = FamilySettings(lastDailyResetDate = todayIso, lastWeeklyResetKey = "2026-W52"),
            children = listOf(updated),
            standards = emptyList(),
            chores = emptyList(),
            todayDateKey = day2Iso,
            yesterdayDateKey = todayIso,
            currentWeekKey = "2026-W52"
        )
        val rolloverUpdate = plan.childUpdates[child.id]
        if (rolloverUpdate != null) {
            assertTrue(rolloverUpdate.excusedToday)
            assertTrue(rolloverUpdate.currentStreakDays >= 4L)
        }

        // StandardsHistorySheet renders today as sky-blue sick frozen and keeps Missed = 0 days
        composeRule.setContent {
            TidyPayTheme {
                StandardsHistorySheet(
                    child = updated,
                    transactions = emptyList(),
                    currencySymbol = "£",
                    householdCreatedAtEpochMs = now,
                    todayIsoDate = todayIso,
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("history_day_sick_$todayDay").performScrollTo().assertIsDisplayed()
        composeRule.onNode(
            hasTestTag("history_stat_missed") and hasAnyDescendant(hasText("0 days"))
        ).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun groundedMode_blocksRewardsAndScreenTimeInRepository_andAutoLiftsWhenExpired(): Unit = runBlocking {
        val now = System.currentTimeMillis()
        val child = ChildProfile(
            id = "child_grounded",
            name = "Sam",
            initial = "S",
            balancePence = 1500L,
            pointsBalance = 1500L,
            savedGoalPence = 800L,
            screenTimeBankMinutes = 60L
        )
        val reward = RewardItem(
            id = "rew_1",
            title = "30m Gaming",
            category = RewardCategory.SCREEN_TIME.name,
            costPence = 300L,
            active = true
        )
        db.dao().upsertSettings(FamilySettings(onboarded = true).toEntity())
        db.dao().upsertChild(child.toEntity())
        db.dao().upsertReward(reward.toEntity())

        // Activate Grounded Mode for 24h
        val untilFuture = CareAndGrowthEngine.computeGroundedUntilEpochMs(GroundedDurationPreset.HOURS_24, now)
        repo.setChildGroundedMode(
            childId = child.id,
            untilEpochMs = untilFuture,
            reason = "Homework Catch-Up",
            lockRewards = true,
            lockScreenTime = true
        ).getOrThrow()

        // Redeem Reward & Start Screen Time MUST be rejected while balance & savings stay untouched
        val redeemRes = repo.redeemReward(child, reward, 100L)
        assertTrue(redeemRes.isFailure)
        val screenRes = repo.startScreenTimeSession(child.id, 30L, "Tablet")
        assertTrue(screenRes.isFailure)

        val afterBlocked = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(1500L, afterBlocked.balancePence)
        assertEquals(800L, afterBlocked.savedGoalPence)

        // Simulate timer expiring -> clearExpiredGroundedStates lifts Grounded Mode cleanly
        val cleared = repo.clearExpiredGroundedStates(nowMs = untilFuture + 1_000L).getOrThrow()
        assertEquals(1, cleared)
        val liftedChild = db.dao().getChildById(child.id)!!.toDomain()
        assertFalse(liftedChild.isGroundedActive(untilFuture + 1_000L))

        // Redemption now succeeds
        val retryRes = repo.redeemReward(liftedChild, reward, 100L)
        assertTrue(retryRes.isSuccess)
    }

    @Test
    fun groundedAndSickBanners_renderCalmlyOnChildHome() {
        val now = System.currentTimeMillis()
        val todayIso = RolloverCalculator.formatIsoDateKey(now)
        val child = ChildProfile(
            id = "c1",
            name = "Aria",
            initial = "A",
            balancePence = 1000L,
            excusedToday = true,
            sickFreezeUntilIsoDate = todayIso,
            excusedDateKeys = listOf(todayIso),
            groundedUntilEpochMs = now + 3_600_000L,
            groundedReason = "Behaviour Reset",
            groundedLockRewards = true,
            groundedLockScreenTime = true
        )
        val reward = RewardItem(
            id = "rew_lock",
            title = "Movie Night",
            category = RewardCategory.OUTINGS.name,
            costPence = 500L,
            active = true
        )
        val data = TidyPayDashboardData(
            settings = FamilySettings(familyName = "Jones", onboarded = true),
            children = listOf(child),
            activeChild = child,
            standards = emptyList(),
            chores = emptyList(),
            rewards = listOf(reward),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayIsoDate = todayIso,
            todayDayCode = "Sa",
            isPaydayDay = false
        )

        composeRule.setContent {
            TidyPayTheme {
                HomeDashboardScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = LocalProofStore(context),
                    proofVersion = 0,
                    onProofUpdated = {},
                    onSwitchChildClick = {},
                    onParentLockClick = {},
                    onToggleStandard = {},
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
        composeRule.onNodeWithTag("home_sick_freeze_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("home_grounded_banner").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun rewardsTab_showsGroundedBannerAndDisablesRedeemButton() {
        val now = System.currentTimeMillis()
        val child = ChildProfile(
            id = "c2",
            name = "Noah",
            initial = "N",
            balancePence = 1000L,
            groundedUntilEpochMs = now + 3_600_000L,
            groundedReason = "Screen-Time Break",
            groundedLockRewards = true,
            groundedLockScreenTime = true
        )
        val reward = RewardItem(
            id = "rew_grounded",
            title = "Extra Game Time",
            category = RewardCategory.SCREEN_TIME.name,
            costPence = 400L,
            active = true
        )
        val data = TidyPayDashboardData(
            settings = FamilySettings(familyName = "Jones", onboarded = true),
            children = listOf(child),
            activeChild = child,
            standards = emptyList(),
            chores = emptyList(),
            rewards = listOf(reward),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayIsoDate = RolloverCalculator.formatIsoDateKey(now),
            todayDayCode = "Sa",
            isPaydayDay = false
        )

        composeRule.setContent {
            TidyPayTheme {
                WalletAndShopScreen(
                    data = data,
                    canEditActiveChild = true,
                    initialSegment = 0,
                    onRedeemReward = {},
                    onRequestCashoutOrVoucher = { _, _ -> },
                    onTransferVault = {},
                    onUpdateSavingsGoal = { _, _ -> },
                    onOpenParentMode = {}
                )
            }
        }
        composeRule.onNodeWithTag("rewards_grounded_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_list").performScrollToNode(hasTestTag("reward_card_rew_grounded"))
        composeRule.onNodeWithTag("redeem_reward_rew_grounded").assertIsNotEnabled()
    }

    @Test
    fun perChildCustomWeeklyAllowance_overridesHouseholdDefaultInEngineAndUi() {
        val settings = FamilySettings(
            allowanceEnabled = true,
            weeklyAllowancePence = 500L,
            allowanceRequiresStandards = false,
            streakBonusPence = 0L
        )
        val junior = ChildProfile(id = "kid_1", name = "Milo", customWeeklyAllowancePence = 300L)
        val earner = ChildProfile(id = "kid_2", name = "Chloe", customWeeklyAllowancePence = -1L)
        val teen = ChildProfile(id = "kid_3", name = "Lucas", customWeeklyAllowancePence = 1000L)

        val decisions = FamilyGoalAndAllowanceEngine.computeWeeklyAllowanceDecisions(
            settings = settings,
            children = listOf(junior, earner, teen)
        ).associateBy { it.childId }

        assertEquals(300L, decisions["kid_1"]!!.baseAllowancePence)
        assertEquals(500L, decisions["kid_2"]!!.baseAllowancePence)
        assertEquals(1000L, decisions["kid_3"]!!.baseAllowancePence)

        composeRule.setContent {
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    AllowancePackSettingsCard(
                        settings = settings,
                        children = listOf(junior, earner, teen),
                        onSaveAllowance = { _, _, _, _ -> },
                        onDistributeNow = {},
                        onSetChildCustomAllowance = { _, _ -> }
                    )
                }
            }
        }
        composeRule.onNodeWithTag("per_child_allowance_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("child_allowance_row_kid_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("child_allowance_row_kid_3").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun savingsGrowthSimulator_andParentInsightsCareAndGrowth_computeAndRenderAccurately() {
        val projection = CareAndGrowthEngine.computeSavingsGrowthProjection(
            currentVaultPence = 1000L,
            weeklyDepositPence = 200L,
            interestRateBps = 500, // 5% weekly
            parentMatchPercent = 50, // 50% match
            weeks = 12
        )
        assertEquals(13, projection.points.size)
        assertEquals(3400L, projection.endPrincipalPence) // £10 + 12 * £2 = £34
        assertEquals(1200L, projection.endParentMatchPence) // 12 * £1 = £12
        assertTrue(projection.endInterestPence > 0L)
        assertEquals(
            projection.endPrincipalPence + projection.endInterestPence + projection.endParentMatchPence,
            projection.endTotalPence
        )

        val now = System.currentTimeMillis()
        val todayIso = RolloverCalculator.formatIsoDateKey(now)
        val child = ChildProfile(
            id = "c_analytics",
            name = "Zoe",
            excusedToday = true,
            excusedDateKeys = listOf(todayIso),
            groundedUntilEpochMs = now + 7_200_000L,
            customWeeklyAllowancePence = 600L
        )
        val txs = listOf(
            WalletTransaction(
                id = "t1",
                childId = child.id,
                childName = child.name,
                title = "Weekly Allowance",
                type = TransactionType.WEEKLY_ALLOWANCE.name,
                amountPence = 600L,
                status = TransactionStatus.COMPLETED.name,
                createdAtEpochMs = now
            ),
            WalletTransaction(
                id = "t2",
                childId = child.id,
                childName = child.name,
                title = "Tidy Room",
                type = TransactionType.EARN_CHORE.name,
                amountPence = 250L,
                status = TransactionStatus.COMPLETED.name,
                createdAtEpochMs = now
            ),
            WalletTransaction(
                id = "t3",
                childId = child.id,
                childName = child.name,
                title = "Parent Match",
                type = TransactionType.PARENT_MATCH.name,
                amountPence = 150L,
                status = TransactionStatus.COMPLETED.name,
                createdAtEpochMs = now
            )
        )
        val summary = CareAndGrowthEngine.computeMonthlyCareAndGrowthSummary(
            children = listOf(child),
            transactions = txs,
            nowMs = now
        )
        assertEquals(600L, summary.baseAllowancePence)
        assertEquals(250L, summary.choresAndStandardsPence)
        assertEquals(150L, summary.interestAndMatchPence)
        assertEquals(1000L, summary.totalInflowPence)
        assertEquals(1, summary.sickDaysProtectedCount)
        assertEquals(1, summary.activeGroundedCount)
        assertEquals(1, summary.perChildOverridesCount)

        composeRule.setContent {
            TidyPayTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    SavingsGrowthSimulatorCard(
                        currentVaultPence = 1000L,
                        interestRateBps = 500,
                        parentMatchPercent = 50,
                        currencySymbol = "£",
                        ageMode = ChildAgeMode.EARNER
                    )
                    ParentInsightsCareAndGrowthCard(
                        summary = summary,
                        currencySymbol = "£"
                    )
                }
            }
        }
        composeRule.onNodeWithTag("savings_growth_simulator_card").assertIsDisplayed()
        composeRule.onNodeWithTag("growth_sim_deposit_500").performScrollTo().performClick()
        composeRule.onNodeWithTag("parent_insights_care_growth_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Allowance, Growth & Care").performScrollTo().assertIsDisplayed()
    }
}
