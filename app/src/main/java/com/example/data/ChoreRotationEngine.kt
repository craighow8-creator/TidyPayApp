package com.example.data

import kotlin.math.roundToInt

data class ChoreRotationUpdate(
    val choreId: String,
    val nextRotationChildIds: List<String>,
    val nextCursor: Int,
    val nextAssignedChildId: String
)

data class ChildFairnessMetric(
    val child: ChildProfile,
    val assignedChoreCount: Int,
    val rotatingChoreCount: Int,
    val estimatedMinutesAssigned: Long,
    val potentialEarningsPence: Long,
    val completedLast7Days: Int,
    val loadSharePercent: Int
)

enum class FairnessLevel(val label: String) {
    NOT_APPLICABLE("Single Child"),
    BALANCED("Balanced"),
    SLIGHT_IMBALANCE("Slightly Uneven"),
    NEEDS_REBALANCE("Rebalance Suggested")
}

data class HouseholdFairnessSnapshot(
    val fairnessScorePercent: Int,
    val level: FairnessLevel,
    val rotatingChoreCount: Int,
    val totalAssignedMinutes: Long,
    val metrics: List<ChildFairnessMetric>,
    val suggestion: String
)

/**
 * Pure deterministic Chore Auto-Rotation & Sibling Fairness engine.
 * Zero mock numbers — computes every rotation handoff, fairness score, and auto-balance plan
 * directly from Room children, chores, and recent transactions.
 */
object ChoreRotationEngine {

    private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

    /**
     * Normalizes a chore's rotation queue against the household's current children list.
     * Returns empty list if fewer than 2 valid children remain.
     */
    fun sanitizeRotationQueue(
        rawQueue: List<String>,
        validChildIds: Set<String>
    ): List<String> {
        val cleaned = rawQueue.map { it.trim() }.filter { it.isNotEmpty() && it in validChildIds }.distinct()
        return if (cleaned.size >= 2) cleaned else emptyList()
    }

    /**
     * Advances a single rotating chore to the next sibling in its queue.
     * Returns null if the chore does not have an active 2+ sibling rotation.
     */
    fun advanceChoreTurn(
        chore: ChoreJob,
        validChildIds: Set<String>
    ): ChoreRotationUpdate? {
        val activeQueue = sanitizeRotationQueue(chore.rotationChildIds, validChildIds)
        if (activeQueue.size < 2) return null

        val currentIdx = activeQueue.indexOf(chore.assignedChildId).let { idx ->
            if (idx >= 0) idx else chore.rotationCursor.mod(activeQueue.size)
        }
        val nextCursor = (currentIdx + 1).mod(activeQueue.size)
        val nextChildId = activeQueue[nextCursor]
        return ChoreRotationUpdate(
            choreId = chore.id,
            nextRotationChildIds = activeQueue,
            nextCursor = nextCursor,
            nextAssignedChildId = nextChildId
        )
    }

    /**
     * Computes which rotating chores should advance on daily or weekly rollover.
     * Never interrupts a chore that is actively CLAIMED, IN_PROGRESS, or AWAITING_APPROVAL.
     */
    fun computeRolloverRotations(
        chores: List<ChoreJob>,
        validChildIds: Set<String>,
        needsDailyReset: Boolean,
        needsWeeklyReset: Boolean
    ): List<ChoreRotationUpdate> {
        if (!needsDailyReset && !needsWeeklyReset) return emptyList()
        return chores.mapNotNull { chore ->
            if (!chore.isRotating) return@mapNotNull null
            val status = chore.statusEnum
            val canSafelyRotate = status == ChoreStatus.AVAILABLE || status == ChoreStatus.APPROVED
            if (!canSafelyRotate) return@mapNotNull null

            val dueBySchedule = when (chore.scheduleTypeEnum) {
                ChoreScheduleType.DAILY -> needsDailyReset
                ChoreScheduleType.WEEKLY -> needsWeeklyReset
                ChoreScheduleType.ONE_TIME -> false
            }
            if (!dueBySchedule) return@mapNotNull null
            advanceChoreTurn(chore, validChildIds)
        }
    }

    /**
     * Evaluates household chore load fairness across siblings using assigned workload minutes
     * (falling back to chore counts when durations are uniform or zero) plus 7-day completion history.
     */
    fun computeFairnessSnapshot(
        children: List<ChildProfile>,
        chores: List<ChoreJob>,
        transactions: List<WalletTransaction>,
        nowEpochMs: Long = System.currentTimeMillis()
    ): HouseholdFairnessSnapshot {
        val validIds = children.map { it.id }.toSet()
        val weekCutoffMs = nowEpochMs - SEVEN_DAYS_MS
        val activeChores = chores.filter { it.statusEnum != ChoreStatus.APPROVED || it.scheduleTypeEnum != ChoreScheduleType.ONE_TIME }
        val rotatingCount = chores.count { sanitizeRotationQueue(it.rotationChildIds, validIds).size >= 2 }

        val rawRows = children.map { child ->
            val assigned = activeChores.filter { it.assignedChildId == child.id }
            val rotatingHere = assigned.count { sanitizeRotationQueue(it.rotationChildIds, validIds).size >= 2 }
            val mins = assigned.sumOf { it.durationMins.coerceAtLeast(0L) }
            val pay = assigned.sumOf { it.rewardPence.coerceAtLeast(0L) }
            val completed7d = transactions.count {
                it.childId == child.id &&
                    (it.typeEnum == TransactionType.EARN_CHORE || it.typeEnum == TransactionType.EARN_BONUS) &&
                    it.amountPence > 0L &&
                    it.createdAtEpochMs >= weekCutoffMs
            }
            ChildFairnessMetric(
                child = child,
                assignedChoreCount = assigned.size,
                rotatingChoreCount = rotatingHere,
                estimatedMinutesAssigned = mins,
                potentialEarningsPence = pay,
                completedLast7Days = completed7d,
                loadSharePercent = 0
            )
        }

        val totalMinutes = rawRows.sumOf { it.estimatedMinutesAssigned }
        val totalCount = rawRows.sumOf { it.assignedChoreCount }
        val metrics = rawRows.map { row ->
            val share = when {
                totalMinutes > 0L -> ((row.estimatedMinutesAssigned.toFloat() / totalMinutes.toFloat()) * 100f).roundToInt()
                totalCount > 0 -> ((row.assignedChoreCount.toFloat() / totalCount.toFloat()) * 100f).roundToInt()
                else -> 0
            }.coerceIn(0, 100)
            row.copy(loadSharePercent = share)
        }

        if (children.size < 2) {
            return HouseholdFairnessSnapshot(
                fairnessScorePercent = 100,
                level = FairnessLevel.NOT_APPLICABLE,
                rotatingChoreCount = rotatingCount,
                totalAssignedMinutes = totalMinutes,
                metrics = metrics,
                suggestion = "Add a second child profile in Settings to enable automatic sibling chore rotation."
            )
        }

        if (totalMinutes == 0L && totalCount == 0) {
            return HouseholdFairnessSnapshot(
                fairnessScorePercent = 100,
                level = FairnessLevel.BALANCED,
                rotatingChoreCount = rotatingCount,
                totalAssignedMinutes = 0L,
                metrics = metrics,
                suggestion = "No child-assigned chores yet. Edit any chore and pick Auto-Rotate to alternate turns automatically."
            )
        }

        val loads = if (totalMinutes > 0L) {
            metrics.map { it.estimatedMinutesAssigned.toDouble() }
        } else {
            metrics.map { it.assignedChoreCount.toDouble() }
        }
        val maxLoad = loads.maxOrNull() ?: 0.0
        val minLoad = loads.minOrNull() ?: 0.0
        val score = if (maxLoad <= 0.0) {
            100
        } else {
            ((1.0 - ((maxLoad - minLoad) / maxLoad)) * 100.0).roundToInt().coerceIn(0, 100)
        }

        val level = when {
            score >= 80 -> FairnessLevel.BALANCED
            score >= 55 -> FairnessLevel.SLIGHT_IMBALANCE
            else -> FairnessLevel.NEEDS_REBALANCE
        }

        val heaviest = metrics.maxByOrNull { it.estimatedMinutesAssigned }
        val lightest = metrics.minByOrNull { it.estimatedMinutesAssigned }
        val diffMins = ((heaviest?.estimatedMinutesAssigned ?: 0L) - (lightest?.estimatedMinutesAssigned ?: 0L)).coerceAtLeast(0L)

        val suggestion = when {
            level == FairnessLevel.BALANCED && rotatingCount > 0 ->
                "Workload is nicely balanced! $rotatingCount rotating ${if (rotatingCount == 1) "chore" else "chores"} will hand off automatically."
            level == FairnessLevel.BALANCED ->
                "Workload is balanced. Turn on Auto-Rotate on recurring chores to keep turns fair every week."
            rotatingCount > 0 && heaviest != null && lightest != null && heaviest.child.id != lightest.child.id ->
                "${heaviest.child.name} has ${diffMins}m more assigned than ${lightest.child.name}. Tap Auto-Balance to even out rotating turns."
            heaviest != null && lightest != null && heaviest.child.id != lightest.child.id ->
                "${heaviest.child.name} has ${diffMins}m more assigned than ${lightest.child.name}. Switch a chore to Auto-Rotate to share the load."
            else ->
                "Review assigned chores to keep sibling workloads even."
        }

        return HouseholdFairnessSnapshot(
            fairnessScorePercent = score,
            level = level,
            rotatingChoreCount = rotatingCount,
            totalAssignedMinutes = totalMinutes,
            metrics = metrics,
            suggestion = suggestion
        )
    }

    /**
     * Greedy fairness auto-balancer: assigns each available rotating chore to whichever
     * participating sibling currently has the lowest cumulative assigned minutes.
     */
    fun computeAutoBalanceUpdates(
        children: List<ChildProfile>,
        chores: List<ChoreJob>
    ): List<ChoreRotationUpdate> {
        val validIds = children.map { it.id }.toSet()
        if (validIds.size < 2) return emptyList()

        // Base fixed load from non-rotating or currently in-flight chores
        val loadByChild = children.associate { it.id to 0L }.toMutableMap()
        val rotatable = mutableListOf<Pair<ChoreJob, List<String>>>()

        chores.forEach { chore ->
            val queue = sanitizeRotationQueue(chore.rotationChildIds, validIds)
            val isMovable = queue.size >= 2 &&
                (chore.statusEnum == ChoreStatus.AVAILABLE || chore.statusEnum == ChoreStatus.APPROVED)
            if (isMovable) {
                rotatable += chore to queue
            } else if (chore.assignedChildId in loadByChild &&
                (chore.statusEnum != ChoreStatus.APPROVED || chore.scheduleTypeEnum != ChoreScheduleType.ONE_TIME)
            ) {
                loadByChild[chore.assignedChildId] = (loadByChild[chore.assignedChildId] ?: 0L) + chore.durationMins.coerceAtLeast(1L)
            }
        }

        if (rotatable.isEmpty()) return emptyList()

        // Sort heaviest chores first (LPT scheduling) to achieve optimal sibling balance
        val updates = mutableListOf<ChoreRotationUpdate>()
        rotatable
            .sortedByDescending { it.first.durationMins }
            .forEach { (chore, queue) ->
                val bestIdx = queue.indices.minByOrNull { idx -> loadByChild[queue[idx]] ?: 0L } ?: 0
                val bestChildId = queue[bestIdx]
                loadByChild[bestChildId] = (loadByChild[bestChildId] ?: 0L) + chore.durationMins.coerceAtLeast(1L)

                if (chore.assignedChildId != bestChildId || chore.rotationCursor != bestIdx || chore.rotationChildIds != queue) {
                    updates += ChoreRotationUpdate(
                        choreId = chore.id,
                        nextRotationChildIds = queue,
                        nextCursor = bestIdx,
                        nextAssignedChildId = bestChildId
                    )
                }
            }

        return updates
    }
}
