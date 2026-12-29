package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuditStatus
import com.example.data.ChildProfile
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.RepositoryAuditOverrideAction
import com.example.data.StandardPeriod
import com.example.data.StandardTaskState
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.VaultSnapshot
import com.example.data.cloud.buildChildSyncOperations
import com.example.data.cloud.buildParentSyncOperations
import com.example.data.cloud.mergeRemoteSnapshotSafely
import com.example.data.toDomain
import com.example.data.toEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression tests for Daily Standard persistence & Cloud Sync rollback protection
 * specifically covering "Brush teeth & bedtime routine" (EVENING) under clock skew,
 * same-millisecond updates, parent audit verify/override, and snapshot listener merges.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DailyStandardPersistenceRegressionTest {

    private lateinit var context: Context
    private lateinit var db: TidyPayDatabase
    private lateinit var repo: TidyPayRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TidyPayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TidyPayRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun bedtimeStandard(
        id: String = "std_bedtime",
        childId: String = "child_maya",
        updatedAtEpochMs: Long = System.currentTimeMillis(),
        inProgressToday: Boolean = false,
        completedToday: Boolean = false,
        verifiedByParent: Boolean = false,
        auditStatus: String = AuditStatus.NONE.name,
        auditPrevCompleted: Boolean = false
    ) = DailyStandard(
        id = id,
        childId = childId,
        title = "Brush teeth & bedtime routine",
        description = "Ready for bed calmly and on time",
        period = StandardPeriod.EVENING.name,
        steps = listOf("Brush teeth thoroughly for 2 minutes", "Put screens away on charge"),
        rewardPence = 50L,
        sortOrder = 3L,
        inProgressToday = inProgressToday,
        completedToday = completedToday,
        verifiedByParent = verifiedByParent,
        auditStatus = auditStatus,
        auditPrevCompleted = auditPrevCompleted,
        createdAtEpochMs = updatedAtEpochMs - 10_000L,
        updatedAtEpochMs = updatedAtEpochMs
    )

    private fun seedFamily(futureSkewMs: Long = 0L): Pair<ChildProfile, DailyStandard> = runBlocking {
        val skewedTs = System.currentTimeMillis() + futureSkewMs
        val child = ChildProfile(
            id = "child_maya",
            name = "Maya",
            initial = "M",
            avatarColorHex = "#5B4FE9",
            updatedAtEpochMs = skewedTs
        )
        val settings = FamilySettings(
            familyName = "Taylors",
            onboarded = true,
            updatedAtEpochMs = skewedTs
        )
        val bedtime = bedtimeStandard(updatedAtEpochMs = skewedTs)
        db.dao().upsertSettings(settings.toEntity())
        db.dao().upsertChild(child.toEntity())
        db.dao().upsertStandard(bedtime.toEntity())
        child to bedtime
    }

    @Test
    fun childStartAndComplete_bedtimeRoutine_advancesMonotonicallyEvenWithFutureClockSkew() = runBlocking {
        val futureSkewMs = 5 * 60_000L // Remote doc is 5 minutes ahead of local clock
        val (child, remoteBedtime) = seedFamily(futureSkewMs = futureSkewMs)

        // Child taps Start on "Brush teeth & bedtime routine"
        val startRes = repo.setStandardState(remoteBedtime, StandardTaskState.IN_PROGRESS, listOf(remoteBedtime))
        assertTrue(startRes.isSuccess)
        val afterStart = db.dao().getStandardById(remoteBedtime.id)!!.toDomain()
        assertEquals(StandardTaskState.IN_PROGRESS, afterStart.taskState)
        assertTrue("Timestamp must strictly beat skewed remote doc", afterStart.updatedAtEpochMs > remoteBedtime.updatedAtEpochMs)

        // Verify child sync builder DOES emit the update (not silently dropped!)
        val childStartSnap = VaultSnapshot(
            settings = db.dao().getSettings()!!.toDomain(),
            children = listOf(child),
            standards = listOf(afterStart),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )
        val childStartOps = buildChildSyncOperations(
            snapshot = childStartSnap,
            linkedChildId = child.id,
            remoteIdsByCollection = mapOf("standards" to setOf(remoteBedtime.id)),
            remoteDocUpdatedAt = mapOf("standards/${remoteBedtime.id}" to remoteBedtime.updatedAtEpochMs),
            remoteChoreSnapshotState = emptyMap(),
            syncedTombstoneKeys = emptySet()
        )
        assertTrue(
            "Child start op must be pushed to Firestore",
            childStartOps.any { it.collection == "standards" && it.docId == remoteBedtime.id && it.payload["inProgressToday"] == true }
        )

        // Stale remote snapshot arrives with NOT_STARTED -> must NOT revert IN_PROGRESS
        val overwrittenEvents = mutableListOf<String>()
        val mergedAfterStart = mergeRemoteSnapshotSafely(
            collection = "standards",
            remoteItems = listOf(remoteBedtime),
            localItems = listOf(afterStart),
            remoteKnownIds = setOf(remoteBedtime.id),
            remoteKnownUpdatedAt = mapOf("standards/${remoteBedtime.id}" to remoteBedtime.updatedAtEpochMs),
            lastCloudSyncEpochMs = remoteBedtime.updatedAtEpochMs,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs },
            canLocalCreateInCollection = false,
            canLocalUpdateItem = { it.childId == child.id },
            onLocalOverwritten = { local, _, _, _, _ -> overwrittenEvents += local.id }
        )
        assertEquals(StandardTaskState.IN_PROGRESS, mergedAfterStart.single().taskState)
        assertTrue("Local IN_PROGRESS edit must not be overwritten", overwrittenEvents.isEmpty())

        // Child taps Done
        val doneRes = repo.setStandardState(afterStart, StandardTaskState.COMPLETED, listOf(afterStart))
        assertTrue(doneRes.isSuccess)
        val afterDone = db.dao().getStandardById(remoteBedtime.id)!!.toDomain()
        assertEquals(StandardTaskState.COMPLETED, afterDone.taskState)
        assertTrue(afterDone.completedToday)
        assertTrue(afterDone.updatedAtEpochMs > afterStart.updatedAtEpochMs)

        // Stale remote snapshot still NOT_STARTED -> must stay COMPLETED
        val mergedAfterDone = mergeRemoteSnapshotSafely(
            collection = "standards",
            remoteItems = listOf(remoteBedtime),
            localItems = listOf(afterDone),
            remoteKnownIds = setOf(remoteBedtime.id),
            remoteKnownUpdatedAt = mapOf("standards/${remoteBedtime.id}" to remoteBedtime.updatedAtEpochMs),
            lastCloudSyncEpochMs = remoteBedtime.updatedAtEpochMs,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs },
            canLocalCreateInCollection = false,
            canLocalUpdateItem = { it.childId == child.id }
        )
        assertEquals(StandardTaskState.COMPLETED, mergedAfterDone.single().taskState)
        assertTrue(mergedAfterDone.single().completedToday)
    }

    @Test
    fun parentVerifyAndOverride_bedtimeRoutine_persistsAndEmitsParentPushUnderClockSkew() = runBlocking {
        val futureSkewMs = 10 * 60_000L // Remote doc is 10 minutes ahead
        val (child, remoteBedtime) = seedFamily(futureSkewMs = futureSkewMs)

        // Parent taps Verify checkmark in ChildAuditSheet even with stale remote timestamp
        val verifyRes = repo.verifyOrFlagStandard(
            standard = remoteBedtime,
            completedToday = true,
            verifiedByParent = true,
            flaggedNote = ""
        )
        assertTrue(verifyRes.isSuccess)
        val verified = db.dao().getStandardById(remoteBedtime.id)!!.toDomain()
        assertTrue(verified.completedToday)
        assertTrue(verified.verifiedByParent)
        assertTrue(verified.updatedAtEpochMs > remoteBedtime.updatedAtEpochMs)

        // Parent sync builder must emit the update
        val parentOps = buildParentSyncOperations(
            snapshot = VaultSnapshot(
                settings = db.dao().getSettings()!!.toDomain(),
                children = listOf(child),
                standards = listOf(verified),
                chores = emptyList(),
                rewards = emptyList(),
                transactions = emptyList(),
                spotChecks = emptyList(),
                issues = emptyList(),
                behaviorPresets = emptyList(),
                notices = emptyList()
            ),
            remoteIdsByCollection = mapOf("standards" to setOf(remoteBedtime.id)),
            remoteDocUpdatedAt = mapOf("standards/${remoteBedtime.id}" to remoteBedtime.updatedAtEpochMs),
            loadedCollections = setOf("standards"),
            serverLoadedCollections = setOf("standards"),
            lastCloudSyncEpochMs = remoteBedtime.updatedAtEpochMs
        )
        assertTrue(
            "Parent verify op must be pushed to Firestore",
            parentOps.any {
                it.collection == "standards" &&
                    it.docId == remoteBedtime.id &&
                    it.payload["completedToday"] == true &&
                    it.payload["verifiedByParent"] == true
            }
        )

        // Stale remote snapshot (NOT_STARTED) arrives -> must NOT revert Verified back to Not Started
        val mergedAfterVerify = mergeRemoteSnapshotSafely(
            collection = "standards",
            remoteItems = listOf(remoteBedtime),
            localItems = listOf(verified),
            remoteKnownIds = setOf(remoteBedtime.id),
            remoteKnownUpdatedAt = mapOf("standards/${remoteBedtime.id}" to remoteBedtime.updatedAtEpochMs),
            lastCloudSyncEpochMs = remoteBedtime.updatedAtEpochMs,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs },
            canLocalCreateInCollection = true,
            canLocalUpdateItem = { true }
        )
        assertTrue(mergedAfterVerify.single().completedToday)
        assertTrue(mergedAfterVerify.single().verifiedByParent)

        // Now test Parent Audit failure -> Override MANUAL_APPROVE under future skew
        val failedTs = verified.updatedAtEpochMs + 120_000L
        val failedStd = verified.copy(
            completedToday = false,
            inProgressToday = false,
            verifiedByParent = false,
            auditStatus = AuditStatus.FAILED.name,
            auditNote = "Skipped brushing",
            auditDateKey = "2026-12-28",
            updatedAtEpochMs = failedTs
        )
        db.dao().upsertStandard(failedStd.toEntity())

        val overrideRes = repo.overrideAuditFailure(
            itemType = "standard",
            itemId = failedStd.id,
            action = RepositoryAuditOverrideAction.MANUAL_APPROVE,
            note = "Verified in person",
            todayIso = "2026-12-28",
            todayDayCode = "MON"
        )
        assertTrue(overrideRes.isSuccess)
        val afterOverride = db.dao().getStandardById(failedStd.id)!!.toDomain()
        assertTrue(afterOverride.completedToday)
        assertTrue(afterOverride.verifiedByParent)
        assertEquals(AuditStatus.OVERRIDDEN_APPROVED.name, afterOverride.auditStatus)
        assertTrue(afterOverride.updatedAtEpochMs > failedTs)

        // Remote still has FAILED -> local override wins
        val mergedAfterOverride = mergeRemoteSnapshotSafely(
            collection = "standards",
            remoteItems = listOf(failedStd),
            localItems = listOf(afterOverride),
            remoteKnownIds = setOf(failedStd.id),
            remoteKnownUpdatedAt = mapOf("standards/${failedStd.id}" to failedTs),
            lastCloudSyncEpochMs = failedTs,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs },
            canLocalCreateInCollection = true,
            canLocalUpdateItem = { true }
        )
        assertTrue(mergedAfterOverride.single().completedToday)
        assertTrue(mergedAfterOverride.single().verifiedByParent)
        assertEquals(AuditStatus.OVERRIDDEN_APPROVED.name, mergedAfterOverride.single().auditStatus)
    }

    @Test
    fun mergeRemoteSnapshotSafely_invokesOverwriteCallbackWhenRemoteStrictlyNewer() {
        val local = bedtimeStandard(updatedAtEpochMs = 1_000L, completedToday = true, verifiedByParent = false)
        val remoteNewer = bedtimeStandard(updatedAtEpochMs = 2_000L, completedToday = false, verifiedByParent = false)
        var callbackCount = 0

        val merged = mergeRemoteSnapshotSafely(
            collection = "standards",
            remoteItems = listOf(remoteNewer),
            localItems = listOf(local),
            remoteKnownIds = setOf(local.id),
            remoteKnownUpdatedAt = mapOf("standards/${local.id}" to 2_000L),
            lastCloudSyncEpochMs = 1_000L,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs },
            onLocalOverwritten = { l, r, lTs, rTs, _ ->
                callbackCount++
                assertEquals(StandardTaskState.COMPLETED, l.taskState)
                assertEquals(StandardTaskState.NOT_STARTED, r.taskState)
                assertEquals(1_000L, lTs)
                assertEquals(2_000L, rTs)
            }
        )
        assertEquals(1, callbackCount)
        assertFalse(merged.single().completedToday)
    }
}
