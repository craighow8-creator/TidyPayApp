package com.example.data

import androidx.room.withTransaction
import com.example.data.cloud.LedgerTransactionIds

/**
 * Shared Family Goal, Automatic Weekly Allowance Packs, and Opt-In Scheduled Auto-Payday
 * (with atomic 1-tap Undo) extracted from [TidyPayRepository].
 */
internal suspend fun TidyPayRepository.saveSharedFamilyGoalImpl(
    title: String,
    targetPence: Long,
    active: Boolean
): Result<Unit> = runCatching {
    val cleanTitle = title.trim()
    if (active) {
        require(cleanTitle.isNotEmpty()) { "Please enter a name for the Shared Family Goal." }
        require(targetPence >= 100L) { "Goal target must be at least 1.00." }
    }
    val now = System.currentTimeMillis()
    val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
    val shouldStampReset = current.sharedGoalResetEpochMs <= 0L ||
        (current.sharedGoalSavedPence == 0L && !current.sharedGoalTitle.equals(cleanTitle, ignoreCase = true))
    dao.upsertSettings(
        current.copy(
            sharedGoalTitle = cleanTitle,
            sharedGoalTargetPence = targetPence.coerceAtLeast(0L),
            sharedGoalActive = active,
            sharedGoalResetEpochMs = if (shouldStampReset) now else current.sharedGoalResetEpochMs,
            updatedAtEpochMs = now
        ).toEntity()
    )
}

internal suspend fun TidyPayRepository.contributeToSharedFamilyGoalImpl(
    child: ChildProfile,
    amountPence: Long,
    settings: FamilySettings
): Result<Long> = runCatching {
    require(amountPence > 0L) { "Contribution must be greater than zero." }
    val now = System.currentTimeMillis()
    var nextGoalSaved = 0L
    database.withTransaction {
        val freshSettings = dao.getSettings()?.toDomain() ?: settings
        require(FamilyGoalAndAllowanceEngine.isSharedGoalVisible(freshSettings)) {
            "No active Shared Family Goal is currently set."
        }
        val freshChild = dao.getChildById(child.id)?.toDomain() ?: child
        require(freshChild.balancePence >= amountPence) {
            "Not enough ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE_LOWER} for this contribution."
        }
        val ptsDelta = TidyPayEconomics.penceToPoints(amountPence, freshSettings.pointsPerPound)
        require(freshChild.pointsBalance >= ptsDelta) {
            "Not enough points for this contribution yet."
        }
        val allTxs = dao.getAllTransactions().map { it.toDomain() }
        val updatedChild = freshChild.copy(
            balancePence = (freshChild.balancePence - amountPence).coerceAtLeast(0L),
            pointsBalance = (freshChild.pointsBalance - ptsDelta).coerceAtLeast(0L),
            updatedAtEpochMs = now
        )
        val updatedBadges = BadgeEvaluator.evaluateEarnedBadgeIds(
            child = updatedChild,
            transactions = allTxs
        )
        dao.upsertChild(updatedChild.copy(earnedBadgeIds = updatedBadges).toEntity())

        nextGoalSaved = freshSettings.sharedGoalSavedPence + amountPence
        dao.upsertSettings(
            freshSettings.copy(
                sharedGoalSavedPence = nextGoalSaved,
                sharedGoalResetEpochMs = if (freshSettings.sharedGoalResetEpochMs <= 0L) now else freshSettings.sharedGoalResetEpochMs,
                updatedAtEpochMs = now
            ).toEntity()
        )
        dao.upsertTransaction(
            WalletTransaction(
                id = newId("tx"),
                childId = freshChild.id,
                childName = freshChild.name,
                title = "Family Goal: ${freshSettings.sharedGoalTitle}",
                type = TransactionType.FAMILY_GOAL_CONTRIBUTION.name,
                amountPence = -amountPence,
                pointsDelta = -ptsDelta,
                status = TransactionStatus.COMPLETED.name,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ).toEntity()
        )
    }
    nextGoalSaved
}

internal suspend fun TidyPayRepository.parentBoostSharedFamilyGoalImpl(amountPence: Long): Result<Long> = runCatching {
    require(amountPence > 0L) { "Boost amount must be greater than zero." }
    val now = System.currentTimeMillis()
    var nextSaved = 0L
    database.withTransaction {
        val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
        require(FamilyGoalAndAllowanceEngine.isSharedGoalVisible(current)) {
            "Activate a Shared Family Goal before adding a parent boost."
        }
        nextSaved = current.sharedGoalSavedPence + amountPence
        dao.upsertSettings(
            current.copy(
                sharedGoalSavedPence = nextSaved,
                updatedAtEpochMs = now
            ).toEntity()
        )
    }
    nextSaved
}

internal suspend fun TidyPayRepository.celebrateAndResetSharedFamilyGoalImpl(keepActive: Boolean): Result<Unit> = runCatching {
    val now = System.currentTimeMillis()
    val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
    dao.upsertSettings(
        current.copy(
            sharedGoalSavedPence = 0L,
            sharedGoalActive = keepActive,
            sharedGoalResetEpochMs = now,
            updatedAtEpochMs = now
        ).toEntity()
    )
}

internal suspend fun TidyPayRepository.saveAllowancePackSettingsImpl(
    enabled: Boolean,
    weeklyAllowancePence: Long,
    requiresStandards: Boolean,
    streakBonusPence: Long,
    currentWeekKey: String
): Result<Unit> = runCatching {
    if (enabled) {
        require(weeklyAllowancePence >= 50L) { "Weekly allowance must be at least 0.50 when enabled." }
    }
    val now = System.currentTimeMillis()
    val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
    dao.upsertSettings(
        current.copy(
            allowanceEnabled = enabled,
            weeklyAllowancePence = weeklyAllowancePence.coerceAtLeast(0L),
            allowanceRequiresStandards = requiresStandards,
            streakBonusPence = streakBonusPence.coerceAtLeast(0L),
            lastAllowanceWeekKey = current.lastAllowanceWeekKey.ifBlank { currentWeekKey },
            updatedAtEpochMs = now
        ).toEntity()
    )
}

internal suspend fun TidyPayRepository.distributeWeeklyAllowanceNowImpl(
    currentWeekKey: String,
    forceCurrentWeek: Boolean
): Result<AllowanceDistributionSummary> = runCatching {
    val now = System.currentTimeMillis()
    var summary = AllowanceDistributionSummary(0, 0, 0L)
    database.withTransaction {
        val freshSettings = dao.getSettings()?.toDomain()
            ?: throw IllegalStateException("Family settings not initialized.")
        require(!isLinkedChildDevice(freshSettings)) {
            "Weekly allowance distribution is only available on a parent device."
        }
        val freshChildren = dao.getAllChildren().map { it.toDomain() }
        val hasAnyAllowanceConfigured = freshSettings.weeklyAllowancePence > 0L ||
            freshChildren.any { it.customWeeklyAllowancePence > 0L }
        require(hasAnyAllowanceConfigured) {
            "Set a weekly allowance amount before distributing."
        }
        if (!forceCurrentWeek && freshSettings.lastAllowanceWeekKey == currentWeekKey) {
            summary = AllowanceDistributionSummary(
                paidChildCount = 0,
                skippedChildCount = 0,
                totalPaidPence = 0L,
                alreadyDistributedThisWeek = true
            )
            return@withTransaction
        }

        val decisions = FamilyGoalAndAllowanceEngine.computeWeeklyAllowanceDecisions(freshSettings, freshChildren)
        val childById = freshChildren.associateBy { it.id }
        val allTxs = dao.getEntireLedger().map { it.toDomain() }

        var paidCount = 0
        var skippedCount = 0
        var totalPaid = 0L

        decisions.forEach { decision ->
            if (!decision.qualified || decision.totalPence <= 0L) {
                skippedCount++
                return@forEach
            }
            val child = childById[decision.childId] ?: return@forEach
            val netCredit = decision.netCreditPence.coerceAtLeast(0L)
            val repayPence = decision.advanceRepaymentPence.coerceAtLeast(0L)
            val baseAllowTxId = LedgerTransactionIds.allowance(child.id, currentWeekKey)
            val baseRepayTxId = LedgerTransactionIds.advanceRepayment(child.id, currentWeekKey)
            val alreadyInLedger = dao.getTransactionById(baseAllowTxId) != null ||
                (netCredit == 0L && repayPence > 0L && dao.getTransactionById(baseRepayTxId) != null)
            if (!forceCurrentWeek && alreadyInLedger) {
                skippedCount++
                return@forEach
            }
            val effectiveWeekKey = if (alreadyInLedger && forceCurrentWeek) {
                "${currentWeekKey}_m${freshSettings.completedPaydaysCount}_$now"
            } else {
                currentWeekKey
            }
            val allowTxId = LedgerTransactionIds.allowance(child.id, effectiveWeekKey)
            val repayTxId = LedgerTransactionIds.advanceRepayment(child.id, effectiveWeekKey)

            val nextOwed = (child.advanceOwedPence - repayPence).coerceAtLeast(0L)
            val split = BucketSplitCalculator.splitEarnings(
                amountPence = netCredit,
                spendPct = freshSettings.spendSplitPct,
                savePct = freshSettings.saveSplitPct,
                givePct = freshSettings.giveSplitPct
            )
            val pointsDelta = TidyPayEconomics.penceToPoints(netCredit, freshSettings.pointsPerPound)
            val nextWeekly = child.weeklyEarnedPence + netCredit
            val candidateChild = child.copy(
                balancePence = child.balancePence + split.spendPence,
                savedGoalPence = child.savedGoalPence + split.savePence,
                giveBalancePence = child.giveBalancePence + split.givePence,
                pointsBalance = child.pointsBalance + pointsDelta,
                weeklyEarnedPence = nextWeekly,
                personalBestPence = maxOf(child.personalBestPence, nextWeekly),
                advanceOwedPence = nextOwed,
                advanceWeeklyRepayPence = if (nextOwed == 0L) 0L else child.advanceWeeklyRepayPence,
                updatedAtEpochMs = now
            )
            val updatedBadges = BadgeEvaluator.evaluateEarnedBadgeIds(
                child = candidateChild,
                transactions = allTxs
            )
            dao.upsertChild(candidateChild.copy(earnedBadgeIds = updatedBadges).toEntity())
            if (netCredit > 0L) {
                dao.upsertTransaction(
                    WalletTransaction(
                        id = allowTxId,
                        childId = child.id,
                        childName = child.name,
                        title = if (decision.streakBonusPence > 0L) "Weekly Allowance + Streak Bonus" else "Weekly Allowance Pack",
                        type = TransactionType.WEEKLY_ALLOWANCE.name,
                        amountPence = netCredit,
                        pointsDelta = pointsDelta,
                        status = TransactionStatus.COMPLETED.name,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    ).toEntity()
                )
            }
            if (repayPence > 0L) {
                dao.upsertTransaction(
                    WalletTransaction(
                        id = repayTxId,
                        childId = child.id,
                        childName = child.name,
                        title = if (nextOwed == 0L) {
                            "IOU Repaid in Full from Allowance"
                        } else {
                            "IOU Repayment (${formatCurrencyPence(nextOwed, freshSettings.currencySymbol)} left)"
                        },
                        type = TransactionType.ADVANCE_REPAYMENT.name,
                        amountPence = -repayPence,
                        pointsDelta = 0L,
                        status = TransactionStatus.COMPLETED.name,
                        createdAtEpochMs = now + 1L,
                        updatedAtEpochMs = now + 1L
                    ).toEntity()
                )
            }
            paidCount++
            totalPaid += netCredit
        }

        if (paidCount > 0) {
            dao.upsertSettings(
                freshSettings.copy(
                    lastAllowanceWeekKey = currentWeekKey,
                    updatedAtEpochMs = now
                ).toEntity()
            )
        }
        summary = AllowanceDistributionSummary(
            paidChildCount = paidCount,
            skippedChildCount = skippedCount,
            totalPaidPence = totalPaid,
            alreadyDistributedThisWeek = false
        )
    }
    summary
}

internal suspend fun TidyPayRepository.saveAutoPaydaySettingsImpl(
    enabled: Boolean,
    dayOfWeek: Int,
    hour: Int
): Result<Unit> = runCatching {
    val now = System.currentTimeMillis()
    val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
    val safeDay = dayOfWeek.coerceIn(1, 7)
    val safeHour = hour.coerceIn(0, 23)
    dao.upsertSettings(
        current.copy(
            autoPaydayEnabled = enabled,
            autoPaydayDayOfWeek = safeDay,
            autoPaydayHour = safeHour,
            updatedAtEpochMs = now
        ).toEntity()
    )
}

internal suspend fun TidyPayRepository.runScheduledAutoPaydayIfDueImpl(
    nowMs: Long,
    forceRun: Boolean
): Result<TidyPayRepository.AutoPaydayRunOutcome> = runCatching {
    var outcome = TidyPayRepository.AutoPaydayRunOutcome(executed = false)
    database.withTransaction {
        val freshSettings = dao.getSettings()?.toDomain()
        if (freshSettings == null || !freshSettings.onboarded || isLinkedChildDevice(freshSettings)) {
            outcome = TidyPayRepository.AutoPaydayRunOutcome(executed = false, disabled = true)
            return@withTransaction
        }
        if (!forceRun && !freshSettings.autoPaydayEnabled) {
            outcome = TidyPayRepository.AutoPaydayRunOutcome(executed = false, disabled = true)
            return@withTransaction
        }
        val periodKey = AutoPaydayScheduleHelper.periodKeyForTimestamp(nowMs)
        if (freshSettings.lastAutoPaydayPeriodKey == periodKey) {
            outcome = TidyPayRepository.AutoPaydayRunOutcome(executed = false, alreadyRanThisPeriod = true)
            return@withTransaction
        }
        if (!forceRun && !AutoPaydayScheduleHelper.isDueInCurrentWeek(
                dayOfWeek1To7 = freshSettings.autoPaydayDayOfWeek,
                hour0To23 = freshSettings.autoPaydayHour,
                nowMs = nowMs
            )
        ) {
            outcome = TidyPayRepository.AutoPaydayRunOutcome(executed = false, notDueYet = true)
            return@withTransaction
        }
        if (freshSettings.weeklyAllowancePence <= 0L) {
            outcome = TidyPayRepository.AutoPaydayRunOutcome(executed = false, disabled = true)
            return@withTransaction
        }

        val freshChildren = dao.getAllChildren().map { it.toDomain() }
        if (freshChildren.isEmpty()) {
            outcome = TidyPayRepository.AutoPaydayRunOutcome(executed = false)
            return@withTransaction
        }

        val decisions = FamilyGoalAndAllowanceEngine.computeWeeklyAllowanceDecisions(freshSettings, freshChildren)
        val childById = freshChildren.associateBy { it.id }
        val allTxs = dao.getEntireLedger().map { it.toDomain() }

        val paidDeltas = mutableListOf<AutoPaydayChildDelta>()
        val skippedList = mutableListOf<AutoPaydaySkippedChild>()
        var totalCredited = 0L

        decisions.forEach { decision ->
            if (!decision.qualified || decision.totalPence <= 0L) {
                skippedList += AutoPaydaySkippedChild(
                    childId = decision.childId,
                    childName = decision.childName,
                    reason = decision.reason
                )
                return@forEach
            }
            val child = childById[decision.childId] ?: return@forEach
            val netCredit = decision.netCreditPence.coerceAtLeast(0L)
            val repayPence = decision.advanceRepaymentPence.coerceAtLeast(0L)
            val txId = LedgerTransactionIds.allowance(child.id, periodKey)
            val repayTxId = LedgerTransactionIds.advanceRepayment(child.id, periodKey)
            if ((netCredit > 0L && dao.getTransactionById(txId) != null) ||
                (netCredit == 0L && repayPence > 0L && dao.getTransactionById(repayTxId) != null)
            ) {
                skippedList += AutoPaydaySkippedChild(
                    childId = child.id,
                    childName = child.name,
                    reason = "Already settled for $periodKey"
                )
                return@forEach
            }

            val nextOwed = (child.advanceOwedPence - repayPence).coerceAtLeast(0L)
            val split = BucketSplitCalculator.splitEarnings(
                amountPence = netCredit,
                spendPct = freshSettings.spendSplitPct,
                savePct = freshSettings.saveSplitPct,
                givePct = freshSettings.giveSplitPct
            )
            val pointsDelta = TidyPayEconomics.penceToPoints(netCredit, freshSettings.pointsPerPound)
            val nextWeekly = child.weeklyEarnedPence + netCredit
            val candidateChild = child.copy(
                balancePence = child.balancePence + split.spendPence,
                savedGoalPence = child.savedGoalPence + split.savePence,
                giveBalancePence = child.giveBalancePence + split.givePence,
                pointsBalance = child.pointsBalance + pointsDelta,
                weeklyEarnedPence = nextWeekly,
                personalBestPence = maxOf(child.personalBestPence, nextWeekly),
                advanceOwedPence = nextOwed,
                advanceWeeklyRepayPence = if (nextOwed == 0L) 0L else child.advanceWeeklyRepayPence,
                updatedAtEpochMs = nowMs
            )
            val updatedBadges = BadgeEvaluator.evaluateEarnedBadgeIds(
                child = candidateChild,
                transactions = allTxs
            )
            dao.upsertChild(candidateChild.copy(earnedBadgeIds = updatedBadges).toEntity())

            val createdTxIds = mutableListOf<String>()
            if (netCredit > 0L) {
                createdTxIds += txId
                dao.upsertTransaction(
                    WalletTransaction(
                        id = txId,
                        childId = child.id,
                        childName = child.name,
                        title = if (decision.streakBonusPence > 0L) "Auto-Payday + Streak Bonus" else "Auto-Payday Allowance",
                        type = TransactionType.WEEKLY_ALLOWANCE.name,
                        amountPence = netCredit,
                        pointsDelta = pointsDelta,
                        status = TransactionStatus.COMPLETED.name,
                        createdAtEpochMs = nowMs,
                        updatedAtEpochMs = nowMs
                    ).toEntity()
                )
            }
            if (repayPence > 0L && dao.getTransactionById(repayTxId) == null) {
                createdTxIds += repayTxId
                dao.upsertTransaction(
                    WalletTransaction(
                        id = repayTxId,
                        childId = child.id,
                        childName = child.name,
                        title = if (nextOwed == 0L) {
                            "IOU Repaid in Full (Auto-Payday)"
                        } else {
                            "Auto-Payday IOU Repayment (${formatCurrencyPence(nextOwed, freshSettings.currencySymbol)} left)"
                        },
                        type = TransactionType.ADVANCE_REPAYMENT.name,
                        amountPence = -repayPence,
                        pointsDelta = 0L,
                        status = TransactionStatus.COMPLETED.name,
                        createdAtEpochMs = nowMs + 1L,
                        updatedAtEpochMs = nowMs + 1L
                    ).toEntity()
                )
            }

            paidDeltas += AutoPaydayChildDelta(
                childId = child.id,
                childName = child.name,
                grossCreditedPence = netCredit,
                spendDeltaPence = split.spendPence,
                saveDeltaPence = split.savePence,
                giveDeltaPence = split.givePence,
                iouRepaidPence = repayPence,
                transactionIds = createdTxIds
            )
            totalCredited += netCredit
        }

        val batch = AutoPaydayBatchRecord(
            periodKey = periodKey,
            executedAtEpochMs = nowMs,
            totalCreditedPence = totalCredited,
            paidChildren = paidDeltas,
            skippedChildren = skippedList,
            undone = false
        )
        dao.upsertSettings(
            freshSettings.copy(
                lastAutoPaydayPeriodKey = periodKey,
                lastAutoPaydayBatchJson = batch.toJson(),
                lastAllowanceWeekKey = if (paidDeltas.isNotEmpty()) periodKey else freshSettings.lastAllowanceWeekKey,
                completedPaydaysCount = if (paidDeltas.isNotEmpty()) {
                    freshSettings.completedPaydaysCount + 1
                } else {
                    freshSettings.completedPaydaysCount
                },
                updatedAtEpochMs = nowMs
            ).toEntity()
        )
        outcome = TidyPayRepository.AutoPaydayRunOutcome(executed = true, batch = batch)
    }
    outcome
}

internal suspend fun TidyPayRepository.undoLastAutoPaydayBatchImpl(): Result<AutoPaydayBatchRecord?> = runCatching {
    val now = System.currentTimeMillis()
    var undoneRecord: AutoPaydayBatchRecord? = null
    database.withTransaction {
        val freshSettings = dao.getSettings()?.toDomain() ?: return@withTransaction
        if (isLinkedChildDevice(freshSettings)) return@withTransaction
        val batch = AutoPaydayBatchRecord.fromJson(freshSettings.lastAutoPaydayBatchJson) ?: return@withTransaction
        if (batch.undone) return@withTransaction

        batch.paidChildren.forEach { delta ->
            val child = dao.getChildById(delta.childId)?.toDomain()
            val pointsReverse = TidyPayEconomics.penceToPoints(delta.grossCreditedPence, freshSettings.pointsPerPound)
            if (child != null) {
                val restoredOwed = child.advanceOwedPence + delta.iouRepaidPence
                dao.upsertChild(
                    child.copy(
                        balancePence = (child.balancePence - delta.spendDeltaPence).coerceAtLeast(0L),
                        savedGoalPence = (child.savedGoalPence - delta.saveDeltaPence).coerceAtLeast(0L),
                        giveBalancePence = (child.giveBalancePence - delta.giveDeltaPence).coerceAtLeast(0L),
                        pointsBalance = (child.pointsBalance - pointsReverse).coerceAtLeast(0L),
                        weeklyEarnedPence = (child.weeklyEarnedPence - delta.grossCreditedPence).coerceAtLeast(0L),
                        advanceOwedPence = restoredOwed,
                        advanceWeeklyRepayPence = if (delta.iouRepaidPence > 0L && child.advanceWeeklyRepayPence == 0L) {
                            delta.iouRepaidPence
                        } else {
                            child.advanceWeeklyRepayPence
                        },
                        updatedAtEpochMs = now
                    ).toEntity()
                )
            }
            val childDisplayName = child?.name ?: delta.childName
            if (delta.grossCreditedPence > 0L) {
                dao.upsertTransaction(
                    WalletTransaction(
                        id = LedgerTransactionIds.paydayUndo(delta.childId, batch.periodKey),
                        childId = delta.childId,
                        childName = childDisplayName,
                        title = "Auto-Payday Reversed (${batch.periodKey})",
                        type = TransactionType.ADJUSTMENT.name,
                        amountPence = -delta.grossCreditedPence,
                        pointsDelta = -pointsReverse,
                        status = TransactionStatus.COMPLETED.name,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    ).toEntity()
                )
            }
            if (delta.iouRepaidPence > 0L) {
                dao.upsertTransaction(
                    WalletTransaction(
                        id = LedgerTransactionIds.paydayUndoIou(delta.childId, batch.periodKey),
                        childId = delta.childId,
                        childName = childDisplayName,
                        title = "Auto-Payday IOU Restored (${batch.periodKey})",
                        type = TransactionType.ADJUSTMENT.name,
                        amountPence = delta.iouRepaidPence,
                        pointsDelta = 0L,
                        status = TransactionStatus.COMPLETED.name,
                        createdAtEpochMs = now + 1L,
                        updatedAtEpochMs = now + 1L
                    ).toEntity()
                )
            }
        }

        val updatedBatch = batch.copy(undone = true)
        dao.upsertSettings(
            freshSettings.copy(
                lastAutoPaydayBatchJson = updatedBatch.toJson(),
                completedPaydaysCount = if (batch.paidChildren.isNotEmpty()) {
                    (freshSettings.completedPaydaysCount - 1).coerceAtLeast(0)
                } else {
                    freshSettings.completedPaydaysCount
                },
                updatedAtEpochMs = now
            ).toEntity()
        )
        undoneRecord = updatedBatch
    }
    undoneRecord
}

internal suspend fun TidyPayRepository.dismissAutoPaydayBannerImpl(): Result<Unit> = runCatching {
    val current = dao.getSettings()?.toDomain() ?: return@runCatching
    dao.upsertSettings(
        current.copy(
            lastAutoPaydayBatchJson = "",
            updatedAtEpochMs = System.currentTimeMillis()
        ).toEntity()
    )
}
