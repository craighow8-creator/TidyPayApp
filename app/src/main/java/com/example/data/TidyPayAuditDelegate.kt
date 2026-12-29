package com.example.data

import android.util.Log
import androidx.room.withTransaction

/**
 * Closed-loop Parent Audit & Log Failure + Admin Override delegate extracted from [TidyPayRepository].
 *
 * - Logging a failure marks the Daily Standard or Extra Chore `auditStatus = FAILED`,
 *   saves the prior completion state so an override can restore it faithfully,
 *   strips today's Star Day credit / streak credit from the child profile,
 *   and sets a hard daily unlock block (`auditBlockedDateKey = todayIso`) that blocks
 *   screen time, Rewards, and cashouts until a parent explicitly overrides it.
 * - Overriding (`VOID_FAILURE`, `MANUAL_APPROVE`, `ISSUE_BONUS`) clears the failed state,
 *   restores streak / Star Day credit, optionally credits a deterministic one-time bonus
 *   (preventing co-parent double-pay), and lifts the daily unlock block only when no other
 *   failed audit remains for `todayIso`.
 */
enum class RepositoryAuditOverrideAction {
    VOID_FAILURE,
    MANUAL_APPROVE,
    ISSUE_BONUS
}

internal suspend fun TidyPayRepository.logStandardAuditFailureImpl(
    standardId: String,
    note: String,
    beforeCapturedAtMs: Long,
    afterCapturedAtMs: Long,
    beforeThumbId: String,
    afterThumbId: String,
    todayIso: String = RolloverCalculator.formatIsoDateKey(System.currentTimeMillis()),
    todayDayCode: String = TidyPayEconomics.computeTodayDayCode()
): Result<DailyStandard> = runCatching {
    require(beforeCapturedAtMs > 0L && afterCapturedAtMs > 0L) {
        "Both live Before and After photos with capture timestamps are required."
    }
    val now = System.currentTimeMillis()
    var savedStandard: DailyStandard? = null
    database.withTransaction {
        val existing = dao.getStandardById(standardId)?.toDomain()
            ?: throw IllegalStateException("Daily Standard not found.")
        val child = dao.getChildById(existing.childId)?.toDomain()
            ?: throw IllegalStateException("Child profile not found.")

        val updatedStandard = existing.copy(
            completedToday = false,
            inProgressToday = false,
            verifiedByParent = false,
            flaggedNote = note.trim().take(240),
            auditStatus = AuditStatus.FAILED.name,
            auditNote = note.trim().take(240),
            auditBeforeCapturedAtMs = beforeCapturedAtMs,
            auditAfterCapturedAtMs = afterCapturedAtMs,
            auditLoggedAtMs = now,
            auditDateKey = todayIso,
            auditPrevCompleted = existing.completedToday || existing.auditPrevCompleted,
            auditBeforeThumbId = beforeThumbId.take(128),
            auditAfterThumbId = afterThumbId.take(128),
            progressDateKey = todayIso,
            updatedAtEpochMs = nextMonotonicUpdatedAt(existing.updatedAtEpochMs, now, "logStandardAuditFailure:${existing.id}")
        )
        dao.upsertStandard(updatedStandard.toEntity())
        savedStandard = updatedStandard

        val strippedChild = applyAuditFailureBlockToChild(
            child = child,
            itemId = existing.id,
            itemTitle = existing.title,
            note = note.trim(),
            todayIso = todayIso,
            todayDayCode = todayDayCode,
            nowMs = now
        )
        dao.upsertChild(strippedChild.toEntity())
    }
    savedStandard!!
}

internal suspend fun TidyPayRepository.logChoreAuditFailureImpl(
    choreId: String,
    note: String,
    beforeCapturedAtMs: Long,
    afterCapturedAtMs: Long,
    beforeThumbId: String,
    afterThumbId: String,
    todayIso: String = RolloverCalculator.formatIsoDateKey(System.currentTimeMillis()),
    todayDayCode: String = TidyPayEconomics.computeTodayDayCode()
): Result<ChoreJob> = runCatching {
    require(beforeCapturedAtMs > 0L && afterCapturedAtMs > 0L) {
        "Both live Before and After photos with capture timestamps are required."
    }
    val now = System.currentTimeMillis()
    var savedChore: ChoreJob? = null
    database.withTransaction {
        val existing = dao.getChoreById(choreId)?.toDomain()
            ?: throw IllegalStateException("Extra Chore not found.")
        val targetChildId = existing.claimedByChildId.ifBlank { existing.assignedChildId }
        val child = if (targetChildId.isNotBlank()) dao.getChildById(targetChildId)?.toDomain() else null

        val updatedChore = existing.copy(
            status = if (existing.statusEnum == ChoreStatus.APPROVED || existing.statusEnum == ChoreStatus.AWAITING_APPROVAL) {
                ChoreStatus.IN_PROGRESS.name
            } else {
                existing.status
            },
            rejectedReason = note.trim().take(240),
            auditStatus = AuditStatus.FAILED.name,
            auditNote = note.trim().take(240),
            auditBeforeCapturedAtMs = beforeCapturedAtMs,
            auditAfterCapturedAtMs = afterCapturedAtMs,
            auditLoggedAtMs = now,
            auditDateKey = todayIso,
            auditPrevStatus = existing.status,
            auditBeforeThumbId = beforeThumbId.take(128),
            auditAfterThumbId = afterThumbId.take(128),
            updatedAtEpochMs = nextMonotonicUpdatedAt(existing.updatedAtEpochMs, now, "logChoreAuditFailure:${existing.id}")
        )
        dao.upsertChore(updatedChore.toEntity())
        savedChore = updatedChore

        if (child != null) {
            val strippedChild = applyAuditFailureBlockToChild(
                child = child,
                itemId = existing.id,
                itemTitle = existing.title,
                note = note.trim(),
                todayIso = todayIso,
                todayDayCode = todayDayCode,
                nowMs = now
            )
            dao.upsertChild(strippedChild.toEntity())
        }
    }
    savedChore!!
}

internal suspend fun TidyPayRepository.overrideAuditFailureImpl(
    itemType: String,
    itemId: String,
    action: RepositoryAuditOverrideAction,
    bonusPence: Long = 0L,
    bonusPoints: Long = 0L,
    note: String = "",
    todayIso: String = RolloverCalculator.formatIsoDateKey(System.currentTimeMillis()),
    todayDayCode: String = TidyPayEconomics.computeTodayDayCode()
): Result<Unit> = runCatching {
    val now = System.currentTimeMillis()
    val nextAuditStatus = when (action) {
        RepositoryAuditOverrideAction.VOID_FAILURE -> AuditStatus.OVERRIDDEN_VOID
        RepositoryAuditOverrideAction.MANUAL_APPROVE -> AuditStatus.OVERRIDDEN_APPROVED
        RepositoryAuditOverrideAction.ISSUE_BONUS -> AuditStatus.OVERRIDDEN_BONUS
    }
    database.withTransaction {
        val targetChildId: String
        val itemTitle: String
        val auditDateKey: String
        val auditLoggedAtMs: Long

        if (itemType == "standard") {
            val std = dao.getStandardById(itemId)?.toDomain()
                ?: throw IllegalStateException("Daily Standard not found.")
            targetChildId = std.childId
            itemTitle = std.title
            auditDateKey = std.auditDateKey.ifBlank { todayIso }
            auditLoggedAtMs = std.auditLoggedAtMs
            val shouldComplete = when (action) {
                RepositoryAuditOverrideAction.VOID_FAILURE -> std.auditPrevCompleted
                RepositoryAuditOverrideAction.MANUAL_APPROVE,
                RepositoryAuditOverrideAction.ISSUE_BONUS -> true
            }
            val nextUpdatedAt = nextMonotonicUpdatedAt(std.updatedAtEpochMs, now, "overrideAuditFailure:${std.id}")
            val updatedStd = std.copy(
                completedToday = shouldComplete,
                inProgressToday = false,
                verifiedByParent = action != RepositoryAuditOverrideAction.VOID_FAILURE || shouldComplete,
                flaggedNote = "",
                auditStatus = nextAuditStatus.name,
                auditNote = note.trim().ifBlank { std.auditNote }.take(240),
                progressDateKey = todayIso,
                updatedAtEpochMs = nextUpdatedAt
            )
            dao.upsertStandard(updatedStd.toEntity())
            Log.d(
                TidyPayRepository.STANDARDS_TAG,
                "overrideAuditFailure id=${std.id} title=\"${std.title}\" action=$action done=$shouldComplete date=$todayIso prevTs=${std.updatedAtEpochMs} nextTs=$nextUpdatedAt"
            )
        } else {
            val chore = dao.getChoreById(itemId)?.toDomain()
                ?: throw IllegalStateException("Extra Chore not found.")
            targetChildId = chore.claimedByChildId.ifBlank { chore.assignedChildId }
            itemTitle = chore.title
            auditDateKey = chore.auditDateKey.ifBlank { todayIso }
            auditLoggedAtMs = chore.auditLoggedAtMs
            val nextStatus = when (action) {
                RepositoryAuditOverrideAction.VOID_FAILURE -> chore.auditPrevStatus.ifBlank { ChoreStatus.IN_PROGRESS.name }
                RepositoryAuditOverrideAction.MANUAL_APPROVE,
                RepositoryAuditOverrideAction.ISSUE_BONUS -> ChoreStatus.APPROVED.name
            }
            val updatedChore = chore.copy(
                status = nextStatus,
                rejectedReason = "",
                auditStatus = nextAuditStatus.name,
                auditNote = note.trim().ifBlank { chore.auditNote }.take(240),
                updatedAtEpochMs = nextMonotonicUpdatedAt(chore.updatedAtEpochMs, now, "overrideChoreAudit:${chore.id}")
            )
            dao.upsertChore(updatedChore.toEntity())
        }

        if (targetChildId.isNotBlank()) {
            val child = dao.getChildById(targetChildId)?.toDomain() ?: return@withTransaction

            // Check if any OTHER failed audits remain active for this child today
            val otherFailedStd = dao.getAllStandards()
                .map { it.toDomain() }
                .firstOrNull {
                    it.childId == targetChildId &&
                        it.id != itemId &&
                        it.isAuditFailed &&
                        (it.auditDateKey.isBlank() || it.auditDateKey == todayIso)
                }
            val otherFailedChore = dao.getAllChores()
                .map { it.toDomain() }
                .firstOrNull {
                    (it.claimedByChildId == targetChildId || (it.claimedByChildId.isBlank() && it.assignedChildId == targetChildId)) &&
                        it.id != itemId &&
                        it.isAuditFailed &&
                        (it.auditDateKey.isBlank() || it.auditDateKey == todayIso)
                }
            val stillBlocked = otherFailedStd != null || otherFailedChore != null

            // Restore Star Day / streak credit for today if none of today's other audits are failed
            val nextWeekDays = if (!stillBlocked && auditDateKey == todayIso && !child.weekCompletedDays.contains(todayDayCode)) {
                (child.weekCompletedDays + todayDayCode).distinct()
            } else {
                child.weekCompletedDays
            }
            val nextDateKeys = if (!stillBlocked && auditDateKey == todayIso && !child.completedDateKeys.contains(todayIso)) {
                (child.completedDateKeys + todayIso).distinct()
            } else {
                child.completedDateKeys
            }
            val nextStreak = if (!stillBlocked && auditDateKey == todayIso && !child.completedDateKeys.contains(todayIso)) {
                (child.currentStreakDays + 1L).coerceAtLeast(1L)
            } else {
                child.currentStreakDays
            }

            var nextBalance = child.balancePence
            var nextPoints = child.pointsBalance
            var nextWeeklyEarned = child.weeklyEarnedPence
            var nextPersonalBest = child.personalBestPence

            if (action == RepositoryAuditOverrideAction.ISSUE_BONUS) {
                val safePence = bonusPence.coerceIn(0L, 100_000L)
                val safePoints = bonusPoints.coerceIn(0L, 100_000L)
                if (safePence > 0L || safePoints > 0L) {
                    val txId = "tx_audit_bonus_${itemType}_${itemId}_${auditLoggedAtMs.coerceAtLeast(1L)}"
                    val alreadyCredited = dao.getEntireLedger().any { it.id == txId }
                    if (!alreadyCredited) {
                        nextBalance += safePence
                        nextPoints += safePoints
                        nextWeeklyEarned += safePence
                        nextPersonalBest = maxOf(nextPersonalBest, nextWeeklyEarned)
                        dao.upsertTransaction(
                            WalletTransaction(
                                id = txId,
                                childId = child.id,
                                childName = child.name,
                                title = "Audit Override Bonus: $itemTitle",
                                type = TransactionType.EARN_BONUS.name,
                                amountPence = safePence,
                                pointsDelta = safePoints,
                                status = TransactionStatus.COMPLETED.name,
                                createdAtEpochMs = now,
                                updatedAtEpochMs = now
                            ).toEntity()
                        )
                    }
                }
            }

            val updatedChild = child.copy(
                balancePence = nextBalance,
                pointsBalance = nextPoints,
                weeklyEarnedPence = nextWeeklyEarned,
                personalBestPence = nextPersonalBest,
                weekCompletedDays = nextWeekDays,
                completedDateKeys = nextDateKeys,
                currentStreakDays = nextStreak,
                auditBlockedDateKey = when {
                    otherFailedStd != null -> todayIso
                    otherFailedChore != null -> todayIso
                    else -> ""
                },
                auditBlockedReason = when {
                    otherFailedStd != null -> otherFailedStd.auditNote.ifBlank { "Parent audit failed on \"${otherFailedStd.title}\"." }
                    otherFailedChore != null -> otherFailedChore.auditNote.ifBlank { "Parent audit failed on \"${otherFailedChore.title}\"." }
                    else -> ""
                },
                auditBlockedItemId = when {
                    otherFailedStd != null -> otherFailedStd.id
                    otherFailedChore != null -> otherFailedChore.id
                    else -> ""
                },
                updatedAtEpochMs = now
            )
            dao.upsertChild(updatedChild.toEntity())
        }
    }
}

private fun applyAuditFailureBlockToChild(
    child: ChildProfile,
    itemId: String,
    itemTitle: String,
    note: String,
    todayIso: String,
    todayDayCode: String,
    nowMs: Long
): ChildProfile {
    val hadTodayKey = child.completedDateKeys.contains(todayIso)
    val nextWeekDays = child.weekCompletedDays.filterNot { it == todayDayCode }
    val nextDateKeys = child.completedDateKeys.filterNot { it == todayIso }
    val nextStreak = if (hadTodayKey) (child.currentStreakDays - 1L).coerceAtLeast(0L) else child.currentStreakDays
    val reasonText = if (note.isNotBlank()) {
        "Audit failed on \"$itemTitle\": $note"
    } else {
        "Audit failed on \"$itemTitle\". Unlock paused until a parent overrides this in Admin HQ."
    }
    return child.copy(
        weekCompletedDays = nextWeekDays,
        completedDateKeys = nextDateKeys,
        currentStreakDays = nextStreak,
        auditBlockedDateKey = todayIso,
        auditBlockedReason = reasonText.take(160),
        auditBlockedItemId = itemId.take(128),
        updatedAtEpochMs = nowMs
    )
}
