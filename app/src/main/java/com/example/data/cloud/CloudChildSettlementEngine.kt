package com.example.data.cloud

import com.example.data.BucketSplitCalculator
import com.example.data.ChildProfile
import com.example.data.FamilyGoalAndAllowanceEngine
import com.example.data.FamilySettings
import com.example.data.RewardItem
import com.example.data.ScreenTimeBankEngine
import com.example.data.TransactionStatus
import com.example.data.TransactionType
import com.example.data.WalletTransaction
import com.google.firebase.firestore.FieldValue

internal val CLOUD_CHILD_REPLAYABLE_TX_TYPES: Set<String> = setOf(
    TransactionType.REDEEM_REWARD.name,
    TransactionType.CASHOUT_REQUEST.name,
    TransactionType.VAULT_TRANSFER.name,
    TransactionType.CHARITY_GIFT.name,
    TransactionType.FAMILY_GOAL_CONTRIBUTION.name,
    TransactionType.SCREEN_TIME_USED.name
)

enum class ChildTxSettlementOutcome {
    APPLIED,
    DECLINED
}

data class CloudChildTxSettlementResult(
    val updatedChild: ChildProfile,
    val updatedSettings: FamilySettings,
    val reconciledTx: WalletTransaction,
    val parentMatchBonusTx: WalletTransaction? = null,
    val outcome: ChildTxSettlementOutcome,
    val settingsChanged: Boolean = false
)

/**
 * Pure, once-only replay engine executed authoritatively by a parent device (and mirrored
 * optimistically on a child device only for still-unsettled local transactions) so Spend,
 * Save, Give, Shared Family Goal, Parent Match, and Screen-Time Bank stay exact across
 * Cloud Sync without ever summing raw ledger amounts into spendable balance.
 */
internal fun replayChildTransactionForCloudSettlement(
    tx: WalletTransaction,
    child: ChildProfile,
    settings: FamilySettings,
    rewardsById: Map<String, RewardItem>,
    nowMs: Long,
    includeParentMatchBonus: Boolean = true,
    explicitScreenTimeMinutes: Long? = null
): CloudChildTxSettlementResult {
    // Defense-in-depth: child-authored cloud replayable transactions must never mint funds/points.
    if (tx.amountPence > 0L || tx.pointsDelta > 0L) {
        return CloudChildTxSettlementResult(
            updatedChild = child,
            updatedSettings = settings,
            reconciledTx = tx.copy(
                status = TransactionStatus.REFUNDED.name,
                updatedAtEpochMs = nowMs
            ),
            outcome = ChildTxSettlementOutcome.DECLINED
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
                    explicitScreenTimeMinutes != null && explicitScreenTimeMinutes > 0L ->
                        explicitScreenTimeMinutes
                    reward != null -> ScreenTimeBankEngine.resolveRewardBankMinutes(reward)
                    tx.title.contains("banked", ignoreCase = true) -> parseScreenTimeMinutesFromTitle(tx.title)
                    else -> 0L
                }
                val nextChild = child.copy(
                    balancePence = (child.balancePence - costPence).coerceAtLeast(0L),
                    pointsBalance = (child.pointsBalance - costPoints).coerceAtLeast(0L),
                    screenTimeBankMinutes = (child.screenTimeBankMinutes + bankMinutes)
                        .coerceAtMost(ScreenTimeBankEngine.MAX_BANK_MINUTES),
                    updatedAtEpochMs = nowMs
                )
                CloudChildTxSettlementResult(
                    updatedChild = nextChild,
                    updatedSettings = settings,
                    reconciledTx = tx,
                    outcome = ChildTxSettlementOutcome.APPLIED
                )
            } else {
                CloudChildTxSettlementResult(
                    updatedChild = child,
                    updatedSettings = settings,
                    reconciledTx = tx.copy(
                        status = TransactionStatus.REFUNDED.name,
                        updatedAtEpochMs = nowMs
                    ),
                    outcome = ChildTxSettlementOutcome.DECLINED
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
                CloudChildTxSettlementResult(
                    updatedChild = nextChild,
                    updatedSettings = settings,
                    reconciledTx = tx,
                    outcome = ChildTxSettlementOutcome.APPLIED
                )
            } else {
                CloudChildTxSettlementResult(
                    updatedChild = child,
                    updatedSettings = settings,
                    reconciledTx = tx.copy(
                        status = TransactionStatus.REFUNDED.name,
                        updatedAtEpochMs = nowMs
                    ),
                    outcome = ChildTxSettlementOutcome.DECLINED
                )
            }
        }

        TransactionType.VAULT_TRANSFER -> {
            // Child-originated cloud vault transfers are always deposits (amountPence <= 0).
            val deltaToVault = -tx.amountPence
            if (tx.statusEnum != TransactionStatus.REFUNDED &&
                deltaToVault > 0L &&
                child.balancePence >= deltaToVault
            ) {
                val matchBonusPence = if (includeParentMatchBonus && settings.parentMatchPercent > 0) {
                    BucketSplitCalculator.computeParentMatchPence(
                        depositPence = deltaToVault,
                        matchPercent = settings.parentMatchPercent
                    )
                } else {
                    0L
                }
                val nextChild = child.copy(
                    balancePence = (child.balancePence - deltaToVault).coerceAtLeast(0L),
                    savedGoalPence = child.savedGoalPence + deltaToVault + matchBonusPence,
                    updatedAtEpochMs = nowMs
                )
                val matchTx = if (matchBonusPence > 0L) {
                    WalletTransaction(
                        id = LedgerTransactionIds.parentMatchForVaultTransfer(tx.id),
                        childId = child.id,
                        childName = child.name,
                        title = "Parent Match Bonus (+${settings.parentMatchPercent}%)",
                        type = TransactionType.PARENT_MATCH.name,
                        amountPence = matchBonusPence,
                        pointsDelta = 0L,
                        status = TransactionStatus.COMPLETED.name,
                        createdAtEpochMs = maxOf(tx.createdAtEpochMs + 1L, nowMs),
                        updatedAtEpochMs = maxOf(tx.createdAtEpochMs + 1L, nowMs)
                    )
                } else {
                    null
                }
                CloudChildTxSettlementResult(
                    updatedChild = nextChild,
                    updatedSettings = settings,
                    reconciledTx = tx,
                    parentMatchBonusTx = matchTx,
                    outcome = ChildTxSettlementOutcome.APPLIED
                )
            } else {
                CloudChildTxSettlementResult(
                    updatedChild = child,
                    updatedSettings = settings,
                    reconciledTx = tx.copy(
                        status = TransactionStatus.REFUNDED.name,
                        updatedAtEpochMs = nowMs
                    ),
                    outcome = ChildTxSettlementOutcome.DECLINED
                )
            }
        }

        TransactionType.CHARITY_GIFT -> {
            val donate = (-tx.amountPence).coerceAtLeast(0L)
            if (tx.statusEnum != TransactionStatus.REFUNDED &&
                donate > 0L &&
                child.giveBalancePence >= donate
            ) {
                val nextChild = child.copy(
                    giveBalancePence = (child.giveBalancePence - donate).coerceAtLeast(0L),
                    totalDonatedPence = child.totalDonatedPence + donate,
                    updatedAtEpochMs = nowMs
                )
                CloudChildTxSettlementResult(
                    updatedChild = nextChild,
                    updatedSettings = settings,
                    reconciledTx = tx,
                    outcome = ChildTxSettlementOutcome.APPLIED
                )
            } else {
                CloudChildTxSettlementResult(
                    updatedChild = child,
                    updatedSettings = settings,
                    reconciledTx = tx.copy(
                        status = TransactionStatus.REFUNDED.name,
                        updatedAtEpochMs = nowMs
                    ),
                    outcome = ChildTxSettlementOutcome.DECLINED
                )
            }
        }

        TransactionType.FAMILY_GOAL_CONTRIBUTION -> {
            val contrib = (-tx.amountPence).coerceAtLeast(0L)
            val ptsCost = (-tx.pointsDelta).coerceAtLeast(0L)
            if (tx.statusEnum != TransactionStatus.REFUNDED &&
                contrib > 0L &&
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
                CloudChildTxSettlementResult(
                    updatedChild = nextChild,
                    updatedSettings = nextSettings,
                    reconciledTx = tx,
                    outcome = ChildTxSettlementOutcome.APPLIED,
                    settingsChanged = true
                )
            } else {
                CloudChildTxSettlementResult(
                    updatedChild = child,
                    updatedSettings = settings,
                    reconciledTx = tx.copy(
                        status = TransactionStatus.REFUNDED.name,
                        updatedAtEpochMs = nowMs
                    ),
                    outcome = ChildTxSettlementOutcome.DECLINED
                )
            }
        }

        TransactionType.SCREEN_TIME_USED -> {
            val minsUsed = (explicitScreenTimeMinutes ?: parseScreenTimeMinutesFromTitle(tx.title))
                .coerceAtLeast(0L)
            if (tx.statusEnum != TransactionStatus.REFUNDED &&
                minsUsed > 0L &&
                !child.isScreenTimeLockedByGrounded(nowMs) &&
                child.screenTimeBankMinutes >= minsUsed
            ) {
                val nextChild = child.copy(
                    screenTimeBankMinutes = (child.screenTimeBankMinutes - minsUsed).coerceAtLeast(0L),
                    updatedAtEpochMs = nowMs
                )
                CloudChildTxSettlementResult(
                    updatedChild = nextChild,
                    updatedSettings = settings,
                    reconciledTx = tx,
                    outcome = ChildTxSettlementOutcome.APPLIED
                )
            } else {
                CloudChildTxSettlementResult(
                    updatedChild = child,
                    updatedSettings = settings,
                    reconciledTx = tx.copy(
                        status = TransactionStatus.REFUNDED.name,
                        updatedAtEpochMs = nowMs
                    ),
                    outcome = ChildTxSettlementOutcome.DECLINED
                )
            }
        }

        else -> CloudChildTxSettlementResult(
            updatedChild = child,
            updatedSettings = settings,
            reconciledTx = tx,
            outcome = ChildTxSettlementOutcome.DECLINED
        )
    }
}

/**
 * Selects unsettled Firestore transactions authored by a linked child device in chronological
 * order so parent devices settle each child action once and only once.
 */
internal fun selectUnsettledChildTransactionsForParent(
    remoteTransactions: List<FsTransaction>,
    memberRolesByUid: Map<String, Pair<String, String>>,
    settledTxIds: Set<String>,
    inFlightTxIds: Set<String>
): List<FsTransaction> {
    if (remoteTransactions.isEmpty() || memberRolesByUid.isEmpty()) return emptyList()
    return remoteTransactions
        .asSequence()
        .filter { tx ->
            val author = memberRolesByUid[tx.createdByUid]
            tx.id.isNotBlank() &&
                tx.id !in settledTxIds &&
                tx.id !in inFlightTxIds &&
                tx.status != TransactionStatus.REFUNDED.name &&
                tx.amountPence <= 0L &&
                tx.pointsDelta <= 0L &&
                tx.type in CLOUD_CHILD_REPLAYABLE_TX_TYPES &&
                author?.first == "child" &&
                author.second.isNotBlank() &&
                author.second == tx.childId
        }
        .sortedWith(compareBy<FsTransaction>({ it.createdAtEpochMs }, { it.id }))
        .toList()
}

/**
 * Overlays locally created, not-yet-settled child transactions onto an incoming remote
 * [ChildProfile] on a child device so balances, Savings Vault, Give Jar, bought screen-time
 * minutes, and Screen-Time Bank never snap back or refill while waiting for a parent device
 * to come online and settle them.
 */
internal fun overlayUnsettledChildTransactionsOnChildProfile(
    remoteChild: ChildProfile,
    localChild: ChildProfile?,
    localTransactions: List<WalletTransaction>,
    localUnsettledChildTxIds: Set<String>,
    remoteSettledChildTxIds: Set<String>,
    settings: FamilySettings,
    rewardsById: Map<String, RewardItem>,
    nowMs: Long,
    preserveLocalActiveScreenSession: Boolean = false
): ChildProfile {
    var effective = remoteChild
    // Preserve locally newer or not-yet-remote-synced active screen-time timer fields owned by the child device
    val shouldPreserveLocalTimer = localChild != null && (
        localChild.updatedAtEpochMs > remoteChild.updatedAtEpochMs ||
            (preserveLocalActiveScreenSession && localChild.hasScreenTimeSession && !remoteChild.hasScreenTimeSession)
        )
    if (shouldPreserveLocalTimer && localChild != null) {
        effective = effective.copy(
            activeScreenSessionLabel = localChild.activeScreenSessionLabel,
            activeScreenSessionTotalSeconds = localChild.activeScreenSessionTotalSeconds,
            activeScreenSessionRemainingSeconds = localChild.activeScreenSessionRemainingSeconds,
            activeScreenSessionStartedEpochMs = localChild.activeScreenSessionStartedEpochMs,
            updatedAtEpochMs = maxOf(remoteChild.updatedAtEpochMs, localChild.updatedAtEpochMs)
        )
    }

    val pendingForChild = localTransactions
        .asSequence()
        .filter { tx ->
            tx.childId == remoteChild.id &&
                tx.id in localUnsettledChildTxIds &&
                tx.id !in remoteSettledChildTxIds &&
                tx.type in CLOUD_CHILD_REPLAYABLE_TX_TYPES &&
                tx.amountPence <= 0L &&
                tx.pointsDelta <= 0L &&
                tx.statusEnum != TransactionStatus.REFUNDED
        }
        .sortedWith(compareBy<WalletTransaction>({ it.createdAtEpochMs }, { it.id }))
        .toList()

    if (pendingForChild.isEmpty()) return effective

    var runningSettings = settings
    for (tx in pendingForChild) {
        val result = replayChildTransactionForCloudSettlement(
            tx = tx,
            child = effective,
            settings = runningSettings,
            rewardsById = rewardsById,
            nowMs = nowMs,
            includeParentMatchBonus = false,
            explicitScreenTimeMinutes = tx.screenTimeMinutes.takeIf { it > 0L }
        )
        effective = result.updatedChild.copy(
            updatedAtEpochMs = maxOf(effective.updatedAtEpochMs, tx.updatedAtEpochMs)
        )
        runningSettings = result.updatedSettings
    }
    return effective
}

internal fun buildChildTxSettlementMap(
    txId: String,
    childId: String,
    settledByUid: String,
    outcome: ChildTxSettlementOutcome
): Map<String, Any> = mapOf(
    "txId" to txId,
    "childId" to childId,
    "settledByUid" to settledByUid,
    "outcome" to outcome.name,
    "createdAt" to FieldValue.serverTimestamp()
)

internal fun parseScreenTimeMinutesFromTitle(title: String): Long {
    fun parseSegment(text: String): Long {
        val hrMinMatch = Regex("""(\d+)\s*h\s*(\d+)\s*m""", RegexOption.IGNORE_CASE).find(text)
        if (hrMinMatch != null) {
            val h = hrMinMatch.groupValues[1].toLongOrNull() ?: 0L
            val m = hrMinMatch.groupValues[2].toLongOrNull() ?: 0L
            return (h * 60L + m).coerceAtLeast(0L)
        }
        val hrOnlyMatch = Regex("""(\d+)\s*h\b""", RegexOption.IGNORE_CASE).find(text)
        if (hrOnlyMatch != null) {
            return ((hrOnlyMatch.groupValues[1].toLongOrNull() ?: 0L) * 60L).coerceAtLeast(0L)
        }
        val minMatch = Regex("""(\d+)\s*m(?:in)?\b""", RegexOption.IGNORE_CASE).find(text)
        return (minMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L).coerceAtLeast(0L)
    }
    val parenthesized = Regex("""\(([^)]+)\)""").findAll(title).lastOrNull()?.groupValues?.getOrNull(1)
    if (!parenthesized.isNullOrBlank()) {
        val parsed = parseSegment(parenthesized)
        if (parsed > 0L) return parsed
    }
    return parseSegment(title)
}