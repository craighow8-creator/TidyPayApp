package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreRewardType
import com.example.data.ChoreScheduleType
import com.example.data.ChoreStatus
import com.example.data.FamilySettings
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.TransactionType
import com.example.data.cloud.LedgerTransactionIds
import com.example.data.toDomain
import com.example.data.toEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChoreApprovalBlocker3Test {

    private lateinit var context: Context
    private lateinit var db: TidyPayDatabase
    private lateinit var repository: TidyPayRepository

    private val defaultSettings = FamilySettings(
        familyName = "The Taylors",
        onboarded = true,
        parentPin = "",
        weeklyBudgetPence = 5_000L,
        pointsPerPound = 100L,
        spendSplitPct = 100,
        saveSplitPct = 0,
        giveSplitPct = 0
    )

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
    fun b3_sharedRotatingChore_paysBothSiblingsSameDay(): Unit = runBlocking {
        val maya = ChildProfile(id = "child_maya", name = "Maya", balancePence = 0L)
        val leo = ChildProfile(id = "child_leo", name = "Leo", balancePence = 0L)
        db.dao().upsertSettings(defaultSettings.toEntity())
        db.dao().upsertChildren(listOf(maya.toEntity(), leo.toEntity()))

        val dishesT1 = 1_750_000_001_000L
        val sharedChore = ChoreJob(
            id = "chore_dishes",
            title = "Empty dishwasher",
            rewardPence = 200L,
            rewardType = ChoreRewardType.MONEY.name,
            scheduleType = ChoreScheduleType.DAILY.name,
            status = ChoreStatus.AWAITING_APPROVAL.name,
            claimedByChildId = maya.id,
            assignedChildId = maya.id,
            rotationChildIds = listOf(maya.id, leo.id),
            rotationCursor = 0,
            updatedAtEpochMs = dishesT1
        )
        db.dao().upsertChore(sharedChore.toEntity())

        // 1. Maya's turn is approved & reopened for Leo on the same day
        val mayaPay = repository.approveChoreAndPayChild(
            chore = sharedChore,
            child = maya,
            reopenIfRecurring = true,
            excellentBonus = false,
            settings = defaultSettings
        ).getOrThrow()
        assertEquals(200L, mayaPay.awardedPence)
        assertEquals(200L, db.dao().getChildById(maya.id)!!.balancePence)

        val reopened = db.dao().getChoreById(sharedChore.id)!!.toDomain()
        assertEquals(ChoreStatus.AVAILABLE.name, reopened.status)
        assertEquals(leo.id, reopened.assignedChildId)

        // 2. Leo completes & submits the SAME daily chore on the same day -> Leo must also get £2.00
        val dishesT2 = dishesT1 + 60_000L
        val leoSubmission = reopened.copy(
            status = ChoreStatus.AWAITING_APPROVAL.name,
            claimedByChildId = leo.id,
            updatedAtEpochMs = dishesT2
        )
        db.dao().upsertChore(leoSubmission.toEntity())

        val leoPay = repository.approveChoreAndPayChild(
            chore = leoSubmission,
            child = leo,
            reopenIfRecurring = true,
            excellentBonus = false,
            settings = defaultSettings
        ).getOrThrow()
        assertEquals(200L, leoPay.awardedPence)
        assertEquals(200L, db.dao().getChildById(leo.id)!!.balancePence)

        val earnTxs = db.dao().getEntireLedger().filter { it.type == TransactionType.EARN_CHORE.name }
        assertEquals(2, earnTxs.size)
        assertEquals(setOf(maya.id, leo.id), earnTxs.map { it.childId }.toSet())
    }

    @Test
    fun b3_repeatCompletionAfterCooldown_sameChildSameDay_paysSecondTime(): Unit = runBlocking {
        val maya = ChildProfile(id = "child_maya", name = "Maya", balancePence = 0L)
        db.dao().upsertSettings(defaultSettings.toEntity())
        db.dao().upsertChild(maya.toEntity())

        val morningSubmitMs = 1_750_000_010_000L
        val sweepChore = ChoreJob(
            id = "chore_sweep",
            title = "Sweep kitchen floor",
            rewardPence = 150L,
            rewardType = ChoreRewardType.MONEY.name,
            scheduleType = ChoreScheduleType.DAILY.name,
            cooldownHours = 2L,
            status = ChoreStatus.AWAITING_APPROVAL.name,
            claimedByChildId = maya.id,
            updatedAtEpochMs = morningSubmitMs
        )
        db.dao().upsertChore(sweepChore.toEntity())

        // Morning completion approved
        val firstPay = repository.approveChoreAndPayChild(
            chore = sweepChore,
            child = maya,
            reopenIfRecurring = true,
            excellentBonus = false,
            settings = defaultSettings
        ).getOrThrow()
        assertEquals(150L, firstPay.awardedPence)
        assertEquals(150L, db.dao().getChildById(maya.id)!!.balancePence)

        // Cooldown expires / parent unlocks, Maya claims and submits again later the same day
        repository.unlockChoreCooldown(sweepChore.id).getOrThrow()
        val afternoonSubmitMs = morningSubmitMs + 7_200_000L
        val secondSubmission = db.dao().getChoreById(sweepChore.id)!!.toDomain().copy(
            status = ChoreStatus.AWAITING_APPROVAL.name,
            claimedByChildId = maya.id,
            updatedAtEpochMs = afternoonSubmitMs
        )
        db.dao().upsertChore(secondSubmission.toEntity())

        val secondPay = repository.approveChoreAndPayChild(
            chore = secondSubmission,
            child = db.dao().getChildById(maya.id)!!.toDomain(),
            reopenIfRecurring = true,
            excellentBonus = false,
            settings = defaultSettings
        ).getOrThrow()
        assertEquals(150L, secondPay.awardedPence)
        assertEquals(300L, db.dao().getChildById(maya.id)!!.balancePence)
        assertEquals(2, db.dao().getEntireLedger().count { it.type == TransactionType.EARN_CHORE.name })
    }

    @Test
    fun b3_concurrentParentApprovals_remainIdempotent_andTimestampFirstPreservesKeyUniqueness(): Unit = runBlocking {
        // Long IDs verify 48-char truncation still separates distinct timestamps when timestamp comes first
        val t1 = 1_750_000_001_234L
        val t2 = 1_750_000_009_999L
        val longChildId = "child_very_long_profile_identifier_1234567890_suffix"
        val key1 = LedgerTransactionIds.choreApproval("chore_shared", "${t1}_$longChildId")
        val key2 = LedgerTransactionIds.choreApproval("chore_shared", "${t2}_$longChildId")
        assertNotEquals(key1, key2)

        val maya = ChildProfile(id = "child_maya", name = "Maya", balancePence = 0L)
        db.dao().upsertSettings(defaultSettings.toEntity())
        db.dao().upsertChild(maya.toEntity())

        val submissionMs = 1_750_000_100_000L
        val weeklyChore = ChoreJob(
            id = "chore_lawn",
            title = "Mow front lawn",
            rewardPence = 300L,
            rewardType = ChoreRewardType.MONEY.name,
            scheduleType = ChoreScheduleType.WEEKLY.name,
            status = ChoreStatus.AWAITING_APPROVAL.name,
            claimedByChildId = maya.id,
            updatedAtEpochMs = submissionMs
        )
        db.dao().upsertChore(weeklyChore.toEntity())

        // Parent A's deterministic ID matches Parent B's deterministic ID for the exact same submission
        val expectedTxId = LedgerTransactionIds.choreApproval(
            weeklyChore.id,
            "${submissionMs}_${maya.id}"
        )

        // Parent 1 approves -> pays 300p and reopens recurring chore
        val firstApprove = repository.approveChoreAndPayChild(
            chore = weeklyChore,
            child = maya,
            reopenIfRecurring = true,
            excellentBonus = false,
            settings = defaultSettings
        ).getOrThrow()
        assertEquals(300L, firstApprove.awardedPence)
        assertEquals(expectedTxId, db.dao().getEntireLedger().single().id)

        // Repeat tap on same phone right afterward must award £0
        val samePhoneDoubleTap = repository.approveChoreAndPayChild(
            chore = weeklyChore,
            child = db.dao().getChildById(maya.id)!!.toDomain(),
            reopenIfRecurring = true,
            excellentBonus = false,
            settings = defaultSettings
        ).getOrThrow()
        assertEquals(0L, samePhoneDoubleTap.awardedPence)
        assertEquals(300L, db.dao().getChildById(maya.id)!!.balancePence)

        // Simulate Parent B still seeing AWAITING_APPROVAL at submissionMs AFTER Parent A's tx synced to Parent B
        db.dao().upsertChore(weeklyChore.toEntity())
        val syncedSecondParentApprove = repository.approveChoreAndPayChild(
            chore = weeklyChore,
            child = db.dao().getChildById(maya.id)!!.toDomain(),
            reopenIfRecurring = true,
            excellentBonus = false,
            settings = defaultSettings
        ).getOrThrow()
        assertEquals(0L, syncedSecondParentApprove.awardedPence)
        assertEquals(300L, db.dao().getChildById(maya.id)!!.balancePence)
        assertEquals(1, db.dao().getEntireLedger().count { it.id == expectedTxId })
    }
}
