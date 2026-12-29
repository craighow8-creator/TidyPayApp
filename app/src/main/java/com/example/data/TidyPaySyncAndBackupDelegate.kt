package com.example.data

import androidx.room.withTransaction

/**
 * Sync, backup, tombstones, child-scoped redaction, authoritative P2P transaction reconciliation,
 * and paired-device governance extracted from [TidyPayRepository] to keep the repository modular.
 */
internal suspend fun TidyPayRepository.updateCloudBackupSettingsImpl(
    enabled: Boolean,
    autoSync: Boolean,
    lastBackupEpochMs: Long?
): Result<Unit> = runCatching {
    val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
    dao.upsertSettings(
        current.copy(
            cloudBackupEnabled = enabled,
            cloudBackupAutoSync = autoSync,
            lastCloudBackupEpochMs = lastBackupEpochMs ?: current.lastCloudBackupEpochMs,
            updatedAtEpochMs = System.currentTimeMillis()
        ).toEntity()
    )
}

internal suspend fun TidyPayRepository.recordLocalExportTimestampImpl(timestampMs: Long): Result<Unit> =
    runCatching {
        val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
        dao.upsertSettings(
            current.copy(
                lastLocalExportEpochMs = timestampMs,
                updatedAtEpochMs = timestampMs
            ).toEntity()
        )
    }

internal suspend fun TidyPayRepository.createVaultSnapshotImpl(): Result<VaultSnapshot> = runCatching {
    val settings = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = false)
    VaultSnapshot(
        schemaVersion = VaultSnapshot.CURRENT_SCHEMA_VERSION,
        exportedAtEpochMs = System.currentTimeMillis(),
        settings = settings,
        children = dao.getAllChildren().map { it.toDomain() },
        standards = dao.getAllStandards().map { it.toDomain() },
        chores = dao.getAllChores().map { it.toDomain() },
        rewards = dao.getAllRewards().map { it.toDomain() },
        transactions = dao.getEntireLedger().map { it.toDomain() },
        spotChecks = dao.getAllSpotChecks().map { it.toDomain() },
        issues = dao.getAllIssues().map { it.toDomain() },
        behaviorPresets = dao.getAllBehaviorPresets().map { it.toDomain() },
        notices = dao.getAllNotices().map { it.toDomain() },
        pairedDevices = dao.getAllPairedDevices().map { it.toDomain() },
        wishItems = dao.getAllWishItems().map { it.toDomain() },
        perkProposals = dao.getAllPerkProposals().map { it.toDomain() },
        tombstones = dao.getAllTombstones().map { it.toDomain() }
    )
}

/**
 * Thrown before wiping local tables when restoring a credential-stripped backup onto a device
 * that has no existing Parent PIN, so the parent must set a new 4–6 digit PIN before commit.
 */
class MissingRestoreParentPinException(
    message: String = "Set a new 4–6 digit Parent PIN to finish restoring this backup."
) : IllegalStateException(message)

data class RestoreVaultOutcome(
    val preservedExistingCredentials: Boolean = false,
    val generatedRecoveryCode: String? = null
)

internal suspend fun TidyPayRepository.restoreVaultSnapshotImpl(
    snapshot: VaultSnapshot,
    replacementParentPin: String? = null,
    generateRecoveryCode: Boolean = false
): Result<RestoreVaultOutcome> = runCatching {
    var preservedExistingCredentials = false
    var generatedRecoveryCode: String? = null
    database.withTransaction {
        // Capture existing local settings BEFORE resetting tables so credential-stripped
        // Drive / unencrypted JSON backups never lock a parent out of Admin HQ.
        val prior = dao.getSettings()?.toDomain()
        val incomingHasCredentials = snapshot.settings.hasHashedPin || snapshot.settings.parentPin.isNotBlank()
        val priorHasParentCredentials = prior != null &&
            prior.deviceRoleEnum != DeviceRole.LINKED_CHILD &&
            (prior.hasHashedPin || prior.parentPin.isNotBlank())

        val normalizedSettings = when {
            incomingHasCredentials -> {
                if (!snapshot.settings.hasHashedPin && snapshot.settings.parentPin.isNotBlank()) {
                    val hashPair = PinSecurityManager.hashSecret(snapshot.settings.parentPin)
                    snapshot.settings.copy(
                        parentPin = "",
                        pinHash = hashPair.hashBase64,
                        pinSalt = hashPair.saltBase64,
                        onboarded = true
                    )
                } else {
                    snapshot.settings.copy(parentPin = "", onboarded = true)
                }
            }

            priorHasParentCredentials -> {
                preservedExistingCredentials = true
                val priorSettings = requireNotNull(prior)
                val (carriedHash, carriedSalt) = if (priorSettings.hasHashedPin) {
                    priorSettings.pinHash to priorSettings.pinSalt
                } else {
                    val upgraded = PinSecurityManager.hashSecret(priorSettings.parentPin)
                    upgraded.hashBase64 to upgraded.saltBase64
                }
                snapshot.settings.copy(
                    parentPin = "",
                    pinHash = carriedHash,
                    pinSalt = carriedSalt,
                    recoveryCodeHash = priorSettings.recoveryCodeHash,
                    recoveryCodeSalt = priorSettings.recoveryCodeSalt,
                    biometricUnlockEnabled = priorSettings.biometricUnlockEnabled,
                    failedPinAttempts = priorSettings.failedPinAttempts,
                    pinLockoutUntilEpochMs = priorSettings.pinLockoutUntilEpochMs,
                    deviceRole = if (snapshot.settings.deviceRoleEnum == DeviceRole.LINKED_CHILD) {
                        DeviceRole.PARENT_HUB.name
                    } else {
                        snapshot.settings.deviceRole
                    },
                    onboarded = true
                )
            }

            else -> {
                val cleanPin = replacementParentPin?.trim().orEmpty()
                if (cleanPin.length !in 4..6 || !cleanPin.all { it.isDigit() }) {
                    throw MissingRestoreParentPinException()
                }
                val newPinHash = PinSecurityManager.hashSecret(cleanPin)
                val recoveryHashPair = if (generateRecoveryCode) {
                    val plainRecovery = PinSecurityManager.generateRecoveryCode()
                    generatedRecoveryCode = plainRecovery
                    PinSecurityManager.hashSecret(PinSecurityManager.normalizeRecoveryCode(plainRecovery))
                } else {
                    null
                }
                snapshot.settings.copy(
                    parentPin = "",
                    pinHash = newPinHash.hashBase64,
                    pinSalt = newPinHash.saltBase64,
                    recoveryCodeHash = recoveryHashPair?.hashBase64.orEmpty(),
                    recoveryCodeSalt = recoveryHashPair?.saltBase64.orEmpty(),
                    biometricUnlockEnabled = false,
                    failedPinAttempts = 0,
                    pinLockoutUntilEpochMs = 0L,
                    deviceRole = DeviceRole.PARENT_HUB.name,
                    onboarded = true
                )
            }
        }

        dao.resetAllTables()
        dao.upsertSettings(normalizedSettings.toEntity())
        if (snapshot.children.isNotEmpty()) dao.upsertChildren(snapshot.children.map { it.toEntity() })
        if (snapshot.standards.isNotEmpty()) dao.upsertStandards(snapshot.standards.map { it.toEntity() })
        if (snapshot.chores.isNotEmpty()) dao.upsertChores(snapshot.chores.map { it.toEntity() })
        if (snapshot.rewards.isNotEmpty()) dao.upsertRewards(snapshot.rewards.map { it.toEntity() })
        if (snapshot.transactions.isNotEmpty()) dao.upsertTransactions(snapshot.transactions.map { it.toEntity() })
        if (snapshot.spotChecks.isNotEmpty()) dao.upsertSpotChecks(snapshot.spotChecks.map { it.toEntity() })
        if (snapshot.issues.isNotEmpty()) dao.upsertIssues(snapshot.issues.map { it.toEntity() })
        if (snapshot.behaviorPresets.isNotEmpty()) dao.upsertBehaviorPresets(snapshot.behaviorPresets.map { it.toEntity() })
        if (snapshot.notices.isNotEmpty()) dao.upsertNotices(snapshot.notices.map { it.toEntity() })
        if (snapshot.pairedDevices.isNotEmpty()) dao.upsertPairedDevices(snapshot.pairedDevices.map { it.toEntity() })
        if (snapshot.wishItems.isNotEmpty()) dao.upsertWishItems(snapshot.wishItems.map { it.toEntity() })
        if (snapshot.perkProposals.isNotEmpty()) dao.upsertPerkProposals(snapshot.perkProposals.map { it.toEntity() })
        if (snapshot.tombstones.isNotEmpty()) dao.upsertTombstones(snapshot.tombstones.map { it.toEntity() })
    }
    RestoreVaultOutcome(
        preservedExistingCredentials = preservedExistingCredentials,
        generatedRecoveryCode = generatedRecoveryCode
    )
}

internal suspend fun TidyPayRepository.mergePeerSyncSnapshotImpl(
    incoming: VaultSnapshot,
    asChildDevice: Boolean,
    parentDeviceName: String,
    pairingToken: String
): Result<Unit> = runCatching {
    val now = System.currentTimeMillis()
    database.withTransaction {
        val localSettings = dao.getSettings()?.toDomain()

        // 1) Merge deletion tombstones (keep latest deletedAtEpochMs per entity)
        val mergedTombstones = LinkedHashMap<Pair<String, String>, Long>()
        dao.getAllTombstones().forEach { t ->
            mergedTombstones[t.entityType to t.entityId] = t.deletedAtEpochMs
        }
        incoming.tombstones.forEach { t ->
            if (t.entityType.isNotBlank() && t.entityId.isNotBlank()) {
                val key = t.entityType to t.entityId
                val prev = mergedTombstones[key] ?: 0L
                mergedTombstones[key] = maxOf(prev, t.deletedAtEpochMs)
            }
        }
        if (mergedTombstones.isNotEmpty()) {
            dao.upsertTombstones(
                mergedTombstones.entries.map { (k, ts) ->
                    SyncTombstoneEntity(entityType = k.first, entityId = k.second, deletedAtEpochMs = ts)
                }
            )
        }

        fun isTombstoned(entityType: String, entityId: String, updatedAtMs: Long): Boolean {
            val deletedAt = mergedTombstones[entityType to entityId] ?: return false
            return updatedAtMs <= deletedAt
        }

        val childOriginatedTxTypes = setOf(
            TransactionType.REDEEM_REWARD,
            TransactionType.CASHOUT_REQUEST,
            TransactionType.VAULT_TRANSFER,
            TransactionType.PARENT_MATCH,
            TransactionType.CHARITY_GIFT,
            TransactionType.FAMILY_GOAL_CONTRIBUTION,
            TransactionType.EARN_STANDARD,
            TransactionType.SCREEN_TIME_USED
        )

        if (asChildDevice) {
            // Snapshot local state before replacing tables so newer un-synced child work is never clobbered
            val localStandards = dao.getAllStandards().map { it.toDomain() }
            val localChores = dao.getAllChores().map { it.toDomain() }
            val localSpots = dao.getAllSpotChecks().map { it.toDomain() }
            val localIssues = dao.getAllIssues().map { it.toDomain() }
            val localWishes = dao.getAllWishItems().map { it.toDomain() }
            val localPerks = dao.getAllPerkProposals().map { it.toDomain() }
            val localTxs = dao.getEntireLedger().map { it.toDomain() }

            // Defense-in-depth: never store parent PIN/recovery hashes on a linked child device
            val safeIncoming = VaultSnapshotSerializer.redactForChildDevice(incoming, childId = "")

            // Replace non-tombstone tables cleanly from authoritative Parent Hub state
            dao.deleteAllPerkProposals()
            dao.deleteAllWishItems()
            dao.deleteAllPairedDevices()
            dao.deleteAllNotices()
            dao.deleteAllPresets()
            dao.deleteAllIssues()
            dao.deleteAllSpotChecks()
            dao.deleteAllTransactions()
            dao.deleteAllRewards()
            dao.deleteAllChores()
            dao.deleteAllStandards()
            dao.deleteAllChildren()
            dao.deleteAllSettings()

            var nextSettings = safeIncoming.settings.copy(
                id = "primary",
                deviceRole = DeviceRole.LINKED_CHILD.name,
                pairedParentName = parentDeviceName.ifBlank { localSettings?.pairedParentName.orEmpty() },
                pairedParentToken = pairingToken.ifBlank { localSettings?.pairedParentToken.orEmpty() },
                cloudBackupEnabled = false,
                onboarded = true,
                updatedAtEpochMs = now
            )

            val childrenById = LinkedHashMap<String, ChildProfile>()
            safeIncoming.children
                .filterNot { isTombstoned(SyncEntityType.CHILD, it.id, it.updatedAtEpochMs) }
                .forEach { childrenById[it.id] = it }

            // Merge standards: take incoming unless a non-tombstoned local copy is strictly newer
            val incStandardsById = safeIncoming.standards
                .filterNot { isTombstoned(SyncEntityType.STANDARD, it.id, it.updatedAtEpochMs) }
                .associateBy { it.id }
                .toMutableMap()
            localStandards.forEach { loc ->
                if (isTombstoned(SyncEntityType.STANDARD, loc.id, loc.updatedAtEpochMs)) return@forEach
                val inc = incStandardsById[loc.id]
                if (inc != null && loc.updatedAtEpochMs > inc.updatedAtEpochMs) {
                    incStandardsById[loc.id] = loc
                }
            }

            // Merge chores: keep newer local claim/submission or newly proposed kid chore
            val incChoresById = safeIncoming.chores
                .filterNot { isTombstoned(SyncEntityType.CHORE, it.id, it.updatedAtEpochMs) }
                .associateBy { it.id }
                .toMutableMap()
            localChores.forEach { loc ->
                if (isTombstoned(SyncEntityType.CHORE, loc.id, loc.updatedAtEpochMs)) return@forEach
                val inc = incChoresById[loc.id]
                if (inc != null) {
                    if (loc.updatedAtEpochMs > inc.updatedAtEpochMs) incChoresById[loc.id] = loc
                } else if (loc.isKidProposal && loc.updatedAtEpochMs > incoming.exportedAtEpochMs) {
                    incChoresById[loc.id] = loc
                }
            }

            val incSpotsById = safeIncoming.spotChecks
                .filterNot { isTombstoned(SyncEntityType.SPOT_CHECK, it.id, it.updatedAtEpochMs) }
                .associateBy { it.id }
                .toMutableMap()
            localSpots.forEach { loc ->
                if (isTombstoned(SyncEntityType.SPOT_CHECK, loc.id, loc.updatedAtEpochMs)) return@forEach
                val inc = incSpotsById[loc.id]
                if (inc != null && loc.updatedAtEpochMs > inc.updatedAtEpochMs) {
                    incSpotsById[loc.id] = loc
                }
            }

            val incIssuesById = safeIncoming.issues.associateBy { it.id }.toMutableMap()
            localIssues.forEach { loc ->
                val inc = incIssuesById[loc.id]
                if (inc != null && loc.updatedAtEpochMs > inc.updatedAtEpochMs) {
                    incIssuesById[loc.id] = loc
                }
            }

            val incWishesById = safeIncoming.wishItems
                .filterNot { isTombstoned(SyncEntityType.WISH_ITEM, it.id, it.updatedAtEpochMs) }
                .associateBy { it.id }
                .toMutableMap()
            localWishes.forEach { loc ->
                if (isTombstoned(SyncEntityType.WISH_ITEM, loc.id, loc.updatedAtEpochMs)) return@forEach
                val inc = incWishesById[loc.id]
                if (inc != null) {
                    if (loc.updatedAtEpochMs > inc.updatedAtEpochMs) incWishesById[loc.id] = loc
                } else if (loc.updatedAtEpochMs > incoming.exportedAtEpochMs) {
                    incWishesById[loc.id] = loc
                }
            }

            val incPerksById = safeIncoming.perkProposals
                .filterNot { isTombstoned(SyncEntityType.PERK_PROPOSAL, it.id, it.updatedAtEpochMs) }
                .associateBy { it.id }
                .toMutableMap()
            localPerks.forEach { loc ->
                if (isTombstoned(SyncEntityType.PERK_PROPOSAL, loc.id, loc.updatedAtEpochMs)) return@forEach
                val inc = incPerksById[loc.id]
                if (inc != null) {
                    if (loc.updatedAtEpochMs > inc.updatedAtEpochMs) incPerksById[loc.id] = loc
                } else if (loc.updatedAtEpochMs > incoming.exportedAtEpochMs) {
                    incPerksById[loc.id] = loc
                }
            }

            // Preserve any local child-originated transactions created AFTER parent's snapshot timestamp
            // so an out-of-order parent snapshot never erases a child's recent offline activity
            val rewardsById = safeIncoming.rewards
                .filterNot { isTombstoned(SyncEntityType.REWARD, it.id, it.updatedAtEpochMs) }
                .associateBy { it.id }
            val validIncomingTxs = safeIncoming.transactions
                .filterNot { isTombstoned(SyncEntityType.TRANSACTION, it.id, it.updatedAtEpochMs) }
            val validIncomingTxIds = validIncomingTxs.map { it.id }.toSet()
            val incomingPaidStandardKeys = HashSet<Pair<String, String>>().apply {
                validIncomingTxs
                    .filter { it.typeEnum == TransactionType.EARN_STANDARD && it.statusEnum != TransactionStatus.REFUNDED }
                    .forEach { add(it.childId to extractDailyStandardsTxDateKey(it)) }
                childrenById.values.forEach { child ->
                    child.completedDateKeys.forEach { dateKey -> add(child.id to dateKey) }
                }
            }
            val finalTxs = ArrayList<WalletTransaction>(validIncomingTxs)
            val unackedLocalTxs = if (localSettings?.deviceRoleEnum == DeviceRole.LINKED_CHILD) {
                localTxs
                    .filter { tx ->
                        tx.id.isNotBlank() &&
                            tx.id !in validIncomingTxIds &&
                            !isTombstoned(SyncEntityType.TRANSACTION, tx.id, tx.updatedAtEpochMs) &&
                            tx.typeEnum in childOriginatedTxTypes &&
                            tx.createdAtEpochMs > incoming.exportedAtEpochMs
                    }
                    .sortedBy { it.createdAtEpochMs }
            } else {
                emptyList()
            }
            unackedLocalTxs.forEach { pendingTx ->
                val targetChild = childrenById[pendingTx.childId] ?: return@forEach
                val normalizedTx = if (pendingTx.typeEnum == TransactionType.EARN_STANDARD) {
                    val dateKey = extractDailyStandardsTxDateKey(pendingTx)
                    if ((targetChild.id to dateKey) in incomingPaidStandardKeys) return@forEach
                    incomingPaidStandardKeys.add(targetChild.id to dateKey)
                    pendingTx.copy(id = dailyStandardsEarnTxId(targetChild.id, dateKey))
                } else {
                    pendingTx
                }
                val applied = applyChildTransactionReconciliation(
                    tx = normalizedTx,
                    child = targetChild,
                    settings = nextSettings,
                    rewardsById = rewardsById,
                    nowMs = now
                )
                childrenById[targetChild.id] = applied.updatedChild
                nextSettings = applied.updatedSettings
                finalTxs.add(applied.reconciledTx)
            }

            dao.upsertSettings(nextSettings.toEntity())
            if (childrenById.isNotEmpty()) dao.upsertChildren(childrenById.values.map { it.toEntity() })
            if (incStandardsById.isNotEmpty()) dao.upsertStandards(incStandardsById.values.map { it.toEntity() })
            if (incChoresById.isNotEmpty()) dao.upsertChores(incChoresById.values.map { it.toEntity() })
            if (rewardsById.isNotEmpty()) dao.upsertRewards(rewardsById.values.map { it.toEntity() })
            if (finalTxs.isNotEmpty()) dao.upsertTransactions(finalTxs.map { it.toEntity() })
            if (incSpotsById.isNotEmpty()) dao.upsertSpotChecks(incSpotsById.values.map { it.toEntity() })
            if (incIssuesById.isNotEmpty()) dao.upsertIssues(incIssuesById.values.map { it.toEntity() })
            val validPresets = safeIncoming.behaviorPresets
                .filterNot { isTombstoned(SyncEntityType.BEHAVIOR_PRESET, it.id, it.updatedAtEpochMs) }
            if (validPresets.isNotEmpty()) dao.upsertBehaviorPresets(validPresets.map { it.toEntity() })
            if (safeIncoming.notices.isNotEmpty()) dao.upsertNotices(safeIncoming.notices.map { it.toEntity() })
            if (incWishesById.isNotEmpty()) dao.upsertWishItems(incWishesById.values.map { it.toEntity() })
            if (incPerksById.isNotEmpty()) dao.upsertPerkProposals(incPerksById.values.map { it.toEntity() })
        } else {
            // Parent Hub: enforce tombstones against local items that a peer deleted more recently
            dao.getAllWishItems().forEach { loc ->
                if (isTombstoned(SyncEntityType.WISH_ITEM, loc.id, loc.updatedAtEpochMs)) {
                    dao.deleteWishItemById(loc.id)
                }
            }
            dao.getAllStandards().forEach { loc ->
                if (isTombstoned(SyncEntityType.STANDARD, loc.id, loc.updatedAtEpochMs)) {
                    dao.deleteStandardById(loc.id)
                }
            }
            dao.getAllChores().forEach { loc ->
                if (isTombstoned(SyncEntityType.CHORE, loc.id, loc.updatedAtEpochMs)) {
                    dao.deleteChoreById(loc.id)
                }
            }
            dao.getAllSpotChecks().forEach { loc ->
                if (isTombstoned(SyncEntityType.SPOT_CHECK, loc.id, loc.updatedAtEpochMs)) {
                    dao.deleteSpotCheckById(loc.id)
                }
            }
            val tombstonedLocalTxIds = dao.getEntireLedger()
                .filter { loc -> isTombstoned(SyncEntityType.TRANSACTION, loc.id, loc.updatedAtEpochMs) }
                .map { it.id }
            if (tombstonedLocalTxIds.isNotEmpty()) {
                dao.deleteTransactionsByIds(tombstonedLocalTxIds)
            }

            // Merge incoming child task progress, chore claims/submissions, spot checks, appeals, wishes, perks
            val localStds = dao.getAllStandards().associateBy { it.id }
            incoming.standards.forEach { inc ->
                if (isTombstoned(SyncEntityType.STANDARD, inc.id, inc.updatedAtEpochMs)) return@forEach
                if (isTombstoned(SyncEntityType.CHILD, inc.childId, inc.updatedAtEpochMs)) return@forEach
                val existing = localStds[inc.id]
                if (existing == null || inc.updatedAtEpochMs > existing.updatedAtEpochMs) {
                    dao.upsertStandard(inc.toEntity())
                }
            }
            val localChores = dao.getAllChores().associateBy { it.id }
            incoming.chores.forEach { inc ->
                if (isTombstoned(SyncEntityType.CHORE, inc.id, inc.updatedAtEpochMs)) return@forEach
                val existing = localChores[inc.id]
                if (existing == null || inc.updatedAtEpochMs > existing.updatedAtEpochMs) {
                    dao.upsertChore(inc.toEntity())
                }
            }
            val localSpots = dao.getAllSpotChecks().associateBy { it.id }
            incoming.spotChecks.forEach { inc ->
                if (isTombstoned(SyncEntityType.SPOT_CHECK, inc.id, inc.updatedAtEpochMs)) return@forEach
                if (isTombstoned(SyncEntityType.CHILD, inc.childId, inc.updatedAtEpochMs)) return@forEach
                val existing = localSpots[inc.id]
                if (existing == null || inc.updatedAtEpochMs > existing.updatedAtEpochMs) {
                    dao.upsertSpotCheck(inc.toEntity())
                }
            }
            val localIssues = dao.getAllIssues().associateBy { it.id }
            incoming.issues.forEach { inc ->
                if (isTombstoned(SyncEntityType.CHILD, inc.childId, inc.updatedAtEpochMs)) return@forEach
                val existing = localIssues[inc.id]
                if (existing == null || inc.updatedAtEpochMs > existing.updatedAtEpochMs) {
                    dao.upsertIssue(inc.toEntity())
                }
            }
            val localWishes = dao.getAllWishItems().associateBy { it.id }
            incoming.wishItems.forEach { inc ->
                if (isTombstoned(SyncEntityType.WISH_ITEM, inc.id, inc.updatedAtEpochMs)) return@forEach
                if (isTombstoned(SyncEntityType.CHILD, inc.childId, inc.updatedAtEpochMs)) return@forEach
                val existing = localWishes[inc.id]
                if (existing == null || inc.updatedAtEpochMs > existing.updatedAtEpochMs) {
                    dao.upsertWishItem(inc.toEntity())
                }
            }
            val localPerks = dao.getAllPerkProposals().associateBy { it.id }
            incoming.perkProposals.forEach { inc ->
                if (isTombstoned(SyncEntityType.PERK_PROPOSAL, inc.id, inc.updatedAtEpochMs)) return@forEach
                if (isTombstoned(SyncEntityType.CHILD, inc.childId, inc.updatedAtEpochMs)) return@forEach
                val existing = localPerks[inc.id]
                if (existing == null || inc.updatedAtEpochMs > existing.updatedAtEpochMs) {
                    dao.upsertPerkProposal(inc.toEntity())
                }
            }

            // Merge child streak/completion-day & goal metadata without trusting raw client balances
            val childrenById = dao.getAllChildren()
                .associate { it.id to it.toDomain() }
                .toMutableMap()
            // Capture pre-merge completed dates so incoming EARN_STANDARD cannot double-pay a day already credited on Parent Hub
            val preMergeCompletedDatesByChild = childrenById.mapValues { it.value.completedDateKeys.toSet() }
            val modifiedChildIds = HashSet<String>()
            val todayIso = RolloverCalculator.formatIsoDateKey(now)
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = now }
            val todayDayCode = when (cal.get(java.util.Calendar.DAY_OF_WEEK)) {
                java.util.Calendar.MONDAY -> "M"
                java.util.Calendar.TUESDAY -> "T"
                java.util.Calendar.WEDNESDAY -> "W"
                java.util.Calendar.THURSDAY -> "Th"
                java.util.Calendar.FRIDAY -> "F"
                java.util.Calendar.SATURDAY -> "Sa"
                else -> "Su"
            }

            incoming.children.forEach { incChild ->
                if (isTombstoned(SyncEntityType.CHILD, incChild.id, incChild.updatedAtEpochMs)) return@forEach
                val local = childrenById[incChild.id] ?: return@forEach
                val mergedWeekDays = (local.weekCompletedDays + incChild.weekCompletedDays).distinct()
                val mergedDateKeys = (local.completedDateKeys + incChild.completedDateKeys).distinct().sorted()
                val candidateWithDays = local.copy(
                    weekCompletedDays = mergedWeekDays,
                    completedDateKeys = mergedDateKeys
                )
                val reconciledStreak = TidyPayEconomics.effectiveStreakDays(
                    child = candidateWithDays,
                    todayDateKey = todayIso,
                    todayDayCode = todayDayCode
                )
                val adoptChildGoal = incChild.updatedAtEpochMs > local.updatedAtEpochMs &&
                    incChild.savingsGoalName.isNotBlank()
                val updated = candidateWithDays.copy(
                    currentStreakDays = maxOf(local.currentStreakDays, reconciledStreak),
                    savingsGoalName = if (adoptChildGoal) incChild.savingsGoalName else local.savingsGoalName,
                    savingsGoalTargetPence = if (adoptChildGoal) {
                        incChild.savingsGoalTargetPence.coerceAtLeast(100L)
                    } else {
                        local.savingsGoalTargetPence
                    },
                    updatedAtEpochMs = if (mergedWeekDays != local.weekCompletedDays ||
                        mergedDateKeys != local.completedDateKeys ||
                        adoptChildGoal
                    ) now else local.updatedAtEpochMs
                )
                if (updated != local) {
                    childrenById[local.id] = updated
                    modifiedChildIds.add(local.id)
                }
            }

            // Reconcile every new child-originated transaction strictly once (idempotent by tx.id and child+date for Daily Standards)
            val existingLocalTxs = dao.getEntireLedger().map { it.toDomain() }
            val localTxIds = existingLocalTxs.map { it.id }.toMutableSet()
            val paidStandardChildDates = HashSet<Pair<String, String>>().apply {
                existingLocalTxs
                    .filter { it.typeEnum == TransactionType.EARN_STANDARD && it.statusEnum != TransactionStatus.REFUNDED }
                    .forEach { add(it.childId to extractDailyStandardsTxDateKey(it)) }
                preMergeCompletedDatesByChild.forEach { (childId, dateKeys) ->
                    dateKeys.forEach { dateKey -> add(childId to dateKey) }
                }
            }
            val localRewardsById = dao.getAllRewards().associate { it.id to it.toDomain() }
            var mutableSettings = localSettings ?: FamilySettings(onboarded = true)
            var settingsModified = false

            val newIncomingTxs = incoming.transactions
                .filter { tx ->
                    tx.id.isNotBlank() &&
                        tx.id !in localTxIds &&
                        !isTombstoned(SyncEntityType.TRANSACTION, tx.id, tx.updatedAtEpochMs)
                }
                .sortedBy { it.createdAtEpochMs }

            newIncomingTxs.forEach { incTx ->
                val child = childrenById[incTx.childId] ?: return@forEach
                if (isTombstoned(SyncEntityType.CHILD, child.id, incTx.createdAtEpochMs)) return@forEach

                if (incTx.typeEnum in childOriginatedTxTypes) {
                    val normalizedTx = if (incTx.typeEnum == TransactionType.EARN_STANDARD) {
                        val stdDateKey = extractDailyStandardsTxDateKey(incTx)
                        val deterministicId = dailyStandardsEarnTxId(child.id, stdDateKey)
                        if (deterministicId in localTxIds ||
                            isTombstoned(SyncEntityType.TRANSACTION, deterministicId, incTx.updatedAtEpochMs) ||
                            (child.id to stdDateKey) in paidStandardChildDates
                        ) {
                            return@forEach
                        }
                        paidStandardChildDates.add(child.id to stdDateKey)
                        localTxIds.add(deterministicId)
                        incTx.copy(id = deterministicId)
                    } else {
                        localTxIds.add(incTx.id)
                        incTx
                    }
                    val applied = applyChildTransactionReconciliation(
                        tx = normalizedTx,
                        child = child,
                        settings = mutableSettings,
                        rewardsById = localRewardsById,
                        nowMs = now
                    )
                    if (applied.updatedChild != child) {
                        childrenById[child.id] = applied.updatedChild
                        modifiedChildIds.add(child.id)
                    }
                    if (applied.updatedSettings != mutableSettings) {
                        mutableSettings = applied.updatedSettings
                        settingsModified = true
                    }
                    dao.upsertTransaction(applied.reconciledTx.toEntity())
                } else {
                    // Record non-child-mutating historical tx without altering authoritative parent balance
                    localTxIds.add(incTx.id)
                    dao.upsertTransaction(incTx.toEntity())
                }
            }

            if (modifiedChildIds.isNotEmpty()) {
                val allTxsAfter = dao.getEntireLedger().map { it.toDomain() }
                modifiedChildIds.forEach { cid ->
                    val c = childrenById[cid] ?: return@forEach
                    val badges = BadgeEvaluator.evaluateEarnedBadgeIds(child = c, transactions = allTxsAfter)
                    dao.upsertChild(c.copy(earnedBadgeIds = badges).toEntity())
                }
            }
            if (settingsModified) {
                dao.upsertSettings(mutableSettings.toEntity())
            }
        }
    }
}

private data class ReconciledTxOutcome(
    val updatedChild: ChildProfile,
    val updatedSettings: FamilySettings,
    val reconciledTx: WalletTransaction
)

private fun applyChildTransactionReconciliation(
    tx: WalletTransaction,
    child: ChildProfile,
    settings: FamilySettings,
    rewardsById: Map<String, RewardItem>,
    nowMs: Long
): ReconciledTxOutcome {
    if (tx.typeEnum in setOf(
            TransactionType.REDEEM_REWARD,
            TransactionType.CASHOUT_REQUEST,
            TransactionType.CHARITY_GIFT,
            TransactionType.FAMILY_GOAL_CONTRIBUTION,
            TransactionType.SCREEN_TIME_USED
        ) && (tx.amountPence > 0L || tx.pointsDelta > 0L)
    ) {
        return ReconciledTxOutcome(
            child,
            settings,
            tx.copy(
                status = TransactionStatus.REFUNDED.name,
                updatedAtEpochMs = nowMs
            )
        )
    }

    return when (tx.typeEnum) {
        TransactionType.REDEEM_REWARD -> {
            val costPence = (-tx.amountPence).coerceAtLeast(0L)
            val costPoints = (-tx.pointsDelta).coerceAtLeast(0L)
            if (tx.statusEnum != TransactionStatus.REFUNDED &&
                !child.isRewardsLockedByGrounded(nowMs) &&
                child.balancePence >= costPence &&
                child.pointsBalance >= costPoints
            ) {
                val reward = rewardsById[tx.rewardId]
                val bankMinutes = when {
                    tx.screenTimeMinutes > 0L -> tx.screenTimeMinutes
                    reward != null -> ScreenTimeBankEngine.resolveRewardBankMinutes(reward)
                    else -> 0L
                }
                val nextChild = child.copy(
                    balancePence = (child.balancePence - costPence).coerceAtLeast(0L),
                    pointsBalance = (child.pointsBalance - costPoints).coerceAtLeast(0L),
                    screenTimeBankMinutes = (child.screenTimeBankMinutes + bankMinutes)
                        .coerceAtMost(ScreenTimeBankEngine.MAX_BANK_MINUTES),
                    updatedAtEpochMs = nowMs
                )
                ReconciledTxOutcome(nextChild, settings, tx)
            } else if (tx.statusEnum == TransactionStatus.REFUNDED) {
                ReconciledTxOutcome(child, settings, tx)
            } else {
                val declinedTitle = if (tx.title.contains("Declined:", ignoreCase = true)) {
                    tx.title
                } else {
                    "${tx.title} (Declined: insufficient balance)"
                }
                ReconciledTxOutcome(
                    child,
                    settings,
                    tx.copy(
                        title = declinedTitle,
                        status = TransactionStatus.REFUNDED.name,
                        updatedAtEpochMs = nowMs
                    )
                )
            }
        }

        TransactionType.CASHOUT_REQUEST -> {
            val amountPence = (-tx.amountPence).coerceAtLeast(0L)
            val costPoints = (-tx.pointsDelta).coerceAtLeast(0L)
            if (tx.statusEnum != TransactionStatus.REFUNDED &&
                amountPence > 0L &&
                child.balancePence >= amountPence &&
                child.pointsBalance >= costPoints
            ) {
                val nextChild = child.copy(
                    balancePence = (child.balancePence - amountPence).coerceAtLeast(0L),
                    pointsBalance = (child.pointsBalance - costPoints).coerceAtLeast(0L),
                    updatedAtEpochMs = nowMs
                )
                ReconciledTxOutcome(nextChild, settings, tx)
            } else if (tx.statusEnum == TransactionStatus.REFUNDED) {
                ReconciledTxOutcome(child, settings, tx)
            } else {
                val declinedTitle = if (tx.title.contains("Declined:", ignoreCase = true)) {
                    tx.title
                } else {
                    "${tx.title} (Declined: insufficient balance)"
                }
                ReconciledTxOutcome(
                    child,
                    settings,
                    tx.copy(
                        title = declinedTitle,
                        status = TransactionStatus.REFUNDED.name,
                        updatedAtEpochMs = nowMs
                    )
                )
            }
        }

        TransactionType.VAULT_TRANSFER -> {
            val deltaToVault = -tx.amountPence
            when {
                deltaToVault > 0L && child.balancePence >= deltaToVault -> {
                    val nextChild = child.copy(
                        balancePence = (child.balancePence - deltaToVault).coerceAtLeast(0L),
                        savedGoalPence = child.savedGoalPence + deltaToVault,
                        updatedAtEpochMs = nowMs
                    )
                    ReconciledTxOutcome(nextChild, settings, tx)
                }
                deltaToVault < 0L && child.savedGoalPence >= -deltaToVault -> {
                    val withdraw = -deltaToVault
                    val nextChild = child.copy(
                        balancePence = child.balancePence + withdraw,
                        savedGoalPence = (child.savedGoalPence - withdraw).coerceAtLeast(0L),
                        updatedAtEpochMs = nowMs
                    )
                    ReconciledTxOutcome(nextChild, settings, tx)
                }
                else -> {
                    ReconciledTxOutcome(
                        child,
                        settings,
                        tx.copy(
                            status = TransactionStatus.REFUNDED.name,
                            updatedAtEpochMs = nowMs
                        )
                    )
                }
            }
        }

        TransactionType.PARENT_MATCH -> {
            val bonus = tx.amountPence.coerceAtLeast(0L)
            if (bonus > 0L && settings.parentMatchPercent > 0) {
                val nextChild = child.copy(
                    savedGoalPence = child.savedGoalPence + bonus,
                    updatedAtEpochMs = nowMs
                )
                ReconciledTxOutcome(nextChild, settings, tx)
            } else {
                ReconciledTxOutcome(child, settings, tx)
            }
        }

        TransactionType.CHARITY_GIFT -> {
            val donate = (-tx.amountPence).coerceAtLeast(0L)
            if (donate > 0L && child.giveBalancePence >= donate) {
                val nextChild = child.copy(
                    giveBalancePence = (child.giveBalancePence - donate).coerceAtLeast(0L),
                    totalDonatedPence = child.totalDonatedPence + donate,
                    updatedAtEpochMs = nowMs
                )
                ReconciledTxOutcome(nextChild, settings, tx)
            } else {
                ReconciledTxOutcome(
                    child,
                    settings,
                    tx.copy(
                        status = TransactionStatus.REFUNDED.name,
                        updatedAtEpochMs = nowMs
                    )
                )
            }
        }

        TransactionType.FAMILY_GOAL_CONTRIBUTION -> {
            val contrib = (-tx.amountPence).coerceAtLeast(0L)
            val ptsCost = (-tx.pointsDelta).coerceAtLeast(0L)
            if (contrib > 0L &&
                child.balancePence >= contrib &&
                child.pointsBalance >= ptsCost &&
                FamilyGoalAndAllowanceEngine.isSharedGoalVisible(settings)
            ) {
                val nextChild = child.copy(
                    balancePence = (child.balancePence - contrib).coerceAtLeast(0L),
                    pointsBalance = (child.pointsBalance - ptsCost).coerceAtLeast(0L),
                    updatedAtEpochMs = nowMs
                )
                val nextSettings = settings.copy(
                    sharedGoalSavedPence = settings.sharedGoalSavedPence + contrib,
                    updatedAtEpochMs = nowMs
                )
                ReconciledTxOutcome(nextChild, nextSettings, tx)
            } else {
                ReconciledTxOutcome(
                    child,
                    settings,
                    tx.copy(
                        status = TransactionStatus.REFUNDED.name,
                        updatedAtEpochMs = nowMs
                    )
                )
            }
        }

        TransactionType.EARN_STANDARD -> {
            val rawEarned = tx.amountPence.coerceAtLeast(0L)
            if (rawEarned > 0L) {
                val capResult = TidyPayEconomics.applyWeeklyCap(
                    rawAwardPence = rawEarned,
                    currentWeeklyEarnedPence = child.weeklyEarnedPence,
                    weeklyBudgetPence = settings.weeklyBudgetPence
                )
                val awardedPence = capResult.awardedPence
                val awardedPoints = TidyPayEconomics.penceToPoints(awardedPence, settings.pointsPerPound)
                val reconciledTitle = if (capResult.hitWeeklyCap) {
                    "Daily Standards Complete (Weekly cap reached)"
                } else {
                    tx.title.ifBlank { "Daily Standards Complete" }
                }
                if (awardedPence > 0L) {
                    val split = BucketSplitCalculator.splitEarnings(
                        amountPence = awardedPence,
                        spendPct = settings.spendSplitPct,
                        savePct = settings.saveSplitPct,
                        givePct = settings.giveSplitPct
                    )
                    val nextChild = child.copy(
                        balancePence = child.balancePence + split.spendPence,
                        savedGoalPence = child.savedGoalPence + split.savePence,
                        giveBalancePence = child.giveBalancePence + split.givePence,
                        pointsBalance = child.pointsBalance + awardedPoints,
                        weeklyEarnedPence = capResult.newWeeklyEarnedPence,
                        personalBestPence = maxOf(child.personalBestPence, capResult.newWeeklyEarnedPence),
                        updatedAtEpochMs = nowMs
                    )
                    ReconciledTxOutcome(
                        nextChild,
                        settings,
                        tx.copy(
                            title = reconciledTitle,
                            amountPence = awardedPence,
                            pointsDelta = awardedPoints,
                            updatedAtEpochMs = nowMs
                        )
                    )
                } else {
                    ReconciledTxOutcome(
                        child,
                        settings,
                        tx.copy(
                            title = reconciledTitle,
                            amountPence = 0L,
                            pointsDelta = 0L,
                            updatedAtEpochMs = nowMs
                        )
                    )
                }
            } else {
                ReconciledTxOutcome(child, settings, tx)
            }
        }

        TransactionType.SCREEN_TIME_USED -> {
            val minsUsed = tx.screenTimeMinutes.takeIf { it > 0L } ?: extractMinutesFromScreenTxTitle(tx.title)
            if (tx.statusEnum != TransactionStatus.REFUNDED &&
                minsUsed > 0L &&
                !child.isScreenTimeLockedByGrounded(nowMs) &&
                child.screenTimeBankMinutes >= minsUsed
            ) {
                val nextChild = child.copy(
                    screenTimeBankMinutes = (child.screenTimeBankMinutes - minsUsed).coerceAtLeast(0L),
                    updatedAtEpochMs = nowMs
                )
                ReconciledTxOutcome(nextChild, settings, tx)
            } else if (tx.statusEnum == TransactionStatus.REFUNDED) {
                ReconciledTxOutcome(child, settings, tx)
            } else {
                ReconciledTxOutcome(
                    child,
                    settings,
                    tx.copy(
                        status = TransactionStatus.REFUNDED.name,
                        updatedAtEpochMs = nowMs
                    )
                )
            }
        }

        else -> ReconciledTxOutcome(child, settings, tx)
    }
}

private fun extractMinutesFromScreenTxTitle(title: String): Long {
    val hrMinMatch = Regex("""(\d+)\s*h\s*(\d+)\s*m""", RegexOption.IGNORE_CASE).find(title)
    if (hrMinMatch != null) {
        val h = hrMinMatch.groupValues[1].toLongOrNull() ?: 0L
        val m = hrMinMatch.groupValues[2].toLongOrNull() ?: 0L
        return (h * 60L + m).coerceAtLeast(0L)
    }
    val hrOnlyMatch = Regex("""(\d+)\s*h\b""", RegexOption.IGNORE_CASE).find(title)
    if (hrOnlyMatch != null) {
        return ((hrOnlyMatch.groupValues[1].toLongOrNull() ?: 0L) * 60L).coerceAtLeast(0L)
    }
    val minMatch = Regex("""(\d+)\s*m(?:in)?\b""", RegexOption.IGNORE_CASE).find(title)
    return (minMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L).coerceAtLeast(0L)
}

internal suspend fun TidyPayRepository.upsertPairedDeviceImpl(device: PairedDevice): Result<Unit> = runCatching {
    dao.upsertPairedDevice(device.copy(updatedAtEpochMs = System.currentTimeMillis()).toEntity())
}

internal suspend fun TidyPayRepository.setPairedDeviceRemoteResetArmedImpl(peerId: String, armed: Boolean): Result<Unit> = runCatching {
    val existing = dao.getPairedDeviceById(peerId)?.toDomain() ?: return@runCatching
    dao.upsertPairedDevice(
        existing.copy(
            remoteResetArmed = armed,
            updatedAtEpochMs = System.currentTimeMillis()
        ).toEntity()
    )
}

internal suspend fun TidyPayRepository.markPairedDeviceSyncedImpl(peerId: String, nowMs: Long): Result<Unit> =
    runCatching {
        val existing = dao.getPairedDeviceById(peerId)?.toDomain() ?: return@runCatching
        dao.upsertPairedDevice(
            existing.copy(lastSyncedEpochMs = nowMs, updatedAtEpochMs = nowMs).toEntity()
        )
    }

internal suspend fun TidyPayRepository.markPairedDeviceResetExecutedImpl(peerId: String, nowMs: Long): Result<Unit> =
    runCatching {
        val existing = dao.getPairedDeviceById(peerId)?.toDomain() ?: return@runCatching
        dao.upsertPairedDevice(
            existing.copy(
                remoteResetArmed = false,
                lastRemoteResetEpochMs = nowMs,
                updatedAtEpochMs = nowMs
            ).toEntity()
        )
    }

internal suspend fun TidyPayRepository.removePairedDeviceImpl(peerId: String): Result<Unit> = runCatching {
    dao.deletePairedDeviceById(peerId)
}

internal suspend fun TidyPayRepository.verifyRemoteResetTokenImpl(incomingToken: String): Boolean {
    val settings = dao.getSettings()?.toDomain() ?: return false
    return settings.deviceRoleEnum == DeviceRole.LINKED_CHILD &&
        settings.pairedParentToken.isNotBlank() &&
        incomingToken.isNotBlank() &&
        settings.pairedParentToken == incomingToken
}
