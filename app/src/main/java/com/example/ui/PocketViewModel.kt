package com.example.ui

import android.app.Application
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AiBriefingSummary
import com.example.data.BackupScope
import com.example.data.BdtFormatter
import com.example.data.GroqActionKind
import com.example.data.GroqAiEngine
import com.example.data.GroqPendingAction
import com.example.data.ImportCommitOutcome
import com.example.data.ImportParseOutcome
import com.example.data.ImportPipeline
import com.example.data.ImportPreviewData
import com.example.data.ImportRowKind
import com.example.data.LocalMathAnswer
import com.example.data.OrpheusTtsClient
import com.example.data.ParsedDraftEntry
import com.example.data.PocketLedgerCalculator
import com.example.data.PocketRepository
import com.example.data.local.ApiHealthStatus
import com.example.data.local.CommuteLogEntity
import com.example.data.local.ImportBatchEntity
import com.example.data.local.PeopleEntryWithHistory
import com.example.data.local.PeopleRepaymentEntity
import com.example.data.local.PocketDatabase
import com.example.data.local.PocketPreferences
import com.example.data.local.PocketPreferencesStore
import com.example.data.local.PocketTaxonomy
import com.example.data.local.TransactionEntity
import com.example.data.local.UnifiedTrashItem
import com.example.data.local.VaultActivityEntity
import com.example.data.local.WalletEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.util.Calendar
import kotlin.math.abs

enum class QuickEntryMode(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer"),
    LENT("Lent (পাওনা)"),
    BORROWED("Borrowed (দেনা)")
}

data class QuickEntryModalState(
    val isVisible: Boolean = false,
    val mode: QuickEntryMode = QuickEntryMode.EXPENSE,
    val editingTransaction: TransactionEntity? = null,
    val initialWalletId: String = "cash",
    val initialToWalletId: String = "savings",
    val initialTimestampMillis: Long? = null
)

data class PocketSnackbarEvent(
    val message: String,
    val actionLabel: String? = null,
    val undoImportBatchId: String? = null
)

sealed interface CopilotMessage {
    val id: Long

    data class UserBubble(
        override val id: Long,
        val text: String,
        val isVoiceTranscript: Boolean = false,
        val timeLabel: String = "Just now",
        val providerBadge: String = ""
    ) : CopilotMessage

    data class BatchDraftCard(
        override val id: Long,
        val entries: List<ParsedDraftEntry>,
        val isCommitted: Boolean = false,
        val committedTxIds: List<Long> = emptyList(),
        val providerBadge: String = "GROQ"
    ) : CopilotMessage

    data class ActionReviewCard(
        override val id: Long,
        val actions: List<GroqPendingAction>
    ) : CopilotMessage

    data class MathAnswerCard(
        override val id: Long,
        val answer: LocalMathAnswer
    ) : CopilotMessage

    data class NoticeBubble(
        override val id: Long,
        val title: String,
        val message: String,
        val isError: Boolean = false
    ) : CopilotMessage
}

data class LedgerFilterState(
    val searchQuery: String = "",
    val selectedType: String = "All",
    val selectedWallet: String = "All",
    val selectedCategory: String = "All",
    val includeTransportInLedger: Boolean = false
)

data class DailyVoiceBriefUiState(
    val dateKey: String = "",
    val script: String = "",
    val voice: String = PocketPreferences.ORPHEUS_VOICE_DEFAULT,
    val audioFilePath: String? = null,
    val generatedAtMillis: Long = 0L,
    val isGenerating: Boolean = false,
    val generationStage: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val inlinePrompt: String? = null
) {
    val hasCachedAudio: Boolean
        get() = !audioFilePath.isNullOrBlank() && script.isNotBlank() && File(audioFilePath).let { it.exists() && it.length() > 400L }
}

data class PocketUiState(
    val wallets: List<WalletEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val trashItems: List<UnifiedTrashItem> = emptyList(),
    val peopleEntries: List<PeopleEntryWithHistory> = emptyList(),
    val commuteLogs: List<CommuteLogEntity> = emptyList(),
    val vaultActivities: List<VaultActivityEntity> = emptyList(),
    val preferences: PocketPreferences = PocketPreferences(),
    val dashboardPeriod: String = "Month", // Day | Week | Month | Year | All
    val selectedPulseDay: Int = 6,         // Today (rightmost of rolling 7-day window)
    val showIncomePulseOverlay: Boolean = false,
    val calendarYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    val calendarMonthIndex: Int = Calendar.getInstance().get(Calendar.MONTH),
    val selectedCalendarDay: Int = Calendar.getInstance().get(Calendar.DAY_OF_MONTH),
    val commuteYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    val commuteMonthIndex: Int = Calendar.getInstance().get(Calendar.MONTH),
    val selectedCommuteDay: Int? = null,
    val ledgerFilter: LedgerFilterState = LedgerFilterState(),
    val aiHorizon: String = "daily",
    val aiBriefing: AiBriefingSummary? = null,
    val isVerifyingApi: Boolean = false,
    val isAiBusy: Boolean = false,
    val copilotMessages: List<CopilotMessage> = emptyList(),
    val analyticsPeriod: String = "This Month",
    val quickEntryModal: QuickEntryModalState = QuickEntryModalState(),
    val editingCommuteLog: CommuteLogEntity? = null,
    val settlingPeopleItem: PeopleEntryWithHistory? = null,
    val editingPeopleItem: PeopleEntryWithHistory? = null,
    val isEarningTargetDialogVisible: Boolean = false,
    val isQuickSettingsVisible: Boolean = false,
    val isAccountPopoverVisible: Boolean = false,
    val lastApprovedAiActionId: String? = null,
    val dailyVoiceBrief: DailyVoiceBriefUiState = DailyVoiceBriefUiState(),
    val importBatches: List<ImportBatchEntity> = emptyList(),
    val importPreview: ImportPreviewData? = null,
    val importError: ImportParseOutcome.Failure? = null,
    val isImporting: Boolean = false,
    val lastCommittedImportBatch: ImportBatchEntity? = null,
    val debugReconcileReport: PocketLedgerCalculator.ReconcileReport? = null
) {
    val walletSummary: PocketLedgerCalculator.WalletSummary
        get() = PocketLedgerCalculator.computeWalletSummary(wallets)

    val allTimeCashflow: PocketLedgerCalculator.PeriodCashflow
        get() = PocketLedgerCalculator.computeCashflow(transactions, "All")

    val peopleSummary: PocketLedgerCalculator.PeopleSummary
        get() = PocketLedgerCalculator.computePeopleSummary(peopleEntries)

    val vaultSummary: PocketLedgerCalculator.VaultSummary
        get() = PocketLedgerCalculator.computeVaultSummary(vaultActivities, walletSummary.savingsBalance)

    /**
     * Confirmed Decision 1:
     * Home Hero Total Active Balance = exact sum of Cash + bKash + Nagad + Bank.
     * Savings is shown in a completely separate section.
     */
    val totalActiveBalance: Double
        get() = walletSummary.coreActiveBalance

    /** Legacy alias kept for compatibility across screens. */
    val totalLiquidBalance: Double
        get() = walletSummary.coreActiveBalance

    /** Dedicated Savings Vault principal — unified with the 'savings' wallet. */
    val savingsBalance: Double
        get() = walletSummary.savingsBalance

    val othersBalance: Double
        get() = walletSummary.othersBalance

    val totalAllWalletsPositive: Double
        get() = walletSummary.totalPositiveBalance

    val vaultDepositedMonth: Double
        get() = vaultSummary.depositedMonth

    val vaultWithdrawnMonth: Double
        get() = vaultSummary.withdrawnMonth

    val totalIncome: Double
        get() = allTimeCashflow.earned

    val totalExpense: Double
        get() = allTimeCashflow.spent

    val totalLentRemaining: Double
        get() = peopleSummary.totalLentRemaining

    val totalBorrowedRemaining: Double
        get() = peopleSummary.totalBorrowedRemaining

    val filteredTransactions: List<TransactionEntity>
        get() = transactions.filter { tx ->
            val q = ledgerFilter.searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                tx.title.lowercase().contains(q) ||
                tx.category.lowercase().contains(q) ||
                tx.walletName.lowercase().contains(q) ||
                tx.toWalletName.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                tx.tagsCsv.lowercase().contains(q)

            val matchType = when (ledgerFilter.selectedType) {
                "Expense" -> tx.type == "expense"
                "Income" -> tx.type == "income"
                "Transfer" -> tx.type == "transfer"
                else -> true
            }

            val matchWallet = when (ledgerFilter.selectedWallet) {
                "Cash" -> tx.walletId == "cash" || tx.toWalletId == "cash"
                "bKash" -> tx.walletId == "bkash" || tx.toWalletId == "bkash"
                "Nagad" -> tx.walletId == "nagad" || tx.toWalletId == "nagad"
                "Bank" -> tx.walletId == "bank" || tx.toWalletId == "bank"
                "Savings" -> tx.walletId == "savings" || tx.toWalletId == "savings"
                "Others" -> tx.walletId == "others" || tx.toWalletId == "others"
                else -> true
            }

            val matchCategory = ledgerFilter.selectedCategory == "All" ||
                tx.category.equals(ledgerFilter.selectedCategory, ignoreCase = true)

            val matchTransportVisibility = ledgerFilter.includeTransportInLedger ||
                ledgerFilter.selectedCategory.equals("Transport", ignoreCase = true) ||
                q.isNotEmpty() ||
                !tx.category.equals("Transport", ignoreCase = true)

            matchQuery && matchType && matchWallet && matchCategory && matchTransportVisibility
        }
}

class PocketViewModel(application: Application) : AndroidViewModel(application) {
    private val realDb = PocketDatabase.getInstance(application)
    private val demoDb = PocketDatabase.getDemoInstance(application)
    private val prefsStore = PocketPreferencesStore(application)
    private val repository = PocketRepository(
        appContext = application,
        realDb = realDb,
        demoDb = demoDb,
        prefsStore = prefsStore
    )
    private val groqEngine = GroqAiEngine()
    private val orpheusClient = OrpheusTtsClient(application)

    private var briefMediaPlayer: MediaPlayer? = null
    private var briefTickerJob: Job? = null

    private val _uiLocal = MutableStateFlow(PocketUiState())

    private val _snackbarEvents = MutableSharedFlow<PocketSnackbarEvent>(extraBufferCapacity = 24)
    val snackbarEvents: SharedFlow<PocketSnackbarEvent> = _snackbarEvents.asSharedFlow()

    private val _pendingExportContent = MutableStateFlow<Pair<String, ByteArray>?>(null)
    val pendingExportContent: StateFlow<Pair<String, ByteArray>?> = _pendingExportContent.asStateFlow()

    private val _pendingShareFile = MutableStateFlow<Pair<File, String>?>(null)
    val pendingShareFile: StateFlow<Pair<File, String>?> = _pendingShareFile.asStateFlow()

    private data class DbSnapshot(
        val wallets: List<WalletEntity>,
        val transactions: List<TransactionEntity>,
        val trash: List<UnifiedTrashItem>,
        val people: List<PeopleEntryWithHistory>,
        val commutes: List<CommuteLogEntity>
    )

    val uiState: StateFlow<PocketUiState> = combine(
        combine(
            repository.wallets,
            repository.activeTransactions,
            repository.unifiedTrashItems,
            repository.activePeopleWithHistory,
            repository.activeCommuteLogs
        ) { wallets, txs, trash, people, commutes ->
            DbSnapshot(wallets, txs, trash, people, commutes)
        },
        repository.activeVaultActivities,
        repository.importBatches,
        repository.preferences,
        _uiLocal
    ) { db, vaultActs, batches, prefs, local ->
        val computedBriefing = groqEngine.buildLocalBriefing(
            horizon = local.aiHorizon,
            wallets = db.wallets,
            transactions = db.transactions,
            people = db.people,
            commutes = db.commutes
        )
        local.copy(
            wallets = db.wallets,
            transactions = db.transactions,
            trashItems = db.trash,
            peopleEntries = db.people,
            commuteLogs = db.commutes,
            vaultActivities = vaultActs,
            importBatches = batches,
            preferences = prefs,
            aiBriefing = computedBriefing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = _uiLocal.value
    )

    init {
        viewModelScope.launch {
            repository.ensureInitializedEmpty()
            orpheusClient.pruneOldBriefs()
            reloadTodayCachedBrief(prefsStore.preferencesFlow.value.isDemoModeEffective)
        }
    }

    override fun onCleared() {
        releaseBriefPlayer()
        super.onCleared()
    }

    fun emitMessage(msg: String) {
        _snackbarEvents.tryEmit(PocketSnackbarEvent(msg))
    }

    // ─── Header / Appearance / Earning Target / Debug Demo Mode ─────────────
    fun toggleDarkTheme() = repository.setDarkTheme(!uiState.value.preferences.isDarkTheme)
    fun setDarkTheme(dark: Boolean) = repository.setDarkTheme(dark)
    fun togglePrivacyMask() {
        val next = !uiState.value.preferences.isPrivacyMasked
        repository.setPrivacyMasked(next)
        emitMessage(if (next) "Balances hidden (Privacy Mode)" else "Balances visible")
    }
    fun setPrivacyMask(masked: Boolean) = repository.setPrivacyMasked(masked)
    fun setDisplayName(name: String) {
        repository.setDisplayName(name)
        emitMessage(if (name.isBlank()) "Profile reset to neutral Personal Ledger" else "Display name saved")
    }

    fun setEarningTargetDialogVisible(visible: Boolean) =
        _uiLocal.update { it.copy(isEarningTargetDialogVisible = visible) }

    fun setMonthlyEarningTarget(target: Double) {
        repository.setMonthlyEarningTarget(target)
        _uiLocal.update { it.copy(isEarningTargetDialogVisible = false) }
        emitMessage(if (target <= 0.0) "Earning target cleared" else "Monthly earning target saved")
    }

    fun setDemoModeEnabled(enabled: Boolean) = viewModelScope.launch {
        if (!BuildConfig.DEBUG) return@launch
        releaseBriefPlayer()
        repository.setDemoModeEnabled(enabled)
        _uiLocal.update {
            it.copy(
                selectedCommuteDay = null,
                ledgerFilter = LedgerFilterState(),
                dailyVoiceBrief = DailyVoiceBriefUiState()
            )
        }
        reloadTodayCachedBrief(enabled)
        emitMessage(
            if (enabled) "Demo Mode ON — exploring isolated sample ledger"
            else "Demo Mode OFF — restored your clean local ledger"
        )
    }

    fun setAccountPopoverVisible(visible: Boolean) =
        _uiLocal.update { it.copy(isAccountPopoverVisible = visible) }

    fun setQuickSettingsVisible(visible: Boolean) =
        _uiLocal.update { it.copy(isQuickSettingsVisible = visible, isAccountPopoverVisible = false) }

    // ─── Quick Entry, Commute Edit & People Modals ──────────────────────────
    fun openQuickEntry(
        mode: QuickEntryMode = QuickEntryMode.EXPENSE,
        editing: TransactionEntity? = null,
        initialWalletId: String = "cash",
        initialToWalletId: String = "savings",
        initialTimestampMillis: Long? = null
    ) {
        _uiLocal.update {
            it.copy(
                quickEntryModal = QuickEntryModalState(
                    isVisible = true,
                    mode = mode,
                    editingTransaction = editing,
                    initialWalletId = initialWalletId,
                    initialToWalletId = initialToWalletId,
                    initialTimestampMillis = initialTimestampMillis
                ),
                isAccountPopoverVisible = false
            )
        }
    }

    fun closeQuickEntry() =
        _uiLocal.update { it.copy(quickEntryModal = it.quickEntryModal.copy(isVisible = false, editingTransaction = null, initialTimestampMillis = null)) }

    fun openCommuteEditor(log: CommuteLogEntity) =
        _uiLocal.update { it.copy(editingCommuteLog = log) }

    fun closeCommuteEditor() =
        _uiLocal.update { it.copy(editingCommuteLog = null) }

    fun openPeopleSettlement(item: PeopleEntryWithHistory) =
        _uiLocal.update { it.copy(settlingPeopleItem = item) }

    fun closePeopleSettlement() =
        _uiLocal.update { it.copy(settlingPeopleItem = null) }

    fun openPeopleEditor(item: PeopleEntryWithHistory) =
        _uiLocal.update { it.copy(editingPeopleItem = item) }

    fun closePeopleEditor() =
        _uiLocal.update { it.copy(editingPeopleItem = null) }

    // ─── Dashboard, Calendar, Commute Month & Ledger UI State ───────────────
    fun setDashboardPeriod(period: String) = _uiLocal.update { it.copy(dashboardPeriod = period) }
    fun selectPulseDay(index: Int) = _uiLocal.update { it.copy(selectedPulseDay = index.coerceIn(0, 6)) }
    fun toggleIncomePulseOverlay() = _uiLocal.update { it.copy(showIncomePulseOverlay = !it.showIncomePulseOverlay) }

    fun changeCalendarMonth(delta: Int) = _uiLocal.update { st ->
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, st.calendarYear)
            set(Calendar.MONTH, st.calendarMonthIndex)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        st.copy(
            calendarYear = cal.get(Calendar.YEAR),
            calendarMonthIndex = cal.get(Calendar.MONTH),
            selectedCalendarDay = st.selectedCalendarDay.coerceIn(1, maxDay)
        )
    }

    fun selectCalendarDay(day: Int) = _uiLocal.update { it.copy(selectedCalendarDay = day.coerceIn(1, 31)) }

    fun changeCommuteMonth(delta: Int) = _uiLocal.update { st ->
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, st.commuteYear)
            set(Calendar.MONTH, st.commuteMonthIndex)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        st.copy(
            commuteYear = cal.get(Calendar.YEAR),
            commuteMonthIndex = cal.get(Calendar.MONTH),
            selectedCommuteDay = null
        )
    }

    fun selectCommuteDay(day: Int?) = _uiLocal.update { st ->
        val next = if (st.selectedCommuteDay == day) null else day
        st.copy(selectedCommuteDay = next)
    }

    fun updateLedgerSearch(q: String) = _uiLocal.update { it.copy(ledgerFilter = it.ledgerFilter.copy(searchQuery = q)) }
    fun updateLedgerType(type: String) = _uiLocal.update { it.copy(ledgerFilter = it.ledgerFilter.copy(selectedType = type)) }
    fun updateLedgerWallet(wallet: String) = _uiLocal.update { it.copy(ledgerFilter = it.ledgerFilter.copy(selectedWallet = wallet)) }
    fun updateLedgerCategory(cat: String) = _uiLocal.update { it.copy(ledgerFilter = it.ledgerFilter.copy(selectedCategory = cat)) }
    fun toggleLedgerTransportVisibility() = _uiLocal.update {
        it.copy(ledgerFilter = it.ledgerFilter.copy(includeTransportInLedger = !it.ledgerFilter.includeTransportInLedger))
    }
    fun clearLedgerFilters() = _uiLocal.update { it.copy(ledgerFilter = LedgerFilterState()) }
    fun setAnalyticsPeriod(period: String) = _uiLocal.update { it.copy(analyticsPeriod = period) }

    // ─── Transactions, Transfers & People Ledger Mutations ──────────────────
    fun submitQuickEntry(
        mode: QuickEntryMode,
        title: String,
        category: String,
        walletId: String,
        toWalletId: String,
        amountAbs: Double,
        note: String,
        timestampMillis: Long,
        adjustWalletForPeople: Boolean,
        editing: TransactionEntity?,
        transportMode: String = ""
    ) = viewModelScope.launch {
        if (amountAbs <= 0.0) {
            emitMessage("Enter an amount greater than ৳0")
            return@launch
        }
        val cleanWalletId = PocketTaxonomy.resolveWalletId(walletId)
        val cleanWalletName = PocketTaxonomy.walletNameForId(cleanWalletId)

        if (editing != null) {
            val typeStr = when (mode) {
                QuickEntryMode.INCOME -> "income"
                QuickEntryMode.TRANSFER -> "transfer"
                else -> "expense"
            }
            val cleanToId = if (typeStr == "transfer") PocketTaxonomy.resolveWalletId(toWalletId) else ""
            if (typeStr == "transfer" && cleanToId == cleanWalletId) {
                emitMessage("Choose two different wallets for a transfer")
                return@launch
            }
            val signed = if (typeStr == "income") abs(amountAbs) else -abs(amountAbs)
            val updated = editing.copy(
                title = title.trim().ifBlank { note.trim() }.ifBlank {
                    if (typeStr == "transfer") "$cleanWalletName → ${PocketTaxonomy.walletNameForId(cleanToId)}" else category
                },
                category = category,
                walletId = cleanWalletId,
                walletName = cleanWalletName,
                toWalletId = cleanToId,
                toWalletName = if (cleanToId.isNotBlank()) PocketTaxonomy.walletNameForId(cleanToId) else "",
                amount = signed,
                type = typeStr,
                timestampMillis = timestampMillis,
                iconKey = PocketTaxonomy.iconKeyForCategory(category, typeStr),
                note = note
            )
            repository.updateTransaction(updated, editing)
            emitMessage("Updated \"${updated.title}\"")
        } else {
            when (mode) {
                QuickEntryMode.TRANSFER -> {
                    val cleanToId = PocketTaxonomy.resolveWalletId(toWalletId)
                    if (cleanToId == cleanWalletId) {
                        emitMessage("Choose two different wallets to transfer between")
                        return@launch
                    }
                    repository.addCrossWalletTransfer(
                        fromWalletIdOrName = cleanWalletId,
                        toWalletIdOrName = cleanToId,
                        amountAbs = amountAbs,
                        title = title,
                        note = note,
                        timestampMillis = timestampMillis
                    )
                    emitMessage("Transferred ৳${amountAbs.toInt()} ($cleanWalletName → ${PocketTaxonomy.walletNameForId(cleanToId)})")
                }
                QuickEntryMode.LENT -> {
                    repository.addPeopleEntry(
                        personName = title,
                        entryType = "lent",
                        principalAmount = amountAbs,
                        originWalletIdOrName = cleanWalletId,
                        adjustOriginWallet = adjustWalletForPeople,
                        note = note,
                        timestampMillis = timestampMillis
                    )
                    emitMessage("Logged Lent (পাওনা) via $cleanWalletName")
                }
                QuickEntryMode.BORROWED -> {
                    repository.addPeopleEntry(
                        personName = title,
                        entryType = "borrowed",
                        principalAmount = amountAbs,
                        originWalletIdOrName = cleanWalletId,
                        adjustOriginWallet = adjustWalletForPeople,
                        note = note,
                        timestampMillis = timestampMillis
                    )
                    emitMessage("Logged Borrowed (দেনা) in $cleanWalletName")
                }
                else -> {
                    val typeStr = if (mode == QuickEntryMode.INCOME) "income" else "expense"
                    if (typeStr == "expense" && category.equals("Transport", ignoreCase = true)) {
                        val resolvedMode = transportMode.ifBlank {
                            PocketTaxonomy.inferTransportMode("$title $note")
                        }
                        repository.logCommute(
                            mode = resolvedMode,
                            fare = amountAbs,
                            routeNote = title.ifBlank { note }.ifBlank { "$resolvedMode Trip" },
                            iconKey = PocketTaxonomy.iconKeyForTransportMode(resolvedMode),
                            walletIdOrName = cleanWalletId,
                            timestampMillis = timestampMillis
                        )
                        emitMessage("Logged $resolvedMode (৳${amountAbs.toInt()}) directly to Transport via $cleanWalletName")
                    } else {
                        repository.addTransaction(
                            title = title,
                            category = category,
                            walletIdOrName = cleanWalletId,
                            amountAbs = amountAbs,
                            type = typeStr,
                            timestampMillis = timestampMillis,
                            note = note
                        )
                        emitMessage("Saved ${mode.label} ($cleanWalletName)")
                    }
                }
            }
        }
        closeQuickEntry()
    }

    fun recordPeopleRepayment(
        item: PeopleEntryWithHistory,
        amountAbs: Double,
        returnWalletId: String,
        note: String
    ) = viewModelScope.launch {
        if (amountAbs <= 0.0) {
            emitMessage("Enter a valid repayment amount")
            return@launch
        }
        val capped = amountAbs.coerceAtMost(item.remainingAmount)
        if (capped <= 0.0) {
            emitMessage("This record is already settled")
            return@launch
        }
        repository.recordPeopleRepayment(item.entry, capped, returnWalletId, note)
        val wName = PocketTaxonomy.walletNameForId(returnWalletId)
        emitMessage(
            if (item.isLent) "Recorded ৳${capped.toInt()} returned into $wName"
            else "Recorded ৳${capped.toInt()} paid back via $wName"
        )
        closePeopleSettlement()
    }

    fun saveEditedPeopleEntry(
        oldWithHistory: PeopleEntryWithHistory,
        newPersonName: String,
        newPrincipalAmount: Double,
        newOriginWalletId: String,
        newAdjustOriginWallet: Boolean,
        newNote: String,
        updatedRepayments: List<PeopleRepaymentEntity>
    ) = viewModelScope.launch {
        repository.updatePeopleEntryAndRepayments(
            oldWithHistory = oldWithHistory,
            newPersonName = newPersonName,
            newPrincipalAmount = newPrincipalAmount,
            newOriginWalletId = newOriginWalletId,
            newAdjustOriginWallet = newAdjustOriginWallet,
            newNote = newNote,
            updatedRepayments = updatedRepayments
        )
        emitMessage("Updated People Ledger wallets & recalculated balances")
        closePeopleEditor()
    }

    // ─── 2-Step Soft Delete → Trash Bin (All Record Types) ──────────────────
    fun softDeleteTransaction(tx: TransactionEntity) = viewModelScope.launch {
        repository.softDeleteTransaction(tx)
        emitMessage("Moved \"${tx.title}\" to Trash Bin")
    }

    fun softDeletePeopleEntry(item: PeopleEntryWithHistory) = viewModelScope.launch {
        repository.softDeletePeopleEntry(item)
        closePeopleEditor()
        emitMessage("Moved ${item.entry.personName} to Trash Bin")
    }

    fun softDeleteCommuteLog(log: CommuteLogEntity) = viewModelScope.launch {
        repository.softDeleteCommuteLog(log)
        emitMessage("Moved commute trip to Trash Bin")
    }

    fun softDeleteVaultActivity(activity: VaultActivityEntity) = viewModelScope.launch {
        repository.softDeleteVaultActivity(activity)
        emitMessage("Moved vault entry to Trash Bin")
    }

    // ─── Trash Bin Recovery & 3-Step Permanent Delete ───────────────────────
    fun recoverTrashItem(item: UnifiedTrashItem) = viewModelScope.launch {
        repository.recoverTrashItem(item)
        emitMessage("Recovered \"${item.title}\"")
    }

    fun permanentlyDeleteTrashItem(item: UnifiedTrashItem) = viewModelScope.launch {
        repository.permanentlyDeleteTrashItem(item)
        emitMessage("Deleted \"${item.title}\" permanently")
    }

    fun emptyAllTrash() = viewModelScope.launch {
        repository.emptyAllTrash()
        emitMessage("Trash Bin emptied permanently")
    }

    fun resetAllDataToZero() = viewModelScope.launch {
        repository.resetAllDataToZero()
        _uiLocal.update {
            it.copy(
                copilotMessages = emptyList(),
                ledgerFilter = LedgerFilterState(),
                isQuickSettingsVisible = false
            )
        }
        emitMessage("All local data wiped — reset to clean ৳0.00 ledger")
    }

    // ─── Commute & Vault ────────────────────────────────────────────────────
    fun logCommuteTrip(
        mode: String,
        fare: Double,
        routeNote: String,
        iconKey: String,
        walletId: String = "cash"
    ) = viewModelScope.launch {
        if (fare < 0.0 || (fare == 0.0 && mode != "On Foot")) {
            emitMessage("Enter a valid fare in ৳")
            return@launch
        }
        repository.logCommute(mode, fare, routeNote, iconKey, walletId)
        emitMessage(
            if (fare == 0.0) "Logged On Foot walk"
            else "Logged $mode (৳${fare.toInt()}) via ${PocketTaxonomy.walletNameForId(walletId)}"
        )
    }

    fun saveEditedCommuteLog(
        oldLog: CommuteLogEntity,
        newMode: String,
        newIconKey: String,
        newFare: Double,
        newWalletId: String,
        newRouteNote: String,
        newTimestampMillis: Long
    ) = viewModelScope.launch {
        repository.updateCommuteLog(
            updated = oldLog.copy(
                mode = newMode,
                iconKey = newIconKey,
                fare = abs(newFare),
                walletId = newWalletId,
                walletName = PocketTaxonomy.walletNameForId(newWalletId),
                routeNote = newRouteNote.trim().ifBlank { "$newMode Trip" },
                timestampMillis = newTimestampMillis
            ),
            oldLog = oldLog
        )
        closeCommuteEditor()
        emitMessage("Updated $newMode commute entry")
    }

    fun executeVaultBridge(isDeposit: Boolean, amountAbs: Double, walletId: String) = viewModelScope.launch {
        if (amountAbs <= 0.0) {
            emitMessage("Enter a valid amount")
            return@launch
        }
        if (walletId == "savings") {
            emitMessage("Choose another wallet to transfer with Savings")
            return@launch
        }
        if (!isDeposit && amountAbs > uiState.value.savingsBalance) {
            emitMessage("Withdrawal exceeds current Savings balance")
            return@launch
        }
        repository.executeVaultTransfer(isDeposit, amountAbs, walletId)
        val wName = PocketTaxonomy.walletNameForId(walletId)
        emitMessage(
            if (isDeposit) "Moved ৳${amountAbs.toInt()} from $wName → Savings"
            else "Transferred ৳${amountAbs.toInt()} from Savings → $wName"
        )
    }

    // ─── Groq API Configuration ─────────────────────────────────────────────
    fun setAiEnabled(enabled: Boolean) {
        val prefs = uiState.value.preferences
        if (enabled && prefs.groqApiKey.isBlank()) {
            emitMessage("Save and verify your Groq API key first to enable AI")
            return
        }
        repository.setAiEnabled(enabled)
        emitMessage(if (enabled) "Groq AI enabled" else "Groq AI disabled — 100% local mode active")
    }

    fun saveAndVerifyGroqApiKey(rawKey: String) = viewModelScope.launch {
        val cleanKey = rawKey.trim()
        repository.saveGroqApiKey(cleanKey)
        if (cleanKey.isBlank()) {
            emitMessage("Groq API key cleared")
            return@launch
        }
        _uiLocal.update { it.copy(isVerifyingApi = true) }
        val result = groqEngine.verifyApiKey(cleanKey)
        _uiLocal.update { it.copy(isVerifyingApi = false) }
        if (result.isWorking) {
            repository.updateApiHealth(ApiHealthStatus.VERIFIED, result.statusDetail, result.discoveredQwenSlug)
            emitMessage("Groq API verified & working")
        } else {
            repository.updateApiHealth(ApiHealthStatus.FAILED, result.statusDetail)
            emitMessage(result.statusDetail)
        }
    }

    fun setSelectedLlmModel(modelId: String) = repository.setSelectedLlmModel(modelId)
    fun setQwenModelSlug(slug: String) = repository.setQwenModelSlug(slug)
    fun setSelectedWhisperModel(modelId: String) = repository.setSelectedWhisperModel(modelId)
    fun setSelectedOrpheusVoice(voice: String) {
        repository.setSelectedOrpheusVoice(voice)
        val pretty = OrpheusTtsClient.normalizeVoice(voice).replaceFirstChar { it.uppercase() }
        emitMessage("Voice Brief persona set to $pretty (Orpheus English)")
    }
    fun selectAiHorizon(horizon: String) = _uiLocal.update { it.copy(aiHorizon = horizon) }

    fun setAppLanguage(langCode: String) {
        val clean = if (langCode.equals(PocketPreferences.LANG_BN, ignoreCase = true) || langCode == "বাংলা") {
            PocketPreferences.LANG_BN
        } else {
            PocketPreferences.LANG_EN
        }
        repository.setAppLanguage(clean)
        emitMessage(
            if (clean == PocketPreferences.LANG_BN) "ভাষা বাংলায় সেট করা হয়েছে"
            else "App language set to English"
        )
    }

    fun toggleAppLanguage() {
        val next = if (uiState.value.preferences.isBangla) PocketPreferences.LANG_EN else PocketPreferences.LANG_BN
        setAppLanguage(next)
    }

    // ─── Daily Financial Voice Brief (Groq LLM + Orpheus English TTS + Local WAV Cache) ─
    private suspend fun reloadTodayCachedBrief(isDemoMode: Boolean) {
        val cached = orpheusClient.loadTodayCachedBrief(isDemoMode)
        if (cached != null) {
            val probeDuration = readWavDurationMs(cached.audioFile, cached.durationMs)
            _uiLocal.update { st ->
                st.copy(
                    dailyVoiceBrief = DailyVoiceBriefUiState(
                        dateKey = cached.dateKey,
                        script = cached.script,
                        voice = cached.voice,
                        audioFilePath = cached.audioFile.absolutePath,
                        generatedAtMillis = cached.generatedAtMillis,
                        durationMs = probeDuration
                    )
                )
            }
        }
    }

    private fun readWavDurationMs(file: File, fallbackMs: Int = 0): Int {
        val mediaDur = runCatching {
            val mp = MediaPlayer()
            try {
                FileInputStream(file).use { fis ->
                    mp.setDataSource(fis.fd)
                }
                mp.prepare()
                mp.duration.coerceAtLeast(0)
            } finally {
                mp.release()
            }
        }.getOrDefault(0)
        if (mediaDur > 0) return mediaDur
        val headerDur = OrpheusTtsClient.estimateWavDurationMs(file)
        if (headerDur > 0) return headerDur
        return fallbackMs.coerceAtLeast(0)
    }

    fun onDailyBriefPlayPauseClick() {
        val state = uiState.value
        val brief = state.dailyVoiceBrief
        if (brief.isGenerating) return

        // 1. If currently playing -> Pause cleanly
        val activePlayer = briefMediaPlayer
        if (brief.isPlaying && activePlayer != null) {
            runCatching { activePlayer.pause() }
            briefTickerJob?.cancel()
            _uiLocal.update {
                it.copy(
                    dailyVoiceBrief = it.dailyVoiceBrief.copy(
                        isPlaying = false,
                        positionMs = runCatching { activePlayer.currentPosition }.getOrDefault(brief.positionMs)
                    )
                )
            }
            return
        }

        // 2. If paused in memory on today's WAV -> Resume immediately
        if (activePlayer != null && brief.hasCachedAudio && brief.dateKey == OrpheusTtsClient.todayDateKey()) {
            runCatching {
                if (brief.durationMs > 0 && brief.positionMs >= brief.durationMs - 200) {
                    activePlayer.seekTo(0)
                }
                activePlayer.start()
                startBriefProgressTicker()
                _uiLocal.update {
                    it.copy(dailyVoiceBrief = it.dailyVoiceBrief.copy(isPlaying = true, inlinePrompt = null))
                }
                return
            }.onFailure {
                releaseBriefPlayer()
            }
        }

        // 3. If today's cached WAV exists locally on disk -> Play offline immediately (zero network calls!)
        if (brief.hasCachedAudio && brief.dateKey == OrpheusTtsClient.todayDateKey()) {
            val file = File(brief.audioFilePath!!)
            if (file.exists() && file.length() > 400L) {
                playLocalBriefWav(file, brief.durationMs)
                return
            }
        }

        // 4. If transcript already exists without audio (e.g. previous TTS retry) -> synthesize audio directly
        if (brief.script.isNotBlank() && !brief.hasCachedAudio) {
            synthesizeAudioForScript(brief.script)
            return
        }

        // 5. Otherwise generate script + audio via Groq -> enforce Master AI Access & API Key strictly
        generateAndPlayDailyVoiceBrief(forceRefresh = false)
    }

    fun refreshDailyVoiceBrief() {
        generateAndPlayDailyVoiceBrief(forceRefresh = true)
    }

    fun replayDailyVoiceBrief() {
        val brief = uiState.value.dailyVoiceBrief
        if (brief.isGenerating) return
        val path = brief.audioFilePath
        if (!path.isNullOrBlank()) {
            val file = File(path)
            if (file.exists() && file.length() > 400L) {
                val active = briefMediaPlayer
                if (active != null) {
                    runCatching {
                        active.seekTo(0)
                        active.start()
                        startBriefProgressTicker()
                        _uiLocal.update {
                            it.copy(dailyVoiceBrief = it.dailyVoiceBrief.copy(isPlaying = true, positionMs = 0, inlinePrompt = null))
                        }
                        return
                    }.onFailure {
                        releaseBriefPlayer()
                    }
                }
                playLocalBriefWav(file, brief.durationMs)
                return
            }
        }
        onDailyBriefPlayPauseClick()
    }

    fun seekDailyVoiceBrief(targetMs: Int) {
        val brief = uiState.value.dailyVoiceBrief
        val clamped = targetMs.coerceIn(0, brief.durationMs.coerceAtLeast(0))
        runCatching { briefMediaPlayer?.seekTo(clamped) }
        _uiLocal.update {
            it.copy(dailyVoiceBrief = it.dailyVoiceBrief.copy(positionMs = clamped))
        }
    }

    private fun synthesizeAudioForScript(existingScript: String) = viewModelScope.launch {
        val prefs = uiState.value.preferences
        if (!prefs.isAiActiveAndReady) {
            val prompt = "Enable Groq API in Settings to hear the Orpheus English Daily Voice Brief"
            _uiLocal.update { st ->
                st.copy(dailyVoiceBrief = st.dailyVoiceBrief.copy(inlinePrompt = prompt))
            }
            emitMessage(prompt)
            return@launch
        }

        releaseBriefPlayer()
        _uiLocal.update { st ->
            st.copy(
                dailyVoiceBrief = st.dailyVoiceBrief.copy(
                    isGenerating = true,
                    generationStage = "Synthesizing Orpheus English audio...",
                    inlinePrompt = null
                )
            )
        }

        val ttsResult = orpheusClient.synthesizeAndCacheBrief(
            apiKey = prefs.groqApiKey,
            rawEnglishScript = existingScript,
            voice = prefs.selectedOrpheusVoice,
            isDemoMode = prefs.isDemoModeEffective,
            onChunkProgress = { completed, total ->
                _uiLocal.update { st ->
                    st.copy(
                        dailyVoiceBrief = st.dailyVoiceBrief.copy(
                            generationStage = "Synthesizing Orpheus audio ($completed/$total)..."
                        )
                    )
                }
            }
        )

        ttsResult.fold(
            onSuccess = { cached ->
                val dur = readWavDurationMs(cached.audioFile, cached.durationMs)
                _uiLocal.update { st ->
                    st.copy(
                        dailyVoiceBrief = DailyVoiceBriefUiState(
                            dateKey = cached.dateKey,
                            script = cached.script,
                            voice = cached.voice,
                            audioFilePath = cached.audioFile.absolutePath,
                            generatedAtMillis = cached.generatedAtMillis,
                            isGenerating = false,
                            generationStage = "",
                            durationMs = dur
                        )
                    )
                }
                playLocalBriefWav(cached.audioFile, dur)
            },
            onFailure = { err ->
                val msg = err.message ?: "Groq Orpheus TTS synthesis failed."
                _uiLocal.update { st ->
                    st.copy(
                        dailyVoiceBrief = st.dailyVoiceBrief.copy(
                            isGenerating = false,
                            generationStage = "",
                            inlinePrompt = msg
                        )
                    )
                }
                emitMessage("Voice Brief audio failed: $msg")
            }
        )
    }

    private fun generateAndPlayDailyVoiceBrief(forceRefresh: Boolean) = viewModelScope.launch {
        val state = uiState.value
        val prefs = state.preferences

        if (!forceRefresh) {
            val cached = orpheusClient.loadTodayCachedBrief(prefs.isDemoModeEffective)
            if (cached != null) {
                val dur = readWavDurationMs(cached.audioFile, cached.durationMs)
                _uiLocal.update { st ->
                    st.copy(
                        dailyVoiceBrief = st.dailyVoiceBrief.copy(
                            dateKey = cached.dateKey,
                            script = cached.script,
                            voice = cached.voice,
                            audioFilePath = cached.audioFile.absolutePath,
                            generatedAtMillis = cached.generatedAtMillis,
                            durationMs = dur,
                            inlinePrompt = null
                        )
                    )
                }
                playLocalBriefWav(cached.audioFile, dur)
                return@launch
            }
        }

        // Strict Groq API gate for Orpheus English Voice Brief
        if (!prefs.isAiActiveAndReady) {
            val prompt = "Enable Groq API in Settings to hear your Orpheus English Daily Voice Brief"
            _uiLocal.update { st ->
                st.copy(dailyVoiceBrief = st.dailyVoiceBrief.copy(inlinePrompt = prompt))
            }
            emitMessage(prompt)
            return@launch
        }

        releaseBriefPlayer()
        _uiLocal.update { st ->
            st.copy(
                dailyVoiceBrief = st.dailyVoiceBrief.copy(
                    isGenerating = true,
                    generationStage = "Computing local SQLite math...",
                    inlinePrompt = null
                )
            )
        }

        // 100% deterministic local Kotlin math FIRST (zero LLM arithmetic)
        val metrics = groqEngine.computeDailyBriefMetrics(
            wallets = state.wallets,
            transactions = state.transactions,
            people = state.peopleEntries,
            commutes = state.commuteLogs,
            monthlyEarningTarget = prefs.monthlyEarningTarget
        )

        _uiLocal.update { st ->
            st.copy(dailyVoiceBrief = st.dailyVoiceBrief.copy(generationStage = "Drafting English brief via Groq..."))
        }

        // Step 1: Generate short spoken English script via selected Groq LLM
        val scriptResult = groqEngine.generateDailyVoiceBriefScript(
            apiKey = prefs.groqApiKey,
            modelSlug = prefs.effectiveLlmSlug,
            metrics = metrics,
            displayName = prefs.displayName
        )

        val englishScript = scriptResult.getOrElse { err ->
            val msg = err.message ?: "Could not generate English brief script."
            _uiLocal.update { st ->
                st.copy(
                    dailyVoiceBrief = st.dailyVoiceBrief.copy(
                        isGenerating = false,
                        generationStage = "",
                        inlinePrompt = msg
                    )
                )
            }
            emitMessage("Voice Brief failed: $msg")
            return@launch
        }

        _uiLocal.update { st ->
            st.copy(
                dailyVoiceBrief = st.dailyVoiceBrief.copy(
                    script = englishScript,
                    generationStage = "Synthesizing Orpheus English audio..."
                )
            )
        }

        // Step 2: Convert script to stitched WAV via Groq Orpheus English (<= 185 char chunks)
        val ttsResult = orpheusClient.synthesizeAndCacheBrief(
            apiKey = prefs.groqApiKey,
            rawEnglishScript = englishScript,
            voice = prefs.selectedOrpheusVoice,
            isDemoMode = prefs.isDemoModeEffective,
            onChunkProgress = { completed, total ->
                _uiLocal.update { st ->
                    st.copy(
                        dailyVoiceBrief = st.dailyVoiceBrief.copy(
                            generationStage = "Synthesizing Orpheus audio ($completed/$total)..."
                        )
                    )
                }
            }
        )

        ttsResult.fold(
            onSuccess = { cached ->
                val dur = readWavDurationMs(cached.audioFile, cached.durationMs)
                _uiLocal.update { st ->
                    st.copy(
                        dailyVoiceBrief = DailyVoiceBriefUiState(
                            dateKey = cached.dateKey,
                            script = cached.script,
                            voice = cached.voice,
                            audioFilePath = cached.audioFile.absolutePath,
                            generatedAtMillis = cached.generatedAtMillis,
                            isGenerating = false,
                            generationStage = "",
                            durationMs = dur
                        )
                    )
                }
                playLocalBriefWav(cached.audioFile, dur)
            },
            onFailure = { err ->
                val msg = err.message ?: "Groq Orpheus TTS synthesis failed."
                _uiLocal.update { st ->
                    st.copy(
                        dailyVoiceBrief = st.dailyVoiceBrief.copy(
                            isGenerating = false,
                            generationStage = "",
                            inlinePrompt = msg
                        )
                    )
                }
                emitMessage("Voice Brief audio failed: $msg")
            }
        )
    }

    private fun playLocalBriefWav(file: File, fallbackDurationMs: Int = 0) {
        releaseBriefPlayer()
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                FileInputStream(file).use { fis ->
                    setDataSource(fis.fd)
                }
                setVolume(1.0f, 1.0f)
                setOnCompletionListener {
                    briefTickerJob?.cancel()
                    _uiLocal.update { st ->
                        st.copy(
                            dailyVoiceBrief = st.dailyVoiceBrief.copy(
                                isPlaying = false,
                                positionMs = st.dailyVoiceBrief.durationMs
                            )
                        )
                    }
                }
                setOnErrorListener { _, what, extra ->
                    releaseBriefPlayer()
                    val msg = "Audio playback error ($what/$extra). Tap Refresh to regenerate audio."
                    _uiLocal.update { st ->
                        st.copy(dailyVoiceBrief = st.dailyVoiceBrief.copy(inlinePrompt = msg))
                    }
                    emitMessage(msg)
                    true
                }
                prepare()
                start()
            }
            briefMediaPlayer = mp
            val dur = mp.duration.takeIf { it > 0 }
                ?: fallbackDurationMs.takeIf { it > 0 }
                ?: OrpheusTtsClient.estimateWavDurationMs(file)
            _uiLocal.update { st ->
                st.copy(
                    dailyVoiceBrief = st.dailyVoiceBrief.copy(
                        isPlaying = true,
                        positionMs = 0,
                        durationMs = dur,
                        inlinePrompt = null
                    )
                )
            }
            startBriefProgressTicker()
        }.onFailure { err ->
            releaseBriefPlayer()
            val msg = "Playback error: ${err.message ?: "Unable to play WAV brief"}"
            _uiLocal.update { st ->
                st.copy(dailyVoiceBrief = st.dailyVoiceBrief.copy(inlinePrompt = msg))
            }
            emitMessage(msg)
        }
    }

    private fun startBriefProgressTicker() {
        briefTickerJob?.cancel()
        briefTickerJob = viewModelScope.launch {
            while (isActive) {
                val mp = briefMediaPlayer ?: break
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                val dur = runCatching { mp.duration }.getOrDefault(0)
                _uiLocal.update { st ->
                    st.copy(
                        dailyVoiceBrief = st.dailyVoiceBrief.copy(
                            isPlaying = playing,
                            positionMs = pos.coerceAtLeast(0),
                            durationMs = if (dur > 0) dur else st.dailyVoiceBrief.durationMs
                        )
                    )
                }
                if (!playing) break
                delay(180L)
            }
        }
    }

    private fun releaseBriefPlayer() {
        briefTickerJob?.cancel()
        briefTickerJob = null
        briefMediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        briefMediaPlayer = null
        _uiLocal.update { st ->
            st.copy(dailyVoiceBrief = st.dailyVoiceBrief.copy(isPlaying = false))
        }
    }

    fun executeApprovedAiAction(briefing: AiBriefingSummary) = viewModelScope.launch {
        if (briefing.actionKind == "vault_deposit" && briefing.actionAmount > 0.0) {
            repository.executeVaultTransfer(true, briefing.actionAmount, briefing.actionWalletId)
            _uiLocal.update { it.copy(lastApprovedAiActionId = "${briefing.actionTitle}_${System.currentTimeMillis()}") }
            emitMessage("Moved ৳${briefing.actionAmount.toInt()} from ${briefing.actionWalletName} to Savings Vault")
        }
    }

    // ─── Groq English Voice & AI Copilot Chat (Add, Edit, Delete, Vault & Profile) ───
    fun transcribeVoiceFileWithGroq(audioFile: File, onTranscribed: (String) -> Unit) = viewModelScope.launch {
        val prefs = uiState.value.preferences
        if (!prefs.isAiActiveAndReady) {
            audioFile.delete()
            emitMessage("Enable Groq API in Settings to use voice input.")
            return@launch
        }

        _uiLocal.update { it.copy(isAiBusy = true) }
        val result = groqEngine.transcribeAudio(
            apiKey = prefs.groqApiKey,
            audioFile = audioFile,
            whisperModel = prefs.selectedWhisperModel
        )
        audioFile.delete()
        _uiLocal.update { it.copy(isAiBusy = false) }

        result.onSuccess { transcript ->
            onTranscribed(transcript)
        }.onFailure { err ->
            emitMessage("Voice transcription error: ${err.message ?: "Transcription failed"}")
        }
    }

    fun submitCopilotPrompt(rawText: String, isVoice: Boolean = false) = viewModelScope.launch {
        val text = rawText.trim()
        if (text.isEmpty()) return@launch
        val state = uiState.value
        val prefs = state.preferences

        if (!prefs.isAiActiveAndReady) {
            emitMessage("Enable Groq API in Settings first.")
            return@launch
        }

        val nowId = System.currentTimeMillis()
        val userBubble = CopilotMessage.UserBubble(
            id = nowId,
            text = text,
            isVoiceTranscript = isVoice,
            timeLabel = "Just now",
            providerBadge = if (isVoice) "GROQ WHISPER • EN" else ""
        )
        _uiLocal.update { it.copy(copilotMessages = it.copilotMessages + userBubble, isAiBusy = true) }
        repository.saveAiChatRecord("user", text, isVoice)

        val planResult = groqEngine.planCopilotTurnWithGroq(
            apiKey = prefs.groqApiKey,
            modelSlug = prefs.effectiveLlmSlug,
            userInput = text,
            wallets = state.wallets,
            transactions = state.transactions,
            commutes = state.commuteLogs,
            vaultPrincipal = state.savingsBalance,
            vaultGoal = prefs.vaultGoal,
            displayName = prefs.displayName,
            monthlyEarningTarget = prefs.monthlyEarningTarget,
            isDarkTheme = prefs.isDarkTheme,
            isPrivacyMasked = prefs.isPrivacyMasked
        )

        val reply: CopilotMessage = planResult.fold(
            onSuccess = { plan ->
                when {
                    plan.actions.isNotEmpty() -> {
                        CopilotMessage.ActionReviewCard(
                            id = nowId + 1,
                            actions = plan.actions
                        )
                    }
                    plan.entries.isNotEmpty() -> {
                        CopilotMessage.BatchDraftCard(
                            id = nowId + 1,
                            entries = plan.entries,
                            providerBadge = "GROQ"
                        )
                    }
                    else -> {
                        val ansRes = groqEngine.answerQueryWithGroqTools(
                            apiKey = prefs.groqApiKey,
                            modelSlug = prefs.effectiveLlmSlug,
                            query = text,
                            wallets = state.wallets,
                            transactions = state.transactions,
                            people = state.peopleEntries,
                            commutes = state.commuteLogs,
                            vaultPrincipal = state.savingsBalance,
                            vaultGoal = prefs.vaultGoal
                        )
                        ansRes.fold(
                            onSuccess = { ans ->
                                repository.saveAiChatRecord("assistant", ans.narrativeEn)
                                CopilotMessage.MathAnswerCard(id = nowId + 1, answer = ans)
                            },
                            onFailure = { err ->
                                CopilotMessage.NoticeBubble(
                                    id = nowId + 1,
                                    title = "Groq Request Failed",
                                    message = err.message ?: "Check your Groq API key and internet connection in Settings.",
                                    isError = true
                                )
                            }
                        )
                    }
                }
            },
            onFailure = { err ->
                CopilotMessage.NoticeBubble(
                    id = nowId + 1,
                    title = "Groq Request Failed",
                    message = err.message ?: "Verify your Groq API key in Settings.",
                    isError = true
                )
            }
        )

        _uiLocal.update { it.copy(copilotMessages = it.copilotMessages + reply, isAiBusy = false) }
    }

    fun confirmGroqAction(cardId: Long, actionId: Long) = viewModelScope.launch {
        val state = uiState.value
        val card = state.copilotMessages
            .filterIsInstance<CopilotMessage.ActionReviewCard>()
            .firstOrNull { it.id == cardId } ?: return@launch
        val action = card.actions.firstOrNull { it.id == actionId } ?: return@launch
        if (action.isConfirmed || action.isDismissed) return@launch

        var outcomeMsg = "Applied change"
        when (val kind = action.kind) {
            is GroqActionKind.EditTransaction -> {
                val existing = state.transactions.firstOrNull { it.id == kind.transactionId }
                if (existing == null) {
                    emitMessage("Transaction no longer exists in ledger")
                    return@launch
                }
                val cleanWalletId = PocketTaxonomy.resolveWalletId(kind.newWalletId)
                val cleanWalletName = PocketTaxonomy.walletNameForId(cleanWalletId)
                val signedAmount = if (existing.type == "income") abs(kind.newAmountAbs) else -abs(kind.newAmountAbs)
                val updated = existing.copy(
                    title = kind.newTitle,
                    category = kind.newCategory,
                    walletId = cleanWalletId,
                    walletName = cleanWalletName,
                    amount = signedAmount,
                    timestampMillis = kind.newTimestampMillis,
                    iconKey = PocketTaxonomy.iconKeyForCategory(kind.newCategory, existing.type),
                    note = kind.newNote
                )
                repository.updateTransaction(updated, existing)
                outcomeMsg = "Updated \"${updated.displayPrimaryTitle()}\" (${BdtFormatter.formatWhole(abs(updated.amount))})"
            }

            is GroqActionKind.DeleteTransaction -> {
                val existing = state.transactions.firstOrNull { it.id == kind.transactionId }
                if (existing == null) {
                    emitMessage("Transaction already removed")
                    return@launch
                }
                repository.softDeleteTransaction(existing)
                outcomeMsg = "Moved \"${existing.title}\" to Trash Bin"
            }

            is GroqActionKind.EditCommute -> {
                val existing = state.commuteLogs.firstOrNull { it.id == kind.commuteId }
                if (existing == null) {
                    emitMessage("Transport trip no longer exists")
                    return@launch
                }
                val cleanWalletId = PocketTaxonomy.resolveWalletId(kind.newWalletId)
                val updated = existing.copy(
                    mode = kind.newMode,
                    iconKey = PocketTaxonomy.iconKeyForTransportMode(kind.newMode),
                    fare = abs(kind.newFareAbs),
                    walletId = cleanWalletId,
                    walletName = PocketTaxonomy.walletNameForId(cleanWalletId),
                    routeNote = kind.newRouteNote,
                    timestampMillis = kind.newTimestampMillis
                )
                repository.updateCommuteLog(updated, existing)
                outcomeMsg = "Updated ${updated.mode} trip (${BdtFormatter.formatWhole(updated.fare)})"
            }

            is GroqActionKind.DeleteCommute -> {
                val existing = state.commuteLogs.firstOrNull { it.id == kind.commuteId }
                if (existing == null) {
                    emitMessage("Transport trip already removed")
                    return@launch
                }
                repository.softDeleteCommuteLog(existing)
                outcomeMsg = "Moved ${existing.mode} trip to Trash Bin"
            }

            is GroqActionKind.VaultTransfer -> {
                if (!kind.isDeposit && kind.amountAbs > state.savingsBalance) {
                    emitMessage("Withdrawal exceeds current Savings Vault balance")
                    return@launch
                }
                repository.executeVaultTransfer(kind.isDeposit, kind.amountAbs, kind.walletId)
                val wName = PocketTaxonomy.walletNameForId(kind.walletId)
                outcomeMsg = if (kind.isDeposit) {
                    "Moved ${BdtFormatter.formatWhole(kind.amountAbs)} from $wName → Savings Vault"
                } else {
                    "Transferred ${BdtFormatter.formatWhole(kind.amountAbs)} from Savings Vault → $wName"
                }
            }

            is GroqActionKind.UpdateProfile -> {
                kind.newDisplayName?.let { repository.setDisplayName(it) }
                kind.newMonthlyEarningTarget?.let { repository.setMonthlyEarningTarget(it) }
                kind.newVaultGoal?.let { repository.setVaultGoal(it) }
                kind.newDarkTheme?.let { repository.setDarkTheme(it) }
                kind.newPrivacyMasked?.let { repository.setPrivacyMasked(it) }
                outcomeMsg = "Updated profile & app settings"
            }
        }

        _uiLocal.update { st ->
            st.copy(
                copilotMessages = st.copilotMessages.map { msg ->
                    if (msg is CopilotMessage.ActionReviewCard && msg.id == cardId) {
                        msg.copy(
                            actions = msg.actions.map { act ->
                                if (act.id == actionId) act.copy(isConfirmed = true) else act
                            }
                        )
                    } else msg
                }
            )
        }
        emitMessage(outcomeMsg)
    }

    fun dismissGroqAction(cardId: Long, actionId: Long) {
        _uiLocal.update { st ->
            st.copy(
                copilotMessages = st.copilotMessages.map { msg ->
                    if (msg is CopilotMessage.ActionReviewCard && msg.id == cardId) {
                        msg.copy(
                            actions = msg.actions.map { act ->
                                if (act.id == actionId) act.copy(isDismissed = true) else act
                            }
                        )
                    } else msg
                }
            )
        }
        emitMessage("Dismissed proposed change")
    }

    fun updateDraftEntry(
        cardId: Long,
        entryId: Long,
        newTitle: String,
        newAmountAbs: Double,
        newWalletId: String,
        newCategory: String,
        newTimestampMillis: Long,
        newTransportMode: String
    ) {
        val cleanWId = PocketTaxonomy.resolveWalletId(newWalletId)
        val cleanWName = PocketTaxonomy.walletNameForId(cleanWId)
        _uiLocal.update { state ->
            state.copy(
                copilotMessages = state.copilotMessages.map { msg ->
                    if (msg is CopilotMessage.BatchDraftCard && msg.id == cardId) {
                        msg.copy(
                            entries = msg.entries.map { entry ->
                                if (entry.id == entryId) {
                                    val signed = if (entry.type == "income" || entry.type == "borrowed") abs(newAmountAbs) else -abs(newAmountAbs)
                                    val isTransport = entry.type == "expense" && newCategory.equals("Transport", ignoreCase = true)
                                    val resolvedMode = if (isTransport) {
                                        newTransportMode.ifBlank { PocketTaxonomy.inferTransportMode("$newTitle ${entry.note}") }
                                    } else ""
                                    val resolvedIcon = when {
                                        entry.type == "lent" || entry.type == "borrowed" -> "person_add"
                                        isTransport -> PocketTaxonomy.iconKeyForTransportMode(resolvedMode)
                                        else -> PocketTaxonomy.iconKeyForCategory(newCategory, entry.type)
                                    }
                                    entry.copy(
                                        title = newTitle,
                                        amount = signed,
                                        walletId = cleanWId,
                                        walletName = cleanWName,
                                        category = newCategory,
                                        timestampMillis = newTimestampMillis,
                                        transportMode = resolvedMode,
                                        iconKey = resolvedIcon
                                    )
                                } else entry
                            }
                        )
                    } else msg
                }
            )
        }
    }

    fun removeDraftEntry(cardId: Long, entryId: Long) {
        _uiLocal.update { state ->
            state.copy(
                copilotMessages = state.copilotMessages.map { msg ->
                    if (msg is CopilotMessage.BatchDraftCard && msg.id == cardId) {
                        msg.copy(entries = msg.entries.filterNot { it.id == entryId })
                    } else msg
                }
            )
        }
    }

    fun commitBatchDraft(cardId: Long) = viewModelScope.launch {
        val card = _uiLocal.value.copilotMessages
            .filterIsInstance<CopilotMessage.BatchDraftCard>()
            .firstOrNull { it.id == cardId } ?: return@launch
        if (card.isCommitted || card.entries.isEmpty()) return@launch

        val savedTxIds = mutableListOf<Long>()
        var transportSavedCount = 0
        card.entries.forEach { entry ->
            when {
                entry.type == "lent" || entry.type == "borrowed" -> {
                    repository.addPeopleEntry(
                        personName = entry.personName.ifBlank { entry.title },
                        entryType = entry.type,
                        principalAmount = abs(entry.amount),
                        originWalletIdOrName = entry.walletId,
                        adjustOriginWallet = true,
                        note = entry.note,
                        timestampMillis = entry.timestampMillis
                    )
                }
                entry.type == "transfer" && entry.toWalletId.isNotBlank() && entry.toWalletId != entry.walletId -> {
                    val txId = repository.addCrossWalletTransfer(
                        fromWalletIdOrName = entry.walletId,
                        toWalletIdOrName = entry.toWalletId,
                        amountAbs = abs(entry.amount),
                        title = entry.title,
                        note = entry.note,
                        timestampMillis = entry.timestampMillis
                    )
                    if (txId > 0L) savedTxIds.add(txId)
                }
                entry.type == "expense" && (entry.category.equals("Transport", ignoreCase = true) || entry.transportMode.isNotBlank()) -> {
                    val mode = entry.transportMode.ifBlank {
                        PocketTaxonomy.inferTransportMode("${entry.title} ${entry.note}")
                    }
                    val linkedTxId = repository.logCommute(
                        mode = mode,
                        fare = abs(entry.amount),
                        routeNote = entry.title.ifBlank { entry.note }.ifBlank { "$mode Trip" },
                        iconKey = PocketTaxonomy.iconKeyForTransportMode(mode),
                        walletIdOrName = entry.walletId,
                        timestampMillis = entry.timestampMillis
                    )
                    if (linkedTxId > 0L) savedTxIds.add(linkedTxId)
                    transportSavedCount++
                }
                else -> {
                    val txId = repository.addTransaction(
                        title = entry.title,
                        category = entry.category,
                        walletIdOrName = entry.walletId,
                        amountAbs = abs(entry.amount),
                        type = entry.type,
                        timestampMillis = entry.timestampMillis,
                        isAiGenerated = true,
                        tagsCsv = "#ai",
                        note = entry.note
                    )
                    savedTxIds.add(txId)
                }
            }
        }

        _uiLocal.update { state ->
            state.copy(
                copilotMessages = state.copilotMessages.map { msg ->
                    if (msg is CopilotMessage.BatchDraftCard && msg.id == cardId) {
                        msg.copy(isCommitted = true, committedTxIds = savedTxIds)
                    } else msg
                }
            )
        }
        val summaryMsg = if (transportSavedCount > 0) {
            "Saved ${card.entries.size} entries ($transportSavedCount synced directly to Transport)"
        } else {
            "Saved ${card.entries.size} reviewed entries to local SQLite"
        }
        emitMessage(summaryMsg)
    }

    fun undoBatchDraft(cardId: Long) = viewModelScope.launch {
        val card = _uiLocal.value.copilotMessages
            .filterIsInstance<CopilotMessage.BatchDraftCard>()
            .firstOrNull { it.id == cardId } ?: return@launch
        repository.undoTransactions(card.committedTxIds)
        _uiLocal.update { state ->
            state.copy(
                copilotMessages = state.copilotMessages.map { msg ->
                    if (msg is CopilotMessage.BatchDraftCard && msg.id == cardId) {
                        msg.copy(isCommitted = false, committedTxIds = emptyList())
                    } else msg
                }
            )
        }
        emitMessage("Undid saved transaction batch")
    }

    // ─── Separated Local ZIP / Per-Wallet & Transport JSON/CSV Backup, Restore & Share ─
    fun prepareExportBackup(isJson: Boolean, scope: BackupScope = BackupScope.ALL_SEPARATED_ZIP) = viewModelScope.launch {
        val (fileName, bytes) = repository.exportScopedBackup(scope, isJson)
        _pendingExportContent.value = fileName to bytes
    }

    fun consumePendingExport() {
        _pendingExportContent.value = null
    }

    fun prepareShareBackup(isJson: Boolean, scope: BackupScope = BackupScope.ALL_SEPARATED_ZIP) = viewModelScope.launch {
        val file = repository.getMirroredFileForScope(scope, isJson)
        val mime = when {
            scope == BackupScope.ALL_SEPARATED_ZIP -> "application/zip"
            isJson -> "application/json"
            else -> "text/csv"
        }
        _pendingShareFile.value = file to mime
    }

    fun consumePendingShare() {
        _pendingShareFile.value = null
    }

    fun prepareImportPreview(bytes: ByteArray, fileName: String = "", isJsonHint: Boolean? = null) = viewModelScope.launch {
        _uiLocal.update { it.copy(isImporting = true, importError = null) }
        when (val outcome = repository.prepareImportPreview(bytes, fileName, isJsonHint)) {
            is ImportParseOutcome.Success -> {
                _uiLocal.update { it.copy(isImporting = false, importPreview = outcome.preview, importError = null) }
            }
            is ImportParseOutcome.Failure -> {
                _uiLocal.update { it.copy(isImporting = false, importPreview = null, importError = outcome) }
            }
        }
    }

    fun updateImportRowFix(
        rowId: String,
        newKind: ImportRowKind,
        newCategory: String,
        newWalletId: String,
        toWalletId: String = "",
        applyToSimilar: Boolean = false
    ) {
        _uiLocal.update { st ->
            val current = st.importPreview ?: return@update st
            val updated = ImportPipeline.applyReviewFix(
                preview = current,
                rowId = rowId,
                newKind = newKind,
                newCategory = newCategory,
                newWalletId = newWalletId,
                toWalletId = toWalletId,
                applyToSimilar = applyToSimilar
            )
            st.copy(importPreview = updated)
        }
    }

    fun commitPendingImport() = viewModelScope.launch {
        val preview = _uiLocal.value.importPreview ?: return@launch
        _uiLocal.update { it.copy(isImporting = true) }
        when (val outcome = repository.commitImportPreview(preview)) {
            is ImportCommitOutcome.Success -> {
                _uiLocal.update {
                    it.copy(
                        isImporting = false,
                        importPreview = null,
                        importError = null,
                        lastCommittedImportBatch = outcome.batch,
                        debugReconcileReport = outcome.reconcileReport
                    )
                }
                _snackbarEvents.tryEmit(
                    PocketSnackbarEvent(
                        message = "Imported ${outcome.batch.insertedCount} rows (${outcome.batch.skippedDuplicates} duplicates skipped)",
                        actionLabel = "Undo",
                        undoImportBatchId = outcome.batch.batchId
                    )
                )
            }
            is ImportCommitOutcome.Failure -> {
                _uiLocal.update { it.copy(isImporting = false) }
                emitMessage(outcome.reason)
            }
        }
    }

    fun restoreFullSnapshotFromPreview() = viewModelScope.launch {
        val preview = _uiLocal.value.importPreview ?: return@launch
        val rawJson = preview.fullSnapshotRawJson ?: return@launch
        _uiLocal.update { it.copy(isImporting = true) }
        try {
            val count = repository.importBackup(rawJson, isJson = true)
            val report = repository.runReconcileCheck()
            _uiLocal.update {
                it.copy(
                    isImporting = false,
                    importPreview = null,
                    importError = null,
                    debugReconcileReport = report
                )
            }
            emitMessage("Restored $count snapshot records cleanly")
        } catch (e: Exception) {
            _uiLocal.update { it.copy(isImporting = false) }
            emitMessage("Snapshot restore failed: ${e.message ?: "Invalid snapshot"}")
        }
    }

    fun dismissImportPreview() {
        _uiLocal.update { it.copy(importPreview = null) }
    }

    fun dismissImportError() {
        _uiLocal.update { it.copy(importError = null) }
    }

    fun undoImportBatch(batchId: String) = viewModelScope.launch {
        val ok = repository.undoImportBatch(batchId)
        if (ok) {
            val report = repository.runReconcileCheck()
            _uiLocal.update { st ->
                st.copy(
                    lastCommittedImportBatch = if (st.lastCommittedImportBatch?.batchId == batchId) null else st.lastCommittedImportBatch,
                    debugReconcileReport = report
                )
            }
            emitMessage("Undid import batch — all wallet & ledger totals restored")
        } else {
            emitMessage("Import batch was already undone")
        }
    }

    fun runDebugReconcileCheck() = viewModelScope.launch {
        if (!BuildConfig.DEBUG) return@launch
        val report = repository.runReconcileCheck()
        _uiLocal.update { it.copy(debugReconcileReport = report) }
        emitMessage(report.summary)
    }

    fun importBackupBytes(bytes: ByteArray, isJsonHint: Boolean) {
        prepareImportPreview(bytes = bytes, isJsonHint = isJsonHint)
    }
}
