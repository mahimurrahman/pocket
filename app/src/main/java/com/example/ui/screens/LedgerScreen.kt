package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdtFormatter
import com.example.data.PocketLedgerCalculator
import com.example.data.local.PocketTaxonomy
import com.example.data.local.TransactionEntity
import com.example.ui.PocketUiState
import com.example.ui.components.PocketCard
import com.example.ui.components.PocketFooterControls
import com.example.ui.components.PocketHeroCard
import com.example.ui.components.PocketIconWell
import com.example.ui.components.PocketSelectChip
import com.example.ui.components.SoftDeleteTwoStepModal
import com.example.ui.components.pocketIconForKey
import com.example.ui.theme.PocketThemeTokens
import com.example.ui.theme.formatTakaAnnotated
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LedgerScreen(
    state: PocketUiState,
    onSearchChange: (String) -> Unit,
    onSelectType: (String) -> Unit,
    onSelectWallet: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onClearFilters: () -> Unit,
    onOpenVoiceCopilot: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onConfirmSoftDeleteTransaction: (TransactionEntity) -> Unit,
    onExportCsv: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuickSettings: () -> Unit,
    onToggleTransportInLedger: () -> Unit = {},
    onOpenTransportHub: () -> Unit = {}
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val type = PocketThemeTokens.type
    val hPad = layout.horizontalPadding
    val masked = state.preferences.isPrivacyMasked
    val isAiActive = state.preferences.isAiActiveAndReady
    val filtered = state.filteredTransactions
    val hiddenTransportTxs = remember(state.transactions, state.ledgerFilter) {
        if (state.ledgerFilter.includeTransportInLedger ||
            state.ledgerFilter.selectedCategory.equals("Transport", ignoreCase = true) ||
            state.ledgerFilter.searchQuery.isNotBlank()
        ) {
            emptyList()
        } else {
            state.transactions.filter { !it.isDeleted && it.category.equals("Transport", ignoreCase = true) }
        }
    }
    val hiddenTransportTotal = remember(hiddenTransportTxs) {
        hiddenTransportTxs.sumOf { abs(it.amount) }
    }
    val filteredCashflow = remember(filtered) {
        PocketLedgerCalculator.computeCashflow(filtered, "All")
    }
    val filteredIn = filteredCashflow.earned
    val filteredOut = filteredCashflow.spent
    val filteredNet = filteredCashflow.net
    val savingsRate = if (filteredIn > 0.0) ((filteredNet / filteredIn) * 100).toInt().coerceIn(0, 100) else 0

    val grouped = remember(filtered) { filtered.groupBy { it.dateGroupLabel } }
    val allCategories = remember {
        listOf("All") + (PocketTaxonomy.expenseCategories + PocketTaxonomy.incomeCategories).distinct()
    }

    var showSummaryDialog by remember { mutableStateOf(false) }
    var pendingSoftDeleteTx by remember { mutableStateOf<TransactionEntity?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = layout.contentMaxWidth),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing)
        ) {
            // 1. Search Bar
            item {
                OutlinedTextField(
                    value = state.ledgerFilter.searchQuery,
                    onValueChange = onSearchChange,
                    textStyle = type.body,
                    placeholder = {
                        Text(
                            text = "Search title, category, wallet, note...",
                            style = type.bodySm,
                            color = ext.text3
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Search", tint = ext.text3)
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.ledgerFilter.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = ext.text2)
                                }
                            }
                            if (isAiActive) {
                                IconButton(
                                    onClick = onOpenVoiceCopilot,
                                    modifier = Modifier.testTag("ledger_voice_mic_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Voice search and log",
                                        tint = ext.primary
                                    )
                                }
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(layout.rMd),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ext.surface,
                        unfocusedContainerColor = ext.surface,
                        focusedBorderColor = ext.focusRing,
                        unfocusedBorderColor = ext.outlineStrong,
                        focusedTextColor = ext.text,
                        unfocusedTextColor = ext.text,
                        cursorColor = ext.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad)
                        .testTag("ledger_search_input")
                )
            }

            // 2. Tonal Filter Chip Rows (§6.6)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(listOf("All", "Expense", "Income", "Transfer")) { t ->
                            val (selBg, selBorder, selFg) = when (t) {
                                "Income" -> Triple(ext.incomeContainer, ext.income, ext.income)
                                "Expense" -> Triple(ext.expenseContainer, ext.expense, ext.expense)
                                "Transfer" -> Triple(ext.transferContainer, ext.transfer, ext.transfer)
                                else -> Triple(ext.primaryContainer, ext.primary, ext.onPrimaryContainer)
                            }
                            PocketSelectChip(
                                label = t,
                                selected = state.ledgerFilter.selectedType == t,
                                onClick = { onSelectType(t) },
                                selectedContainerColor = selBg,
                                selectedBorderColor = selBorder,
                                selectedContentColor = selFg,
                                modifier = Modifier.testTag("ledger_type_${t.lowercase()}")
                            )
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(listOf("All") + PocketTaxonomy.walletNames) { w ->
                            PocketSelectChip(
                                label = if (w == "All") "All Wallets" else w,
                                selected = state.ledgerFilter.selectedWallet == w,
                                onClick = { onSelectWallet(w) },
                                modifier = Modifier.testTag("ledger_wallet_${w.lowercase()}")
                            )
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(allCategories.filterNot { !state.ledgerFilter.includeTransportInLedger && it == "Transport" }) { c ->
                            PocketSelectChip(
                                label = if (c == "All") "All Categories" else c,
                                selected = state.ledgerFilter.selectedCategory == c,
                                onClick = { onSelectCategory(c) }
                            )
                        }
                        item {
                            PocketSelectChip(
                                label = if (state.ledgerFilter.includeTransportInLedger) "Transport: Shown" else "Transport: Hidden",
                                selected = state.ledgerFilter.includeTransportInLedger,
                                onClick = onToggleTransportInLedger
                            )
                        }
                    }
                }
            }

            // 3. Unified Hero Cashflow Summary Card (§6.3)
            item {
                PocketHeroCard(
                    isSavings = false,
                    modifier = Modifier.padding(horizontal = hPad)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "FILTERED CASHFLOW SUMMARY",
                                style = type.eyebrow,
                                color = ext.onHero2
                            )
                            Surface(
                                shape = CircleShape,
                                color = ext.heroGlass,
                                border = BorderStroke(1.dp, ext.heroGlassBorder)
                            ) {
                                Text(
                                    text = "$savingsRate% Net",
                                    style = type.caption,
                                    color = ext.onHero,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.CallReceived, contentDescription = null, tint = ext.onHero2, modifier = Modifier.size(14.dp))
                                    Text("EARNED", style = type.caption, color = ext.onHero2)
                                }
                                Text(
                                    text = formatTakaAnnotated("+" + BdtFormatter.formatWhole(filteredIn, masked), FontWeight.Bold),
                                    style = type.amountMd,
                                    color = ext.onHero,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.CallMade, contentDescription = null, tint = ext.onHero2, modifier = Modifier.size(14.dp))
                                    Text("SPENT", style = type.caption, color = ext.onHero2)
                                }
                                Text(
                                    text = formatTakaAnnotated("\u2212" + BdtFormatter.formatWhole(filteredOut, masked), FontWeight.Bold),
                                    style = type.amountMd,
                                    color = ext.onHero,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        imageVector = if (filteredNet >= 0.0) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                                        contentDescription = null,
                                        tint = ext.onHero2,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text("NET FLOW", style = type.caption, color = ext.onHero2)
                                }
                                Text(
                                    text = formatTakaAnnotated(BdtFormatter.formatSignedWhole(filteredNet, masked), FontWeight.Bold),
                                    style = type.amountMd,
                                    color = ext.onHero,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(ext.heroProgressTrack)
                        ) {
                            if (savingsRate > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((savingsRate / 100f).coerceIn(0.05f, 1f))
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(ext.heroProgressFill)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Transaction Count Header + CSV & Summary Actions
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${filtered.size} TRANSACTIONS",
                            style = type.eyebrow,
                            color = ext.text3
                        )
                        Text(
                            text = "Tap any card to edit",
                            style = type.caption,
                            color = ext.text3
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = ext.surface,
                            border = BorderStroke(1.dp, ext.outlineStrong),
                            modifier = Modifier
                                .sizeIn(minHeight = 40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onExportCsv)
                                .testTag("ledger_export_csv_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = "Export CSV", tint = ext.text2, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CSV", style = type.label, color = ext.text)
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = ext.surface,
                            border = BorderStroke(1.dp, ext.outlineStrong),
                            modifier = Modifier
                                .sizeIn(minHeight = 40.dp)
                                .clip(CircleShape)
                                .clickable { showSummaryDialog = true }
                                .testTag("ledger_summary_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Summarize, contentDescription = "View Summary", tint = ext.text2, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Summary", style = type.label, color = ext.text)
                            }
                        }
                    }
                }
            }

            // 4b. Clean Transport Isolation Notice (keeps Transport details in Transport tab)
            if (hiddenTransportTxs.isNotEmpty()) {
                item {
                    PocketCard(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        onClick = onOpenTransportHub,
                        modifier = Modifier
                            .padding(horizontal = hPad)
                            .testTag("ledger_transport_isolated_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PocketIconWell(
                                icon = Icons.Rounded.DirectionsBus,
                                contentDescription = "Transport",
                                tint = ext.transitViolet,
                                containerColor = ext.transitViolet.copy(alpha = ext.walletContainerAlpha),
                                size = 36.dp,
                                iconSize = 18.dp,
                                cornerRadius = layout.rSm
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${hiddenTransportTxs.size} transport trips in Transport tab",
                                    style = type.label.copy(fontWeight = FontWeight.SemiBold),
                                    color = ext.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatTakaAnnotated("Total commute: \u2212${BdtFormatter.formatWhole(hiddenTransportTotal, masked)} • Tap to view details", FontWeight.Medium),
                                    style = type.caption,
                                    color = ext.text2,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "Open →",
                                style = type.caption.copy(fontWeight = FontWeight.Bold),
                                color = ext.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // 5. Grouped Transactions or Clean Empty State (§6.16)
            if (filtered.isEmpty()) {
                item {
                    PocketCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = hPad)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PocketIconWell(
                                icon = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = ext.onPrimaryContainer,
                                containerColor = ext.primaryContainer,
                                size = 48.dp,
                                iconSize = 24.dp,
                                cornerRadius = layout.rMd
                            )
                            Text(
                                text = if (state.transactions.isEmpty()) "Your Ledger Is Empty" else "No matching transactions",
                                style = type.title,
                                color = ext.text
                            )
                            Text(
                                text = if (state.transactions.isEmpty()) "Tap the + button in the dock to record your first income or expense."
                                else "Try clearing search or filter chips.",
                                style = type.bodySm,
                                color = ext.text2,
                                textAlign = TextAlign.Center
                            )
                            if (state.transactions.isNotEmpty()) {
                                TextButton(onClick = onClearFilters) {
                                    Text("Reset All Filters", style = type.label, color = ext.primary)
                                }
                            }
                        }
                    }
                }
            } else {
                grouped.forEach { (dateLabel, txs) ->
                    item(key = "header_$dateLabel") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = hPad)
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(dateLabel, style = type.eyebrow, color = ext.text3)
                            val dayNet = txs.filter { it.type != "transfer" }.sumOf { it.amount }
                            Text(
                                text = formatTakaAnnotated(BdtFormatter.formatSignedWhole(dayNet, masked), FontWeight.Bold),
                                style = type.label,
                                color = if (dayNet >= 0.0) ext.income else ext.expense
                            )
                        }
                    }

                    items(txs, key = { it.id }) { tx ->
                        LedgerTransactionCard(
                            tx = tx,
                            masked = masked,
                            onEdit = { onEditTransaction(tx) },
                            onRequestDelete = { pendingSoftDeleteTx = tx },
                            modifier = Modifier.padding(horizontal = hPad)
                        )
                    }
                }
            }

            item {
                PocketFooterControls(
                    onOpenSettings = onOpenSettings,
                    onOpenQuickSettings = onOpenQuickSettings
                )
            }
        }
    }

    if (showSummaryDialog) {
        val catBreakdown = filtered.filter { it.type == "expense" }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { abs(it.amount) } }
            .entries.sortedByDescending { it.value }

        AlertDialog(
            onDismissRequest = { showSummaryDialog = false },
            containerColor = ext.surface,
            title = { Text("Filtered Ledger Summary", style = type.titleLg, color = ext.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = formatTakaAnnotated("${filtered.size} entries • Net ${BdtFormatter.formatSignedWhole(filteredNet, masked)}", FontWeight.Bold),
                        style = type.title,
                        color = ext.primary
                    )
                    HorizontalDivider(color = ext.outline)
                    if (catBreakdown.isEmpty()) {
                        Text("No expense categories in current view.", style = type.bodySm, color = ext.text2)
                    } else {
                        catBreakdown.forEach { (cat, sum) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(cat, style = type.bodySm, color = ext.text)
                                Text(
                                    text = formatTakaAnnotated("\u2212" + BdtFormatter.formatWhole(sum, masked), FontWeight.Bold),
                                    style = type.label,
                                    color = ext.expense
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSummaryDialog = false }) {
                    Text("Close", style = type.label, color = ext.primary)
                }
            }
        )
    }

    pendingSoftDeleteTx?.let { tx ->
        SoftDeleteTwoStepModal(
            itemLabel = tx.title,
            impactNote = if (tx.type == "transfer" && tx.toWalletName.isNotBlank()) {
                "Transfer (${tx.walletName} → ${tx.toWalletName}) will be safely reversed on both wallets."
            } else {
                "Its ${BdtFormatter.formatSignedWhole(tx.amount)} impact on ${tx.walletName} will be safely reversed."
            },
            onDismiss = { pendingSoftDeleteTx = null },
            onConfirmed = {
                onConfirmSoftDeleteTransaction(tx)
                pendingSoftDeleteTx = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LedgerTransactionCard(
    tx: TransactionEntity,
    masked: Boolean,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val type = PocketThemeTokens.type
    val isIncome = tx.type == "income"
    val isTransfer = tx.type == "transfer"
    val walletPath = if (isTransfer && tx.toWalletName.isNotBlank()) {
        "${tx.walletName} → ${tx.toWalletName}"
    } else {
        tx.walletName
    }
    val tags = remember(tx.tagsCsv) {
        tx.tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }
    val (rowTint, rowBg) = when {
        isIncome -> ext.income to ext.incomeContainer
        isTransfer -> ext.transfer to ext.transferContainer
        else -> ext.expense to ext.expenseContainer
    }
    val displayTitle = tx.displayPrimaryTitle()
    val extraNote = tx.displayExtraNote()
    val isTransport = tx.category.equals("Transport", ignoreCase = true) && !isTransfer

    PocketCard(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        onClick = onEdit,
        modifier = modifier
            .sizeIn(minHeight = 72.dp)
            .testTag("ledger_tx_card_${tx.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Header row: full readable title + crisp single-line amount + delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PocketIconWell(
                    icon = pocketIconForKey(tx.iconKey),
                    contentDescription = tx.category,
                    tint = rowTint,
                    containerColor = rowBg,
                    size = 42.dp,
                    iconSize = 20.dp,
                    cornerRadius = layout.rMd
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle,
                        style = type.titleLg.copy(fontWeight = FontWeight.SemiBold),
                        color = ext.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (extraNote.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = extraNote,
                            style = type.bodySm,
                            color = ext.text2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = formatTakaAnnotated(
                        if (isTransfer) BdtFormatter.formatWhole(abs(tx.amount), masked)
                        else BdtFormatter.formatSignedExact(tx.amount, masked),
                        FontWeight.Bold
                    ),
                    style = type.title.copy(fontWeight = FontWeight.Bold),
                    color = rowTint,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onRequestDelete)
                        .testTag("ledger_delete_${tx.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Move ${tx.title} to trash",
                        tint = ext.text3,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Structured Metadata Row (easy to read, never squeezed)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${tx.category} • $walletPath",
                    style = type.bodySm.copy(fontWeight = FontWeight.Medium),
                    color = ext.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = tx.timeLabel,
                    style = type.caption.copy(fontWeight = FontWeight.Medium),
                    color = ext.text3,
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Badges & Tags in non-squeezing FlowRow (never breaks #tags mid-word)
            if (isTransport || tx.isAiGenerated || tx.isVerified || tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isTransport) {
                        val transitMode = PocketTaxonomy.inferTransportMode("${tx.title} ${tx.note}")
                        Surface(shape = CircleShape, color = ext.incomeContainer) {
                            Text(
                                text = transitMode,
                                style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.income,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (tx.isAiGenerated) {
                        Surface(shape = CircleShape, color = ext.primaryContainer) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.onPrimaryContainer, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("AI", style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = ext.onPrimaryContainer, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    if (tx.isVerified) {
                        Surface(shape = CircleShape, color = ext.incomeContainer) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = ext.income, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Verified", style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = ext.income, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    tags.take(3).forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(layout.rSm),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline)
                        ) {
                            Text(
                                text = tag,
                                style = type.caption,
                                color = ext.text2,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
