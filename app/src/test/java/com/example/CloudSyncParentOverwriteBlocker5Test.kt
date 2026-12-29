package com.example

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
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.VaultSnapshot
import com.example.data.WalletTransaction
import com.example.data.WishListItem
import com.example.data.cloud.CloudDocOpKind
import com.example.data.cloud.FsTransaction
import com.example.data.cloud.buildParentSyncOperations
import com.example.data.cloud.filterParentTransactionsNeedingPush
import com.example.data.cloud.mergeRemoteSnapshotSafely
import com.example.data.cloud.planParentCloudPush
import com.example.data.cloud.shouldPreserveLocalHouseholdSettings
import com.example.data.cloud.shouldPushHouseholdSettings
import com.example.data.cloud.shouldPushParentPrivate
import com.example.data.cloud.toHouseholdUpdateMap
import com.example.data.cloud.toParentPrivateSignature
import com.example.data.cloud.tombstoneSyncKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CloudSyncParentOverwriteBlocker5Test {

    private fun baseSnapshot(
        settingsTs: Long = 1_000L,
        docTs: Long = 1_000L
    ): VaultSnapshot = VaultSnapshot(
        settings = FamilySettings(
            familyName = "The Taylors",
            onboarded = true,
            parentPin = "",
            pinHash = "hash_v1",
            pinSalt = "salt_v1",
            recoveryCodeHash = "rec_hash_v1",
            recoveryCodeSalt = "rec_salt_v1",
            updatedAtEpochMs = settingsTs
        ),
        children = listOf(ChildProfile(id = "child_maya", name = "Maya", balancePence = 500, updatedAtEpochMs = docTs)),
        standards = listOf(DailyStandard(id = "std_1", childId = "child_maya", title = "Make bed", updatedAtEpochMs = docTs)),
        chores = listOf(ChoreJob(id = "chore_1", title = "Vacuum", status = ChoreStatus.CLAIMED.name, claimedByChildId = "child_maya", updatedAtEpochMs = docTs)),
        rewards = listOf(RewardItem(id = "rew_1", title = "Movie Night", updatedAtEpochMs = docTs)),
        transactions = listOf(
            WalletTransaction(
                id = "tx_1",
                childId = "child_maya",
                childName = "Maya",
                title = "Movie Night",
                type = TransactionType.REDEEM_REWARD.name,
                amountPence = -300,
                status = TransactionStatus.PENDING_FULFILLMENT.name,
                rewardId = "rew_1",
                createdAtEpochMs = docTs,
                updatedAtEpochMs = docTs
            )
        ),
        spotChecks = listOf(SpotCheckItem(id = "spot_1", childId = "child_maya", room = "Bedroom", status = SpotCheckStatus.SUBMITTED.name, updatedAtEpochMs = docTs)),
        issues = listOf(IssueLogItem(id = "issue_1", childId = "child_maya", title = "Untidy desk", appealStatus = AppealStatus.APPEALED.name, updatedAtEpochMs = docTs)),
        behaviorPresets = listOf(BehaviorPreset(id = "preset_1", label = "Helpful", updatedAtEpochMs = docTs)),
        notices = listOf(BehaviorNotice(id = "notice_1", childId = "child_maya", label = "Great work", dismissed = true, updatedAtEpochMs = docTs)),
        wishItems = listOf(WishListItem(id = "wish_1", childId = "child_maya", title = "Book", targetPence = 1200, updatedAtEpochMs = docTs)),
        perkProposals = listOf(PerkProposal(id = "perk_1", childId = "child_maya", childName = "Maya", title = "Extra reading time", updatedAtEpochMs = docTs))
    )

    private val allRemoteIds: Map<String, Set<String>> = mapOf(
        "children" to setOf("child_maya"),
        "standards" to setOf("std_1"),
        "chores" to setOf("chore_1"),
        "rewards" to setOf("rew_1"),
        "spotChecks" to setOf("spot_1"),
        "issues" to setOf("issue_1"),
        "behaviorPresets" to setOf("preset_1"),
        "notices" to setOf("notice_1"),
        "wishItems" to setOf("wish_1"),
        "perkProposals" to setOf("perk_1")
    )

    private val allCollections: Set<String> = allRemoteIds.keys

    private fun remoteTimestamps(ts: Long): Map<String, Long> = mapOf(
        "children/child_maya" to ts,
        "standards/std_1" to ts,
        "chores/chore_1" to ts,
        "rewards/rew_1" to ts,
        "spotChecks/spot_1" to ts,
        "issues/issue_1" to ts,
        "behaviorPresets/preset_1" to ts,
        "notices/notice_1" to ts,
        "wishItems/wish_1" to ts,
        "perkProposals/perk_1" to ts
    )

    @Test
    fun staleParentDevice_doesNotOverwriteNewerChildOrCoParentEdits() {
        val staleLocalTs = 1_000L
        val newerRemoteTs = 5_000L
        val staleSnapshot = baseSnapshot(settingsTs = staleLocalTs, docTs = staleLocalTs)
        val remoteTxMap = mapOf(
            "tx_1" to FsTransaction(
                id = "tx_1",
                childId = "child_maya",
                status = TransactionStatus.FULFILLED.name,
                createdAtEpochMs = staleLocalTs
            )
        )

        val ops = buildParentSyncOperations(
            snapshot = staleSnapshot,
            remoteIdsByCollection = allRemoteIds,
            remoteDocUpdatedAt = remoteTimestamps(newerRemoteTs),
            loadedCollections = allCollections
        )
        assertTrue("Stale parent must not emit any document overwrites across all 10 collections", ops.isEmpty())

        val plan = planParentCloudPush(
            snapshot = staleSnapshot,
            remoteIdsByCollection = allRemoteIds,
            remoteDocUpdatedAt = remoteTimestamps(newerRemoteTs),
            loadedCollections = allCollections,
            remoteHouseholdUpdatedAtEpochMs = newerRemoteTs,
            householdDocLoaded = true,
            isOwner = true,
            remoteParentPrivateSignature = staleSnapshot.settings.toParentPrivateSignature(),
            parentPrivateLoaded = true,
            syncedTombstoneKeys = emptySet(),
            remoteTransactionsById = remoteTxMap,
            transactionsSnapshotLoaded = true
        )

        assertFalse("Stale household settings must not overwrite newer remote settings", plan.pushHouseholdSettings)
        assertFalse("Unchanged parentPrivate must not be rewritten", plan.pushParentPrivate)
        assertTrue("Stale documents must not produce upsert ops", plan.upsertOps.isEmpty())
        assertTrue("No tombstones means no delete ops", plan.deleteOps.isEmpty())
        assertTrue("Already FULFILLED remote tx must not be pushed again from stale parent PENDING_FULFILLMENT", plan.transactionsToPush.isEmpty())
        assertFalse("Stale parent device should have zero cloud work", plan.hasAnyWork)
    }

    @Test
    fun equalTimestampKnownDocuments_doNotTriggerOverwrites() {
        val sameTs = 2_500L
        val snapshot = baseSnapshot(settingsTs = sameTs, docTs = sameTs)

        val ops = buildParentSyncOperations(
            snapshot = snapshot,
            remoteIdsByCollection = allRemoteIds,
            remoteDocUpdatedAt = remoteTimestamps(sameTs),
            loadedCollections = allCollections
        )
        assertTrue("Equal localTs == remoteTs must skip write", ops.isEmpty())
        assertFalse(shouldPushHouseholdSettings(localUpdatedAtEpochMs = sameTs, remoteUpdatedAtEpochMs = sameTs))
    }

    @Test
    fun newerParentDevice_pushesOnlyModifiedOrNewDocsAndNewerSettings() {
        val remoteTs = 2_000L
        val newerTs = 4_000L
        val base = baseSnapshot(settingsTs = newerTs, docTs = remoteTs)
        val newReward = RewardItem(id = "rew_new", title = "Zoo Trip", updatedAtEpochMs = newerTs)
        val editedChore = base.chores.first().copy(title = "Vacuum stairs", updatedAtEpochMs = newerTs)
        val editedWish = base.wishItems.first().copy(title = "Science Kit", updatedAtEpochMs = newerTs)
        val tombstone = SyncTombstone(entityType = SyncEntityType.REWARD, entityId = "rew_deleted", deletedAtEpochMs = newerTs)
        val modifiedSnapshot = base.copy(
            settings = base.settings.copy(
                familyName = "The Taylors Updated",
                pinHash = "hash_v2",
                updatedAtEpochMs = newerTs
            ),
            chores = listOf(editedChore),
            rewards = base.rewards + newReward,
            wishItems = listOf(editedWish),
            tombstones = listOf(tombstone)
        )

        val remoteTxMap = mapOf(
            "tx_1" to FsTransaction(
                id = "tx_1",
                childId = "child_maya",
                status = TransactionStatus.FULFILLED.name,
                createdAtEpochMs = remoteTs
            )
        )

        val plan = planParentCloudPush(
            snapshot = modifiedSnapshot,
            remoteIdsByCollection = allRemoteIds,
            remoteDocUpdatedAt = remoteTimestamps(remoteTs),
            loadedCollections = allCollections,
            remoteHouseholdUpdatedAtEpochMs = remoteTs,
            householdDocLoaded = true,
            isOwner = true,
            remoteParentPrivateSignature = base.settings.toParentPrivateSignature(),
            parentPrivateLoaded = true,
            syncedTombstoneKeys = emptySet(),
            remoteTransactionsById = remoteTxMap,
            transactionsSnapshotLoaded = true
        )

        assertTrue("Newer household settings should push", plan.pushHouseholdSettings)
        assertTrue("Changed owner PIN hash should push parentPrivate", plan.pushParentPrivate)

        val pushedKeys = plan.upsertOps.map { "${it.collection}/${it.docId}" }.toSet()
        assertEquals(
            setOf("chores/chore_1", "rewards/rew_new", "wishItems/wish_1"),
            pushedKeys
        )
        val existingChoreOp = plan.upsertOps.first { it.docId == "chore_1" }
        val newRewardOp = plan.upsertOps.first { it.docId == "rew_new" }
        assertFalse("Existing chore must omit createdAt", existingChoreOp.payload.containsKey("createdAt"))
        assertTrue("New reward must include createdAt", newRewardOp.payload.containsKey("createdAt"))

        assertEquals(1, plan.deleteOps.size)
        assertEquals(CloudDocOpKind.DELETE, plan.deleteOps.first().kind)
        assertEquals("rewards", plan.deleteOps.first().collection)
        assertEquals("rew_deleted", plan.deleteOps.first().docId)
        assertEquals(tombstoneSyncKey(tombstone), plan.deleteOps.first().tombstoneKey)

        // Household update map must never include ownerUid (co-parent rule compliance)
        assertFalse(modifiedSnapshot.settings.toHouseholdUpdateMap().containsKey("ownerUid"))
        assertTrue(plan.hasAnyWork)
    }

    @Test
    fun incomingRemoteSnapshot_doesNotReDirtyOrReUploadUnchangedDocuments() {
        val lastSyncMs = 1_000L
        val incomingTs = 3_000L

        val localSnapshot = baseSnapshot(settingsTs = lastSyncMs, docTs = lastSyncMs)
        val remoteChore = ChoreJob(
            id = "chore_1",
            title = "Vacuum",
            status = ChoreStatus.AWAITING_APPROVAL.name,
            claimedByChildId = "child_maya",
            updatedAtEpochMs = incomingTs
        )
        val remoteChild = ChildProfile(
            id = "child_maya",
            name = "Maya",
            balancePence = 650,
            updatedAtEpochMs = incomingTs
        )

        // Parent receives remote chore & child updates via listener
        val mergedChores = mergeRemoteSnapshotSafely(
            collection = "chores",
            remoteItems = listOf(remoteChore),
            localItems = localSnapshot.chores,
            remoteKnownIds = setOf("chore_1"),
            remoteKnownUpdatedAt = mapOf("chores/chore_1" to lastSyncMs),
            lastCloudSyncEpochMs = lastSyncMs,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs }
        )
        val mergedChildren = mergeRemoteSnapshotSafely(
            collection = "children",
            remoteItems = listOf(remoteChild),
            localItems = localSnapshot.children,
            remoteKnownIds = setOf("child_maya"),
            remoteKnownUpdatedAt = mapOf("children/child_maya" to lastSyncMs),
            lastCloudSyncEpochMs = lastSyncMs,
            pendingTombstones = emptyMap(),
            idOf = { it.id },
            updatedAtOf = { it.updatedAtEpochMs }
        )
        val preserveSettings = shouldPreserveLocalHouseholdSettings(
            isChildDevice = false,
            hasLocalSettingsRow = true,
            localSettings = localSnapshot.settings,
            remoteUpdatedAtEpochMs = incomingTs,
            lastKnownRemoteUpdatedAtEpochMs = lastSyncMs,
            lastCloudSyncEpochMs = lastSyncMs
        )
        assertFalse("Synced local settings should accept newer incoming remote settings", preserveSettings)

        val appliedSnapshot = localSnapshot.copy(
            settings = localSnapshot.settings.copy(
                familyName = "The Taylors & Co",
                updatedAtEpochMs = incomingTs
            ),
            children = mergedChildren,
            chores = mergedChores
        )
        val updatedRemoteTimestamps = remoteTimestamps(lastSyncMs) + mapOf(
            "children/child_maya" to incomingTs,
            "chores/chore_1" to incomingTs
        )
        val remoteTxMap = mapOf(
            "tx_1" to FsTransaction(
                id = "tx_1",
                childId = "child_maya",
                status = TransactionStatus.PENDING_FULFILLMENT.name,
                createdAtEpochMs = lastSyncMs
            )
        )

        val echoPlan = planParentCloudPush(
            snapshot = appliedSnapshot,
            remoteIdsByCollection = allRemoteIds,
            remoteDocUpdatedAt = updatedRemoteTimestamps,
            loadedCollections = allCollections,
            remoteHouseholdUpdatedAtEpochMs = incomingTs,
            householdDocLoaded = true,
            isOwner = false,
            remoteParentPrivateSignature = appliedSnapshot.settings.toParentPrivateSignature(),
            parentPrivateLoaded = true,
            syncedTombstoneKeys = emptySet(),
            remoteTransactionsById = remoteTxMap,
            transactionsSnapshotLoaded = true
        )

        assertFalse("Receiving incoming remote snapshot must NOT re-push anything", echoPlan.hasAnyWork)
        assertFalse(echoPlan.pushHouseholdSettings)
        assertFalse(echoPlan.pushParentPrivate)
        assertTrue(echoPlan.upsertOps.isEmpty())
        assertTrue(echoPlan.deleteOps.isEmpty())
        assertTrue(echoPlan.transactionsToPush.isEmpty())
    }

    @Test
    fun unloadedCollectionsAndUnsentLocalSettings_behaveSafelyBeforeRemoteHydrationCompletes() {
        val snap = baseSnapshot(settingsTs = 5_000L, docTs = 5_000L)

        // Before initial listener snapshots deliver, parent push must not push blindly against empty remote maps
        val preLoadPlan = planParentCloudPush(
            snapshot = snap,
            remoteIdsByCollection = emptyMap(),
            remoteDocUpdatedAt = emptyMap(),
            loadedCollections = emptySet(),
            remoteHouseholdUpdatedAtEpochMs = 0L,
            householdDocLoaded = false,
            isOwner = true,
            remoteParentPrivateSignature = "",
            parentPrivateLoaded = false,
            syncedTombstoneKeys = emptySet(),
            remoteTransactionsById = emptyMap(),
            transactionsSnapshotLoaded = false
        )
        assertFalse(preLoadPlan.hasAnyWork)

        // Co-parent non-owner never pushes parentPrivate even after loaded
        assertFalse(
            shouldPushParentPrivate(
                isOwner = false,
                settings = snap.settings,
                remoteParentPrivateSignature = "",
                parentPrivateLoaded = true
            )
        )

        // Unsent local household settings edit (newer than both lastSync and incoming remote) is preserved
        assertTrue(
            shouldPreserveLocalHouseholdSettings(
                isChildDevice = false,
                hasLocalSettingsRow = true,
                localSettings = snap.settings.copy(updatedAtEpochMs = 6_000L),
                remoteUpdatedAtEpochMs = 4_000L,
                lastKnownRemoteUpdatedAtEpochMs = 2_000L,
                lastCloudSyncEpochMs = 2_000L
            )
        )

        // Only parent fulfillment/refund transitions or missing remote transactions are pushed
        val txsToPush = filterParentTransactionsNeedingPush(
            candidates = listOf(
                WalletTransaction(id = "tx_same", status = TransactionStatus.COMPLETED.name),
                WalletTransaction(id = "tx_fulfilled_locally", status = TransactionStatus.FULFILLED.name),
                WalletTransaction(id = "tx_new", status = TransactionStatus.COMPLETED.name)
            ),
            remoteTransactionsById = mapOf(
                "tx_same" to FsTransaction(id = "tx_same", status = TransactionStatus.COMPLETED.name),
                "tx_fulfilled_locally" to FsTransaction(id = "tx_fulfilled_locally", status = TransactionStatus.PENDING_FULFILLMENT.name)
            ),
            transactionsSnapshotLoaded = true
        )
        assertEquals(listOf("tx_fulfilled_locally", "tx_new"), txsToPush.map { it.id })
    }
}
