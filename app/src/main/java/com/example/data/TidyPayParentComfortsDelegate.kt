package com.example.data

import androidx.room.withTransaction
import com.example.data.cloud.LedgerTransactionIds

/**
 * Chore Auto-Rotation, Screen-Time Bank, Wish List Planner, Parent Comforts (IRL Card Spend,
 * Gift Money, Kid Proposals, Bulk Evening Sign-Off, Advance IOUs, Sibling Cloning),
 * Child Perk Proposals, and Play Store Review Cooldown extracted from [TidyPayRepository].
 */
internal suspend fun TidyPayRepository.rotateChoreTurnNowImpl(choreId: String): Result<String> = runCatching {
    val now = System.currentTimeMillis()
    var nextChildName = ""
    database.withTransaction {
        val chore = dao.getChoreById(choreId)?.toDomain()
            ?: throw IllegalStateException("Chore not found.")
        val children = dao.getAllChildren().map { it.toDomain() }
        val update = ChoreRotationEngine.advanceChoreTurn(chore, children.map { it.id }.toSet())
            ?: throw IllegalStateException("Auto-rotation requires at least 2 children.")
        nextChildName = children.firstOrNull { it.id == update.nextAssignedChildId }?.name ?: "Next child"
        dao.upsertChore(
            chore.copy(
                rotationChildIds = update.nextRotationChildIds,
                rotationCursor = update.nextCursor,
                assignedChildId = update.nextAssignedChildId,
                updatedAtEpochMs = now
            ).toEntity()
        )
    }
    nextChildName
}

internal suspend fun TidyPayRepository.rotateAllRotatingChoresNowImpl(): Result<Int> = runCatching {
    val now = System.currentTimeMillis()
    var rotatedCount = 0
    database.withTransaction {
        val validIds = dao.getAllChildren().map { it.id }.toSet()
        val allChores = dao.getAllChores().map { it.toDomain() }
        allChores.forEach { chore ->
            val canRotate = chore.statusEnum == ChoreStatus.AVAILABLE || chore.statusEnum == ChoreStatus.APPROVED
            if (canRotate && chore.isRotating) {
                val upd = ChoreRotationEngine.advanceChoreTurn(chore, validIds)
                if (upd != null) {
                    dao.upsertChore(
                        chore.copy(
                            rotationChildIds = upd.nextRotationChildIds,
                            rotationCursor = upd.nextCursor,
                            assignedChildId = upd.nextAssignedChildId,
                            updatedAtEpochMs = now
                        ).toEntity()
                    )
                    rotatedCount++
                }
            }
        }
    }
    rotatedCount
}

internal suspend fun TidyPayRepository.autoBalanceChoreRotationsImpl(): Result<Int> = runCatching {
    val now = System.currentTimeMillis()
    var movedCount = 0
    database.withTransaction {
        val children = dao.getAllChildren().map { it.toDomain() }
        val chores = dao.getAllChores().map { it.toDomain() }
        val choreById = chores.associateBy { it.id }
        val updates = ChoreRotationEngine.computeAutoBalanceUpdates(children, chores)
        updates.forEach { upd ->
            choreById[upd.choreId]?.let { chore ->
                dao.upsertChore(
                    chore.copy(
                        rotationChildIds = upd.nextRotationChildIds,
                        rotationCursor = upd.nextCursor,
                        assignedChildId = upd.nextAssignedChildId,
                        updatedAtEpochMs = now
                    ).toEntity()
                )
                movedCount++
            }
        }
    }
    movedCount
}

internal suspend fun TidyPayRepository.adjustChildScreenTimeImpl(
    childId: String,
    deltaMinutes: Long,
    reason: String
): Result<Long> = runCatching {
    require(deltaMinutes != 0L) { "Adjustment must be non-zero." }
    val now = System.currentTimeMillis()
    var nextBalance = 0L
    database.withTransaction {
        val child = dao.getChildById(childId)?.toDomain()
            ?: throw IllegalArgumentException("Child profile not found.")
        val updated = ScreenTimeBankEngine.computeAdjustBank(child, deltaMinutes, now)
        nextBalance = updated.screenTimeBankMinutes
        dao.upsertChild(updated.toEntity())
        val absLabel = ScreenTimeBankEngine.formatMinutesLabel(kotlin.math.abs(deltaMinutes))
        val sign = if (deltaMinutes > 0L) "+" else "-"
        val cleanReason = reason.trim().ifBlank { if (deltaMinutes > 0L) "Parent screen-time bonus" else "Parent screen-time adjustment" }
        dao.upsertTransaction(
            WalletTransaction(
                id = newId("tx"),
                childId = child.id,
                childName = child.name,
                title = "$cleanReason ($sign$absLabel)",
                type = if (deltaMinutes > 0L) TransactionType.SCREEN_TIME_EARNED.name else TransactionType.SCREEN_TIME_USED.name,
                amountPence = 0L,
                pointsDelta = 0L,
                status = TransactionStatus.COMPLETED.name,
                screenTimeMinutes = kotlin.math.abs(deltaMinutes),
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ).toEntity()
        )
    }
    nextBalance
}

internal suspend fun TidyPayRepository.startScreenTimeSessionImpl(
    childId: String,
    minutesToUse: Long,
    label: String
): Result<Unit> = runCatching {
    val now = System.currentTimeMillis()
    database.withTransaction {
        val child = dao.getChildById(childId)?.toDomain()
            ?: throw IllegalArgumentException("Child profile not found.")
        require(!child.isAuditBlockedOn(RolloverCalculator.formatIsoDateKey(now))) {
            "Today's unlock is paused after a failed parent audit. Ask a parent to review in Admin HQ."
        }
        require(!child.isScreenTimeLockedByGrounded(now)) {
            "Screen time is paused while grounded."
        }
        val updated = ScreenTimeBankEngine.computeStartSession(child, minutesToUse, label, now).getOrThrow()
        dao.upsertChild(updated.toEntity())
        dao.upsertTransaction(
            WalletTransaction(
                id = newId("tx"),
                childId = child.id,
                childName = child.name,
                title = "${updated.activeScreenSessionLabel} session (${ScreenTimeBankEngine.formatMinutesLabel(minutesToUse)})",
                type = TransactionType.SCREEN_TIME_USED.name,
                amountPence = 0L,
                pointsDelta = 0L,
                status = TransactionStatus.COMPLETED.name,
                screenTimeMinutes = minutesToUse,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ).toEntity()
        )
    }
}

internal suspend fun TidyPayRepository.pauseScreenTimeSessionImpl(childId: String): Result<Unit> = runCatching {
    val now = System.currentTimeMillis()
    database.withTransaction {
        val child = dao.getChildById(childId)?.toDomain() ?: return@withTransaction
        val updated = ScreenTimeBankEngine.computePauseSession(child, now)
        dao.upsertChild(updated.toEntity())
    }
}

internal suspend fun TidyPayRepository.resumeScreenTimeSessionImpl(childId: String): Result<Unit> = runCatching {
    val now = System.currentTimeMillis()
    database.withTransaction {
        val child = dao.getChildById(childId)?.toDomain() ?: return@withTransaction
        val updated = ScreenTimeBankEngine.computeResumeSession(child, now)
        dao.upsertChild(updated.toEntity())
    }
}

internal suspend fun TidyPayRepository.endScreenTimeSessionImpl(
    childId: String,
    refundUnusedMinutes: Boolean
): Result<Long> = runCatching {
    val now = System.currentTimeMillis()
    var refunded = 0L
    database.withTransaction {
        val child = dao.getChildById(childId)?.toDomain() ?: return@withTransaction
        val (updated, minsBack) = ScreenTimeBankEngine.computeEndSession(child, refundUnusedMinutes, now)
        refunded = minsBack
        dao.upsertChild(updated.toEntity())
    }
    refunded
}

internal suspend fun TidyPayRepository.saveWishItemImpl(
    wishId: String?,
    childId: String,
    title: String,
    targetPence: Long,
    category: WishCategory,
    notes: String,
    priority: Int,
    hasPhoto: Boolean
): Result<String> = runCatching {
    val cleanTitle = title.trim()
    require(cleanTitle.isNotEmpty()) { "Please enter a name for your wish." }
    require(childId.isNotBlank()) { "No child profile selected." }
    val safeTarget = targetPence.coerceIn(
        SavingsPlannerEngine.MIN_TARGET_PENCE,
        SavingsPlannerEngine.MAX_TARGET_PENCE
    )
    val now = System.currentTimeMillis()
    val existing = wishId?.takeIf { it.isNotBlank() }?.let { dao.getWishItemById(it)?.toDomain() }
    val finalId = existing?.id ?: newId("wish")
    val entity = WishListItem(
        id = finalId,
        childId = existing?.childId ?: childId,
        title = cleanTitle.take(60),
        targetPence = safeTarget,
        category = category.name,
        notes = notes.trim().take(160),
        priority = priority.coerceIn(1, 3),
        hasPhoto = hasPhoto,
        purchased = existing?.purchased ?: false,
        createdAtEpochMs = existing?.createdAtEpochMs ?: now,
        updatedAtEpochMs = now
    ).toEntity()
    dao.upsertWishItem(entity)
    finalId
}

internal suspend fun TidyPayRepository.promoteWishToSavingsGoalImpl(childId: String, wishId: String): Result<WishListItem> = runCatching {
    val now = System.currentTimeMillis()
    var promoted: WishListItem? = null
    database.withTransaction {
        val child = dao.getChildById(childId)?.toDomain()
            ?: throw IllegalArgumentException("Child profile not found.")
        val wish = dao.getWishItemById(wishId)?.toDomain()
            ?: throw IllegalArgumentException("Wish item not found.")
        dao.upsertChild(
            child.copy(
                savingsGoalName = wish.title,
                savingsGoalTargetPence = wish.targetPence.coerceAtLeast(SavingsPlannerEngine.MIN_TARGET_PENCE),
                updatedAtEpochMs = now
            ).toEntity()
        )
        if (wish.purchased) {
            dao.upsertWishItem(wish.copy(purchased = false, updatedAtEpochMs = now).toEntity())
        }
        promoted = wish
    }
    promoted ?: throw IllegalStateException("Could not promote wish to Savings Vault.")
}

internal suspend fun TidyPayRepository.toggleWishPurchasedImpl(wishId: String, purchased: Boolean): Result<Unit> = runCatching {
    val existing = dao.getWishItemById(wishId)?.toDomain() ?: return@runCatching
    dao.upsertWishItem(
        existing.copy(
            purchased = purchased,
            updatedAtEpochMs = System.currentTimeMillis()
        ).toEntity()
    )
}

internal suspend fun TidyPayRepository.deleteWishItemImpl(wishId: String): Result<Unit> = runCatching {
    val now = System.currentTimeMillis()
    database.withTransaction {
        dao.deleteWishItemById(wishId)
        recordTombstone(SyncEntityType.WISH_ITEM, wishId, now)
    }
}

internal suspend fun TidyPayRepository.recordIrlCardSpendImpl(
    childId: String,
    itemTitle: String,
    amountPence: Long,
    allowAdvanceForShortfall: Boolean,
    weeklyRepayPence: Long,
    settings: FamilySettings,
    spendCategory: SpendCategory,
    fundingSource: IrlSpendFundingSource = IrlSpendFundingSource.AVAILABLE_ONLY
): Result<TidyPayRepository.IrlCardSpendOutcome> = runCatching {
    val cleanTitle = itemTitle.trim()
    require(cleanTitle.isNotEmpty()) { "Please enter what was bought." }
    require(amountPence > 0L) { "Amount must be greater than zero." }
    val now = System.currentTimeMillis()
    var outcome = TidyPayRepository.IrlCardSpendOutcome(0L, 0L)

    database.withTransaction {
        val child = dao.getChildById(childId)?.toDomain()
            ?: throw IllegalArgumentException("Child profile not found.")
        val available = child.balancePence.coerceAtLeast(0L)
        val vaultAvailable = child.savedGoalPence.coerceAtLeast(0L)
        val spendDeducted: Long
        val vaultDeducted: Long
        when (fundingSource) {
            IrlSpendFundingSource.AVAILABLE_ONLY -> {
                spendDeducted = minOf(available, amountPence)
                vaultDeducted = 0L
            }
            IrlSpendFundingSource.VAULT_FIRST -> {
                vaultDeducted = minOf(vaultAvailable, amountPence)
                spendDeducted = 0L
            }
            IrlSpendFundingSource.AVAILABLE_THEN_VAULT -> {
                spendDeducted = minOf(available, amountPence)
                val remaining = (amountPence - spendDeducted).coerceAtLeast(0L)
                vaultDeducted = minOf(vaultAvailable, remaining)
            }
        }
        val totalCovered = spendDeducted + vaultDeducted
        val shortfallIou = (amountPence - totalCovered).coerceAtLeast(0L)
        if (shortfallIou > 0L && !allowAdvanceForShortfall) {
            val sourceLabel = when (fundingSource) {
                IrlSpendFundingSource.AVAILABLE_ONLY -> "Spend jar"
                IrlSpendFundingSource.VAULT_FIRST -> "Savings Vault"
                IrlSpendFundingSource.AVAILABLE_THEN_VAULT -> "Available & Savings Vault"
            }
            throw IllegalArgumentException(
                "Only ${formatCurrencyPence(totalCovered, settings.currencySymbol)} in ${child.name}'s $sourceLabel. Enable IOU cover for the rest."
            )
        }
        val pointsDeduct = TidyPayEconomics.penceToPoints(spendDeducted, settings.pointsPerPound)
        val nextOwed = child.advanceOwedPence + shortfallIou
        val nextWeeklyRepay = when {
            shortfallIou <= 0L -> child.advanceWeeklyRepayPence
            weeklyRepayPence > 0L -> weeklyRepayPence
            child.advanceWeeklyRepayPence > 0L -> child.advanceWeeklyRepayPence
            else -> maxOf(100L, (nextOwed + 3L) / 4L)
        }

        dao.upsertChild(
            child.copy(
                balancePence = (child.balancePence - spendDeducted).coerceAtLeast(0L),
                savedGoalPence = (child.savedGoalPence - vaultDeducted).coerceAtLeast(0L),
                pointsBalance = (child.pointsBalance - pointsDeduct).coerceAtLeast(0L),
                advanceOwedPence = nextOwed,
                advanceWeeklyRepayPence = nextWeeklyRepay,
                updatedAtEpochMs = now
            ).toEntity()
        )
        if (totalCovered > 0L) {
            val txTitle = when {
                vaultDeducted > 0L && spendDeducted > 0L ->
                    "Bought with Parent's Card (Available + Vault): $cleanTitle"
                vaultDeducted > 0L ->
                    "Bought with Parent's Card (Vault): $cleanTitle"
                else ->
                    "Bought with Parent's Card: $cleanTitle"
            }
            dao.upsertTransaction(
                WalletTransaction(
                    id = newId("tx"),
                    childId = child.id,
                    childName = child.name,
                    title = txTitle,
                    type = TransactionType.IRL_CARD_SPEND.name,
                    amountPence = -totalCovered,
                    pointsDelta = -pointsDeduct,
                    status = TransactionStatus.FULFILLED.name,
                    spendCategory = spendCategory.name,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                ).toEntity()
            )
        }
        if (shortfallIou > 0L) {
            dao.upsertTransaction(
                WalletTransaction(
                    id = newId("tx"),
                    childId = child.id,
                    childName = child.name,
                    title = "Card Shortfall IOU: $cleanTitle",
                    type = TransactionType.ADVANCE_ISSUED.name,
                    amountPence = -shortfallIou,
                    pointsDelta = 0L,
                    status = TransactionStatus.COMPLETED.name,
                    createdAtEpochMs = now + 1L,
                    updatedAtEpochMs = now + 1L
                ).toEntity()
            )
        }
        outcome = TidyPayRepository.IrlCardSpendOutcome(spendDeductedPence = totalCovered, advanceShortfallPence = shortfallIou)
    }
    outcome
}

internal suspend fun TidyPayRepository.recordGiftMoneyImpl(
    childId: String,
    giverOrOccasion: String,
    amountPence: Long,
    applyBucketSplit: Boolean,
    settings: FamilySettings
): Result<Unit> = runCatching {
    val cleanSource = giverOrOccasion.trim().ifBlank { "Gift / Cash" }
    require(amountPence > 0L) { "Gift amount must be greater than zero." }
    val now = System.currentTimeMillis()

    database.withTransaction {
        val child = dao.getChildById(childId)?.toDomain()
            ?: throw IllegalArgumentException("Child profile not found.")
        val split = if (applyBucketSplit) {
            BucketSplitCalculator.splitEarnings(
                amountPence = amountPence,
                spendPct = settings.spendSplitPct,
                savePct = settings.saveSplitPct,
                givePct = settings.giveSplitPct
            )
        } else {
            BucketSplitResult(spendPence = amountPence, savePence = 0L, givePence = 0L)
        }
        val ptsDelta = TidyPayEconomics.penceToPoints(amountPence, settings.pointsPerPound)
        val allTxs = dao.getAllTransactions().map { it.toDomain() }
        val candidate = child.copy(
            balancePence = child.balancePence + split.spendPence,
            savedGoalPence = child.savedGoalPence + split.savePence,
            giveBalancePence = child.giveBalancePence + split.givePence,
            pointsBalance = child.pointsBalance + ptsDelta,
            updatedAtEpochMs = now
        )
        val updatedBadges = BadgeEvaluator.evaluateEarnedBadgeIds(child = candidate, transactions = allTxs)
        dao.upsertChild(candidate.copy(earnedBadgeIds = updatedBadges).toEntity())
        dao.upsertTransaction(
            WalletTransaction(
                id = newId("tx"),
                childId = child.id,
                childName = child.name,
                title = cleanSource,
                type = TransactionType.GIFT_MONEY.name,
                amountPence = amountPence,
                pointsDelta = ptsDelta,
                status = TransactionStatus.COMPLETED.name,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ).toEntity()
        )
    }
}

internal suspend fun TidyPayRepository.submitKidChoreProposalImpl(
    childId: String,
    title: String,
    suggestedPence: Long,
    description: String,
    screenTimeMinutes: Long,
    pointsPerPound: Long
): Result<String> = runCatching {
    val cleanTitle = title.trim()
    require(cleanTitle.isNotEmpty()) { "Please enter a chore idea." }
    require(childId.isNotBlank()) { "No child profile selected." }
    val safePence = suggestedPence.coerceIn(0L, 10_000L)
    val safeMins = screenTimeMinutes.coerceIn(0L, ScreenTimeBankEngine.MAX_BANK_MINUTES)
    require(safePence > 0L || safeMins > 0L) { "Suggest an amount or screen-time bonus." }
    val pendingChoreProposals = dao.getAllChores().count {
        it.status == ChoreStatus.PROPOSED.name && it.proposedByChildId == childId
    }
    require(pendingChoreProposals < 5) {
        "You already have 5 job ideas waiting for review. Wait for a parent to review one first!"
    }
    val now = System.currentTimeMillis()
    val id = newId("chore")
    dao.upsertChore(
        ChoreJob(
            id = id,
            title = cleanTitle.take(64),
            description = description.trim().take(180),
            category = ChoreCategory.HOUSEHOLD.name,
            rewardPence = safePence,
            rewardPoints = TidyPayEconomics.penceToPoints(safePence, pointsPerPound),
            rewardType = ChoreRewardType.MONEY.name,
            durationMins = 15L,
            capLabel = "Kid Suggestion",
            scheduleType = ChoreScheduleType.ONE_TIME.name,
            assignedChildId = childId,
            status = ChoreStatus.PROPOSED.name,
            screenTimeMinutes = safeMins,
            isKidProposal = true,
            proposedByChildId = childId,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        ).toEntity()
    )
    id
}

internal suspend fun TidyPayRepository.reviewKidChoreProposalImpl(
    choreId: String,
    accept: Boolean,
    finalPence: Long,
    finalScreenTimeMinutes: Long,
    assignOpenToAll: Boolean,
    declineNote: String,
    pointsPerPound: Long
): Result<Unit> = runCatching {
    val now = System.currentTimeMillis()
    database.withTransaction {
        val existing = dao.getChoreById(choreId)?.toDomain()
            ?: throw IllegalStateException("Proposal not found.")
        if (accept) {
            val safePence = finalPence.coerceAtLeast(0L)
            val safeMins = finalScreenTimeMinutes.coerceIn(0L, ScreenTimeBankEngine.MAX_BANK_MINUTES)
            val targetChildId = if (assignOpenToAll) "" else existing.proposedByChildId.ifBlank { existing.assignedChildId }
            dao.upsertChore(
                existing.copy(
                    status = ChoreStatus.AVAILABLE.name,
                    rewardPence = safePence,
                    rewardPoints = TidyPayEconomics.penceToPoints(safePence, pointsPerPound),
                    screenTimeMinutes = safeMins,
                    assignedChildId = targetChildId,
                    claimedByChildId = "",
                    isKidProposal = false,
                    capLabel = if (existing.capLabel == "Kid Suggestion") "Approved Idea" else existing.capLabel,
                    updatedAtEpochMs = now
                ).toEntity()
            )
        } else {
            val proposerId = existing.proposedByChildId.ifBlank { existing.assignedChildId }
            dao.deleteChoreById(existing.id)
            recordTombstone(SyncEntityType.CHORE, existing.id, now)
            if (proposerId.isNotBlank()) {
                val note = declineNote.trim().ifBlank { "Maybe next time — try another idea!" }
                dao.upsertNotice(
                    BehaviorNotice(
                        id = newId("notice"),
                        childId = proposerId,
                        label = "Job idea \"${existing.title}\" declined: $note",
                        amountPence = 0L,
                        dismissed = false,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    ).toEntity()
                )
            }
        }
    }
}

internal suspend fun TidyPayRepository.bulkEveningSignOffImpl(
    childIds: Set<String>,
    periodFilter: StandardPeriod?,
    approvePendingChores: Boolean,
    todayDayCode: String,
    settings: FamilySettings
): Result<TidyPayRepository.BulkSignOffSummary> = runCatching {
    if (childIds.isEmpty()) return@runCatching TidyPayRepository.BulkSignOffSummary(0, 0, 0, 0L)
    val now = System.currentTimeMillis()
    val todayIso = RolloverCalculator.formatIsoDateKey(now)
    var childrenUpdated = 0
    var standardsSignedOff = 0
    var choresApproved = 0
    var totalAwardedPence = 0L

    database.withTransaction {
        val allStandards = dao.getAllStandards().map { it.toDomain() }
        val allChores = dao.getAllChores().map { it.toDomain() }
        val allTxs = dao.getAllTransactions().map { it.toDomain() }
        val allChildren = dao.getAllChildren().map { it.toDomain() }
        val validChildIds = allChildren.map { it.id }.toSet()

        allChildren.filter { it.id in childIds }.forEach { initialChild ->
            var currentChild = dao.getChildById(initialChild.id)?.toDomain() ?: initialChild
            var childTouched = false

            val childStandards = allStandards.filter { it.childId == currentChild.id }
            val targetStandards = childStandards.filter { std ->
                periodFilter == null || std.periodEnum == periodFilter
            }
            val incompleteTargets = targetStandards.filter { !it.completedToday || !it.verifiedByParent }
            incompleteTargets.forEach { std ->
                dao.upsertStandard(
                    std.copy(
                        inProgressToday = false,
                        completedToday = true,
                        verifiedByParent = true,
                        flaggedNote = "",
                        progressDateKey = todayIso,
                        updatedAtEpochMs = nextMonotonicUpdatedAt(std.updatedAtEpochMs, now, "bulkEveningSignOff:${std.id}")
                    ).toEntity()
                )
                standardsSignedOff++
                childTouched = true
            }

            val allChildDoneAfter = childStandards.isNotEmpty() && childStandards.all { std ->
                std in incompleteTargets || std.completedToday
            }
            val alreadyCreditedToday = currentChild.weekCompletedDays.contains(todayDayCode) ||
                currentChild.completedDateKeys.contains(todayIso)

            if (allChildDoneAfter && !alreadyCreditedToday) {
                val rawReward = childStandards.sumOf { it.rewardPence }.coerceAtLeast(0L)
                val capRes = TidyPayEconomics.applyWeeklyCap(
                    rawAwardPence = rawReward,
                    currentWeeklyEarnedPence = currentChild.weeklyEarnedPence,
                    weeklyBudgetPence = settings.weeklyBudgetPence
                )
                val pts = TidyPayEconomics.penceToPoints(capRes.awardedPence, settings.pointsPerPound)
                val nextWeekDays = if (currentChild.weekCompletedDays.contains(todayDayCode)) {
                    currentChild.weekCompletedDays
                } else {
                    currentChild.weekCompletedDays + todayDayCode
                }
                val nextDateKeys = RolloverCalculator.appendCompletedDateKey(currentChild.completedDateKeys, todayIso)
                val nextStreak = TidyPayEconomics.effectiveStreakDays(
                    child = currentChild.copy(
                        currentStreakDays = currentChild.currentStreakDays + 1L,
                        weekCompletedDays = nextWeekDays,
                        completedDateKeys = nextDateKeys
                    ),
                    todayDateKey = todayIso,
                    todayDayCode = todayDayCode
                )
                val split = BucketSplitCalculator.splitEarnings(
                    amountPence = capRes.awardedPence,
                    spendPct = settings.spendSplitPct,
                    savePct = settings.saveSplitPct,
                    givePct = settings.giveSplitPct
                )
                currentChild = currentChild.copy(
                    balancePence = currentChild.balancePence + split.spendPence,
                    savedGoalPence = currentChild.savedGoalPence + split.savePence,
                    giveBalancePence = currentChild.giveBalancePence + split.givePence,
                    pointsBalance = currentChild.pointsBalance + pts,
                    weeklyEarnedPence = capRes.newWeeklyEarnedPence,
                    personalBestPence = maxOf(currentChild.personalBestPence, capRes.newWeeklyEarnedPence),
                    currentStreakDays = nextStreak,
                    weekCompletedDays = nextWeekDays,
                    completedDateKeys = nextDateKeys,
                    updatedAtEpochMs = now
                )
                if (capRes.awardedPence > 0L) {
                    totalAwardedPence += capRes.awardedPence
                    dao.upsertTransaction(
                        WalletTransaction(
                            id = dailyStandardsEarnTxId(currentChild.id, todayIso),
                            childId = currentChild.id,
                            childName = currentChild.name,
                            title = "Evening Sign-Off Standards",
                            type = TransactionType.EARN_STANDARD.name,
                            amountPence = capRes.awardedPence,
                            pointsDelta = pts,
                            status = TransactionStatus.COMPLETED.name,
                            createdAtEpochMs = now,
                            updatedAtEpochMs = now
                        ).toEntity()
                    )
                }
                childTouched = true
            }

            if (approvePendingChores) {
                val awaiting = allChores.filter {
                    it.claimedByChildId == currentChild.id && it.statusEnum == ChoreStatus.AWAITING_APPROVAL
                }
                awaiting.forEach { chore ->
                    val periodKey = choreApprovalPeriodKey(chore, now)
                    val deterministicTxId = LedgerTransactionIds.choreApproval(chore.id, periodKey)
                    val alreadyPaid = dao.getTransactionById(deterministicTxId) != null

                    val baseMoney = if (chore.rewardTypeEnum == ChoreRewardType.POINTS) 0L else chore.rewardPence
                    val capRes = if (alreadyPaid) {
                        CapApplicationResult(0L, 0L, currentChild.weeklyEarnedPence, false)
                    } else {
                        TidyPayEconomics.applyWeeklyCap(
                            rawAwardPence = baseMoney,
                            currentWeeklyEarnedPence = currentChild.weeklyEarnedPence,
                            weeklyBudgetPence = settings.weeklyBudgetPence
                        )
                    }
                    val ptsDelta = if (alreadyPaid) {
                        0L
                    } else {
                        when (chore.rewardTypeEnum) {
                            ChoreRewardType.MONEY -> TidyPayEconomics.penceToPoints(capRes.awardedPence, settings.pointsPerPound)
                            ChoreRewardType.POINTS -> chore.rewardPoints.coerceAtLeast(0L)
                            ChoreRewardType.BOTH -> chore.rewardPoints.coerceAtLeast(
                                TidyPayEconomics.penceToPoints(capRes.awardedPence, settings.pointsPerPound)
                            )
                        }
                    }
                    val bonusMins = chore.screenTimeMinutes.coerceIn(0L, ScreenTimeBankEngine.MAX_BANK_MINUTES)
                    if (!alreadyPaid) {
                        val split = BucketSplitCalculator.splitEarnings(
                            amountPence = capRes.awardedPence,
                            spendPct = settings.spendSplitPct,
                            savePct = settings.saveSplitPct,
                            givePct = settings.giveSplitPct
                        )
                        currentChild = currentChild.copy(
                            balancePence = currentChild.balancePence + split.spendPence,
                            savedGoalPence = currentChild.savedGoalPence + split.savePence,
                            giveBalancePence = currentChild.giveBalancePence + split.givePence,
                            pointsBalance = currentChild.pointsBalance + ptsDelta,
                            weeklyEarnedPence = capRes.newWeeklyEarnedPence,
                            personalBestPence = maxOf(currentChild.personalBestPence, capRes.newWeeklyEarnedPence),
                            screenTimeBankMinutes = (currentChild.screenTimeBankMinutes + bonusMins)
                                .coerceAtMost(ScreenTimeBankEngine.MAX_BANK_MINUTES),
                            updatedAtEpochMs = now
                        )
                        totalAwardedPence += capRes.awardedPence
                        choresApproved++
                        childTouched = true
                    }

                    val shouldReopen = chore.scheduleTypeEnum != ChoreScheduleType.ONE_TIME
                    val cooldownMs = if (chore.cooldownHours > 0L) now + chore.cooldownHours * 3_600_000L else 0L
                    val rot = if (!alreadyPaid && shouldReopen && chore.isRotating) {
                        ChoreRotationEngine.advanceChoreTurn(chore, validChildIds)
                    } else null
                    dao.upsertChore(
                        chore.copy(
                            status = if (shouldReopen) ChoreStatus.AVAILABLE.name else ChoreStatus.APPROVED.name,
                            claimedByChildId = if (shouldReopen) "" else chore.claimedByChildId,
                            cooldownUntilEpochMs = if (shouldReopen) cooldownMs else 0L,
                            lastApprovedBy = currentChild.name,
                            rejectedReason = "",
                            hasBeforePhoto = if (shouldReopen) false else chore.hasBeforePhoto,
                            hasAfterPhoto = if (shouldReopen) false else chore.hasAfterPhoto,
                            timerStartedEpochMs = 0L,
                            timerRemainingSeconds = 0L,
                            rotationChildIds = rot?.nextRotationChildIds ?: chore.rotationChildIds,
                            rotationCursor = rot?.nextCursor ?: chore.rotationCursor,
                            assignedChildId = rot?.nextAssignedChildId ?: chore.assignedChildId,
                            updatedAtEpochMs = now
                        ).toEntity()
                    )
                    if (!alreadyPaid && (capRes.awardedPence > 0L || ptsDelta > 0L || bonusMins > 0L)) {
                        dao.upsertTransaction(
                            WalletTransaction(
                                id = deterministicTxId,
                                childId = currentChild.id,
                                childName = currentChild.name,
                                title = chore.title,
                                type = TransactionType.EARN_CHORE.name,
                                amountPence = capRes.awardedPence,
                                pointsDelta = ptsDelta,
                                status = TransactionStatus.COMPLETED.name,
                                screenTimeMinutes = bonusMins,
                                createdAtEpochMs = now + 2L,
                                updatedAtEpochMs = now + 2L
                            ).toEntity()
                        )
                    }
                }
            }

            if (childTouched) {
                val badges = BadgeEvaluator.evaluateEarnedBadgeIds(child = currentChild, transactions = allTxs)
                dao.upsertChild(currentChild.copy(earnedBadgeIds = badges).toEntity())
                childrenUpdated++
            }
        }
    }
    TidyPayRepository.BulkSignOffSummary(
        childrenUpdated = childrenUpdated,
        standardsSignedOff = standardsSignedOff,
        choresApproved = choresApproved,
        totalAwardedPence = totalAwardedPence
    )
}

internal suspend fun TidyPayRepository.issueAdvanceIouImpl(
    childId: String,
    title: String,
    amountPence: Long,
    weeklyRepayPence: Long,
    creditToWallet: Boolean,
    pointsPerPound: Long
): Result<Unit> = runCatching {
    val cleanTitle = title.trim().ifBlank { "Pocket Money Advance" }
    require(amountPence > 0L) { "Advance amount must be greater than zero." }
    val now = System.currentTimeMillis()
    database.withTransaction {
        val child = dao.getChildById(childId)?.toDomain()
            ?: throw IllegalArgumentException("Child profile not found.")
        val nextOwed = child.advanceOwedPence + amountPence
        val nextWeeklyRepay = if (weeklyRepayPence > 0L) {
            weeklyRepayPence
        } else {
            child.advanceWeeklyRepayPence.takeIf { it > 0L } ?: maxOf(100L, (nextOwed + 3L) / 4L)
        }
        val ptsDelta = if (creditToWallet) TidyPayEconomics.penceToPoints(amountPence, pointsPerPound) else 0L
        dao.upsertChild(
            child.copy(
                balancePence = if (creditToWallet) child.balancePence + amountPence else child.balancePence,
                pointsBalance = child.pointsBalance + ptsDelta,
                advanceOwedPence = nextOwed,
                advanceWeeklyRepayPence = nextWeeklyRepay,
                updatedAtEpochMs = now
            ).toEntity()
        )
        dao.upsertTransaction(
            WalletTransaction(
                id = newId("tx"),
                childId = child.id,
                childName = child.name,
                title = if (creditToWallet) "Advance (Wallet Credit): $cleanTitle" else "Advance / IOU: $cleanTitle",
                type = TransactionType.ADVANCE_ISSUED.name,
                amountPence = if (creditToWallet) amountPence else -amountPence,
                pointsDelta = ptsDelta,
                status = TransactionStatus.COMPLETED.name,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ).toEntity()
        )
    }
}

internal suspend fun TidyPayRepository.forgiveOrReduceAdvanceIouImpl(
    childId: String,
    reduceByPence: Long
): Result<Long> = runCatching {
    require(reduceByPence > 0L) { "Amount must be greater than zero." }
    val now = System.currentTimeMillis()
    var cleared = 0L
    database.withTransaction {
        val child = dao.getChildById(childId)?.toDomain()
            ?: throw IllegalArgumentException("Child profile not found.")
        cleared = minOf(child.advanceOwedPence.coerceAtLeast(0L), reduceByPence)
        val nextOwed = (child.advanceOwedPence - cleared).coerceAtLeast(0L)
        dao.upsertChild(
            child.copy(
                advanceOwedPence = nextOwed,
                advanceWeeklyRepayPence = if (nextOwed == 0L) 0L else child.advanceWeeklyRepayPence,
                updatedAtEpochMs = now
            ).toEntity()
        )
        if (cleared > 0L) {
            dao.upsertTransaction(
                WalletTransaction(
                    id = newId("tx"),
                    childId = child.id,
                    childName = child.name,
                    title = if (nextOwed == 0L) "IOU Cleared by Parent" else "IOU Reduced by Parent",
                    type = TransactionType.ADVANCE_REPAYMENT.name,
                    amountPence = cleared,
                    pointsDelta = 0L,
                    status = TransactionStatus.COMPLETED.name,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                ).toEntity()
            )
        }
    }
    cleared
}

internal suspend fun TidyPayRepository.setChildAllowancePauseImpl(
    childId: String,
    paused: Boolean,
    reason: String
): Result<Unit> = runCatching {
    val now = System.currentTimeMillis()
    val child = dao.getChildById(childId)?.toDomain()
        ?: throw IllegalArgumentException("Child profile not found.")
    dao.upsertChild(
        child.copy(
            allowancePaused = paused,
            allowancePauseReason = if (paused) reason.trim().take(80) else "",
            updatedAtEpochMs = now
        ).toEntity()
    )
}

internal suspend fun TidyPayRepository.copyStandardToSiblingsImpl(
    title: String,
    description: String,
    period: StandardPeriod,
    steps: List<String>,
    schoolOnly: Boolean,
    sharedTeam: Boolean,
    rewardPence: Long,
    sortOrder: Long,
    targetChildIds: List<String>,
    activeDaysMask: Int
): Result<Int> = runCatching {
    val cleanTargets = targetChildIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (cleanTargets.isEmpty()) return@runCatching 0
    val now = System.currentTimeMillis()
    var inserted = 0
    database.withTransaction {
        val existing = dao.getAllStandards().map { it.toDomain() }
        cleanTargets.forEachIndexed { idx, childId ->
            val alreadyHasSameTitle = existing.any {
                it.childId == childId && it.title.equals(title.trim(), ignoreCase = true)
            }
            if (!alreadyHasSameTitle) {
                dao.upsertStandard(
                    DailyStandard(
                        id = newId("std"),
                        childId = childId,
                        title = title.trim(),
                        description = description.trim(),
                        period = period.name,
                        steps = steps.filter { it.isNotBlank() },
                        schoolOnly = schoolOnly,
                        sharedTeam = sharedTeam,
                        rewardPence = rewardPence.coerceAtLeast(0L),
                        sortOrder = sortOrder,
                        activeDaysMask = WeekdayScheduleMask.normalize(activeDaysMask),
                        createdAtEpochMs = now + idx,
                        updatedAtEpochMs = now + idx
                    ).toEntity()
                )
                inserted++
            }
        }
    }
    inserted
}

internal suspend fun TidyPayRepository.copyAllStandardsBetweenChildrenImpl(
    sourceChildId: String,
    targetChildId: String
): Result<Int> = runCatching {
    require(sourceChildId != targetChildId) { "Choose a different sibling to copy to." }
    val now = System.currentTimeMillis()
    var copied = 0
    database.withTransaction {
        val all = dao.getAllStandards().map { it.toDomain() }
        val sourceList = all.filter { it.childId == sourceChildId }
        val targetTitles = all.filter { it.childId == targetChildId }
            .map { it.title.trim().lowercase() }
            .toMutableSet()
        sourceList.forEachIndexed { idx, std ->
            val key = std.title.trim().lowercase()
            if (targetTitles.add(key)) {
                dao.upsertStandard(
                    std.copy(
                        id = newId("std"),
                        childId = targetChildId,
                        inProgressToday = false,
                        completedToday = false,
                        verifiedByParent = false,
                        flaggedNote = "",
                        progressDateKey = "",
                        createdAtEpochMs = now + idx,
                        updatedAtEpochMs = now + idx
                    ).toEntity()
                )
                copied++
            }
        }
    }
    copied
}

internal suspend fun TidyPayRepository.duplicateChoreToSiblingsImpl(
    choreId: String,
    targetChildIds: List<String>
): Result<Int> = runCatching {
    val cleanTargets = targetChildIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (cleanTargets.isEmpty()) return@runCatching 0
    val now = System.currentTimeMillis()
    var created = 0
    database.withTransaction {
        val source = dao.getChoreById(choreId)?.toDomain()
            ?: throw IllegalStateException("Chore not found.")
        cleanTargets.forEachIndexed { idx, childId ->
            dao.upsertChore(
                source.copy(
                    id = newId("chore"),
                    assignedChildId = childId,
                    claimedByChildId = "",
                    status = ChoreStatus.AVAILABLE.name,
                    cooldownUntilEpochMs = 0L,
                    lastApprovedBy = "",
                    rejectedReason = "",
                    hasBeforePhoto = false,
                    hasAfterPhoto = false,
                    qualityBonusAwarded = false,
                    timerStartedEpochMs = 0L,
                    timerRemainingSeconds = 0L,
                    rotationChildIds = emptyList(),
                    rotationCursor = 0,
                    isKidProposal = false,
                    proposedByChildId = "",
                    createdAtEpochMs = now + idx,
                    updatedAtEpochMs = now + idx
                ).toEntity()
            )
            created++
        }
    }
    created
}

internal suspend fun TidyPayRepository.restoreStandardStatesImpl(
    snapshots: List<Pair<String, StandardTaskState>>
): Result<Unit> = runCatching {
    if (snapshots.isEmpty()) return@runCatching
    val now = System.currentTimeMillis()
    val todayIso = RolloverCalculator.formatIsoDateKey(now)
    database.withTransaction {
        snapshots.forEach { (stdId, state) ->
            val existing = dao.getStandardById(stdId)?.toDomain() ?: return@forEach
            dao.upsertStandard(
                existing.copy(
                    inProgressToday = state == StandardTaskState.IN_PROGRESS,
                    completedToday = state == StandardTaskState.COMPLETED,
                    verifiedByParent = if (state != StandardTaskState.COMPLETED) false else existing.verifiedByParent,
                    progressDateKey = todayIso,
                    updatedAtEpochMs = nextMonotonicUpdatedAt(existing.updatedAtEpochMs, now, "restoreStandardState:${existing.id}")
                ).toEntity()
            )
        }
    }
}

internal suspend fun TidyPayRepository.submitKidPerkProposalImpl(
    child: ChildProfile,
    title: String,
    category: RewardCategory,
    suggestedCostPence: Long,
    note: String
): Result<PerkProposal> = runCatching {
    val cleanTitle = title.trim()
    require(cleanTitle.isNotEmpty()) { "Give your ${com.example.TidyTerms.TERM_REWARD_LOWER} idea a name." }
    val pendingPerkProposals = dao.getAllPerkProposals().count {
        it.childId == child.id && it.status == PerkProposalStatus.PENDING.name
    }
    require(pendingPerkProposals < 5) {
        "You already have 5 ${com.example.TidyTerms.TERM_REWARD_LOWER} ideas waiting for review. Wait for a parent to review one first!"
    }
    val now = System.currentTimeMillis()
    val proposal = PerkProposal(
        id = newId("perk"),
        childId = child.id,
        childName = child.name,
        title = cleanTitle.take(64),
        category = category.name,
        suggestedCostPence = suggestedCostPence.coerceIn(0L, 100_000L),
        note = note.trim().take(160),
        status = PerkProposalStatus.PENDING.name,
        createdAtEpochMs = now,
        updatedAtEpochMs = now
    )
    dao.upsertPerkProposal(proposal.toEntity())
    proposal
}

internal suspend fun TidyPayRepository.approvePerkProposalImpl(
    proposalId: String,
    finalTitle: String,
    finalCostPence: Long,
    finalCategory: RewardCategory,
    pointsPerPound: Long
): Result<RewardItem> = runCatching {
    val cleanTitle = finalTitle.trim()
    require(cleanTitle.isNotEmpty()) { "Reward title cannot be empty." }
    val safeCost = finalCostPence.coerceAtLeast(10L)
    val now = System.currentTimeMillis()
    var createdReward = RewardItem()
    database.withTransaction {
        val proposal = dao.getPerkProposalById(proposalId)?.toDomain()
            ?: throw IllegalStateException("${com.example.TidyTerms.TERM_REWARD} suggestion not found.")
        val reward = RewardItem(
            id = newId("rew"),
            title = cleanTitle,
            description = proposal.note.ifBlank { "Suggested by ${proposal.childName}" },
            category = finalCategory.name,
            costPence = safeCost,
            costPoints = TidyPayEconomics.penceToPoints(safeCost, pointsPerPound),
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        dao.upsertReward(reward.toEntity())
        dao.upsertPerkProposal(
            proposal.copy(
                status = PerkProposalStatus.APPROVED.name,
                updatedAtEpochMs = now
            ).toEntity()
        )
        createdReward = reward
    }
    createdReward
}

internal suspend fun TidyPayRepository.dismissPerkProposalImpl(proposalId: String): Result<Unit> = runCatching {
    val proposal = dao.getPerkProposalById(proposalId)?.toDomain() ?: return@runCatching
    dao.upsertPerkProposal(
        proposal.copy(
            status = PerkProposalStatus.DISMISSED.name,
            updatedAtEpochMs = System.currentTimeMillis()
        ).toEntity()
    )
}

internal suspend fun TidyPayRepository.recordReviewPromptShownImpl(nowMs: Long): Result<Unit> = runCatching {
    val current = dao.getSettings()?.toDomain() ?: return@runCatching
    dao.upsertSettings(
        current.copy(
            lastReviewPromptEpochMs = nowMs,
            updatedAtEpochMs = nowMs
        ).toEntity()
    )
}
