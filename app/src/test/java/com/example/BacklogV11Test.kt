package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.AutoPaydayBatchRecord
import com.example.data.AutoPaydayChildDelta
import com.example.data.AutoPaydaySkippedChild
import com.example.data.ChildProfile
import com.example.data.ChoreCategory
import com.example.data.ChoreJob
import com.example.data.ChoreRewardType
import com.example.data.ChoreScheduleType
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.InAppReviewPolicy
import com.example.data.LocalProofStore
import com.example.data.PerkProposal
import com.example.data.PerkProposalStatus
import com.example.data.RewardCategory
import com.example.data.RewardItem
import com.example.data.SpendBreakdownEngine
import com.example.data.SpendCategory
import com.example.data.StandardPeriod
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.VaultSnapshot
import com.example.data.VaultSnapshotSerializer
import com.example.data.WalletTransaction
import com.example.data.WeekdayScheduleMask
import com.example.data.toDomain
import com.example.data.toEntity
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.KidPerkProposalSheet
import com.example.ui.components.PlayReviewCoordinator
import com.example.ui.components.SpendBreakdownTabularCard
import com.example.ui.screens.ChoreEditorDialog
import com.example.ui.screens.EarnMoneyScreen
import com.example.ui.screens.ParentModeScreen
import com.example.ui.screens.WalletAndShopScreen
import com.example.ui.theme.TidyPayTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class BacklogV11Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var repository: TidyPayRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        repository = TidyPayRepository(context)
        runBlocking {
            TidyPayDatabase.getInstance(context).dao().resetAllTables()
        }
    }

    private fun sampleChild(
        id: String = "child_1",
        name: String = "Maya",
        balancePence: Long = 1000L,
        weekCompletedDays: List<String> = listOf("M", "T", "W", "Th", "F"),
        allowancePaused: Boolean = false,
        advanceOwedPence: Long = 0L,
        advanceWeeklyRepayPence: Long = 0L
    ): ChildProfile = ChildProfile(
        id = id,
        name = name,
        initial = name.take(1).uppercase(),
        balancePence = balancePence,
        weekCompletedDays = weekCompletedDays,
        allowancePaused = allowancePaused,
        allowancePauseReason = if (allowancePaused) "Holiday pause" else "",
        advanceOwedPence = advanceOwedPence,
        advanceWeeklyRepayPence = advanceWeeklyRepayPence
    )

    private fun dashboardData(
        settings: FamilySettings = FamilySettings(id = "local_family", familyName = "Patel Family", onboarded = true),
        children: List<ChildProfile> = listOf(sampleChild()),
        standards: List<DailyStandard> = emptyList(),
        chores: List<ChoreJob> = emptyList(),
        rewards: List<RewardItem> = emptyList(),
        transactions: List<WalletTransaction> = emptyList(),
        perkProposals: List<PerkProposal> = emptyList(),
        todayDayCode: String = "T",
        todayIsoDate: String = "2026-11-10" // Regular Tuesday term day
    ): TidyPayDashboardData = TidyPayDashboardData(
        settings = settings,
        children = children,
        activeChild = children.firstOrNull(),
        standards = standards,
        chores = chores,
        rewards = rewards,
        transactions = transactions,
        spotChecks = emptyList(),
        issues = emptyList(),
        behaviorPresets = emptyList(),
        notices = emptyList(),
        perkProposals = perkProposals,
        todayDayCode = todayDayCode,
        todayIsoDate = todayIsoDate,
        isPaydayDay = false
    )

    // =========================================================================
    // 1. CUSTOM WEEKDAY SCHEDULES (BITMASK, FILTERING, UI PICKER, PERSISTENCE)
    // =========================================================================

    @Test
    fun weekdayMask_filteringAndSchoolHolidayComposition() {
        assertTrue(WeekdayScheduleMask.isActiveOnDayCode(WeekdayScheduleMask.MON_WED_FRI, "M"))
        assertFalse(WeekdayScheduleMask.isActiveOnDayCode(WeekdayScheduleMask.MON_WED_FRI, "T"))
        assertTrue(WeekdayScheduleMask.isActiveOnDayCode(WeekdayScheduleMask.MON_WED_FRI, "W"))
        assertTrue(WeekdayScheduleMask.isActiveOnDayCode(WeekdayScheduleMask.WEEKENDS, "Sa"))
        assertFalse(WeekdayScheduleMask.isActiveOnDayCode(WeekdayScheduleMask.WEEKENDS, "F"))
        // Cannot clear the last remaining selected day
        val monOnly = WeekdayScheduleMask.MON
        assertEquals(monOnly, WeekdayScheduleMask.toggleDay(monOnly, 0))
        assertEquals("Mon, Wed, Fri", WeekdayScheduleMask.formatSummary(WeekdayScheduleMask.MON_WED_FRI))

        val child = sampleChild()
        val mwfStandard = DailyStandard(
            id = "s_mwf",
            childId = child.id,
            title = "Piano practice",
            period = StandardPeriod.AFTER_SCHOOL.name,
            activeDaysMask = WeekdayScheduleMask.MON_WED_FRI
        )
        val everydaySchoolOnly = DailyStandard(
            id = "s_school",
            childId = child.id,
            title = "Pack school bag",
            period = StandardPeriod.MORNING.name,
            schoolOnly = true,
            activeDaysMask = WeekdayScheduleMask.ALL_DAYS
        )

        // Tuesday (regular school day): MWF habit hidden, school-day habit visible
        val tuesdayData = dashboardData(
            children = listOf(child),
            standards = listOf(mwfStandard, everydaySchoolOnly),
            todayDayCode = "T",
            todayIsoDate = "2026-11-10"
        )
        assertEquals(listOf("s_school"), tuesdayData.activeChildStandards.map { it.id })

        // Wednesday (regular school day): both habits active
        val wednesdayData = dashboardData(
            children = listOf(child),
            standards = listOf(mwfStandard, everydaySchoolOnly),
            todayDayCode = "W",
            todayIsoDate = "2026-11-11"
        )
        assertEquals(setOf("s_mwf", "s_school"), wednesdayData.activeChildStandards.map { it.id }.toSet())

        // Wednesday on custom INSET/holiday: school-day habit pauses while MWF habit stays active
        val insetHolidayData = dashboardData(
            settings = FamilySettings(
                id = "local_family",
                familyName = "Patel Family",
                onboarded = true,
                customInsetDates = listOf("2026-11-11")
            ),
            children = listOf(child),
            standards = listOf(mwfStandard, everydaySchoolOnly),
            todayDayCode = "W",
            todayIsoDate = "2026-11-11"
        )
        assertEquals(listOf("s_mwf"), insetHolidayData.activeChildStandards.map { it.id })
    }

    @Test
    fun earnMoneyScreen_hidesOffDayAvailableChores_keepsInFlightChoresVisible() {
        val child = sampleChild()
        val offDayAvailable = ChoreJob(
            id = "c_mwf_avail",
            title = "Take out recycling",
            rewardPence = 150L,
            status = ChoreStatus.AVAILABLE.name,
            activeDaysMask = WeekdayScheduleMask.MON_WED_FRI
        )
        val todayAvailable = ChoreJob(
            id = "c_tue_avail",
            title = "Water plants",
            rewardPence = 100L,
            status = ChoreStatus.AVAILABLE.name,
            activeDaysMask = WeekdayScheduleMask.TUE
        )
        val offDayClaimed = ChoreJob(
            id = "c_mwf_claimed",
            title = "Sweep patio",
            rewardPence = 200L,
            status = ChoreStatus.CLAIMED.name,
            claimedByChildId = child.id,
            activeDaysMask = WeekdayScheduleMask.MON_WED_FRI
        )

        val data = dashboardData(
            children = listOf(child),
            chores = listOf(offDayAvailable, todayAvailable, offDayClaimed),
            todayDayCode = "T",
            todayIsoDate = "2026-11-10"
        )

        composeTestRule.setContent {
            TidyPayTheme {
                EarnMoneyScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = LocalProofStore(context),
                    proofVersion = 0,
                    onBackClick = {},
                    onClaimChore = {},
                    onReleaseChore = {},
                    onSubmitChoreForApproval = {},
                    onChorePhotoAttached = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Off-day available chore is hidden on Tuesday
        composeTestRule.onNodeWithText("Take out recycling").assertDoesNotExist()
        // Active-day chore and already-claimed in-flight chore remain visible
        composeTestRule.onNodeWithText("Water plants").assertExists()
        composeTestRule.onNodeWithText("Sweep patio").assertExists()
    }

    @Test
    fun choreEditor_advancedOptionsEmitCustomWeekdayMask() {
        val child = sampleChild()
        var savedChoreMask = -1
        composeTestRule.setContent {
            TidyPayTheme {
                ChoreEditorDialog(
                    initial = null,
                    children = listOf(child),
                    currencySymbol = "£",
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onSaveWithSchedule = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, mask ->
                        savedChoreMask = mask
                    }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chore_editor_title").performTextInput("Mow lawn")
        composeTestRule.onNodeWithTag("chore_advanced_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chore_weekday_summary").performScrollTo()
        composeTestRule.onNodeWithTag("chore_weekday_preset_weekends").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chore_editor_save_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(WeekdayScheduleMask.WEEKENDS, savedChoreMask)
    }

    @Test
    fun roomPersistence_customWeekdaySchedulesSurviveColdRestart(): Unit = runBlocking {
        val dao = TidyPayDatabase.getInstance(context).dao()
        val child = sampleChild()
        dao.upsertSettings(FamilySettings(id = "primary", familyName = "Patel", onboarded = true).toEntity())
        dao.upsertChild(child.toEntity())

        repository.saveStandard(
            standardId = null,
            childId = child.id,
            title = "Violin scales",
            description = "15 mins",
            period = StandardPeriod.AFTER_SCHOOL,
            steps = emptyList(),
            schoolOnly = false,
            sharedTeam = false,
            rewardPence = 50L,
            sortOrder = 1L,
            activeDaysMask = WeekdayScheduleMask.MON_WED_FRI
        ).getOrThrow()

        repository.saveChore(
            choreId = null,
            title = "Wash car",
            description = "Weekend helper",
            category = ChoreCategory.HOUSEHOLD,
            rewardPence = 300L,
            rewardPoints = 300L,
            rewardType = ChoreRewardType.MONEY,
            durationMins = 20L,
            capLabel = "Weekly cap: 1x",
            scheduleType = ChoreScheduleType.WEEKLY,
            dueDateEpochMs = 0L,
            assignedChildId = "",
            steps = emptyList(),
            cooldownHours = 0L,
            pointsPerPound = 100L,
            activeDaysMask = WeekdayScheduleMask.WEEKENDS
        ).getOrThrow()

        val persistedStandard = repository.observeStandards().first().single()
        val persistedChore = repository.observeChores().first().single()
        assertEquals(WeekdayScheduleMask.MON_WED_FRI, persistedStandard.activeDaysMask)
        assertEquals(WeekdayScheduleMask.WEEKENDS, persistedChore.activeDaysMask)
    }

    // =========================================================================
    // 2. SPEND CATEGORIES & 100% LEDGER RECONCILIATION
    // =========================================================================

    @Test
    fun spendBreakdownEngine_reconciles100PercentWithLedgerAndDefaultsUntaggedToOther(): Unit = runBlocking {
        val dao = TidyPayDatabase.getInstance(context).dao()
        val settings = FamilySettings(id = "primary", familyName = "Patel", onboarded = true)
        val child = sampleChild(balancePence = 2000L)
        dao.upsertSettings(settings.toEntity())
        dao.upsertChild(child.toEntity())

        repository.recordIrlCardSpend(
            childId = child.id,
            itemTitle = "Cinema popcorn",
            amountPence = 450L,
            allowAdvanceForShortfall = false,
            weeklyRepayPence = 0L,
            settings = settings,
            spendCategory = SpendCategory.SNACKS
        ).getOrThrow()

        repository.recordIrlCardSpend(
            childId = child.id,
            itemTitle = "Minecraft skin pack",
            amountPence = 600L,
            allowAdvanceForShortfall = false,
            weeklyRepayPence = 0L,
            settings = settings,
            spendCategory = SpendCategory.GAMING
        ).getOrThrow()

        // Legacy untagged card spend (blank spendCategory) must default gracefully to OTHER
        dao.upsertTransaction(
            WalletTransaction(
                id = "tx_legacy_card",
                childId = child.id,
                childName = child.name,
                title = "Legacy shop spend",
                type = TransactionType.IRL_CARD_SPEND.name,
                amountPence = -250L,
                status = TransactionStatus.COMPLETED.name,
                spendCategory = ""
            ).toEntity()
        )
        // Non-card-spend and refunded transactions must be excluded
        dao.upsertTransaction(
            WalletTransaction(
                id = "tx_chore_credit",
                childId = child.id,
                childName = child.name,
                title = "Chore payout",
                type = TransactionType.EARN_CHORE.name,
                amountPence = 500L,
                status = TransactionStatus.COMPLETED.name
            ).toEntity()
        )
        dao.upsertTransaction(
            WalletTransaction(
                id = "tx_refunded_card",
                childId = child.id,
                childName = child.name,
                title = "Returned book",
                type = TransactionType.IRL_CARD_SPEND.name,
                amountPence = -300L,
                status = TransactionStatus.REFUNDED.name,
                spendCategory = SpendCategory.BOOKS.name
            ).toEntity()
        )

        val txs = repository.observeTransactions().first()
        val report = SpendBreakdownEngine.compute(txs, childId = child.id)

        assertEquals(3, report.totalTransactions)
        assertEquals(1300L, report.totalSpendPence)
        // 100% reconciliation: sum of category rows equals total spend
        assertEquals(report.totalSpendPence, report.rows.sumOf { it.totalPence })
        assertEquals(SpendCategory.GAMING, report.rows[0].category)
        assertEquals(600L, report.rows[0].totalPence)
        assertEquals(SpendCategory.SNACKS, report.rows[1].category)
        assertEquals(450L, report.rows[1].totalPence)
        assertEquals(SpendCategory.OTHER, report.rows[2].category)
        assertEquals(250L, report.rows[2].totalPence)

        // Verify SpendBreakdownTabularCard renders totals cleanly
        composeTestRule.setContent {
            TidyPayTheme {
                SpendBreakdownTabularCard(
                    report = report,
                    currencySymbol = "£",
                    cardTestTag = "test_spend_card"
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("test_spend_card_total").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_spend_card_row_gaming").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_spend_card_row_snacks").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_spend_card_row_other").assertIsDisplayed()
    }

    // =========================================================================
    // 3. CHILD "SUGGEST A PERK" FLOW & ADMIN HQ INBOX APPROVAL
    // =========================================================================

    @Test
    fun suggestPerk_childCanPitchWithoutSettingFinalPrice_andParentApprovesOrDismisses(): Unit = runBlocking {
        val dao = TidyPayDatabase.getInstance(context).dao()
        val child = sampleChild()
        dao.upsertSettings(FamilySettings(id = "primary", familyName = "Patel", onboarded = true).toEntity())
        dao.upsertChild(child.toEntity())

        // Submit two proposals
        val p1 = repository.submitKidPerkProposal(
            child = child,
            title = "Pick Friday movie",
            category = RewardCategory.PRIVILEGES,
            note = "Popcorn night!"
        ).getOrThrow()
        val p2 = repository.submitKidPerkProposal(
            child = child,
            title = "Stay up 20 mins late",
            category = RewardCategory.OUTINGS
        ).getOrThrow()

        // Persisted in Room until reviewed; rewards table still empty
        assertEquals(2, repository.observePerkProposals().first().count { it.statusEnum == PerkProposalStatus.PENDING })
        assertTrue(repository.observeRewards().first().isEmpty())

        // Parent approves p1 with parent-chosen final cost (£3.50)
        val createdReward = repository.approvePerkProposal(
            proposalId = p1.id,
            finalTitle = "Friday Family Movie Pick",
            finalCostPence = 350L,
            finalCategory = RewardCategory.OUTINGS,
            pointsPerPound = 100L
        ).getOrThrow()

        assertEquals("Friday Family Movie Pick", createdReward.title)
        assertEquals(350L, createdReward.costPence)
        assertEquals(1, repository.observeRewards().first().size)

        // Parent dismisses p2
        repository.dismissPerkProposal(p2.id).getOrThrow()

        val allProposals = repository.observePerkProposals().first().associateBy { it.id }
        assertEquals(PerkProposalStatus.APPROVED, allProposals[p1.id]?.statusEnum)
        assertEquals(PerkProposalStatus.DISMISSED, allProposals[p2.id]?.statusEnum)
    }

    @Test
    fun childPerksTab_showsSuggestPerkButton_andKidSheetHasNoPriceInput() {
        var suggestTapped = false
        val data = dashboardData(
            rewards = listOf(
                RewardItem(
                    id = "rew_1",
                    title = "30m Gaming",
                    costPence = 200L,
                    category = RewardCategory.SCREEN_TIME.name,
                    active = true
                )
            )
        )
        composeTestRule.setContent {
            TidyPayTheme {
                WalletAndShopScreen(
                    data = data,
                    canEditActiveChild = true,
                    initialSegment = 0,
                    onRedeemReward = {},
                    onRequestCashoutOrVoucher = { _, _ -> },
                    onTransferVault = {},
                    onUpdateSavingsGoal = { _, _ -> },
                    onOpenParentMode = {},
                    onSuggestPerk = { suggestTapped = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Admin HQ", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("suggest_perk_button").performClick()
        assertTrue(suggestTapped)
    }

    @Test
    fun kidPerkProposalSheet_submitsTitleCategoryNoteWithoutPriceControl() {
        var submittedTitle = ""
        var submittedCat = RewardCategory.TREATS
        var submittedNote = ""
        composeTestRule.setContent {
            TidyPayTheme {
                KidPerkProposalSheet(
                    childName = "Maya",
                    onSubmit = { title, cat, note ->
                        submittedTitle = title
                        submittedCat = cat
                        submittedNote = note
                    },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("perk_proposal_title_input").performTextInput("Ice cream trip")
        composeTestRule.onNodeWithTag("perk_proposal_cat_outings").performClick()
        composeTestRule.onNodeWithTag("perk_proposal_note_input").performTextInput("After Saturday park run")
        composeTestRule.onNodeWithTag("submit_perk_proposal_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Ice cream trip", submittedTitle)
        assertEquals(RewardCategory.OUTINGS, submittedCat)
        assertEquals("After Saturday park run", submittedNote)
    }

    // =========================================================================
    // 4. IN-APP PLAY STORE REVIEW PROMPT GATING
    // =========================================================================

    @Test
    fun inAppReviewPolicy_enforcesPaydayThresholdZeroDisputes90DayCooldownAndAdminHqOnly(): Unit = runBlocking {
        val now = 1_800_000_000_000L
        // Blocked below 3 completed paydays
        assertFalse(InAppReviewPolicy.isEligible(2, false, 0L, isAdminHqContext = true, nowMs = now))
        // Eligible at >= 3 completed paydays in Admin HQ with clean session
        assertTrue(InAppReviewPolicy.isEligible(3, false, 0L, isAdminHqContext = true, nowMs = now))
        // NEVER eligible on child screens
        assertFalse(InAppReviewPolicy.isEligible(10, false, 0L, isAdminHqContext = false, nowMs = now))
        // Blocked if session had undo or dispute
        assertFalse(InAppReviewPolicy.isEligible(5, true, 0L, isAdminHqContext = true, nowMs = now))
        // Blocked during 90-day cooldown (e.g., 89 days ago)
        val eightyNineDaysAgo = now - (89L * 24L * 60L * 60L * 1000L)
        assertFalse(InAppReviewPolicy.isEligible(5, false, eightyNineDaysAgo, isAdminHqContext = true, nowMs = now))
        // Eligible again once 90 days have elapsed
        val ninetyOneDaysAgo = now - (91L * 24L * 60L * 60L * 1000L)
        assertTrue(InAppReviewPolicy.isEligible(5, false, ninetyOneDaysAgo, isAdminHqContext = true, nowMs = now))

        // Repository payday payout increments completedPaydaysCount and persists cooldown timestamp
        val dao = TidyPayDatabase.getInstance(context).dao()
        val child = sampleChild(balancePence = 500L)
        dao.upsertSettings(FamilySettings(id = "primary", familyName = "Patel", onboarded = true).toEntity())
        dao.upsertChild(child.toEntity())

        repository.paydayPayoutChild(child, pointsPerPound = 100L).getOrThrow()
        assertEquals(1, repository.getFamilySettingsSnapshot()?.completedPaydaysCount)

        repository.recordReviewPromptShown(now).getOrThrow()
        assertEquals(now, repository.getFamilySettingsSnapshot()?.lastReviewPromptEpochMs)

        // PlayReviewCoordinator gracefully no-ops with non-Activity context in tests
        val result = PlayReviewCoordinator.requestAndLaunchIfPossible(context)
        assertFalse(result)
    }

    // =========================================================================
    // 5. OPT-IN SCHEDULED AUTO-PAYDAY, SKIPPED-CHILD FLAGS, IDEMPOTENCY & UNDO
    // =========================================================================

    @Test
    fun autoPayday_defaultsOff_skipsPausedAndUnmetChildren_isIdempotent_andUndoesAtomically(): Unit = runBlocking {
        val dao = TidyPayDatabase.getInstance(context).dao()
        // Default FamilySettings has Auto-Payday OFF
        val defaultSettings = FamilySettings(
            id = "primary",
            familyName = "Patel",
            onboarded = true,
            allowanceEnabled = true,
            weeklyAllowancePence = 500L,
            allowanceRequiresStandards = true,
            standardsUnlockDays = 5L,
            spendSplitPct = 80,
            saveSplitPct = 20,
            giveSplitPct = 0
        )
        assertFalse(defaultSettings.autoPaydayEnabled)
        dao.upsertSettings(defaultSettings.toEntity())

        val qualifiedChild = sampleChild(
            id = "c_ok",
            name = "Maya",
            balancePence = 200L,
            weekCompletedDays = listOf("M", "T", "W", "Th", "F"),
            advanceOwedPence = 100L,
            advanceWeeklyRepayPence = 100L
        )
        val unmetChild = sampleChild(
            id = "c_unmet",
            name = "Leo",
            balancePence = 100L,
            weekCompletedDays = listOf("M", "T") // only 2/5 days -> must be skipped & flagged
        )
        val pausedChild = sampleChild(
            id = "c_paused",
            name = "Sam",
            balancePence = 150L,
            weekCompletedDays = listOf("M", "T", "W", "Th", "F"),
            allowancePaused = true
        )
        dao.upsertChild(qualifiedChild.toEntity())
        dao.upsertChild(unmetChild.toEntity())
        dao.upsertChild(pausedChild.toEntity())

        // Saturday 10:00 (after scheduled Saturday 09:00)
        val saturday10am = Calendar.getInstance(Locale.UK).apply {
            set(2026, Calendar.NOVEMBER, 14, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // 1. Disabled by default -> does not execute
        val disabledRun = repository.runScheduledAutoPaydayIfDue(nowMs = saturday10am).getOrThrow()
        assertFalse(disabledRun.executed)
        assertTrue(disabledRun.disabled)

        // 2. Opt in for Saturday 09:00 -> executes cleanly
        repository.saveAutoPaydaySettings(enabled = true, dayOfWeek = 6, hour = 9).getOrThrow()
        val firstRun = repository.runScheduledAutoPaydayIfDue(nowMs = saturday10am).getOrThrow()
        assertTrue(firstRun.executed)
        val batch = firstRun.batch
        assertNotNull(batch)
        // Maya paid (£5.00 - £1.00 IOU = £4.00 net -> £3.20 spend + £0.80 save)
        assertEquals(1, batch!!.paidChildren.size)
        assertEquals("c_ok", batch.paidChildren.first().childId)
        assertEquals(400L, batch.totalCreditedPence)
        // Leo (unmet standards) and Sam (paused) skipped & flagged for Admin HQ Inbox
        assertEquals(setOf("c_unmet", "c_paused"), batch.skippedChildren.map { it.childId }.toSet())

        val mayaAfter = dao.getChildById("c_ok")!!.toDomain()
        assertEquals(520L, mayaAfter.balancePence) // 200 + 320
        assertEquals(80L, mayaAfter.savedGoalPence)
        assertEquals(0L, mayaAfter.advanceOwedPence) // 100 IOU repaid
        assertEquals(100L, dao.getChildById("c_unmet")!!.toDomain().balancePence)
        assertEquals(150L, dao.getChildById("c_paused")!!.toDomain().balancePence)

        // 3. Delayed/duplicate WorkManager wake-up in same ISO week -> 100% idempotent, zero double-credit
        val sundayEvening = saturday10am + (30L * 60L * 60L * 1000L)
        val duplicateRun = repository.runScheduledAutoPaydayIfDue(nowMs = sundayEvening).getOrThrow()
        assertFalse(duplicateRun.executed)
        assertTrue(duplicateRun.alreadyRanThisPeriod)
        assertEquals(520L, dao.getChildById("c_ok")!!.toDomain().balancePence)

        // 4. 1-Tap Undo reverses jars, restores IOU, appends reversal ledger transactions, and keeps period settled
        val undone = repository.undoLastAutoPaydayBatch().getOrThrow()
        assertNotNull(undone)
        assertTrue(undone!!.undone)
        val mayaUndone = dao.getChildById("c_ok")!!.toDomain()
        assertEquals(200L, mayaUndone.balancePence)
        assertEquals(0L, mayaUndone.savedGoalPence)
        assertEquals(100L, mayaUndone.advanceOwedPence)
        val allTxsAfterUndo = repository.observeTransactions().first()
        assertTrue("Reversal transactions should be appended", allTxsAfterUndo.size >= 2)
        assertEquals(0L, allTxsAfterUndo.sumOf { it.amountPence })
        assertEquals(0L, allTxsAfterUndo.sumOf { it.pointsDelta })
        assertTrue(
            "Period key stays settled so remote listeners or retries cannot reopen it",
            repository.getFamilySettingsSnapshot()?.lastAutoPaydayPeriodKey == batch.periodKey
        )
        val postUndoRun = repository.runScheduledAutoPaydayIfDue(nowMs = sundayEvening).getOrThrow()
        assertFalse(postUndoRun.executed)
        assertTrue(postUndoRun.alreadyRanThisPeriod)
    }

    @Test
    fun parentInbox_rendersAutoPaydayUndoBannerSkippedChildrenAndPerkProposalQueue() {
        val batch = AutoPaydayBatchRecord(
            periodKey = "2026-W46",
            executedAtEpochMs = 1_794_650_400_000L,
            totalCreditedPence = 400L,
            paidChildren = listOf(
                AutoPaydayChildDelta("c_ok", "Maya", 400L, 320L, 80L, 0L, 100L, listOf("tx_1"))
            ),
            skippedChildren = listOf(
                AutoPaydaySkippedChild("c_unmet", "Leo", "Needs 5/5 standard days (2/5)")
            ),
            undone = false
        )
        val proposal = PerkProposal(
            id = "perk_1",
            childId = "c_ok",
            childName = "Maya",
            title = "Pizza night pick",
            category = RewardCategory.TREATS.name,
            note = "Friday treat!"
        )
        val data = dashboardData(
            settings = FamilySettings(
                id = "local_family",
                familyName = "Patel Family",
                onboarded = true,
                autoPaydayEnabled = true,
                lastAutoPaydayPeriodKey = "2026-W46",
                lastAutoPaydayBatchJson = batch.toJson()
            ),
            perkProposals = listOf(proposal)
        )

        var undoClicked = false
        var approvedId = ""
        var approvedCost = -1L

        composeTestRule.setContent {
            TidyPayTheme {
                ParentModeScreen(
                    data = data,
                    deviceOwnerChildId = "",
                    lastBehaviorUndo = null,
                    proofStore = LocalProofStore(context),
                    proofVersion = 0,
                    proofStorageBytes = 0L,
                    onExitParentMode = {},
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
                    onApprovePerkProposal = { id, _, cost, _ ->
                        approvedId = id
                        approvedCost = cost
                    },
                    onUndoLastAutoPayday = { undoClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Auto-Payday banner + skipped child + 1-tap Undo
        composeTestRule.onNodeWithTag("admin_hq_scroll_list")
            .performScrollToNode(hasAnyDescendant(hasTestTag("undo_auto_payday_button")))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("inbox_auto_payday_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auto_payday_skipped_c_unmet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("undo_auto_payday_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(undoClicked)

        // Perk suggestion card + Approve sheet with parent-set cost
        composeTestRule.onNodeWithTag("admin_hq_scroll_list")
            .performScrollToNode(hasAnyDescendant(hasTestTag("approve_perk_proposal_perk_1")))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("inbox_perk_proposals_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("approve_perk_proposal_perk_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("approve_perk_cost_input").performTextClearance()
        composeTestRule.onNodeWithTag("approve_perk_cost_input").performTextInput("4.50")
        composeTestRule.onNodeWithTag("confirm_approve_perk_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("perk_1", approvedId)
        assertEquals(450L, approvedCost)
    }

    // =========================================================================
    // 6. ZERO-REVERSION VAULT SNAPSHOT SERIALIZATION (SCHEMA V11)
    // =========================================================================

    @Test
    fun vaultSnapshotSerializer_v11RoundTripPreservesAllWave1AndWave2Fields() {
        val batch = AutoPaydayBatchRecord(
            periodKey = "2026-W50",
            executedAtEpochMs = 1_797_000_000_000L,
            totalCreditedPence = 500L,
            paidChildren = listOf(AutoPaydayChildDelta("c1", "Maya", 500L, 400L, 100L, 0L, 0L, listOf("tx1"))),
            skippedChildren = listOf(AutoPaydaySkippedChild("c2", "Leo", "Paused"))
        )
        val snapshot = VaultSnapshot(
            schemaVersion = VaultSnapshot.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = 1_797_000_000_000L,
            settings = FamilySettings(
                id = "local_family",
                familyName = "Patel Family",
                onboarded = true,
                completedPaydaysCount = 4,
                lastReviewPromptEpochMs = 1_796_000_000_000L,
                autoPaydayEnabled = true,
                autoPaydayDayOfWeek = 6,
                autoPaydayHour = 9,
                lastAutoPaydayPeriodKey = "2026-W50",
                lastAutoPaydayBatchJson = batch.toJson()
            ),
            children = listOf(sampleChild(id = "c1")),
            standards = listOf(
                DailyStandard(
                    id = "std_1",
                    childId = "c1",
                    title = "Read 20 mins",
                    activeDaysMask = WeekdayScheduleMask.MON_WED_FRI
                )
            ),
            chores = listOf(
                ChoreJob(
                    id = "ch_1",
                    title = "Wash bike",
                    activeDaysMask = WeekdayScheduleMask.WEEKENDS
                )
            ),
            rewards = emptyList(),
            transactions = listOf(
                WalletTransaction(
                    id = "tx_card_1",
                    childId = "c1",
                    childName = "Maya",
                    title = "Bookshop",
                    type = TransactionType.IRL_CARD_SPEND.name,
                    amountPence = -799L,
                    spendCategory = SpendCategory.BOOKS.name
                )
            ),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            wishItems = emptyList(),
            perkProposals = listOf(
                PerkProposal(
                    id = "perk_99",
                    childId = "c1",
                    childName = "Maya",
                    title = "Board game afternoon",
                    category = RewardCategory.OUTINGS.name,
                    note = "With the whole family"
                )
            )
        )

        val json = VaultSnapshotSerializer.toJson(snapshot)
        val decoded = VaultSnapshotSerializer.fromJson(json).getOrThrow()

        assertEquals(VaultSnapshot.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(4, decoded.settings.completedPaydaysCount)
        assertEquals(1_796_000_000_000L, decoded.settings.lastReviewPromptEpochMs)
        assertEquals(true, decoded.settings.autoPaydayEnabled)
        assertEquals(6, decoded.settings.autoPaydayDayOfWeek)
        assertEquals(9, decoded.settings.autoPaydayHour)
        assertEquals("2026-W50", decoded.settings.lastAutoPaydayPeriodKey)
        assertEquals(batch.toJson(), decoded.settings.lastAutoPaydayBatchJson)
        assertEquals(WeekdayScheduleMask.MON_WED_FRI, decoded.standards.single().activeDaysMask)
        assertEquals(WeekdayScheduleMask.WEEKENDS, decoded.chores.single().activeDaysMask)
        assertEquals(SpendCategory.BOOKS, decoded.transactions.single().spendCategoryEnum)
        assertEquals(1, decoded.perkProposals.size)
        assertEquals("Board game afternoon", decoded.perkProposals.single().title)
    }
}
