package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Commute
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdtFormatter
import com.example.data.local.ApiHealthStatus
import com.example.data.local.CommuteLogEntity
import com.example.data.local.PeopleEntryWithHistory
import com.example.data.local.PeopleRepaymentEntity
import com.example.data.local.PocketTaxonomy
import com.example.data.local.TransactionEntity
import com.example.ui.QuickEntryModalState
import com.example.ui.QuickEntryMode
import com.example.ui.theme.PocketThemeTokens
import com.example.ui.theme.formatTakaAnnotated
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

@Composable
private fun PocketSheetDragHandle() {
    val ext = PocketThemeTokens.extended
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 4.dp)
                .clip(CircleShape)
                .background(ext.outlineStrong)
        )
    }
}

@Composable
private fun pocketOutlinedFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = PocketThemeTokens.extended.surface,
    unfocusedContainerColor = PocketThemeTokens.extended.surface,
    focusedBorderColor = PocketThemeTokens.extended.focusRing,
    unfocusedBorderColor = PocketThemeTokens.extended.outlineStrong,
    focusedLabelColor = PocketThemeTokens.extended.primary,
    unfocusedLabelColor = PocketThemeTokens.extended.text3,
    focusedTextColor = PocketThemeTokens.extended.text,
    unfocusedTextColor = PocketThemeTokens.extended.text,
    cursorColor = PocketThemeTokens.extended.primary
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickEntryBottomSheet(
    modalState: QuickEntryModalState,
    isAiEnabled: Boolean,
    onDismiss: () -> Unit,
    onOpenVoiceCopilot: () -> Unit,
    onOpenTransportHub: () -> Unit,
    onSubmit: (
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
        transportMode: String
    ) -> Unit
) {
    if (!modalState.isVisible) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = PocketThemeTokens.extended
    val str = PocketThemeTokens.strings
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout

    var selectedMode by remember(modalState) { mutableStateOf(modalState.mode) }
    var amountText by remember(modalState) {
        mutableStateOf(modalState.editingTransaction?.let { abs(it.amount).toInt().toString() } ?: "")
    }
    var titleText by remember(modalState) {
        mutableStateOf(modalState.editingTransaction?.title ?: "")
    }
    var noteText by remember(modalState) {
        mutableStateOf(modalState.editingTransaction?.note ?: "")
    }
    var selectedWalletId by remember(modalState) {
        mutableStateOf(modalState.editingTransaction?.walletId ?: modalState.initialWalletId)
    }
    var selectedToWalletId by remember(modalState) {
        mutableStateOf(
            modalState.editingTransaction?.toWalletId?.takeIf { it.isNotBlank() }
                ?: modalState.initialToWalletId.takeIf { it != (modalState.editingTransaction?.walletId ?: modalState.initialWalletId) }
                ?: PocketTaxonomy.walletIds.first { it != (modalState.editingTransaction?.walletId ?: modalState.initialWalletId) }
        )
    }
    var selectedTimestamp by remember(modalState) {
        mutableLongStateOf(modalState.editingTransaction?.timestampMillis ?: modalState.initialTimestampMillis ?: System.currentTimeMillis())
    }
    var adjustPeopleWallet by remember(modalState) { mutableStateOf(true) }

    val categories = remember(selectedMode) {
        when (selectedMode) {
            QuickEntryMode.INCOME -> PocketTaxonomy.incomeCategories
            QuickEntryMode.TRANSFER -> PocketTaxonomy.transferCategories
            QuickEntryMode.LENT, QuickEntryMode.BORROWED -> listOf("Personal", "Family", "Friends")
            QuickEntryMode.EXPENSE -> PocketTaxonomy.expenseCategories
        }
    }
    var selectedCategory by remember(modalState, selectedMode) {
        mutableStateOf(modalState.editingTransaction?.category?.takeIf { it in categories } ?: categories.first())
    }
    var userManuallyPickedCategory by remember(modalState, selectedMode) {
        mutableStateOf(modalState.editingTransaction != null)
    }
    var autoMatchedCategory by remember(modalState, selectedMode) {
        mutableStateOf(false)
    }
    var selectedTransportMode by remember(modalState) { mutableStateOf("Rickshaw") }
    var userManuallyPickedTransportMode by remember(modalState) { mutableStateOf(false) }

    LaunchedEffect(selectedMode) {
        if (selectedCategory !in categories) selectedCategory = categories.first()
    }
    LaunchedEffect(selectedWalletId) {
        if (selectedToWalletId == selectedWalletId) {
            selectedToWalletId = PocketTaxonomy.walletIds.first { it != selectedWalletId }
        }
    }
    LaunchedEffect(titleText, selectedMode) {
        if (!userManuallyPickedCategory &&
            (selectedMode == QuickEntryMode.EXPENSE || selectedMode == QuickEntryMode.INCOME) &&
            titleText.trim().length >= 2
        ) {
            val typeStr = if (selectedMode == QuickEntryMode.INCOME) "income" else "expense"
            val inferred = PocketTaxonomy.inferCategory(titleText, typeStr)
            if (inferred != null && inferred in categories) {
                selectedCategory = inferred
                autoMatchedCategory = true
            }
        } else if (titleText.isBlank() && !userManuallyPickedCategory) {
            autoMatchedCategory = false
        }
        if (!userManuallyPickedTransportMode &&
            selectedMode == QuickEntryMode.EXPENSE &&
            PocketTaxonomy.isTransportKeyword(titleText)
        ) {
            selectedTransportMode = PocketTaxonomy.inferTransportMode(titleText)
        }
    }

    val isPeopleMode = selectedMode == QuickEntryMode.LENT || selectedMode == QuickEntryMode.BORROWED
    val isTransferMode = selectedMode == QuickEntryMode.TRANSFER
    val isDirectTransportExpense = selectedMode == QuickEntryMode.EXPENSE &&
        selectedCategory.equals("Transport", ignoreCase = true) &&
        modalState.editingTransaction == null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.surface,
        scrimColor = ext.scrim,
        shape = RoundedCornerShape(topStart = layout.rSheetTop, topEnd = layout.rSheetTop),
        dragHandle = { PocketSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = layout.heroPadding)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (modalState.editingTransaction != null) str.editEntryTitle else str.quickEntryTitle,
                            style = type.titleLg,
                            color = ext.text
                        )
                        Text(
                            text = str.quickEntrySubtitle,
                            style = type.caption,
                            color = ext.text3
                        )
                    }
                    if (isAiEnabled) {
                        Surface(
                            shape = CircleShape,
                            color = ext.primaryContainer,
                            modifier = Modifier
                                .sizeIn(minHeight = 40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    onDismiss()
                                    onOpenVoiceCopilot()
                                }
                                .testTag("quick_entry_voice_ai_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = str.quickVoiceAi,
                                    tint = ext.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = str.quickVoiceAi,
                                    style = type.label,
                                    color = ext.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                // Semantic Type Selector (§6.9)
                val modes = if (modalState.editingTransaction != null) {
                    listOf(QuickEntryMode.EXPENSE, QuickEntryMode.INCOME, QuickEntryMode.TRANSFER)
                } else {
                    listOf(
                        QuickEntryMode.EXPENSE,
                        QuickEntryMode.INCOME,
                        QuickEntryMode.TRANSFER,
                        QuickEntryMode.LENT,
                        QuickEntryMode.BORROWED
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    modes.forEach { mode ->
                        val (chipBg, chipBorder, chipFg) = when (mode) {
                            QuickEntryMode.INCOME -> Triple(ext.incomeContainer, ext.income, ext.income)
                            QuickEntryMode.EXPENSE -> Triple(ext.expenseContainer, ext.expense, ext.expense)
                            QuickEntryMode.TRANSFER -> Triple(ext.transferContainer, ext.transfer, ext.transfer)
                            QuickEntryMode.LENT, QuickEntryMode.BORROWED -> Triple(ext.debtContainer, ext.debt, ext.debt)
                        }
                        PocketSelectChip(
                            label = str.displayQuickEntryMode(mode.name),
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            selectedContainerColor = chipBg,
                            selectedBorderColor = chipBorder,
                            selectedContentColor = chipFg,
                            modifier = Modifier.testTag("quick_entry_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                // Large Amount Field (§6.7: 32/40 tabular, min 72dp, r-md)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input -> if (input.all { it.isDigit() || it == '.' }) amountText = input },
                    label = { Text("Amount (BDT ৳)", style = type.caption) },
                    prefix = {
                        Text(
                            text = "৳ ",
                            style = type.amount,
                            color = ext.text3
                        )
                    },
                    textStyle = type.amount.copy(color = ext.text),
                    shape = RoundedCornerShape(layout.rMd),
                    colors = pocketOutlinedFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 72.dp)
                        .testTag("quick_entry_amount_input")
                )

                // Quick-amount chips (§6.7: surface-2 fill, NO border, min 36dp, 13/18 tabular)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(50, 100, 250, 500, 1000, 5000).forEach { preset ->
                        Surface(
                            shape = CircleShape,
                            color = ext.surface2,
                            modifier = Modifier
                                .sizeIn(minHeight = 36.dp)
                                .clip(CircleShape)
                                .clickable { amountText = preset.toString() }
                        ) {
                            Text(
                                text = "+৳$preset",
                                style = type.label,
                                color = ext.text2,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    textStyle = type.body,
                    label = {
                        Text(
                            when {
                                isPeopleMode -> "Person Name"
                                isTransferMode -> "Transfer Label (Optional)"
                                else -> "Description / Merchant"
                            },
                            style = type.caption
                        )
                    },
                    placeholder = {
                        Text(
                            when {
                                isPeopleMode -> "Enter person name"
                                isTransferMode -> "${PocketTaxonomy.walletNameForId(selectedWalletId)} → ${PocketTaxonomy.walletNameForId(selectedToWalletId)}"
                                else -> "e.g. Bazar, Rickshaw, Salary"
                            },
                            style = type.bodySm,
                            color = ext.text3
                        )
                    },
                    shape = RoundedCornerShape(layout.rMd),
                    colors = pocketOutlinedFieldColors(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_entry_title_input")
                )

                val walletHeader = when (selectedMode) {
                    QuickEntryMode.LENT -> "GIVEN FROM WALLET"
                    QuickEntryMode.BORROWED -> "RECEIVED IN WALLET"
                    QuickEntryMode.TRANSFER -> "FROM WALLET"
                    else -> "WALLET"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = walletHeader,
                        style = type.eyebrow,
                        color = ext.text3
                    )
                    if (isTransferMode) {
                        Surface(
                            shape = CircleShape,
                            color = ext.surface2,
                            modifier = Modifier
                                .sizeIn(minHeight = 36.dp)
                                .clip(CircleShape)
                                .clickable {
                                    val oldFrom = selectedWalletId
                                    selectedWalletId = selectedToWalletId
                                    selectedToWalletId = oldFrom
                                }
                                .testTag("transfer_swap_wallets_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap wallets", tint = ext.text2, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Swap", style = type.label, color = ext.text2)
                            }
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PocketTaxonomy.walletIds.forEach { wId ->
                        val wName = PocketTaxonomy.walletNameForId(wId)
                        PocketSelectChip(
                            label = str.displayWallet(wName),
                            selected = selectedWalletId == wId,
                            onClick = { selectedWalletId = wId },
                            modifier = Modifier.testTag("quick_entry_wallet_$wId")
                        )
                    }
                }

                if (isTransferMode) {
                    Text(
                        text = if (str.isBangla) "গন্তব্য ওয়ালেট" else "TO WALLET",
                        style = type.eyebrow,
                        color = ext.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PocketTaxonomy.walletIds.filter { it != selectedWalletId }.forEach { wId ->
                            val wName = PocketTaxonomy.walletNameForId(wId)
                            PocketSelectChip(
                                label = str.displayWallet(wName),
                                selected = selectedToWalletId == wId,
                                onClick = { selectedToWalletId = wId },
                                modifier = Modifier.testTag("quick_entry_to_wallet_$wId")
                            )
                        }
                    }
                }

                if (isPeopleMode) {
                    Surface(
                        shape = RoundedCornerShape(layout.rMd),
                        color = ext.surface2,
                        border = BorderStroke(1.dp, ext.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (selectedMode == QuickEntryMode.LENT) "Deduct from wallet balance"
                                    else "Add to wallet balance",
                                    style = type.label,
                                    color = ext.text
                                )
                                Text(
                                    text = "Automatically updates ${PocketTaxonomy.walletNameForId(selectedWalletId)}",
                                    style = type.caption,
                                    color = ext.text3
                                )
                            }
                            Switch(
                                checked = adjustPeopleWallet,
                                onCheckedChange = { adjustPeopleWallet = it },
                                modifier = Modifier.testTag("people_adjust_wallet_switch")
                            )
                        }
                    }
                } else if (!isTransferMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CATEGORY (${categories.size})",
                            style = type.eyebrow,
                            color = ext.text3
                        )
                        if (autoMatchedCategory) {
                            Surface(
                                shape = CircleShape,
                                color = ext.incomeContainer
                            ) {
                                Text(
                                    text = "Auto: $selectedCategory",
                                    style = type.caption,
                                    color = ext.income,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            val catType = if (selectedMode == QuickEntryMode.INCOME) "income" else "expense"
                            PocketSelectChip(
                                label = str.displayCategory(cat),
                                selected = selectedCategory == cat,
                                leadingIcon = pocketIconForKey(PocketTaxonomy.iconKeyForCategory(cat, catType)),
                                onClick = {
                                    selectedCategory = cat
                                    userManuallyPickedCategory = true
                                    autoMatchedCategory = false
                                },
                                modifier = Modifier.testTag("quick_entry_cat_${cat.lowercase().replace(" ", "_")}")
                            )
                        }
                    }

                    if (isDirectTransportExpense) {
                        Surface(
                            shape = RoundedCornerShape(layout.rLg),
                            color = ext.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, ext.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_entry_transport_panel")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Commute,
                                            contentDescription = null,
                                            tint = ext.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = str.transportModeTitle,
                                            style = type.eyebrow,
                                            color = ext.primary
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = ext.primary,
                                        modifier = Modifier
                                            .sizeIn(minHeight = 36.dp)
                                            .clip(CircleShape)
                                            .clickable(onClick = onOpenTransportHub)
                                            .testTag("quick_entry_open_transport_hub")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = str.openTransport,
                                                style = type.caption.copy(fontWeight = FontWeight.Bold),
                                                color = ext.onPrimary
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = str.openTransport,
                                                tint = ext.onPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = str.transportModeHint,
                                    style = type.caption,
                                    color = ext.text2
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PocketTaxonomy.transportModes.forEach { mode ->
                                        PocketSelectChip(
                                            label = str.displayTransportMode(mode),
                                            selected = selectedTransportMode == mode,
                                            leadingIcon = pocketIconForKey(PocketTaxonomy.iconKeyForTransportMode(mode)),
                                            onClick = {
                                                selectedTransportMode = mode
                                                userManuallyPickedTransportMode = true
                                            },
                                            modifier = Modifier.testTag("quick_entry_transport_${mode.lowercase().replace(" ", "_").replace("/", "")}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                DateStepperBar(
                    timestampMillis = selectedTimestamp,
                    onTimestampChange = { selectedTimestamp = it }
                )

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    textStyle = type.body,
                    label = { Text("Note (Optional)", style = type.caption) },
                    shape = RoundedCornerShape(layout.rMd),
                    colors = pocketOutlinedFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Semantic Impact Preview Strip (§6.9)
                val previewAmount = amountText.toDoubleOrNull() ?: 0.0
                val previewDateLabel = remember(selectedTimestamp) {
                    SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).format(Date(selectedTimestamp))
                }
                val fromWalletName = PocketTaxonomy.walletNameForId(selectedWalletId)
                val toWalletName = PocketTaxonomy.walletNameForId(selectedToWalletId)
                val previewImpact = when (selectedMode) {
                    QuickEntryMode.TRANSFER -> "$fromWalletName → $toWalletName • Transfer"
                    QuickEntryMode.INCOME -> "+$fromWalletName • $selectedCategory"
                    QuickEntryMode.EXPENSE -> if (isDirectTransportExpense) {
                        "\u2212$fromWalletName • Transport ($selectedTransportMode)"
                    } else {
                        "\u2212$fromWalletName • $selectedCategory"
                    }
                    QuickEntryMode.LENT -> if (adjustPeopleWallet) "\u2212$fromWalletName • Lent (পাওনা)" else "Record Only • Lent (পাওনা)"
                    QuickEntryMode.BORROWED -> if (adjustPeopleWallet) "+$fromWalletName • Borrowed (দেনা)" else "Record Only • Borrowed (দেনা)"
                }
                val (previewAccent, previewBg, previewIcon) = when (selectedMode) {
                    QuickEntryMode.INCOME -> Triple(ext.income, ext.incomeContainer, Icons.AutoMirrored.Rounded.CallReceived)
                    QuickEntryMode.EXPENSE -> Triple(ext.expense, ext.expenseContainer, Icons.AutoMirrored.Rounded.CallMade)
                    QuickEntryMode.TRANSFER -> Triple(ext.transfer, ext.transferContainer, Icons.Rounded.SwapHoriz)
                    QuickEntryMode.LENT, QuickEntryMode.BORROWED -> Triple(ext.debt, ext.debtContainer, Icons.Rounded.People)
                }

                Surface(
                    shape = RoundedCornerShape(layout.rMd),
                    color = previewBg,
                    border = BorderStroke(1.dp, previewAccent.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_entry_impact_preview")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = previewIcon,
                            contentDescription = null,
                            tint = previewAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = previewImpact,
                                style = type.label,
                                color = previewAccent
                            )
                            Text(
                                text = "Date: $previewDateLabel",
                                style = type.caption,
                                color = ext.text2
                            )
                        }
                        if (previewAmount > 0.0) {
                            Text(
                                text = formatTakaAnnotated(BdtFormatter.formatWhole(previewAmount), FontWeight.Bold),
                                style = type.title,
                                color = previewAccent
                            )
                        }
                    }
                }
            }

            // Sticky Bottom Bar (§6.9: 1dp top hairline --outline, Cancel 40% + Save 60%)
            HorizontalDivider(thickness = 1.dp, color = ext.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.surface)
                    .navigationBarsPadding()
                    .padding(horizontal = layout.heroPadding, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(layout.rLg),
                    border = BorderStroke(1.dp, ext.outlineStrong),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.text),
                    modifier = Modifier
                        .weight(0.4f)
                        .sizeIn(minHeight = 52.dp)
                ) {
                    Text(str.cancel, style = type.label)
                }

                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull() ?: 0.0
                        onSubmit(
                            selectedMode,
                            titleText.trim(),
                            selectedCategory,
                            selectedWalletId,
                            selectedToWalletId,
                            amt,
                            noteText.trim(),
                            selectedTimestamp,
                            adjustPeopleWallet,
                            modalState.editingTransaction,
                            if (isDirectTransportExpense) selectedTransportMode else ""
                        )
                    },
                    shape = RoundedCornerShape(layout.rLg),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.primary,
                        contentColor = ext.onPrimary,
                        disabledContainerColor = ext.surface2,
                        disabledContentColor = ext.text3
                    ),
                    modifier = Modifier
                        .weight(0.6f)
                        .sizeIn(minHeight = 52.dp)
                        .testTag("quick_entry_save_button")
                ) {
                    Text(
                        text = when {
                            modalState.editingTransaction != null -> str.saveChanges
                            isTransferMode -> str.transferNow
                            isDirectTransportExpense -> str.saveToTransport
                            else -> str.saveToLedger
                        },
                        style = type.label.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateStepperBar(
    timestampMillis: Long,
    onTimestampChange: (Long) -> Unit
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    val dateFmt = remember { SimpleDateFormat("EEE, dd MMM yyyy", Locale.US) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val initialUtcMillis = remember(timestampMillis) {
            val localCal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(localCal.get(Calendar.YEAR), localCal.get(Calendar.MONTH), localCal.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedUtc = datePickerState.selectedDateMillis
                        if (pickedUtc != null) {
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = pickedUtc
                            }
                            val mergedLocal = Calendar.getInstance().apply {
                                timeInMillis = timestampMillis
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            }
                            onTimestampChange(mergedLocal.timeInMillis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Surface(
        shape = RoundedCornerShape(layout.rMd),
        color = ext.surface2,
        border = BorderStroke(1.dp, ext.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onTimestampChange(timestampMillis - 86_400_000L) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous day", tint = ext.text2)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(layout.rSm))
                    .clickable { showDatePicker = true }
                    .padding(vertical = 6.dp)
                    .testTag("quick_entry_date_picker_btn")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = "Pick date from calendar",
                        tint = ext.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "DATE • TAP TO PICK",
                        style = type.eyebrow,
                        color = ext.primary
                    )
                }
                Text(
                    text = dateFmt.format(Date(timestampMillis)),
                    style = type.label.copy(fontWeight = FontWeight.Bold),
                    color = ext.text
                )
            }
            IconButton(
                onClick = { onTimestampChange(timestampMillis + 86_400_000L) },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next day", tint = ext.text2)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CommuteEditBottomSheet(
    log: CommuteLogEntity?,
    onDismiss: () -> Unit,
    onSave: (
        oldLog: CommuteLogEntity,
        newMode: String,
        newIconKey: String,
        newFare: Double,
        newWalletId: String,
        newRouteNote: String,
        newTimestampMillis: Long
    ) -> Unit
) {
    if (log == null) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout

    val modes = remember {
        listOf(
            "Rickshaw" to "pedal_bike",
            "Bus" to "directions_bus",
            "Metro" to "train",
            "CNG / Auto" to "local_taxi",
            "Leguna" to "airport_shuttle",
            "Ride / Bike" to "two_wheeler",
            "On Foot" to "directions_walk"
        )
    }

    var selectedMode by remember(log) { mutableStateOf(log.mode) }
    var selectedIcon by remember(log) { mutableStateOf(log.iconKey) }
    var fareText by remember(log) { mutableStateOf(log.fare.toInt().toString()) }
    var walletId by remember(log) { mutableStateOf(log.walletId) }
    var routeNote by remember(log) { mutableStateOf(log.routeNote) }
    var timestamp by remember(log) { mutableLongStateOf(log.timestampMillis) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.surface,
        scrimColor = ext.scrim,
        shape = RoundedCornerShape(topStart = layout.rSheetTop, topEnd = layout.rSheetTop),
        dragHandle = { PocketSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = layout.heroPadding)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Edit Transport Trip", style = type.titleLg, color = ext.text)

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    modes.forEach { (m, icon) ->
                        PocketSelectChip(
                            label = m,
                            selected = selectedMode == m,
                            leadingIcon = pocketIconForKey(icon),
                            onClick = {
                                selectedMode = m
                                selectedIcon = icon
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = fareText,
                    onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) fareText = it },
                    label = { Text("Fare (৳)", style = type.caption) },
                    prefix = { Text("৳ ", style = type.amount, color = ext.text3) },
                    textStyle = type.amount.copy(color = ext.text),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(layout.rMd),
                    colors = pocketOutlinedFieldColors(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 72.dp)
                )

                Text("WALLET", style = type.eyebrow, color = ext.text3)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PocketTaxonomy.walletIds.forEach { wId ->
                        PocketSelectChip(
                            label = PocketTaxonomy.walletNameForId(wId),
                            selected = walletId == wId,
                            onClick = { walletId = wId }
                        )
                    }
                }

                OutlinedTextField(
                    value = routeNote,
                    onValueChange = { routeNote = it },
                    textStyle = type.body,
                    label = { Text("Route / Note", style = type.caption) },
                    shape = RoundedCornerShape(layout.rMd),
                    colors = pocketOutlinedFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                DateStepperBar(timestampMillis = timestamp, onTimestampChange = { timestamp = it })
            }

            HorizontalDivider(thickness = 1.dp, color = ext.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.surface)
                    .navigationBarsPadding()
                    .padding(horizontal = layout.heroPadding, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(layout.rLg),
                    border = BorderStroke(1.dp, ext.outlineStrong),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.text),
                    modifier = Modifier
                        .weight(0.4f)
                        .sizeIn(minHeight = 52.dp)
                ) {
                    Text("Cancel", style = type.label)
                }
                Button(
                    onClick = {
                        val f = fareText.toDoubleOrNull() ?: log.fare
                        onSave(log, selectedMode, selectedIcon, f, walletId, routeNote, timestamp)
                    },
                    shape = RoundedCornerShape(layout.rLg),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primary, contentColor = ext.onPrimary),
                    modifier = Modifier
                        .weight(0.6f)
                        .sizeIn(minHeight = 52.dp)
                        .testTag("commute_edit_save_btn")
                ) {
                    Text("Save Changes", style = type.label.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EarningTargetDialog(
    isVisible: Boolean,
    currentTarget: Double,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    if (!isVisible) return
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    var targetText by remember(currentTarget, isVisible) {
        mutableStateOf(if (currentTarget > 0.0) currentTarget.toInt().toString() else "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surface,
        icon = {
            PocketIconWell(
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                contentDescription = null,
                tint = ext.income,
                containerColor = ext.incomeContainer,
                size = 44.dp,
                iconSize = 22.dp,
                cornerRadius = layout.rMd
            )
        },
        title = { Text("Monthly Earning Target", style = type.titleLg, color = ext.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Set your monthly income goal in ৳ to track your Earn Pace % across Day, Week, Month, and Year.",
                    style = type.bodySm,
                    color = ext.text2
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) targetText = it },
                    label = { Text("Monthly Goal (৳)", style = type.caption) },
                    prefix = { Text("৳ ", style = type.amountMd, color = ext.text3) },
                    textStyle = type.amountMd.copy(color = ext.text),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(layout.rMd),
                    colors = pocketOutlinedFieldColors(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("earning_target_input")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(25_000, 50_000, 80_000, 100_000).forEach { preset ->
                        Surface(
                            shape = CircleShape,
                            color = ext.surface2,
                            modifier = Modifier
                                .sizeIn(minHeight = 36.dp)
                                .clip(CircleShape)
                                .clickable { targetText = preset.toString() }
                        ) {
                            Text(
                                text = formatTakaAnnotated(BdtFormatter.formatWhole(preset.toDouble()), FontWeight.SemiBold),
                                style = type.label,
                                color = ext.text2,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row {
                if (currentTarget > 0.0) {
                    TextButton(onClick = { onSave(0.0) }) { Text("Clear", style = type.label, color = ext.expense) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel", style = type.label, color = ext.text2) }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(targetText.toDoubleOrNull() ?: 0.0) },
                shape = RoundedCornerShape(layout.rMd),
                colors = ButtonDefaults.buttonColors(containerColor = ext.primary, contentColor = ext.onPrimary),
                modifier = Modifier.testTag("earning_target_save_btn")
            ) {
                Text("Save Target", style = type.label.copy(fontWeight = FontWeight.Bold))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PeopleSettlementSheet(
    item: PeopleEntryWithHistory?,
    onDismiss: () -> Unit,
    onConfirmRepayment: (PeopleEntryWithHistory, Double, String, String) -> Unit
) {
    if (item == null) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout

    var amountText by remember(item) { mutableStateOf(item.remainingAmount.toInt().toString()) }
    var selectedWalletId by remember(item) { mutableStateOf(item.entry.originWalletId) }
    var noteText by remember(item) { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.surface,
        scrimColor = ext.scrim,
        shape = RoundedCornerShape(topStart = layout.rSheetTop, topEnd = layout.rSheetTop),
        dragHandle = { PocketSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = layout.heroPadding)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (item.isLent) "Record Repayment • Lent (পাওনা)" else "Pay Back • Borrowed (দেনা)",
                    style = type.titleLg,
                    color = ext.text
                )
                Surface(
                    shape = RoundedCornerShape(layout.rMd),
                    color = ext.surface2,
                    border = BorderStroke(1.dp, ext.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.entry.personName, style = type.title, color = ext.text)
                            Text(
                                text = if (item.isLent) "Given via ${item.entry.originWalletName}"
                                else "Received in ${item.entry.originWalletName}",
                                style = type.caption,
                                color = ext.text3
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("REMAINING", style = type.eyebrow, color = ext.text3)
                            Text(
                                text = formatTakaAnnotated(
                                    (if (item.isLent) "+" else "\u2212") + BdtFormatter.formatWhole(item.remainingAmount),
                                    FontWeight.Bold
                                ),
                                style = type.amountMd,
                                color = if (item.isLent) ext.income else ext.expense
                            )
                        }
                    }
                }

                Text(
                    text = if (item.isLent) "RETURNED INTO WHICH WALLET?" else "PAID BACK FROM WHICH WALLET?",
                    style = type.eyebrow,
                    color = ext.primary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PocketTaxonomy.walletIds.forEach { wId ->
                        PocketSelectChip(
                            label = PocketTaxonomy.walletNameForId(wId),
                            selected = selectedWalletId == wId,
                            onClick = { selectedWalletId = wId },
                            modifier = Modifier.testTag("settle_wallet_$wId")
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) amountText = it },
                    label = { Text("Repayment Amount (৳)", style = type.caption) },
                    prefix = { Text("৳ ", style = type.amount, color = ext.text3) },
                    textStyle = type.amount.copy(color = ext.text),
                    shape = RoundedCornerShape(layout.rMd),
                    colors = pocketOutlinedFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 72.dp)
                        .testTag("settle_amount_input")
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PocketSelectChip(
                        label = "Full (${BdtFormatter.formatWhole(item.remainingAmount)})",
                        selected = amountText.toDoubleOrNull()?.let { abs(it - item.remainingAmount) < 1.0 } == true,
                        onClick = { amountText = item.remainingAmount.toInt().toString() }
                    )
                    if (item.remainingAmount >= 20.0) {
                        val half = (item.remainingAmount / 2.0).toInt()
                        PocketSelectChip(
                            label = "50% (৳$half)",
                            selected = amountText == half.toString(),
                            onClick = { amountText = half.toString() }
                        )
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    textStyle = type.body,
                    label = { Text("Note (Optional)", style = type.caption) },
                    shape = RoundedCornerShape(layout.rMd),
                    colors = pocketOutlinedFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(thickness = 1.dp, color = ext.outline)
            val parsed = amountText.toDoubleOrNull() ?: 0.0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.surface)
                    .navigationBarsPadding()
                    .padding(horizontal = layout.heroPadding, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(layout.rLg),
                    border = BorderStroke(1.dp, ext.outlineStrong),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.text),
                    modifier = Modifier
                        .weight(0.4f)
                        .sizeIn(minHeight = 52.dp)
                ) {
                    Text("Cancel", style = type.label)
                }
                Button(
                    onClick = { onConfirmRepayment(item, parsed, selectedWalletId, noteText) },
                    enabled = parsed > 0.0,
                    shape = RoundedCornerShape(layout.rLg),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.primary,
                        contentColor = ext.onPrimary,
                        disabledContainerColor = ext.surface2,
                        disabledContentColor = ext.text3
                    ),
                    modifier = Modifier
                        .weight(0.6f)
                        .sizeIn(minHeight = 52.dp)
                        .testTag("settle_confirm_btn")
                ) {
                    Text(
                        text = if (item.isLent) "Receive into ${PocketTaxonomy.walletNameForId(selectedWalletId)}"
                        else "Pay via ${PocketTaxonomy.walletNameForId(selectedWalletId)}",
                        style = type.label.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PeopleEditSheet(
    item: PeopleEntryWithHistory?,
    onDismiss: () -> Unit,
    onSave: (
        oldItem: PeopleEntryWithHistory,
        newName: String,
        newPrincipal: Double,
        newOriginWalletId: String,
        newAdjustOrigin: Boolean,
        newNote: String,
        updatedRepayments: List<PeopleRepaymentEntity>
    ) -> Unit,
    onRequestSoftDelete: (PeopleEntryWithHistory) -> Unit
) {
    if (item == null) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout

    var nameText by remember(item) { mutableStateOf(item.entry.personName) }
    var principalText by remember(item) { mutableStateOf(item.entry.principalAmount.toInt().toString()) }
    var originWalletId by remember(item) { mutableStateOf(item.entry.originWalletId) }
    var adjustOrigin by remember(item) { mutableStateOf(item.entry.adjustOriginWallet) }
    var noteText by remember(item) { mutableStateOf(item.entry.note) }
    val editableReps = remember(item) { mutableStateListOf<PeopleRepaymentEntity>().apply { addAll(item.repayments) } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.surface,
        scrimColor = ext.scrim,
        shape = RoundedCornerShape(topStart = layout.rSheetTop, topEnd = layout.rSheetTop),
        dragHandle = { PocketSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = layout.heroPadding)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Edit ${if (item.isLent) "Lent (পাওনা)" else "Borrowed (দেনা)"}",
                            style = type.titleLg,
                            color = ext.text
                        )
                        Text(
                            text = "Wallets recalculate automatically on save",
                            style = type.caption,
                            color = ext.text3
                        )
                    }
                    IconButton(
                        onClick = { onRequestSoftDelete(item) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("people_edit_trash_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Move to Trash Bin",
                            tint = ext.expense
                        )
                    }
                }

                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    textStyle = type.body,
                    label = { Text("Person Name", style = type.caption) },
                    shape = RoundedCornerShape(layout.rMd),
                    colors = pocketOutlinedFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = principalText,
                    onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) principalText = it },
                    label = { Text("Principal Amount (৳)", style = type.caption) },
                    prefix = { Text("৳ ", style = type.amountMd, color = ext.text3) },
                    textStyle = type.amountMd.copy(color = ext.text),
                    shape = RoundedCornerShape(layout.rMd),
                    colors = pocketOutlinedFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = if (item.isLent) "ORIGIN WALLET (GIVEN FROM)" else "ORIGIN WALLET (RECEIVED IN)",
                    style = type.eyebrow,
                    color = ext.text3
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PocketTaxonomy.walletIds.forEach { wId ->
                        PocketSelectChip(
                            label = PocketTaxonomy.walletNameForId(wId),
                            selected = originWalletId == wId,
                            onClick = { originWalletId = wId }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (item.isLent) "Deduct principal from origin wallet" else "Add principal to origin wallet",
                        style = type.bodySm,
                        color = ext.text2,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = adjustOrigin, onCheckedChange = { adjustOrigin = it })
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    textStyle = type.body,
                    label = { Text("Note", style = type.caption) },
                    shape = RoundedCornerShape(layout.rMd),
                    colors = pocketOutlinedFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (editableReps.isNotEmpty()) {
                    HorizontalDivider(color = ext.outline)
                    Text(
                        text = "REPAYMENT HISTORY (${editableReps.size}) — TAP WALLET TO FIX",
                        style = type.eyebrow,
                        color = ext.primary
                    )
                    editableReps.forEachIndexed { idx, rep ->
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatTakaAnnotated("${if (item.isLent) "Returned" else "Paid"} ${BdtFormatter.formatWhole(rep.amount)}", FontWeight.Bold),
                                        style = type.title,
                                        color = ext.text
                                    )
                                    IconButton(
                                        onClick = { editableReps.removeAt(idx) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove repayment", tint = ext.text3, modifier = Modifier.size(18.dp))
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PocketTaxonomy.walletIds.forEach { wId ->
                                        PocketSelectChip(
                                            label = PocketTaxonomy.walletNameForId(wId),
                                            selected = rep.walletId == wId,
                                            onClick = {
                                                editableReps[idx] = rep.copy(
                                                    walletId = wId,
                                                    walletName = PocketTaxonomy.walletNameForId(wId)
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = ext.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.surface)
                    .navigationBarsPadding()
                    .padding(horizontal = layout.heroPadding, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(layout.rLg),
                    border = BorderStroke(1.dp, ext.outlineStrong),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.text),
                    modifier = Modifier
                        .weight(0.4f)
                        .sizeIn(minHeight = 52.dp)
                ) {
                    Text("Cancel", style = type.label)
                }
                Button(
                    onClick = {
                        val principal = principalText.toDoubleOrNull() ?: item.entry.principalAmount
                        onSave(item, nameText, principal, originWalletId, adjustOrigin, noteText, editableReps.toList())
                    },
                    shape = RoundedCornerShape(layout.rLg),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primary, contentColor = ext.onPrimary),
                    modifier = Modifier
                        .weight(0.6f)
                        .sizeIn(minHeight = 52.dp)
                        .testTag("people_edit_save_btn")
                ) {
                    Text("Save & Reconcile", style = type.label.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
fun SoftDeleteTwoStepModal(
    itemLabel: String,
    impactNote: String,
    onDismiss: () -> Unit,
    onConfirmed: () -> Unit
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    var step by remember { mutableIntStateOf(1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surface,
        icon = {
            PocketIconWell(
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = ext.danger,
                containerColor = ext.expenseContainer,
                size = 44.dp,
                iconSize = 22.dp,
                cornerRadius = layout.rMd
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "STEP $step OF 2 • SOFT DELETE",
                    style = type.eyebrow,
                    color = ext.danger
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (step == 1) "Move to Trash Bin?" else "Confirm Move to Trash",
                    style = type.titleLg,
                    color = ext.text
                )
            }
        },
        text = {
            Text(
                text = if (step == 1) {
                    "Move \"$itemLabel\" to the Trash Bin? $impactNote"
                } else {
                    "Confirm moving \"$itemLabel\" to Trash Bin. You can recover it anytime in Settings → Trash Bin."
                },
                style = type.bodySm,
                color = ext.text2
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", style = type.label, color = ext.text2) }
        },
        confirmButton = {
            if (step == 1) {
                Button(
                    onClick = { step = 2 },
                    shape = RoundedCornerShape(layout.rMd),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = ext.onPrimary),
                    modifier = Modifier.testTag("soft_delete_step1_btn")
                ) {
                    Text("Yes, Delete", style = type.label.copy(fontWeight = FontWeight.Bold))
                }
            } else {
                Button(
                    onClick = onConfirmed,
                    shape = RoundedCornerShape(layout.rMd),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = ext.onPrimary),
                    modifier = Modifier.testTag("soft_delete_step2_confirm_btn")
                ) {
                    Text("Confirm Move to Trash", style = type.label.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    )
}

@Composable
fun HighSecurityThreeStepModal(
    title: String,
    warningSummary: String,
    finalButtonLabel: String = "Delete Forever",
    onDismiss: () -> Unit,
    onConfirmed: () -> Unit
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    var step by remember { mutableIntStateOf(1) }
    var countdownSeconds by remember { mutableIntStateOf(5) }

    LaunchedEffect(step) {
        if (step == 3) {
            countdownSeconds = 5
            while (countdownSeconds > 0) {
                delay(1000L)
                countdownSeconds--
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surface,
        icon = {
            PocketIconWell(
                icon = if (step == 3) Icons.Rounded.Lock else Icons.Rounded.Warning,
                contentDescription = null,
                tint = ext.danger,
                containerColor = ext.expenseContainer,
                size = 46.dp,
                iconSize = 24.dp,
                cornerRadius = layout.rMd
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "STEP $step OF 3 • HIGH SECURITY",
                    style = type.eyebrow,
                    color = ext.danger
                )
                Spacer(Modifier.height(2.dp))
                Text(title, style = type.titleLg, color = ext.text)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = when (step) {
                        1 -> warningSummary
                        2 -> "Second Confirmation: Are you completely sure? Permanent deletion bypasses recovery and cannot be undone."
                        else -> "Final Security Lock: Please wait 5 seconds before confirming permanent erasure from your local SQLite database."
                    },
                    style = type.bodySm,
                    color = ext.text2
                )
                if (step == 3) {
                    Surface(
                        shape = RoundedCornerShape(layout.rMd),
                        color = ext.expenseContainer,
                        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = ext.danger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (countdownSeconds > 0) "Safety Lock Active: Wait ${countdownSeconds}s..."
                                else "Unlocked — Ready to Confirm",
                                style = type.label,
                                color = ext.danger
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", style = type.label, color = ext.text2) }
        },
        confirmButton = {
            when (step) {
                1 -> Button(
                    onClick = { step = 2 },
                    shape = RoundedCornerShape(layout.rMd),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = ext.onPrimary),
                    modifier = Modifier.testTag("high_sec_step1_btn")
                ) { Text("Continue", style = type.label.copy(fontWeight = FontWeight.Bold)) }

                2 -> Button(
                    onClick = { step = 3 },
                    shape = RoundedCornerShape(layout.rMd),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = ext.onPrimary),
                    modifier = Modifier.testTag("high_sec_step2_btn")
                ) { Text("Yes, I'm Sure", style = type.label.copy(fontWeight = FontWeight.Bold)) }

                else -> Button(
                    onClick = onConfirmed,
                    enabled = countdownSeconds == 0,
                    shape = RoundedCornerShape(layout.rMd),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.danger,
                        contentColor = ext.onPrimary,
                        disabledContainerColor = ext.surface2,
                        disabledContentColor = ext.text3
                    ),
                    modifier = Modifier.testTag("high_sec_step3_delete_forever_btn")
                ) {
                    Text(
                        text = if (countdownSeconds > 0) "Wait ${countdownSeconds}s..." else finalButtonLabel,
                        style = type.label.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    )
}

@Composable
fun QuickSettingsModal(
    isVisible: Boolean,
    apiHealthStatus: ApiHealthStatus,
    aiEnabled: Boolean,
    onDismiss: () -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onShareCsv: () -> Unit,
    onOpenFullSettings: () -> Unit,
    onResetAllConfirmed: () -> Unit
) {
    if (!isVisible) return
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    var showResetLock by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Backup & Security", style = type.titleLg, color = ext.text)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ext.text2)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val isGreen = apiHealthStatus == ApiHealthStatus.VERIFIED
                Surface(
                    shape = RoundedCornerShape(layout.rMd),
                    color = if (isGreen && aiEnabled) ext.incomeContainer else ext.surface2,
                    border = BorderStroke(1.dp, ext.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (isGreen && aiEnabled) ext.income else ext.text3,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (aiEnabled) "Groq AI Access: ON" else "Groq AI Access: OFF (Offline)",
                                style = type.label,
                                color = ext.text
                            )
                            Text(
                                text = "API Status: ${if (isGreen) "Working" else "Not Verified"} • Local AES-256",
                                style = type.caption,
                                color = ext.text2
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportJson,
                        shape = RoundedCornerShape(layout.rMd),
                        border = BorderStroke(1.dp, ext.outlineStrong),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.text),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).sizeIn(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("JSON", style = type.label)
                    }
                    OutlinedButton(
                        onClick = onExportCsv,
                        shape = RoundedCornerShape(layout.rMd),
                        border = BorderStroke(1.dp, ext.outlineStrong),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.text),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).sizeIn(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV", style = type.label)
                    }
                }

                OutlinedButton(
                    onClick = onShareCsv,
                    shape = RoundedCornerShape(layout.rMd),
                    border = BorderStroke(1.dp, ext.outlineStrong),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.text),
                    modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share UTF-8 CSV Ledger", style = type.label)
                }

                Button(
                    onClick = onOpenFullSettings,
                    shape = RoundedCornerShape(layout.rLg),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primary, contentColor = ext.onPrimary),
                    modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 52.dp)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Full Settings", style = type.label.copy(fontWeight = FontWeight.Bold))
                }

                OutlinedButton(
                    onClick = { showResetLock = true },
                    shape = RoundedCornerShape(layout.rMd),
                    border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.danger),
                    modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = ext.danger, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Local Ledger (3-Step Lock)", style = type.label, color = ext.danger)
                }
            }
        },
        confirmButton = {}
    )

    if (showResetLock) {
        HighSecurityThreeStepModal(
            title = "Full Local Data Reset",
            warningSummary = "Wipe all 6 wallets, transactions, People Ledger records, commutes, and Savings Vault back to ৳0.00?",
            finalButtonLabel = "Wipe Everything",
            onDismiss = { showResetLock = false },
            onConfirmed = {
                showResetLock = false
                onResetAllConfirmed()
            }
        )
    }
}
