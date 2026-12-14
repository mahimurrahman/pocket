package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdtFormatter
import com.example.data.local.PocketTaxonomy
import com.example.data.local.VaultActivityEntity
import com.example.ui.PocketUiState
import com.example.ui.components.FitAmount
import com.example.ui.components.PocketCard
import com.example.ui.components.PocketFooterControls
import com.example.ui.components.PocketHeroCard
import com.example.ui.components.PocketHeroHeaderRow
import com.example.ui.components.PocketHeroStatBlock
import com.example.ui.components.PocketIconWell
import com.example.ui.components.PocketSegmentedControl
import com.example.ui.components.PocketSelectChip
import com.example.ui.components.SoftDeleteTwoStepModal
import com.example.ui.theme.PocketThemeTokens
import com.example.ui.theme.formatTakaAnnotated
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavingsVaultScreen(
    state: PocketUiState,
    onExecuteTransfer: (isDeposit: Boolean, amountAbs: Double, walletId: String) -> Unit,
    onConfirmSoftDeleteVaultActivity: (VaultActivityEntity) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuickSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val type = PocketThemeTokens.type
    val str = PocketThemeTokens.strings
    val prefs = state.preferences
    val masked = prefs.isPrivacyMasked

    var transferMode by remember { mutableStateOf("Deposit") }
    var amountText by remember { mutableStateOf("") }
    var selectedWalletId by remember { mutableStateOf("bank") }
    var pendingSoftDeleteActivity by remember { mutableStateOf<VaultActivityEntity?>(null) }

    val vaultGoal = prefs.vaultGoal.coerceAtLeast(1000.0)
    val vaultPrincipal = state.savingsBalance
    val progress = (vaultPrincipal / vaultGoal).toFloat().coerceIn(0f, 1f)
    val pct = (progress * 100).toInt()
    val counterpartyWallets = remember { PocketTaxonomy.walletIds.filterNot { it == "savings" } }

    pendingSoftDeleteActivity?.let { targetAct ->
        SoftDeleteTwoStepModal(
            itemLabel = "${if (targetAct.amount >= 0.0) "Deposit" else "Withdraw"} ${BdtFormatter.formatWhole(abs(targetAct.amount))}",
            impactNote = "This reverses the wallet and Savings Vault totals and keeps the entry safely recoverable in Trash Bin.",
            onDismiss = { pendingSoftDeleteActivity = null },
            onConfirmed = {
                pendingSoftDeleteActivity = null
                onConfirmSoftDeleteVaultActivity(targetAct)
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ext.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = layout.contentMaxWidth),
            contentPadding = PaddingValues(horizontal = layout.horizontalPadding, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing)
        ) {
            // 1. Vault Principal Hero Card (§6.3 Savings variant)
            item {
                val str = PocketThemeTokens.strings
                PocketHeroCard(isSavings = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        PocketHeroHeaderRow(
                            eyebrow = if (str.isBangla) "সেভিংস ভল্ট • পৃথক সঞ্চয়" else "SAVINGS VAULT • SEPARATE RESERVE",
                            leadingIcon = Icons.Rounded.Lock,
                            badgeContent = {
                                Surface(
                                    shape = CircleShape,
                                    color = ext.heroGlass,
                                    border = BorderStroke(1.dp, ext.heroGlassBorder)
                                ) {
                                    Text(
                                        text = if (str.isBangla) "লক্ষ্যের $pct%" else "$pct% of Goal",
                                        style = type.caption,
                                        color = ext.onHero,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        )

                        FitAmount(
                            amount = vaultPrincipal,
                            masked = masked,
                            isBangla = str.isBangla,
                            color = ext.onHero,
                            testTag = "vault_principal_amount"
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(ext.heroProgressTrack)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progress.coerceAtLeast(if (vaultPrincipal > 0.0) 0.04f else 0f))
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(ext.heroProgressFill)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Goal: ${BdtFormatter.formatWhole(vaultGoal, masked)}",
                                    style = type.caption,
                                    color = ext.onHero2
                                )
                                Text(
                                    text = "Separate from Core Active Balance",
                                    style = type.caption,
                                    color = ext.onHero2
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PocketHeroStatBlock(
                                label = "DEPOSITED (MONTH)",
                                value = "+" + BdtFormatter.formatWhole(state.vaultDepositedMonth, masked),
                                modifier = Modifier.weight(1f)
                            )
                            PocketHeroStatBlock(
                                label = "WITHDRAWN (MONTH)",
                                value = "\u2212" + BdtFormatter.formatWhole(state.vaultWithdrawnMonth, masked),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Cross-Wallet Bridge (§6.7, §6.8 — Clear Disabled CTA + Helper Text)
            item {
                val isDeposit = transferMode == "Deposit"
                PocketCard(cornerRadius = layout.rLg) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PocketIconWell(
                            icon = Icons.Rounded.Savings,
                            contentDescription = null,
                            tint = ext.transfer,
                            containerColor = ext.transferContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            cornerRadius = layout.rMd
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("CROSS-WALLET BRIDGE", style = type.eyebrow, color = ext.transfer)
                            Text("Transfer Savings ↔ Any Wallet", style = type.titleLg, color = ext.text)
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    PocketSegmentedControl(
                        options = listOf("Deposit", "Withdraw"),
                        selected = transferMode,
                        onSelect = { transferMode = it },
                        testTagPrefix = "vault_mode"
                    )

                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) amountText = it },
                        label = { Text(if (isDeposit) "Deposit Amount (৳)" else "Withdraw Amount (৳)", style = type.caption) },
                        prefix = { Text("৳ ", style = type.amount, color = ext.text3) },
                        textStyle = type.amount.copy(color = ext.text),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(layout.rMd),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ext.surface,
                            unfocusedContainerColor = ext.surface,
                            focusedBorderColor = ext.focusRing,
                            unfocusedBorderColor = ext.outlineStrong,
                            focusedLabelColor = ext.primary,
                            unfocusedLabelColor = ext.text3,
                            focusedTextColor = ext.text,
                            unfocusedTextColor = ext.text,
                            cursorColor = ext.primary
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 72.dp)
                            .testTag("vault_amount_input")
                    )

                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(500, 1000, 2500, 5000, 10000).forEach { preset ->
                            Surface(
                                shape = CircleShape,
                                color = ext.surface2,
                                modifier = Modifier
                                    .sizeIn(minHeight = 36.dp)
                                    .clip(CircleShape)
                                    .clickable { amountText = preset.toString() }
                            ) {
                                Text(
                                    text = "৳$preset",
                                    style = type.label,
                                    color = ext.text2,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (isDeposit) "FROM WALLET → SAVINGS" else "SAVINGS → TO WALLET",
                        style = type.eyebrow,
                        color = ext.text3
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        counterpartyWallets.forEach { wId ->
                            val wallet = state.wallets.firstOrNull { it.id == wId }
                            val wLabel = PocketTaxonomy.walletNameForId(wId) +
                                if (wallet != null && !masked) " (${BdtFormatter.formatWhole(wallet.balance)})" else ""
                            PocketSelectChip(
                                label = wLabel,
                                selected = selectedWalletId == wId,
                                onClick = { selectedWalletId = wId },
                                modifier = Modifier.testTag("vault_wallet_$wId")
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    val isEnabled = amt > 0.0
                    Button(
                        onClick = {
                            if (isEnabled) {
                                onExecuteTransfer(isDeposit, amt, selectedWalletId)
                                amountText = ""
                            }
                        },
                        enabled = isEnabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.primary,
                            contentColor = ext.onPrimary,
                            disabledContainerColor = ext.surface2,
                            disabledContentColor = ext.text3
                        ),
                        shape = RoundedCornerShape(layout.rLg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 52.dp)
                            .testTag("vault_execute_btn")
                    ) {
                        Text(
                            text = if (isDeposit) {
                                "${PocketTaxonomy.walletNameForId(selectedWalletId)} → Savings"
                            } else {
                                "Savings → ${PocketTaxonomy.walletNameForId(selectedWalletId)}"
                            },
                            style = type.label.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    if (!isEnabled) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (str.isBangla) "ট্রান্সফার চালু করতে পরিমাণ লিখুন" else "Enter an amount above to enable transfer",
                            style = type.caption,
                            color = ext.text3,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }

            // 3. Vault Growth Trajectory (§6.16)
            item {
                PocketCard(cornerRadius = layout.rLg) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PocketIconWell(
                                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = ext.transfer,
                                containerColor = ext.transferContainer,
                                size = 40.dp,
                                iconSize = 20.dp,
                                cornerRadius = layout.rMd
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("VAULT TRAJECTORY", style = type.eyebrow, color = ext.text3)
                                Text("Real Savings Growth", style = type.titleLg, color = ext.text)
                            }
                        }
                        Text(
                            text = "${state.vaultActivities.size} entries",
                            style = type.caption,
                            color = ext.text3
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    if (state.vaultActivities.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Your Savings Vault starts at ৳0.00",
                                    style = type.title,
                                    color = ext.text
                                )
                                Text(
                                    text = "Transfer funds into Savings above to build your protected reserve curve.",
                                    style = type.bodySm,
                                    color = ext.text2
                                )
                            }
                        }
                    } else {
                        val points = remember(state.vaultActivities) {
                            val chronological = state.vaultActivities.reversed()
                            var running = 0.0
                            val list = mutableListOf(0.0)
                            chronological.forEach { act ->
                                running = (running + act.amount).coerceAtLeast(0.0)
                                list.add(running)
                            }
                            list
                        }
                        val lineColor = ext.transfer
                        val gridColor = ext.outline
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(128.dp)
                        ) {
                            val maxVal = (points.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
                            val padY = 12f
                            val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                            for (i in 0..2) {
                                val y = padY + (size.height - padY * 2) * (i / 2f)
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = dashEffect
                                )
                            }
                            val offsets = points.mapIndexed { idx, v ->
                                val x = idx * stepX
                                val y = size.height - padY - ((v / maxVal).toFloat() * (size.height - padY * 2))
                                Offset(x, y)
                            }
                            val path = Path().apply {
                                moveTo(offsets.first().x, offsets.first().y)
                                for (i in 1 until offsets.size) {
                                    val prev = offsets[i - 1]
                                    val curr = offsets[i]
                                    val midX = (prev.x + curr.x) / 2f
                                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                                }
                            }
                            val fillPath = Path().apply {
                                addPath(path)
                                lineTo(offsets.last().x, size.height)
                                lineTo(offsets.first().x, size.height)
                                close()
                            }
                            drawPath(fillPath, brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.16f), Color.Transparent)))
                            drawPath(path, color = lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }
                }
            }

            // 4. Vault Activity History
            item {
                PocketCard(cornerRadius = layout.rLg) {
                    Text("VAULT ACTIVITY HISTORY", style = type.eyebrow, color = ext.text3)
                    Spacer(Modifier.height(10.dp))
                    if (state.vaultActivities.isEmpty()) {
                        Text(
                            text = "No vault deposits or withdrawals logged yet.",
                            style = type.bodySm,
                            color = ext.text2
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.vaultActivities.forEach { act ->
                                val isDep = act.amount >= 0.0
                                Surface(
                                    shape = RoundedCornerShape(layout.rMd),
                                    color = ext.surface2,
                                    border = BorderStroke(1.dp, ext.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sizeIn(minHeight = 64.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PocketIconWell(
                                            icon = if (isDep) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                            contentDescription = null,
                                            tint = if (isDep) ext.income else ext.expense,
                                            containerColor = if (isDep) ext.incomeContainer else ext.expenseContainer,
                                            size = 38.dp,
                                            iconSize = 18.dp,
                                            cornerRadius = layout.rMd
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = act.title.ifBlank {
                                                    if (isDep) "${act.walletName} → Savings" else "Savings → ${act.walletName}"
                                                },
                                                style = type.title,
                                                color = ext.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = act.subtitle,
                                                style = type.caption,
                                                color = ext.text3,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = formatTakaAnnotated(BdtFormatter.formatSignedWhole(act.amount, masked), FontWeight.Bold),
                                            style = type.title,
                                            color = if (isDep) ext.income else ext.expense
                                        )
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                .clip(CircleShape)
                                                .clickable { pendingSoftDeleteActivity = act }
                                                .testTag("vault_delete_${act.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Move vault entry to Trash Bin",
                                                tint = ext.text3,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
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
}
