package com.example

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.credentials.CredentialManager
import com.example.data.LocalProofStore
import com.example.data.NearbyUiState
import com.example.data.PrintableReportEngine
import com.example.data.TidyPayPdfExporter
import com.example.data.cloud.CloudSessionState
import com.example.data.cloud.ResetHouseholdUiState
import com.example.ui.BehaviorUndoRecord
import com.example.ui.TidyPayDashboardData
import com.example.ui.TidyPayViewModel
import com.example.ui.components.BiometricAuthHelper
import com.example.ui.components.PlayReviewCoordinator
import com.example.ui.screens.ParentModeScreen
import com.example.ui.theme.TidyPayAppearancePreferences
import com.example.widget.TidyPayWidgetStore
import com.example.widget.TidyPayWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Isolated host composable for Admin HQ inside MainActivity.
 * Extracted out of TidyPayApp's Scaffold content lambda to keep bytecode compact and modular.
 */
@Composable
internal fun AdminHqHost(
    viewModel: TidyPayViewModel,
    data: TidyPayDashboardData,
    context: Context,
    appContext: Context,
    coroutineScope: CoroutineScope,
    credentialManager: CredentialManager,
    proofStore: LocalProofStore,
    proofVersion: Int,
    proofStorageBytes: Long,
    deviceOwnerChildId: String,
    lastBehaviorUndo: BehaviorUndoRecord?,
    driveBackupBusy: Boolean,
    resetHouseholdUiState: ResetHouseholdUiState,
    cloudSession: CloudSessionState,
    nearbyState: NearbyUiState,
    preferredWidgetChildId: String?,
    deepLinkInboxTick: Int,
    pendingSetupRecoveryCode: String?,
    pendingRecoveryCode: String?,
    adminTourCompleted: Boolean,
    adminTourStepIndex: Int,
    pairingNextStepPending: Boolean,
    pairingCardDismissed: Boolean,
    isCloudChildDevice: Boolean,
    onShareText: (String) -> Unit,
    onOpenExportPassphrase: () -> Unit,
    onLaunchImportVault: () -> Unit,
    onSavePdfBytes: (bytes: ByteArray, suggestedFileName: String) -> Unit,
    onSelectWidgetChild: (String?) -> Unit,
    onOpenFairSpinner: () -> Unit,
    onReplayHomeTour: () -> Unit,
    onAdminTourStepChange: (Int) -> Unit,
    onReplayAdminTour: () -> Unit
) {
    BackHandler { viewModel.lockParentMode() }
    LaunchedEffect(
        data.settings.completedPaydaysCount,
        data.settings.lastReviewPromptEpochMs
    ) {
        if (viewModel.isEligibleForPlayReview(data = data, isAdminHqContext = true)) {
            viewModel.markPlayReviewPrompted()
            PlayReviewCoordinator.requestAndLaunchIfPossible(context)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(pass = PointerEventPass.Initial)
                        viewModel.recordParentSessionActivity()
                    }
                }
            }
    ) {
        ParentModeScreen(
            data = data,
            deviceOwnerChildId = deviceOwnerChildId,
            lastBehaviorUndo = lastBehaviorUndo,
            proofStore = proofStore,
            proofVersion = proofVersion,
            proofStorageBytes = proofStorageBytes,
            onExitParentMode = { viewModel.lockParentMode() },
            onApproveChore = { chore, child, reopen, excellent ->
                viewModel.approveChore(chore, child, reopen, excellent, data.settings)
            },
            onSendBackChore = { chore, reason -> viewModel.sendBackChore(chore, reason) },
            onUnlockChoreCooldown = { id -> viewModel.unlockChoreCooldown(id) },
            onReleaseChore = { chore -> viewModel.releaseChore(chore) },
            onResolveRedemption = { tx, child, fulfill -> viewModel.resolveRedemption(tx, child, fulfill) },
            onSaveChore = { id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown ->
                viewModel.saveChore(
                    id, title, desc, cat, pence, pts, rType, mins, cap,
                    sched, due, assigned, steps, cooldown, data.settings.pointsPerPound
                )
            },
            onDeleteChore = { viewModel.deleteChore(it) },
            onSaveStandard = { id, childId, title, desc, period, steps, school, team, reward, order ->
                viewModel.saveStandard(id, childId, title, desc, period, steps, school, team, reward, order)
            },
            onDeleteStandard = { viewModel.deleteStandard(it) },
            onVerifyOrFlagStandard = { std, done, verified, note ->
                viewModel.verifyOrFlagStandard(std, done, verified, note)
            },
            onToggleChildExcused = { child -> viewModel.toggleChildExcusedToday(child) },
            onSaveReward = { id, title, desc, cat, cost, icon ->
                viewModel.saveReward(id, title, desc, cat, cost, icon, data.settings.pointsPerPound)
            },
            onDeleteReward = { viewModel.deleteReward(it) },
            onAddChild = { name, hex, goalName, goalTarget, ageMode ->
                viewModel.addChild(name, hex, goalName, goalTarget, ageMode)
            },
            onAddChildWithPhoto = { name, hex, goalName, goalTarget, ageMode, bmp, uri ->
                viewModel.addChild(name, hex, goalName, goalTarget, ageMode, bmp, uri)
            },
            onAvatarUpdated = { viewModel.notifyProofUpdated() },
            onUpdateChildProfile = { child, name, hex, goalName, goalTarget, ageMode ->
                viewModel.updateChildProfile(child, name, hex, goalName, goalTarget, ageMode)
            },
            onSaveChildWithSchedule = { existing, name, hex, goalName, goalTarget, ageMode, bmp, uri, morningMin, afterMin, eveningMin ->
                if (existing == null) {
                    viewModel.addChild(
                        name = name,
                        avatarColorHex = hex,
                        savingsGoalName = goalName,
                        savingsGoalTargetPence = goalTarget,
                        ageMode = ageMode,
                        pendingPhotoBitmap = bmp,
                        pendingPhotoUri = uri,
                        morningStartMinute = morningMin,
                        afterSchoolStartMinute = afterMin,
                        eveningStartMinute = eveningMin
                    )
                } else {
                    viewModel.updateChildProfile(
                        child = existing,
                        name = name,
                        avatarColorHex = hex,
                        savingsGoalName = goalName,
                        savingsGoalTargetPence = goalTarget,
                        ageMode = ageMode,
                        morningStartMinute = morningMin,
                        afterSchoolStartMinute = afterMin,
                        eveningStartMinute = eveningMin
                    )
                }
            },
            onDeleteChild = { child -> viewModel.deleteChild(child) },
            onRequestSpotCheck = { child, room, note -> viewModel.requestSpotCheck(child, room, note) },
            onReviewSpotCheck = { spot, pass, note -> viewModel.reviewSpotCheck(spot, pass, note) },
            onCancelSpotCheck = { id -> viewModel.cancelSpotCheck(id) },
            onLogIssue = { child, title, notes, deduct ->
                viewModel.logIssue(child, title, notes, deduct, data.settings.pointsPerPound)
            },
            onResolveIssueAppeal = { issue, child, uphold ->
                viewModel.resolveIssueAppeal(issue, child, uphold, data.settings.pointsPerPound)
            },
            onApplyBehaviorAdjustment = { child, label, amt ->
                viewModel.applyBehaviorAdjustment(child, label, amt, data.settings)
            },
            onUndoLastBehavior = { viewModel.undoLastBehaviorAdjustment(data.children, data.settings) },
            onAddBehaviorPreset = { label, amt, pos -> viewModel.addBehaviorPreset(label, amt, pos) },
            onDeleteBehaviorPreset = { id -> viewModel.deleteBehaviorPreset(id) },
            onPaydayPayoutChild = { child -> viewModel.paydayPayoutChild(child, data.settings.pointsPerPound, currencySymbol = data.settings.currencySymbol) },
            onPartialPaydayPayoutChild = { child, amountPence ->
                viewModel.paydayPayoutChild(child, data.settings.pointsPerPound, amountPence = amountPence, currencySymbol = data.settings.currencySymbol)
            },
            onSharePayoutSummary = { onShareText(viewModel.buildPayoutShareText(data)) },
            onSetDeviceOwnerChild = { id -> viewModel.setDeviceOwnerChild(id) },
            onUpdateHouseholdConfig = { cap, days, sched, ptsPerPound ->
                viewModel.updateHouseholdConfig(cap, days, sched, ptsPerPound)
            },
            onUpdateHouseholdProfile = { name, sym ->
                viewModel.updateHouseholdProfile(name, sym)
            },
            onUpdatePin = { viewModel.updateParentPin(it) },
            onUpdateMoneyRules = { spend, save, give, bps, match ->
                viewModel.updateMoneyRulesSettings(spend, save, give, bps, match)
            },
            onToggleBiometricUnlock = { enabled ->
                viewModel.setBiometricUnlockEnabled(enabled)
            },
            onRegenerateRecoveryCode = {
                viewModel.regenerateRecoveryCode()
            },
            onSaveReminders = { enabled, morningHr, eveningHr, payday ->
                viewModel.updateReminderSettings(enabled, morningHr, eveningHr, payday, data.settings.payoutScheduleEnum)
            },
            onSaveSmartReminders = { enabled, morningHr, eveningHr, payday, approvals, dueSoon, quiet, qStart, qEnd, muted ->
                viewModel.updateReminderSettings(
                    remindersEnabled = enabled,
                    morningHour = morningHr,
                    eveningHour = eveningHr,
                    paydayEnabled = payday,
                    payoutSchedule = data.settings.payoutScheduleEnum,
                    approvalAlertsEnabled = approvals,
                    dueSoonAlertsEnabled = dueSoon,
                    quietHoursEnabled = quiet,
                    quietStartHour = qStart,
                    quietEndHour = qEnd,
                    mutedReminderChildIds = muted
                )
            },
            onSendTestReminder = { viewModel.sendTestReminderNotification() },
            onRunDailyResetNow = { viewModel.runManualDailyReset(data) },
            onClearProofPhotos = { viewModel.clearCachedProofPhotos() },
            onResetAllFamilyData = { viewModel.resetAllFamilyData(credentialManager) },
            resetHouseholdUiState = resetHouseholdUiState,
            onClearResetHouseholdError = { viewModel.clearResetHouseholdError() },
            onResetHouseholdWithOptions = { cm, deleteDriveBackup, onResetSuccess ->
                viewModel.resetAllFamilyData(cm, deleteDriveBackup, onResetSuccess)
            },
            onShowMessage = { msg -> viewModel.showMessage(msg) },
            driveBackupBusy = driveBackupBusy,
            onToggleCloudBackup = { enabled ->
                viewModel.setCloudBackupEnabled(enabled, data.settings.cloudBackupAutoSync)
            },
            onToggleCloudAutoSync = { autoSync ->
                viewModel.setCloudBackupAutoSync(data.settings.cloudBackupEnabled, autoSync)
            },
            onBackupToDriveNow = { viewModel.triggerGoogleDriveBackup() },
            onRestoreFromDrive = { viewModel.triggerGoogleDriveRestore() },
            onExportLocalVault = onOpenExportPassphrase,
            onImportLocalVault = onLaunchImportVault,
            cloudSession = cloudSession,
            onCloudSignInSuccess = { viewModel.onCloudSignInSuccess() },
            onCloudSignInError = { msg -> viewModel.showMessage(msg) },
            onMigrateLocalToCloud = { viewModel.migrateLocalHouseholdToCloud() },
            onSyncCloudNow = { viewModel.syncCloudNow() },
            onCreateCloudInvite = { role, childId, childName ->
                viewModel.createCloudInvite(role, childId, childName)
            },
            onRevokeCloudInvite = { code -> viewModel.revokeCloudInvite(code) },
            onRevokeCloudMember = { uid -> viewModel.revokeCloudMember(uid) },
            onJoinCloudWithCode = { code -> viewModel.redeemCloudInvite(code) },
            onSignOutCloud = { cm -> viewModel.signOutCloud(cm) },
            onSelectSchoolCalendarRegion = { regionId -> viewModel.selectSchoolCalendarRegion(regionId) },
            onAddCustomInsetDate = { iso -> viewModel.addCustomInsetDate(iso) },
            onRemoveCustomInsetDate = { iso -> viewModel.removeCustomInsetDate(iso) },
            nearbyState = nearbyState,
            onStartParentNearbyPairing = { targetChild, existingPeer ->
                viewModel.startParentNearbyPairing(data.settings.familyName, targetChild, existingPeer)
            },
            onAcceptNearbyPairing = { viewModel.acceptNearbyPairing() },
            onRejectNearbyPairing = { viewModel.rejectNearbyPairing() },
            onSyncConnectedPeer = { viewModel.syncConnectedNearbyPeer() },
            onStopNearbySession = { viewModel.stopNearbySession() },
            onToggleRemoteResetArmed = { peerId, armed ->
                viewModel.setPairedDeviceRemoteResetArmed(peerId, armed)
            },
            onTriggerImmediateRemoteReset = { peer ->
                viewModel.triggerImmediateRemoteReset(peer)
            },
            onRemovePairedDevice = { peerId -> viewModel.removePairedDevice(peerId) },
            onShareWeeklyReport = { childFilterId ->
                onShareText(viewModel.buildWeeklyReportShareText(data, childFilterId))
            },
            onImportChoreTemplates = { templates ->
                viewModel.importChoreTemplates(templates, data.settings.pointsPerPound)
            },
            onImportRewardTemplates = { templates ->
                viewModel.importRewardTemplates(templates, data.settings.pointsPerPound)
            },
            onSaveSharedFamilyGoal = { title, target, active ->
                viewModel.saveSharedFamilyGoal(title, target, active, data.settings.currencySymbol)
            },
            onParentBoostSharedGoal = { amt ->
                viewModel.parentBoostSharedFamilyGoal(amt, data.settings.currencySymbol)
            },
            onCelebrateResetSharedGoal = { keepActive ->
                viewModel.celebrateAndResetSharedFamilyGoal(keepActive)
            },
            onSaveAllowancePack = { enabled, weeklyPence, reqStandards, bonusPence ->
                viewModel.saveAllowancePackSettings(
                    enabled = enabled,
                    weeklyAllowancePence = weeklyPence,
                    requiresStandards = reqStandards,
                    streakBonusPence = bonusPence,
                    currencySymbol = data.settings.currencySymbol
                )
            },
            onDistributeAllowanceNow = {
                viewModel.distributeWeeklyAllowanceNow(
                    currencySymbol = data.settings.currencySymbol,
                    forceCurrentWeek = true
                )
            },
            onSaveChoreWithRotation = { id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown, rotationIds ->
                viewModel.saveChore(
                    id, title, desc, cat, pence, pts, rType, mins, cap,
                    sched, due, assigned, steps, cooldown, data.settings.pointsPerPound, rotationIds
                )
            },
            onRotateChoreTurn = { choreId -> viewModel.rotateChoreTurnNow(choreId) },
            onRotateAllChores = { viewModel.rotateAllRotatingChoresNow() },
            onAutoBalanceChores = { viewModel.autoBalanceChoreRotations() },
            onAdjustChildScreenTime = { child, delta ->
                viewModel.adjustChildScreenTime(child, delta)
            },
            onStartScreenTimeSession = { child, mins, label ->
                viewModel.startScreenTimeSession(child, mins, label)
            },
            onPauseScreenTimeSession = { child ->
                viewModel.pauseScreenTimeSession(child)
            },
            onResumeScreenTimeSession = { child ->
                viewModel.resumeScreenTimeSession(child)
            },
            onEndScreenTimeSession = { child, refund ->
                viewModel.endScreenTimeSession(child, refund)
            },
            onCompleteExpiredScreenSession = { child ->
                viewModel.completeExpiredScreenTimeSession(child)
            },
            onSaveChoreWithScreenTime = { id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown, rotationIds, screenMins ->
                viewModel.saveChore(
                    id, title, desc, cat, pence, pts, rType, mins, cap,
                    sched, due, assigned, steps, cooldown, data.settings.pointsPerPound, rotationIds, screenMins
                )
            },
            onSaveRewardWithScreenTime = { id, title, desc, cat, cost, icon, screenMins ->
                viewModel.saveReward(id, title, desc, cat, cost, icon, data.settings.pointsPerPound, screenMins)
            },
            onPrintChoreChart = { childFilterId ->
                val activity = BiometricAuthHelper.findFragmentActivity(context)
                if (activity == null) {
                    viewModel.showMessage("Print service is unavailable in this view.")
                } else {
                    coroutineScope.launch {
                        val model = PrintableReportEngine.buildChoreChartModel(data, childFilterId)
                        val bytes = withContext(Dispatchers.IO) {
                            TidyPayPdfExporter.renderChoreChartPdfBytes(model)
                        }
                        TidyPayPdfExporter.printPdfBytes(
                            activity = activity,
                            jobName = "${model.familyName} Weekly Chore Chart",
                            pdfBytes = bytes
                        ).onFailure {
                            viewModel.showMessage(it.localizedMessage ?: "Could not open Print dialog.")
                        }
                    }
                }
            },
            onSaveChoreChartPdf = { childFilterId ->
                coroutineScope.launch {
                    val model = PrintableReportEngine.buildChoreChartModel(data, childFilterId)
                    val childName = data.children.firstOrNull { it.id == childFilterId }?.name
                    val bytes = withContext(Dispatchers.IO) {
                        TidyPayPdfExporter.renderChoreChartPdfBytes(model)
                    }
                    onSavePdfBytes(
                        bytes,
                        PrintableReportEngine.suggestedChoreChartFileName(model.familyName, childName)
                    )
                }
            },
            onShareChoreChartPdf = { childFilterId ->
                coroutineScope.launch {
                    val model = PrintableReportEngine.buildChoreChartModel(data, childFilterId)
                    val childName = data.children.firstOrNull { it.id == childFilterId }?.name
                    val fileName = PrintableReportEngine.suggestedChoreChartFileName(model.familyName, childName)
                    val res = withContext(Dispatchers.IO) {
                        TidyPayPdfExporter.renderChoreChartPdfBytes(model)
                    }
                    TidyPayPdfExporter.sharePdfBytes(
                        context = context,
                        fileName = fileName,
                        shareTitle = "${model.familyName} Weekly Chore Chart",
                        pdfBytes = res
                    ).onFailure {
                        viewModel.showMessage(it.localizedMessage ?: "Could not share PDF.")
                    }
                }
            },
            onPrintMonthlyStatement = { childFilterId, monthOffset ->
                val activity = BiometricAuthHelper.findFragmentActivity(context)
                if (activity == null) {
                    viewModel.showMessage("Print service is unavailable in this view.")
                } else {
                    coroutineScope.launch {
                        val model = PrintableReportEngine.buildMonthlyStatementModel(data, childFilterId, monthOffset)
                        val bytes = withContext(Dispatchers.IO) {
                            TidyPayPdfExporter.renderMonthlyStatementPdfBytes(model)
                        }
                        TidyPayPdfExporter.printPdfBytes(
                            activity = activity,
                            jobName = "${model.familyName} Statement ${model.monthLabel}",
                            pdfBytes = bytes
                        ).onFailure {
                            viewModel.showMessage(it.localizedMessage ?: "Could not open Print dialog.")
                        }
                    }
                }
            },
            onSaveMonthlyStatementPdf = { childFilterId, monthOffset ->
                coroutineScope.launch {
                    val model = PrintableReportEngine.buildMonthlyStatementModel(data, childFilterId, monthOffset)
                    val childName = data.children.firstOrNull { it.id == childFilterId }?.name
                    val bytes = withContext(Dispatchers.IO) {
                        TidyPayPdfExporter.renderMonthlyStatementPdfBytes(model)
                    }
                    onSavePdfBytes(
                        bytes,
                        PrintableReportEngine.suggestedStatementFileName(model.monthLabel, childName)
                    )
                }
            },
            onShareMonthlyStatementPdf = { childFilterId, monthOffset ->
                coroutineScope.launch {
                    val model = PrintableReportEngine.buildMonthlyStatementModel(data, childFilterId, monthOffset)
                    val childName = data.children.firstOrNull { it.id == childFilterId }?.name
                    val fileName = PrintableReportEngine.suggestedStatementFileName(model.monthLabel, childName)
                    val bytes = withContext(Dispatchers.IO) {
                        TidyPayPdfExporter.renderMonthlyStatementPdfBytes(model)
                    }
                    TidyPayPdfExporter.sharePdfBytes(
                        context = context,
                        fileName = fileName,
                        shareTitle = "${model.familyName} Statement (${model.monthLabel})",
                        pdfBytes = bytes
                    ).onFailure {
                        viewModel.showMessage(it.localizedMessage ?: "Could not share PDF.")
                    }
                }
            },
            preferredWidgetChildId = preferredWidgetChildId,
            onSelectWidgetChild = { childId ->
                onSelectWidgetChild(childId)
                TidyPayWidgetStore.setPreferredChildId(appContext, childId)
                coroutineScope.launch(Dispatchers.IO) {
                    TidyPayWidgetUpdater.syncAndNotify(appContext, data)
                }
                val label = data.children.firstOrNull { it.id == childId }?.name ?: "Active Child"
                viewModel.showMessage("Kid Widget now tracks $label.")
            },
            onPinKidWidget = {
                val pinned = TidyPayWidgetUpdater.requestPinKidWidget(context)
                if (pinned) {
                    viewModel.showMessage("Confirm on your home screen to place the Kid Progress widget.")
                } else {
                    viewModel.showMessage("Long-press your home screen → Widgets → TidyPay to add the Kid Progress widget.")
                }
            },
            onPinParentWidget = {
                val pinned = TidyPayWidgetUpdater.requestPinParentWidget(context)
                if (pinned) {
                    viewModel.showMessage("Confirm on your home screen to place the Parent Glance widget.")
                } else {
                    viewModel.showMessage("Long-press your home screen → Widgets → TidyPay to add the Parent Glance widget.")
                }
            },
            onSettlePaydayBatch = { ids, method, note, onDone ->
                viewModel.settlePaydayBatch(
                    childIds = ids,
                    pointsPerPound = data.settings.pointsPerPound,
                    payoutMethod = method,
                    note = note,
                    onComplete = { onDone() }
                )
            },
            onSharePaydayReceipt = onShareText,
            deepLinkInboxTick = deepLinkInboxTick,
            onOpenFairSpinner = onOpenFairSpinner,
            onRecordIrlCardSpend = { child, title, amt, allowAdvance, repay ->
                viewModel.recordIrlCardSpend(child, title, amt, allowAdvance, repay, data.settings)
            },
            onRecordGiftMoney = { child, occasion, amt, split ->
                viewModel.recordGiftMoney(child, occasion, amt, split, data.settings)
            },
            onReviewKidChoreProposal = { chore, accept, finalPence, screenMins, openToAll, note ->
                viewModel.reviewKidChoreProposal(
                    chore = chore,
                    accept = accept,
                    finalPence = finalPence,
                    finalScreenTimeMinutes = screenMins,
                    assignOpenToAll = openToAll,
                    declineNote = note,
                    pointsPerPound = data.settings.pointsPerPound
                )
            },
            onBulkEveningSignOff = { ids, periodFilter, approveChores ->
                viewModel.bulkEveningSignOff(ids, periodFilter, approveChores, data.settings)
            },
            onIssueAdvanceIou = { child, title, amt, repay, credit ->
                viewModel.issueAdvanceIou(child, title, amt, repay, credit, data.settings)
            },
            onForgiveOrReduceAdvanceIou = { child, reduce ->
                viewModel.forgiveOrReduceAdvanceIou(child, reduce, data.settings.currencySymbol)
            },
            onSetChildAllowancePause = { child, paused, reason ->
                viewModel.setChildAllowancePause(child, paused, reason)
            },
            onCopyStandardToSiblings = { title, desc, period, steps, school, team, reward, order, targetIds ->
                viewModel.copyStandardToSiblings(title, desc, period, steps, school, team, reward, order, targetIds)
            },
            onCopyAllStandardsBetweenChildren = { src, dst ->
                viewModel.copyAllStandardsBetweenChildren(src, dst)
            },
            onDuplicateChoreToSiblings = { chore, targetIds ->
                viewModel.duplicateChoreToSiblings(chore, targetIds)
            },
            onSaveChoreWithSchedule = { id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown, rotationIds, screenMins, activeDaysMask ->
                viewModel.saveChore(
                    id, title, desc, cat, pence, pts, rType, mins, cap,
                    sched, due, assigned, steps, cooldown, data.settings.pointsPerPound,
                    rotationIds, screenMins, activeDaysMask
                )
            },
            onSaveChoreWithPhotoProof = { id, title, desc, cat, pence, pts, rType, mins, cap, sched, due, assigned, steps, cooldown, rotationIds, screenMins, activeDaysMask, requiresPhoto ->
                viewModel.saveChore(
                    id, title, desc, cat, pence, pts, rType, mins, cap,
                    sched, due, assigned, steps, cooldown, data.settings.pointsPerPound,
                    rotationIds, screenMins, activeDaysMask, requiresPhoto
                )
            },
            onSaveStandardWithSchedule = { id, childId, title, desc, period, steps, school, team, reward, order, activeDaysMask ->
                viewModel.saveStandard(
                    id, childId, title, desc, period, steps,
                    school, team, reward, order, activeDaysMask
                )
            },
            onSaveStandardWithPhotoProof = { id, childId, title, desc, period, steps, school, team, reward, order, activeDaysMask, requiresPhoto ->
                viewModel.saveStandard(
                    id, childId, title, desc, period, steps,
                    school, team, reward, order, activeDaysMask, requiresPhoto
                )
            },
            onLogStandardAuditFailure = { std, note, beforeKey, afterKey, beforeAtMs, afterAtMs ->
                viewModel.logStandardAuditFailure(std, note, beforeKey, afterKey, beforeAtMs, afterAtMs)
            },
            onLogChoreAuditFailure = { chore, note, beforeKey, afterKey, beforeAtMs, afterAtMs ->
                viewModel.logChoreAuditFailure(chore, note, beforeKey, afterKey, beforeAtMs, afterAtMs)
            },
            onOverrideAuditFailure = { itemType, itemId, action, bonusPence, bonusPoints, note ->
                viewModel.overrideAuditFailure(itemType, itemId, action, bonusPence, bonusPoints, note)
            },
            onCopyStandardToSiblingsWithSchedule = { title, desc, period, steps, school, team, reward, order, targetIds, activeDaysMask ->
                viewModel.copyStandardToSiblings(
                    title, desc, period, steps, school, team,
                    reward, order, targetIds, activeDaysMask
                )
            },
            onRecordIrlCardSpendWithCategory = { child, title, amt, allowAdvance, repay, category ->
                viewModel.recordIrlCardSpend(
                    child, title, amt, allowAdvance, repay, data.settings, category
                )
            },
            onRecordIrlCardSpendWithSource = { child, title, amt, allowAdvance, repay, category, source ->
                viewModel.recordIrlCardSpend(
                    child, title, amt, allowAdvance, repay, data.settings, category, source
                )
            },
            onApprovePerkProposal = { proposalId, finalTitle, finalCost, finalCategory ->
                viewModel.approvePerkProposal(
                    proposalId = proposalId,
                    finalTitle = finalTitle,
                    finalCostPence = finalCost,
                    finalCategory = finalCategory,
                    pointsPerPound = data.settings.pointsPerPound
                )
            },
            onDismissPerkProposal = { proposalId ->
                viewModel.dismissPerkProposal(proposalId)
            },
            onSaveAutoPayday = { enabled, dayOfWeek, hour ->
                viewModel.saveAutoPaydaySettings(enabled, dayOfWeek, hour)
            },
            onUndoLastAutoPayday = {
                viewModel.undoLastAutoPaydayBatch()
            },
            onDismissAutoPaydayBanner = {
                viewModel.dismissAutoPaydayBanner()
            },
            onSetChildSickFreeze = { child, days ->
                viewModel.setChildSickFreeze(child, days)
            },
            onSetChildGroundedMode = { child, untilMs, reason, lockRewards, lockScreenTime ->
                viewModel.setChildGroundedMode(
                    child = child,
                    untilEpochMs = untilMs,
                    reason = reason,
                    lockRewards = lockRewards,
                    lockScreenTime = lockScreenTime
                )
            },
            onSetChildCustomWeeklyAllowance = { child, customPence ->
                viewModel.setChildCustomWeeklyAllowance(child, customPence, data.settings.currencySymbol)
            },
            onReplayHomeTour = onReplayHomeTour,
            hasPendingSetupRecoveryCode = !pendingSetupRecoveryCode.isNullOrBlank(),
            onViewPendingRecoveryCode = {
                viewModel.openPendingSetupRecoveryCode()
            },
            showAdminTour = !adminTourCompleted && pendingRecoveryCode == null,
            adminTourStepIndex = adminTourStepIndex,
            onAdminTourStepChange = onAdminTourStepChange,
            onSkipAdminTour = {
                TidyPayAppearancePreferences.setAdminHqTutorialDismissed(appContext, true)
            },
            onCompleteAdminTour = {
                TidyPayAppearancePreferences.setAdminHqTutorialDismissed(appContext, true)
            },
            onReplayAdminTour = onReplayAdminTour,
            showPairingNextStepCard = pairingNextStepPending &&
                !pairingCardDismissed &&
                data.children.isNotEmpty() &&
                !isCloudChildDevice,
            onDismissPairingNextStepCard = {
                TidyPayAppearancePreferences.setPairingCardDismissed(appContext, true)
                TidyPayAppearancePreferences.setPairingNextStepPending(appContext, false)
            },
            onViewAsChild = { child ->
                viewModel.selectChild(child.id)
                viewModel.lockParentMode()
            },
            onEnableCloudAndCreateInvite = { role, childId, childName ->
                viewModel.enableCloudSyncAndCreateInvite(role, childId, childName)
            }
        )
    }
}
