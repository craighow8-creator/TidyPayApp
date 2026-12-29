package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppealStatus
import com.example.data.BehaviorNotice
import com.example.data.BehaviorPreset
import com.example.data.ChildProfile
import com.example.data.ChoreJob
import com.example.data.ChoreStatus
import com.example.data.DailyStandard
import com.example.data.FamilySettings
import com.example.data.IssueLogItem
import com.example.data.PerkProposal
import com.example.data.RewardItem
import com.example.data.SpotCheckItem
import com.example.data.SpotCheckStatus
import com.example.data.SyncEntityType
import com.example.data.SyncTombstone
import com.example.data.TidyPayDatabase
import com.example.data.TidyPayRepository
import com.example.data.VaultSnapshot
import com.example.data.WishListItem
import com.example.data.cloud.CloudDocOpKind
import com.example.data.cloud.buildChildSyncOperations
import com.example.data.cloud.buildParentSyncOperations
import com.example.data.cloud.mergeRemoteSnapshotSafely
import com.example.data.cloud.resolvePendingTombstoneDeletes
import com.example.data.cloud.toChildAllowedUpdateMap
import com.example.data.cloud.tombstoneSyncKey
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudSyncBlockersB4B5Test {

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
    fun b4_parentSyncOperations_includeSixMissingCollections_andRespectCreatedAtImmutability() {
        val now = 1_700_000_010_000L
        val snapshot = VaultSnapshot(
            settings = FamilySettings(familyName = "The Taylors", onboarded = true, parentPin = ""),
            children = listOf(ChildProfile(id = "child_maya", name = "Maya", updatedAtEpochMs = now)),
            standards = listOf(DailyStandard(id = "std_1", childId = "child_maya", title = "Make bed", updatedAtEpochMs = now)),
            chores = listOf(ChoreJob(id = "chore_1", title = "Vacuum", updatedAtEpochMs = now)),
            rewards = listOf(RewardItem(id = "rew_1", title = "Movie Night", updatedAtEpochMs = now)),
            transactions = emptyList(),
            spotChecks = listOf(
                SpotCheckItem(id = "spot_new", childId = "child_maya", childName = "Maya", room = "Bedroom", updatedAtEpochMs = now),
                SpotCheckItem(id = "spot_existing", childId = "child_maya", childName = "Maya", room = "Desk", updatedAtEpochMs = now)
            ),
            issues = listOf(
                IssueLogItem(id = "issue_1", childId = "child_maya", childName = "Maya", title = "Late bedtime", updatedAtEpochMs = now)
            ),
            behaviorPresets = listOf(
                BehaviorPreset(id = "preset_1", label = "Kindness", amountPence = 50, positive = true, updatedAtEpochMs = now)
            ),
            notices = listOf(
                BehaviorNotice(id = "notice_1", childId = "child_maya", label = "Great job!", amountPence = 50, updatedAtEpochMs = now)
            ),
            wishItems = listOf(
                WishListItem(id = "wish_1", childId = "child_maya", title = "Lego set", targetPence = 2500, updatedAtEpochMs = now)
            ),
            perkProposals = listOf(
                PerkProposal(id = "perk_1", childId = "child_maya", childName = "Maya", title = "Stay up 30m", updatedAtEpochMs = now)
            )
        )

        val remoteIds = mapOf(
            "children" to setOf("child_maya"),
            "spotChecks" to setOf("spot_existing"),
            "issues" to setOf("issue_1")
        )

        val ops = buildParentSyncOperations(snapshot, remoteIds)
        val collections = ops.map { it.collection }.toSet()
        assertEquals(
            setOf(
                "children", "standards", "chores", "rewards",
                "spotChecks", "issues", "behaviorPresets", "notices", "wishItems", "perkProposals"
            ),
            collections
        )

        val existingSpot = ops.first { it.collection == "spotChecks" && it.docId == "spot_existing" }
        val newSpot = ops.first { it.collection == "spotChecks" && it.docId == "spot_new" }
        val existingIssue = ops.first { it.collection == "issues" && it.docId == "issue_1" }
        val newPreset = ops.first { it.collection == "behaviorPresets" && it.docId == "preset_1" }

        assertFalse("Existing remote spotCheck must omit createdAt", existingSpot.payload.containsKey("createdAt"))
        assertTrue("New spotCheck must include createdAt", newSpot.payload.containsKey("createdAt"))
        assertFalse("Existing remote issue must omit createdAt", existingIssue.payload.containsKey("createdAt"))
        assertTrue("New preset must include createdAt", newPreset.payload.containsKey("createdAt"))
    }

    @Test
    fun b4_childAllowedUpdateMaps_containOnlyFirestoreRulePermittedFields() {
        val childMap = ChildProfile(id = "child_maya", name = "Maya", balancePence = 99999).toChildAllowedUpdateMap()
        assertEquals(
            setOf(
                "activeScreenSessionLabel",
                "activeScreenSessionTotalSeconds",
                "activeScreenSessionRemainingSeconds",
                "activeScreenSessionStartedEpochMs",
                "updatedAtEpochMs",
                "updatedAt"
            ),
            childMap.keys
        )

        val stdMap = DailyStandard(id = "std_1", childId = "child_maya", title = "Bed", completedToday = true, verifiedByParent = true).toChildAllowedUpdateMap()
        assertEquals(
            setOf("inProgressToday", "completedToday", "flaggedNote", "progressDateKey", "updatedAtEpochMs", "updatedAt"),
            stdMap.keys
        )

        val choreMap = ChoreJob(id = "chore_1", title = "Dishes", rewardPence = 5000, status = ChoreStatus.AWAITING_APPROVAL.name, claimedByChildId = "child_maya").toChildAllowedUpdateMap()
        assertEquals(
            setOf(
                "claimedByChildId", "status", "timerStartedEpochMs", "timerRemainingSeconds",
                "hasBeforePhoto", "hasAfterPhoto", "updatedAtEpochMs", "updatedAt"
            ),
            choreMap.keys
        )

        val spotMap = SpotCheckItem(id = "spot_1", childId = "child_maya", room = "Bedroom", status = SpotCheckStatus.SUBMITTED.name).toChildAllowedUpdateMap()
        assertEquals(setOf("status", "note", "photoCount", "updatedAtEpochMs", "updatedAt"), spotMap.keys)

        val issueMap = IssueLogItem(id = "issue_1", childId = "child_maya", title = "Mess", appealStatus = AppealStatus.APPEALED.name, appealNote = "I tidied it").toChildAllowedUpdateMap()
        assertEquals(setOf("appealStatus", "appealNote", "updatedAtEpochMs", "updatedAt"), issueMap.keys)

        val noticeMap = BehaviorNotice(id = "notice_1", childId = "child_maya", label = "Nice!", dismissed = true).toChildAllowedUpdateMap()
        assertEquals(setOf("dismissed", "updatedAtEpochMs", "updatedAt"), noticeMap.keys)
    }

    @Test
    fun b4_childSyncOperations_emitsSafeUpdatesAndCreates_andSkipsDisallowedOrSiblingDocs() {
        val remoteTs = 1_000L
        val localTs = 2_000L
        val mayaId = "child_maya"
        val siblingId = "child_noah"

        val snapshot = VaultSnapshot(
            settings = FamilySettings(familyName = "The Taylors", onboarded = true, parentPin = ""),
            children = listOf(
                ChildProfile(id = mayaId, name = "Maya", activeScreenSessionLabel = "iPad", activeScreenSessionRemainingSeconds = 600, updatedAtEpochMs = localTs),
                ChildProfile(id = siblingId, name = "Noah", updatedAtEpochMs = localTs)
            ),
            standards = listOf(
                DailyStandard(id = "std_maya", childId = mayaId, title = "Bed", completedToday = true, updatedAtEpochMs = localTs),
                DailyStandard(id = "std_maya_unchanged", childId = mayaId, title = "Teeth", completedToday = false, updatedAtEpochMs = remoteTs),
                DailyStandard(id = "std_noah", childId = siblingId, title = "Bed", completedToday = true, updatedAtEpochMs = localTs)
            ),
            chores = listOf(
                ChoreJob(id = "chore_claim", title = "Dishes", status = ChoreStatus.AWAITING_APPROVAL.name, claimedByChildId = mayaId, updatedAtEpochMs = localTs),
                ChoreJob(id = "chore_approved", title = "Done", status = ChoreStatus.AVAILABLE.name, claimedByChildId = "", updatedAtEpochMs = localTs),
                ChoreJob(id = "chore_sibling", title = "Taken", status = ChoreStatus.IN_PROGRESS.name, claimedByChildId = mayaId, updatedAtEpochMs = localTs),
                ChoreJob(id = "chore_proposal", title = "Wash bike", status = ChoreStatus.PROPOSED.name, isKidProposal = true, proposedByChildId = mayaId, updatedAtEpochMs = localTs)
            ),
            rewards = listOf(RewardItem(id = "rew_1", title = "Reward", updatedAtEpochMs = localTs)),
            transactions = emptyList(),
            spotChecks = listOf(
                SpotCheckItem(id = "spot_sub", childId = mayaId, room = "Bedroom", status = SpotCheckStatus.SUBMITTED.name, updatedAtEpochMs = localTs),
                SpotCheckItem(id = "spot_req", childId = mayaId, room = "Desk", status = SpotCheckStatus.REQUESTED.name, updatedAtEpochMs = localTs)
            ),
            issues = listOf(
                IssueLogItem(id = "issue_app", childId = mayaId, title = "Late", appealStatus = AppealStatus.APPEALED.name, appealNote = "Sorry", updatedAtEpochMs = localTs)
            ),
            behaviorPresets = listOf(BehaviorPreset(id = "preset_1", label = "Kind", updatedAtEpochMs = localTs)),
            notices = listOf(
                BehaviorNotice(id = "notice_maya", childId = mayaId, label = "Good job", dismissed = true, updatedAtEpochMs = localTs),
                BehaviorNotice(id = "notice_noah", childId = siblingId, label = "Good job", dismissed = true, updatedAtEpochMs = localTs)
            ),
            wishItems = listOf(
                WishListItem(id = "wish_new", childId = mayaId, title = "Scooter", targetPence = 5000, updatedAtEpochMs = localTs),
                WishListItem(id = "wish_edit", childId = mayaId, title = "Book v2", targetPence = 900, updatedAtEpochMs = localTs),
                WishListItem(id = "wish_noah", childId = siblingId, title = "Ball", targetPence = 500, updatedAtEpochMs = localTs)
            ),
            perkProposals = listOf(
                PerkProposal(id = "perk_new", childId = mayaId, childName = "Maya", title = "Pizza night", status = "PENDING", updatedAtEpochMs = localTs)
            ),
            tombstones = listOf(
                SyncTombstone(SyncEntityType.WISH_ITEM, "wish_deleted", localTs),
                SyncTombstone(SyncEntityType.CHORE, "chore_not_allowed", localTs)
            )
        )

        val remoteIds = mapOf(
            "children" to setOf(mayaId, siblingId),
            "standards" to setOf("std_maya", "std_maya_unchanged", "std_noah"),
            "chores" to setOf("chore_claim", "chore_approved", "chore_sibling"),
            "spotChecks" to setOf("spot_sub", "spot_req"),
            "issues" to setOf("issue_app"),
            "notices" to setOf("notice_maya", "notice_noah"),
            "wishItems" to setOf("wish_edit", "wish_deleted", "wish_noah"),
            "perkProposals" to emptySet()
        )
        val remoteUpdated = mapOf(
            "children/$mayaId" to remoteTs,
            "standards/std_maya" to remoteTs,
            "standards/std_maya_unchanged" to remoteTs,
            "chores/chore_claim" to remoteTs,
            "chores/chore_approved" to remoteTs,
            "chores/chore_sibling" to remoteTs,
            "spotChecks/spot_sub" to remoteTs,
            "spotChecks/spot_req" to remoteTs,
            "issues/issue_app" to remoteTs,
            "notices/notice_maya" to remoteTs,
            "wishItems/wish_edit" to remoteTs
        )
        val remoteChoreStates = mapOf(
            "chore_claim" to (ChoreStatus.AVAILABLE.name to ""),
            "chore_approved" to (ChoreStatus.APPROVED.name to mayaId),
            "chore_sibling" to (ChoreStatus.CLAIMED.name to siblingId)
        )

        val ops = buildChildSyncOperations(
            snapshot = snapshot,
            linkedChildId = mayaId,
            remoteIdsByCollection = remoteIds,
            remoteDocUpdatedAt = remoteUpdated,
            remoteChoreSnapshotState = remoteChoreStates,
            syncedTombstoneKeys = emptySet()
        )

        val summary = ops.map { Triple(it.collection, it.docId, it.kind) }.toSet()
        assertEquals(
            setOf(
                Triple("children", mayaId, CloudDocOpKind.UPDATE),
                Triple("standards", "std_maya", CloudDocOpKind.UPDATE),
                Triple("chores", "chore_claim", CloudDocOpKind.UPDATE),
                Triple("chores", "chore_proposal", CloudDocOpKind.CREATE),
                Triple("spotChecks", "spot_sub", CloudDocOpKind.UPDATE),
                Triple("issues", "issue_app", CloudDocOpKind.UPDATE),
                Triple("notices", "notice_maya", CloudDocOpKind.UPDATE),
                Triple("wishItems", "wish_new", CloudDocOpKind.CREATE),
                Triple("wishItems", "wish_edit", CloudDocOpKind.UPDATE),
                Triple("wishItems", "wish_deleted", CloudDocOpKind.DELETE),
                Triple("perkProposals", "perk_new", CloudDocOpKind.CREATE)
            ),
            summary
        )
        // Wish item update must omit createdAt; new wish item & proposals must include createdAt
        assertFalse(ops.first { it.docId == "wish_edit" }.payload.containsKey("createdAt"))
        assertTrue(ops.first { it.docId == "wish_new" }.payload.containsKey("createdAt"))
        assertTrue(ops.first { it.docId == "chore_proposal" }.payload.containsKey("createdAt"))
        assertTrue(ops.first { it.docId == "perk_new" }.payload.containsKey("createdAt"))
    }

    @Test
    fun b4_mergeRemoteSnapshotSafely_preservesUnsentLocalCreationsAndEdits() {
        val lastSyncMs = 10_000L
        val remoteStale = ChoreJob(id = "chore_1", title = "Dishes", status = ChoreStatus.AVAILABLE.name, updatedAtEpochMs = 10_000L)
        val localEdited = ChoreJob(id = "chore_1", title = "Dishes", status = ChoreStatus.CLAIMED.name, claimedByChildId = "child_maya", updatedAtEpochMs = 12_000L)
        val localNewUnsent = ChoreJob(id = "chore_local_new", title = "Sweep porch", status = ChoreStatus.AVAILABLE.name, updatedAtEpochMs = 12_500L)

        val merged = mergeRemoteSnapshotSafely(
            collection = "chores",
            remoteItems = listOf(remoteStale),
            localItems = listOf(localEdited, localNewUnsent),
            remoteKnownIds = setOf("chore_1"),
            remoteKnownUpdatedAt = mapOf("chores/chore_1" to 10_000L),
            lastCloudSyncEpochMs = lastSyncMs,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs }
        )

        assertEquals(2, merged.size)
        assertEquals(ChoreStatus.CLAIMED.name, merged.first { it.id == "chore_1" }.status)
        assertTrue("Unsent local creation must not be wiped by remote snapshot", merged.any { it.id == "chore_local_new" })

        // Once a genuinely newer remote update arrives, remote wins cleanly
        val remoteNewer = remoteStale.copy(status = ChoreStatus.APPROVED.name, updatedAtEpochMs = 15_000L)
        val mergedAfterRemoteWin = mergeRemoteSnapshotSafely(
            collection = "chores",
            remoteItems = listOf(remoteNewer),
            localItems = listOf(localEdited),
            remoteKnownIds = setOf("chore_1"),
            remoteKnownUpdatedAt = mapOf("chores/chore_1" to 10_000L),
            lastCloudSyncEpochMs = lastSyncMs,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs }
        )
        assertEquals(ChoreStatus.APPROVED.name, mergedAfterRemoteWin.single().status)
    }

    @Test
    fun b5_repositoryDeletes_recordPendingTombstonesForChoresStandardsRewardsAndChildren(): Unit = runBlocking {
        db.dao().upsertSettings(FamilySettings(familyName = "The Taylors", onboarded = true, parentPin = "").toEntity())
        db.dao().upsertChild(ChildProfile(id = "child_1", name = "Maya").toEntity())
        db.dao().upsertStandard(DailyStandard(id = "std_1", childId = "child_1", title = "Make bed").toEntity())
        db.dao().upsertChore(ChoreJob(id = "chore_1", title = "Vacuum").toEntity())
        db.dao().upsertReward(RewardItem(id = "rew_1", title = "Ice cream").toEntity())
        db.dao().upsertWishItem(WishListItem(id = "wish_1", childId = "child_1", title = "Bike", targetPence = 5000).toEntity())

        repository.deleteChore("chore_1")
        repository.deleteStandard("std_1")
        repository.deleteReward("rew_1")
        repository.deleteChildProfile("child_1")

        val tombstones = db.dao().getAllTombstones()
        val pairs = tombstones.map { it.entityType to it.entityId }.toSet()
        assertTrue(pairs.contains(SyncEntityType.CHORE to "chore_1"))
        assertTrue(pairs.contains(SyncEntityType.STANDARD to "std_1"))
        assertTrue(pairs.contains(SyncEntityType.REWARD to "rew_1"))
        assertTrue(pairs.contains(SyncEntityType.CHILD to "child_1"))
        assertTrue(pairs.contains(SyncEntityType.WISH_ITEM to "wish_1"))
    }

    @Test
    fun b5_tombstonesConvertToCloudDeletes_andBlockResurrectionFromIncomingSnapshots() {
        val tChore = SyncTombstone(SyncEntityType.CHORE, "chore_del", 5_000L)
        val tStd = SyncTombstone(SyncEntityType.STANDARD, "std_del", 5_001L)
        val tChild = SyncTombstone(SyncEntityType.CHILD, "child_del", 5_002L)
        val tRew = SyncTombstone(SyncEntityType.REWARD, "rew_del", 5_003L)
        val tTx = SyncTombstone(SyncEntityType.TRANSACTION, "tx_1", 5_004L)
        val tSynced = SyncTombstone(SyncEntityType.CHORE, "chore_already_synced", 4_000L)

        val deleteOps = resolvePendingTombstoneDeletes(
            tombstones = listOf(tChore, tStd, tChild, tRew, tTx, tSynced),
            activeRole = "parent",
            syncedTombstoneKeys = setOf(tombstoneSyncKey(tSynced))
        )
        assertEquals(
            setOf(
                "chores" to "chore_del",
                "standards" to "std_del",
                "children" to "child_del",
                "rewards" to "rew_del"
            ),
            deleteOps.map { it.collection to it.docId }.toSet()
        )
        assertTrue(deleteOps.all { it.kind == CloudDocOpKind.DELETE && !it.tombstoneKey.isNullOrBlank() })

        // Incoming snapshot containing the deleted chore must NOT resurrect it while tombstone is pending
        val remoteWithDeleted = listOf(
            ChoreJob(id = "chore_del", title = "Ghost chore", updatedAtEpochMs = 4_900L),
            ChoreJob(id = "chore_keep", title = "Active chore", updatedAtEpochMs = 4_900L)
        )
        val merged = mergeRemoteSnapshotSafely(
            collection = "chores",
            remoteItems = remoteWithDeleted,
            localItems = listOf(ChoreJob(id = "chore_keep", title = "Active chore", updatedAtEpochMs = 4_900L)),
            remoteKnownIds = setOf("chore_del", "chore_keep"),
            remoteKnownUpdatedAt = mapOf("chores/chore_keep" to 4_900L),
            lastCloudSyncEpochMs = 4_950L,
            pendingTombstones = mapOf("chore_del" to 5_000L),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs }
        )
        assertEquals(listOf("chore_keep"), merged.map { it.id })
    }

    @Test
    fun b5_deletingLastChildPropagatesEmptyList_whileUnsentNewChildIsNotWiped() {
        val lastSyncMs = 20_000L
        val syncedLastChild = ChildProfile(id = "child_only", name = "Maya", updatedAtEpochMs = 19_000L)

        // Scenario 1: Another device deleted the last child -> remote snapshot is empty -> Room empties cleanly
        val mergedAfterRemoteDelete = mergeRemoteSnapshotSafely(
            collection = "children",
            remoteItems = emptyList(),
            localItems = listOf(syncedLastChild),
            remoteKnownIds = setOf("child_only"),
            remoteKnownUpdatedAt = mapOf("children/child_only" to 19_000L),
            lastCloudSyncEpochMs = lastSyncMs,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs },
            canLocalCreateInCollection = true
        )
        assertTrue("Deleting the last synced child must propagate empty list", mergedAfterRemoteDelete.isEmpty())

        // Scenario 2: Even after cold restart (remoteKnownIds empty), a previously synced child (ts <= lastSyncMs) still deletes cleanly
        val mergedAfterRestartRemoteDelete = mergeRemoteSnapshotSafely(
            collection = "children",
            remoteItems = emptyList(),
            localItems = listOf(syncedLastChild),
            remoteKnownIds = emptySet(),
            remoteKnownUpdatedAt = emptyMap(),
            lastCloudSyncEpochMs = lastSyncMs,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs },
            canLocalCreateInCollection = true
        )
        assertTrue("Deleting the last child while app was closed must propagate empty list", mergedAfterRestartRemoteDelete.isEmpty())

        // Scenario 3: Brand-new unsent child created locally after lastSyncMs is preserved when remote snapshot is still empty
        val unsentNewChild = ChildProfile(id = "child_brand_new", name = "Leo", updatedAtEpochMs = 25_000L)
        val mergedWithUnsentNewChild = mergeRemoteSnapshotSafely(
            collection = "children",
            remoteItems = emptyList(),
            localItems = listOf(unsentNewChild),
            remoteKnownIds = emptySet(),
            remoteKnownUpdatedAt = emptyMap(),
            lastCloudSyncEpochMs = lastSyncMs,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs },
            canLocalCreateInCollection = true
        )
        assertEquals(listOf("child_brand_new"), mergedWithUnsentNewChild.map { it.id })
    }
}
