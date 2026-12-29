package com.example

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.RewardItem
import com.example.data.VaultSnapshot
import com.example.data.WalletTransaction
import com.example.data.cloud.CloudHouseholdSyncEngine
import com.example.data.cloud.CloudResetOutcome
import com.example.data.cloud.MigrationChunkWrite
import com.example.data.cloud.executePendingSafeCoParentUnlink
import com.example.data.cloud.executePendingSafeMigration
import com.example.data.cloud.executePendingSafeOwnerDeletion
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudSyncBlockersB12B13Test {

    private lateinit var prefs: SharedPreferences

    @Before
    fun setup() {
        val context: Context = ApplicationProvider.getApplicationContext()
        prefs = context.getSharedPreferences(CloudHouseholdSyncEngine.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
    }

    @After
    fun tearDown() {
        prefs.edit().clear().commit()
    }

    @Test
    fun b12_ownerDeletion_revokesOtherMembersFirst_doesNotRestartListenersAfterPartialCommit_andResumesCleanly(): Unit = runBlocking {
        val events = mutableListOf<String>()
        var restoreListenersCount = 0
        var clearedStateCount = 0
        var failDataChunkOnce = true

        // Attempt 1: revokes members first, commits data chunk 1, then fails on data chunk 2
        val firstAttempt = executePendingSafeOwnerDeletion(
            prefs = prefs,
            hid = "hh_delete_1",
            commitTimeoutMs = 2_000L,
            chunkSize = 1,
            fetchOtherMemberRefs = { listOf("members/coparent_1", "members/child_1") },
            fetchDataRefsToDelete = { listOf("children/c1", "chores/j1") },
            commitDeleteChunk = { chunk ->
                val path = chunk.single()
                if (path == "chores/j1" && failDataChunkOnce) {
                    failDataChunkOnce = false
                    throw IllegalStateException("Simulated dropped network mid-delete")
                }
                events += "delete:$path"
            },
            commitFinalHouseholdDelete = { events += "delete:final_root" },
            onRestoreListeners = { restoreListenersCount++ },
            onClearCompletedState = { clearedStateCount++ }
        )

        assertTrue(firstAttempt.isFailure)
        assertTrue(firstAttempt.exceptionOrNull()?.message.orEmpty().contains("Cloud Sync"))
        // Other members MUST be deleted before any data chunks
        assertEquals(
            listOf("delete:members/coparent_1", "delete:members/child_1", "delete:children/c1"),
            events
        )
        // Listeners MUST NOT restart after a chunk already committed
        assertEquals(0, restoreListenersCount)
        assertEquals(0, clearedStateCount)
        // Pending deletion flag MUST remain persisted for retry
        assertEquals(
            "hh_delete_1",
            prefs.getString(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID, "")
        )

        // Attempt 2 (Retry): remaining data chunk and final root commit, pending flag cleared
        val secondAttempt = executePendingSafeOwnerDeletion(
            prefs = prefs,
            hid = "hh_delete_1",
            commitTimeoutMs = 2_000L,
            chunkSize = 1,
            fetchOtherMemberRefs = { emptyList() },
            fetchDataRefsToDelete = { listOf("chores/j1") },
            commitDeleteChunk = { chunk -> events += "delete:${chunk.single()}" },
            commitFinalHouseholdDelete = { events += "delete:final_root" },
            onRestoreListeners = { restoreListenersCount++ },
            onClearCompletedState = { clearedStateCount++ }
        )

        assertEquals(CloudResetOutcome.DELETED_CLOUD_HOUSEHOLD, secondAttempt.getOrThrow())
        assertEquals(0, restoreListenersCount)
        assertEquals(1, clearedStateCount)
        assertEquals("", prefs.getString(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID, ""))
        assertEquals("delete:final_root", events.last())
    }

    @Test
    fun b12_ownerDeletion_andCoParentUnlink_timeoutTreatedAsOutcomeUnknownWithoutRestartingListeners(): Unit = runBlocking {
        var restoreListenersCount = 0

        val ownerTimeout = executePendingSafeOwnerDeletion(
            prefs = prefs,
            hid = "hh_timeout_1",
            commitTimeoutMs = 80L,
            chunkSize = 1,
            fetchOtherMemberRefs = { listOf("members/child_1") },
            fetchDataRefsToDelete = { emptyList() },
            commitDeleteChunk = {
                delay(500L) // Exceeds 80ms timeout
            },
            commitFinalHouseholdDelete = {},
            onRestoreListeners = { restoreListenersCount++ },
            onClearCompletedState = {}
        )

        assertTrue(ownerTimeout.isFailure)
        assertTrue(ownerTimeout.exceptionOrNull()?.cause is TimeoutCancellationException)
        assertTrue(ownerTimeout.exceptionOrNull()?.message.orEmpty().contains("timed out", ignoreCase = true))
        assertEquals(0, restoreListenersCount)
        assertEquals(
            "hh_timeout_1",
            prefs.getString(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID, "")
        )

        // Co-parent unlink timeout also treats outcome as unknown, keeps pending flag, and avoids restarting listeners
        prefs.edit().clear().commit()
        val coParentTimeout = executePendingSafeCoParentUnlink(
            prefs = prefs,
            hid = "hh_timeout_2",
            commitTimeoutMs = 80L,
            commitUnlinkBatch = { delay(500L) },
            onRestoreListeners = { restoreListenersCount++ },
            onClearCompletedState = {}
        )

        assertTrue(coParentTimeout.isFailure)
        assertTrue(coParentTimeout.exceptionOrNull()?.cause is TimeoutCancellationException)
        assertEquals(0, restoreListenersCount)
        assertEquals(
            "hh_timeout_2",
            prefs.getString(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID, "")
        )
    }

    @Test
    fun b12_ownerDeletion_preCommitFailureRestoresListenersAndClearsPendingFlag(): Unit = runBlocking {
        var restoreListenersCount = 0
        val preCommitFailure = executePendingSafeOwnerDeletion<String>(
            prefs = prefs,
            hid = "hh_precommit_1",
            commitTimeoutMs = 2_000L,
            fetchOtherMemberRefs = { throw IllegalStateException("Offline before any delete") },
            fetchDataRefsToDelete = { emptyList() },
            commitDeleteChunk = {},
            commitFinalHouseholdDelete = {},
            onRestoreListeners = { restoreListenersCount++ },
            onClearCompletedState = {}
        )

        assertTrue(preCommitFailure.isFailure)
        assertEquals(1, restoreListenersCount)
        assertEquals("", prefs.getString(CloudHouseholdSyncEngine.KEY_PENDING_DELETE_HOUSEHOLD_ID, ""))
    }

    @Test
    fun b13_migration_reusesPendingHouseholdId_writesUserPointerOnlyAfterAllChunks_andSkipsExistingOnRetry(): Unit = runBlocking {
        val snapshot = VaultSnapshot(
            settings = FamilySettings(familyName = "The Taylors", onboarded = true, parentPin = ""),
            children = listOf(ChildProfile(id = "c1", name = "Maya")),
            standards = listOf(DailyStandard(id = "s1", childId = "c1", title = "Make bed")),
            chores = listOf(ChoreJob(id = "j1", title = "Vacuum")),
            rewards = listOf(RewardItem(id = "r1", title = "Movie")),
            transactions = listOf(
                WalletTransaction(id = "tx_existing", childId = "c1", title = "Already uploaded", amountPence = 50L),
                WalletTransaction(id = "tx_new", childId = "c1", title = "Bonus", amountPence = 100L)
            ),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )

        var generatedCount = 0
        val remoteDocsByCollection = mutableMapOf<String, MutableSet<String>>(
            "transactions" to mutableSetOf("tx_existing")
        )
        val recordedWrites = mutableListOf<Pair<String, MigrationChunkWrite>>()
        var rootCreatedCount = 0
        var rootMergedCount = 0
        var userPointerWrittenHid: String? = null
        var failOnChunkIndex = 2 // Fail after chunk 0 & chunk 1 commit

        val firstRun = runCatching {
            executePendingSafeMigration(
                prefs = prefs,
                uid = "parent_uid_1",
                snapshot = snapshot,
                commitTimeoutMs = 2_000L,
                chunkSize = 1,
                idGenerator = {
                    generatedCount++
                    "hh_generated_$generatedCount"
                },
                checkRootExists = { rootCreatedCount > 0 },
                createRootHouseholdAndMember = { rootCreatedCount++ },
                mergeExistingHouseholdSettings = { rootMergedCount++ },
                writeParentPrivateIfNeeded = {},
                fetchExistingDocIds = { _, col -> remoteDocsByCollection[col]?.toSet().orEmpty() },
                commitChunk = { hid, chunk ->
                    if (recordedWrites.size == failOnChunkIndex) {
                        failOnChunkIndex = -1
                        throw IllegalStateException("Simulated dropped connection on chunk 2")
                    }
                    chunk.forEach { write ->
                        recordedWrites += hid to write
                        remoteDocsByCollection.getOrPut(write.collection) { mutableSetOf() }.add(write.docId)
                    }
                },
                writeUserPointer = { hid -> userPointerWrittenHid = hid }
            )
        }

        assertTrue(firstRun.isFailure)
        assertEquals(1, generatedCount)
        assertEquals(1, rootCreatedCount)
        // users/{uid} MUST NOT be written when chunk upload failed
        assertEquals(null, userPointerWrittenHid)
        // Pending householdId MUST stay persisted for retry
        assertEquals(
            "hh_generated_1",
            prefs.getString(CloudHouseholdSyncEngine.KEY_PENDING_MIGRATION_HOUSEHOLD_ID, "")
        )

        // Retry with the same uid — must reuse "hh_generated_1", not create a second household,
        // merge existing docs without createdAt, skip already-uploaded transactions, and write users/{uid} last
        val retryWrites = mutableListOf<MigrationChunkWrite>()
        val retriedHid = executePendingSafeMigration(
            prefs = prefs,
            uid = "parent_uid_1",
            snapshot = snapshot,
            commitTimeoutMs = 2_000L,
            chunkSize = 1,
            idGenerator = {
                generatedCount++
                "hh_generated_$generatedCount"
            },
            checkRootExists = { rootCreatedCount > 0 },
            createRootHouseholdAndMember = { rootCreatedCount++ },
            mergeExistingHouseholdSettings = { rootMergedCount++ },
            writeParentPrivateIfNeeded = {},
            fetchExistingDocIds = { _, col -> remoteDocsByCollection[col]?.toSet().orEmpty() },
            commitChunk = { hid, chunk ->
                assertEquals("hh_generated_1", hid)
                // users/{uid} must still not be written while chunks are uploading
                assertEquals(null, userPointerWrittenHid)
                chunk.forEach { write ->
                    retryWrites += write
                    remoteDocsByCollection.getOrPut(write.collection) { mutableSetOf() }.add(write.docId)
                }
            },
            writeUserPointer = { hid -> userPointerWrittenHid = hid }
        )

        assertEquals("hh_generated_1", retriedHid)
        assertEquals(1, generatedCount)
        assertEquals(1, rootCreatedCount)
        assertEquals(1, rootMergedCount)
        assertEquals("hh_generated_1", userPointerWrittenHid)
        // Already-uploaded docs (c1, s1) must be merged without createdAt; new docs include createdAt
        val c1Retry = retryWrites.first { it.collection == "children" && it.docId == "c1" }
        assertTrue(c1Retry.merge)
        assertFalse(c1Retry.payload.containsKey("createdAt"))
        val j1Retry = retryWrites.first { it.collection == "chores" && it.docId == "j1" }
        assertFalse(j1Retry.merge)
        assertTrue(j1Retry.payload.containsKey("createdAt"))
        // Already-uploaded append-only transactions must be skipped; new transactions uploaded
        assertFalse(retryWrites.any { it.collection == "transactions" && it.docId == "tx_existing" })
        assertTrue(retryWrites.any { it.collection == "transactions" && it.docId == "tx_new" })
        // Pending householdId MUST be cleared once users/{uid} commits
        assertEquals("", prefs.getString(CloudHouseholdSyncEngine.KEY_PENDING_MIGRATION_HOUSEHOLD_ID, ""))
    }

    @Test
    fun b13_migration_timeoutLeavesPendingHouseholdIdAndNeverWritesUserPointer(): Unit = runBlocking {
        val snapshot = VaultSnapshot(
            settings = FamilySettings(familyName = "The Taylors", onboarded = true, parentPin = ""),
            children = listOf(ChildProfile(id = "c1", name = "Maya")),
            standards = emptyList(),
            chores = emptyList(),
            rewards = emptyList(),
            transactions = emptyList(),
            spotChecks = emptyList(),
            issues = emptyList(),
            behaviorPresets = emptyList(),
            notices = emptyList()
        )
        var userPointerWritten = false

        val timedOut = runCatching {
            executePendingSafeMigration(
                prefs = prefs,
                uid = "parent_uid_2",
                snapshot = snapshot,
                commitTimeoutMs = 80L,
                chunkSize = 1,
                idGenerator = { "hh_mig_timeout" },
                checkRootExists = { false },
                createRootHouseholdAndMember = {},
                mergeExistingHouseholdSettings = {},
                writeParentPrivateIfNeeded = {},
                fetchExistingDocIds = { _, _ -> emptySet() },
                commitChunk = { _, _ -> delay(500L) },
                writeUserPointer = { userPointerWritten = true }
            )
        }

        assertTrue(timedOut.exceptionOrNull() is TimeoutCancellationException)
        assertFalse(userPointerWritten)
        assertEquals(
            "hh_mig_timeout",
            prefs.getString(CloudHouseholdSyncEngine.KEY_PENDING_MIGRATION_HOUSEHOLD_ID, "")
        )
    }
}
