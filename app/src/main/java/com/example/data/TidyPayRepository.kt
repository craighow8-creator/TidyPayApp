package com.example.data

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.data.cloud.CloudHouseholdSyncEngine
import com.example.data.cloud.LedgerTransactionIds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Local-only Room repository for TidyPay.
 * Zero network calls, zero runtime API costs, zero hardcoded sample names or pre-made chores/rewards.
 * All balance, points, weekly cap, and streak calculations go through TidyPayEconomics as the single source of truth.
 */
class TidyPayRepository(
    context: Context,
    internal val database: TidyPayDatabase = TidyPayDatabase.getInstance(context)
) {
    internal val appContext: Context = context.applicationContext
    internal val dao: TidyPayDao = database.dao()

    internal fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    /**
     * Advances `updatedAtEpochMs` strictly past [existingUpdatedAtEpochMs] so clock skew
     * or same-millisecond updates never get dropped by Cloud Sync LWW checks or rolled back
     * by a Firestore snapshot listener.
     */
    internal fun nextMonotonicUpdatedAt(
        existingUpdatedAtEpochMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        context: String = "standard"
    ): Long {
        val safeNow = nowMs.coerceAtLeast(1L)
        return if (existingUpdatedAtEpochMs >= safeNow) {
            val bumped = (existingUpdatedAtEpochMs + 1L).coerceAtMost(MAX_EPOCH_MS)
            Log.w(
                STANDARDS_TAG,
                "Clock skew detected for $context: existingTs=$existingUpdatedAtEpochMs >= now=$safeNow; advancing to $bumped"
            )
            bumped
        } else {
            safeNow.coerceAtMost(MAX_EPOCH_MS)
        }
    }

    internal fun isLinkedChildDevice(settings: FamilySettings?): Boolean {
        if (settings?.deviceRoleEnum == DeviceRole.LINKED_CHILD) return true
        val cloudRole = appContext
            .getSharedPreferences(CloudHouseholdSyncEngine.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(CloudHouseholdSyncEngine.KEY_ROLE, "")
        return cloudRole == "child"
    }

    companion object {
        internal const val STANDARDS_TAG = "TidyPayStandards"
        internal const val MAX_EPOCH_MS = 9_999_999_999_999L
    }

    // --- REACTIVE OBSERVERS & STARTUP BOOTSTRAP ---

    data class InitialBootstrapSnapshot(
        val settings: FamilySettings?,
        val children: List<ChildProfile>,
        val standards: List<DailyStandard>,
        val chores: List<ChoreJob>
    )

    suspend fun loadInitialBootstrapSnapshot(): InitialBootstrapSnapshot {
        val settings = dao.getSettings()?.toDomain()
        val children = dao.getAllChildren().map { it.toDomain() }
        val standards = dao.getAllStandards().map { it.toDomain() }
        val chores = dao.getAllChores().map { it.toDomain() }
        return InitialBootstrapSnapshot(
            settings = settings,
            children = children,
            standards = standards,
            chores = chores
        )
    }

    fun observeFamilySettings(): Flow<FamilySettings?> =
        dao.observeSettings().map { it?.toDomain() }

    fun observeChildren(): Flow<List<ChildProfile>> =
        dao.observeChildren().map { list -> list.map { it.toDomain() } }

    fun observeStandards(): Flow<List<DailyStandard>> =
        dao.observeStandards().map { list -> list.map { it.toDomain() } }

    fun observeChores(): Flow<List<ChoreJob>> =
        dao.observeChores().map { list -> list.map { it.toDomain() } }

    fun observeRewards(): Flow<List<RewardItem>> =
        dao.observeRewards().map { list -> list.map { it.toDomain() } }

    fun observeTransactions(): Flow<List<WalletTransaction>> =
        dao.observeTransactions().map { list -> list.map { it.toDomain() } }

    fun observeSpotChecks(): Flow<List<SpotCheckItem>> =
        dao.observeSpotChecks().map { list -> list.map { it.toDomain() } }

    fun observeIssues(): Flow<List<IssueLogItem>> =
        dao.observeIssues().map { list -> list.map { it.toDomain() } }

    fun observeBehaviorPresets(): Flow<List<BehaviorPreset>> =
        dao.observeBehaviorPresets().map { list -> list.map { it.toDomain() } }

    fun observeNotices(): Flow<List<BehaviorNotice>> =
        dao.observeNotices().map { list -> list.map { it.toDomain() } }

    fun observePairedDevices(): Flow<List<PairedDevice>> =
        dao.observePairedDevices().map { list -> list.map { it.toDomain() } }

    fun observeWishItems(): Flow<List<WishListItem>> =
        dao.observeWishItems().map { list -> list.map { it.toDomain() } }

    fun observePerkProposals(): Flow<List<PerkProposal>> =
        dao.observePerkProposals().map { list -> list.map { it.toDomain() } }

    suspend fun getFamilySettingsSnapshot(): FamilySettings? =
        dao.getSettings()?.toDomain()

    // --- ONBOARDING & FACTORY RESET (ZERO PRE-MADE CHORES OR REWARDS) ---

    suspend fun completeOnboarding(
        familyName: String,
        parentPin: String,
        currencySymbol: String,
        payoutSchedule: PayoutSchedule,
        weeklyBudgetPence: Long,
        standardsUnlockDays: Long,
        pointsPerPound: Long,
        childrenDrafts: List<OnboardingChildDraft>,
        selectedStarterStandards: List<StarterStandardTemplate>,
        biometricUnlockEnabled: Boolean = false,
        selectedStarterChores: List<ChoreTemplate> = emptyList(),
        selectedStarterRewards: List<RewardTemplate> = emptyList()
    ): Result<String> = runCatching {
        val cleanFamilyName = familyName.trim()
        require(cleanFamilyName.isNotEmpty()) { "Please enter your family name." }
        require(parentPin.length in 4..6 && parentPin.all { it.isDigit() }) { "Parent PIN must be 4–6 digits." }
        require(childrenDrafts.isNotEmpty()) { "Please add at least one child profile." }

        val now = System.currentTimeMillis()
        val todayIso = RolloverCalculator.formatIsoDateKey(now)
        val weekIso = RolloverCalculator.formatIsoWeekKey(now)
        val safeCap = weeklyBudgetPence.coerceAtLeast(100L)
        val safeUnlock = standardsUnlockDays.coerceIn(1L, 7L)
        val safePointsRate = pointsPerPound.coerceIn(1L, 1000L)
        val safeCurrency = currencySymbol.trim().ifBlank { "£" }

        val pinHashPair = PinSecurityManager.hashSecret(parentPin)
        val recoveryCode = PinSecurityManager.generateRecoveryCode()
        val recoveryHashPair = PinSecurityManager.hashSecret(PinSecurityManager.normalizeRecoveryCode(recoveryCode))

        database.withTransaction {
            val settings = FamilySettings(
                id = "primary",
                familyName = cleanFamilyName,
                parentPin = "",
                pinHash = pinHashPair.hashBase64,
                pinSalt = pinHashPair.saltBase64,
                recoveryCodeHash = recoveryHashPair.hashBase64,
                recoveryCodeSalt = recoveryHashPair.saltBase64,
                biometricUnlockEnabled = biometricUnlockEnabled,
                failedPinAttempts = 0,
                pinLockoutUntilEpochMs = 0L,
                currencySymbol = safeCurrency,
                pointsPerPound = safePointsRate,
                weeklyBudgetPence = safeCap,
                standardsUnlockDays = safeUnlock,
                payoutSchedule = payoutSchedule.name,
                lastDailyResetDate = todayIso,
                lastWeeklyResetKey = weekIso,
                lastInterestWeekKey = weekIso,
                lastAllowanceWeekKey = weekIso,
                remindersEnabled = false,
                morningReminderHour = 8L,
                eveningReminderHour = 19L,
                paydayReminderEnabled = false,
                simpleModeEnabled = false,
                onboarded = true,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
            dao.upsertSettings(settings.toEntity())

            val createdChildren = childrenDrafts.mapIndexed { idx, draft ->
                val cleanName = draft.name.trim()
                require(cleanName.isNotEmpty()) { "Every child needs a name." }
                ChildProfile(
                    id = newId("child"),
                    name = cleanName,
                    initial = cleanName.first().uppercase(),
                    avatarColorHex = draft.avatarColorHex.ifBlank { "#1A46A0" },
                    balancePence = 0L,
                    pointsBalance = 0L,
                    weeklyEarnedPence = 0L,
                    savedGoalPence = 0L,
                    savingsGoalName = draft.savingsGoalName.trim(),
                    savingsGoalTargetPence = draft.savingsGoalTargetPence.coerceAtLeast(500L),
                    ageMode = draft.ageMode.name,
                    personalBestPence = 0L,
                    currentStreakDays = 0L,
                    excellentCount = 0L,
                    excusedToday = false,
                    weekCompletedDays = emptyList(),
                    completedDateKeys = emptyList(),
                    createdAtEpochMs = now + idx,
                    updatedAtEpochMs = now + idx
                )
            }
            dao.upsertChildren(createdChildren.map { it.toEntity() })

            // Optional user-chosen starter daily standards
            if (selectedStarterStandards.isNotEmpty()) {
                val standardEntities = mutableListOf<DailyStandardEntity>()
                createdChildren.forEach { child ->
                    selectedStarterStandards.forEachIndexed { orderIdx, tmpl ->
                        standardEntities += DailyStandard(
                            id = newId("std"),
                            childId = child.id,
                            title = tmpl.title,
                            description = tmpl.description,
                            period = tmpl.period.name,
                            steps = tmpl.steps,
                            schoolOnly = tmpl.schoolOnly,
                            sharedTeam = false,
                            inProgressToday = false,
                            completedToday = false,
                            verifiedByParent = false,
                            flaggedNote = "",
                            rewardPence = tmpl.rewardPence,
                            sortOrder = orderIdx.toLong(),
                            createdAtEpochMs = now + orderIdx,
                            updatedAtEpochMs = now + orderIdx
                        ).toEntity()
                    }
                }
                dao.upsertStandards(standardEntities)
            }

            // Optional user-chosen starter chore pack items
            if (selectedStarterChores.isNotEmpty()) {
                val choreEntities = selectedStarterChores.mapIndexed { idx, tmpl ->
                    val matchingAgeChildren = tmpl.targetAgeMode?.let { mode ->
                        createdChildren.filter { it.ageModeEnum == mode }
                    }.orEmpty()
                    val assignedId = matchingAgeChildren.firstOrNull()?.id.orEmpty()
                    val rotationIds = if (matchingAgeChildren.size > 1) {
                        matchingAgeChildren.map { it.id }
                    } else {
                        emptyList()
                    }
                    ChoreJob(
                        id = newId("chore"),
                        title = tmpl.title,
                        description = tmpl.description,
                        category = tmpl.category.name,
                        rewardPence = tmpl.rewardPence.coerceAtLeast(0L),
                        rewardPoints = TidyPayEconomics.penceToPoints(tmpl.rewardPence, safePointsRate),
                        rewardType = ChoreRewardType.MONEY.name,
                        durationMins = tmpl.estimatedMinutes.coerceAtLeast(1L),
                        scheduleType = tmpl.scheduleType.name,
                        steps = tmpl.steps,
                        assignedChildId = assignedId,
                        rotationChildIds = rotationIds,
                        rotationCursor = 0,
                        status = ChoreStatus.AVAILABLE.name,
                        createdAtEpochMs = now + idx,
                        updatedAtEpochMs = now + idx
                    ).toEntity()
                }
                dao.upsertChores(choreEntities)
            }

            // Optional user-chosen starter reward pack items
            if (selectedStarterRewards.isNotEmpty()) {
                val rewardEntities = selectedStarterRewards.mapIndexed { idx, tmpl ->
                    RewardItem(
                        id = newId("reward"),
                        title = tmpl.title,
                        description = tmpl.description,
                        category = tmpl.category.name,
                        costPence = tmpl.costPence.coerceAtLeast(0L),
                        costPoints = TidyPayEconomics.penceToPoints(tmpl.costPence, safePointsRate),
                        iconKey = tmpl.iconName,
                        active = true,
                        createdAtEpochMs = now + idx,
                        updatedAtEpochMs = now + idx
                    ).toEntity()
                }
                dao.upsertRewards(rewardEntities)
            }
        }
        recoveryCode
    }

    /**
     * Imports selected chore templates into Room, skipping any titles that already exist (case-insensitive).
     */
    suspend fun importChoreTemplates(
        templates: List<ChoreTemplate>,
        pointsPerPound: Long,
        assignedChildId: String = ""
    ): Result<TemplateImportSummary> = runCatching {
        if (templates.isEmpty()) return@runCatching TemplateImportSummary(0, 0)
        val now = System.currentTimeMillis()
        val safeRate = pointsPerPound.coerceIn(1L, 1000L)
        var added = 0
        var skipped = 0
        database.withTransaction {
            val existingTitles = dao.getAllChores()
                .map { it.title.trim().lowercase() }
                .toMutableSet()
            val toInsert = mutableListOf<ChoreJobEntity>()
            templates.forEachIndexed { idx, tmpl ->
                val normTitle = tmpl.title.trim().lowercase()
                if (normTitle.isEmpty() || !existingTitles.add(normTitle)) {
                    skipped++
                } else {
                    added++
                    toInsert += ChoreJob(
                        id = newId("chore"),
                        title = tmpl.title.trim(),
                        description = tmpl.description.trim(),
                        category = tmpl.category.name,
                        rewardPence = tmpl.rewardPence.coerceAtLeast(0L),
                        rewardPoints = TidyPayEconomics.penceToPoints(tmpl.rewardPence, safeRate),
                        rewardType = ChoreRewardType.MONEY.name,
                        durationMins = tmpl.estimatedMinutes.coerceAtLeast(1L),
                        scheduleType = tmpl.scheduleType.name,
                        assignedChildId = assignedChildId,
                        steps = tmpl.steps,
                        status = ChoreStatus.AVAILABLE.name,
                        createdAtEpochMs = now + idx,
                        updatedAtEpochMs = now + idx
                    ).toEntity()
                }
            }
            if (toInsert.isNotEmpty()) {
                dao.upsertChores(toInsert)
            }
        }
        TemplateImportSummary(addedCount = added, skippedDuplicateCount = skipped)
    }

    /**
     * Imports selected reward templates into Room, skipping any titles that already exist (case-insensitive).
     */
    suspend fun importRewardTemplates(
        templates: List<RewardTemplate>,
        pointsPerPound: Long
    ): Result<TemplateImportSummary> = runCatching {
        if (templates.isEmpty()) return@runCatching TemplateImportSummary(0, 0)
        val now = System.currentTimeMillis()
        val safeRate = pointsPerPound.coerceIn(1L, 1000L)
        var added = 0
        var skipped = 0
        database.withTransaction {
            val existingTitles = dao.getAllRewards()
                .map { it.title.trim().lowercase() }
                .toMutableSet()
            val toInsert = mutableListOf<RewardItemEntity>()
            templates.forEachIndexed { idx, tmpl ->
                val normTitle = tmpl.title.trim().lowercase()
                if (normTitle.isEmpty() || !existingTitles.add(normTitle)) {
                    skipped++
                } else {
                    added++
                    toInsert += RewardItem(
                        id = newId("reward"),
                        title = tmpl.title.trim(),
                        description = tmpl.description.trim(),
                        category = tmpl.category.name,
                        costPence = tmpl.costPence.coerceAtLeast(0L),
                        costPoints = TidyPayEconomics.penceToPoints(tmpl.costPence, safeRate),
                        iconKey = tmpl.iconName,
                        active = true,
                        createdAtEpochMs = now + idx,
                        updatedAtEpochMs = now + idx
                    ).toEntity()
                }
            }
            if (toInsert.isNotEmpty()) {
                dao.upsertRewards(toInsert)
            }
        }
        TemplateImportSummary(addedCount = added, skippedDuplicateCount = skipped)
    }

    suspend fun resetAllFamilyData(): Result<Unit> = runCatching {
        dao.resetAllTables()
    }

    // --- AUTOMATIC ROLLOVERS ---

    suspend fun performAutoRolloversIfNeeded(
        settings: FamilySettings,
        children: List<ChildProfile>,
        standards: List<DailyStandard>,
        chores: List<ChoreJob>,
        todayDateKey: String = RolloverCalculator.formatIsoDateKey(),
        yesterdayDateKey: String = RolloverCalculator.formatYesterdayIsoDateKey(),
        currentWeekKey: String = RolloverCalculator.formatIsoWeekKey(),
        forceDailyReset: Boolean = false
    ): Result<Boolean> = runCatching {
        val persistedSettings = dao.getSettings()?.toDomain()
        if (!settings.onboarded || isLinkedChildDevice(settings) || isLinkedChildDevice(persistedSettings)) {
            return@runCatching false
        }

        val now = System.currentTimeMillis()
        if (settings.lastDailyResetDate.isBlank() && settings.lastWeeklyResetKey.isBlank() && !forceDailyReset) {
            val staleStandards = standards.filter { it.id.isNotBlank() && it.hasStaleProgressForDate(todayDateKey) }
            val staleBlockedChildren = children.filter {
                it.id.isNotBlank() && it.auditBlockedDateKey.isNotBlank() && it.auditBlockedDateKey != todayDateKey
            }
            database.withTransaction {
                staleStandards.forEach { stale ->
                    val fresh = dao.getStandardById(stale.id)?.toDomain() ?: stale
                    dao.upsertStandard(
                        fresh.copy(
                            inProgressToday = false,
                            completedToday = false,
                            verifiedByParent = false,
                            flaggedNote = "",
                            auditStatus = AuditStatus.NONE.name,
                            auditNote = "",
                            auditBeforeCapturedAtMs = 0L,
                            auditAfterCapturedAtMs = 0L,
                            auditLoggedAtMs = 0L,
                            auditDateKey = "",
                            auditPrevCompleted = false,
                            auditBeforeThumbId = "",
                            auditAfterThumbId = "",
                            progressDateKey = todayDateKey,
                            updatedAtEpochMs = nextMonotonicUpdatedAt(fresh.updatedAtEpochMs, now, "initStaleReset:${fresh.id}")
                        ).toEntity()
                    )
                }
                staleBlockedChildren.forEach { child ->
                    val freshChild = dao.getChildById(child.id)?.toDomain() ?: child
                    dao.upsertChild(
                        freshChild.copy(
                            auditBlockedDateKey = "",
                            auditBlockedReason = "",
                            auditBlockedItemId = "",
                            updatedAtEpochMs = nextMonotonicUpdatedAt(freshChild.updatedAtEpochMs, now, "initClearAuditBlock:${freshChild.id}")
                        ).toEntity()
                    )
                }
                dao.upsertSettings(
                    settings.copy(
                        lastDailyResetDate = todayDateKey,
                        lastWeeklyResetKey = currentWeekKey,
                        lastInterestWeekKey = settings.lastInterestWeekKey.ifBlank { currentWeekKey },
                        lastAllowanceWeekKey = settings.lastAllowanceWeekKey.ifBlank { currentWeekKey },
                        updatedAtEpochMs = now
                    ).toEntity()
                )
            }
            return@runCatching staleStandards.isNotEmpty() || staleBlockedChildren.isNotEmpty()
        }

        val plan = RolloverCalculator.computeRolloverPlan(
            settings = settings,
            children = children,
            standards = standards,
            chores = chores,
            todayDateKey = todayDateKey,
            yesterdayDateKey = yesterdayDateKey,
            currentWeekKey = currentWeekKey,
            forceDailyReset = forceDailyReset
        )

        val needsInterestAccrual = settings.savingsInterestRateBps > 0 &&
            settings.lastInterestWeekKey != currentWeekKey

        val hasAnyAllowanceConfigured = settings.weeklyAllowancePence > 0L ||
            children.any { it.customWeeklyAllowancePence > 0L }
        val needsAllowancePayout = settings.allowanceEnabled &&
            hasAnyAllowanceConfigured &&
            settings.lastAllowanceWeekKey.isNotBlank() &&
            settings.lastAllowanceWeekKey != currentWeekKey

        val hasStaleStandardsToReset = plan.standardsToResetIds.isNotEmpty()
        val hasChildRolloverUpdates = plan.childUpdates.isNotEmpty()
        if (!plan.needsDailyReset && !plan.needsWeeklyReset && !needsInterestAccrual && !needsAllowancePayout && !hasStaleStandardsToReset && !hasChildRolloverUpdates) {
            return@runCatching false
        }

        // CRITICAL: Evaluate standards-gated allowance eligibility BEFORE weekly rollover clears weekCompletedDays.
        val preResetAllowanceDecisions = if (needsAllowancePayout) {
            FamilyGoalAndAllowanceEngine.computeWeeklyAllowanceDecisions(settings, children)
        } else {
            emptyList()
        }

        database.withTransaction {
            val stdById = standards.associateBy { it.id }
            plan.standardsToResetIds.forEach { stdId ->
                val fresh = dao.getStandardById(stdId)?.toDomain() ?: stdById[stdId]
                fresh?.let { std ->
                    dao.upsertStandard(
                        std.copy(
                            inProgressToday = false,
                            completedToday = false,
                            verifiedByParent = false,
                            flaggedNote = "",
                            auditStatus = AuditStatus.NONE.name,
                            auditNote = "",
                            auditBeforeCapturedAtMs = 0L,
                            auditAfterCapturedAtMs = 0L,
                            auditLoggedAtMs = 0L,
                            auditDateKey = "",
                            auditPrevCompleted = false,
                            auditBeforeThumbId = "",
                            auditAfterThumbId = "",
                            progressDateKey = todayDateKey,
                            updatedAtEpochMs = nextMonotonicUpdatedAt(std.updatedAtEpochMs, now, "rollover:${std.id}")
                        ).toEntity()
                    )
                }
            }

            val validChildIds = children.map { it.id }.toSet()
            val rotationByChoreId = ChoreRotationEngine.computeRolloverRotations(
                chores = chores,
                validChildIds = validChildIds,
                needsDailyReset = plan.needsDailyReset,
                needsWeeklyReset = plan.needsWeeklyReset
            ).associateBy { it.choreId }
            val reopenIds = plan.recurringChoresToReopenIds.toSet()
            val affectedChoreIds = (reopenIds + rotationByChoreId.keys).distinct()
            val choreById = chores.associateBy { it.id }

            affectedChoreIds.forEach { choreId ->
                choreById[choreId]?.let { chore ->
                    val shouldReopenChore = choreId in reopenIds
                    val rot = rotationByChoreId[choreId]
                    dao.upsertChore(
                        chore.copy(
                            status = if (shouldReopenChore) ChoreStatus.AVAILABLE.name else chore.status,
                            claimedByChildId = if (shouldReopenChore) "" else chore.claimedByChildId,
                            rejectedReason = if (shouldReopenChore) "" else chore.rejectedReason,
                            hasBeforePhoto = if (shouldReopenChore) false else chore.hasBeforePhoto,
                            hasAfterPhoto = if (shouldReopenChore) false else chore.hasAfterPhoto,
                            qualityBonusAwarded = if (shouldReopenChore) false else chore.qualityBonusAwarded,
                            timerStartedEpochMs = if (shouldReopenChore) 0L else chore.timerStartedEpochMs,
                            timerRemainingSeconds = if (shouldReopenChore) 0L else chore.timerRemainingSeconds,
                            auditStatus = if (shouldReopenChore) AuditStatus.NONE.name else chore.auditStatus,
                            auditNote = if (shouldReopenChore) "" else chore.auditNote,
                            auditBeforeCapturedAtMs = if (shouldReopenChore) 0L else chore.auditBeforeCapturedAtMs,
                            auditAfterCapturedAtMs = if (shouldReopenChore) 0L else chore.auditAfterCapturedAtMs,
                            auditLoggedAtMs = if (shouldReopenChore) 0L else chore.auditLoggedAtMs,
                            auditDateKey = if (shouldReopenChore) "" else chore.auditDateKey,
                            auditPrevStatus = if (shouldReopenChore) "" else chore.auditPrevStatus,
                            auditBeforeThumbId = if (shouldReopenChore) "" else chore.auditBeforeThumbId,
                            auditAfterThumbId = if (shouldReopenChore) "" else chore.auditAfterThumbId,
                            rotationChildIds = rot?.nextRotationChildIds ?: chore.rotationChildIds,
                            rotationCursor = rot?.nextCursor ?: chore.rotationCursor,
                            assignedChildId = rot?.nextAssignedChildId ?: chore.assignedChildId,
                            updatedAtEpochMs = now
                        ).toEntity()
                    )
                }
            }

            val childById = children.associateBy { it.id }.toMutableMap()
            plan.childUpdates.forEach { (childId, upd) ->
                childById[childId]?.let { child ->
                    val expiredGround = child.groundedUntilEpochMs in 1L..now
                    val updatedChild = child.copy(
                        excusedToday = upd.excusedToday,
                        sickFreezeUntilIsoDate = upd.sickFreezeUntilIsoDate,
                        excusedDateKeys = upd.excusedDateKeys,
                        currentStreakDays = upd.currentStreakDays,
                        weeklyEarnedPence = upd.weeklyEarnedPence,
                        weekCompletedDays = upd.weekCompletedDays,
                        auditBlockedDateKey = upd.auditBlockedDateKey,
                        auditBlockedReason = upd.auditBlockedReason,
                        auditBlockedItemId = upd.auditBlockedItemId,
                        groundedUntilEpochMs = if (expiredGround) 0L else child.groundedUntilEpochMs,
                        groundedReason = if (expiredGround) "" else child.groundedReason,
                        updatedAtEpochMs = now
                    )
                    childById[childId] = updatedChild
                    dao.upsertChild(updatedChild.toEntity())
                }
            }

            // Idempotent weekly Savings Vault interest accrual (once per ISO week)
            if (needsInterestAccrual) {
                val allTxs = dao.getEntireLedger().map { it.toDomain() }
                childById.values.toList().forEach { child ->
                    val interestTxId = LedgerTransactionIds.interest(child.id, currentWeekKey)
                    if (dao.getTransactionById(interestTxId) != null) return@forEach
                    val interestPence = BucketSplitCalculator.computeWeeklyInterestPence(
                        vaultBalancePence = child.savedGoalPence,
                        interestRateBps = settings.savingsInterestRateBps
                    )
                    if (interestPence > 0L) {
                        val withInterest = child.copy(
                            savedGoalPence = child.savedGoalPence + interestPence,
                            totalInterestEarnedPence = child.totalInterestEarnedPence + interestPence,
                            updatedAtEpochMs = now
                        )
                        val updatedBadges = BadgeEvaluator.evaluateEarnedBadgeIds(
                            child = withInterest,
                            transactions = allTxs
                        )
                        val persisted = withInterest.copy(earnedBadgeIds = updatedBadges)
                        childById[child.id] = persisted
                        dao.upsertChild(persisted.toEntity())
                        dao.upsertTransaction(
                            WalletTransaction(
                                id = interestTxId,
                                childId = child.id,
                                childName = child.name,
                                title = "Weekly Vault Interest (${BucketSplitCalculator.formatInterestRatePercent(settings.savingsInterestRateBps)})",
                                type = TransactionType.INTEREST_EARNED.name,
                                amountPence = interestPence,
                                pointsDelta = 0L,
                                status = TransactionStatus.COMPLETED.name,
                                createdAtEpochMs = now,
                                updatedAtEpochMs = now
                            ).toEntity()
                        )
                    }
                }
            }

            // Idempotent Automatic Weekly Allowance Pack payout (once per ISO week, respecting pauses & IOU repayments)
            if (needsAllowancePayout) {
                val allTxs = dao.getEntireLedger().map { it.toDomain() }
                preResetAllowanceDecisions.filter { it.qualified && it.totalPence > 0L }.forEach { decision ->
                    val child = childById[decision.childId] ?: return@forEach
                    val netCredit = decision.netCreditPence.coerceAtLeast(0L)
                    val repayPence = decision.advanceRepaymentPence.coerceAtLeast(0L)
                    val allowTxId = LedgerTransactionIds.allowance(child.id, currentWeekKey)
                    val repayTxId = LedgerTransactionIds.advanceRepayment(child.id, currentWeekKey)
                    if (dao.getTransactionById(allowTxId) != null ||
                        (netCredit == 0L && repayPence > 0L && dao.getTransactionById(repayTxId) != null)
                    ) {
                        return@forEach
                    }
                    val nextOwed = (child.advanceOwedPence - repayPence).coerceAtLeast(0L)
                    val split = BucketSplitCalculator.splitEarnings(
                        amountPence = netCredit,
                        spendPct = settings.spendSplitPct,
                        savePct = settings.saveSplitPct,
                        givePct = settings.giveSplitPct
                    )
                    val pointsDelta = TidyPayEconomics.penceToPoints(netCredit, settings.pointsPerPound)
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
                    val persisted = candidateChild.copy(earnedBadgeIds = updatedBadges)
                    childById[child.id] = persisted
                    dao.upsertChild(persisted.toEntity())

                    if (netCredit > 0L) {
                        val txTitle = if (decision.streakBonusPence > 0L) {
                            "Weekly Allowance + Streak Bonus"
                        } else {
                            "Weekly Allowance Pack"
                        }
                        dao.upsertTransaction(
                            WalletTransaction(
                                id = allowTxId,
                                childId = child.id,
                                childName = child.name,
                                title = txTitle,
                                type = TransactionType.WEEKLY_ALLOWANCE.name,
                                amountPence = netCredit,
                                pointsDelta = pointsDelta,
                                status = TransactionStatus.COMPLETED.name,
                                createdAtEpochMs = now,
                                updatedAtEpochMs = now
                            ).toEntity()
                        )
                    }
                    if (repayPence > 0L && dao.getTransactionById(repayTxId) == null) {
                        dao.upsertTransaction(
                            WalletTransaction(
                                id = repayTxId,
                                childId = child.id,
                                childName = child.name,
                                title = if (nextOwed == 0L) {
                                    "IOU Repaid in Full from Allowance"
                                } else {
                                    "IOU Repayment (${formatCurrencyPence(nextOwed, settings.currencySymbol)} left)"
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
                }
            }

            dao.upsertSettings(
                settings.copy(
                    lastDailyResetDate = if (plan.needsDailyReset) todayDateKey else settings.lastDailyResetDate,
                    lastWeeklyResetKey = if (plan.needsWeeklyReset) currentWeekKey else settings.lastWeeklyResetKey,
                    lastInterestWeekKey = if (needsInterestAccrual) currentWeekKey else settings.lastInterestWeekKey,
                    lastAllowanceWeekKey = if (needsAllowancePayout) currentWeekKey else settings.lastAllowanceWeekKey,
                    updatedAtEpochMs = now
                ).toEntity()
            )
        }
        true
    }

    // --- DAILY STANDARDS ---

    /**
     * Explicitly updates a Daily Standard to a target state (NOT_STARTED, IN_PROGRESS, COMPLETED),
     * keeping sharedTeam habits synchronized across siblings in a single Room transaction.
     */
    suspend fun setStandardState(
        standard: DailyStandard,
        targetState: StandardTaskState,
        allStandards: List<DailyStandard> = emptyList()
    ): Result<StandardTaskState> = runCatching {
        val now = System.currentTimeMillis()
        val todayIso = RolloverCalculator.formatIsoDateKey(now)
        val nextInProgress = targetState == StandardTaskState.IN_PROGRESS
        val nextDone = targetState == StandardTaskState.COMPLETED
        database.withTransaction {
            val targets = if (standard.sharedTeam) {
                allStandards.filter { it.sharedTeam && it.title.equals(standard.title, ignoreCase = true) }
                    .ifEmpty { listOf(standard) }
            } else {
                listOf(standard)
            }
            targets.forEach { target ->
                val fresh = dao.getStandardById(target.id)?.toDomain() ?: target
                val nextUpdatedAt = nextMonotonicUpdatedAt(fresh.updatedAtEpochMs, now, "setStandardState:${fresh.id}")
                dao.upsertStandard(
                    fresh.copy(
                        inProgressToday = nextInProgress,
                        completedToday = nextDone,
                        verifiedByParent = if (!nextDone) false else fresh.verifiedByParent,
                        flaggedNote = if (nextDone || nextInProgress) "" else fresh.flaggedNote,
                        progressDateKey = todayIso,
                        updatedAtEpochMs = nextUpdatedAt
                    ).toEntity()
                )
                Log.d(
                    STANDARDS_TAG,
                    "setStandardState id=${fresh.id} title=\"${fresh.title}\" target=$targetState date=$todayIso prevTs=${fresh.updatedAtEpochMs} nextTs=$nextUpdatedAt"
                )
            }
        }
        targetState
    }.onFailure { err ->
        Log.e(STANDARDS_TAG, "setStandardState failed id=${standard.id} title=\"${standard.title}\" target=$targetState", err)
    }

    /**
     * Advances a Daily Standard forward when no explicit target state is provided.
     */
    suspend fun toggleStandard(
        standard: DailyStandard,
        allStandards: List<DailyStandard> = emptyList()
    ): Result<StandardTaskState> {
        val nextState = when (standard.taskState) {
            StandardTaskState.NOT_STARTED -> StandardTaskState.IN_PROGRESS
            StandardTaskState.IN_PROGRESS -> StandardTaskState.COMPLETED
            StandardTaskState.COMPLETED -> StandardTaskState.NOT_STARTED
        }
        return setStandardState(standard, nextState, allStandards)
    }

    suspend fun completeAllTodayStandards(
        child: ChildProfile,
        standards: List<DailyStandard>,
        todayDayCode: String,
        settings: FamilySettings,
        requireParentSignOffOnly: Boolean = false
    ): Result<CapApplicationResult> = runCatching {
        require(standards.isNotEmpty()) { "No daily standards are configured for ${child.name} yet." }
        val now = System.currentTimeMillis()
        val todayIso = RolloverCalculator.formatIsoDateKey(now)

        var capResult = CapApplicationResult(0L, 0L, child.weeklyEarnedPence, false)

        database.withTransaction {
            val freshChild = dao.getChildById(child.id)?.toDomain() ?: child
            standards.forEach { std ->
                val fresh = dao.getStandardById(std.id)?.toDomain() ?: std
                if (!fresh.completedToday || fresh.inProgressToday || fresh.flaggedNote.isNotBlank() || fresh.progressDateKey != todayIso) {
                    dao.upsertStandard(
                        fresh.copy(
                            inProgressToday = false,
                            completedToday = true,
                            flaggedNote = "",
                            progressDateKey = todayIso,
                            updatedAtEpochMs = nextMonotonicUpdatedAt(fresh.updatedAtEpochMs, now, "completeAll:${fresh.id}")
                        ).toEntity()
                    )
                }
            }

            // On cloud-linked child devices, marking all standards done syncs to Admin HQ for
            // parent Evening Sign-Off without minting an un-syncable local EARN_STANDARD payout.
            if (requireParentSignOffOnly) {
                capResult = CapApplicationResult(0L, 0L, freshChild.weeklyEarnedPence, false)
                return@withTransaction
            }

            val alreadyDoneToday = freshChild.weekCompletedDays.contains(todayDayCode) ||
                freshChild.completedDateKeys.contains(todayIso)

            val updatedWeekDays = if (freshChild.weekCompletedDays.contains(todayDayCode)) {
                freshChild.weekCompletedDays
            } else {
                freshChild.weekCompletedDays + todayDayCode
            }
            val updatedDateKeys = RolloverCalculator.appendCompletedDateKey(freshChild.completedDateKeys, todayIso)

            if (!alreadyDoneToday) {
                val rawReward = standards.sumOf { it.rewardPence }.coerceAtLeast(0L)
                capResult = TidyPayEconomics.applyWeeklyCap(
                    rawAwardPence = rawReward,
                    currentWeeklyEarnedPence = freshChild.weeklyEarnedPence,
                    weeklyBudgetPence = settings.weeklyBudgetPence
                )
                val awardedPoints = TidyPayEconomics.penceToPoints(capResult.awardedPence, settings.pointsPerPound)
                val nextBest = maxOf(freshChild.personalBestPence, capResult.newWeeklyEarnedPence)
                val nextStreak = TidyPayEconomics.effectiveStreakDays(
                    child = freshChild.copy(
                        currentStreakDays = freshChild.currentStreakDays + 1L,
                        weekCompletedDays = updatedWeekDays,
                        completedDateKeys = updatedDateKeys
                    ),
                    todayDateKey = todayIso,
                    todayDayCode = todayDayCode
                )

                val split = BucketSplitCalculator.splitEarnings(
                    amountPence = capResult.awardedPence,
                    spendPct = settings.spendSplitPct,
                    savePct = settings.saveSplitPct,
                    givePct = settings.giveSplitPct
                )
                val allTxs = dao.getAllTransactions().map { it.toDomain() }
                val candidateChild = freshChild.copy(
                    balancePence = freshChild.balancePence + split.spendPence,
                    savedGoalPence = freshChild.savedGoalPence + split.savePence,
                    giveBalancePence = freshChild.giveBalancePence + split.givePence,
                    pointsBalance = freshChild.pointsBalance + awardedPoints,
                    weeklyEarnedPence = capResult.newWeeklyEarnedPence,
                    personalBestPence = nextBest,
                    currentStreakDays = nextStreak,
                    weekCompletedDays = updatedWeekDays,
                    completedDateKeys = updatedDateKeys,
                    updatedAtEpochMs = now
                )
                val earnedBadges = BadgeEvaluator.evaluateEarnedBadgeIds(
                    child = candidateChild,
                    effectiveStreakDays = nextStreak,
                    transactions = allTxs
                )
                dao.upsertChild(candidateChild.copy(earnedBadgeIds = earnedBadges).toEntity())

                if (capResult.awardedPence > 0L) {
                    val txTitle = if (capResult.hitWeeklyCap) {
                        "Daily Standards Complete (Weekly cap reached)"
                    } else {
                        "Daily Standards Complete"
                    }
                    dao.upsertTransaction(
                        WalletTransaction(
                            id = dailyStandardsEarnTxId(freshChild.id, todayIso),
                            childId = freshChild.id,
                            childName = freshChild.name,
                            title = txTitle,
                            type = TransactionType.EARN_STANDARD.name,
                            amountPence = capResult.awardedPence,
                            pointsDelta = awardedPoints,
                            status = TransactionStatus.COMPLETED.name,
                            createdAtEpochMs = now,
                            updatedAtEpochMs = now
                        ).toEntity()
                    )
                }
            } else {
                // Reconcile streak & date keys even if already marked done today
                val reconciledStreak = TidyPayEconomics.effectiveStreakDays(
                    child = freshChild.copy(
                        weekCompletedDays = updatedWeekDays,
                        completedDateKeys = updatedDateKeys
                    ),
                    todayDateKey = todayIso,
                    todayDayCode = todayDayCode
                )
                if (reconciledStreak != freshChild.currentStreakDays || updatedDateKeys != freshChild.completedDateKeys) {
                    dao.upsertChild(
                        freshChild.copy(
                            currentStreakDays = reconciledStreak,
                            weekCompletedDays = updatedWeekDays,
                            completedDateKeys = updatedDateKeys,
                            updatedAtEpochMs = now
                        ).toEntity()
                    )
                }
            }
        }
        capResult
    }

    suspend fun verifyOrFlagStandard(
        standard: DailyStandard,
        completedToday: Boolean,
        verifiedByParent: Boolean,
        flaggedNote: String
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val todayIso = RolloverCalculator.formatIsoDateKey(now)
        val trimmedFlag = flaggedNote.trim()
        database.withTransaction {
            val fresh = dao.getStandardById(standard.id)?.toDomain() ?: standard
            val nextUpdatedAt = nextMonotonicUpdatedAt(fresh.updatedAtEpochMs, now, "verifyOrFlag:${fresh.id}")
            val clearsAuditFailure = completedToday && verifiedByParent && trimmedFlag.isBlank() && fresh.isAuditFailed
            dao.upsertStandard(
                fresh.copy(
                    inProgressToday = false,
                    completedToday = completedToday,
                    verifiedByParent = verifiedByParent,
                    flaggedNote = trimmedFlag,
                    auditStatus = if (clearsAuditFailure) AuditStatus.OVERRIDDEN_APPROVED.name else fresh.auditStatus,
                    progressDateKey = todayIso,
                    updatedAtEpochMs = nextUpdatedAt
                ).toEntity()
            )
            if (clearsAuditFailure && fresh.childId.isNotBlank()) {
                val child = dao.getChildById(fresh.childId)?.toDomain()
                if (child != null && child.isAuditBlockedOn(todayIso)) {
                    val hasOtherFailedStd = dao.getAllStandards()
                        .map { it.toDomain() }
                        .any {
                            it.childId == fresh.childId &&
                                it.id != fresh.id &&
                                it.isAuditFailed &&
                                (it.auditDateKey.isBlank() || it.auditDateKey == todayIso)
                        }
                    val hasOtherFailedChore = dao.getAllChores()
                        .map { it.toDomain() }
                        .any {
                            (it.claimedByChildId == fresh.childId || (it.claimedByChildId.isBlank() && it.assignedChildId == fresh.childId)) &&
                                it.isAuditFailed &&
                                (it.auditDateKey.isBlank() || it.auditDateKey == todayIso)
                        }
                    if (!hasOtherFailedStd && !hasOtherFailedChore) {
                        dao.upsertChild(
                            child.copy(
                                auditBlockedDateKey = "",
                                auditBlockedReason = "",
                                auditBlockedItemId = "",
                                updatedAtEpochMs = nextMonotonicUpdatedAt(child.updatedAtEpochMs, now, "verifyClearBlock:${child.id}")
                            ).toEntity()
                        )
                    }
                }
            }
            Log.d(
                STANDARDS_TAG,
                "verifyOrFlagStandard id=${fresh.id} title=\"${fresh.title}\" done=$completedToday verified=$verifiedByParent date=$todayIso clearedAudit=$clearsAuditFailure prevTs=${fresh.updatedAtEpochMs} nextTs=$nextUpdatedAt"
            )
            Unit
        }
    }.onFailure { err ->
        Log.e(STANDARDS_TAG, "verifyOrFlagStandard failed id=${standard.id} title=\"${standard.title}\"", err)
    }

    suspend fun saveStandard(
        standardId: String?,
        childId: String,
        title: String,
        description: String,
        period: StandardPeriod,
        steps: List<String>,
        schoolOnly: Boolean,
        sharedTeam: Boolean,
        rewardPence: Long,
        sortOrder: Long,
        activeDaysMask: Int = WeekdayScheduleMask.ALL_DAYS,
        requiresPhotoProof: Boolean = false
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val existing = standardId?.let { dao.getStandardById(it)?.toDomain() }
        val entity = (existing ?: DailyStandard(
            id = newId("std"),
            childId = childId,
            createdAtEpochMs = now
        )).copy(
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
            requiresPhotoProof = requiresPhotoProof,
            updatedAtEpochMs = existing?.let { nextMonotonicUpdatedAt(it.updatedAtEpochMs, now, "saveStandard:${it.id}") } ?: now
        )
        dao.upsertStandard(entity.toEntity())
    }

    suspend fun deleteStandard(standardId: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.deleteStandardById(standardId)
            recordTombstone(SyncEntityType.STANDARD, standardId, now)
        }
    }

    // --- CHORES & WORKFLOW ---

    suspend fun updateChoreStatus(
        choreId: String,
        status: ChoreStatus,
        claimedByChildId: String
    ): Result<Unit> = runCatching {
        val existing = dao.getChoreById(choreId)?.toDomain()
            ?: throw IllegalStateException("Chore not found.")
        val now = System.currentTimeMillis()
        dao.upsertChore(
            existing.copy(
                status = status.name,
                claimedByChildId = claimedByChildId,
                rejectedReason = if (status == ChoreStatus.AVAILABLE || status == ChoreStatus.AWAITING_APPROVAL) "" else existing.rejectedReason,
                hasBeforePhoto = if (status == ChoreStatus.AVAILABLE) false else existing.hasBeforePhoto,
                hasAfterPhoto = if (status == ChoreStatus.AVAILABLE) false else existing.hasAfterPhoto,
                timerStartedEpochMs = if (status == ChoreStatus.AVAILABLE || status == ChoreStatus.AWAITING_APPROVAL) 0L else existing.timerStartedEpochMs,
                timerRemainingSeconds = if (status == ChoreStatus.AVAILABLE) 0L else existing.timerRemainingSeconds,
                updatedAtEpochMs = nextMonotonicUpdatedAt(existing.updatedAtEpochMs, now, "updateChoreStatus:${existing.id}")
            ).toEntity()
        )
    }

    // --- CHORE FOCUS TIMER ---

    suspend fun startChoreTimer(choreId: String, nowMs: Long = System.currentTimeMillis()): Result<Unit> = runCatching {
        val existing = dao.getChoreById(choreId)?.toDomain() ?: return@runCatching
        if (existing.isTimerRunning) return@runCatching
        val seedSeconds = if (existing.timerRemainingSeconds > 0L) {
            existing.timerRemainingSeconds
        } else {
            existing.totalTimerDurationSeconds()
        }
        dao.upsertChore(
            existing.copy(
                status = if (existing.statusEnum == ChoreStatus.CLAIMED) ChoreStatus.IN_PROGRESS.name else existing.status,
                timerStartedEpochMs = nowMs,
                timerRemainingSeconds = seedSeconds,
                updatedAtEpochMs = nextMonotonicUpdatedAt(existing.updatedAtEpochMs, nowMs, "startChoreTimer:${existing.id}")
            ).toEntity()
        )
    }

    suspend fun pauseChoreTimer(choreId: String, nowMs: Long = System.currentTimeMillis()): Result<Unit> = runCatching {
        val existing = dao.getChoreById(choreId)?.toDomain() ?: return@runCatching
        val remaining = existing.effectiveTimerRemainingSeconds(nowMs)
        dao.upsertChore(
            existing.copy(
                timerStartedEpochMs = 0L,
                timerRemainingSeconds = remaining,
                updatedAtEpochMs = nextMonotonicUpdatedAt(existing.updatedAtEpochMs, nowMs, "pauseChoreTimer:${existing.id}")
            ).toEntity()
        )
    }

    suspend fun resetChoreTimer(choreId: String): Result<Unit> = runCatching {
        val existing = dao.getChoreById(choreId)?.toDomain() ?: return@runCatching
        val now = System.currentTimeMillis()
        dao.upsertChore(
            existing.copy(
                timerStartedEpochMs = 0L,
                timerRemainingSeconds = existing.totalTimerDurationSeconds(),
                updatedAtEpochMs = nextMonotonicUpdatedAt(existing.updatedAtEpochMs, now, "resetChoreTimer:${existing.id}")
            ).toEntity()
        )
    }

    suspend fun setChorePhotoFlag(choreId: String, isBefore: Boolean, attached: Boolean): Result<Unit> = runCatching {
        val existing = dao.getChoreById(choreId)?.toDomain()
            ?: throw IllegalStateException("Chore not found.")
        val now = System.currentTimeMillis()
        dao.upsertChore(
            existing.copy(
                hasBeforePhoto = if (isBefore) attached else existing.hasBeforePhoto,
                hasAfterPhoto = if (!isBefore) attached else existing.hasAfterPhoto,
                updatedAtEpochMs = nextMonotonicUpdatedAt(existing.updatedAtEpochMs, now, "setChorePhoto:${existing.id}")
            ).toEntity()
        )
    }

    suspend fun sendBackChore(chore: ChoreJob, reason: String): Result<Unit> = runCatching {
        val existing = dao.getChoreById(chore.id)?.toDomain() ?: chore
        val now = System.currentTimeMillis()
        dao.upsertChore(
            existing.copy(
                status = ChoreStatus.IN_PROGRESS.name,
                rejectedReason = reason.trim().ifBlank { "Please double-check and tidy up a bit more." },
                updatedAtEpochMs = nextMonotonicUpdatedAt(existing.updatedAtEpochMs, now, "sendBackChore:${existing.id}")
            ).toEntity()
        )
    }

    suspend fun unlockChoreCooldown(choreId: String): Result<Unit> = runCatching {
        val existing = dao.getChoreById(choreId)?.toDomain() ?: return@runCatching
        val now = System.currentTimeMillis()
        dao.upsertChore(
            existing.copy(
                cooldownUntilEpochMs = 0L,
                status = ChoreStatus.AVAILABLE.name,
                updatedAtEpochMs = nextMonotonicUpdatedAt(existing.updatedAtEpochMs, now, "unlockChore:${existing.id}")
            ).toEntity()
        )
    }

    suspend fun approveChoreAndPayChild(
        chore: ChoreJob,
        child: ChildProfile,
        reopenIfRecurring: Boolean,
        excellentBonus: Boolean,
        settings: FamilySettings
    ): Result<CapApplicationResult> = runCatching {
        val now = System.currentTimeMillis()
        var capResult = CapApplicationResult(0L, 0L, child.weeklyEarnedPence, false)

        database.withTransaction {
            val freshChild = dao.getChildById(child.id)?.toDomain() ?: child
            val freshChore = dao.getChoreById(chore.id)?.toDomain() ?: chore
            val submissionKey = "${freshChore.updatedAtEpochMs}_${freshChild.id}"
            val deterministicTxId = LedgerTransactionIds.choreApproval(freshChore.id, submissionKey)
            val isNotPendingApproval = freshChore.statusEnum == ChoreStatus.APPROVED ||
                (freshChore.statusEnum == ChoreStatus.AVAILABLE && freshChore.claimedByChildId.isBlank())
            if (isNotPendingApproval) {
                capResult = CapApplicationResult(0L, 0L, freshChild.weeklyEarnedPence, false)
                return@withTransaction
            }
            val alreadyPaid = dao.getTransactionById(deterministicTxId) != null

            val baseMoney = if (freshChore.rewardTypeEnum == ChoreRewardType.POINTS) 0L else freshChore.rewardPence
            val rawMoney = if (excellentBonus && baseMoney > 0L) (baseMoney * 125L) / 100L else baseMoney

            capResult = if (alreadyPaid) {
                CapApplicationResult(0L, 0L, freshChild.weeklyEarnedPence, false)
            } else {
                TidyPayEconomics.applyWeeklyCap(
                    rawAwardPence = rawMoney,
                    currentWeeklyEarnedPence = freshChild.weeklyEarnedPence,
                    weeklyBudgetPence = settings.weeklyBudgetPence
                )
            }

            // Reconcile points cleanly using FamilySettings.pointsPerPound
            val pointsDelta = if (alreadyPaid) {
                0L
            } else {
                when (freshChore.rewardTypeEnum) {
                    ChoreRewardType.MONEY -> TidyPayEconomics.penceToPoints(capResult.awardedPence, settings.pointsPerPound)
                    ChoreRewardType.POINTS -> {
                        val basePts = freshChore.rewardPoints.coerceAtLeast(0L)
                        if (excellentBonus) (basePts * 125L) / 100L else basePts
                    }
                    ChoreRewardType.BOTH -> {
                        val basePts = freshChore.rewardPoints.coerceAtLeast(
                            TidyPayEconomics.penceToPoints(capResult.awardedPence, settings.pointsPerPound)
                        )
                        if (excellentBonus) (basePts * 125L) / 100L else basePts
                    }
                }
            }

            val bonusScreenMins = freshChore.screenTimeMinutes.coerceIn(0L, ScreenTimeBankEngine.MAX_BANK_MINUTES)
            if (!alreadyPaid) {
                val nextWeekly = capResult.newWeeklyEarnedPence
                val nextBest = maxOf(freshChild.personalBestPence, nextWeekly)

                val split = BucketSplitCalculator.splitEarnings(
                    amountPence = capResult.awardedPence,
                    spendPct = settings.spendSplitPct,
                    savePct = settings.saveSplitPct,
                    givePct = settings.giveSplitPct
                )
                val allTxs = dao.getAllTransactions().map { it.toDomain() }
                val nextScreenBank = (freshChild.screenTimeBankMinutes + bonusScreenMins)
                    .coerceAtMost(ScreenTimeBankEngine.MAX_BANK_MINUTES)
                val candidateChild = freshChild.copy(
                    balancePence = freshChild.balancePence + split.spendPence,
                    savedGoalPence = freshChild.savedGoalPence + split.savePence,
                    giveBalancePence = freshChild.giveBalancePence + split.givePence,
                    pointsBalance = freshChild.pointsBalance + pointsDelta,
                    weeklyEarnedPence = nextWeekly,
                    personalBestPence = nextBest,
                    excellentCount = if (excellentBonus) freshChild.excellentCount + 1L else freshChild.excellentCount,
                    screenTimeBankMinutes = nextScreenBank,
                    updatedAtEpochMs = now
                )
                val earnedBadges = BadgeEvaluator.evaluateEarnedBadgeIds(
                    child = candidateChild,
                    transactions = allTxs
                )
                dao.upsertChild(candidateChild.copy(earnedBadgeIds = earnedBadges).toEntity())
            }

            val shouldReopen = reopenIfRecurring && freshChore.scheduleTypeEnum != ChoreScheduleType.ONE_TIME
            val cooldownMs = if (freshChore.cooldownHours > 0L) now + freshChore.cooldownHours * 3_600_000L else 0L
            val rotationAdvance = if (!alreadyPaid && shouldReopen && freshChore.isRotating) {
                val validIds = dao.getAllChildren().map { it.id }.toSet()
                ChoreRotationEngine.advanceChoreTurn(freshChore, validIds)
            } else {
                null
            }

            dao.upsertChore(
                freshChore.copy(
                    status = if (shouldReopen) ChoreStatus.AVAILABLE.name else ChoreStatus.APPROVED.name,
                    claimedByChildId = if (shouldReopen) "" else freshChore.claimedByChildId,
                    cooldownUntilEpochMs = if (shouldReopen) cooldownMs else 0L,
                    lastApprovedBy = "Parent",
                    rejectedReason = "",
                    hasBeforePhoto = if (shouldReopen) false else freshChore.hasBeforePhoto,
                    hasAfterPhoto = if (shouldReopen) false else freshChore.hasAfterPhoto,
                    qualityBonusAwarded = excellentBonus,
                    timerStartedEpochMs = 0L,
                    timerRemainingSeconds = 0L,
                    rotationChildIds = rotationAdvance?.nextRotationChildIds ?: freshChore.rotationChildIds,
                    rotationCursor = rotationAdvance?.nextCursor ?: freshChore.rotationCursor,
                    assignedChildId = rotationAdvance?.nextAssignedChildId ?: freshChore.assignedChildId,
                    updatedAtEpochMs = nextMonotonicUpdatedAt(freshChore.updatedAtEpochMs, now, "approveChore:${freshChore.id}")
                ).toEntity()
            )

            if (!alreadyPaid) {
                val txTitle = buildString {
                    append(freshChore.title)
                    if (excellentBonus) append(" (Excellent +25%)")
                    if (bonusScreenMins > 0L) append(" + ${ScreenTimeBankEngine.formatMinutesLabel(bonusScreenMins)} screen time")
                    if (capResult.hitWeeklyCap) append(" · Cap applied")
                }

                dao.upsertTransaction(
                    WalletTransaction(
                        id = deterministicTxId,
                        childId = freshChild.id,
                        childName = freshChild.name,
                        title = txTitle,
                        type = if (excellentBonus) TransactionType.EARN_BONUS.name else TransactionType.EARN_CHORE.name,
                        amountPence = capResult.awardedPence,
                        pointsDelta = pointsDelta,
                        status = TransactionStatus.COMPLETED.name,
                        screenTimeMinutes = bonusScreenMins,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    ).toEntity()
                )
            }
        }
        capResult
    }

    internal fun choreApprovalPeriodKey(chore: ChoreJob, nowMs: Long): String = when (chore.scheduleTypeEnum) {
        ChoreScheduleType.ONE_TIME -> "once"
        ChoreScheduleType.DAILY -> RolloverCalculator.formatIsoDateKey(nowMs)
        ChoreScheduleType.WEEKLY -> RolloverCalculator.formatIsoWeekKey(nowMs)
    }

    suspend fun saveChore(
        choreId: String?,
        title: String,
        description: String,
        category: ChoreCategory,
        rewardPence: Long,
        rewardPoints: Long,
        rewardType: ChoreRewardType,
        durationMins: Long,
        capLabel: String,
        scheduleType: ChoreScheduleType,
        dueDateEpochMs: Long,
        assignedChildId: String,
        steps: List<String>,
        cooldownHours: Long,
        pointsPerPound: Long,
        rotationChildIds: List<String> = emptyList(),
        screenTimeMinutes: Long = 0L,
        activeDaysMask: Int = WeekdayScheduleMask.ALL_DAYS,
        requiresPhotoProof: Boolean = false
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val existing = choreId?.let { dao.getChoreById(it)?.toDomain() }
        val safePence = rewardPence.coerceAtLeast(0L)
        val alignedPoints = when (rewardType) {
            ChoreRewardType.MONEY -> TidyPayEconomics.penceToPoints(safePence, pointsPerPound)
            ChoreRewardType.POINTS -> rewardPoints.coerceAtLeast(1L)
            ChoreRewardType.BOTH -> rewardPoints.coerceAtLeast(TidyPayEconomics.penceToPoints(safePence, pointsPerPound))
        }
        val cleanRotation = rotationChildIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val effectiveRotation = if (cleanRotation.size >= 2) cleanRotation else emptyList()
        val effectiveCursor = if (effectiveRotation.isNotEmpty()) {
            val prevAssigned = existing?.assignedChildId.orEmpty()
            val preservedIdx = effectiveRotation.indexOf(prevAssigned)
            if (preservedIdx >= 0) preservedIdx else 0
        } else {
            0
        }
        val effectiveAssignedId = if (effectiveRotation.isNotEmpty()) {
            effectiveRotation[effectiveCursor]
        } else {
            assignedChildId
        }
        val entity = (existing ?: ChoreJob(
            id = newId("chore"),
            status = ChoreStatus.AVAILABLE.name,
            createdAtEpochMs = now
        )).copy(
            title = title.trim(),
            description = description.trim(),
            category = category.name,
            rewardPence = safePence,
            rewardPoints = alignedPoints,
            rewardType = rewardType.name,
            durationMins = durationMins.coerceIn(1L, 480L),
            capLabel = capLabel.trim(),
            scheduleType = scheduleType.name,
            dueDateEpochMs = dueDateEpochMs,
            assignedChildId = effectiveAssignedId,
            rotationChildIds = effectiveRotation,
            rotationCursor = effectiveCursor,
            screenTimeMinutes = screenTimeMinutes.coerceIn(0L, ScreenTimeBankEngine.MAX_BANK_MINUTES),
            steps = steps.filter { it.isNotBlank() },
            cooldownHours = cooldownHours.coerceAtLeast(0L),
            activeDaysMask = WeekdayScheduleMask.normalize(activeDaysMask),
            requiresPhotoProof = requiresPhotoProof,
            updatedAtEpochMs = now
        )
        dao.upsertChore(entity.toEntity())
    }

    suspend fun deleteChore(choreId: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.deleteChoreById(choreId)
            recordTombstone(SyncEntityType.CHORE, choreId, now)
        }
    }

    // --- REWARDS, WALLET, VAULT & CASHOUT ---

    suspend fun redeemReward(
        child: ChildProfile,
        reward: RewardItem,
        pointsPerPound: Long
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val freshChild = dao.getChildById(child.id)?.toDomain() ?: child
            require(!freshChild.isAuditBlockedOn(RolloverCalculator.formatIsoDateKey(now))) {
                "Today's unlock is paused after a failed parent audit. Ask a parent to review in Admin HQ."
            }
            require(!freshChild.isRewardsLockedByGrounded(now)) {
                "${com.example.TidyTerms.TERM_REWARDS} are paused while grounded."
            }
            require(freshChild.balancePence >= reward.costPence) { "Insufficient ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE_LOWER}." }
            val ptsCost = TidyPayEconomics.penceToPoints(reward.costPence, pointsPerPound)
            val creditedScreenMins = ScreenTimeBankEngine.resolveRewardBankMinutes(reward)
            val nextBank = (freshChild.screenTimeBankMinutes + creditedScreenMins)
                .coerceAtMost(ScreenTimeBankEngine.MAX_BANK_MINUTES)
            dao.upsertChild(
                freshChild.copy(
                    balancePence = (freshChild.balancePence - reward.costPence).coerceAtLeast(0L),
                    pointsBalance = (freshChild.pointsBalance - ptsCost).coerceAtLeast(0L),
                    screenTimeBankMinutes = nextBank,
                    updatedAtEpochMs = now
                ).toEntity()
            )
            dao.upsertTransaction(
                WalletTransaction(
                    id = newId("tx"),
                    childId = freshChild.id,
                    childName = freshChild.name,
                    title = if (creditedScreenMins > 0L) {
                        "${reward.title} (+${ScreenTimeBankEngine.formatMinutesLabel(creditedScreenMins)} banked)"
                    } else {
                        reward.title
                    },
                    type = TransactionType.REDEEM_REWARD.name,
                    amountPence = -reward.costPence,
                    pointsDelta = -ptsCost,
                    status = TransactionStatus.PENDING_FULFILLMENT.name,
                    rewardId = reward.id,
                    screenTimeMinutes = creditedScreenMins,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                ).toEntity()
            )
        }
    }

    suspend fun requestCashoutOrVoucher(
        child: ChildProfile,
        label: String,
        amountPence: Long,
        pointsPerPound: Long
    ): Result<Unit> = runCatching {
        require(amountPence > 0L) { "Please enter a valid amount." }
        val now = System.currentTimeMillis()
        database.withTransaction {
            val freshChild = dao.getChildById(child.id)?.toDomain() ?: child
            require(!freshChild.isAuditBlockedOn(RolloverCalculator.formatIsoDateKey(now))) {
                "Today's unlock is paused after a failed parent audit. Ask a parent to review in Admin HQ."
            }
            require(freshChild.balancePence >= amountPence) { "Amount exceeds ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE_LOWER}." }
            val ptsCost = TidyPayEconomics.penceToPoints(amountPence, pointsPerPound)
            dao.upsertChild(
                freshChild.copy(
                    balancePence = (freshChild.balancePence - amountPence).coerceAtLeast(0L),
                    pointsBalance = (freshChild.pointsBalance - ptsCost).coerceAtLeast(0L),
                    updatedAtEpochMs = now
                ).toEntity()
            )
            dao.upsertTransaction(
                WalletTransaction(
                    id = newId("tx"),
                    childId = freshChild.id,
                    childName = freshChild.name,
                    title = label.trim().ifBlank { "Cashout Request" },
                    type = TransactionType.CASHOUT_REQUEST.name,
                    amountPence = -amountPence,
                    pointsDelta = -ptsCost,
                    status = TransactionStatus.PENDING_FULFILLMENT.name,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                ).toEntity()
            )
        }
    }

    suspend fun transferSavingsVault(
        child: ChildProfile,
        deltaToVaultPence: Long,
        settings: FamilySettings? = null,
        isCloudChildDevice: Boolean = false
    ): Result<Long> = runCatching {
        if (isCloudChildDevice && deltaToVaultPence < 0L) {
            throw IllegalArgumentException("Ask a parent in Admin HQ to move money out of your Savings Vault.")
        }
        val now = System.currentTimeMillis()
        var matchBonusPence = 0L
        database.withTransaction {
            val freshChild = dao.getChildById(child.id)?.toDomain() ?: child
            if (deltaToVaultPence > 0L) {
                require(freshChild.balancePence >= deltaToVaultPence) { "Not enough ${com.example.TidyTerms.TERM_AVAILABLE_BALANCE_LOWER} to lock." }
            } else if (deltaToVaultPence < 0L) {
                require(freshChild.savedGoalPence >= -deltaToVaultPence) { "Not enough in Savings Vault." }
            } else {
                return@withTransaction
            }

            val allTxs = dao.getAllTransactions().map { it.toDomain() }

            // On cloud-linked child devices, the parent device authoritatively mints the
            // deterministic PARENT_MATCH transaction when settling the VAULT_TRANSFER.
            // Prevent Save -> Unlock -> Save infinite matching by netting out recent withdrawals.
            if (!isCloudChildDevice && deltaToVaultPence > 0L && settings != null && settings.parentMatchPercent > 0) {
                val windowStartMs = now - 30L * 24L * 60L * 60L * 1000L
                var unmatchedWithdrawalDebtPence = 0L
                allTxs
                    .filter {
                        it.childId == freshChild.id &&
                            it.typeEnum == TransactionType.VAULT_TRANSFER &&
                            it.createdAtEpochMs >= windowStartMs
                    }
                    .sortedBy { it.createdAtEpochMs }
                    .forEach { tx ->
                        if (tx.amountPence > 0L) {
                            unmatchedWithdrawalDebtPence += tx.amountPence
                        } else if (tx.amountPence < 0L) {
                            unmatchedWithdrawalDebtPence = (unmatchedWithdrawalDebtPence - (-tx.amountPence)).coerceAtLeast(0L)
                        }
                    }
                val matchEligibleDepositPence = (deltaToVaultPence - unmatchedWithdrawalDebtPence).coerceAtLeast(0L)
                if (matchEligibleDepositPence > 0L) {
                    matchBonusPence = BucketSplitCalculator.computeParentMatchPence(
                        depositPence = matchEligibleDepositPence,
                        matchPercent = settings.parentMatchPercent
                    )
                }
            }

            val candidateChild = freshChild.copy(
                balancePence = (freshChild.balancePence - deltaToVaultPence).coerceAtLeast(0L),
                savedGoalPence = (freshChild.savedGoalPence + deltaToVaultPence + matchBonusPence).coerceAtLeast(0L),
                updatedAtEpochMs = now
            )
            val earnedBadges = BadgeEvaluator.evaluateEarnedBadgeIds(child = candidateChild, transactions = allTxs)
            dao.upsertChild(candidateChild.copy(earnedBadgeIds = earnedBadges).toEntity())

            dao.upsertTransaction(
                WalletTransaction(
                    id = newId("tx"),
                    childId = freshChild.id,
                    childName = freshChild.name,
                    title = if (deltaToVaultPence > 0L) "Moved to Savings Vault" else "Moved from Savings Vault",
                    type = TransactionType.VAULT_TRANSFER.name,
                    amountPence = -deltaToVaultPence,
                    pointsDelta = 0L,
                    status = TransactionStatus.COMPLETED.name,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                ).toEntity()
            )
            if (matchBonusPence > 0L) {
                dao.upsertTransaction(
                    WalletTransaction(
                        id = newId("tx"),
                        childId = freshChild.id,
                        childName = freshChild.name,
                        title = "Parent Match Bonus (+${settings?.parentMatchPercent ?: 0}%)",
                        type = TransactionType.PARENT_MATCH.name,
                        amountPence = matchBonusPence,
                        pointsDelta = 0L,
                        status = TransactionStatus.COMPLETED.name,
                        createdAtEpochMs = now + 1L,
                        updatedAtEpochMs = now + 1L
                    ).toEntity()
                )
            }
        }
        matchBonusPence
    }

    suspend fun donateFromGiveJar(
        child: ChildProfile,
        causeLabel: String,
        amountPence: Long
    ): Result<Unit> = runCatching {
        require(amountPence > 0L) { "Please enter an amount greater than zero." }
        val cleanCause = causeLabel.trim().ifBlank { "Community Donation" }
        val now = System.currentTimeMillis()
        database.withTransaction {
            val freshChild = dao.getChildById(child.id)?.toDomain() ?: child
            require(freshChild.giveBalancePence >= amountPence) { "Not enough in your Give Jar yet." }
            val allTxs = dao.getAllTransactions().map { it.toDomain() }
            val candidateChild = freshChild.copy(
                giveBalancePence = (freshChild.giveBalancePence - amountPence).coerceAtLeast(0L),
                totalDonatedPence = freshChild.totalDonatedPence + amountPence,
                updatedAtEpochMs = now
            )
            val earnedBadges = BadgeEvaluator.evaluateEarnedBadgeIds(child = candidateChild, transactions = allTxs)
            dao.upsertChild(candidateChild.copy(earnedBadgeIds = earnedBadges).toEntity())
            dao.upsertTransaction(
                WalletTransaction(
                    id = newId("tx"),
                    childId = freshChild.id,
                    childName = freshChild.name,
                    title = "Give Jar: $cleanCause",
                    type = TransactionType.CHARITY_GIFT.name,
                    amountPence = -amountPence,
                    pointsDelta = 0L,
                    status = TransactionStatus.COMPLETED.name,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                ).toEntity()
            )
        }
    }

    suspend fun updateSavingsGoal(childId: String, goalName: String, targetPence: Long): Result<Unit> = runCatching {
        val fresh = dao.getChildById(childId)?.toDomain() ?: return@runCatching
        dao.upsertChild(
            fresh.copy(
                savingsGoalName = goalName.trim(),
                savingsGoalTargetPence = targetPence.coerceAtLeast(100L),
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun updateRedemptionStatus(
        tx: WalletTransaction,
        child: ChildProfile?,
        fulfill: Boolean
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val freshTx = dao.getTransactionById(tx.id)?.toDomain() ?: return@withTransaction
            if (freshTx.statusEnum != TransactionStatus.PENDING_FULFILLMENT) {
                return@withTransaction
            }
            val nextStatus = if (fulfill) TransactionStatus.FULFILLED else TransactionStatus.REFUNDED
            dao.upsertTransaction(
                freshTx.copy(status = nextStatus.name, updatedAtEpochMs = now).toEntity()
            )
            if (!fulfill) {
                val targetChildId = child?.id?.takeIf { it.isNotBlank() } ?: freshTx.childId
                val freshChild = dao.getChildById(targetChildId)?.toDomain() ?: child
                if (freshChild != null) {
                    val refundPence = (-freshTx.amountPence).coerceAtLeast(0L)
                    val refundPoints = (-freshTx.pointsDelta).coerceAtLeast(0L)
                    val clawbackScreenMins = freshTx.screenTimeMinutes.coerceAtLeast(0L)
                    dao.upsertChild(
                        freshChild.copy(
                            balancePence = freshChild.balancePence + refundPence,
                            pointsBalance = freshChild.pointsBalance + refundPoints,
                            screenTimeBankMinutes = (freshChild.screenTimeBankMinutes - clawbackScreenMins).coerceAtLeast(0L),
                            updatedAtEpochMs = now
                        ).toEntity()
                    )
                }
            }
        }
    }

    suspend fun saveReward(
        rewardId: String?,
        title: String,
        description: String,
        category: RewardCategory,
        costPence: Long,
        iconKey: String,
        pointsPerPound: Long,
        screenTimeMinutes: Long = 0L
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val safeCost = costPence.coerceAtLeast(0L)
        dao.upsertReward(
            RewardItem(
                id = rewardId ?: newId("reward"),
                title = title.trim(),
                description = description.trim(),
                category = category.name,
                costPence = safeCost,
                costPoints = TidyPayEconomics.penceToPoints(safeCost, pointsPerPound),
                iconKey = iconKey,
                active = true,
                screenTimeMinutes = screenTimeMinutes.coerceIn(0L, ScreenTimeBankEngine.MAX_BANK_MINUTES),
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ).toEntity()
        )
    }

    suspend fun deleteReward(rewardId: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.deleteRewardById(rewardId)
            recordTombstone(SyncEntityType.REWARD, rewardId, now)
        }
    }

    // --- SPOT CHECKS, ISSUES, BEHAVIOUR & PAYDAY ---

    suspend fun requestSpotCheck(child: ChildProfile, room: String, note: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        dao.upsertSpotCheck(
            SpotCheckItem(
                id = newId("spot"),
                childId = child.id,
                childName = child.name,
                room = room.trim().ifBlank { "Bedroom" },
                status = SpotCheckStatus.REQUESTED.name,
                note = note.trim(),
                photoCount = 0L,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ).toEntity()
        )
    }

    suspend fun submitSpotCheck(spotId: String, photoCount: Long): Result<Unit> = runCatching {
        val existing = dao.getSpotCheckById(spotId)?.toDomain() ?: return@runCatching
        dao.upsertSpotCheck(
            existing.copy(
                status = SpotCheckStatus.SUBMITTED.name,
                photoCount = photoCount.coerceAtLeast(0L),
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun reviewSpotCheck(spot: SpotCheckItem, passed: Boolean, note: String): Result<Unit> = runCatching {
        val existing = dao.getSpotCheckById(spot.id)?.toDomain() ?: spot
        dao.upsertSpotCheck(
            existing.copy(
                status = if (passed) SpotCheckStatus.PASSED.name else SpotCheckStatus.REQUESTED.name,
                note = if (passed) "" else note.trim().ifBlank { "Please tidy up a little more and retake the photo." },
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun cancelSpotCheck(spotId: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.deleteSpotCheckById(spotId)
            recordTombstone(SyncEntityType.SPOT_CHECK, spotId, now)
        }
    }

    suspend fun logIssue(
        child: ChildProfile,
        title: String,
        notes: String,
        deductionPence: Long,
        pointsPerPound: Long
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val safeDeduct = deductionPence.coerceAtLeast(0L)
        database.withTransaction {
            val freshChild = dao.getChildById(child.id)?.toDomain() ?: child
            val appliedDeduct = safeDeduct.coerceAtMost(freshChild.balancePence)
            val ptsDeduct = TidyPayEconomics.penceToPoints(appliedDeduct, pointsPerPound)

            dao.upsertIssue(
                IssueLogItem(
                    id = newId("issue"),
                    childId = freshChild.id,
                    childName = freshChild.name,
                    title = title.trim(),
                    notes = notes.trim(),
                    deductionPence = appliedDeduct,
                    appealStatus = AppealStatus.NONE.name,
                    appealNote = "",
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                ).toEntity()
            )

            if (appliedDeduct > 0L) {
                dao.upsertChild(
                    freshChild.copy(
                        balancePence = (freshChild.balancePence - appliedDeduct).coerceAtLeast(0L),
                        pointsBalance = (freshChild.pointsBalance - ptsDeduct).coerceAtLeast(0L),
                        updatedAtEpochMs = now
                    ).toEntity()
                )
                dao.upsertTransaction(
                    WalletTransaction(
                        id = newId("tx"),
                        childId = freshChild.id,
                        childName = freshChild.name,
                        title = title.trim(),
                        type = TransactionType.BEHAVIOR_DEDUCTION.name,
                        amountPence = -appliedDeduct,
                        pointsDelta = -ptsDeduct,
                        status = TransactionStatus.COMPLETED.name,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    ).toEntity()
                )
            }
        }
    }

    suspend fun submitIssueAppeal(issueId: String, appealNote: String): Result<Unit> = runCatching {
        val existing = dao.getIssueById(issueId)?.toDomain() ?: return@runCatching
        dao.upsertIssue(
            existing.copy(
                appealStatus = AppealStatus.APPEALED.name,
                appealNote = appealNote.trim(),
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun resolveIssueAppeal(
        issue: IssueLogItem,
        child: ChildProfile?,
        upholdAndRestore: Boolean,
        pointsPerPound: Long
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.upsertIssue(
                issue.copy(appealStatus = AppealStatus.RESOLVED.name, updatedAtEpochMs = now).toEntity()
            )
            if (upholdAndRestore && child != null && issue.deductionPence > 0L) {
                val freshChild = dao.getChildById(child.id)?.toDomain() ?: child
                val restoredPts = TidyPayEconomics.penceToPoints(issue.deductionPence, pointsPerPound)
                dao.upsertChild(
                    freshChild.copy(
                        balancePence = freshChild.balancePence + issue.deductionPence,
                        pointsBalance = freshChild.pointsBalance + restoredPts,
                        updatedAtEpochMs = now
                    ).toEntity()
                )
                dao.upsertTransaction(
                    WalletTransaction(
                        id = newId("tx"),
                        childId = freshChild.id,
                        childName = freshChild.name,
                        title = "Appeal Upheld: ${issue.title}",
                        type = TransactionType.ADJUSTMENT.name,
                        amountPence = issue.deductionPence,
                        pointsDelta = restoredPts,
                        status = TransactionStatus.COMPLETED.name,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    ).toEntity()
                )
            }
        }
    }

    suspend fun applyBehaviorAdjustment(
        child: ChildProfile,
        label: String,
        amountPence: Long,
        settings: FamilySettings
    ): Result<Long> = runCatching {
        val now = System.currentTimeMillis()
        var actualDelta = 0L

        database.withTransaction {
            val freshChild = dao.getChildById(child.id)?.toDomain() ?: child
            if (amountPence >= 0L) {
                val capRes = TidyPayEconomics.applyWeeklyCap(
                    rawAwardPence = amountPence,
                    currentWeeklyEarnedPence = freshChild.weeklyEarnedPence,
                    weeklyBudgetPence = settings.weeklyBudgetPence
                )
                actualDelta = capRes.awardedPence
                val ptsDelta = TidyPayEconomics.penceToPoints(actualDelta, settings.pointsPerPound)
                dao.upsertChild(
                    freshChild.copy(
                        balancePence = freshChild.balancePence + actualDelta,
                        pointsBalance = freshChild.pointsBalance + ptsDelta,
                        weeklyEarnedPence = capRes.newWeeklyEarnedPence,
                        personalBestPence = maxOf(freshChild.personalBestPence, capRes.newWeeklyEarnedPence),
                        updatedAtEpochMs = now
                    ).toEntity()
                )
                if (actualDelta > 0L) {
                    dao.upsertTransaction(
                        WalletTransaction(
                            id = newId("tx"),
                            childId = freshChild.id,
                            childName = freshChild.name,
                            title = label.trim(),
                            type = TransactionType.BEHAVIOR_BONUS.name,
                            amountPence = actualDelta,
                            pointsDelta = ptsDelta,
                            status = TransactionStatus.COMPLETED.name,
                            createdAtEpochMs = now,
                            updatedAtEpochMs = now
                        ).toEntity()
                    )
                    dao.upsertNotice(
                        BehaviorNotice(
                            id = newId("notice"),
                            childId = freshChild.id,
                            label = label.trim(),
                            amountPence = actualDelta,
                            dismissed = false,
                            createdAtEpochMs = now,
                            updatedAtEpochMs = now
                        ).toEntity()
                    )
                }
            } else {
                val deduct = (-amountPence).coerceAtMost(freshChild.balancePence)
                actualDelta = -deduct
                val ptsDelta = -TidyPayEconomics.penceToPoints(deduct, settings.pointsPerPound)
                dao.upsertChild(
                    freshChild.copy(
                        balancePence = (freshChild.balancePence - deduct).coerceAtLeast(0L),
                        pointsBalance = (freshChild.pointsBalance + ptsDelta).coerceAtLeast(0L),
                        updatedAtEpochMs = now
                    ).toEntity()
                )
                if (deduct > 0L) {
                    dao.upsertTransaction(
                        WalletTransaction(
                            id = newId("tx"),
                            childId = freshChild.id,
                            childName = freshChild.name,
                            title = label.trim(),
                            type = TransactionType.BEHAVIOR_DEDUCTION.name,
                            amountPence = -deduct,
                            pointsDelta = ptsDelta,
                            status = TransactionStatus.COMPLETED.name,
                            createdAtEpochMs = now,
                            updatedAtEpochMs = now
                        ).toEntity()
                    )
                    dao.upsertNotice(
                        BehaviorNotice(
                            id = newId("notice"),
                            childId = freshChild.id,
                            label = label.trim(),
                            amountPence = -deduct,
                            dismissed = false,
                            createdAtEpochMs = now,
                            updatedAtEpochMs = now
                        ).toEntity()
                    )
                }
            }
        }
        actualDelta
    }

    suspend fun dismissNotice(noticeId: String): Result<Unit> = runCatching {
        dao.dismissNoticeById(noticeId, System.currentTimeMillis())
    }

    suspend fun addBehaviorPreset(label: String, amountPence: Long, positive: Boolean): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val signed = if (positive) kotlin.math.abs(amountPence) else -kotlin.math.abs(amountPence)
        dao.upsertBehaviorPreset(
            BehaviorPreset(
                id = newId("preset"),
                label = label.trim(),
                amountPence = signed,
                positive = positive,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ).toEntity()
        )
    }

    suspend fun deleteBehaviorPreset(presetId: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.deleteBehaviorPresetById(presetId)
            recordTombstone(SyncEntityType.BEHAVIOR_PRESET, presetId, now)
        }
    }

    private suspend fun hasActuallyCompletedStandardsToday(
        childId: String,
        todayDayCode: String,
        todayIso: String
    ): Boolean {
        val settings = dao.getSettings()?.toDomain() ?: FamilySettings()
        val dayContext = SchoolCalendarEvaluator.evaluateDate(
            isoDate = todayIso,
            regionId = settings.schoolCalendarRegionId,
            customInsetDates = settings.customInsetDates
        )
        val activeTodayStandards = dao.getAllStandards()
            .asSequence()
            .map { it.toDomain() }
            .filter { std ->
                std.childId == childId &&
                    (!dayContext.hideSchoolOnlyHabits || !std.schoolOnly) &&
                    WeekdayScheduleMask.isActiveOnDayCode(std.activeDaysMask, todayDayCode)
            }
            .toList()
        return activeTodayStandards.isNotEmpty() && activeTodayStandards.all { it.completedToday }
    }

    private suspend fun buildSickFreezeRevertedProfile(
        fresh: ChildProfile,
        todayDayCode: String,
        todayIso: String,
        nextExcusedKeys: List<String>,
        now: Long
    ): ChildProfile {
        val actuallyCompletedToday = hasActuallyCompletedStandardsToday(fresh.id, todayDayCode, todayIso)
        val nextWeekDays = if (actuallyCompletedToday) {
            if (fresh.weekCompletedDays.contains(todayDayCode)) fresh.weekCompletedDays else fresh.weekCompletedDays + todayDayCode
        } else {
            fresh.weekCompletedDays.filterNot { it == todayDayCode }
        }
        val nextCompletedDates = if (actuallyCompletedToday) {
            RolloverCalculator.appendCompletedDateKey(fresh.completedDateKeys, todayIso)
        } else {
            fresh.completedDateKeys.filterNot { it == todayIso }
        }
        val recalculatedStreak = TidyPayEconomics.effectiveStreakDays(
            child = fresh.copy(
                currentStreakDays = 0L,
                excusedToday = false,
                sickFreezeUntilIsoDate = "",
                excusedDateKeys = nextExcusedKeys,
                weekCompletedDays = nextWeekDays,
                completedDateKeys = nextCompletedDates
            ),
            todayDateKey = todayIso,
            todayDayCode = todayDayCode
        )
        return fresh.copy(
            excusedToday = false,
            sickFreezeUntilIsoDate = "",
            excusedDateKeys = nextExcusedKeys,
            weekCompletedDays = nextWeekDays,
            completedDateKeys = nextCompletedDates,
            currentStreakDays = recalculatedStreak,
            updatedAtEpochMs = now
        )
    }

    suspend fun toggleChildExcusedToday(child: ChildProfile, todayDayCode: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val todayIso = RolloverCalculator.formatIsoDateKey(now)
        database.withTransaction {
            val fresh = dao.getChildById(child.id)?.toDomain() ?: child
            val nextExcused = !fresh.excusedToday
            val updated = if (!nextExcused) {
                buildSickFreezeRevertedProfile(
                    fresh = fresh,
                    todayDayCode = todayDayCode,
                    todayIso = todayIso,
                    nextExcusedKeys = fresh.excusedDateKeys.filterNot { it == todayIso },
                    now = now
                )
            } else {
                val nextWeekDays = if (!fresh.weekCompletedDays.contains(todayDayCode)) {
                    fresh.weekCompletedDays + todayDayCode
                } else {
                    fresh.weekCompletedDays
                }
                val nextExcusedKeys = RolloverCalculator.appendCompletedDateKey(fresh.excusedDateKeys, todayIso)
                val nextStreak = TidyPayEconomics.effectiveStreakDays(
                    child = fresh.copy(
                        excusedToday = true,
                        excusedDateKeys = nextExcusedKeys,
                        weekCompletedDays = nextWeekDays
                    ),
                    todayDateKey = todayIso,
                    todayDayCode = todayDayCode
                )
                fresh.copy(
                    excusedToday = true,
                    sickFreezeUntilIsoDate = todayIso,
                    excusedDateKeys = nextExcusedKeys,
                    weekCompletedDays = nextWeekDays,
                    currentStreakDays = maxOf(fresh.currentStreakDays, nextStreak),
                    updatedAtEpochMs = now
                )
            }
            dao.upsertChild(updated.toEntity())
        }
    }

    suspend fun setChildSickFreeze(
        childId: String,
        days: Int,
        todayDayCode: String,
        todayIso: String = RolloverCalculator.formatIsoDateKey()
    ): Result<ChildProfile> = runCatching {
        val now = System.currentTimeMillis()
        var updatedProfile: ChildProfile? = null
        database.withTransaction {
            val fresh = dao.getChildById(childId)?.toDomain()
                ?: throw IllegalArgumentException("Child profile not found.")
            val next = if (days <= 0) {
                buildSickFreezeRevertedProfile(
                    fresh = fresh,
                    todayDayCode = todayDayCode,
                    todayIso = todayIso,
                    nextExcusedKeys = fresh.excusedDateKeys.filterNot { it >= todayIso },
                    now = now
                )
            } else {
                val (untilIso, rangeKeys) = CareAndGrowthEngine.buildSickFreezeRange(todayIso, days)
                val nextExcusedKeys = (fresh.excusedDateKeys + rangeKeys)
                    .distinct()
                    .sorted()
                    .takeLast(62)
                val nextWeekDays = if (!fresh.weekCompletedDays.contains(todayDayCode)) {
                    fresh.weekCompletedDays + todayDayCode
                } else {
                    fresh.weekCompletedDays
                }
                val nextStreak = TidyPayEconomics.effectiveStreakDays(
                    child = fresh.copy(
                        excusedToday = true,
                        excusedDateKeys = nextExcusedKeys,
                        weekCompletedDays = nextWeekDays
                    ),
                    todayDateKey = todayIso,
                    todayDayCode = todayDayCode
                )
                fresh.copy(
                    excusedToday = true,
                    sickFreezeUntilIsoDate = untilIso,
                    excusedDateKeys = nextExcusedKeys,
                    weekCompletedDays = nextWeekDays,
                    currentStreakDays = maxOf(fresh.currentStreakDays, nextStreak),
                    updatedAtEpochMs = now
                )
            }
            dao.upsertChild(next.toEntity())
            updatedProfile = next
        }
        updatedProfile ?: throw IllegalStateException("Could not update sick day freeze.")
    }

    suspend fun setChildGroundedMode(
        childId: String,
        untilEpochMs: Long,
        reason: String,
        lockRewards: Boolean,
        lockScreenTime: Boolean,
        pauseAllowance: Boolean? = null
    ): Result<ChildProfile> = runCatching {
        val now = System.currentTimeMillis()
        var updatedProfile: ChildProfile? = null
        database.withTransaction {
            val fresh = dao.getChildById(childId)?.toDomain()
                ?: throw IllegalArgumentException("Child profile not found.")
            val active = untilEpochMs > now
            val next = fresh.copy(
                groundedUntilEpochMs = if (active) untilEpochMs else 0L,
                groundedReason = if (active) reason.trim().take(80) else "",
                groundedLockRewards = if (active) lockRewards else true,
                groundedLockScreenTime = if (active) lockScreenTime else true,
                allowancePaused = pauseAllowance ?: fresh.allowancePaused,
                allowancePauseReason = when (pauseAllowance) {
                    true -> reason.trim().ifBlank { "Grounded" }.take(80)
                    false -> ""
                    null -> fresh.allowancePauseReason
                },
                updatedAtEpochMs = now
            )
            dao.upsertChild(next.toEntity())
            updatedProfile = next
        }
        updatedProfile ?: throw IllegalStateException("Could not update Grounded Mode.")
    }

    suspend fun clearExpiredGroundedStates(nowMs: Long = System.currentTimeMillis()): Result<Int> = runCatching {
        var cleared = 0
        database.withTransaction {
            val all = dao.getAllChildren().map { it.toDomain() }
            all.forEach { child ->
                if (child.groundedUntilEpochMs in 1L..nowMs) {
                    val pausedByGrounded = child.allowancePaused && (
                        child.allowancePauseReason.equals("Grounded", ignoreCase = true) ||
                            (child.groundedReason.isNotBlank() && child.allowancePauseReason.equals(child.groundedReason, ignoreCase = true))
                        )
                    dao.upsertChild(
                        child.copy(
                            groundedUntilEpochMs = 0L,
                            groundedReason = "",
                            allowancePaused = if (pausedByGrounded) false else child.allowancePaused,
                            allowancePauseReason = if (pausedByGrounded) "" else child.allowancePauseReason,
                            updatedAtEpochMs = nowMs
                        ).toEntity()
                    )
                    cleared++
                }
            }
        }
        cleared
    }

    suspend fun setChildCustomWeeklyAllowance(
        childId: String,
        customPenceOrInherit: Long
    ): Result<ChildProfile> = runCatching {
        val now = System.currentTimeMillis()
        val normalized = if (customPenceOrInherit < 0L) -1L else customPenceOrInherit.coerceAtMost(50_000L)
        val fresh = dao.getChildById(childId)?.toDomain()
            ?: throw IllegalArgumentException("Child profile not found.")
        val next = fresh.copy(
            customWeeklyAllowancePence = normalized,
            updatedAtEpochMs = now
        )
        dao.upsertChild(next.toEntity())
        next
    }

    suspend fun paydayPayoutChild(
        child: ChildProfile,
        pointsPerPound: Long,
        amountPence: Long? = null
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val currentSettings = dao.getSettings()?.toDomain()
            if (isLinkedChildDevice(currentSettings)) return@withTransaction
            val fresh = dao.getChildById(child.id)?.toDomain() ?: child
            val available = fresh.balancePence.coerceAtLeast(0L)
            val requested = amountPence?.coerceAtLeast(0L) ?: available
            val paid = minOf(available, requested)
            if (paid <= 0L) return@withTransaction
            val isFullPayout = paid >= available
            val periodKey = if (isFullPayout) {
                "${RolloverCalculator.formatIsoDateKey(now)}_p${currentSettings?.completedPaydaysCount ?: 0}"
            } else {
                "${RolloverCalculator.formatIsoDateKey(now)}_part_$now"
            }
            val txId = LedgerTransactionIds.paydayPayout(fresh.id, periodKey)
            if (dao.getTransactionById(txId) != null) return@withTransaction
            val paidPoints = TidyPayEconomics.penceToPoints(paid, pointsPerPound)
            dao.upsertChild(
                fresh.copy(
                    balancePence = (available - paid).coerceAtLeast(0L),
                    pointsBalance = (fresh.pointsBalance - paidPoints).coerceAtLeast(0L),
                    weeklyEarnedPence = if (isFullPayout) 0L else fresh.weeklyEarnedPence,
                    updatedAtEpochMs = now
                ).toEntity()
            )
            dao.upsertTransaction(
                WalletTransaction(
                    id = txId,
                    childId = fresh.id,
                    childName = fresh.name,
                    title = if (isFullPayout) "Payday Payout" else "Partial Payday Payout",
                    type = TransactionType.PAYDAY_PAYOUT.name,
                    amountPence = -paid,
                    pointsDelta = -paidPoints,
                    status = TransactionStatus.FULFILLED.name,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                ).toEntity()
            )
            if (currentSettings != null) {
                dao.upsertSettings(
                    currentSettings.copy(
                        completedPaydaysCount = currentSettings.completedPaydaysCount + 1,
                        updatedAtEpochMs = now
                    ).toEntity()
                )
            }
        }
    }

    suspend fun settlePaydayBatch(
        childIds: Set<String>,
        pointsPerPound: Long,
        payoutMethod: PaydayMethod,
        note: String = ""
    ): Result<Int> = runCatching {
        if (childIds.isEmpty()) return@runCatching 0
        val now = System.currentTimeMillis()
        val cleanNote = note.trim()
        val txTitle = buildString {
            append("Payday Payout (")
            append(payoutMethod.label)
            append(")")
            if (cleanNote.isNotBlank()) {
                append(" · ")
                append(cleanNote.take(48))
            }
        }
        var settledCount = 0
        database.withTransaction {
            val currentSettings = dao.getSettings()?.toDomain()
            if (isLinkedChildDevice(currentSettings)) return@withTransaction
            val periodKey = "${RolloverCalculator.formatIsoDateKey(now)}_p${currentSettings?.completedPaydaysCount ?: 0}"
            childIds.forEach { childId ->
                val fresh = dao.getChildById(childId)?.toDomain() ?: return@forEach
                val paid = fresh.balancePence.coerceAtLeast(0L)
                if (paid <= 0L) return@forEach
                val txId = LedgerTransactionIds.paydayPayout(fresh.id, periodKey)
                if (dao.getTransactionById(txId) != null) return@forEach
                val paidPoints = TidyPayEconomics.penceToPoints(paid, pointsPerPound)
                dao.upsertChild(
                    fresh.copy(
                        balancePence = 0L,
                        pointsBalance = (fresh.pointsBalance - paidPoints).coerceAtLeast(0L),
                        weeklyEarnedPence = 0L,
                        updatedAtEpochMs = now
                    ).toEntity()
                )
                dao.upsertTransaction(
                    WalletTransaction(
                        id = txId,
                        childId = fresh.id,
                        childName = fresh.name,
                        title = txTitle,
                        type = TransactionType.PAYDAY_PAYOUT.name,
                        amountPence = -paid,
                        pointsDelta = -paidPoints,
                        status = TransactionStatus.FULFILLED.name,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    ).toEntity()
                )
                settledCount += 1
            }
            if (settledCount > 0 && currentSettings != null) {
                dao.upsertSettings(
                    currentSettings.copy(
                        completedPaydaysCount = currentSettings.completedPaydaysCount + 1,
                        updatedAtEpochMs = now
                    ).toEntity()
                )
            }
        }
        settledCount
    }

    // --- CHILDREN & SETTINGS ---

    suspend fun addChildProfile(
        name: String,
        avatarColorHex: String,
        savingsGoalName: String = "",
        savingsGoalTargetPence: Long = 2000L,
        ageMode: ChildAgeMode = ChildAgeMode.EARNER,
        morningStartMinute: Int = StandardTimeWindowEngine.USE_AGE_DEFAULT,
        afterSchoolStartMinute: Int = StandardTimeWindowEngine.USE_AGE_DEFAULT,
        eveningStartMinute: Int = StandardTimeWindowEngine.USE_AGE_DEFAULT
    ): Result<String> = runCatching {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Child name is required." }
        val now = System.currentTimeMillis()
        val createdId = newId("child")
        val (normMorning, normAfter, normEvening) = sanitizeChildScheduleMinutes(
            ageMode = ageMode,
            morningStartMinute = morningStartMinute,
            afterSchoolStartMinute = afterSchoolStartMinute,
            eveningStartMinute = eveningStartMinute
        )
        dao.upsertChild(
            ChildProfile(
                id = createdId,
                name = clean,
                initial = clean.first().uppercase(),
                avatarColorHex = avatarColorHex.ifBlank { "#1A46A0" },
                savingsGoalName = savingsGoalName.trim(),
                savingsGoalTargetPence = savingsGoalTargetPence.coerceAtLeast(500L),
                ageMode = ageMode.name,
                morningStartMinute = normMorning,
                afterSchoolStartMinute = normAfter,
                eveningStartMinute = normEvening,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ).toEntity()
        )
        createdId
    }

    suspend fun updateChildProfile(
        childId: String,
        name: String,
        avatarColorHex: String,
        savingsGoalName: String,
        savingsGoalTargetPence: Long,
        ageMode: ChildAgeMode = ChildAgeMode.EARNER,
        morningStartMinute: Int? = null,
        afterSchoolStartMinute: Int? = null,
        eveningStartMinute: Int? = null
    ): Result<Unit> = runCatching {
        val fresh = dao.getChildById(childId)?.toDomain() ?: return@runCatching
        val clean = name.trim().ifBlank { fresh.name }
        val (normMorning, normAfter, normEvening) = if (
            morningStartMinute != null || afterSchoolStartMinute != null || eveningStartMinute != null
        ) {
            sanitizeChildScheduleMinutes(
                ageMode = ageMode,
                morningStartMinute = morningStartMinute ?: fresh.morningStartMinute,
                afterSchoolStartMinute = afterSchoolStartMinute ?: fresh.afterSchoolStartMinute,
                eveningStartMinute = eveningStartMinute ?: fresh.eveningStartMinute
            )
        } else {
            Triple(fresh.morningStartMinute, fresh.afterSchoolStartMinute, fresh.eveningStartMinute)
        }
        dao.upsertChild(
            fresh.copy(
                name = clean,
                initial = clean.first().uppercase(),
                avatarColorHex = avatarColorHex.ifBlank { fresh.avatarColorHex },
                savingsGoalName = savingsGoalName.trim(),
                savingsGoalTargetPence = savingsGoalTargetPence.coerceAtLeast(500L),
                ageMode = ageMode.name,
                morningStartMinute = normMorning,
                afterSchoolStartMinute = normAfter,
                eveningStartMinute = normEvening,
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun updateChildTimeWindows(
        childId: String,
        morningStartMinute: Int,
        afterSchoolStartMinute: Int,
        eveningStartMinute: Int
    ): Result<ChildProfile> = runCatching {
        val fresh = dao.getChildById(childId)?.toDomain()
            ?: throw IllegalStateException("Child profile not found.")
        val (normMorning, normAfter, normEvening) = sanitizeChildScheduleMinutes(
            ageMode = fresh.ageModeEnum,
            morningStartMinute = morningStartMinute,
            afterSchoolStartMinute = afterSchoolStartMinute,
            eveningStartMinute = eveningStartMinute
        )
        val updated = fresh.copy(
            morningStartMinute = normMorning,
            afterSchoolStartMinute = normAfter,
            eveningStartMinute = normEvening,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        dao.upsertChild(updated.toEntity())
        updated
    }

    private fun sanitizeChildScheduleMinutes(
        ageMode: ChildAgeMode,
        morningStartMinute: Int,
        afterSchoolStartMinute: Int,
        eveningStartMinute: Int
    ): Triple<Int, Int, Int> {
        val hasCustom = morningStartMinute >= 0 || afterSchoolStartMinute >= 0 || eveningStartMinute >= 0
        if (!hasCustom) {
            return Triple(
                StandardTimeWindowEngine.USE_AGE_DEFAULT,
                StandardTimeWindowEngine.USE_AGE_DEFAULT,
                StandardTimeWindowEngine.USE_AGE_DEFAULT
            )
        }
        val defaults = StandardTimeWindowEngine.defaultScheduleForAgeMode(ageMode)
        val normalized = StandardTimeWindowEngine.normalizeSchedule(
            morningStartMinute = if (morningStartMinute >= 0) morningStartMinute else defaults.morningStartMinute,
            afterSchoolStartMinute = if (afterSchoolStartMinute >= 0) afterSchoolStartMinute else defaults.afterSchoolStartMinute,
            eveningStartMinute = if (eveningStartMinute >= 0) eveningStartMinute else defaults.eveningStartMinute,
            isCustom = true
        )
        val matchesDefaults = normalized.morningStartMinute == defaults.morningStartMinute &&
            normalized.afterSchoolStartMinute == defaults.afterSchoolStartMinute &&
            normalized.eveningStartMinute == defaults.eveningStartMinute
        return if (matchesDefaults) {
            Triple(
                StandardTimeWindowEngine.USE_AGE_DEFAULT,
                StandardTimeWindowEngine.USE_AGE_DEFAULT,
                StandardTimeWindowEngine.USE_AGE_DEFAULT
            )
        } else {
            Triple(
                normalized.morningStartMinute,
                normalized.afterSchoolStartMinute,
                normalized.eveningStartMinute
            )
        }
    }

    suspend fun deleteChildProfile(childId: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val childStdIds = dao.getAllStandards().filter { it.childId == childId }.map { it.id }
            val childWishIds = dao.getAllWishItems().filter { it.childId == childId }.map { it.id }
            dao.deleteStandardsForChild(childId)
            dao.deleteWishItemsForChild(childId)
            dao.deleteChildById(childId)
            childStdIds.forEach { recordTombstone(SyncEntityType.STANDARD, it, now) }
            childWishIds.forEach { recordTombstone(SyncEntityType.WISH_ITEM, it, now) }
            recordTombstone(SyncEntityType.CHILD, childId, now)
            val remainingChores = dao.getAllChores().map { it.toDomain() }
            remainingChores.forEach { chore ->
                val prunedQueue = chore.rotationChildIds.filterNot { it == childId }
                val queueChanged = prunedQueue.size != chore.rotationChildIds.size
                val assignedRemoved = chore.assignedChildId == childId
                if (queueChanged || assignedRemoved) {
                    val nextQueue = if (prunedQueue.size >= 2) prunedQueue else emptyList()
                    val nextAssigned = when {
                        nextQueue.isNotEmpty() -> nextQueue[chore.rotationCursor.mod(nextQueue.size)]
                        prunedQueue.size == 1 -> prunedQueue.first()
                        assignedRemoved -> ""
                        else -> chore.assignedChildId
                    }
                    dao.upsertChore(
                        chore.copy(
                            rotationChildIds = nextQueue,
                            rotationCursor = if (nextQueue.isNotEmpty()) chore.rotationCursor.mod(nextQueue.size) else 0,
                            assignedChildId = nextAssigned,
                            updatedAtEpochMs = now
                        ).toEntity()
                    )
                }
            }
            val currentSettings = dao.getSettings()?.toDomain()
            if (currentSettings != null && childId in currentSettings.mutedReminderChildIds) {
                dao.upsertSettings(
                    currentSettings.copy(
                        mutedReminderChildIds = currentSettings.mutedReminderChildIds.filterNot { it == childId },
                        updatedAtEpochMs = now
                    ).toEntity()
                )
            }
        }
    }

    suspend fun updateHouseholdProfile(
        familyName: String,
        currencySymbol: String
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val cleanName = familyName.trim().ifBlank { "My Family" }
        val cleanCurrency = currencySymbol.trim().ifBlank { "£" }
        database.withTransaction {
            val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
            dao.upsertSettings(
                current.copy(
                    familyName = cleanName,
                    currencySymbol = cleanCurrency,
                    updatedAtEpochMs = now
                ).toEntity()
            )
        }
    }

    suspend fun updateHouseholdConfig(
        weeklyBudgetPence: Long,
        standardsUnlockDays: Long,
        payoutSchedule: PayoutSchedule,
        pointsPerPound: Long
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val safeCap = weeklyBudgetPence.coerceAtLeast(100L)
        val safeUnlock = standardsUnlockDays.coerceIn(1L, 7L)
        val safePointsRate = pointsPerPound.coerceIn(1L, 1000L)

        database.withTransaction {
            val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
            dao.upsertSettings(
                current.copy(
                    weeklyBudgetPence = safeCap,
                    standardsUnlockDays = safeUnlock,
                    payoutSchedule = payoutSchedule.name,
                    pointsPerPound = safePointsRate,
                    updatedAtEpochMs = now
                ).toEntity()
            )
        }
    }

    suspend fun updateReminderSettings(
        remindersEnabled: Boolean,
        morningReminderHour: Long,
        eveningReminderHour: Long,
        paydayReminderEnabled: Boolean,
        approvalAlertsEnabled: Boolean? = null,
        dueSoonAlertsEnabled: Boolean? = null,
        quietHoursEnabled: Boolean? = null,
        quietStartHour: Long? = null,
        quietEndHour: Long? = null,
        mutedReminderChildIds: List<String>? = null
    ): Result<Unit> = runCatching {
        val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
        val finalApproval = approvalAlertsEnabled ?: current.approvalAlertsEnabled
        val finalDueSoon = dueSoonAlertsEnabled ?: current.dueSoonAlertsEnabled
        val finalQuiet = quietHoursEnabled ?: current.quietHoursEnabled
        val finalQuietStart = (quietStartHour ?: current.quietStartHour).coerceIn(18L, 23L)
        val finalQuietEnd = (quietEndHour ?: current.quietEndHour).coerceIn(5L, 10L)
        val finalMuted = (mutedReminderChildIds ?: current.mutedReminderChildIds)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        dao.upsertSettings(
            current.copy(
                remindersEnabled = remindersEnabled,
                morningReminderHour = morningReminderHour.coerceIn(5L, 11L),
                eveningReminderHour = eveningReminderHour.coerceIn(15L, 22L),
                paydayReminderEnabled = paydayReminderEnabled,
                approvalAlertsEnabled = finalApproval,
                dueSoonAlertsEnabled = finalDueSoon,
                quietHoursEnabled = finalQuiet,
                quietStartHour = finalQuietStart,
                quietEndHour = finalQuietEnd,
                mutedReminderChildIds = finalMuted,
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun updateMoneyRulesSettings(
        spendSplitPct: Int,
        saveSplitPct: Int,
        giveSplitPct: Int,
        savingsInterestRateBps: Int,
        parentMatchPercent: Int
    ): Result<Unit> = runCatching {
        require(BucketSplitCalculator.isValidSplit(spendSplitPct, saveSplitPct, giveSplitPct)) {
            "Spend, Save, and Give percentages must add up to 100%."
        }
        val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
        dao.upsertSettings(
            current.copy(
                spendSplitPct = spendSplitPct,
                saveSplitPct = saveSplitPct,
                giveSplitPct = giveSplitPct,
                savingsInterestRateBps = savingsInterestRateBps.coerceIn(0, BucketSplitCalculator.MAX_INTEREST_BPS),
                parentMatchPercent = parentMatchPercent.coerceIn(0, 100),
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun updateParentPin(newPin: String): Result<Unit> = runCatching {
        val trimmed = newPin.trim()
        require(trimmed.length in 4..6 && trimmed.all { it.isDigit() }) {
            "PIN must be 4–6 numeric digits."
        }
        val pinHashPair = PinSecurityManager.hashSecret(trimmed)
        val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
        dao.upsertSettings(
            current.copy(
                parentPin = "",
                pinHash = pinHashPair.hashBase64,
                pinSalt = pinHashPair.saltBase64,
                failedPinAttempts = 0,
                pinLockoutUntilEpochMs = 0L,
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun ensurePinMigratedToHash(): Result<Unit> = runCatching {
        val current = dao.getSettings()?.toDomain() ?: return@runCatching
        if (!current.hasHashedPin && current.parentPin.isNotBlank()) {
            val hashed = PinSecurityManager.hashSecret(current.parentPin)
            dao.upsertSettings(
                current.copy(
                    parentPin = "",
                    pinHash = hashed.hashBase64,
                    pinSalt = hashed.saltBase64,
                    updatedAtEpochMs = System.currentTimeMillis()
                ).toEntity()
            )
        }
    }

    suspend fun verifyParentPinAndTrackLockout(
        enteredPin: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<PinVerificationResult> = runCatching {
        val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true, parentPin = "")
        if (current.deviceRoleEnum == DeviceRole.LINKED_CHILD && !current.hasHashedPin && current.parentPin.isBlank()) {
            throw IllegalStateException("Admin HQ is managed on the paired Parent Hub phone.")
        }
        val activeLockoutSecs = PinSecurityManager.remainingLockoutSeconds(current.pinLockoutUntilEpochMs, nowMs)
        if (activeLockoutSecs > 0) {
            return@runCatching PinVerificationResult.LockedOut(activeLockoutSecs)
        }

        val matches = PinSecurityManager.verifyPin(enteredPin, current)
        if (matches) {
            val upgraded = if (!current.hasHashedPin && current.parentPin.isNotBlank()) {
                val hashPair = PinSecurityManager.hashSecret(enteredPin)
                current.copy(
                    parentPin = "",
                    pinHash = hashPair.hashBase64,
                    pinSalt = hashPair.saltBase64,
                    failedPinAttempts = 0,
                    pinLockoutUntilEpochMs = 0L,
                    updatedAtEpochMs = nowMs
                )
            } else {
                current.copy(
                    failedPinAttempts = 0,
                    pinLockoutUntilEpochMs = 0L,
                    updatedAtEpochMs = nowMs
                )
            }
            dao.upsertSettings(upgraded.toEntity())
            PinVerificationResult.Success
        } else {
            val nextAttempts = current.failedPinAttempts + 1
            val lockoutMs = PinSecurityManager.lockoutDurationMs(nextAttempts)
            val lockoutUntil = if (lockoutMs > 0L) nowMs + lockoutMs else 0L
            dao.upsertSettings(
                current.copy(
                    failedPinAttempts = nextAttempts,
                    pinLockoutUntilEpochMs = lockoutUntil,
                    updatedAtEpochMs = nowMs
                ).toEntity()
            )
            PinVerificationResult.Invalid(
                failedAttempts = nextAttempts,
                lockoutSeconds = PinSecurityManager.remainingLockoutSeconds(lockoutUntil, nowMs)
            )
        }
    }

    suspend fun regenerateRecoveryCode(): Result<String> = runCatching {
        val code = PinSecurityManager.generateRecoveryCode()
        val hashPair = PinSecurityManager.hashSecret(PinSecurityManager.normalizeRecoveryCode(code))
        val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
        dao.upsertSettings(
            current.copy(
                recoveryCodeHash = hashPair.hashBase64,
                recoveryCodeSalt = hashPair.saltBase64,
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
        code
    }

    suspend fun recoverParentPinWithCode(
        recoveryCode: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Boolean> = runCatching {
        val current = dao.getSettings()?.toDomain() ?: return@runCatching false
        val matches = PinSecurityManager.verifyRecoveryCode(recoveryCode, current)
        if (matches) {
            dao.upsertSettings(
                current.copy(
                    // Consume the recovery code so it is strictly one-time use
                    recoveryCodeHash = "",
                    recoveryCodeSalt = "",
                    failedPinAttempts = 0,
                    pinLockoutUntilEpochMs = 0L,
                    updatedAtEpochMs = nowMs
                ).toEntity()
            )
        }
        matches
    }

    suspend fun updateBiometricUnlockEnabled(enabled: Boolean): Result<Unit> = runCatching {
        val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
        dao.upsertSettings(
            current.copy(
                biometricUnlockEnabled = enabled,
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    // --- SCHOOL CALENDAR & INSET DAYS ---

    suspend fun updateSchoolCalendarRegion(regionId: String): Result<Unit> = runCatching {
        val resolved = SchoolCalendarRegistry.findRegion(regionId)
        val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
        dao.upsertSettings(
            current.copy(
                schoolCalendarRegionId = resolved.id,
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun addCustomInsetDate(isoDate: String): Result<Unit> = runCatching {
        val clean = isoDate.trim()
        require(Regex("""^\d{4}-\d{2}-\d{2}$""").matches(clean)) { "Please choose a valid date." }
        val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
        val updated = (current.customInsetDates + clean).distinct().sorted()
        dao.upsertSettings(
            current.copy(
                customInsetDates = updated,
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    suspend fun removeCustomInsetDate(isoDate: String): Result<Unit> = runCatching {
        val clean = isoDate.trim()
        val current = dao.getSettings()?.toDomain() ?: FamilySettings(onboarded = true)
        dao.upsertSettings(
            current.copy(
                customInsetDates = current.customInsetDates.filterNot { it == clean },
                updatedAtEpochMs = System.currentTimeMillis()
            ).toEntity()
        )
    }

    // --- DATA & PRIVACY (OPT-IN CLOUD BACKUP & LOCAL VAULT SNAPSHOTS) ---

    suspend fun updateCloudBackupSettings(
        enabled: Boolean,
        autoSync: Boolean,
        lastBackupEpochMs: Long? = null
    ): Result<Unit> = updateCloudBackupSettingsImpl(enabled, autoSync, lastBackupEpochMs)

    suspend fun recordLocalExportTimestamp(timestampMs: Long = System.currentTimeMillis()): Result<Unit> =
        recordLocalExportTimestampImpl(timestampMs)

    internal suspend fun recordTombstone(entityType: String, entityId: String, nowMs: Long) {
        if (entityType.isBlank() || entityId.isBlank()) return
        dao.upsertTombstone(
            SyncTombstone(
                entityType = entityType,
                entityId = entityId,
                deletedAtEpochMs = nowMs
            ).toEntity()
        )
    }

    suspend fun createVaultSnapshot(): Result<VaultSnapshot> = createVaultSnapshotImpl()

    /**
     * Builds a least-privilege snapshot scoped to a single linked child device with all
     * Parent Mode PIN/recovery hashes and sibling records stripped.
     */
    suspend fun createChildScopedVaultSnapshot(childId: String): Result<VaultSnapshot> =
        createVaultSnapshot().map { snapshot ->
            VaultSnapshotSerializer.redactForChildDevice(snapshot, childId)
        }

    suspend fun restoreVaultSnapshot(
        snapshot: VaultSnapshot,
        replacementParentPin: String? = null,
        generateRecoveryCode: Boolean = false
    ): Result<Unit> = restoreVaultSnapshotImpl(
        snapshot = snapshot,
        replacementParentPin = replacementParentPin,
        generateRecoveryCode = generateRecoveryCode
    ).map { }

    suspend fun restoreVaultSnapshotWithOutcome(
        snapshot: VaultSnapshot,
        replacementParentPin: String? = null,
        generateRecoveryCode: Boolean = false
    ): Result<RestoreVaultOutcome> = restoreVaultSnapshotImpl(
        snapshot = snapshot,
        replacementParentPin = replacementParentPin,
        generateRecoveryCode = generateRecoveryCode
    )

    /**
     * Merges an incoming peer-to-peer sync snapshot atomically inside a database transaction.
     * Implementation lives in [TidyPaySyncAndBackupDelegate.kt].
     */
    suspend fun mergePeerSyncSnapshot(
        incoming: VaultSnapshot,
        asChildDevice: Boolean,
        parentDeviceName: String = "",
        pairingToken: String = ""
    ): Result<Unit> = mergePeerSyncSnapshotImpl(incoming, asChildDevice, parentDeviceName, pairingToken)

    // --- PAIRED DEVICES & REMOTE RESET GOVERNANCE ---

    suspend fun upsertPairedDevice(device: PairedDevice): Result<Unit> = upsertPairedDeviceImpl(device)

    suspend fun setPairedDeviceRemoteResetArmed(peerId: String, armed: Boolean): Result<Unit> =
        setPairedDeviceRemoteResetArmedImpl(peerId, armed)

    suspend fun markPairedDeviceSynced(peerId: String, nowMs: Long = System.currentTimeMillis()): Result<Unit> =
        markPairedDeviceSyncedImpl(peerId, nowMs)

    suspend fun markPairedDeviceResetExecuted(peerId: String, nowMs: Long = System.currentTimeMillis()): Result<Unit> =
        markPairedDeviceResetExecutedImpl(peerId, nowMs)

    suspend fun removePairedDevice(peerId: String): Result<Unit> = removePairedDeviceImpl(peerId)

    suspend fun verifyRemoteResetToken(incomingToken: String): Boolean = verifyRemoteResetTokenImpl(incomingToken)

    // --- SHARED FAMILY GOAL & AUTOMATIC WEEKLY ALLOWANCE PACKS ---

    suspend fun saveSharedFamilyGoal(
        title: String,
        targetPence: Long,
        active: Boolean
    ): Result<Unit> = saveSharedFamilyGoalImpl(title, targetPence, active)

    suspend fun contributeToSharedFamilyGoal(
        child: ChildProfile,
        amountPence: Long,
        settings: FamilySettings
    ): Result<Long> = contributeToSharedFamilyGoalImpl(child, amountPence, settings)

    suspend fun parentBoostSharedFamilyGoal(amountPence: Long): Result<Long> =
        parentBoostSharedFamilyGoalImpl(amountPence)

    suspend fun celebrateAndResetSharedFamilyGoal(keepActive: Boolean = false): Result<Unit> =
        celebrateAndResetSharedFamilyGoalImpl(keepActive)

    suspend fun saveAllowancePackSettings(
        enabled: Boolean,
        weeklyAllowancePence: Long,
        requiresStandards: Boolean,
        streakBonusPence: Long,
        currentWeekKey: String = RolloverCalculator.formatIsoWeekKey()
    ): Result<Unit> = saveAllowancePackSettingsImpl(
        enabled, weeklyAllowancePence, requiresStandards, streakBonusPence, currentWeekKey
    )

    suspend fun distributeWeeklyAllowanceNow(
        currentWeekKey: String = RolloverCalculator.formatIsoWeekKey(),
        forceCurrentWeek: Boolean = false
    ): Result<AllowanceDistributionSummary> = distributeWeeklyAllowanceNowImpl(currentWeekKey, forceCurrentWeek)

    // --- CHORE AUTO-ROTATION & FAIRNESS SCHEDULER ---

    suspend fun rotateChoreTurnNow(choreId: String): Result<String> = rotateChoreTurnNowImpl(choreId)

    suspend fun rotateAllRotatingChoresNow(): Result<Int> = rotateAllRotatingChoresNowImpl()

    suspend fun autoBalanceChoreRotations(): Result<Int> = autoBalanceChoreRotationsImpl()

    // --- SCREEN-TIME & PRIVILEGE TOKEN BANK ---

    suspend fun adjustChildScreenTime(
        childId: String,
        deltaMinutes: Long,
        reason: String
    ): Result<Long> = adjustChildScreenTimeImpl(childId, deltaMinutes, reason)

    suspend fun startScreenTimeSession(
        childId: String,
        minutesToUse: Long,
        label: String
    ): Result<Unit> = startScreenTimeSessionImpl(childId, minutesToUse, label)

    // --- PARENT AUDIT & ADMIN OVERRIDE ---

    suspend fun logStandardAuditFailure(
        standardId: String,
        note: String,
        beforeCapturedAtMs: Long,
        afterCapturedAtMs: Long,
        beforeThumbId: String,
        afterThumbId: String,
        todayIso: String = RolloverCalculator.formatIsoDateKey(System.currentTimeMillis()),
        todayDayCode: String = TidyPayEconomics.computeTodayDayCode()
    ): Result<DailyStandard> = logStandardAuditFailureImpl(
        standardId = standardId,
        note = note,
        beforeCapturedAtMs = beforeCapturedAtMs,
        afterCapturedAtMs = afterCapturedAtMs,
        beforeThumbId = beforeThumbId,
        afterThumbId = afterThumbId,
        todayIso = todayIso,
        todayDayCode = todayDayCode
    )

    suspend fun logChoreAuditFailure(
        choreId: String,
        note: String,
        beforeCapturedAtMs: Long,
        afterCapturedAtMs: Long,
        beforeThumbId: String,
        afterThumbId: String,
        todayIso: String = RolloverCalculator.formatIsoDateKey(System.currentTimeMillis()),
        todayDayCode: String = TidyPayEconomics.computeTodayDayCode()
    ): Result<ChoreJob> = logChoreAuditFailureImpl(
        choreId = choreId,
        note = note,
        beforeCapturedAtMs = beforeCapturedAtMs,
        afterCapturedAtMs = afterCapturedAtMs,
        beforeThumbId = beforeThumbId,
        afterThumbId = afterThumbId,
        todayIso = todayIso,
        todayDayCode = todayDayCode
    )

    suspend fun overrideAuditFailure(
        itemType: String,
        itemId: String,
        action: RepositoryAuditOverrideAction,
        bonusPence: Long = 0L,
        bonusPoints: Long = 0L,
        note: String = "",
        todayIso: String = RolloverCalculator.formatIsoDateKey(System.currentTimeMillis()),
        todayDayCode: String = TidyPayEconomics.computeTodayDayCode()
    ): Result<Unit> = overrideAuditFailureImpl(
        itemType = itemType,
        itemId = itemId,
        action = action,
        bonusPence = bonusPence,
        bonusPoints = bonusPoints,
        note = note,
        todayIso = todayIso,
        todayDayCode = todayDayCode
    )

    suspend fun pauseScreenTimeSession(childId: String): Result<Unit> = pauseScreenTimeSessionImpl(childId)

    suspend fun resumeScreenTimeSession(childId: String): Result<Unit> = resumeScreenTimeSessionImpl(childId)

    suspend fun endScreenTimeSession(
        childId: String,
        refundUnusedMinutes: Boolean
    ): Result<Long> = endScreenTimeSessionImpl(childId, refundUnusedMinutes)

    // --- WISH LIST & SMART SAVINGS PLANNER ---

    suspend fun saveWishItem(
        wishId: String?,
        childId: String,
        title: String,
        targetPence: Long,
        category: WishCategory,
        notes: String,
        priority: Int,
        hasPhoto: Boolean
    ): Result<String> = saveWishItemImpl(wishId, childId, title, targetPence, category, notes, priority, hasPhoto)

    suspend fun promoteWishToSavingsGoal(childId: String, wishId: String): Result<WishListItem> =
        promoteWishToSavingsGoalImpl(childId, wishId)

    suspend fun toggleWishPurchased(wishId: String, purchased: Boolean): Result<Unit> =
        toggleWishPurchasedImpl(wishId, purchased)

    suspend fun deleteWishItem(wishId: String): Result<Unit> = deleteWishItemImpl(wishId)

    // --- PARENT COMFORTS: IRL CARD SPEND, GIFT MONEY, KID PROPOSALS, BULK SIGN-OFF, IOUs & CLONING ---

    data class IrlCardSpendOutcome(
        val spendDeductedPence: Long,
        val advanceShortfallPence: Long
    )

    suspend fun recordIrlCardSpend(
        childId: String,
        itemTitle: String,
        amountPence: Long,
        allowAdvanceForShortfall: Boolean,
        weeklyRepayPence: Long,
        settings: FamilySettings,
        spendCategory: SpendCategory = SpendCategory.OTHER,
        fundingSource: IrlSpendFundingSource = IrlSpendFundingSource.AVAILABLE_ONLY
    ): Result<IrlCardSpendOutcome> = recordIrlCardSpendImpl(
        childId, itemTitle, amountPence, allowAdvanceForShortfall, weeklyRepayPence, settings, spendCategory, fundingSource
    )

    suspend fun recordGiftMoney(
        childId: String,
        giverOrOccasion: String,
        amountPence: Long,
        applyBucketSplit: Boolean,
        settings: FamilySettings
    ): Result<Unit> = recordGiftMoneyImpl(childId, giverOrOccasion, amountPence, applyBucketSplit, settings)

    suspend fun submitKidChoreProposal(
        childId: String,
        title: String,
        suggestedPence: Long,
        description: String,
        screenTimeMinutes: Long,
        pointsPerPound: Long
    ): Result<String> = submitKidChoreProposalImpl(
        childId, title, suggestedPence, description, screenTimeMinutes, pointsPerPound
    )

    suspend fun reviewKidChoreProposal(
        choreId: String,
        accept: Boolean,
        finalPence: Long,
        finalScreenTimeMinutes: Long,
        assignOpenToAll: Boolean,
        declineNote: String,
        pointsPerPound: Long
    ): Result<Unit> = reviewKidChoreProposalImpl(
        choreId, accept, finalPence, finalScreenTimeMinutes, assignOpenToAll, declineNote, pointsPerPound
    )

    data class BulkSignOffSummary(
        val childrenUpdated: Int,
        val standardsSignedOff: Int,
        val choresApproved: Int,
        val totalAwardedPence: Long
    )

    suspend fun bulkEveningSignOff(
        childIds: Set<String>,
        periodFilter: StandardPeriod?,
        approvePendingChores: Boolean,
        todayDayCode: String,
        settings: FamilySettings
    ): Result<BulkSignOffSummary> = bulkEveningSignOffImpl(
        childIds, periodFilter, approvePendingChores, todayDayCode, settings
    )

    suspend fun issueAdvanceIou(
        childId: String,
        title: String,
        amountPence: Long,
        weeklyRepayPence: Long,
        creditToWallet: Boolean,
        pointsPerPound: Long
    ): Result<Unit> = issueAdvanceIouImpl(
        childId, title, amountPence, weeklyRepayPence, creditToWallet, pointsPerPound
    )

    suspend fun forgiveOrReduceAdvanceIou(
        childId: String,
        reduceByPence: Long
    ): Result<Long> = forgiveOrReduceAdvanceIouImpl(childId, reduceByPence)

    suspend fun setChildAllowancePause(
        childId: String,
        paused: Boolean,
        reason: String
    ): Result<Unit> = setChildAllowancePauseImpl(childId, paused, reason)

    suspend fun copyStandardToSiblings(
        title: String,
        description: String,
        period: StandardPeriod,
        steps: List<String>,
        schoolOnly: Boolean,
        sharedTeam: Boolean,
        rewardPence: Long,
        sortOrder: Long,
        targetChildIds: List<String>,
        activeDaysMask: Int = WeekdayScheduleMask.ALL_DAYS
    ): Result<Int> = copyStandardToSiblingsImpl(
        title, description, period, steps, schoolOnly, sharedTeam, rewardPence, sortOrder, targetChildIds, activeDaysMask
    )

    suspend fun copyAllStandardsBetweenChildren(
        sourceChildId: String,
        targetChildId: String
    ): Result<Int> = copyAllStandardsBetweenChildrenImpl(sourceChildId, targetChildId)

    suspend fun duplicateChoreToSiblings(
        choreId: String,
        targetChildIds: List<String>
    ): Result<Int> = duplicateChoreToSiblingsImpl(choreId, targetChildIds)

    suspend fun restoreStandardStates(snapshots: List<Pair<String, StandardTaskState>>): Result<Unit> =
        restoreStandardStatesImpl(snapshots)

    // --- V1.1 WAVE 1: CHILD PERK PROPOSALS & INBOX APPROVAL ---

    suspend fun submitKidPerkProposal(
        child: ChildProfile,
        title: String,
        category: RewardCategory,
        suggestedCostPence: Long = 200L,
        note: String = ""
    ): Result<PerkProposal> = submitKidPerkProposalImpl(child, title, category, suggestedCostPence, note)

    suspend fun approvePerkProposal(
        proposalId: String,
        finalTitle: String,
        finalCostPence: Long,
        finalCategory: RewardCategory,
        pointsPerPound: Long
    ): Result<RewardItem> = approvePerkProposalImpl(proposalId, finalTitle, finalCostPence, finalCategory, pointsPerPound)

    suspend fun dismissPerkProposal(proposalId: String): Result<Unit> = dismissPerkProposalImpl(proposalId)

    // --- V1.1 WAVE 1: PLAY STORE IN-APP REVIEW COOLDOWN ---

    suspend fun recordReviewPromptShown(nowMs: Long = System.currentTimeMillis()): Result<Unit> =
        recordReviewPromptShownImpl(nowMs)

    // --- V1.1 WAVE 2: OPT-IN SCHEDULED AUTO-PAYDAY & ATOMIC 1-TAP UNDO ---

    data class AutoPaydayRunOutcome(
        val executed: Boolean,
        val alreadyRanThisPeriod: Boolean = false,
        val disabled: Boolean = false,
        val notDueYet: Boolean = false,
        val batch: AutoPaydayBatchRecord? = null
    )

    suspend fun saveAutoPaydaySettings(
        enabled: Boolean,
        dayOfWeek: Int,
        hour: Int
    ): Result<Unit> = saveAutoPaydaySettingsImpl(enabled, dayOfWeek, hour)

    suspend fun runScheduledAutoPaydayIfDue(
        nowMs: Long = System.currentTimeMillis(),
        forceRun: Boolean = false
    ): Result<AutoPaydayRunOutcome> = runScheduledAutoPaydayIfDueImpl(nowMs, forceRun)

    suspend fun undoLastAutoPaydayBatch(): Result<AutoPaydayBatchRecord?> = undoLastAutoPaydayBatchImpl()

    suspend fun dismissAutoPaydayBanner(): Result<Unit> = dismissAutoPaydayBannerImpl()
}
