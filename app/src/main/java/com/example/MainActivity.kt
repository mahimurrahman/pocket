package com.example

import android.content.Intent
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.BackupScope
import com.example.data.local.PeopleEntryWithHistory
import com.example.data.local.TransactionEntity
import com.example.ui.PocketViewModel
import com.example.ui.QuickEntryMode
import com.example.ui.components.CommuteEditBottomSheet
import com.example.ui.components.EarningTargetDialog
import com.example.ui.components.FloatingGlassDock
import com.example.ui.components.ImportPreviewModal
import com.example.ui.components.PeopleEditSheet
import com.example.ui.components.PeopleSettlementSheet
import com.example.ui.components.PocketNavigationRail
import com.example.ui.components.PocketStickyHeader
import com.example.ui.components.QuickEntryBottomSheet
import com.example.ui.components.QuickSettingsModal
import com.example.ui.components.Routes
import com.example.ui.components.SoftDeleteTwoStepModal
import com.example.ui.screens.AiCopilotScreen
import com.example.ui.screens.AiDashboardScreen
import com.example.ui.screens.CommuteHubScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.SavingsVaultScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VisualAnalyticsScreen
import com.example.ui.theme.PocketLayoutMetrics
import com.example.ui.theme.PocketTheme
import com.example.ui.theme.PocketThemeTokens
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PocketAppRoot()
        }
    }
}

@Composable
fun PocketAppRoot(
    viewModel: PocketViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingExport by viewModel.pendingExportContent.collectAsStateWithLifecycle()
    val pendingShare by viewModel.pendingShareFile.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD

    var importIsJson by remember { mutableStateOf(true) }
    var pendingSoftDeletePeople by remember { mutableStateOf<PeopleEntryWithHistory?>(null) }

    fun openTransactionEditor(tx: TransactionEntity) {
        val mode = when (tx.type) {
            "income" -> QuickEntryMode.INCOME
            "transfer" -> QuickEntryMode.TRANSFER
            else -> QuickEntryMode.EXPENSE
        }
        viewModel.openQuickEntry(mode = mode, editing = tx)
    }

    // SAF CreateDocument launcher for Separated ZIP / Per-Wallet JSON & CSV Export
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val payload = pendingExport
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(payload.second)
                }
                viewModel.emitMessage("Saved ${payload.first} successfully")
            }.onFailure {
                viewModel.emitMessage("Export failed: ${it.message ?: "Unable to write file"}")
            }
        }
        viewModel.consumePendingExport()
    }

    LaunchedEffect(pendingExport) {
        val payload = pendingExport
        if (payload != null) {
            createDocumentLauncher.launch(payload.first)
        }
    }

    // FileProvider Share Intent launcher for Separated ZIP / JSON / CSV Sharing
    LaunchedEffect(pendingShare) {
        val sharePair = pendingShare
        if (sharePair != null) {
            runCatching {
                val (file, mime) = sharePair
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "POCKET Local Backup (${file.name})")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share POCKET Backup"))
            }.onFailure {
                viewModel.emitMessage("Share failed: ${it.message ?: "No share handler available"}")
            }
            viewModel.consumePendingShare()
        }
    }

    // SAF OpenDocument launcher for Separated ZIP / Per-Wallet JSON / CSV Import (preview-first, atomic commit)
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val resolvedName = runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                }.getOrNull() ?: uri.lastPathSegment.orEmpty()
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    viewModel.prepareImportPreview(
                        bytes = bytes,
                        fileName = resolvedName,
                        isJsonHint = when {
                            resolvedName.endsWith(".json", ignoreCase = true) -> true
                            resolvedName.endsWith(".csv", ignoreCase = true) -> false
                            else -> importIsJson
                        }
                    )
                } else {
                    viewModel.emitMessage("Selected file was empty")
                }
            }.onFailure {
                viewModel.emitMessage("Import failed: ${it.message ?: "Unable to read file"}")
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collectLatest { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel,
                duration = if (event.undoImportBatchId != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && event.undoImportBatchId != null) {
                viewModel.undoImportBatch(event.undoImportBatchId)
            }
        }
    }

    fun navigateTopLevel(route: String) {
        if (currentRoute == route) return
        navController.navigate(route) {
            popUpTo(Routes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isMainShellRoute = currentRoute != Routes.AI_COPILOT && currentRoute != Routes.SETTINGS

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val layoutMetrics = remember(maxWidth, maxHeight, density.fontScale) {
            PocketLayoutMetrics.fromConstraints(
                maxWidth = maxWidth,
                maxHeight = maxHeight,
                fontScale = density.fontScale
            )
        }
        val showSideRail = isMainShellRoute && layoutMetrics.useNavigationRail
        val showBottomDock = isMainShellRoute && !layoutMetrics.useNavigationRail

        PocketTheme(
            darkTheme = state.preferences.isDarkTheme,
            isBangla = state.preferences.isBangla,
            layoutMetrics = layoutMetrics
        ) {
            val str = PocketThemeTokens.strings
            val headerSubtitle = when (currentRoute) {
                Routes.LEDGER -> str.subLedger
                Routes.AI_DASHBOARD -> str.subAi
                Routes.VAULT -> str.subVault
                Routes.COMMUTE -> str.subTransport
                Routes.ANALYTICS -> str.subStats
                else -> str.subHome
            }

            Box(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (showSideRail) {
                        PocketNavigationRail(
                            currentRoute = currentRoute,
                            onNavigate = { route -> navigateTopLevel(route) },
                            onQuickAddClick = { viewModel.openQuickEntry(QuickEntryMode.EXPENSE) }
                        )
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        containerColor = PocketThemeTokens.extended.bg,
                        topBar = {
                            if (isMainShellRoute) {
                                PocketStickyHeader(
                                    subtitle = headerSubtitle,
                                    displayName = state.preferences.displayName,
                                    isDarkTheme = state.preferences.isDarkTheme,
                                    isPrivacyMasked = state.preferences.isPrivacyMasked,
                                    isAiActive = state.preferences.isAiActiveAndReady,
                                    isDemoMode = state.preferences.isDemoModeEffective,
                                    isBangla = state.preferences.isBangla,
                                    isAccountMenuOpen = state.isAccountPopoverVisible,
                                    onTogglePrivacy = viewModel::togglePrivacyMask,
                                    onToggleTheme = viewModel::toggleDarkTheme,
                                    onToggleLanguage = viewModel::toggleAppLanguage,
                                    onAccountMenuDismiss = { viewModel.setAccountPopoverVisible(false) },
                                    onAccountMenuOpen = { viewModel.setAccountPopoverVisible(true) },
                                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                    onOpenQuickSettings = { viewModel.setQuickSettingsVisible(true) }
                                )
                            }
                        },
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier.padding(bottom = if (showBottomDock) 96.dp else 16.dp)
                            )
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = Routes.DASHBOARD,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                    composable(Routes.DASHBOARD) {
                        DashboardScreen(
                            state = state,
                            onSelectPeriod = viewModel::setDashboardPeriod,
                            onOpenQuickEntry = { mode -> viewModel.openQuickEntry(mode) },
                            onOpenEarningTarget = { viewModel.setEarningTargetDialogVisible(true) },
                            onOpenAiCopilot = { navController.navigate(Routes.AI_COPILOT) },
                            onOpenLedger = { walletFilter ->
                                if (walletFilter != null) {
                                    viewModel.updateLedgerWallet(walletFilter)
                                }
                                navigateTopLevel(Routes.LEDGER)
                            },
                            onSelectPulseDay = viewModel::selectPulseDay,
                            onToggleIncomeOverlay = viewModel::toggleIncomePulseOverlay,
                            onSettlePeopleEntry = viewModel::openPeopleSettlement,
                            onEditPeopleEntry = viewModel::openPeopleEditor,
                            onChangeCalendarMonth = viewModel::changeCalendarMonth,
                            onSelectCalendarDay = viewModel::selectCalendarDay,
                            onEditTransaction = ::openTransactionEditor,
                            onConfirmSoftDeleteTransaction = viewModel::softDeleteTransaction,
                            onPlayPauseDailyBrief = viewModel::onDailyBriefPlayPauseClick,
                            onReplayDailyBrief = viewModel::replayDailyVoiceBrief,
                            onRefreshDailyBrief = viewModel::refreshDailyVoiceBrief,
                            onSeekDailyBrief = viewModel::seekDailyVoiceBrief,
                            onAddForDate = { ts ->
                                viewModel.openQuickEntry(
                                    mode = QuickEntryMode.EXPENSE,
                                    initialTimestampMillis = ts
                                )
                            },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onOpenQuickSettings = { viewModel.setQuickSettingsVisible(true) }
                        )
                    }

                    composable(Routes.LEDGER) {
                        LedgerScreen(
                            state = state,
                            onSearchChange = viewModel::updateLedgerSearch,
                            onSelectType = viewModel::updateLedgerType,
                            onSelectWallet = viewModel::updateLedgerWallet,
                            onSelectCategory = viewModel::updateLedgerCategory,
                            onClearFilters = viewModel::clearLedgerFilters,
                            onOpenVoiceCopilot = { navController.navigate(Routes.AI_COPILOT) },
                            onEditTransaction = ::openTransactionEditor,
                            onConfirmSoftDeleteTransaction = viewModel::softDeleteTransaction,
                            onExportCsv = { viewModel.prepareExportBackup(isJson = false, scope = BackupScope.FULL_BACKUP) },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onOpenQuickSettings = { viewModel.setQuickSettingsVisible(true) },
                            onToggleTransportInLedger = viewModel::toggleLedgerTransportVisibility,
                            onOpenTransportHub = { navigateTopLevel(Routes.COMMUTE) }
                        )
                    }

                    composable(Routes.AI_DASHBOARD) {
                        AiDashboardScreen(
                            state = state,
                            onSelectHorizon = viewModel::selectAiHorizon,
                            onOpenCopilot = { navController.navigate(Routes.AI_COPILOT) },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onOpenQuickSettings = { viewModel.setQuickSettingsVisible(true) },
                            onApproveAiAction = viewModel::executeApprovedAiAction,
                            onPlayPauseDailyBrief = viewModel::onDailyBriefPlayPauseClick,
                            onReplayDailyBrief = viewModel::replayDailyVoiceBrief,
                            onRefreshDailyBrief = viewModel::refreshDailyVoiceBrief,
                            onSeekDailyBrief = viewModel::seekDailyVoiceBrief
                        )
                    }

                    composable(Routes.AI_COPILOT) {
                        AiCopilotScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onSubmitPrompt = viewModel::submitCopilotPrompt,
                            onTranscribeAudioFile = viewModel::transcribeVoiceFileWithGroq,
                            onUpdateDraftEntry = viewModel::updateDraftEntry,
                            onRemoveDraftEntry = viewModel::removeDraftEntry,
                            onCommitBatch = viewModel::commitBatchDraft,
                            onUndoBatch = viewModel::undoBatchDraft,
                            onConfirmAction = viewModel::confirmGroqAction,
                            onDismissAction = viewModel::dismissGroqAction,
                            onEmitMessage = viewModel::emitMessage
                        )
                    }

                    composable(Routes.VAULT) {
                        SavingsVaultScreen(
                            state = state,
                            onExecuteTransfer = viewModel::executeVaultBridge,
                            onConfirmSoftDeleteVaultActivity = viewModel::softDeleteVaultActivity,
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onOpenQuickSettings = { viewModel.setQuickSettingsVisible(true) }
                        )
                    }

                    composable(Routes.COMMUTE) {
                        CommuteHubScreen(
                            state = state,
                            onLogTrip = viewModel::logCommuteTrip,
                            onChangeCommuteMonth = viewModel::changeCommuteMonth,
                            onSelectCommuteDay = viewModel::selectCommuteDay,
                            onEditCommuteLog = viewModel::openCommuteEditor,
                            onConfirmSoftDeleteCommute = viewModel::softDeleteCommuteLog,
                            onOpenVoiceCopilot = { navController.navigate(Routes.AI_COPILOT) },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onOpenQuickSettings = { viewModel.setQuickSettingsVisible(true) }
                        )
                    }

                    composable(Routes.ANALYTICS) {
                        VisualAnalyticsScreen(
                            state = state,
                            onSelectPeriod = viewModel::setAnalyticsPeriod,
                            onOpenEarningTarget = { viewModel.setEarningTargetDialogVisible(true) },
                            onOpenAiCopilot = { navController.navigate(Routes.AI_COPILOT) },
                            onExportCsv = { viewModel.prepareExportBackup(isJson = false, scope = BackupScope.FULL_BACKUP) },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onOpenQuickSettings = { viewModel.setQuickSettingsVisible(true) },
                            onEditTransaction = ::openTransactionEditor,
                            onConfirmSoftDeleteTransaction = viewModel::softDeleteTransaction,
                            onSettlePeopleEntry = viewModel::openPeopleSettlement,
                            onEditPeopleEntry = viewModel::openPeopleEditor,
                            onOpenTransportHub = { navigateTopLevel(Routes.COMMUTE) },
                            onOpenVault = { navigateTopLevel(Routes.VAULT) }
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSetAppLanguage = viewModel::setAppLanguage,
                            onSetDarkTheme = viewModel::setDarkTheme,
                            onSetPrivacyMask = viewModel::setPrivacyMask,
                            onSaveDisplayName = viewModel::setDisplayName,
                            onOpenEarningTarget = { viewModel.setEarningTargetDialogVisible(true) },
                            onSetDemoMode = viewModel::setDemoModeEnabled,
                            onSetAiEnabled = viewModel::setAiEnabled,
                            onSaveAndVerifyGroqKey = viewModel::saveAndVerifyGroqApiKey,
                            onSelectLlmModel = viewModel::setSelectedLlmModel,
                            onSaveQwenSlug = viewModel::setQwenModelSlug,
                            onSelectWhisperModel = viewModel::setSelectedWhisperModel,
                            onSelectOrpheusVoice = viewModel::setSelectedOrpheusVoice,
                            onExportScoped = { scope, isJson -> viewModel.prepareExportBackup(isJson = isJson, scope = scope) },
                            onShareScoped = { scope, isJson -> viewModel.prepareShareBackup(isJson = isJson, scope = scope) },
                            onImportBackup = { isJsonHint ->
                                importIsJson = isJsonHint
                                openDocumentLauncher.launch(arrayOf("application/zip", "application/json", "text/csv", "*/*"))
                            },
                            onRecoverTrashItem = viewModel::recoverTrashItem,
                            onPermanentlyDeleteTrashItem = viewModel::permanentlyDeleteTrashItem,
                            onEmptyAllTrash = viewModel::emptyAllTrash,
                            onResetAllData = viewModel::resetAllDataToZero,
                            onUndoImportBatch = viewModel::undoImportBatch,
                            onRunDebugReconcile = viewModel::runDebugReconcileCheck
                        )
                    }
                        }
                    }
                }

                if (showBottomDock) {
                    FloatingGlassDock(
                        currentRoute = currentRoute,
                        onNavigate = { route -> navigateTopLevel(route) },
                        onQuickAddClick = { viewModel.openQuickEntry(QuickEntryMode.EXPENSE) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

            // Global Modals & Bottom Sheets
            QuickEntryBottomSheet(
                modalState = state.quickEntryModal,
                isAiEnabled = state.preferences.isAiActiveAndReady,
                onDismiss = viewModel::closeQuickEntry,
                onOpenVoiceCopilot = { navController.navigate(Routes.AI_COPILOT) },
                onOpenTransportHub = {
                    viewModel.closeQuickEntry()
                    navigateTopLevel(Routes.COMMUTE)
                },
                onSubmit = viewModel::submitQuickEntry
            )

            CommuteEditBottomSheet(
                log = state.editingCommuteLog,
                onDismiss = viewModel::closeCommuteEditor,
                onSave = viewModel::saveEditedCommuteLog
            )

            EarningTargetDialog(
                isVisible = state.isEarningTargetDialogVisible,
                currentTarget = state.preferences.monthlyEarningTarget,
                onDismiss = { viewModel.setEarningTargetDialogVisible(false) },
                onSave = viewModel::setMonthlyEarningTarget
            )

            PeopleSettlementSheet(
                item = state.settlingPeopleItem,
                onDismiss = viewModel::closePeopleSettlement,
                onConfirmRepayment = viewModel::recordPeopleRepayment
            )

            PeopleEditSheet(
                item = state.editingPeopleItem,
                onDismiss = viewModel::closePeopleEditor,
                onSave = viewModel::saveEditedPeopleEntry,
                onRequestSoftDelete = { item ->
                    viewModel.closePeopleEditor()
                    pendingSoftDeletePeople = item
                }
            )

            pendingSoftDeletePeople?.let { peopleToDelete ->
                SoftDeleteTwoStepModal(
                    itemLabel = peopleToDelete.entry.personName,
                    impactNote = "Wallet balance effects for this ${if (peopleToDelete.isLent) "Lent (পাওনা)" else "Borrowed (দেনা)"} record will be reversed and kept recoverable in Trash Bin.",
                    onDismiss = { pendingSoftDeletePeople = null },
                    onConfirmed = {
                        pendingSoftDeletePeople = null
                        viewModel.softDeletePeopleEntry(peopleToDelete)
                    }
                )
            }

            QuickSettingsModal(
                isVisible = state.isQuickSettingsVisible,
                apiHealthStatus = state.preferences.apiHealthStatus,
                aiEnabled = state.preferences.aiEnabled,
                onDismiss = { viewModel.setQuickSettingsVisible(false) },
                onExportJson = {
                    viewModel.setQuickSettingsVisible(false)
                    viewModel.prepareExportBackup(isJson = true, scope = BackupScope.FULL_BACKUP)
                },
                onExportCsv = {
                    viewModel.setQuickSettingsVisible(false)
                    viewModel.prepareExportBackup(isJson = false, scope = BackupScope.FULL_BACKUP)
                },
                onShareCsv = {
                    viewModel.setQuickSettingsVisible(false)
                    viewModel.prepareShareBackup(isJson = false, scope = BackupScope.FULL_BACKUP)
                },
                onOpenFullSettings = {
                    viewModel.setQuickSettingsVisible(false)
                    navController.navigate(Routes.SETTINGS)
                },
                onResetAllConfirmed = {
                    viewModel.setQuickSettingsVisible(false)
                    viewModel.resetAllDataToZero()
                }
            )

            ImportPreviewModal(
                preview = state.importPreview,
                importError = state.importError,
                isImporting = state.isImporting,
                onDismissError = viewModel::dismissImportError,
                onDismissPreview = viewModel::dismissImportPreview,
                onApplyReviewFix = viewModel::updateImportRowFix,
                onConfirmImport = viewModel::commitPendingImport,
                onRestoreFullSnapshot = viewModel::restoreFullSnapshotFromPreview
            )
            }
        }
    }
}
