package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildAgeMode
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.LocalProofStore
import com.example.data.StandardPeriod
import com.example.data.TransactionType
import com.example.data.WalletTransaction
import com.example.ui.TidyPayDashboardData
import com.example.ui.components.BulkEveningSignOffSheet
import com.example.ui.components.FairTurnSpinnerSheet
import com.example.ui.screens.EarnMoneyScreen
import com.example.ui.screens.ParentModeScreen
import com.example.ui.screens.WalletAndShopScreen
import com.example.ui.theme.TidyPayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FamilyComfortsUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleChildren(): List<ChildProfile> = listOf(
        ChildProfile(
            id = "c1",
            name = "Alex",
            initial = "A",
            avatarColorHex = "#1A46A0",
            balancePence = 650L,
            advanceOwedPence = 200L,
            advanceWeeklyRepayPence = 100L,
            allowancePaused = true,
            allowancePauseReason = "Holiday week",
            ageMode = ChildAgeMode.EARNER.name
        ),
        ChildProfile(
            id = "c2",
            name = "Sam",
            initial = "S",
            avatarColorHex = "#249F65",
            balancePence = 450L,
            ageMode = ChildAgeMode.EXPLORER.name
        )
    )

    @Test
    fun `fair turn spinner sheet renders and reveals winner banner on spin`() {
        val children = sampleChildren()
        composeTestRule.setContent {
            TidyPayTheme {
                FairTurnSpinnerSheet(
                    children = children,
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fair_turn_spinner_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("spinner_spin_button")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeTestRule.mainClock.advanceTimeBy(3_500L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("spinner_winner_banner").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `bulk evening sign off sheet displays pending counts and confirms`() {
        val children = sampleChildren()
        val standards = listOf(
            DailyStandard(
                id = "s1",
                childId = "c1",
                title = "Brush Teeth",
                period = StandardPeriod.EVENING.name,
                completedToday = false
            )
        )
        var confirmed = false
        composeTestRule.setContent {
            TidyPayTheme {
                BulkEveningSignOffSheet(
                    children = children,
                    standards = standards,
                    chores = emptyList(),
                    onConfirm = { ids, _, _ ->
                        confirmed = ids.contains("c1")
                    },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bulk_evening_signoff_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_bulk_signoff_button")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue(confirmed)
    }

    @Test
    fun `bulk evening sign off sheet enables review for completed unverified standards`() {
        val children = sampleChildren()
        val standards = listOf(
            DailyStandard(
                id = "s_done",
                childId = "c1",
                title = "Make Bed",
                period = StandardPeriod.MORNING.name,
                completedToday = true,
                verifiedByParent = false
            )
        )
        var confirmed = false
        composeTestRule.setContent {
            TidyPayTheme {
                BulkEveningSignOffSheet(
                    children = children,
                    standards = standards,
                    chores = emptyList(),
                    onConfirm = { ids, _, _ ->
                        confirmed = ids.contains("c1")
                    },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_bulk_signoff_button")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue(confirmed)
    }

    @Test
    fun `wallet screen displays iou and paused pills and filters ledger search`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val children = sampleChildren()
        val data = TidyPayDashboardData(
            settings = FamilySettings(id = "primary", familyName = "Taylor Family", onboarded = true),
            children = children,
            activeChild = children.first(),
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = listOf(
                WalletTransaction(
                    id = "tx_gift",
                    childId = "c1",
                    childName = "Alex",
                    title = "Tooth Fairy Surprise",
                    type = TransactionType.GIFT_MONEY.name,
                    amountPence = 200L
                ),
                WalletTransaction(
                    id = "tx_chore",
                    childId = "c1",
                    childName = "Alex",
                    title = "Empty Dishwasher",
                    type = TransactionType.EARN_CHORE.name,
                    amountPence = 150L
                )
            ),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "M",
            todayIsoDate = "2026-12-24",
            isPaydayDay = false
        )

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
        composeTestRule.onNodeWithTag("wallet_iou_status_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wallet_allowance_paused_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wallet_list")
            .performScrollToNode(hasTestTag("wallet_activity_search_input"))
        composeTestRule.onNodeWithTag("wallet_activity_search_input").performTextInput("Tooth Fairy")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("wallet_list")
            .performScrollToNode(androidx.compose.ui.test.hasText("Tooth Fairy Surprise"))
        composeTestRule.onNodeWithText("Tooth Fairy Surprise").assertIsDisplayed()
        composeTestRule.onNodeWithText("Empty Dishwasher").assertDoesNotExist()
    }

    @Test
    fun `earn money screen displays kid proposal button and pending proposals`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val children = sampleChildren()
        val data = TidyPayDashboardData(
            settings = FamilySettings(id = "primary", familyName = "Taylor Family", onboarded = true),
            children = children,
            activeChild = children.first(),
            standards = emptyList(),
            chores = listOf(
                ChoreJob(
                    id = "prop_1",
                    title = "Wash Windows",
                    rewardPence = 300L,
                    status = ChoreStatus.PROPOSED.name,
                    isKidProposal = true,
                    proposedByChildId = "c1"
                )
            ),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "M",
            todayIsoDate = "2026-12-24",
            isPaydayDay = false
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
        composeTestRule.onNodeWithTag("earn_list")
            .performScrollToNode(hasTestTag("kid_proposal_card_prop_1"))
        composeTestRule.onNodeWithTag("kid_proposal_card_prop_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("earn_list")
            .performScrollToNode(hasTestTag("suggest_chore_button"))
        composeTestRule.onNodeWithTag("suggest_chore_button").assertIsDisplayed()
    }

    @Test
    fun `parent mode screen shows hand back button and triggers exit callback`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val children = sampleChildren()
        val data = TidyPayDashboardData(
            settings = FamilySettings(id = "primary", familyName = "Taylor Family", onboarded = true),
            children = children,
            activeChild = children.first(),
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList(),
            todayDayCode = "M",
            todayIsoDate = "2026-12-24",
            isPaydayDay = false
        )
        var exited = false
        composeTestRule.setContent {
            TidyPayTheme {
                ParentModeScreen(
                    data = data,
                    deviceOwnerChildId = "",
                    lastBehaviorUndo = null,
                    proofStore = LocalProofStore(context),
                    proofVersion = 0,
                    proofStorageBytes = 0L,
                    onExitParentMode = { exited = true },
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
        composeTestRule.onNodeWithTag("exit_parent_mode_button").assertIsDisplayed().performClick()
        assertTrue(exited)
    }
}
