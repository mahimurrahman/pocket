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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Commute
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilePresent
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdtFormatter
import com.example.data.ImportParseOutcome
import com.example.data.ImportPreviewData
import com.example.data.ImportPreviewRow
import com.example.data.ImportRowKind
import com.example.data.local.PocketTaxonomy
import com.example.ui.theme.PocketThemeTokens
import com.example.ui.theme.formatTakaAnnotated

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ImportPreviewModal(
    preview: ImportPreviewData?,
    importError: ImportParseOutcome.Failure?,
    isImporting: Boolean,
    onDismissError: () -> Unit,
    onDismissPreview: () -> Unit,
    onApplyReviewFix: (
        rowId: String,
        newKind: ImportRowKind,
        newCategory: String,
        newWalletId: String,
        toWalletId: String,
        applyToSimilar: Boolean
    ) -> Unit,
    onConfirmImport: () -> Unit,
    onRestoreFullSnapshot: () -> Unit
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings

    if (importError != null) {
        AlertDialog(
            onDismissRequest = onDismissError,
            containerColor = ext.surface,
            shape = RoundedCornerShape(layout.rXl),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Import validation error",
                    tint = ext.danger,
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text(
                    text = if (str.isBangla) "ইমপোর্ট ফাইল সঠিক নয়" else "Import Validation Failed",
                    style = type.titleLg,
                    color = ext.text
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(layout.rMd),
                        color = ext.expenseContainer,
                        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Field: ${importError.field}" + (importError.rowIndex?.let { " • Row $it" } ?: ""),
                                style = type.label.copy(fontWeight = FontWeight.Bold),
                                color = ext.danger
                            )
                            Text(
                                text = importError.message,
                                style = type.bodySm,
                                color = ext.text
                            )
                        }
                    }
                    Text(
                        text = if (str.isBangla) {
                            "কোনো তথ্য SQLite-এ লেখা হয়নি। ফাইলটি ঠিক করে আবার চেষ্টা করুন।"
                        } else {
                            "Zero changes were written to SQLite. Fix the highlighted field/row and try again."
                        },
                        style = type.caption,
                        color = ext.text2
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismissError,
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primary, contentColor = ext.onPrimary),
                    modifier = Modifier.testTag("import_error_dismiss_btn")
                ) {
                    Text(if (str.isBangla) "ঠিক আছে" else "OK")
                }
            }
        )
    }

    if (preview == null) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val summary = preview.summary
    val reviewRows = remember(preview.rows) { preview.rows.filter { !it.isDuplicate && it.isNeedsReview } }
    val sampleReadyRows = remember(preview.rows) { preview.rows.filter { it.isInsertable }.take(6) }
    var warningsExpanded by remember(preview.fileName) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismissPreview,
        sheetState = sheetState,
        containerColor = ext.surface,
        shape = RoundedCornerShape(topStart = layout.rSheetTop, topEnd = layout.rSheetTop),
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(ext.outlineStrong)
                )
            }
        },
        modifier = Modifier.testTag("import_preview_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PocketIconWell(
                    icon = Icons.Rounded.FilePresent,
                    contentDescription = null,
                    tint = ext.primary,
                    containerColor = ext.primaryContainer,
                    size = 42.dp,
                    iconSize = 22.dp,
                    cornerRadius = layout.rMd
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (str.isBangla) "ইমপোর্ট প্রিভিউ" else "Import Preview",
                            style = type.titleLg,
                            color = ext.text
                        )
                        Surface(
                            shape = CircleShape,
                            color = ext.primaryContainer
                        ) {
                            Text(
                                text = preview.formatLabel,
                                style = type.caption.copy(fontWeight = FontWeight.Bold),
                                color = ext.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = preview.fileName.ifBlank { "Selected backup file" },
                        style = type.caption,
                        color = ext.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismissPreview,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("import_preview_close_btn")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close import preview", tint = ext.text2)
                }
            }

            HorizontalDivider(color = ext.outline)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Summary Breakdown Card
                item {
                    Surface(
                        shape = RoundedCornerShape(layout.rLg),
                        color = ext.surface2,
                        border = BorderStroke(1.dp, ext.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (str.isBangla) "সারাংশ (${summary.totalRowsFound} সারি)" else "SUMMARY (${summary.totalRowsFound} ROWS)",
                                    style = type.eyebrow,
                                    color = ext.text3
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (summary.readyCount > 0) ext.incomeContainer else ext.expenseContainer
                                ) {
                                    Text(
                                        text = "${summary.readyCount} Ready • ${summary.duplicateCount} Duplicates",
                                        style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (summary.readyCount > 0) ext.income else ext.expense,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ImportStatPill(
                                    label = "Income (${summary.incomeCount})",
                                    amountBdt = summary.incomeTotalPaisa / 100.0,
                                    tint = ext.income,
                                    bg = ext.incomeContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                ImportStatPill(
                                    label = "Expense (${summary.expenseCount})",
                                    amountBdt = summary.expenseTotalPaisa / 100.0,
                                    tint = ext.expense,
                                    bg = ext.expenseContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ImportStatPill(
                                    label = "Transport (${summary.transportCount})",
                                    amountBdt = summary.transportTotalPaisa / 100.0,
                                    tint = ext.primary,
                                    bg = ext.primaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                ImportStatPill(
                                    label = "Transfer/Vault (${summary.transferCount + summary.vaultCount})",
                                    amountBdt = (summary.transferTotalPaisa + summary.vaultTotalPaisa) / 100.0,
                                    tint = ext.transfer,
                                    bg = ext.transferContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (summary.lentCount + summary.borrowedCount > 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ImportStatPill(
                                        label = "Lent (${summary.lentCount})",
                                        amountBdt = summary.lentTotalPaisa / 100.0,
                                        tint = ext.debt,
                                        bg = ext.debtContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ImportStatPill(
                                        label = "Borrowed (${summary.borrowedCount})",
                                        amountBdt = summary.borrowedTotalPaisa / 100.0,
                                        tint = ext.expense,
                                        bg = ext.expenseContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Full Snapshot Backup Restore Option
                if (preview.isFullSnapshotBackup && !preview.fullSnapshotRawJson.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.primaryContainer,
                            border = BorderStroke(1.dp, ext.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Full POCKET Snapshot Detected",
                                    style = type.label.copy(fontWeight = FontWeight.Bold),
                                    color = ext.onPrimaryContainer
                                )
                                Text(
                                    text = "Merge non-duplicate items safely below, or replace your active ledger cleanly with this snapshot.",
                                    style = type.caption,
                                    color = ext.onPrimaryContainer.copy(alpha = 0.9f)
                                )
                                OutlinedButton(
                                    onClick = onRestoreFullSnapshot,
                                    border = BorderStroke(1.dp, ext.primary),
                                    shape = RoundedCornerShape(layout.rMd),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sizeIn(minHeight = 44.dp)
                                        .testTag("import_full_snapshot_restore_btn")
                                ) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, tint = ext.primary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Restore Full Snapshot (Replace All)",
                                        style = type.label.copy(fontWeight = FontWeight.Bold),
                                        color = ext.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Warnings Accordion
                if (preview.warnings.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.warningContainer,
                            border = BorderStroke(1.dp, ext.warningBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(layout.rMd))
                                .clickable { warningsExpanded = !warningsExpanded }
                                .testTag("import_warnings_toggle")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = ext.onWarning, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "${preview.warnings.size} Normalization Notices",
                                            style = type.label.copy(fontWeight = FontWeight.SemiBold),
                                            color = ext.onWarning
                                        )
                                    }
                                    Icon(
                                        imageVector = if (warningsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = "Toggle notices",
                                        tint = ext.onWarning
                                    )
                                }
                                if (warningsExpanded) {
                                    Spacer(Modifier.height(8.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        preview.warnings.take(12).forEach { warn ->
                                            Text(
                                                text = "• $warn",
                                                style = type.caption,
                                                color = ext.onWarning
                                            )
                                        }
                                        if (preview.warnings.size > 12) {
                                            Text(
                                                text = "...and ${preview.warnings.size - 12} more",
                                                style = type.caption,
                                                color = ext.onWarning
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Needs Review Interactive Section
                if (reviewRows.isNotEmpty()) {
                    item {
                        Text(
                            text = "NEEDS REVIEW (${reviewRows.size}) — 1-TAP FIX",
                            style = type.eyebrow,
                            color = ext.debt,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(reviewRows, key = { it.rowId }) { row ->
                        ImportNeedsReviewCard(
                            row = row,
                            onFix = onApplyReviewFix
                        )
                    }
                }

                // 5. Sample Ready Rows
                if (sampleReadyRows.isNotEmpty()) {
                    item {
                        Text(
                            text = "READY TO IMPORT (${summary.readyCount})",
                            style = type.eyebrow,
                            color = ext.text3,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(sampleReadyRows, key = { it.rowId }) { row ->
                        ImportReadyPreviewRow(row = row)
                    }
                }
            }

            HorizontalDivider(color = ext.outline)

            // Bottom Action Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.surface)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (summary.needsReviewCount > 0) {
                    Text(
                        text = "${summary.needsReviewCount} unresolved row(s) in Needs Review will be skipped unless fixed above.",
                        style = type.caption,
                        color = ext.onWarning
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismissPreview,
                        border = BorderStroke(1.dp, ext.outlineStrong),
                        shape = RoundedCornerShape(layout.rMd),
                        modifier = Modifier
                            .weight(1f)
                            .sizeIn(minHeight = 48.dp)
                            .testTag("import_cancel_btn")
                    ) {
                        Text(str.cancel, style = type.label, color = ext.text2)
                    }
                    Button(
                        onClick = onConfirmImport,
                        enabled = summary.readyCount > 0 && !isImporting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.primary,
                            contentColor = ext.onPrimary,
                            disabledContainerColor = ext.surface2,
                            disabledContentColor = ext.text3
                        ),
                        shape = RoundedCornerShape(layout.rMd),
                        modifier = Modifier
                            .weight(1.4f)
                            .sizeIn(minHeight = 48.dp)
                            .testTag("import_confirm_btn")
                    ) {
                        if (isImporting) {
                            CircularProgressIndicator(
                                color = ext.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Import ${summary.readyCount} Rows",
                                style = type.label.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportStatPill(
    label: String,
    amountBdt: Double,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    Surface(
        shape = RoundedCornerShape(layout.rMd),
        color = bg,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = type.caption,
                color = tint.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatTakaAnnotated(BdtFormatter.formatWhole(amountBdt), FontWeight.Bold),
                style = type.title.copy(fontWeight = FontWeight.Bold),
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportNeedsReviewCard(
    row: ImportPreviewRow,
    onFix: (
        rowId: String,
        newKind: ImportRowKind,
        newCategory: String,
        newWalletId: String,
        toWalletId: String,
        applyToSimilar: Boolean
    ) -> Unit
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout

    var chosenKind by remember(row.rowId) { mutableStateOf(ImportRowKind.EXPENSE) }
    var chosenWallet by remember(row.rowId) { mutableStateOf(row.walletId) }
    var chosenCategory by remember(row.rowId) {
        mutableStateOf(
            if (row.category.equals("Transport", ignoreCase = true)) "Transport"
            else row.category.ifBlank { "Others" }
        )
    }

    val selectableKinds = remember {
        listOf(
            ImportRowKind.EXPENSE,
            ImportRowKind.INCOME,
            ImportRowKind.TRANSPORT,
            ImportRowKind.VAULT_DEPOSIT,
            ImportRowKind.LENT,
            ImportRowKind.BORROWED
        )
    }

    Surface(
        shape = RoundedCornerShape(layout.rMd),
        color = ext.surface,
        border = BorderStroke(1.dp, ext.warningBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.title.ifBlank { "Row ${row.sourceRowNumber}" },
                        style = type.title.copy(fontWeight = FontWeight.SemiBold),
                        color = ext.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${row.dhakaDateIso} • ${row.needsReviewReason}",
                        style = type.caption,
                        color = ext.debt,
                        maxLines = 2
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatTakaAnnotated(BdtFormatter.formatWhole(row.amountBdt), FontWeight.Bold),
                    style = type.title.copy(fontWeight = FontWeight.Bold),
                    color = ext.text
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                selectableKinds.forEach { k ->
                    PocketSelectChip(
                        label = k.label,
                        selected = chosenKind == k,
                        onClick = {
                            chosenKind = k
                            chosenCategory = when (k) {
                                ImportRowKind.TRANSPORT -> "Transport"
                                ImportRowKind.INCOME -> "Salary"
                                ImportRowKind.VAULT_DEPOSIT -> "Vault"
                                else -> "Others"
                            }
                        }
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PocketTaxonomy.walletIds.filter { it != "savings" }.forEach { wId ->
                    PocketSelectChip(
                        label = PocketTaxonomy.walletNameForId(wId),
                        selected = chosenWallet == wId,
                        onClick = { chosenWallet = wId }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onFix(row.rowId, chosenKind, chosenCategory, chosenWallet, "", false)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.primary, contentColor = ext.onPrimary),
                    shape = RoundedCornerShape(layout.rSm),
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = 40.dp)
                        .testTag("import_fix_row_${row.rowId}")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Fix Row", style = type.caption.copy(fontWeight = FontWeight.Bold))
                }
                OutlinedButton(
                    onClick = {
                        onFix(row.rowId, chosenKind, chosenCategory, chosenWallet, "", true)
                    },
                    border = BorderStroke(1.dp, ext.primary),
                    shape = RoundedCornerShape(layout.rSm),
                    modifier = Modifier
                        .weight(1.2f)
                        .sizeIn(minHeight = 40.dp)
                        .testTag("import_apply_similar_${row.rowId}")
                ) {
                    Text(
                        text = "Apply to Similar",
                        style = type.caption.copy(fontWeight = FontWeight.Bold),
                        color = ext.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportReadyPreviewRow(row: ImportPreviewRow) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout

    val accent = when (row.kind) {
        ImportRowKind.INCOME -> ext.income
        ImportRowKind.EXPENSE -> ext.expense
        ImportRowKind.TRANSPORT -> ext.primary
        ImportRowKind.TRANSFER, ImportRowKind.VAULT_DEPOSIT, ImportRowKind.VAULT_WITHDRAW -> ext.transfer
        else -> ext.debt
    }
    val walletPath = if (row.toWalletId.isNotBlank()) {
        "${PocketTaxonomy.walletNameForId(row.walletId)} → ${PocketTaxonomy.walletNameForId(row.toWalletId)}"
    } else {
        PocketTaxonomy.walletNameForId(row.walletId)
    }

    Surface(
        shape = RoundedCornerShape(layout.rMd),
        color = ext.surface,
        border = BorderStroke(1.dp, ext.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when (row.kind) {
                    ImportRowKind.TRANSPORT -> Icons.Rounded.Commute
                    ImportRowKind.TRANSFER, ImportRowKind.VAULT_DEPOSIT, ImportRowKind.VAULT_WITHDRAW -> Icons.Rounded.SwapHoriz
                    else -> pocketIconForKey(PocketTaxonomy.iconKeyForCategory(row.category, row.kind.name.lowercase()))
                },
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.title,
                    style = type.bodySm.copy(fontWeight = FontWeight.SemiBold),
                    color = ext.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${row.dhakaDateIso} • ${row.kind.label} • $walletPath",
                    style = type.caption,
                    color = ext.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatTakaAnnotated(BdtFormatter.formatWhole(row.amountBdt), FontWeight.Bold),
                style = type.title.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}
