package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AutoPaydayScheduleHelper
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreScheduleType
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.DeviceRole
import com.example.data.FamilySettings
import com.example.data.PaydayMethod
import com.example.data.RolloverCalculator
import com.example.data.StandardPeriod
import com.example.data.SyncEntityType
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.WalletTransaction
import com.example.data.cloud.CloudHouseholdSyncEngine
import com.example.data.cloud.FsTransaction
import com.example.data.cloud.LedgerTransactionIds
import com.example.data.cloud.filterIncomingTransactionsWithTombstones
import com.example.data.cloud.planParentCloudPush
import com.example.data.cloud.recomputeBalancesFromLedger
import com.example.data.cloud.toParentPrivateSignature
import com.example.data.toDomain
import com.example.data.toEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AutoPaydayRolloverBlocker6B7Test {

    private lateinit var context: Context
    private lateinit var dbA: TidyPayDatabase
    private lateinit var dbB: TidyPayDatabase
    private lateinit var repoA: TidyPayRepository
    private lateinit var repoB: TidyPayRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(CloudHouseholdSyncEngine.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        dbA = Room.inMemoryDatabaseBuilder(context, TidyPayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dbB = Room.inMemoryDatabaseBuilder(context, TidyPayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repoA = TidyPayRepository(context, dbA)
        repoB = TidyPayRepository(context, dbB)
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(CloudHouseholdSyncEngine.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        dbA.close()
        dbB.close()
    }

    @Test
    fun blocker6_reversalUndo_survivesCloudSyncListeners_andKeepsPeriodClosed() = runBlocking {
        val saturday10am = Calendar.getInstance(Locale.UK).apply {
            set(2026, Calendar.NOVEMBER, 14, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val expectedPeriodKey = AutoPaydayScheduleHelper.periodKeyForTimestamp(saturday10am)

        val settings = FamilySettings(
            id = "primary",
            familyName = "The Taylors",
            onboarded = true,
            parentPin = "",
            pinHash = "h",
            pinSalt = "s",
            allowanceEnabled = true,
            weeklyAllowancePence = 500L,
            allowanceRequiresStandards = false,
            spendSplitPct = 80,
            saveSplitPct = 20,
            giveSplitPct = 0,
            autoPaydayEnabled = true,
            autoPaydayDayOfWeek = 6,
            autoPaydayHour = 9
        )
        val maya = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 200L,
            savedGoalPence = 0L,
            advanceOwedPence = 100L,
            advanceWeeklyRepayPence = 100L
        )
        dbA.dao().upsertSettings(settings.toEntity())
        dbA.dao().upsertChild(maya.toEntity())

        val runOutcome = repoA.runScheduledAutoPaydayIfDue(nowMs = saturday10am).getOrThrow()
        assertTrue(runOutcome.executed)
        val paidDelta = runOutcome.batch!!.paidChildren.single()
        assertEquals(listOf(
            LedgerTransactionIds.allowance("child_maya", expectedPeriodKey),
            LedgerTransactionIds.advanceRepayment("child_maya", expectedPeriodKey)
        ), paidDelta.transactionIds)

        // Undo emits reversal ledger entries without deleting rows or recording TRANSACTION tombstones
        val undone = repoA.undoLastAutoPaydayBatch().getOrThrow()
        assertNotNull(undone)
        assertTrue(undone!!.undone)

        val mayaAfterUndo = dbA.dao().getChildById("child_maya")!!.toDomain()
        assertEquals(200L, mayaAfterUndo.balancePence)
        assertEquals(0L, mayaAfterUndo.savedGoalPence)
        assertEquals(100L, mayaAfterUndo.advanceOwedPence)
        assertEquals(100L, mayaAfterUndo.advanceWeeklyRepayPence)

        val settingsAfterUndo = dbA.dao().getSettings()!!.toDomain()
        assertEquals(expectedPeriodKey, settingsAfterUndo.lastAutoPaydayPeriodKey)
        assertEquals(expectedPeriodKey, settingsAfterUndo.lastAllowanceWeekKey)

        val txsAfterUndo = dbA.dao().getEntireLedger().map { it.toDomain() }
        val expectedUndoId = LedgerTransactionIds.paydayUndo("child_maya", expectedPeriodKey)
        val expectedUndoIouId = LedgerTransactionIds.paydayUndoIou("child_maya", expectedPeriodKey)
        assertEquals(
            setOf(
                LedgerTransactionIds.allowance("child_maya", expectedPeriodKey),
                LedgerTransactionIds.advanceRepayment("child_maya", expectedPeriodKey),
                expectedUndoId,
                expectedUndoIouId
            ),
            txsAfterUndo.map { it.id }.toSet()
        )
        assertTrue(dbA.dao().getAllTombstones().none { it.entityType == SyncEntityType.TRANSACTION })

        // Recomputing balance across the entire ledger (+400 -100 -400 +100) yields net 0 change
        val ledgerRecomputed = recomputeBalancesFromLedger(
            listOf(ChildProfile(id = "child_maya", name = "Maya", balancePence = 999L, pointsBalance = 999L)),
            txsAfterUndo
        ).single()
        assertEquals(0L, ledgerRecomputed.balancePence)
        assertEquals(0L, ledgerRecomputed.pointsBalance)

        // Cloud push queues ONLY the reversal transactions + updated child/settings (never deletes)
        val remoteTxsBeforeUndo = mapOf(
            LedgerTransactionIds.allowance("child_maya", expectedPeriodKey) to FsTransaction(
                id = LedgerTransactionIds.allowance("child_maya", expectedPeriodKey),
                childId = "child_maya",
                status = TransactionStatus.COMPLETED.name
            ),
            LedgerTransactionIds.advanceRepayment("child_maya", expectedPeriodKey) to FsTransaction(
                id = LedgerTransactionIds.advanceRepayment("child_maya", expectedPeriodKey),
                childId = "child_maya",
                status = TransactionStatus.COMPLETED.name
            )
        )
        val pushPlan = planParentCloudPush(
            snapshot = repoA.createVaultSnapshot().getOrThrow(),
            remoteIdsByCollection = mapOf("children" to setOf("child_maya")),
            remoteDocUpdatedAt = mapOf("children/child_maya" to saturday10am),
            loadedCollections = setOf("children"),
            remoteHouseholdUpdatedAtEpochMs = saturday10am,
            householdDocLoaded = true,
            isOwner = true,
            remoteParentPrivateSignature = settingsAfterUndo.toParentPrivateSignature(),
            parentPrivateLoaded = true,
            syncedTombstoneKeys = emptySet(),
            remoteTransactionsById = remoteTxsBeforeUndo,
            transactionsSnapshotLoaded = true
        )
        assertTrue(pushPlan.deleteOps.isEmpty())
        assertEquals(setOf(expectedUndoId, expectedUndoIouId), pushPlan.transactionsToPush.map { it.id }.toSet())

        // Neither Auto-Payday nor weekly rollover reopens the undone period
        val retryPayday = repoA.runScheduledAutoPaydayIfDue(nowMs = saturday10am + 3_600_000L).getOrThrow()
        assertFalse(retryPayday.executed)
        assertTrue(retryPayday.alreadyRanThisPeriod)
        val weekIso = RolloverCalculator.formatIsoWeekKey(saturday10am)
        val rolloverRan = repoA.performAutoRolloversIfNeeded(
            settings = settingsAfterUndo,
            children = listOf(mayaAfterUndo),
            standards = emptyList(),
            chores = emptyList(),
            todayDateKey = RolloverCalculator.formatIsoDateKey(saturday10am),
            yesterdayDateKey = RolloverCalculator.formatYesterdayIsoDateKey(saturday10am),
            currentWeekKey = weekIso
        ).getOrThrow()
        assertFalse(rolloverRan)
        assertEquals(200L, dbA.dao().getChildById("child_maya")!!.balancePence)

        // Legacy TRANSACTION tombstones (if any pre-existed) are filtered by incoming listener helper
        val filtered = filterIncomingTransactionsWithTombstones(
            incomingTxs = listOf(
                WalletTransaction(id = "tx_legacy", updatedAtEpochMs = 1_000L),
                WalletTransaction(id = expectedUndoId, updatedAtEpochMs = 2_000L)
            ),
            pendingTxTombstones = mapOf("tx_legacy" to 1_500L)
        )
        assertEquals(listOf(expectedUndoId), filtered.map { it.id })
    }

    @Test
    fun blocker7_childDevicesNeverExecuteRolloversOrAutoPayday() = runBlocking {
        val saturday10am = Calendar.getInstance(Locale.UK).apply {
            set(2026, Calendar.NOVEMBER, 14, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val childRoleSettings = FamilySettings(
            id = "primary",
            familyName = "The Taylors",
            onboarded = true,
            deviceRole = DeviceRole.LINKED_CHILD.name,
            lastDailyResetDate = "2026-11-01",
            lastWeeklyResetKey = "2026-W44",
            lastInterestWeekKey = "2026-W44",
            lastAllowanceWeekKey = "2026-W44",
            savingsInterestRateBps = 500,
            allowanceEnabled = true,
            weeklyAllowancePence = 500L,
            allowanceRequiresStandards = false,
            autoPaydayEnabled = true,
            autoPaydayDayOfWeek = 6,
            autoPaydayHour = 9
        )
        val maya = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 300L,
            savedGoalPence = 1000L,
            weekCompletedDays = listOf("M", "T")
        )
        val doneStd = DailyStandard(
            id = "std_1",
            childId = "child_maya",
            title = "Make bed",
            period = StandardPeriod.MORNING.name,
            completedToday = true
        )
        val approvedChore = ChoreJob(
            id = "chore_1",
            title = "Dishes",
            scheduleType = ChoreScheduleType.DAILY.name,
            status = ChoreStatus.APPROVED.name
        )

        dbA.dao().upsertSettings(childRoleSettings.toEntity())
        dbA.dao().upsertChild(maya.toEntity())
        dbA.dao().upsertStandard(doneStd.toEntity())
        dbA.dao().upsertChore(approvedChore.toEntity())

        // 1) LINKED_CHILD in Room refuses rollovers and Auto-Payday (even forceRun = true)
        val rolledChildRole = repoA.performAutoRolloversIfNeeded(
            settings = childRoleSettings,
            children = listOf(maya),
            standards = listOf(doneStd),
            chores = listOf(approvedChore),
            todayDateKey = "2026-11-14",
            yesterdayDateKey = "2026-11-13",
            currentWeekKey = "2026-W46"
        ).getOrThrow()
        assertFalse("Linked child device must never execute rollovers", rolledChildRole)

        val paydayChildRole = repoA.runScheduledAutoPaydayIfDue(nowMs = saturday10am, forceRun = true).getOrThrow()
        assertFalse("Linked child device must never execute Auto-Payday", paydayChildRole.executed)
        assertTrue(paydayChildRole.disabled)
        assertTrue(dbA.dao().getAllStandards().single().completedToday)
        assertEquals(ChoreStatus.APPROVED.name, dbA.dao().getAllChores().single().status)
        assertEquals(300L, dbA.dao().getChildById("child_maya")!!.balancePence)
        assertTrue(dbA.dao().getEntireLedger().isEmpty())

        // 2) Cloud child role in SharedPreferences also blocks rollovers & Auto-Payday even before settings flip
        val hubSettingsBeforeSync = childRoleSettings.copy(deviceRole = DeviceRole.PARENT_HUB.name)
        dbB.dao().upsertSettings(hubSettingsBeforeSync.toEntity())
        dbB.dao().upsertChild(maya.toEntity())
        context.getSharedPreferences(CloudHouseholdSyncEngine.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(CloudHouseholdSyncEngine.KEY_ROLE, "child").commit()

        val rolledCloudRole = repoB.performAutoRolloversIfNeeded(
            settings = hubSettingsBeforeSync,
            children = listOf(maya),
            standards = emptyList(),
            chores = emptyList(),
            todayDateKey = "2026-11-14",
            yesterdayDateKey = "2026-11-13",
            currentWeekKey = "2026-W46"
        ).getOrThrow()
        assertFalse("Cloud child role must block rollovers even before Room flips role", rolledCloudRole)

        val paydayCloudRole = repoB.runScheduledAutoPaydayIfDue(nowMs = saturday10am, forceRun = true).getOrThrow()
        assertFalse(paydayCloudRole.executed)
        assertTrue(paydayCloudRole.disabled)
        assertTrue(dbB.dao().getEntireLedger().isEmpty())
    }

    @Test
    fun blocker7_twoParentRolloverAndPayday_produceIdenticalDeterministicIds_andPreventDoubleCredit() = runBlocking {
        val currentWeekKey = "2026-W46"
        val baseSettings = FamilySettings(
            id = "primary",
            familyName = "The Taylors",
            onboarded = true,
            lastDailyResetDate = "2026-11-08",
            lastWeeklyResetKey = "2026-W45",
            lastInterestWeekKey = "2026-W45",
            lastAllowanceWeekKey = "2026-W45",
            savingsInterestRateBps = 500, // 5%
            allowanceEnabled = true,
            weeklyAllowancePence = 500L,
            allowanceRequiresStandards = false,
            spendSplitPct = 80,
            saveSplitPct = 20,
            giveSplitPct = 0
        )
        val maya = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 200L,
            savedGoalPence = 1000L,
            advanceOwedPence = 100L,
            advanceWeeklyRepayPence = 100L
        )

        // Both Parent A and Parent B wake up independently on Monday of 2026-W46
        dbA.dao().upsertSettings(baseSettings.toEntity())
        dbA.dao().upsertChild(maya.toEntity())
        dbB.dao().upsertSettings(baseSettings.toEntity())
        dbB.dao().upsertChild(maya.toEntity())

        assertTrue(
            repoA.performAutoRolloversIfNeeded(
                settings = baseSettings,
                children = listOf(maya),
                standards = emptyList(),
                chores = emptyList(),
                todayDateKey = "2026-11-09",
                yesterdayDateKey = "2026-11-08",
                currentWeekKey = currentWeekKey
            ).getOrThrow()
        )
        assertTrue(
            repoB.performAutoRolloversIfNeeded(
                settings = baseSettings,
                children = listOf(maya),
                standards = emptyList(),
                chores = emptyList(),
                todayDateKey = "2026-11-09",
                yesterdayDateKey = "2026-11-08",
                currentWeekKey = currentWeekKey
            ).getOrThrow()
        )

        val txsA = dbA.dao().getEntireLedger().map { it.toDomain() }
        val txsB = dbB.dao().getEntireLedger().map { it.toDomain() }
        val expectedIds = setOf(
            LedgerTransactionIds.interest("child_maya", currentWeekKey),
            LedgerTransactionIds.allowance("child_maya", currentWeekKey),
            LedgerTransactionIds.advanceRepayment("child_maya", currentWeekKey)
        )
        assertEquals(expectedIds, txsA.map { it.id }.toSet())
        assertEquals(
            "Both parents must produce identical deterministic IDs so Firestore rejects duplicates",
            expectedIds,
            txsB.map { it.id }.toSet()
        )

        // Simulate Parent B receiving Parent A's synced transactions while Parent B's week keys lagged:
        // running rollover again on Parent B must NOT double-credit interest, allowance, or IOU repayment!
        val updatedMayaAfterA = dbA.dao().getChildById("child_maya")!!.toDomain()
        val rolledAgain = repoB.performAutoRolloversIfNeeded(
            settings = baseSettings, // deliberately stale week keys
            children = listOf(updatedMayaAfterA),
            standards = emptyList(),
            chores = emptyList(),
            todayDateKey = "2026-11-10",
            yesterdayDateKey = "2026-11-09",
            currentWeekKey = currentWeekKey
        ).getOrThrow()
        assertTrue(rolledAgain) // daily date updated, but zero duplicate payouts!
        val childB = dbB.dao().getChildById("child_maya")!!.toDomain()
        assertEquals(updatedMayaAfterA.balancePence, childB.balancePence)
        assertEquals(updatedMayaAfterA.savedGoalPence, childB.savedGoalPence)
        assertEquals(updatedMayaAfterA.advanceOwedPence, childB.advanceOwedPence)

        // Manual paydayPayoutChild / settlePaydayBatch also uses deterministic LedgerTransactionIds.paydayPayout
        repoA.paydayPayoutChild(updatedMayaAfterA, pointsPerPound = 100L).getOrThrow()
        val payoutTxs = dbA.dao().getEntireLedger().filter { it.type == TransactionType.PAYDAY_PAYOUT.name }
        assertEquals(1, payoutTxs.size)
        assertTrue(payoutTxs.single().id.startsWith("tx_payday_child_maya_"))
    }
}
