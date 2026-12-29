package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreRewardType
import com.example.data.ChoreScheduleType
import com.example.data.ChoreStatus
import com.example.data.FamilySettings
import com.example.data.RolloverCalculator
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.WalletTransaction
import com.example.data.cloud.CloudSessionState
import com.example.data.cloud.LedgerTransactionIds
import com.example.data.cloud.recomputeBalancesFromLedger
import com.example.data.cloud.selectTransactionsToPush
import com.example.data.cloud.syncTransactionWithCloud
import com.example.data.toDomain
import com.example.data.toEntity
import com.example.ui.screens.LinkChildDeviceDialog
import com.example.ui.theme.TidyPayTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudSyncBlockersB6B7B10Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TidyPayDatabase
    private lateinit var repository: TidyPayRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TidyPayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TidyPayRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun b6_getEntireLedger_andVaultSnapshot_doNotTruncateBeyond250Transactions(): Unit = runBlocking {
        val child = ChildProfile(id = "child_1", name = "Maya", balancePence = 0L)
        db.dao().upsertSettings(FamilySettings(familyName = "The Taylors", onboarded = true, parentPin = "").toEntity())
        db.dao().upsertChild(child.toEntity())

        val baseTime = 1_700_000_000_000L
        val txs = (1..300).map { i ->
            WalletTransaction(
                id = "tx_$i",
                childId = child.id,
                childName = child.name,
                title = "Chore #$i",
                type = TransactionType.EARN_CHORE.name,
                amountPence = 10L,
                pointsDelta = 10L,
                status = TransactionStatus.COMPLETED.name,
                createdAtEpochMs = baseTime + i * 1_000L,
                updatedAtEpochMs = baseTime + i * 1_000L
            ).toEntity()
        }
        db.dao().upsertTransactions(txs)

        // Bounded UI feed stays at 250; unbounded reconciliation/export query returns all 300
        assertEquals(250, db.dao().getAllTransactions().size)
        val entireLedger = db.dao().getEntireLedger().map { it.toDomain() }
        assertEquals(300, entireLedger.size)

        val reconciled = recomputeBalancesFromLedger(listOf(child), entireLedger)
        assertEquals(3_000L, reconciled.single().balancePence)
        assertEquals(3_000L, reconciled.single().pointsBalance)

        // Vault snapshot (used for backups, exports, and Cloud Sync migration) preserves full ledger
        val snapshot = repository.createVaultSnapshot().getOrThrow()
        assertEquals(300, snapshot.transactions.size)
    }

    @Test
    fun b7_choreApprovals_useDeterministicIds_andPreventDoublePay(): Unit = runBlocking {
        val settings = FamilySettings(
            familyName = "The Taylors",
            onboarded = true,
            parentPin = "",
            weeklyBudgetPence = 5_000L,
            pointsPerPound = 100L,
            spendSplitPct = 100,
            saveSplitPct = 0,
            giveSplitPct = 0
        )
        val child = ChildProfile(id = "child_maya", name = "Maya", balancePence = 0L, pointsBalance = 0L)
        val oneTimeChore = ChoreJob(
            id = "chore_attic",
            title = "Tidy attic",
            rewardPence = 200L,
            rewardType = ChoreRewardType.MONEY.name,
            scheduleType = ChoreScheduleType.ONE_TIME.name,
            status = ChoreStatus.AWAITING_APPROVAL.name,
            claimedByChildId = child.id
        )
        val weeklyChore = ChoreJob(
            id = "chore_lawn",
            title = "Mow lawn",
            rewardPence = 300L,
            rewardType = ChoreRewardType.MONEY.name,
            scheduleType = ChoreScheduleType.WEEKLY.name,
            status = ChoreStatus.AWAITING_APPROVAL.name,
            claimedByChildId = child.id
        )
        db.dao().upsertSettings(settings.toEntity())
        db.dao().upsertChild(child.toEntity())
        db.dao().upsertChores(listOf(oneTimeChore.toEntity(), weeklyChore.toEntity()))

        // 1) approveChoreAndPayChild uses deterministic ID and is idempotent on repeat
        val firstApprove = repository.approveChoreAndPayChild(
            chore = oneTimeChore,
            child = child,
            reopenIfRecurring = true,
            excellentBonus = false,
            settings = settings
        ).getOrThrow()
        assertEquals(200L, firstApprove.awardedPence)

        val expectedOneTimeId = LedgerTransactionIds.choreApproval(
            "chore_attic",
            "${oneTimeChore.updatedAtEpochMs}_${child.id}"
        )
        assertNotNull(db.dao().getTransactionById(expectedOneTimeId))
        assertEquals(200L, db.dao().getChildById(child.id)?.balancePence)

        // Second approval attempt for same one-time chore must NOT double-pay
        val duplicateApprove = repository.approveChoreAndPayChild(
            chore = oneTimeChore,
            child = db.dao().getChildById(child.id)!!.toDomain(),
            reopenIfRecurring = true,
            excellentBonus = false,
            settings = settings
        ).getOrThrow()
        assertEquals(0L, duplicateApprove.awardedPence)
        assertEquals(200L, db.dao().getChildById(child.id)?.balancePence)
        assertEquals(1, db.dao().getEntireLedger().count { it.id == expectedOneTimeId })

        // 2) bulkEveningSignOff uses deterministic weekly chore ID and is idempotent within the same week
        val summary1 = repository.bulkEveningSignOff(
            childIds = setOf(child.id),
            periodFilter = null,
            approvePendingChores = true,
            todayDayCode = "M",
            settings = settings
        ).getOrThrow()
        assertEquals(1, summary1.choresApproved)

        val expectedWeeklyId = LedgerTransactionIds.choreApproval(
            "chore_lawn",
            RolloverCalculator.formatIsoWeekKey(System.currentTimeMillis())
        )
        assertNotNull(db.dao().getTransactionById(expectedWeeklyId))
        assertEquals(500L, db.dao().getChildById(child.id)?.balancePence)

        // Simulate stale second device putting weekly chore back to AWAITING_APPROVAL in the same week
        db.dao().upsertChore(
            weeklyChore.copy(status = ChoreStatus.AWAITING_APPROVAL.name, claimedByChildId = child.id).toEntity()
        )
        val summary2 = repository.bulkEveningSignOff(
            childIds = setOf(child.id),
            periodFilter = null,
            approvePendingChores = true,
            todayDayCode = "M",
            settings = settings
        ).getOrThrow()
        assertEquals(0, summary2.choresApproved)
        assertEquals(500L, db.dao().getChildById(child.id)?.balancePence)
    }

    @Test
    fun b7_cloudTransactionSync_pushesParentStatusUpdate_andProtectsAgainstRevertOrChildMutation(): Unit = runBlocking {
        val baseTx = WalletTransaction(
            id = "tx_redeem_42",
            childId = "child_maya",
            title = "Movie Night",
            type = TransactionType.REDEEM_REWARD.name,
            amountPence = -250L,
            status = TransactionStatus.REFUNDED.name
        )

        // Parent pushes REFUNDED transition over existing PENDING_FULFILLMENT doc
        var updatedStatus: String? = null
        var createdCount = 0
        val parentUpdated = syncTransactionWithCloud(
            tx = baseTx,
            activeRole = "parent",
            fetchRemoteStatusOrNull = { TransactionStatus.PENDING_FULFILLMENT.name },
            createRemote = { createdCount++ },
            updateRemoteStatus = { updatedStatus = it }
        )
        assertTrue(parentUpdated)
        assertEquals(0, createdCount)
        assertEquals(TransactionStatus.REFUNDED.name, updatedStatus)

        // Child role cannot push status updates on existing transactions
        var childUpdatedStatus: String? = null
        val childAttempt = syncTransactionWithCloud(
            tx = baseTx,
            activeRole = "child",
            fetchRemoteStatusOrNull = { TransactionStatus.PENDING_FULFILLMENT.name },
            createRemote = { createdCount++ },
            updateRemoteStatus = { childUpdatedStatus = it }
        )
        assertFalse(childAttempt)
        assertEquals(null, childUpdatedStatus)

        // Stale parent holding PENDING_FULFILLMENT cannot revert remote REFUNDED status
        var revertedStatus: String? = null
        val staleParentAttempt = syncTransactionWithCloud(
            tx = baseTx.copy(status = TransactionStatus.PENDING_FULFILLMENT.name),
            activeRole = "parent",
            fetchRemoteStatusOrNull = { TransactionStatus.REFUNDED.name },
            createRemote = { createdCount++ },
            updateRemoteStatus = { revertedStatus = it }
        )
        assertFalse(staleParentAttempt)
        assertEquals(null, revertedStatus)

        // selectTransactionsToPush still picks up an old redemption whose status was updated recently
        val oldRefunded = baseTx.copy(
            id = "tx_old_refund",
            createdAtEpochMs = 1_000L,
            updatedAtEpochMs = 9_999_999L
        )
        val newerTxs = (1..55).map { idx ->
            WalletTransaction(
                id = "tx_new_$idx",
                childId = "child_maya",
                title = "Item $idx",
                createdAtEpochMs = 100_000L - idx * 10L,
                updatedAtEpochMs = 100_000L - idx * 10L
            )
        }
        val selected = selectTransactionsToPush(newerTxs + oldRefunded)
        assertTrue(selected.any { it.id == "tx_old_refund" })
    }

    @Test
    fun b10_linkChildDeviceDialog_warnsAboutLocalReplacement_andRequiresParentUnlockWhenLinked() {
        var parentUnlocked by mutableStateOf(false)
        var unlockRequestedCount = 0
        var joinedCode: String? = null

        composeTestRule.setContent {
            TidyPayTheme {
                LinkChildDeviceDialog(
                    cloudSession = CloudSessionState(
                        isSignedIn = true,
                        householdId = "hh_existing_1",
                        role = "parent"
                    ),
                    initialCode = "482910",
                    hasLinkedHousehold = true,
                    isParentModeUnlocked = parentUnlocked,
                    onRequestParentUnlock = { unlockRequestedCount++ },
                    onGoogleSignInSuccess = {},
                    onGoogleSignInError = {},
                    onJoinWithCode = { joinedCode = it },
                    onOpenOfflineNearbySync = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Never auto-redeemed; shows data replacement warning and parent lock gate
        assertEquals(null, joinedCode)
        composeTestRule.onNodeWithTag("child_link_replace_warning").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_link_parent_lock_warning").assertIsDisplayed()
        composeTestRule.onNodeWithTag("child_link_confirm_button").assertIsNotEnabled()
        composeTestRule.onAllNodesWithText("Firebase", substring = true, ignoreCase = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Firestore", substring = true, ignoreCase = true).assertCountEquals(0)

        // Tapping Unlock Admin HQ requests parent unlock
        composeTestRule.onNodeWithTag("child_link_unlock_parent_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, unlockRequestedCount)

        // Once parent unlocks Admin HQ, confirm CTA enables and explicit tap joins with prefilled code
        parentUnlocked = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("child_link_confirm_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        assertEquals("482910", joinedCode)
    }
}
