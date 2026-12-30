package com.example

import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.LocalProofStore
import com.example.data.PrintableReportEngine
import com.example.data.TidyPayPdfExporter
import com.example.data.TidyPayRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.ui.TidyPayViewModel
import com.example.ui.UiState
import com.example.ui.components.BiometricAuthHelper
import com.example.ui.components.ChildAvatarStoreContext
import com.example.ui.components.ChildSwitcherSheet
import com.example.ui.components.FairTurnSpinnerSheet
import com.example.ui.components.HomeSpotlightTourOverlay
import com.example.ui.components.HomeTourAnchorRegistry
import com.example.ui.components.HomeTourStep
import com.example.ui.components.KidChoreProposalDialog
import com.example.ui.components.KidPerkProposalSheet
import com.example.ui.components.LocalChildAvatarContext
import com.example.ui.components.LocalHomeTourAnchorRegistry
import com.example.ui.components.PlayReviewCoordinator
import com.example.ui.components.MilestoneConfettiOverlay
import com.example.ui.components.PinUnlockDialog
import com.example.ui.components.homeTourAnchor
import com.example.data.cloud.CloudSyncStatus
import com.example.ui.screens.DailyStandardsScreen
import com.example.ui.screens.DisconnectedChildDeviceScreen
import com.example.ui.screens.EarnMoneyScreen
import com.example.ui.screens.EarningsBreakdownSheet
import com.example.ui.screens.ForcePinResetDialog
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LinkChildDeviceDialog
import com.example.ui.screens.NearbyPairingSheet
import com.example.ui.screens.ParentModeScreen
import com.example.ui.screens.QuickSetupBottomSheet
import com.example.ui.screens.QuickSetupMode
import com.example.ui.screens.RecoveryCodeDisplayDialog
import com.example.ui.screens.RewardsShopScreen
import com.example.ui.screens.SavingsVaultScreen
import com.example.ui.screens.StandardsHistorySheet
import com.example.ui.theme.TidyCanvas
import com.example.ui.theme.TidyCardTranslucent
import com.example.ui.theme.TidyCardWhite
import com.example.ui.theme.TidyCobalt
import com.example.ui.theme.TidyHairline
import com.example.ui.theme.TidyPrimaryText
import com.example.ui.theme.TidyTintBorder
import com.example.ui.theme.TidyNavIndicator
import com.example.ui.theme.TidyNavyDeep
import com.example.ui.theme.TidyOutlineSubtle
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.TidyPayAppearancePreferences
import com.example.ui.theme.TidyPayTheme
import com.example.ui.theme.TidyTextMuted

import com.example.widget.TidyPayWidgetDeepLink
import com.example.widget.TidyPayWidgetStore
import com.example.widget.TidyPayWidgetUpdater

private data class ChildPushDeepLink(
    val destination: String,
    val childId: String?,
    val itemType: String? = null,
    val itemId: String? = null,
    val alertKind: String? = null
)

class MainActivity : FragmentActivity() {
    private val pendingWidgetNavState = mutableStateOf<ChildPushDeepLink?>(null)
    private val pendingCloudInviteCodeState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractWidgetNav(intent)
        extractCloudInviteCode(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.WHITE,
                android.graphics.Color.WHITE
            )
        )
        setContent {
            val themeMode by TidyPayAppearancePreferences.observe(this).collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            androidx.compose.runtime.DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.rgb(0x17, 0x18, 0x21))
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.WHITE,
                            android.graphics.Color.WHITE
                        )
                    }
                )
                onDispose {}
            }
            TidyPayTheme(darkTheme = darkTheme) {
                TidyPayApp(
                    pendingWidgetNav = pendingWidgetNavState.value,
                    onConsumeWidgetNav = { pendingWidgetNavState.value = null },
                    pendingCloudInviteCode = pendingCloudInviteCodeState.value,
                    onConsumeCloudInviteCode = { pendingCloudInviteCodeState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractWidgetNav(intent)
        extractCloudInviteCode(intent)
    }

    private fun extractWidgetNav(intent: Intent?) {
        val dest = intent?.getStringExtra(TidyPayWidgetDeepLink.EXTRA_DESTINATION)
        if (!dest.isNullOrBlank()) {
            val childId = intent.getStringExtra(TidyPayWidgetDeepLink.EXTRA_CHILD_ID)
            val itemType = intent.getStringExtra(TidyPayWidgetDeepLink.EXTRA_ITEM_TYPE)
            val itemId = intent.getStringExtra(TidyPayWidgetDeepLink.EXTRA_ITEM_ID)
            val alertKind = intent.getStringExtra(TidyPayWidgetDeepLink.EXTRA_ALERT_KIND)
            pendingWidgetNavState.value = ChildPushDeepLink(
                destination = dest,
                childId = childId,
                itemType = itemType,
                itemId = itemId,
                alertKind = alertKind
            )
            intent.removeExtra(TidyPayWidgetDeepLink.EXTRA_DESTINATION)
            intent.removeExtra(TidyPayWidgetDeepLink.EXTRA_CHILD_ID)
            intent.removeExtra(TidyPayWidgetDeepLink.EXTRA_ITEM_TYPE)
            intent.removeExtra(TidyPayWidgetDeepLink.EXTRA_ITEM_ID)
            intent.removeExtra(TidyPayWidgetDeepLink.EXTRA_ALERT_KIND)
        }
    }

    private fun extractCloudInviteCode(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme.equals("tidypay", ignoreCase = true) && uri.host.equals("join", ignoreCase = true)) {
            val candidate = com.example.data.cloud.InviteTokenPolicy.normalizeInviteInput(uri.toString())
            if (com.example.data.cloud.InviteTokenPolicy.isAcceptableRedeemToken(candidate)) {
                pendingCloudInviteCodeState.value = candidate
                intent.data = null
            }
        }
    }
}

private enum class TidyPayTab(
    val label: String,
    @DrawableRes val activeIconRes: Int,
    @DrawableRes val inactiveIconRes: Int,
    val testTag: String
) {
    HOME("Home", R.drawable.ic_nav_home_active, R.drawable.ic_nav_home_inactive, "nav_tab_home"),
    TASKS("Tasks", R.drawable.ic_nav_tasks_active, R.drawable.ic_nav_tasks_inactive, "nav_tab_tasks"),
    SAVINGS("Savings", R.drawable.ic_nav_savings_active, R.drawable.ic_nav_savings_inactive, "nav_tab_savings"),
    PERKS(TidyTerms.TERM_REWARDS, R.drawable.ic_nav_perks_active, R.drawable.ic_nav_perks_inactive, "nav_tab_perks")
}

@Composable
private fun TidyPayApp(
    pendingWidgetNav: ChildPushDeepLink? = null,
    onConsumeWidgetNav: () -> Unit = {},
    pendingCloudInviteCode: String? = null,
    onConsumeCloudInviteCode: () -> Unit = {}
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val snackbarHostState = remember { SnackbarHostState() }
    val proofStore = remember(appContext) { LocalProofStore(appContext) }
    var preferredWidgetChildId by remember(appContext) {
        mutableStateOf(TidyPayWidgetStore.getPreferredChildId(appContext))
    }

    val viewModel: TidyPayViewModel = viewModel(
        key = "tidypay_local_vm",
        factory = remember(appContext) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TidyPayViewModel(
                        repository = TidyPayRepository(appContext),
                        proofStore = proofStore,
                        appContext = appContext
                    ) as T
                }
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isParentMode by viewModel.isParentMode.collectAsStateWithLifecycle()
    val isParentLockGateVisible by viewModel.isParentLockGateVisible.collectAsStateWithLifecycle()
    val pinErrorMessage by viewModel.pinErrorMessage.collectAsStateWithLifecycle()
    val pinLockoutUntilMs by viewModel.pinLockoutUntilMs.collectAsStateWithLifecycle()
    val pendingRecoveryCode by viewModel.pendingRecoveryCodeToShow.collectAsStateWithLifecycle()
    val pendingSetupRecoveryCode by viewModel.pendingSetupRecoveryCode.collectAsStateWithLifecycle()
    val forcePinResetAfterRecovery by viewModel.forcePinResetAfterRecovery.collectAsStateWithLifecycle()
    val deviceOwnerChildId by viewModel.deviceOwnerChildId.collectAsStateWithLifecycle()
    val proofVersion by viewModel.proofVersion.collectAsStateWithLifecycle()
    val proofStorageBytes by viewModel.proofStorageBytes.collectAsStateWithLifecycle()
    val lastBehaviorUndo by viewModel.lastBehaviorUndo.collectAsStateWithLifecycle()
    val driveBackupBusy by viewModel.driveBackupBusy.collectAsStateWithLifecycle()
    val pendingDriveConsent by viewModel.pendingDriveConsentIntent.collectAsStateWithLifecycle()
    val pendingEncryptedImportUri by viewModel.pendingEncryptedImportUri.collectAsStateWithLifecycle()
    val encryptedImportError by viewModel.encryptedImportError.collectAsStateWithLifecycle()
    val pendingRestoreNeedingPin by viewModel.pendingRestoreNeedingPin.collectAsStateWithLifecycle()
    val restorePinError by viewModel.restorePinError.collectAsStateWithLifecycle()
    val nearbyState by viewModel.nearbyState.collectAsStateWithLifecycle()
    val cloudSession by viewModel.cloudSessionState.collectAsStateWithLifecycle()
    val isCloudDisconnected by viewModel.isCloudDisconnected.collectAsStateWithLifecycle()
    val resetHouseholdUiState by viewModel.resetHouseholdUiState.collectAsStateWithLifecycle()
    val pendingUndoAction by viewModel.pendingUndoAction.collectAsStateWithLifecycle()
    val celebrationEvent by viewModel.celebrationEvent.collectAsStateWithLifecycle()
    val credentialManager = remember(context) { androidx.credentials.CredentialManager.create(context) }

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showDailyStandardsScreen by rememberSaveable { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showExportPassphraseDialog by remember { mutableStateOf(false) }
    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }
    var showChildSwitcher by remember { mutableStateOf(false) }
    var showCalendarSheet by remember { mutableStateOf(false) }
    var showBreakdownSheet by remember { mutableStateOf(false) }
    var showChildNearbySheet by remember { mutableStateOf(false) }
    var showChildLinkDialog by remember { mutableStateOf(false) }
    var prefillChildLinkCode by remember { mutableStateOf("") }
    var showFairSpinnerSheet by remember { mutableStateOf(false) }
    var showKidProposalSheet by remember { mutableStateOf(false) }
    var showKidPerkProposalSheet by remember { mutableStateOf(false) }
    var deepLinkInboxTick by remember { mutableIntStateOf(0) }
    var deepLinkFocusItemType by remember { mutableStateOf<String?>(null) }
    var deepLinkFocusItemId by remember { mutableStateOf<String?>(null) }
    var deepLinkFocusTick by remember { mutableIntStateOf(0) }
    var quickSetupMode by remember { mutableStateOf<QuickSetupMode?>(null) }
    var homeTourStepIndex by rememberSaveable { mutableIntStateOf(0) }
    var adminTourStepIndex by rememberSaveable { mutableIntStateOf(0) }
    val homeTourCompleted by TidyPayAppearancePreferences
        .observeHomeTutorialDismissed(appContext)
        .collectAsStateWithLifecycle()
    val adminTourCompleted by TidyPayAppearancePreferences
        .observeAdminHqTutorialDismissed(appContext)
        .collectAsStateWithLifecycle()
    val pairingCardDismissed by TidyPayAppearancePreferences
        .observePairingCardDismissed(appContext)
        .collectAsStateWithLifecycle()
    val pairingNextStepPending by TidyPayAppearancePreferences
        .observePairingNextStepPending(appContext)
        .collectAsStateWithLifecycle()
    val homeTourRegistry = remember { HomeTourAnchorRegistry() }

    val lifecycleOwner = LocalLifecycleOwner.current
    val hostActivity = remember(context) { BiometricAuthHelper.findFragmentActivity(context) }
    DisposableEffect(lifecycleOwner, viewModel, hostActivity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    val isConfigChange = hostActivity?.isChangingConfigurations == true
                    viewModel.onAppMovedToBackground(isChangingConfigurations = isConfigChange)
                }
                Lifecycle.Event.ON_START -> {
                    viewModel.refreshLocalClock()
                    if (viewModel.onAppReturnedToForeground()) {
                        showPinDialog = false
                        showChildSwitcher = false
                        viewModel.showMessage("Admin HQ locked automatically.")
                    }
                }
                Lifecycle.Event.ON_RESUME -> viewModel.refreshLocalClock()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        while (true) {
            kotlinx.coroutines.delay(30_000L)
            viewModel.refreshLocalClock()
            if (viewModel.checkParentInactivity()) {
                showPinDialog = false
                showChildSwitcher = false
                viewModel.showMessage("Admin HQ locked after inactivity.")
            }
        }
    }

    val driveConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.handleDriveConsentResult(data = result.data, resultCode = result.resultCode)
    }

    val exportVaultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val pass = pendingExportPassphrase
        pendingExportPassphrase = null
        if (uri != null) viewModel.exportLocalVaultToUri(uri, passphrase = pass)
    }

    val coroutineScope = rememberCoroutineScope()
    var pendingPdfBytesToSave by remember { mutableStateOf<ByteArray?>(null) }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bytes = pendingPdfBytesToSave
        pendingPdfBytesToSave = null
        if (uri != null && bytes != null) {
            coroutineScope.launch {
                val res = withContext(Dispatchers.IO) {
                    TidyPayPdfExporter.writePdfBytesToUri(appContext, uri, bytes)
                }
                res.onSuccess { viewModel.showMessage("PDF saved cleanly!") }
                    .onFailure { viewModel.showMessage(it.localizedMessage ?: "Could not save PDF.") }
            }
        }
    }

    val importVaultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importLocalVaultFromUri(uri)
    }

    LaunchedEffect(pendingDriveConsent) {
        val pendingIntent = pendingDriveConsent ?: return@LaunchedEffect
        runCatching {
            driveConsentLauncher.launch(IntentSenderRequest.Builder(pendingIntent).build())
        }.onFailure {
            viewModel.clearPendingDriveConsent()
            viewModel.showMessage("Could not launch Google Drive authorization prompt.")
        }
    }

    LaunchedEffect(snackbarMsg, pendingUndoAction) {
        val undoCmd = pendingUndoAction
        val msg = snackbarMsg
        if (undoCmd != null) {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = undoCmd.label,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.executePendingUndo()
            } else {
                viewModel.clearPendingUndo()
            }
            if (msg == undoCmd.label) {
                viewModel.clearSnackbar()
            }
        } else if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val shareText: (String) -> Unit = { text ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "TidyPay Payout Summary")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share Payout Summary"))
    }

    CompositionLocalProvider(
        LocalChildAvatarContext provides ChildAvatarStoreContext(
            proofStore = proofStore,
            proofVersion = proofVersion
        ),
        LocalHomeTourAnchorRegistry provides homeTourRegistry
    ) {
    when (val state = uiState) {
        is UiState.Loading -> {
            // Instant zero-I/O, zero-custom-font backdrop matching V3 light status bar
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TidyCanvas),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.tidypay_logo),
                        contentDescription = "TidyPay logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                    Text(
                        text = "TidyPay",
                        color = TidyNavyDeep,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 30.sp
                    )
                }
            }
        }

        is UiState.Error -> {
            Surface(color = TidyCanvas, modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Local Storage Issue", style = MaterialTheme.typography.headlineSmall, color = TidyNavyDeep)
                        Text(state.message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        is UiState.Success -> {
            val data = state.data
            val isSetupPreview = !data.settings.onboarded || data.children.isEmpty()

            val previewChild = remember {
                com.example.data.ChildProfile(
                    id = "__preview_setup__",
                    name = "there",
                    initial = "T",
                    avatarColorHex = "#5B4FE9",
                    balancePence = 0L,
                    savedGoalPence = 0L,
                    savingsGoalTargetPence = 2000L
                )
            }

            val isKidLockedDevice = !isSetupPreview &&
                deviceOwnerChildId.isNotBlank() &&
                data.children.any { it.id == deviceOwnerChildId }
            val activeChild = when {
                isSetupPreview -> previewChild
                isKidLockedDevice -> data.children.first { it.id == deviceOwnerChildId }
                else -> data.activeChild ?: data.children.first()
            }
            val displayData = remember(data, isSetupPreview, activeChild) {
                if (isSetupPreview) data.copy(activeChild = activeChild) else data
            }
            val canEditActive = !isSetupPreview && viewModel.canEditChild(activeChild.id)

            LaunchedEffect(isKidLockedDevice, deviceOwnerChildId, data.activeChild?.id) {
                if (isKidLockedDevice && data.activeChild?.id != deviceOwnerChildId) {
                    viewModel.selectChild(deviceOwnerChildId)
                }
            }

            // Keep Home Screen Widgets automatically in sync whenever household data changes
            LaunchedEffect(data, preferredWidgetChildId, isSetupPreview) {
                withContext(Dispatchers.IO) {
                    if (!isSetupPreview) {
                        TidyPayWidgetUpdater.syncAndNotify(appContext, data)
                    } else {
                        TidyPayWidgetUpdater.clearAndNotify(appContext)
                    }
                }
            }

            val isDisconnectedChildDevice = isCloudDisconnected ||
                (cloudSession.syncStatus == CloudSyncStatus.DISCONNECTED)
            val isCloudChildDevice = viewModel.isCloudChildDevice()

            LaunchedEffect(isDisconnectedChildDevice, isCloudChildDevice) {
                if (isDisconnectedChildDevice || isCloudChildDevice) {
                    if (isParentMode || isParentLockGateVisible) viewModel.lockParentMode()
                    showPinDialog = false
                    quickSetupMode = null
                    showDailyStandardsScreen = false
                }
            }

            // Open just-in-time PIN + first-child setup when uninitialized; otherwise unlock Admin HQ
            val openParentModeGate: () -> Unit = {
                if (isDisconnectedChildDevice) {
                    viewModel.showMessage("This device is disconnected. Re-link with a parent's code or reset local data.")
                } else if (viewModel.isCloudChildDevice()) {
                    viewModel.showMessage("Admin HQ is managed on a parent device in Cloud Sync.")
                } else if (isSetupPreview && !data.settings.hasHashedPin) {
                    quickSetupMode = QuickSetupMode.PIN_FIRST
                } else if (isSetupPreview) {
                    quickSetupMode = QuickSetupMode.CHILD_FIRST
                } else {
                    val activity = BiometricAuthHelper.findFragmentActivity(context)
                    val canLaunchBiometric = data.settings.biometricUnlockEnabled &&
                        BiometricAuthHelper.canUseBiometric(context)
                    if (canLaunchBiometric && activity != null) {
                        BiometricAuthHelper.showParentUnlockPrompt(
                            activity = activity,
                            onSuccess = { viewModel.unlockParentModeBiometric() },
                            onUsePinFallback = {
                                viewModel.clearPinFeedback()
                                showPinDialog = true
                            },
                            onCancelled = { /* Stay on current screen when parent dismisses scanner */ },
                            onError = { err ->
                                viewModel.clearPinFeedback()
                                if (err.isNotBlank()) viewModel.showMessage(err)
                                showPinDialog = true
                            }
                        )
                    } else {
                        viewModel.clearPinFeedback()
                        showPinDialog = true
                    }
                }
            }

            // Handle one-tap Home Screen Widget and child OS push notification deep links
            LaunchedEffect(pendingWidgetNav) {
                val nav = pendingWidgetNav ?: return@LaunchedEffect
                if (!nav.childId.isNullOrBlank() && !isKidLockedDevice && data.children.any { it.id == nav.childId }) {
                    viewModel.selectChild(nav.childId)
                }
                when (nav.destination) {
                    TidyPayWidgetDeepLink.DEST_HOME -> {
                        if (isParentMode || isParentLockGateVisible) viewModel.lockParentMode()
                        showDailyStandardsScreen = false
                        selectedTabIndex = 0
                        if (!nav.itemId.isNullOrBlank()) {
                            deepLinkFocusItemType = nav.itemType
                            deepLinkFocusItemId = nav.itemId
                            deepLinkFocusTick++
                        }
                    }
                    TidyPayWidgetDeepLink.DEST_TASKS -> {
                        if (isParentMode || isParentLockGateVisible) viewModel.lockParentMode()
                        showDailyStandardsScreen = false
                        selectedTabIndex = 1
                        if (!nav.itemId.isNullOrBlank() && nav.itemType == "chore") {
                            selectedTabIndex = 0
                            deepLinkFocusItemType = nav.itemType
                            deepLinkFocusItemId = nav.itemId
                            deepLinkFocusTick++
                        }
                    }
                    TidyPayWidgetDeepLink.DEST_SAVINGS -> {
                        if (isParentMode || isParentLockGateVisible) viewModel.lockParentMode()
                        showDailyStandardsScreen = false
                        selectedTabIndex = 2
                    }
                    TidyPayWidgetDeepLink.DEST_STANDARDS -> {
                        if (isParentMode || isParentLockGateVisible) viewModel.lockParentMode()
                        if (!nav.itemId.isNullOrBlank()) {
                            selectedTabIndex = 0
                            showDailyStandardsScreen = false
                            deepLinkFocusItemType = nav.itemType ?: "standard"
                            deepLinkFocusItemId = nav.itemId
                            deepLinkFocusTick++
                        } else {
                            selectedTabIndex = 0
                            showDailyStandardsScreen = true
                        }
                    }
                    TidyPayWidgetDeepLink.DEST_ADMIN -> {
                        deepLinkInboxTick++
                        if (!isParentMode && !isParentLockGateVisible) openParentModeGate()
                    }
                }
                onConsumeWidgetNav()
            }

            // Handle QR-scanned or shared household invite deep links (tidypay://join/<token>)
            // Always require explicit confirmation in LinkChildDeviceDialog (never auto-redeem)
            LaunchedEffect(pendingCloudInviteCode) {
                val code = pendingCloudInviteCode ?: return@LaunchedEffect
                prefillChildLinkCode = code
                showChildLinkDialog = true
                onConsumeCloudInviteCode()
            }

            val density = LocalDensity.current
            val containerWidthDp = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
            val useNavigationRail = containerWidthDp >= 600.dp
            val showPrimaryNav = !isDisconnectedChildDevice && !isParentMode && !isParentLockGateVisible && !showDailyStandardsScreen

            Scaffold(
                containerColor = TidyCanvas,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.navigationBars,
                bottomBar = {
                    if (showPrimaryNav && !useNavigationRail) {
                        Surface(
                            color = TidyCardWhite,
                            shadowElevation = 0.dp
                        ) {
                            Column {
                                HorizontalDivider(color = TidyHairline, thickness = 0.5.dp)
                                NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
                                    TidyPayTab.entries.forEachIndexed { idx, tab ->
                                        val selected = selectedTabIndex == idx
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { selectedTabIndex = idx },
                                            icon = {
                                                Icon(
                                                    painter = painterResource(
                                                        id = if (selected) tab.activeIconRes else tab.inactiveIconRes
                                                    ),
                                                    contentDescription = tab.label,
                                                    tint = if (selected) TidyPrimaryText else TidyTextMuted,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = TidyPrimaryText,
                                                selectedTextColor = TidyPrimaryText,
                                                unselectedIconColor = TidyTextMuted,
                                                unselectedTextColor = TidyTextMuted,
                                                indicatorColor = TidyNavIndicator
                                            ),
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                ) {
                    if (showPrimaryNav && useNavigationRail) {
                        NavigationRail(
                            containerColor = TidyCardWhite,
                            modifier = Modifier.statusBarsPadding()
                        ) {
                            Spacer(modifier = Modifier.height(16.dp))
                            TidyPayTab.entries.forEachIndexed { idx, tab ->
                                val selected = selectedTabIndex == idx
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTabIndex = idx },
                                    icon = {
                                        Icon(
                                            painter = painterResource(
                                                id = if (selected) tab.activeIconRes else tab.inactiveIconRes
                                            ),
                                            contentDescription = tab.label,
                                            tint = if (selected) TidyPrimaryText else TidyTextMuted,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = TidyPrimaryText,
                                        selectedTextColor = TidyPrimaryText,
                                        unselectedIconColor = TidyTextMuted,
                                        unselectedTextColor = TidyTextMuted,
                                        indicatorColor = TidyNavIndicator
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .width(0.5.dp)
                                .fillMaxHeight()
                                .background(TidyHairline)
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when {
                            isDisconnectedChildDevice -> {
                                DisconnectedChildDeviceScreen(
                                    statusMessage = cloudSession.statusMessage,
                                    onOpenReLink = {
                                        prefillChildLinkCode = ""
                                        showChildLinkDialog = true
                                    },
                                    onResetLocalDevice = {
                                        viewModel.resetDisconnectedChildDevice(credentialManager)
                                    }
                                )
                            }

                            isParentLockGateVisible && !isSetupPreview -> {
                                com.example.ui.screens.ParentLockGateScreen(
                                    familyName = data.settings.familyName,
                                    activeChildName = activeChild.name.takeIf { it.isNotBlank() && !isSetupPreview },
                                    biometricEnabled = data.settings.biometricUnlockEnabled,
                                    hasRecoveryCode = data.settings.hasRecoveryCode,
                                    errorMessage = pinErrorMessage,
                                    lockoutUntilMs = pinLockoutUntilMs,
                                    onUnlockWithBiometric = { viewModel.unlockParentModeBiometric() },
                                    onSubmitPin = { enteredPin -> viewModel.verifyAndUnlockParentMode(enteredPin) },
                                    onSubmitRecoveryCode = { code -> viewModel.recoverParentModeWithCode(code) },
                                    onClearError = { viewModel.clearPinFeedback() },
                                    onSwitchToChildView = {
                                        viewModel.lockParentMode()
                                        showDailyStandardsScreen = false
                                        selectedTabIndex = 0
                                    },
                                    onShowMessage = { msg -> viewModel.showMessage(msg) },
                                    children = if (isKidLockedDevice) emptyList() else data.children,
                                    onSwitchToSpecificChild = if (isKidLockedDevice) null else { targetChild ->
                                        viewModel.selectChild(targetChild.id)
                                        viewModel.lockParentMode()
                                        showDailyStandardsScreen = false
                                        selectedTabIndex = 0
                                    }
                                )
                            }

                            isParentMode -> {
                                AdminHqHost(
                                    viewModel = viewModel,
                                    data = data,
                                    context = context,
                                    appContext = appContext,
                                    coroutineScope = coroutineScope,
                                    credentialManager = credentialManager,
                                    proofStore = proofStore,
                                    proofVersion = proofVersion,
                                    proofStorageBytes = proofStorageBytes,
                                    deviceOwnerChildId = deviceOwnerChildId,
                                    lastBehaviorUndo = lastBehaviorUndo,
                                    driveBackupBusy = driveBackupBusy,
                                    resetHouseholdUiState = resetHouseholdUiState,
                                    cloudSession = cloudSession,
                                    nearbyState = nearbyState,
                                    preferredWidgetChildId = preferredWidgetChildId,
                                    deepLinkInboxTick = deepLinkInboxTick,
                                    pendingSetupRecoveryCode = pendingSetupRecoveryCode,
                                    pendingRecoveryCode = pendingRecoveryCode,
                                    adminTourCompleted = adminTourCompleted,
                                    adminTourStepIndex = adminTourStepIndex,
                                    pairingNextStepPending = pairingNextStepPending,
                                    pairingCardDismissed = pairingCardDismissed,
                                    isCloudChildDevice = isCloudChildDevice,
                                    onShareText = { shareText(it) },
                                    onOpenExportPassphrase = { showExportPassphraseDialog = true },
                                    onLaunchImportVault = {
                                        importVaultLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    onSavePdfBytes = { bytes, fileName ->
                                        pendingPdfBytesToSave = bytes
                                        exportPdfLauncher.launch(fileName)
                                    },
                                    onSelectWidgetChild = { preferredWidgetChildId = it },
                                    onOpenFairSpinner = { showFairSpinnerSheet = true },
                                    onReplayHomeTour = {
                                        homeTourStepIndex = 0
                                        TidyPayAppearancePreferences.setHomeTutorialDismissed(appContext, false)
                                        viewModel.lockParentMode()
                                        showDailyStandardsScreen = false
                                        selectedTabIndex = 0
                                    },
                                    onAdminTourStepChange = { adminTourStepIndex = it },
                                    onReplayAdminTour = {
                                        adminTourStepIndex = 0
                                        TidyPayAppearancePreferences.setAdminHqTutorialDismissed(appContext, false)
                                    }
                                )
                            }

                            showDailyStandardsScreen -> {
                                BackHandler { showDailyStandardsScreen = false }
                                DailyStandardsScreen(
                                    data = data,
                                    canEdit = canEditActive,
                                    proofStore = proofStore,
                                    proofVersion = proofVersion,
                                    onProofUpdated = { viewModel.notifyProofUpdated() },
                                    onStandardProofAttached = { _, _ -> viewModel.onStandardProofSaved() },
                                    onBack = { showDailyStandardsScreen = false },
                                    onToggleStandard = { std -> viewModel.toggleStandard(std, data.standards) },
                                    onSetStandardState = { std, target -> viewModel.setStandardState(std, target, data.standards) },
                                    onCompleteAllToday = {
                                        viewModel.completeTodayStandards(activeChild, data.activeChildStandards, data.settings)
                                    },
                                    onSuggestJob = { showKidProposalSheet = true }
                                )
                            }

                            else -> {
                                AnimatedContent(
                                    targetState = TidyPayTab.entries[selectedTabIndex],
                                    transitionSpec = {
                                        val forward = targetState.ordinal >= initialState.ordinal
                                        val enter = slideInHorizontally(
                                            animationSpec = spring(
                                                dampingRatio = 0.86f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ) { width -> if (forward) width / 12 else -width / 12 } + fadeIn(tween(180))
                                        val exit = slideOutHorizontally(
                                            animationSpec = tween(150)
                                        ) { width -> if (forward) -width / 14 else width / 14 } + fadeOut(tween(130))
                                        enter togetherWith exit
                                    },
                                    label = "primary_tab_transition"
                                ) { tab ->
                                    when (tab) {
                                        TidyPayTab.HOME -> HomeDashboardScreen(
                                            data = displayData,
                                            canEditActiveChild = canEditActive,
                                            isKidLockedDevice = isKidLockedDevice,
                                            proofStore = proofStore,
                                            proofVersion = proofVersion,
                                            onProofUpdated = { viewModel.notifyProofUpdated() },
                                            onSwitchChildClick = { showChildSwitcher = true },
                                            onParentLockClick = openParentModeGate,
                                            onToggleStandard = { std -> if (!isSetupPreview) viewModel.toggleStandard(std, data.standards) else quickSetupMode = QuickSetupMode.CHILD_FIRST },
                                            onSetStandardState = { std, target -> if (!isSetupPreview) viewModel.setStandardState(std, target, data.standards) else quickSetupMode = QuickSetupMode.CHILD_FIRST },
                                            onOpenDailyStandards = { if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST else showDailyStandardsScreen = true },
                                            onOpenCalendarHistory = { if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST else showCalendarSheet = true },
                                            onOpenEarningsBreakdown = { if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST else showBreakdownSheet = true },
                                            onOpenEarnTab = { selectedTabIndex = 1 },
                                            onOpenSavingsTab = { selectedTabIndex = 2 },
                                            onOpenPerksTab = { selectedTabIndex = 3 },
                                            onSharePaydaySummary = { if (!isSetupPreview) shareText(viewModel.buildPayoutShareText(data)) else quickSetupMode = QuickSetupMode.CHILD_FIRST },
                                            onSubmitSpotCheck = { spotId, count -> if (!isSetupPreview) viewModel.submitSpotCheck(spotId, count) },
                                            onSubmitIssueAppeal = { issueId, note -> if (!isSetupPreview) viewModel.submitIssueAppeal(issueId, note) },
                                            onDismissNotice = { id -> if (!isSetupPreview) viewModel.dismissNotice(id) },
                                            onOpenFairSpinner = { if (!isSetupPreview) showFairSpinnerSheet = true else quickSetupMode = QuickSetupMode.CHILD_FIRST },
                                            onSuggestJob = { if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST else showKidProposalSheet = true },
                                            isSetupPreview = isSetupPreview,
                                            onAddFirstChildClick = {
                                                quickSetupMode = if (data.settings.hasHashedPin) {
                                                    QuickSetupMode.CHILD_FIRST
                                                } else {
                                                    QuickSetupMode.PIN_FIRST
                                                }
                                            },
                                            onLinkDeviceClick = {
                                                prefillChildLinkCode = ""
                                                showChildLinkDialog = true
                                            },
                                            deepLinkFocusItemType = deepLinkFocusItemType,
                                            deepLinkFocusItemId = deepLinkFocusItemId,
                                            deepLinkFocusTick = deepLinkFocusTick,
                                            onConsumeDeepLinkFocus = {
                                                deepLinkFocusItemType = null
                                                deepLinkFocusItemId = null
                                            },
                                            onCompleteAllToday = {
                                                if (isSetupPreview) {
                                                    quickSetupMode = QuickSetupMode.CHILD_FIRST
                                                } else {
                                                    viewModel.completeTodayStandards(activeChild, data.activeChildStandards, data.settings)
                                                }
                                            },
                                            onStandardProofAttached = { _, _ ->
                                                if (!isSetupPreview) viewModel.onStandardProofSaved()
                                            }
                                        )

                                        TidyPayTab.TASKS -> EarnMoneyScreen(
                                            data = displayData,
                                            canEditActiveChild = canEditActive,
                                            proofStore = proofStore,
                                            proofVersion = proofVersion,
                                            onBackClick = { selectedTabIndex = 0 },
                                            onClaimChore = { chore -> if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST else viewModel.claimChore(chore, activeChild) },
                                            onReleaseChore = { chore -> if (!isSetupPreview) viewModel.releaseChore(chore) },
                                            onSubmitChoreForApproval = { chore -> if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST else viewModel.submitChoreForApproval(chore, activeChild) },
                                            onChorePhotoAttached = { choreId, isBefore -> if (!isSetupPreview) viewModel.markChorePhotoAttached(choreId, isBefore) },
                                            onOpenParentMode = openParentModeGate,
                                            onStartChoreTimer = { choreId -> if (!isSetupPreview) viewModel.startChoreTimer(choreId) },
                                            onPauseChoreTimer = { choreId -> if (!isSetupPreview) viewModel.pauseChoreTimer(choreId) },
                                            onResetChoreTimer = { choreId -> if (!isSetupPreview) viewModel.resetChoreTimer(choreId) },
                                            onSubmitJobProposal = { title, suggestedPence, desc, screenMins ->
                                                if (isSetupPreview) {
                                                    quickSetupMode = QuickSetupMode.CHILD_FIRST
                                                } else {
                                                    viewModel.submitKidChoreProposal(
                                                        child = activeChild,
                                                        title = title,
                                                        suggestedPence = suggestedPence,
                                                        description = desc,
                                                        screenTimeMinutes = screenMins,
                                                        settings = data.settings
                                                    )
                                                }
                                            }
                                        )

                                        TidyPayTab.SAVINGS -> SavingsVaultScreen(
                                            data = displayData,
                                            canEditActiveChild = canEditActive,
                                            onRequestCashoutOrVoucher = { label, amt ->
                                                if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST
                                                else viewModel.requestCashoutOrVoucher(activeChild, label, amt, data.settings.pointsPerPound)
                                            },
                                            onTransferVault = { delta ->
                                                if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST
                                                else viewModel.transferSavingsVault(activeChild, delta, data.settings.currencySymbol, data.settings)
                                            },
                                            onUpdateSavingsGoal = { name, target ->
                                                if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST
                                                else viewModel.updateSavingsGoal(activeChild.id, name, target)
                                            },
                                            onOpenParentMode = openParentModeGate,
                                            onDonateFromGiveJar = { cause, amount ->
                                                if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST
                                                else viewModel.donateFromGiveJar(activeChild, cause, amount, data.settings.currencySymbol)
                                            },
                                            onContributeSharedGoal = { amount ->
                                                if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST
                                                else viewModel.contributeToSharedFamilyGoal(activeChild, amount, data.settings)
                                            },
                                            proofStore = proofStore,
                                            proofVersion = proofVersion,
                                            onSaveWishItem = { id, title, targetPence, category, notes, priority, pickedUri, keepPhoto ->
                                                if (isSetupPreview) {
                                                    quickSetupMode = QuickSetupMode.CHILD_FIRST
                                                } else {
                                                    viewModel.saveWishItem(
                                                        wishId = id,
                                                        childId = activeChild.id,
                                                        title = title,
                                                        targetPence = targetPence,
                                                        category = category,
                                                        notes = notes,
                                                        priority = priority,
                                                        pickedPhotoUri = pickedUri,
                                                        keepExistingPhoto = keepPhoto
                                                    )
                                                }
                                            },
                                            onPromoteWishToVaultGoal = { wish ->
                                                if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST
                                                else viewModel.promoteWishToSavingsGoal(activeChild, wish, data.settings.currencySymbol)
                                            },
                                            onToggleWishPurchased = { wish ->
                                                if (!isSetupPreview) viewModel.toggleWishPurchased(wish)
                                            },
                                            onDeleteWishItem = { wish ->
                                                if (!isSetupPreview) viewModel.deleteWishItem(wish)
                                            }
                                        )

                                        TidyPayTab.PERKS -> RewardsShopScreen(
                                            data = displayData,
                                            canEditActiveChild = canEditActive,
                                            onRedeemReward = { reward ->
                                                if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST
                                                else viewModel.redeemReward(activeChild, reward, data.settings.pointsPerPound)
                                            },
                                            onOpenParentMode = openParentModeGate,
                                            onStartScreenSession = { mins, label ->
                                                if (!isSetupPreview) viewModel.startScreenTimeSession(activeChild, mins, label)
                                            },
                                            onPauseScreenSession = {
                                                if (!isSetupPreview) viewModel.pauseScreenTimeSession(activeChild)
                                            },
                                            onResumeScreenSession = {
                                                if (!isSetupPreview) viewModel.resumeScreenTimeSession(activeChild)
                                            },
                                            onEndScreenSession = { refund ->
                                                if (!isSetupPreview) viewModel.endScreenTimeSession(activeChild, refund)
                                            },
                                            onScreenSessionExpired = {
                                                if (!isSetupPreview) viewModel.completeExpiredScreenTimeSession(activeChild)
                                            },
                                            onSuggestPerk = { if (isSetupPreview) quickSetupMode = QuickSetupMode.CHILD_FIRST else showKidPerkProposalSheet = true }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showPinDialog) {
                PinUnlockDialog(
                    externalError = pinErrorMessage,
                    lockoutUntilEpochMs = pinLockoutUntilMs,
                    onVerifyPin = { enteredPin ->
                        viewModel.verifyAndUnlockParentMode(enteredPin) { res ->
                            if (res is com.example.data.PinVerificationResult.Success) {
                                showPinDialog = false
                            }
                        }
                    },
                    onClearExternalError = { viewModel.clearPinFeedback() },
                    biometricEnabled = data.settings.biometricUnlockEnabled,
                    onBiometricUnlocked = {
                        viewModel.unlockParentModeBiometric()
                        showPinDialog = false
                    },
                    hasRecoveryCode = data.settings.hasRecoveryCode,
                    onSubmitRecoveryCode = { code ->
                        viewModel.recoverParentModeWithCode(code) { ok ->
                            if (ok) showPinDialog = false
                        }
                    },
                    onDismiss = {
                        viewModel.clearPinFeedback()
                        showPinDialog = false
                    },
                    onUnlocked = {
                        showPinDialog = false
                    }
                )
            }

            pendingRecoveryCode?.let { code ->
                RecoveryCodeDisplayDialog(
                    recoveryCode = code,
                    onDismiss = { viewModel.dismissRecoveryCodeDialog() }
                )
            }

            if (forcePinResetAfterRecovery && isParentMode) {
                ForcePinResetDialog(
                    onSaveNewPin = { newPin -> viewModel.updateParentPin(newPin) },
                    onDismissLater = { viewModel.dismissForcePinResetDialog() }
                )
            }

            if (showExportPassphraseDialog) {
                com.example.ui.screens.ExportBackupPassphraseDialog(
                    onConfirmEncrypted = { pass ->
                        showExportPassphraseDialog = false
                        pendingExportPassphrase = pass
                        exportVaultLauncher.launch("tidypay_vault_backup.tidypay.json")
                    },
                    onConfirmUnencrypted = {
                        showExportPassphraseDialog = false
                        pendingExportPassphrase = null
                        exportVaultLauncher.launch("tidypay_vault_backup.json")
                    },
                    onDismiss = {
                        showExportPassphraseDialog = false
                        pendingExportPassphrase = null
                    }
                )
            }

            if (pendingEncryptedImportUri != null) {
                com.example.ui.screens.ImportBackupPassphraseDialog(
                    errorMessage = encryptedImportError,
                    onUnlockAndImport = { pass ->
                        viewModel.submitEncryptedImportPassphrase(pass)
                    },
                    onDismiss = {
                        viewModel.dismissEncryptedImportPrompt()
                    }
                )
            }

            pendingRestoreNeedingPin?.let { pending ->
                com.example.ui.screens.RestoreBackupPinSetupDialog(
                    familyName = pending.snapshot.settings.familyName,
                    externalError = restorePinError,
                    onClearExternalError = { viewModel.clearRestorePinError() },
                    onConfirmPinAndRestore = { newPin ->
                        viewModel.completePendingRestoreWithNewPin(newPin)
                    },
                    onCancel = {
                        viewModel.dismissPendingRestorePinSetup()
                    }
                )
            }

            if (showChildSwitcher) {
                ChildSwitcherSheet(
                    children = data.children,
                    activeChildId = if (isSetupPreview) null else activeChild.id,
                    currencySymbol = data.settings.currencySymbol,
                    isKidLockedDevice = isKidLockedDevice,
                    onSelectChild = { viewModel.selectChild(it) },
                    onOpenParentMode = openParentModeGate,
                    onOpenNearbySync = {
                        prefillChildLinkCode = ""
                        showChildLinkDialog = true
                    },
                    onOpenCalendarHistory = if (isSetupPreview) null else ({ showCalendarSheet = true }),
                    onOpenFairSpinner = if (isSetupPreview) null else ({ showFairSpinnerSheet = true }),
                    onAvatarUpdated = { viewModel.notifyProofUpdated() },
                    onAddFirstChildClick = if (isSetupPreview) ({
                        quickSetupMode = if (data.settings.hasHashedPin) {
                            QuickSetupMode.CHILD_FIRST
                        } else {
                            QuickSetupMode.PIN_FIRST
                        }
                    }) else null,
                    onDismiss = { showChildSwitcher = false }
                )
            }

            if (showChildLinkDialog && !showPinDialog) {
                val hasLinkedHousehold = !isDisconnectedChildDevice && (
                    cloudSession.isLinkedToHousehold ||
                    (!isSetupPreview && data.settings.hasHashedPin)
                )
                LinkChildDeviceDialog(
                    cloudSession = cloudSession,
                    initialCode = prefillChildLinkCode,
                    hasLinkedHousehold = hasLinkedHousehold,
                    isParentModeUnlocked = isParentMode,
                    onRequestParentUnlock = openParentModeGate,
                    onGoogleSignInSuccess = { viewModel.onCloudSignInSuccess() },
                    onGoogleSignInError = { msg -> viewModel.showMessage(msg) },
                    onJoinWithCode = { code -> viewModel.redeemCloudInvite(code) },
                    onOpenOfflineNearbySync = { showChildNearbySheet = true },
                    onDismiss = {
                        showChildLinkDialog = false
                        prefillChildLinkCode = ""
                    }
                )
            }

            if (showChildNearbySheet) {
                NearbyPairingSheet(
                    isParentHub = false,
                    familyName = if (isSetupPreview) "" else data.settings.familyName,
                    children = data.children,
                    nearbyState = nearbyState,
                    onStartParentAdvertising = { _, _ -> },
                    onStartChildDiscovery = {
                        if (isSetupPreview) viewModel.startChildNearbyDiscovery()
                        else viewModel.startChildNearbyDiscovery(activeChild.name)
                    },
                    onConnectToParent = { endpointId -> viewModel.connectToDiscoveredParent(endpointId) },
                    onAcceptAuth = { viewModel.acceptNearbyPairing() },
                    onRejectAuth = { viewModel.rejectNearbyPairing() },
                    onSyncNow = { viewModel.syncConnectedNearbyPeer() },
                    onStopAndDismiss = {
                        viewModel.stopNearbySession()
                        showChildNearbySheet = false
                    }
                )
            }

            quickSetupMode?.let { mode ->
                QuickSetupBottomSheet(
                    mode = mode,
                    hasExistingPin = data.settings.hasHashedPin,
                    initialFamilyName = data.settings.familyName,
                    initialCurrencySymbol = data.settings.currencySymbol,
                    onLinkChildDevice = {
                        prefillChildLinkCode = ""
                        showChildLinkDialog = true
                    },
                    onCompleteSetup = { familyName, pin, currency, schedule, cap, unlockDays, ptsRate, child, starters, biometricEnabled, openAdminAfter ->
                        quickSetupMode = null
                        adminTourStepIndex = 0
                        TidyPayAppearancePreferences.setAdminHqTutorialDismissed(appContext, false)
                        TidyPayAppearancePreferences.setPairingCardDismissed(appContext, false)
                        TidyPayAppearancePreferences.setPairingNextStepPending(appContext, true)
                        viewModel.completeOnboarding(
                            familyName = familyName,
                            parentPin = pin,
                            currencySymbol = currency,
                            payoutSchedule = schedule,
                            weeklyBudgetPence = cap,
                            standardsUnlockDays = unlockDays,
                            pointsPerPound = ptsRate,
                            children = listOf(child),
                            starterStandards = starters,
                            biometricUnlockEnabled = biometricEnabled,
                            unlockAdminAfter = openAdminAfter
                        )
                    },
                    onDismiss = { quickSetupMode = null }
                )
            }

            if (showCalendarSheet) {
                StandardsHistorySheet(
                    child = activeChild,
                    transactions = data.transactions,
                    currencySymbol = data.settings.currencySymbol,
                    householdCreatedAtEpochMs = data.settings.createdAtEpochMs,
                    todayDayCode = data.todayDayCode,
                    todayIsoDate = data.todayIsoDate,
                    effectiveStreakDays = data.effectiveStreakFor(activeChild),
                    onDismiss = { showCalendarSheet = false }
                )
            }

            if (showBreakdownSheet) {
                EarningsBreakdownSheet(
                    child = activeChild,
                    transactions = data.transactions,
                    pendingApprovalPence = data.pendingEarningsForChild(activeChild.id),
                    currencySymbol = data.settings.currencySymbol,
                    onDismiss = { showBreakdownSheet = false }
                )
            }

            if (showFairSpinnerSheet) {
                FairTurnSpinnerSheet(
                    children = data.children,
                    onDismiss = { showFairSpinnerSheet = false }
                )
            }

            if (showKidProposalSheet) {
                KidChoreProposalDialog(
                    childName = activeChild.name,
                    currencySymbol = data.settings.currencySymbol,
                    onSubmit = { title, suggestedPence, desc, screenMins ->
                        viewModel.submitKidChoreProposal(
                            child = activeChild,
                            title = title,
                            suggestedPence = suggestedPence,
                            description = desc,
                            screenTimeMinutes = screenMins,
                            settings = data.settings
                        )
                        showKidProposalSheet = false
                    },
                    onDismiss = { showKidProposalSheet = false }
                )
            }

            if (showKidPerkProposalSheet) {
                KidPerkProposalSheet(
                    childName = activeChild.name,
                    onSubmit = { title, category, note ->
                        viewModel.submitKidPerkProposal(
                            child = activeChild,
                            title = title,
                            category = category,
                            note = note
                        )
                        showKidPerkProposalSheet = false
                    },
                    onDismiss = { showKidPerkProposalSheet = false }
                )
            }

            val shouldShowHomeTour = !homeTourCompleted &&
                !isDisconnectedChildDevice &&
                !isSetupPreview &&
                !isParentMode &&
                !isParentLockGateVisible &&
                !showDailyStandardsScreen &&
                !isKidLockedDevice &&
                selectedTabIndex == 0 &&
                quickSetupMode == null &&
                pendingRecoveryCode == null &&
                !showChildNearbySheet &&
                !showChildSwitcher &&
                !showPinDialog

            HomeSpotlightTourOverlay(
                visible = shouldShowHomeTour,
                currentStepIndex = homeTourStepIndex,
                registry = homeTourRegistry,
                onStepChange = { homeTourStepIndex = it },
                onSkipAll = {
                    TidyPayAppearancePreferences.setHomeTutorialDismissed(appContext, true)
                },
                onComplete = {
                    TidyPayAppearancePreferences.setHomeTutorialDismissed(appContext, true)
                }
            )

            MilestoneConfettiOverlay(
                event = celebrationEvent,
                onFinished = { viewModel.clearCelebration() }
            )
        }
    }
    }
}
