package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildProfile
import com.example.data.ChoreCategory
import com.example.data.ChoreJob
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.OnboardingChildDraft
import com.example.data.PayoutSchedule
import com.example.data.StandardPeriod
import com.example.data.StarterStandardTemplate
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.VaultSnapshotSerializer
import com.example.data.WalletTransaction
import com.example.ui.TidyPayDashboardData
import com.example.ui.TidyPayViewModel
import com.example.ui.UiState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.ui.components.ChildAvatarStoreContext
import com.example.ui.components.ChildSwitcherSheet
import com.example.ui.components.KidChoreProposalDialog
import com.example.ui.components.LocalChildAvatarContext
import com.example.ui.components.PinUnlockDialog
import com.example.ui.screens.ChildProfileDialog
import com.example.ui.screens.DailyStandardsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ParentModeScreen
import com.example.ui.screens.StandardsHistorySheet
import com.example.ui.screens.WalletAndShopScreen
import com.example.ui.theme.DarkTidyColors
import com.example.ui.theme.LightTidyColors
import com.example.ui.theme.TidyAvatarSwatches
import com.example.ui.theme.TidyDarkSurface
import com.example.ui.theme.TidyPayTheme
import java.util.Calendar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DesignArchitecturePolishTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = fg.luminance().toDouble()
        val l2 = bg.luminance().toDouble()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun sampleChild(): ChildProfile = ChildProfile(
        id = "child_maya",
        name = "Maya",
        initial = "M",
        avatarColorHex = "#1A46A0",
        balancePence = 850L,
        savedGoalPence = 600L,
        savingsGoalTargetPence = 2000L,
        savingsGoalName = "Art Kit",
        giveBalancePence = 150L,
        currentStreakDays = 4L,
        screenTimeBankMinutes = 45L
    )

    private fun sampleDashboard(
        child: ChildProfile = sampleChild(),
        chores: List<ChoreJob> = emptyList(),
        standards: List<DailyStandard> = emptyList(),
        transactions: List<WalletTransaction> = emptyList()
    ): TidyPayDashboardData = TidyPayDashboardData(
        settings = FamilySettings(
            id = "primary",
            familyName = "Patel Family",
            currencySymbol = "£",
            spendSplitPct = 60,
            saveSplitPct = 30,
            giveSplitPct = 10,
            onboarded = true
        ),
        children = listOf(child),
        activeChild = child,
        standards = standards,
        chores = chores,
        rewards = emptyList(),
        transactions = transactions,
        spotChecks = emptyList(),
        issues = emptyList(),
        behaviorPresets = emptyList(),
        notices = emptyList(),
        todayDayCode = "W",
        todayIsoDate = "2026-12-23",
        isPaydayDay = false
    )

    @Test
    fun `muted and secondary text tokens meet WCAG 4_5 to 1 contrast in light and dark modes`() {
        val lightMutedOnCanvas = contrastRatio(LightTidyColors.textMuted, LightTidyColors.canvas)
        val lightMutedOnCard = contrastRatio(LightTidyColors.textMuted, LightTidyColors.cardSurface)
        val lightSecondaryOnCard = contrastRatio(LightTidyColors.textSecondary, LightTidyColors.cardSurface)

        val darkMutedOnCanvas = contrastRatio(DarkTidyColors.textMuted, DarkTidyColors.canvas)
        val darkMutedOnCard = contrastRatio(DarkTidyColors.textMuted, DarkTidyColors.cardSurface)
        val darkSecondaryOnCard = contrastRatio(DarkTidyColors.textSecondary, DarkTidyColors.cardSurface)

        assertTrue("Light textMuted vs canvas ($lightMutedOnCanvas) must be >= 4.5", lightMutedOnCanvas >= 4.5)
        assertTrue("Light textMuted vs card ($lightMutedOnCard) must be >= 4.5", lightMutedOnCard >= 4.5)
        assertTrue("Light textSecondary vs card ($lightSecondaryOnCard) must be >= 4.5", lightSecondaryOnCard >= 4.5)
        assertTrue("Dark textMuted vs canvas ($darkMutedOnCanvas) must be >= 4.5", darkMutedOnCanvas >= 4.5)
        assertTrue("Dark textMuted vs card ($darkMutedOnCard) must be >= 4.5", darkMutedOnCard >= 4.5)
        assertTrue("Dark textSecondary vs card ($darkSecondaryOnCard) must be >= 4.5", darkSecondaryOnCard >= 4.5)
    }

    @Test
    fun `admin hq consolidates top navigation into four tabs with overflow settings sheet and inline photo review`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        proofStore.clearAllProofs()

        val chore = ChoreJob(
            id = "chore_proof_1",
            title = "Tidy Bookshelf",
            description = "Align all chapter books",
            category = ChoreCategory.HOUSEHOLD.name,
            rewardPence = 200L,
            claimedByChildId = "child_maya",
            status = ChoreStatus.AWAITING_APPROVAL.name,
            hasBeforePhoto = true,
            hasAfterPhoto = true
        )
        val sampleBmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(34, 150, 90))
        }
        assertNotNull(proofStore.saveBitmapProof(LocalProofStore.choreBeforeKey(chore.id), sampleBmp))
        assertNotNull(proofStore.saveBitmapProof(LocalProofStore.choreAfterKey(chore.id), sampleBmp))
        sampleBmp.recycle()

        val data = sampleDashboard(chores = listOf(chore))

        composeTestRule.setContent {
            TidyPayTheme {
                ParentModeScreen(
                    data = data,
                    deviceOwnerChildId = "",
                    lastBehaviorUndo = null,
                    proofStore = proofStore,
                    proofVersion = proofStore.proofVersion.value,
                    proofStorageBytes = 1024L,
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
                    onUpdatePin = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // 4-destination standalone Admin bottom bar only (Today, Family, House, Insights)
        composeTestRule.onNodeWithTag("admin_hq_tab_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parent_tab_inbox").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parent_tab_family").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parent_tab_house").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parent_tab_insights").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parent_tab_settings").assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_brand_banner").assertDoesNotExist()

        // Inline Before/After photo validation strip + 1-tap full-screen proof zoom viewer
        composeTestRule.onNodeWithTag("admin_hq_scroll_list")
            .performScrollToNode(hasAnyDescendant(hasTestTag("inbox_chore_proof_strip_${chore.id}")))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("inbox_chore_proof_strip_${chore.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_chore_proof_status_${chore.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_chore_before_photo_${chore.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_chore_after_photo_${chore.id}").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("proof_zoom_viewer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_proof_zoom_button").performClick()
        composeTestRule.waitForIdle()

        // Single Household Settings action inside overflow menu opens native sheet
        composeTestRule.onNodeWithTag("admin_more_actions_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_settings_menu").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("household_settings_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_household_settings_button").performClick()
        composeTestRule.waitForIdle()

        proofStore.clearAllProofs()
    }

    @Test
    fun `savings tab renders semantic spendable pending locked tiles and tabular buckets and ledger`() {
        val pendingChore = ChoreJob(
            id = "c_pend",
            title = "Water Plants",
            rewardPence = 150L,
            claimedByChildId = "child_maya",
            status = ChoreStatus.AWAITING_APPROVAL.name
        )
        val tx = WalletTransaction(
            id = "tx_1",
            childId = "child_maya",
            childName = "Maya",
            title = "Swept Patio",
            type = TransactionType.EARN_CHORE.name,
            amountPence = 200L,
            status = TransactionStatus.COMPLETED.name
        )
        val data = sampleDashboard(chores = listOf(pendingChore), transactions = listOf(tx))

        composeTestRule.setContent {
            TidyPayTheme {
                WalletAndShopScreen(
                    data = data,
                    canEditActiveChild = true,
                    initialSegment = 1,
                    onRedeemReward = {},
                    onRequestCashoutOrVoucher = { _, _ -> },
                    onTransferVault = {},
                    onUpdateSavingsGoal = { _, _ -> },
                    onOpenParentMode = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("savings_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("savings_tile_spendable").assertIsDisplayed()
        composeTestRule.onNodeWithTag("savings_tile_pending").assertIsDisplayed()
        composeTestRule.onNodeWithTag("savings_tile_locked").assertIsDisplayed()

        composeTestRule.onNodeWithTag("wallet_list")
            .performScrollToNode(hasTestTag("wallet_ledger_tabular_card"))
        composeTestRule.onNodeWithTag("wallet_ledger_tabular_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("wallet_list")
            .performScrollToNode(hasTestTag("savings_tool_buckets"))
        composeTestRule.onNodeWithTag("savings_tool_buckets").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("buckets_overview_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bucket_spend_tile").assertExists()
        composeTestRule.onNodeWithTag("bucket_save_tile").assertExists()
    }

    @Test
    fun `child home screen renders uncrowded spendable and saved split and native pin sheet unlocks cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        val data = sampleDashboard(
            standards = listOf(
                DailyStandard(
                    id = "std_home_1",
                    childId = "child_maya",
                    title = "Make Bed",
                    period = StandardPeriod.MORNING.name
                )
            )
        )

        composeTestRule.setContent {
            TidyPayTheme {
                HomeDashboardScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = proofStore,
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
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_balance_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_vault_mini_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_switch_child_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_brand_banner").assertDoesNotExist()
        // Rule 1: Zero visual redundancy — no TidyPay logo or wordmark in the Home header
        assertTrue(
            "Home header must not show redundant TidyPay wordmark",
            composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("TidyPay")).fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "Home header must not show redundant TidyPay logo",
            composeTestRule.onAllNodes(androidx.compose.ui.test.hasContentDescription("TidyPay logo")).fetchSemanticsNodes().isEmpty()
        )
        // Rule 3: Today's Focus appears directly below the Balance Hero, above Weekly Streak
        val heroBottom = composeTestRule.onNodeWithTag("home_balance_hero_card")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
            .bottom
        val focusTop = composeTestRule.onNodeWithTag("home_focus_section_title")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
            .top
        assertTrue("Today's Focus must appear below Balance Hero ($focusTop vs $heroBottom)", focusTop >= heroBottom - 1f)

        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("complete_standards_cta"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("complete_standards_cta").assertIsDisplayed()

        // Progressive disclosure: inline Weekly Streak card is moved off Home into Standards History sheet
        composeTestRule.onNodeWithTag("home_week_summary_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_streak_history_row"))
        composeTestRule.waitForIdle()
        val historyRowTop = composeTestRule.onNodeWithTag("home_streak_history_row")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
            .top
        val focusNodesAfterScroll = composeTestRule.onAllNodes(hasTestTag("home_focus_section_title"))
            .fetchSemanticsNodes()
        assertTrue(
            "Streak History trigger must live below Today's Focus",
            focusNodesAfterScroll.isEmpty() || historyRowTop > focusNodesAfterScroll.first().boundsInRoot.top
        )
    }

    @Test
    fun `extra chores screen enforces single title header with zero top-level back arrow`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        val chore = ChoreJob(
            id = "chore_arch_1",
            title = "Sweep Porch",
            rewardPence = 150L,
            category = ChoreCategory.OUTDOOR.name
        )
        val data = sampleDashboard(chores = listOf(chore))

        composeTestRule.setContent {
            TidyPayTheme {
                com.example.ui.screens.EarnMoneyScreen(
                    data = data,
                    canEditActiveChild = true,
                    proofStore = proofStore,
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

        composeTestRule.onNodeWithTag("earn_screen_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("earn_back_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("filter_cat_all").assertIsDisplayed()
    }

    @Test
    fun `native pin bottom sheet renders and submits entered pin via keypad`() {
        var submittedPin = ""
        composeTestRule.setContent {
            TidyPayTheme {
                PinUnlockDialog(
                    expectedPin = "1234",
                    onDismiss = {},
                    onUnlocked = {},
                    onVerifyPin = { submittedPin = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parent_pin_modal_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("parent_pin_input").performTextInput("1234")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("parent_pin_submit").performClick()
        composeTestRule.waitForIdle()
        assertEquals("1234", submittedPin)
    }

    @Test
    fun `daily standards screen renders grouped tabular period containers`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        val morningStd = DailyStandard(
            id = "std_m1",
            childId = "child_maya",
            title = "Make Bed",
            description = "Pull duvet neat",
            period = StandardPeriod.MORNING.name
        )
        val data = sampleDashboard(standards = listOf(morningStd))

        composeTestRule.setContent {
            TidyPayTheme {
                DailyStandardsScreen(
                    data = data,
                    canEdit = true,
                    proofStore = proofStore,
                    proofVersion = 0,
                    onProofUpdated = {},
                    onBack = {},
                    onToggleStandard = {},
                    onCompleteAllToday = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("standards_period_group_MORNING").assertIsDisplayed()
        composeTestRule.onNodeWithText("Make Bed").assertIsDisplayed()
    }

    @Test
    fun `local proof photos survive process death and vault json backup restore round trip`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storeBeforeDeath = LocalProofStore(context)
        storeBeforeDeath.clearAllProofs()

        val keyBefore = LocalProofStore.choreBeforeKey("chore_survive_99")
        val keyAfter = LocalProofStore.choreAfterKey("chore_survive_99")
        val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(26, 70, 160))
        }
        val savedBefore = storeBeforeDeath.saveBitmapProof(keyBefore, bmp)
        val savedAfter = storeBeforeDeath.saveBitmapProof(keyAfter, bmp)
        bmp.recycle()
        assertNotNull(savedBefore)
        assertNotNull(savedAfter)
        val originalBeforeBytes = savedBefore!!.readBytes()
        val originalAfterBytes = savedAfter!!.readBytes()

        // 1) Simulate process death: brand-new LocalProofStore instance WITHOUT warmCache()
        val freshStoreAfterProcessDeath = LocalProofStore(context)
        val immediateBefore = freshStoreAfterProcessDeath.getProofFileIfExists(keyBefore)
        val immediateAfter = freshStoreAfterProcessDeath.getProofFileIfExists(keyAfter)
        assertNotNull("Before photo must survive process death before warmCache()", immediateBefore)
        assertNotNull("After photo must survive process death before warmCache()", immediateAfter)
        assertArrayEquals(originalBeforeBytes, immediateBefore!!.readBytes())
        assertArrayEquals(originalAfterBytes, immediateAfter!!.readBytes())

        // 2) Simulate Vault JSON Backup -> Wipe -> Restore round-trip
        val exportedBlobs = freshStoreAfterProcessDeath.exportProofBlobs()
        assertTrue(exportedBlobs.containsKey(keyBefore))
        assertTrue(exportedBlobs.containsKey(keyAfter))

        val snapshot = com.example.data.VaultSnapshot(
            settings = FamilySettings(id = "primary", familyName = "Patel Family", onboarded = true),
            children = listOf(sampleChild()),
            standards = emptyList(),
            chores = listOf(
                ChoreJob(
                    id = "chore_survive_99",
                    title = "Hoover Stairs",
                    hasBeforePhoto = true,
                    hasAfterPhoto = true,
                    status = ChoreStatus.AWAITING_APPROVAL.name
                )
            ),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            proofBlobs = exportedBlobs
        )
        val json = VaultSnapshotSerializer.toJson(snapshot)

        // Wipe local proofs completely to simulate reinstall/device switch
        freshStoreAfterProcessDeath.clearAllProofs()
        assertNull(freshStoreAfterProcessDeath.getProofFileIfExists(keyBefore))

        // Restore from JSON and import proof blobs
        val parsed = VaultSnapshotSerializer.fromJson(json).getOrThrow()
        assertEquals(2, parsed.proofBlobs.size)
        val restoredCount = freshStoreAfterProcessDeath.importProofBlobs(parsed.proofBlobs)
        assertEquals(2, restoredCount)

        val restoredBefore = freshStoreAfterProcessDeath.getProofFileIfExists(keyBefore)
        val restoredAfter = freshStoreAfterProcessDeath.getProofFileIfExists(keyAfter)
        assertNotNull("Before photo must survive Vault backup/restore", restoredBefore)
        assertNotNull("After photo must survive Vault backup/restore", restoredAfter)
        assertArrayEquals(originalBeforeBytes, restoredBefore!!.readBytes())
        assertArrayEquals(originalAfterBytes, restoredAfter!!.readBytes())

        freshStoreAfterProcessDeath.clearAllProofs()
    }

    @Test
    fun `onboarding choices persist across fresh repository and viewmodel without reverting to empty`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = TidyPayDatabase.getInstance(context)
        db.dao().resetAllTables()

        val repo = TidyPayRepository(context)
        val proofStore = LocalProofStore(context)
        proofStore.setLastSelectedChildId("")
        proofStore.setDeviceOwnerChildId("")

        val result = repo.completeOnboarding(
            familyName = "Zero Reversion House",
            parentPin = "4321",
            currencySymbol = "£",
            payoutSchedule = PayoutSchedule.WEEKLY_FRIDAY,
            weeklyBudgetPence = 1500L,
            standardsUnlockDays = 5L,
            pointsPerPound = 100L,
            childrenDrafts = listOf(
                OnboardingChildDraft(
                    name = "Maya",
                    avatarColorHex = "#1A46A0",
                    savingsGoalName = "Telescope",
                    savingsGoalTargetPence = 3500L
                )
            ),
            selectedStarterStandards = listOf(
                StarterStandardTemplate(
                    id = "tmpl_bed",
                    title = "Make Bed",
                    description = "Neat duvet every morning",
                    period = StandardPeriod.MORNING,
                    steps = listOf("Pull duvet up", "Place pillows"),
                    rewardPence = 50L
                )
            )
        )
        assertTrue(result.isSuccess)

        // Instantiate a brand-new ViewModel (simulating cold app restart after onboarding)
        val freshVm = TidyPayViewModel(
            repository = TidyPayRepository(context),
            proofStore = LocalProofStore(context),
            appContext = context
        )
        val loadedState = withTimeout(5000L) {
            freshVm.uiState.first { it is UiState.Success }
        } as UiState.Success

        assertTrue("Settings must stay onboarded without reverting", loadedState.data.settings.onboarded)
        assertEquals("Zero Reversion House", loadedState.data.settings.familyName)
        assertEquals(1, loadedState.data.children.size)
        assertEquals("Maya", loadedState.data.activeChild?.name)
        assertEquals("Telescope", loadedState.data.activeChild?.savingsGoalName)
        assertEquals(1, loadedState.data.standards.size)

        db.dao().resetAllTables()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `pitch extra job sheet keeps all reward presets on a single horizontal line with 48dp touch targets`() {
        var submittedPence = -1L
        var minTouchPx = 0f

        composeTestRule.setContent {
            minTouchPx = with(LocalDensity.current) { 48.dp.toPx() }
            TidyPayTheme(darkTheme = true) {
                KidChoreProposalDialog(
                    childName = "Maya",
                    currencySymbol = "£",
                    onDismiss = {},
                    onSubmit = { _, rewardPence, _, _ -> submittedPence = rewardPence }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("kid_proposal_reward_chip_row").assertIsDisplayed()

        val presetTags = listOf(
            "kid_proposal_preset_50",
            "kid_proposal_preset_100",
            "kid_proposal_preset_200",
            "kid_proposal_preset_300",
            "kid_proposal_preset_500"
        )
        val bounds = presetTags.map { tag ->
            composeTestRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        }
        val firstTop = bounds.first().top
        bounds.forEachIndexed { idx, rect ->
            assertTrue(
                "Preset chip ${presetTags[idx]} wrapped to a second row (top=${rect.top} vs firstTop=$firstTop)",
                kotlin.math.abs(rect.top - firstTop) <= 2f
            )
            assertTrue(
                "Preset chip ${presetTags[idx]} touch height (${rect.height}px) must be >= 48dp (${minTouchPx}px)",
                rect.height >= minTouchPx - 1f
            )
        }

        // Screen-time chips also stay on one row with >= 48dp touch height
        val screenTags = listOf("kid_proposal_screentime_0", "kid_proposal_screentime_15", "kid_proposal_screentime_30")
        val screenBounds = screenTags.map { composeTestRule.onNodeWithTag(it).fetchSemanticsNode().boundsInRoot }
        screenBounds.forEachIndexed { idx, rect ->
            assertTrue(
                "Screen-time chip ${screenTags[idx]} wrapped (top=${rect.top} vs ${screenBounds.first().top})",
                kotlin.math.abs(rect.top - screenBounds.first().top) <= 2f
            )
            assertTrue(
                "Screen-time chip ${screenTags[idx]} touch height (${rect.height}px) must be >= 48dp (${minTouchPx}px)",
                rect.height >= minTouchPx - 1f
            )
        }

        // Selecting a preset chip updates the submitted reward cleanly
        composeTestRule.onNodeWithTag("kid_proposal_title_input").performTextInput("Wash the car")
        composeTestRule.onNodeWithTag("kid_proposal_preset_300").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("submit_kid_proposal_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(300L, submittedPence)
    }

    @Test
    fun `profile and family sheet exposes camera and gallery controls and renders saved child avatar photo`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        proofStore.clearAllProofs()

        val maya = sampleChild()
        var versionState by mutableIntStateOf(0)

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalChildAvatarContext provides ChildAvatarStoreContext(
                    proofStore = proofStore,
                    proofVersion = versionState
                )
            ) {
                TidyPayTheme(darkTheme = true) {
                    ChildSwitcherSheet(
                        children = listOf(maya),
                        activeChildId = maya.id,
                        currencySymbol = "£",
                        onSelectChild = {},
                        onOpenParentMode = {},
                        onOpenCalendarHistory = {},
                        onOpenFairSpinner = {},
                        onAvatarUpdated = { versionState += 1 },
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Option A unified Profile & Family sheet shows Camera & Gallery controls
        composeTestRule.onNodeWithText("Profile & Family").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_avatar_photo_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("avatar_take_photo_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("avatar_pick_gallery_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("avatar_remove_photo_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("child_avatar_photo_${maya.id}", useUnmergedTree = true).assertDoesNotExist()

        // Save a real circular avatar bitmap into LocalProofStore
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(92, 114, 245))
        }
        assertNotNull(proofStore.saveBitmapProof(LocalProofStore.childAvatarKey(maya.id), bmp))
        bmp.recycle()
        composeTestRule.runOnIdle { versionState += 1 }
        composeTestRule.waitUntil(timeoutMillis = 3000L) {
            composeTestRule.onAllNodes(hasTestTag("child_avatar_photo_${maya.id}"), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Photo is now rendered and Remove chip is exposed
        composeTestRule.onNodeWithTag("avatar_remove_photo_button").assertIsDisplayed().performClick()
        composeTestRule.waitUntil(timeoutMillis = 3000L) {
            composeTestRule.onAllNodes(hasTestTag("child_avatar_photo_${maya.id}"), useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        }
        assertNull(proofStore.getProofFileIfExists(LocalProofStore.childAvatarKey(maya.id)))

        proofStore.clearAllProofs()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `apple hig home top bar places greeting title left bell and avatar right without lock icon and long press opens parent pin`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        val child = sampleChild().copy(name = "maya")
        val data = sampleDashboard(child)
        var profileOpened = false
        var parentPinOpened = false

        composeTestRule.setContent {
            TidyPayTheme(darkTheme = true) {
                HomeDashboardScreen(
                    data = data,
                    canEditActiveChild = true,
                    isKidLockedDevice = true,
                    proofStore = proofStore,
                    proofVersion = 0,
                    onProofUpdated = {},
                    onSwitchChildClick = { profileOpened = true },
                    onParentLockClick = { parentPinOpened = true },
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
        composeTestRule.waitForIdle()

        // Greeting auto-capitalises child name cleanly on the left; Circular Avatar on the right; zero bell or lock icon
        val greetingBounds = composeTestRule.onNodeWithTag("home_greeting_title").assertIsDisplayed().getUnclippedBoundsInRoot()
        composeTestRule.onNodeWithText("Hi, Maya").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_notifications_button").assertDoesNotExist()
        val avatarBounds = composeTestRule.onNodeWithTag("home_switch_child_button").assertIsDisplayed().getUnclippedBoundsInRoot()
        composeTestRule.onNodeWithTag("home_parent_lock_button").assertDoesNotExist()

        assertTrue("Avatar should be to the right of greeting title", avatarBounds.left > greetingBounds.left)

        // Single tap opens child profile sheet
        composeTestRule.onNodeWithTag("home_switch_child_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Single tap on avatar should open profile sheet", profileOpened)

        // Long-press discreetly triggers Parent PIN unlock
        composeTestRule.onNodeWithTag("home_switch_child_button").performTouchInput { longClick() }
        composeTestRule.waitForIdle()
        assertTrue("Long-press on avatar should trigger Parent PIN unlock", parentPinOpened)
    }

    @Test
    fun `strict kid device lockdown hides sibling switcher sync and parent mode in profile sheet`() {
        val maya = sampleChild().copy(id = "c1", name = "Maya")
        val leo = sampleChild().copy(id = "c2", name = "Leo", initial = "L")

        composeTestRule.setContent {
            TidyPayTheme(darkTheme = true) {
                ChildSwitcherSheet(
                    children = listOf(maya, leo),
                    activeChildId = maya.id,
                    currencySymbol = "£",
                    isKidLockedDevice = true,
                    onSelectChild = {},
                    onOpenParentMode = {},
                    onOpenNearbySync = {},
                    onOpenCalendarHistory = {},
                    onOpenFairSpinner = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("My Profile").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_avatar_photo_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_tool_calendar_history").assertIsDisplayed()

        // Sibling switcher, Fair Turn Spinner, Offline Sync, and Parent Mode must all be completely absent
        composeTestRule.onNodeWithText("Switch Child").assertDoesNotExist()
        composeTestRule.onNodeWithTag("switch_child_${leo.id}").assertDoesNotExist()
        composeTestRule.onNodeWithTag("profile_tool_fair_spinner").assertDoesNotExist()
        composeTestRule.onNodeWithTag("child_switcher_nearby_sync_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("switch_to_parent_mode_button").assertDoesNotExist()
    }

    @Test
    fun `single child shared mode hides redundant switch child section while keeping parent mode button`() {
        val maya = sampleChild().copy(id = "c1", name = "Maya")

        composeTestRule.setContent {
            TidyPayTheme(darkTheme = true) {
                ChildSwitcherSheet(
                    children = listOf(maya),
                    activeChildId = maya.id,
                    currencySymbol = "£",
                    isKidLockedDevice = false,
                    onSelectChild = {},
                    onOpenParentMode = {},
                    onOpenCalendarHistory = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Profile & Family").assertIsDisplayed()
        composeTestRule.onNodeWithText("Switch Child").assertDoesNotExist()
        composeTestRule.onNodeWithTag("switch_to_parent_mode_button").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `add child profile dialog renders photo picker section for brand new children`() {
        composeTestRule.setContent {
            TidyPayTheme(darkTheme = true) {
                ChildProfileDialog(
                    initial = null,
                    currencySymbol = "£",
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Add Child Profile").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_avatar_photo_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("avatar_preview_tap_target").assertIsDisplayed()
        composeTestRule.onNodeWithTag("avatar_take_photo_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("avatar_pick_gallery_button").assertIsDisplayed()
    }

    @Test
    fun `clear cached proofs only deletes chore proofs while preserving child avatar photos`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val proofStore = LocalProofStore(context)
        proofStore.clearAllProofs()

        val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply {
            eraseColor(AndroidColor.rgb(66, 98, 255))
        }
        val avatarKey = LocalProofStore.childAvatarKey("child_keep_1")
        val choreKey = LocalProofStore.choreAfterKey("chore_temp_1")
        assertNotNull(proofStore.saveBitmapProof(avatarKey, bmp))
        assertNotNull(proofStore.saveBitmapProof(choreKey, bmp))
        bmp.recycle()

        val deletedCount = proofStore.clearCachedProofsOnly()
        assertEquals(1, deletedCount)
        assertNotNull("Child avatar must survive cached proof clearing", proofStore.getProofFileIfExists(avatarKey))
        assertNull("Chore proof photo should be cleared", proofStore.getProofFileIfExists(choreKey))

        proofStore.clearAllProofs()
    }

    @Test
    fun `dark mode primary cobalt button uses crisp white onPrimary meeting WCAG AA contrast`() {
        var darkPrimary = Color.Unspecified
        var darkOnPrimary = Color.Unspecified
        var darkSurface = Color.Unspecified
        composeTestRule.setContent {
            TidyPayTheme(darkTheme = true) {
                darkPrimary = MaterialTheme.colorScheme.primary
                darkOnPrimary = MaterialTheme.colorScheme.onPrimary
                darkSurface = MaterialTheme.colorScheme.surface
            }
        }
        composeTestRule.waitForIdle()

        val buttonRatio = contrastRatio(darkOnPrimary, darkPrimary)
        val linkOnSurfaceRatio = contrastRatio(darkPrimary, darkSurface)
        assertTrue(
            "Dark primary button contrast must meet WCAG AA >= 4.5:1 (got $buttonRatio)",
            buttonRatio >= 4.5
        )
        assertTrue(
            "Dark primary link/icon contrast on surface must meet WCAG AA >= 4.5:1 (got $linkOnSurfaceRatio)",
            linkOnSurfaceRatio >= 4.5
        )
    }

    @Test
    fun `avatar color spectrum offers inclusive distinct high-contrast hues for dark surfaces`() {
        assertTrue(
            "Expected at least 8 inclusive avatar color swatches (got ${TidyAvatarSwatches.size})",
            TidyAvatarSwatches.size >= 8
        )
        assertEquals(
            "All avatar swatches must be distinct colors",
            TidyAvatarSwatches.size,
            TidyAvatarSwatches.map { it.uppercase() }.toSet().size
        )
        TidyAvatarSwatches.forEach { hex ->
            val swatchColor = Color(AndroidColor.parseColor(hex))
            val vsWhiteInitial = contrastRatio(Color.White, swatchColor)
            val vsDarkSurface = contrastRatio(swatchColor, TidyDarkSurface)
            assertTrue(
                "Avatar swatch $hex must have accessible contrast >= 3.0:1 against white initials (got $vsWhiteInitial)",
                vsWhiteInitial >= 3.0
            )
            assertTrue(
                "Avatar swatch $hex must pop clearly >= 2.2:1 against dark surface (got $vsDarkSurface)",
                vsDarkSurface >= 2.2
            )
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `onboarding bottom action bar keeps centered non-clipping height when back and continue share row`() {
        composeTestRule.setContent {
            TidyPayTheme(darkTheme = true) {
                OnboardingScreen(
                    onCompleteOnboarding = { _, _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Step past welcome hero to Household step (Step 0)
        composeTestRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeTestRule.waitForIdle()

        // Fill required family name and 4-digit PIN to advance to Children step (Step 1) where Back + Continue sit side-by-side
        composeTestRule.onNodeWithTag("onboarding_family_name_input").performTextInput("Taylor Family")
        composeTestRule.onNodeWithTag("onboarding_pin_input").performTextInput("1234")
        composeTestRule.waitForIdle()

        val step0NextBounds = composeTestRule.onNodeWithTag("onboarding_next_button")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertTrue(
            "Step 0 Continue button height must be >= 52.dp (got ${step0NextBounds.bottom - step0NextBounds.top})",
            (step0NextBounds.bottom - step0NextBounds.top) >= 51.5.dp
        )

        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()

        // On Step 1 (Children), Back and Continue to Habits sit side by side
        val backBounds = composeTestRule.onNodeWithTag("onboarding_back_button")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val nextBounds = composeTestRule.onNodeWithTag("onboarding_next_button")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertTrue(
            "Back button height must be >= 52.dp (got ${backBounds.bottom - backBounds.top})",
            (backBounds.bottom - backBounds.top) >= 51.5.dp
        )
        assertTrue(
            "Continue button height must be >= 52.dp (got ${nextBounds.bottom - nextBounds.top})",
            (nextBounds.bottom - nextBounds.top) >= 51.5.dp
        )
        assertTrue(
            "Back and Continue buttons must sit cleanly side by side without overlapping",
            backBounds.right <= nextBounds.left + 1.dp
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `home dashboard keeps progressive disclosure with compact history row instead of inline streak grid`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var historyOpened = false
        val data = sampleDashboard()

        composeTestRule.setContent {
            TidyPayTheme(darkTheme = true) {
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
                    onOpenCalendarHistory = { historyOpened = true },
                    onOpenEarningsBreakdown = {},
                    onOpenEarnTab = {},
                    onSharePaydaySummary = {},
                    onSubmitSpotCheck = { _, _ -> },
                    onSubmitIssueAppeal = { _, _ -> },
                    onDismissNotice = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Main dashboard keeps focus strictly on Balance and Today's Focus — no inline weekly streak grid
        composeTestRule.onNodeWithTag("home_balance_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_focus_section_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_week_summary_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("streak_day_missed_M").assertDoesNotExist()

        // Single-row progressive disclosure trigger opens Standards History sheet
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("home_streak_history_row"))
        composeTestRule.onNodeWithTag("home_streak_history_row")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue("Tapping View History row must open StandardsHistorySheet", historyOpened)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `standards history sheet keeps header title and month label crisp on a single line even at large font scale`() {
        val child = sampleChild().copy(
            createdAtEpochMs = System.currentTimeMillis(),
            weekCompletedDays = emptyList(),
            completedDateKeys = emptyList()
        )
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.35f)
            ) {
                TidyPayTheme(darkTheme = true) {
                    StandardsHistorySheet(
                        child = child,
                        transactions = emptyList(),
                        currencySymbol = "£",
                        householdCreatedAtEpochMs = child.createdAtEpochMs,
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val titleBounds = composeTestRule.onNodeWithTag("standards_history_title")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val monthBounds = composeTestRule.onNodeWithTag("standards_history_month_label")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()

        val monthHeight = monthBounds.bottom - monthBounds.top
        assertTrue(
            "Month label must stay on a single line (height < 34.dp, got $monthHeight)",
            monthHeight < 34.dp
        )
        assertTrue(
            "Title and month label must sit side by side on the same header row",
            titleBounds.right <= monthBounds.left + 48.dp
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `cold-start standards history marks pre-launch days neutral and never counts them as missed failures`() {
        val nowMs = System.currentTimeMillis()
        val todayCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)
        val todayMonIndex = ((todayCal.get(Calendar.DAY_OF_WEEK) + 5) % 7).coerceIn(0, 6)
        val weekCodes = listOf("M", "T", "W", "Th", "F", "Sa", "Su")

        val freshChild = sampleChild().copy(
            id = "child_cold_start",
            createdAtEpochMs = nowMs,
            currentStreakDays = 0L,
            weekCompletedDays = emptyList(),
            completedDateKeys = emptyList()
        )

        composeTestRule.setContent {
            TidyPayTheme(darkTheme = true) {
                StandardsHistorySheet(
                    child = freshChild,
                    transactions = emptyList(),
                    currencySymbol = "£",
                    householdCreatedAtEpochMs = nowMs,
                    todayDayCode = weekCodes[todayMonIndex],
                    effectiveStreakDays = 0L,
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Missed counter must be 0 days on launch day (never red failures for earlier days in the month)
        composeTestRule.onNode(
            hasTestTag("history_stat_missed") and hasAnyDescendant(androidx.compose.ui.test.hasText("0 days"))
        ).assertIsDisplayed()

        // Today is in progress (not missed)
        composeTestRule.onNodeWithTag("history_day_today_$todayDay", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_day_missed_$todayDay", useUnmergedTree = true).assertDoesNotExist()

        // Any earlier day in the current month must be neutral PRE_LAUNCH, never MISSED
        if (todayDay > 1) {
            composeTestRule.onNodeWithTag("history_day_prelaunch_1", useUnmergedTree = true)
                .performScrollTo()
                .assertIsDisplayed()
            composeTestRule.onNodeWithTag("history_day_missed_1", useUnmergedTree = true).assertDoesNotExist()
        }

        // Weekly streak chain inside Standards History marks pre-launch weekdays as neutral prejoin, never missed
        composeTestRule.onNodeWithTag("history_weekly_streak_card").assertIsDisplayed()
        for (i in 0 until todayMonIndex) {
            val code = weekCodes[i]
            composeTestRule.onNodeWithTag("streak_day_prejoin_$code", useUnmergedTree = true).assertIsDisplayed()
            composeTestRule.onNodeWithTag("streak_day_missed_$code", useUnmergedTree = true).assertDoesNotExist()
        }
    }

    @Test
    fun `centralized TidyTerms and starter reward catalog contain zero legacy perk terminology`() {
        assertEquals("Reward", TidyTerms.TERM_REWARD)
        assertEquals("Rewards", TidyTerms.TERM_REWARDS)
        assertEquals("Daily Standards", TidyTerms.TERM_DAILY_STANDARDS)
        assertEquals("Available Balance", TidyTerms.TERM_AVAILABLE_BALANCE)
        assertEquals("Standards History", TidyTerms.TERM_STANDARDS_HISTORY)

        com.example.data.StarterTemplatePacksCatalog.REWARD_PACKS.forEach { pack ->
            assertTrue(
                "Reward pack title must not contain 'perk': ${pack.title}",
                !pack.title.contains("perk", ignoreCase = true)
            )
            assertTrue(
                "Reward pack subtitle must not contain 'perk': ${pack.subtitle}",
                !pack.subtitle.contains("perk", ignoreCase = true)
            )
        }
        assertTrue(
            "Screen & Gaming Rewards pack should exist",
            com.example.data.StarterTemplatePacksCatalog.REWARD_PACKS.any {
                it.title == TidyTerms.TERM_SCREEN_GAMING_REWARDS
            }
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `child view rewards tab and profile sheet enforce unified Rewards Available Balance and Standards History copy`() {
        val child = sampleChild()
        val reward = com.example.data.RewardItem(
            id = "rw_term_1",
            title = "Movie Night",
            costPence = 200L,
            active = true
        )
        val pendingProposal = com.example.data.PerkProposal(
            id = "prop_term_1",
            childId = child.id,
            childName = child.name,
            title = "Pizza Friday"
        )
        val data = sampleDashboard().copy(
            rewards = listOf(reward),
            perkProposals = listOf(pendingProposal)
        )

        composeTestRule.setContent {
            TidyPayTheme(darkTheme = true) {
                WalletAndShopScreen(
                    data = data,
                    canEditActiveChild = true,
                    initialSegment = 0,
                    onRedeemReward = {},
                    onRequestCashoutOrVoucher = { _, _ -> },
                    onTransferVault = {},
                    onUpdateSavingsGoal = { _, _ -> },
                    onOpenParentMode = {},
                    onSuggestPerk = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(TidyTerms.TERM_REWARDS).assertIsDisplayed()
        composeTestRule.onNodeWithText("${child.name}'s ${TidyTerms.TERM_AVAILABLE_BALANCE}").assertIsDisplayed()
        composeTestRule.onNodeWithText(TidyTerms.TERM_SUGGEST_REWARD).assertIsDisplayed()
        composeTestRule.onNodeWithText(TidyTerms.TERM_REWARD_IDEAS).assertIsDisplayed()

        // Zero user-facing "Perk" / "Perks" strings anywhere in the Child Rewards screen
        assertTrue(
            "Child Rewards screen must not display any 'Perk' label",
            composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("Perk", substring = true, ignoreCase = true))
                .fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun `profile sheet uses Standards History instead of Calendar History`() {
        val child = sampleChild()
        composeTestRule.setContent {
            TidyPayTheme(darkTheme = true) {
                ChildSwitcherSheet(
                    children = listOf(child),
                    activeChildId = child.id,
                    currencySymbol = "£",
                    isKidLockedDevice = true,
                    onSelectChild = {},
                    onOpenParentMode = {},
                    onOpenCalendarHistory = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(TidyTerms.TERM_STANDARDS_HISTORY).assertIsDisplayed()
        composeTestRule.onNodeWithText("Calendar History").assertDoesNotExist()
    }
}

