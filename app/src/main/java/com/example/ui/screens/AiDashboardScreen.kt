package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiBriefingSummary
import com.example.data.BdtFormatter
import com.example.ui.PocketUiState
import com.example.ui.components.DailyVoiceBriefCard
import com.example.ui.components.PocketCard
import com.example.ui.components.PocketFooterControls
import com.example.ui.components.PocketHeroCard
import com.example.ui.components.PocketHeroCtaButton
import com.example.ui.components.PocketIconWell
import com.example.ui.components.PocketSegmentedControl
import com.example.ui.components.pocketIconForKey
import com.example.ui.components.walletAccentColor
import com.example.ui.components.walletContainerColor
import com.example.ui.theme.PocketThemeTokens
import com.example.ui.theme.formatTakaAnnotated

@Composable
fun AiDashboardScreen(
    state: PocketUiState,
    onSelectHorizon: (String) -> Unit,
    onOpenCopilot: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuickSettings: () -> Unit,
    onApproveAiAction: (AiBriefingSummary) -> Unit,
    onPlayPauseDailyBrief: () -> Unit,
    onReplayDailyBrief: () -> Unit,
    onRefreshDailyBrief: () -> Unit,
    onSeekDailyBrief: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings
    val masked = state.preferences.isPrivacyMasked
    val aiActive = state.preferences.isAiActiveAndReady
    val briefing = state.aiBriefing

    var showPermissionDialog by remember { mutableStateOf(false) }

    if (showPermissionDialog && briefing != null && briefing.actionKind == "vault_deposit") {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            containerColor = ext.surface,
            shape = RoundedCornerShape(layout.rXl),
            icon = {
                PocketIconWell(
                    icon = Icons.Rounded.Savings,
                    contentDescription = null,
                    tint = ext.income,
                    containerColor = ext.incomeContainer,
                    size = 44.dp,
                    iconSize = 22.dp,
                    cornerRadius = layout.rMd
                )
            },
            title = { Text("Confirm Local Vault Transfer", style = type.titleLg, color = ext.text) },
            text = {
                Text(
                    text = formatTakaAnnotated(
                        "Move ${BdtFormatter.formatWhole(briefing.actionAmount)} from ${briefing.actionWalletName} to your local Savings Vault? Nothing executes without your explicit approval.",
                        FontWeight.SemiBold
                    ),
                    style = type.bodySm,
                    color = ext.text2
                )
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) {
                    Text("Cancel", style = type.label, color = ext.text2)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionDialog = false
                        onApproveAiAction(briefing)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.primary,
                        contentColor = ext.onPrimary
                    ),
                    shape = RoundedCornerShape(layout.rMd),
                    modifier = Modifier.testTag("ai_action_confirm_btn")
                ) {
                    Text("Approve Transfer", style = type.label.copy(fontWeight = FontWeight.Bold), color = ext.onPrimary)
                }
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
            contentPadding = PaddingValues(
                start = layout.horizontalPadding,
                end = layout.horizontalPadding,
                top = layout.sp16,
                bottom = layout.dockBottomClearance
            ),
            verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing)
        ) {
            // 1. Unified Hero Header Card (§6.3)
            item {
                PocketHeroCard(isSavings = false) {
                    Column(verticalArrangement = Arrangement.spacedBy(layout.sp12)) {
                        val heroStatusLabel = if (aiActive) {
                            if (str.isBangla) "গ্রক এআই সক্রিয়" else "GROQ AI ACTIVE"
                        } else {
                            if (str.isBangla) "১০০% লোকাল বিশ্লেষণ" else "100% LOCAL INSIGHTS"
                        }
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val stack = maxWidth < 340.dp
                            val statusPill: @Composable () -> Unit = {
                                Surface(
                                    shape = CircleShape,
                                    color = ext.heroGlass,
                                    border = BorderStroke(1.dp, ext.heroGlassBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (aiActive) ext.income else ext.debt)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = heroStatusLabel,
                                            style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                            color = ext.onHero,
                                            maxLines = 2,
                                            overflow = TextOverflow.Clip
                                        )
                                    }
                                }
                            }
                            val settingsPill: @Composable () -> Unit = {
                                Surface(
                                    shape = CircleShape,
                                    color = ext.heroGlass,
                                    border = BorderStroke(1.dp, ext.heroGlassBorder),
                                    modifier = Modifier
                                        .sizeIn(minHeight = 36.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onOpenSettings)
                                        .testTag("ai_dash_settings_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = str.configure,
                                            tint = ext.onHero,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = str.configure,
                                            style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                            color = ext.onHero,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                            if (stack) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    statusPill()
                                    settingsPill()
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.weight(1f)) { statusPill() }
                                    Spacer(Modifier.width(8.dp))
                                    settingsPill()
                                }
                            }
                        }

                        Text(
                            text = if (aiActive) str.aiActiveHeroTitle else str.aiLocalHeroTitle,
                            style = type.headline,
                            color = ext.onHero
                        )
                        Text(
                            text = if (aiActive) str.aiActiveHeroDesc else str.aiLocalHeroDesc,
                            style = type.bodySm,
                            color = ext.onHero2
                        )

                        PocketHeroCtaButton(
                            text = if (aiActive) str.openAiCopilot else str.enableGroqInSettings,
                            onClick = if (aiActive) onOpenCopilot else onOpenSettings,
                            icon = if (aiActive) Icons.Rounded.AutoAwesome else Icons.Rounded.Settings,
                            modifier = Modifier.testTag("ai_dash_primary_cta")
                        )
                    }
                }
            }

            // 2. Daily Financial Voice Brief (Expanded Groq Orpheus English Card)
            item {
                DailyVoiceBriefCard(
                    briefState = state.dailyVoiceBrief,
                    selectedVoice = state.preferences.selectedOrpheusVoice,
                    isAiActive = aiActive,
                    expandedDefault = true,
                    onPlayPause = onPlayPauseDailyBrief,
                    onReplay = onReplayDailyBrief,
                    onRefresh = onRefreshDailyBrief,
                    onSeek = onSeekDailyBrief,
                    onOpenSettings = onOpenSettings,
                    testTagPrefix = "ai_dash_voice_brief"
                )
            }

            // 3. Horizon Switcher & Local SQLite Cash-Flow Card
            item {
                val canonicalHorizons = remember { listOf("daily", "weekly", "monthly") }
                val displayHorizons = remember(str.isBangla) {
                    if (str.isBangla) listOf("দৈনিক", "সাপ্তাহিক", "মাসিক")
                    else listOf("Daily", "Weekly", "Monthly")
                }
                val selectedIdx = when (state.aiHorizon.lowercase()) {
                    "weekly" -> 1
                    "monthly" -> 2
                    else -> 0
                }
                PocketSegmentedControl(
                    options = displayHorizons,
                    selected = displayHorizons[selectedIdx],
                    onSelect = { picked ->
                        val idx = displayHorizons.indexOf(picked).coerceAtLeast(0)
                        onSelectHorizon(canonicalHorizons[idx])
                    },
                    testTagPrefix = "ai_horizon"
                )
            }

            if (briefing != null) {
                item {
                    PocketCard(cornerRadius = layout.rLg) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(briefing.eyebrow, style = type.eyebrow, color = ext.primary)
                                Text(briefing.heading, style = type.titleLg, color = ext.text)
                            }
                            Surface(
                                shape = CircleShape,
                                color = ext.surface2,
                                border = BorderStroke(1.dp, ext.outline)
                            ) {
                                Text(
                                    text = briefing.pillText,
                                    style = type.caption,
                                    color = ext.text2,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(layout.sp12))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizonKpiTile(
                                label = if (str.isBangla) "আয়" else "INFLOW",
                                value = "+${BdtFormatter.formatWhole(briefing.inflow, masked)}",
                                valueColor = ext.income,
                                modifier = Modifier.weight(1f)
                            )
                            HorizonKpiTile(
                                label = if (str.isBangla) "ব্যয়" else "OUTFLOW",
                                value = "\u2212${BdtFormatter.formatWhole(briefing.outflow, masked)}",
                                valueColor = ext.expense,
                                modifier = Modifier.weight(1f)
                            )
                            HorizonKpiTile(
                                label = if (str.isBangla) "নিট" else "NET",
                                value = BdtFormatter.formatSignedWhole(briefing.net, masked),
                                valueColor = if (briefing.net >= 0) ext.income else ext.expense,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val narrative = if (str.isBangla) briefing.transcriptBn else briefing.transcriptEn
                        if (narrative.isNotBlank()) {
                            Spacer(Modifier.height(layout.sp12))
                            Surface(
                                shape = RoundedCornerShape(layout.rMd),
                                color = ext.surface2,
                                border = BorderStroke(1.dp, ext.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = formatTakaAnnotated(narrative, FontWeight.SemiBold),
                                    style = type.bodySm,
                                    color = ext.text,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(layout.sp12))
                        if (briefing.bars.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(layout.rMd),
                                color = ext.surface2,
                                border = BorderStroke(1.dp, ext.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (str.isBangla) {
                                        "এই সময়ে এখনো কোনো লেনদেন যোগ হয়নি। হোম বা ভয়েস এআই থেকে প্রথম হিসাব যোগ করুন।"
                                    } else {
                                        "No transactions recorded in this window yet. Log your first entry on the Dashboard or via Groq AI Copilot."
                                    },
                                    style = type.bodySm,
                                    color = ext.text3,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                briefing.bars.forEach { (cat, amt, frac) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = str.displayCategory(cat),
                                                style = type.bodySm.copy(fontWeight = FontWeight.Medium),
                                                color = ext.text
                                            )
                                            Text(
                                                text = formatTakaAnnotated(BdtFormatter.formatWhole(amt, masked), FontWeight.Bold),
                                                style = type.label.copy(fontWeight = FontWeight.Bold),
                                                color = ext.text
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(CircleShape)
                                                .background(ext.surface2)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(frac.coerceIn(0.06f, 1f))
                                                    .height(8.dp)
                                                    .clip(CircleShape)
                                                    .background(ext.primary)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Permission-Gated Vault Recommendation Card
                item {
                    PocketCard(cornerRadius = layout.rLg) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PocketIconWell(
                                icon = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = ext.income,
                                containerColor = ext.incomeContainer
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PERMISSION-GATED ACTION",
                                    style = type.eyebrow,
                                    color = ext.income
                                )
                                Text(briefing.actionTitle, style = type.titleLg, color = ext.text)
                            }
                            Surface(
                                shape = CircleShape,
                                color = ext.incomeContainer
                            ) {
                                Text(
                                    text = briefing.actionImpact,
                                    style = type.caption.copy(fontWeight = FontWeight.Bold),
                                    color = ext.income,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = formatTakaAnnotated(briefing.actionDesc, FontWeight.SemiBold),
                            style = type.bodySm,
                            color = ext.text2
                        )
                        if (briefing.actionKind == "vault_deposit" && briefing.actionAmount > 0.0) {
                            Spacer(Modifier.height(layout.sp12))
                            Button(
                                onClick = { showPermissionDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ext.primary,
                                    contentColor = ext.onPrimary
                                ),
                                shape = RoundedCornerShape(layout.rLg),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 52.dp)
                                    .testTag("ai_dash_review_vault_action")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = ext.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = formatTakaAnnotated(
                                        "Review & Approve (${BdtFormatter.formatWhole(briefing.actionAmount, masked)})",
                                        FontWeight.Bold
                                    ),
                                    style = type.label.copy(fontWeight = FontWeight.Bold),
                                    color = ext.onPrimary
                                )
                            }
                        }
                        if (state.lastApprovedAiActionId != null) {
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = ext.income,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Last approved vault transfer saved locally",
                                    style = type.caption,
                                    color = ext.income
                                )
                            }
                        }
                    }
                }
            }

            // 5. Wallet Liquidity & People Ledger Snapshot
            item {
                PocketCard(cornerRadius = layout.rLg) {
                    Text("LIQUID WALLETS & PEOPLE LEDGER", style = type.eyebrow, color = ext.text3)
                    Spacer(Modifier.height(layout.sp12))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.wallets.forEach { w ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PocketIconWell(
                                        icon = pocketIconForKey(w.iconKey),
                                        contentDescription = w.name,
                                        tint = walletAccentColor(w.accentType),
                                        containerColor = walletContainerColor(w.accentType),
                                        size = 36.dp,
                                        iconSize = 18.dp,
                                        cornerRadius = layout.rMd
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = str.displayWallet(w.name),
                                        style = type.body.copy(fontWeight = FontWeight.Medium),
                                        color = ext.text
                                    )
                                }
                                Text(
                                    text = formatTakaAnnotated(BdtFormatter.formatExact(w.balance, masked), FontWeight.Bold),
                                    style = type.label.copy(fontWeight = FontWeight.Bold),
                                    color = ext.text
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(layout.sp12))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizonKpiTile(
                            label = if (str.isBangla) "পাওনা (Lent)" else "LENT (পাওনা)",
                            value = BdtFormatter.formatWhole(state.totalLentRemaining, masked),
                            valueColor = ext.income,
                            modifier = Modifier.weight(1f)
                        )
                        HorizonKpiTile(
                            label = if (str.isBangla) "দেনা (Borrowed)" else "BORROWED (দেনা)",
                            value = BdtFormatter.formatWhole(state.totalBorrowedRemaining, masked),
                            valueColor = ext.expense,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 6. Direct Copilot Shortcut Row
            if (aiActive) {
                item {
                    OutlinedButton(
                        onClick = onOpenCopilot,
                        shape = RoundedCornerShape(layout.rLg),
                        border = BorderStroke(1.dp, ext.outlineStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 52.dp)
                            .testTag("ai_dash_open_chat_footer")
                    ) {
                        Text(
                            text = if (str.isBangla) "POCKET এআই কোপাইলটকে প্রশ্ন করুন" else "Ask POCKET AI Copilot a Question",
                            style = type.label.copy(fontWeight = FontWeight.SemiBold),
                            color = ext.primary
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = ext.primary,
                            modifier = Modifier.size(18.dp)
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
}

@Composable
private fun HorizonKpiTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    Surface(
        shape = RoundedCornerShape(layout.rMd),
        color = ext.surface2,
        border = BorderStroke(1.dp, ext.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = type.caption,
                color = ext.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = formatTakaAnnotated(value, FontWeight.Bold),
                style = type.label.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
