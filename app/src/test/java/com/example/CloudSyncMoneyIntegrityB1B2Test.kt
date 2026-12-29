package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreRewardType
import com.example.data.ChoreScheduleType
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.RewardCategory
import com.example.data.RewardItem
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.WalletTransaction
import com.example.data.cloud.ChildTxSettlementOutcome
import com.example.data.cloud.FsTransaction
import com.example.data.cloud.LedgerTransactionIds
import com.example.data.cloud.buildChildTxSettlementMap
import com.example.data.cloud.overlayUnsettledChildTransactionsOnChildProfile
import com.example.data.cloud.parseScreenTimeMinutesFromTitle
import com.example.data.cloud.replayChildTransactionForCloudSettlement
import com.example.data.cloud.selectUnsettledChildTransactionsForParent
import com.example.data.toDomain
import com.example.data.toEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudSyncMoneyIntegrityB1B2Test {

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
    fun b1_splitEarnings_interest_parentMatch_andGiveJar_remainExactWithoutLedgerDistortion(): Unit = runBlocking {
        val settings = FamilySettings(
            familyName = "The Taylors",
            onboarded = true,
            parentPin = "",
            weeklyBudgetPence = 5_000L,
            pointsPerPound = 100L,
            spendSplitPct = 70,
            saveSplitPct = 20,
            giveSplitPct = 10,
            parentMatchPercent = 50
        )
        val child = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 0L,
            savedGoalPence = 0L,
            giveBalancePence = 0L
        )
        val chore = ChoreJob(
            id = "chore_big_clean",
            title = "Deep clean playroom",
            rewardPence = 1_000L,
            rewardType = ChoreRewardType.MONEY.name,
            scheduleType = ChoreScheduleType.ONE_TIME.name,
            status = ChoreStatus.AWAITING_APPROVAL.name,
            claimedByChildId = child.id
        )
        db.dao().upsertSettings(settings.toEntity())
        db.dao().upsertChild(child.toEntity())
        db.dao().upsertChore(chore.toEntity())

        repository.approveChoreAndPayChild(
            chore = chore,
            child = child,
            reopenIfRecurring = false,
            excellentBonus = false,
            settings = settings
        ).getOrThrow()

        val afterChore = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(700L, afterChore.balancePence)
        assertEquals(200L, afterChore.savedGoalPence)
        assertEquals(100L, afterChore.giveBalancePence)

        // Parent locks £2 into Savings Vault with 50% Parent Match -> +£1 match bonus goes to Save jar, NOT Spend
        repository.transferSavingsVault(
            child = afterChore,
            deltaToVaultPence = 200L,
            settings = settings,
            isCloudChildDevice = false
        ).getOrThrow()

        val afterVault = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(500L, afterVault.balancePence)
        assertEquals(500L, afterVault.savedGoalPence) // 200 + 200 + 100 match
        assertEquals(100L, afterVault.giveBalancePence)

        // Child donates £1 from Give jar -> Give jar drops to £0, Spend stays £5
        repository.donateFromGiveJar(afterVault, "Animal Rescue", 100L).getOrThrow()
        val afterGive = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(500L, afterGive.balancePence)
        assertEquals(500L, afterGive.savedGoalPence)
        assertEquals(0L, afterGive.giveBalancePence)
        assertEquals(100L, afterGive.totalDonatedPence)

        // Confirm child overlay with zero unsettled txs preserves parent-authoritative jars verbatim
        val overlaid = overlayUnsettledChildTransactionsOnChildProfile(
            remoteChild = afterGive,
            localChild = afterGive,
            localTransactions = db.dao().getEntireLedger().map { it.toDomain() },
            localUnsettledChildTxIds = emptySet(),
            remoteSettledChildTxIds = emptySet(),
            settings = settings,
            rewardsById = emptyMap(),
            nowMs = System.currentTimeMillis()
        )
        assertEquals(500L, overlaid.balancePence)
        assertEquals(500L, overlaid.savedGoalPence)
        assertEquals(0L, overlaid.giveBalancePence)
    }

    @Test
    fun b2_replayChildTransaction_handlesAllSixTypesAndDeclinesInvalidActions() {
        val nowMs = 1_750_000_000_000L
        val baseSettings = FamilySettings(
            parentMatchPercent = 50,
            sharedGoalTitle = "Zoo Day",
            sharedGoalTargetPence = 2_000L,
            sharedGoalSavedPence = 400L,
            sharedGoalActive = true
        )
        val screenReward = RewardItem(
            id = "rew_screen_30",
            title = "30m Screen Time",
            costPence = 200L,
            category = RewardCategory.SCREEN_TIME.name,
            screenTimeMinutes = 30L
        )
        val startChild = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 1_000L,
            pointsBalance = 1_000L,
            savedGoalPence = 200L,
            giveBalancePence = 300L,
            totalDonatedPence = 50L,
            screenTimeBankMinutes = 15L
        )

        // 1. REDEEM_REWARD (bought screen time via reward metadata)
        val redeemTx = WalletTransaction(
            id = "tx_redeem_1",
            childId = startChild.id,
            childName = startChild.name,
            title = "30m Screen Time (+30m banked)",
            type = TransactionType.REDEEM_REWARD.name,
            amountPence = -200L,
            pointsDelta = -200L,
            status = TransactionStatus.COMPLETED.name,
            rewardId = screenReward.id,
            createdAtEpochMs = nowMs
        )
        val r1 = replayChildTransactionForCloudSettlement(
            tx = redeemTx,
            child = startChild,
            settings = baseSettings,
            rewardsById = mapOf(screenReward.id to screenReward),
            nowMs = nowMs
        )
        assertEquals(ChildTxSettlementOutcome.APPLIED, r1.outcome)
        assertEquals(800L, r1.updatedChild.balancePence)
        assertEquals(800L, r1.updatedChild.pointsBalance)
        assertEquals(45L, r1.updatedChild.screenTimeBankMinutes)

        // 1b. REDEEM_REWARD screen-time fallback when reward doc was later deleted
        val r1Fallback = replayChildTransactionForCloudSettlement(
            tx = redeemTx.copy(rewardId = "deleted_reward"),
            child = startChild,
            settings = baseSettings,
            rewardsById = emptyMap(),
            nowMs = nowMs
        )
        assertEquals(45L, r1Fallback.updatedChild.screenTimeBankMinutes)

        // 2. CASHOUT_REQUEST
        val cashoutTx = WalletTransaction(
            id = "tx_cash_1",
            childId = startChild.id,
            childName = startChild.name,
            title = "Cashout: Pocket Cash",
            type = TransactionType.CASHOUT_REQUEST.name,
            amountPence = -150L,
            pointsDelta = -150L,
            status = TransactionStatus.PENDING_FULFILLMENT.name,
            createdAtEpochMs = nowMs + 1
        )
        val r2 = replayChildTransactionForCloudSettlement(
            tx = cashoutTx,
            child = r1.updatedChild,
            settings = baseSettings,
            rewardsById = emptyMap(),
            nowMs = nowMs + 1
        )
        assertEquals(ChildTxSettlementOutcome.APPLIED, r2.outcome)
        assertEquals(650L, r2.updatedChild.balancePence)

        // 3. VAULT_TRANSFER deposit + deterministic PARENT_MATCH bonus
        val vaultTx = WalletTransaction(
            id = "tx_vault_99",
            childId = startChild.id,
            childName = startChild.name,
            title = "Moved to Savings Vault",
            type = TransactionType.VAULT_TRANSFER.name,
            amountPence = -200L,
            pointsDelta = 0L,
            status = TransactionStatus.COMPLETED.name,
            createdAtEpochMs = nowMs + 2
        )
        val r3 = replayChildTransactionForCloudSettlement(
            tx = vaultTx,
            child = r2.updatedChild,
            settings = baseSettings,
            rewardsById = emptyMap(),
            nowMs = nowMs + 2
        )
        assertEquals(ChildTxSettlementOutcome.APPLIED, r3.outcome)
        assertEquals(450L, r3.updatedChild.balancePence)
        assertEquals(500L, r3.updatedChild.savedGoalPence) // 200 + 200 deposit + 100 match
        val matchBonusTx = requireNotNull(r3.parentMatchBonusTx)
        assertEquals(LedgerTransactionIds.parentMatchForVaultTransfer("tx_vault_99"), matchBonusTx.id)
        assertEquals(TransactionType.PARENT_MATCH.name, matchBonusTx.type)
        assertEquals(100L, matchBonusTx.amountPence)

        // 4. CHARITY_GIFT deducts Give jar only
        val giveTx = WalletTransaction(
            id = "tx_give_1",
            childId = startChild.id,
            childName = startChild.name,
            title = "Donated to Wildlife Fund",
            type = TransactionType.CHARITY_GIFT.name,
            amountPence = -120L,
            pointsDelta = 0L,
            status = TransactionStatus.COMPLETED.name,
            createdAtEpochMs = nowMs + 3
        )
        val r4 = replayChildTransactionForCloudSettlement(
            tx = giveTx,
            child = r3.updatedChild,
            settings = baseSettings,
            rewardsById = emptyMap(),
            nowMs = nowMs + 3
        )
        assertEquals(ChildTxSettlementOutcome.APPLIED, r4.outcome)
        assertEquals(450L, r4.updatedChild.balancePence)
        assertEquals(180L, r4.updatedChild.giveBalancePence)
        assertEquals(170L, r4.updatedChild.totalDonatedPence)

        // 5. FAMILY_GOAL_CONTRIBUTION updates both child balance and sharedGoalSavedPence
        val goalTx = WalletTransaction(
            id = "tx_goal_1",
            childId = startChild.id,
            childName = startChild.name,
            title = "Family Goal: Zoo Day",
            type = TransactionType.FAMILY_GOAL_CONTRIBUTION.name,
            amountPence = -250L,
            pointsDelta = -250L,
            status = TransactionStatus.COMPLETED.name,
            createdAtEpochMs = nowMs + 4
        )
        val r5 = replayChildTransactionForCloudSettlement(
            tx = goalTx,
            child = r4.updatedChild,
            settings = baseSettings,
            rewardsById = emptyMap(),
            nowMs = nowMs + 4
        )
        assertEquals(ChildTxSettlementOutcome.APPLIED, r5.outcome)
        assertTrue(r5.settingsChanged)
        assertEquals(200L, r5.updatedChild.balancePence)
        assertEquals(650L, r5.updatedSettings.sharedGoalSavedPence)

        // 6. SCREEN_TIME_USED deducts minutes from Screen-Time Bank
        val screenUseTx = WalletTransaction(
            id = "tx_screen_1",
            childId = startChild.id,
            childName = startChild.name,
            title = "PS5 2h session (30m)",
            type = TransactionType.SCREEN_TIME_USED.name,
            amountPence = 0L,
            pointsDelta = 0L,
            status = TransactionStatus.COMPLETED.name,
            createdAtEpochMs = nowMs + 5
        )
        val r6 = replayChildTransactionForCloudSettlement(
            tx = screenUseTx,
            child = r5.updatedChild,
            settings = r5.updatedSettings,
            rewardsById = emptyMap(),
            nowMs = nowMs + 5
        )
        assertEquals(ChildTxSettlementOutcome.APPLIED, r6.outcome)
        assertEquals(15L, r6.updatedChild.screenTimeBankMinutes) // 45 - 30
        assertEquals(90L, parseScreenTimeMinutesFromTitle("Tablet session (1h 30m)"))
        assertEquals(120L, parseScreenTimeMinutesFromTitle("TV session (2h)"))

        // 7. DECLINED -> insufficient balance leaves child untouched and marks tx REFUNDED
        val overspendTx = redeemTx.copy(id = "tx_overspend", amountPence = -900L, rewardId = "")
        val declined = replayChildTransactionForCloudSettlement(
            tx = overspendTx,
            child = r6.updatedChild,
            settings = r6.updatedSettings,
            rewardsById = emptyMap(),
            nowMs = nowMs + 6
        )
        assertEquals(ChildTxSettlementOutcome.DECLINED, declined.outcome)
        assertEquals(200L, declined.updatedChild.balancePence)
        assertEquals(TransactionStatus.REFUNDED.name, declined.reconciledTx.status)
        assertNull(declined.parentMatchBonusTx)
    }

    @Test
    fun b2_selectUnsettledChildTransactions_filtersAuthorRoleSettlementAndInFlightState() {
        val members = mapOf(
            "parent_uid" to ("parent" to ""),
            "child_maya_uid" to ("child" to "child_maya")
        )
        val txs = listOf(
            FsTransaction(id = "tx_parent", childId = "child_maya", type = TransactionType.REDEEM_REWARD.name, amountPence = -100L, createdByUid = "parent_uid", createdAtEpochMs = 1L),
            FsTransaction(id = "tx_settled", childId = "child_maya", type = TransactionType.REDEEM_REWARD.name, amountPence = -100L, createdByUid = "child_maya_uid", createdAtEpochMs = 2L),
            FsTransaction(id = "tx_inflight", childId = "child_maya", type = TransactionType.VAULT_TRANSFER.name, amountPence = -100L, createdByUid = "child_maya_uid", createdAtEpochMs = 3L),
            FsTransaction(id = "tx_refunded", childId = "child_maya", type = TransactionType.REDEEM_REWARD.name, amountPence = -100L, status = TransactionStatus.REFUNDED.name, createdByUid = "child_maya_uid", createdAtEpochMs = 4L),
            FsTransaction(id = "tx_wrong_child", childId = "child_leo", type = TransactionType.REDEEM_REWARD.name, amountPence = -100L, createdByUid = "child_maya_uid", createdAtEpochMs = 5L),
            FsTransaction(id = "tx_pending_2", childId = "child_maya", type = TransactionType.SCREEN_TIME_USED.name, amountPence = 0L, createdByUid = "child_maya_uid", createdAtEpochMs = 20L),
            FsTransaction(id = "tx_pending_1", childId = "child_maya", type = TransactionType.VAULT_TRANSFER.name, amountPence = -200L, createdByUid = "child_maya_uid", createdAtEpochMs = 10L)
        )

        val selected = selectUnsettledChildTransactionsForParent(
            remoteTransactions = txs,
            memberRolesByUid = members,
            settledTxIds = setOf("tx_settled"),
            inFlightTxIds = setOf("tx_inflight")
        )
        assertEquals(listOf("tx_pending_1", "tx_pending_2"), selected.map { it.id })

        val settlementMap = buildChildTxSettlementMap("tx_pending_1", "child_maya", "parent_uid", ChildTxSettlementOutcome.APPLIED)
        assertEquals(setOf("txId", "childId", "settledByUid", "outcome", "createdAt"), settlementMap.keys)
        assertEquals("APPLIED", settlementMap["outcome"])
    }

    @Test
    fun b2_childOptimisticOverlay_preventsSnapBackOffline_andReleasesOnceParentSettles() {
        val nowMs = 1_750_000_000_000L
        val settings = FamilySettings(parentMatchPercent = 50)
        val remoteBeforeSettlement = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 1_000L,
            savedGoalPence = 100L,
            screenTimeBankMinutes = 60L,
            updatedAtEpochMs = 1_000L
        )
        val localWithTimer = remoteBeforeSettlement.copy(
            balancePence = 800L,
            savedGoalPence = 300L,
            screenTimeBankMinutes = 30L,
            activeScreenSessionLabel = "Tablet",
            activeScreenSessionTotalSeconds = 1_800L,
            activeScreenSessionRemainingSeconds = 1_500L,
            activeScreenSessionStartedEpochMs = 2_000L,
            updatedAtEpochMs = 2_000L
        )
        val localTxs = listOf(
            WalletTransaction(
                id = "tx_local_vault",
                childId = "child_maya",
                title = "Moved to Savings Vault",
                type = TransactionType.VAULT_TRANSFER.name,
                amountPence = -200L,
                createdAtEpochMs = 1_500L,
                updatedAtEpochMs = 1_500L
            ),
            WalletTransaction(
                id = "tx_local_screen",
                childId = "child_maya",
                title = "Tablet session (30m)",
                type = TransactionType.SCREEN_TIME_USED.name,
                amountPence = 0L,
                createdAtEpochMs = 1_600L,
                updatedAtEpochMs = 1_600L
            )
        )

        // While parent is offline, incoming remote snapshot must NOT snap balance/vault/screen-time back
        val whileUnsettled = overlayUnsettledChildTransactionsOnChildProfile(
            remoteChild = remoteBeforeSettlement,
            localChild = localWithTimer,
            localTransactions = localTxs,
            localUnsettledChildTxIds = setOf("tx_local_vault", "tx_local_screen"),
            remoteSettledChildTxIds = emptySet(),
            settings = settings,
            rewardsById = emptyMap(),
            nowMs = nowMs
        )
        assertEquals(800L, whileUnsettled.balancePence)
        assertEquals(300L, whileUnsettled.savedGoalPence)
        assertEquals(30L, whileUnsettled.screenTimeBankMinutes)
        assertEquals("Tablet", whileUnsettled.activeScreenSessionLabel)
        assertEquals(1_500L, whileUnsettled.activeScreenSessionRemainingSeconds)

        // Once parent settles both txs (including +100p Parent Match bonus), child must NOT double-deduct
        val remoteAfterSettlement = remoteBeforeSettlement.copy(
            balancePence = 800L,
            savedGoalPence = 400L, // 100 + 200 + 100 Parent Match
            screenTimeBankMinutes = 30L,
            updatedAtEpochMs = 3_000L
        )
        val afterSettled = overlayUnsettledChildTransactionsOnChildProfile(
            remoteChild = remoteAfterSettlement,
            localChild = whileUnsettled,
            localTransactions = localTxs,
            localUnsettledChildTxIds = setOf("tx_local_vault", "tx_local_screen"),
            remoteSettledChildTxIds = setOf("tx_local_vault", "tx_local_screen"),
            settings = settings,
            rewardsById = emptyMap(),
            nowMs = nowMs
        )
        assertEquals(800L, afterSettled.balancePence)
        assertEquals(400L, afterSettled.savedGoalPence)
        assertEquals(30L, afterSettled.screenTimeBankMinutes)
    }

    @Test
    fun b2_cloudChildGuards_standardsSignOffOnly_andVaultWithdrawalBlockedAndNoDuplicateMatch(): Unit = runBlocking {
        val settings = FamilySettings(
            familyName = "The Taylors",
            onboarded = true,
            parentPin = "",
            parentMatchPercent = 50,
            weeklyBudgetPence = 2_000L
        )
        val child = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 500L,
            savedGoalPence = 300L,
            currentStreakDays = 2L
        )
        val standards = listOf(
            DailyStandard(id = "std_1", childId = child.id, title = "Make bed", rewardPence = 50L, completedToday = false),
            DailyStandard(id = "std_2", childId = child.id, title = "Brush teeth", rewardPence = 50L, completedToday = false)
        )
        db.dao().upsertSettings(settings.toEntity())
        db.dao().upsertChild(child.toEntity())
        db.dao().upsertStandards(standards.map { it.toEntity() })

        // 1. Cloud child "Complete all" marks standards completedToday = true for parent sign-off WITHOUT faking earnings
        val stdRes = repository.completeAllTodayStandards(
            child = child,
            standards = standards,
            todayDayCode = "M",
            settings = settings,
            requireParentSignOffOnly = true
        ).getOrThrow()
        assertEquals(0L, stdRes.awardedPence)
        assertTrue(db.dao().getAllStandards().all { it.completedToday })
        assertEquals(500L, db.dao().getChildById(child.id)!!.balancePence)
        assertEquals(2L, db.dao().getChildById(child.id)!!.currentStreakDays)
        assertTrue(db.dao().getEntireLedger().isEmpty())

        // 2. Cloud child vault withdrawal is blocked cleanly
        val withdrawRes = repository.transferSavingsVault(
            child = child,
            deltaToVaultPence = -100L,
            settings = settings,
            isCloudChildDevice = true
        )
        assertTrue(withdrawRes.isFailure)
        assertTrue(withdrawRes.exceptionOrNull()?.message.orEmpty().contains("Admin HQ"))
        assertEquals(300L, db.dao().getChildById(child.id)!!.savedGoalPence)
        assertTrue(db.dao().getEntireLedger().isEmpty())

        // 3. Cloud child vault deposit creates ONLY VAULT_TRANSFER (defers PARENT_MATCH to parent settlement)
        val depositBonus = repository.transferSavingsVault(
            child = child,
            deltaToVaultPence = 200L,
            settings = settings,
            isCloudChildDevice = true
        ).getOrThrow()
        assertEquals(0L, depositBonus)
        val afterDeposit = db.dao().getChildById(child.id)!!.toDomain()
        assertEquals(300L, afterDeposit.balancePence)
        assertEquals(500L, afterDeposit.savedGoalPence)
        val ledger = db.dao().getEntireLedger().map { it.toDomain() }
        assertEquals(1, ledger.size)
        assertEquals(TransactionType.VAULT_TRANSFER.name, ledger.single().type)
        assertEquals(-200L, ledger.single().amountPence)
        assertFalse(ledger.any { it.type == TransactionType.PARENT_MATCH.name })
    }
}
