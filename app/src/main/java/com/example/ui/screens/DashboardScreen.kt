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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdtFormatter
import com.example.data.ImportPipeline
import com.example.data.PocketLedgerCalculator
import com.example.data.local.PeopleEntryWithHistory
import com.example.data.local.PocketTaxonomy
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.ui.PocketUiState
import com.example.ui.QuickEntryMode
import com.example.ui.components.DailyVoiceBriefCard
import com.example.ui.components.FitAmount
import com.example.ui.components.PocketCard
import com.example.ui.components.PocketFooterControls
import com.example.ui.components.PocketHeroCard
import com.example.ui.components.PocketHeroHeaderRow
import com.example.ui.components.PocketIconWell
import com.example.ui.components.PocketSegmentedControl
import com.example.ui.components.SoftDeleteTwoStepModal
import com.example.ui.components.pocketIconForKey
import com.example.ui.components.walletAccentColor
import com.example.ui.components.walletContainerColor
import com.example.ui.theme.PocketThemeTokens
import com.example.ui.theme.formatTakaAnnotated
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun DashboardScreen(
    state: PocketUiState,
    onSelectPeriod: (String) -> Unit,
    onOpenQuickEntry: (QuickEntryMode) -> Unit,
    onOpenEarningTarget: () -> Unit,
    onOpenAiCopilot: () -> Unit,
    onOpenLedger: (String?) -> Unit,
    onSelectPulseDay: (Int) -> Unit,
    onToggleIncomeOverlay: () -> Unit,
    onSettlePeopleEntry: (PeopleEntryWithHistory) -> Unit,
    onEditPeopleEntry: (PeopleEntryWithHistory) -> Unit,
    onChangeCalendarMonth: (Int) -> Unit,
    onSelectCalendarDay: (Int) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onConfirmSoftDeleteTransaction: (TransactionEntity) -> Unit,
    onPlayPauseDailyBrief: () -> Unit,
    onReplayDailyBrief: () -> Unit,
    onRefreshDailyBrief: () -> Unit,
    onSeekDailyBrief: (Int) -> Unit,
    onAddForDate: (Long) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenQuickSettings: () -> Unit
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings
    val type = PocketThemeTokens.type
    val hPad = layout.horizontalPadding
    val masked = state.preferences.isPrivacyMasked
    val isAiActive = state.preferences.isAiActiveAndReady

    var pendingSoftDeleteTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var showDayInspector by remember { mutableStateOf(false) }

    val periodCashflow = remember(state.transactions, state.dashboardPeriod) {
        PocketLedgerCalculator.computeCashflow(state.transactions, state.dashboardPeriod)
    }
    val periodEarned = periodCashflow.earned
    val periodSpent = periodCashflow.spent
    val periodNet = periodCashflow.net

    val monthlyEarnTarget = state.preferences.monthlyEarningTarget
    val periodEarnTarget = remember(monthlyEarnTarget, state.dashboardPeriod) {
        if (monthlyEarnTarget <= 0.0) 0.0
        else when (state.dashboardPeriod) {
            "Day" -> monthlyEarnTarget / 30.0
            "Week" -> monthlyEarnTarget / 4.33
            "Year" -> monthlyEarnTarget * 12.0
            else -> monthlyEarnTarget
        }
    }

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
            // 1. 5-Option Period Selector (Day | Week | Month | Year | All)
            item {
                val canonicalPeriods = remember { listOf("Day", "Week", "Month", "Year", "All") }
                val displayPeriods = remember(str.isBangla) { canonicalPeriods.map { str.displayPeriod(it) } }
                PocketSegmentedControl(
                    options = displayPeriods,
                    selected = str.displayPeriod(state.dashboardPeriod),
                    onSelect = { picked ->
                        val idx = displayPeriods.indexOf(picked).coerceAtLeast(0)
                        onSelectPeriod(canonicalPeriods[idx])
                    },
                    testTagPrefix = "dashboard_period",
                    modifier = Modifier.padding(horizontal = hPad)
                )
            }

            // 2. Unified Hero Active Balance Card (§6.3)
            item {
                HeroActiveBalanceCard(
                    activeBalance = state.totalActiveBalance,
                    period = state.dashboardPeriod,
                    periodNet = periodNet,
                    periodEarned = periodEarned,
                    periodEarnTarget = periodEarnTarget,
                    masked = masked,
                    onOpenEarningTarget = onOpenEarningTarget,
                    modifier = Modifier.padding(horizontal = hPad)
                )
            }

            // 3. Groq English Voice AI Trigger Bar
            if (isAiActive) {
                item {
                    PocketCard(
                        cornerRadius = layout.rLg,
                        borderColor = ext.primary.copy(alpha = 0.30f),
                        onClick = onOpenAiCopilot,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = hPad)
                            .testTag("dashboard_voice_ai_bar")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PocketIconWell(
                                icon = Icons.Rounded.Mic,
                                contentDescription = "Open POCKET Voice Copilot",
                                tint = ext.onPrimary,
                                containerColor = ext.primary,
                                size = 40.dp,
                                iconSize = 20.dp,
                                cornerRadius = layout.rMd
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "GROQ VOICE AI",
                                        style = type.eyebrow,
                                        color = ext.primary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "• English Chat & Edit",
                                        style = type.caption,
                                        color = ext.text3,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "Tap to speak or type English entries, edits & questions",
                                    style = type.bodySm,
                                    color = ext.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = ext.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 4. 4-Button Quick Action Row (§6.4)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        label = str.quickExpense,
                        icon = Icons.AutoMirrored.Rounded.CallMade,
                        tint = ext.expense,
                        wellBg = ext.expenseContainer,
                        onClick = { onOpenQuickEntry(QuickEntryMode.EXPENSE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_action_expense")
                    )
                    QuickActionTile(
                        label = str.quickIncome,
                        icon = Icons.AutoMirrored.Rounded.CallReceived,
                        tint = ext.income,
                        wellBg = ext.incomeContainer,
                        onClick = { onOpenQuickEntry(QuickEntryMode.INCOME) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_action_income")
                    )
                    QuickActionTile(
                        label = str.quickTransfer,
                        icon = Icons.Rounded.SwapHoriz,
                        tint = ext.transfer,
                        wellBg = ext.transferContainer,
                        onClick = { onOpenQuickEntry(QuickEntryMode.TRANSFER) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_action_transfer")
                    )
                    QuickActionTile(
                        label = if (str.isBangla) "পাওনা/দেনা" else "Lent/Dena",
                        icon = Icons.Rounded.People,
                        tint = ext.debt,
                        wellBg = ext.debtContainer,
                        onClick = { onOpenQuickEntry(QuickEntryMode.LENT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_action_people")
                    )
                }
            }

            // 4b & 5. Daily Voice Brief + Flow Summary
            if (layout.useTwoColumnGrid) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(layout.sectionSpacing),
                        verticalAlignment = Alignment.Top
                    ) {
                        DailyVoiceBriefCard(
                            briefState = state.dailyVoiceBrief,
                            selectedVoice = state.preferences.selectedOrpheusVoice,
                            isAiActive = state.preferences.isAiActiveAndReady,
                            expandedDefault = false,
                            onPlayPause = onPlayPauseDailyBrief,
                            onReplay = onReplayDailyBrief,
                            onRefresh = onRefreshDailyBrief,
                            onSeek = onSeekDailyBrief,
                            onOpenSettings = onOpenSettings,
                            testTagPrefix = "dashboard_voice_brief",
                            modifier = Modifier.weight(1f)
                        )
                        FlowSummaryCard(
                            period = state.dashboardPeriod,
                            earned = periodEarned,
                            spent = periodSpent,
                            net = periodNet,
                            periodEarnTarget = periodEarnTarget,
                            masked = masked,
                            onEditEarnTarget = onOpenEarningTarget,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                item {
                    DailyVoiceBriefCard(
                        briefState = state.dailyVoiceBrief,
                        selectedVoice = state.preferences.selectedOrpheusVoice,
                        isAiActive = state.preferences.isAiActiveAndReady,
                        expandedDefault = false,
                        onPlayPause = onPlayPauseDailyBrief,
                        onReplay = onReplayDailyBrief,
                        onRefresh = onRefreshDailyBrief,
                        onSeek = onSeekDailyBrief,
                        onOpenSettings = onOpenSettings,
                        testTagPrefix = "dashboard_voice_brief",
                        modifier = Modifier.padding(horizontal = hPad)
                    )
                }

                item {
                    FlowSummaryCard(
                        period = state.dashboardPeriod,
                        earned = periodEarned,
                        spent = periodSpent,
                        net = periodNet,
                        periodEarnTarget = periodEarnTarget,
                        masked = masked,
                        onEditEarnTarget = onOpenEarningTarget,
                        modifier = Modifier.padding(horizontal = hPad)
                    )
                }
            }

            // 6. Active Wallets Pool + Carousel (§6.12)
            item {
                val homeWallets = remember(state.wallets) {
                    state.wallets.filter { it.id != "savings" }
                }
                WalletsPoolSection(
                    wallets = homeWallets,
                    masked = masked,
                    onOpenLedger = onOpenLedger
                )
            }

            // 8 & 9. Rolling 7-Day Pulse + People Ledger
            if (layout.useTwoColumnGrid) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(layout.sectionSpacing),
                        verticalAlignment = Alignment.Top
                    ) {
                        RollingSevenDayPulseCard(
                            transactions = state.transactions,
                            selectedDayIndex = state.selectedPulseDay,
                            showIncomeOverlay = state.showIncomePulseOverlay,
                            masked = masked,
                            onSelectDay = onSelectPulseDay,
                            onToggleOverlay = onToggleIncomeOverlay,
                            onQuickAddIncome = { onOpenQuickEntry(QuickEntryMode.INCOME) },
                            modifier = Modifier.weight(1f)
                        )
                        PeopleLedgerCard(
                            lentRemaining = state.totalLentRemaining,
                            borrowedRemaining = state.totalBorrowedRemaining,
                            entries = state.peopleEntries,
                            masked = masked,
                            onAddLent = { onOpenQuickEntry(QuickEntryMode.LENT) },
                            onAddBorrowed = { onOpenQuickEntry(QuickEntryMode.BORROWED) },
                            onSettle = onSettlePeopleEntry,
                            onEdit = onEditPeopleEntry,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                item {
                    RollingSevenDayPulseCard(
                        transactions = state.transactions,
                        selectedDayIndex = state.selectedPulseDay,
                        showIncomeOverlay = state.showIncomePulseOverlay,
                        masked = masked,
                        onSelectDay = onSelectPulseDay,
                        onToggleOverlay = onToggleIncomeOverlay,
                        onQuickAddIncome = { onOpenQuickEntry(QuickEntryMode.INCOME) },
                        modifier = Modifier.padding(horizontal = hPad)
                    )
                }

                item {
                    PeopleLedgerCard(
                        lentRemaining = state.totalLentRemaining,
                        borrowedRemaining = state.totalBorrowedRemaining,
                        entries = state.peopleEntries,
                        masked = masked,
                        onAddLent = { onOpenQuickEntry(QuickEntryMode.LENT) },
                        onAddBorrowed = { onOpenQuickEntry(QuickEntryMode.BORROWED) },
                        onSettle = onSettlePeopleEntry,
                        onEdit = onEditPeopleEntry,
                        modifier = Modifier.padding(horizontal = hPad)
                    )
                }
            }

            // 10. Financial Calendar
            item {
                FinancialCalendarCard(
                    year = state.calendarYear,
                    monthIndex = state.calendarMonthIndex,
                    selectedDay = state.selectedCalendarDay,
                    transactions = state.transactions,
                    masked = masked,
                    onChangeMonth = onChangeCalendarMonth,
                    onSelectDay = onSelectCalendarDay,
                    onOpenDayInspector = { showDayInspector = true },
                    onEditTransaction = onEditTransaction,
                    modifier = Modifier.padding(horizontal = hPad)
                )
            }

            // 11. Recent Activity
            item {
                RecentTransactionsCard(
                    transactions = state.transactions.take(5),
                    masked = masked,
                    onViewAll = { onOpenLedger(null) },
                    onAddFirst = { onOpenQuickEntry(QuickEntryMode.EXPENSE) },
                    onEditTransaction = onEditTransaction,
                    onRequestDelete = { pendingSoftDeleteTx = it },
                    modifier = Modifier.padding(horizontal = hPad)
                )
            }

            // 12. Footer
            item {
                PocketFooterControls(
                    onOpenSettings = onOpenSettings,
                    onOpenQuickSettings = onOpenQuickSettings
                )
            }
        }
    }

    if (showDayInspector) {
        DayInspectorBottomSheet(
            year = state.calendarYear,
            monthIndex = state.calendarMonthIndex,
            selectedDay = state.selectedCalendarDay,
            transactions = state.transactions,
            masked = masked,
            onDismiss = { showDayInspector = false },
            onEditTransaction = { tx ->
                showDayInspector = false
                onEditTransaction(tx)
            },
            onRequestDelete = { tx ->
                pendingSoftDeleteTx = tx
            },
            onAddForDate = { ts ->
                showDayInspector = false
                onAddForDate(ts)
            }
        )
    }

    pendingSoftDeleteTx?.let { tx ->
        SoftDeleteTwoStepModal(
            itemLabel = tx.displayPrimaryTitle(),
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

@Composable
private fun HeroActiveBalanceCard(
    activeBalance: Double,
    period: String,
    periodNet: Double,
    periodEarned: Double,
    periodEarnTarget: Double,
    masked: Boolean,
    onOpenEarningTarget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings
    val type = PocketThemeTokens.type
    val isSurplus = periodNet >= 0.0
    val earnRemaining = (periodEarnTarget - periodEarned).coerceAtLeast(0.0)
    val earnMet = periodEarnTarget > 0.0 && periodEarned >= periodEarnTarget
    val periodLabel = if (str.isBangla) str.displayPeriod(period) else str.displayPeriod(period).uppercase()

    PocketHeroCard(
        isSavings = false,
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            PocketHeroHeaderRow(
                eyebrow = "${str.activeLiquidBalance} • $periodLabel",
                badgeContent = {
                    Surface(
                        shape = CircleShape,
                        color = ext.heroGlass,
                        border = BorderStroke(1.dp, ext.heroGlassBorder)
                    ) {
                        Text(
                            text = if (str.isBangla) "৪টি মূল ওয়ালেট" else "4 Core Wallets",
                            style = type.caption,
                            color = ext.onHero,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            )

            Spacer(Modifier.height(14.dp))

            FitAmount(
                amount = activeBalance,
                masked = masked,
                isBangla = str.isBangla,
                color = ext.onHero,
                testTag = "dashboard_hero_balance"
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(layout.rMd),
                    color = ext.heroGlass,
                    border = BorderStroke(1.dp, ext.heroGlassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_hero_net_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isSurplus) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                            contentDescription = if (isSurplus) "Net Surplus" else "Net Deficit",
                            tint = ext.onHero,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "NET ($periodLabel)",
                                style = type.caption,
                                color = ext.onHero2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatTakaAnnotated(BdtFormatter.formatSignedWhole(periodNet, masked), FontWeight.Bold),
                                style = type.title,
                                color = ext.onHero,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(layout.rMd),
                    color = ext.heroGlass,
                    border = BorderStroke(1.dp, ext.heroGlassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(layout.rMd))
                        .clickable(onClick = onOpenEarningTarget)
                        .testTag("dashboard_hero_earn_target_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (earnMet) Icons.Rounded.CheckCircle else Icons.Rounded.Flag,
                            contentDescription = "Edit Monthly Earning Target",
                            tint = ext.onHero,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = if (str.isBangla) "আয়ের লক্ষ্য" else "EARN TARGET",
                                style = type.caption,
                                color = ext.onHero2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatTakaAnnotated(
                                    when {
                                        periodEarnTarget <= 0.0 -> "Set Target +"
                                        earnMet -> "Target Met ✓"
                                        else -> "${BdtFormatter.formatWhole(earnRemaining, masked)} left"
                                    },
                                    FontWeight.Bold
                                ),
                                style = type.title,
                                color = ext.onHero,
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
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    wellBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val type = PocketThemeTokens.type

    PocketCard(
        cornerRadius = layout.rLg,
        onClick = onClick,
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 6.dp),
        modifier = modifier.sizeIn(minHeight = 84.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PocketIconWell(
                icon = icon,
                contentDescription = label,
                tint = tint,
                containerColor = wellBg,
                size = 40.dp,
                iconSize = 20.dp,
                cornerRadius = layout.rMd
            )
            Text(
                text = label,
                style = type.label,
                color = ext.text,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FlowSummaryCard(
    period: String,
    earned: Double,
    spent: Double,
    net: Double,
    periodEarnTarget: Double,
    masked: Boolean,
    onEditEarnTarget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings
    val type = PocketThemeTokens.type
    val total = earned + spent
    val inFraction = if (total > 0.0) (earned / total).toFloat().coerceIn(0.05f, 0.95f) else 0f
    val earnPacePct = if (periodEarnTarget > 0.0) ((earned / periodEarnTarget) * 100).toInt().coerceIn(0, 999) else 0

    PocketCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (str.isBangla) "${str.displayPeriod(period)} প্রবাহ সারাংশ" else "${period.uppercase()} FLOW SUMMARY",
                style = type.eyebrow,
                color = ext.text3,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = when {
                    total <= 0.0 -> ext.surface2
                    net >= 0.0 -> ext.incomeContainer
                    else -> ext.expenseContainer
                }
            ) {
                val badge = when {
                    total <= 0.0 -> if (str.isBangla) "কোনো লেনদেন নেই" else "No activity"
                    earned > 0.0 -> "${((net / earned) * 100).toInt().coerceIn(-999, 100)}% ${str.netFlowLabel}"
                    else -> if (str.isBangla) "শুধু ব্যয়" else "Outflow only"
                }
                Text(
                    text = badge,
                    style = type.caption,
                    color = when {
                        total <= 0.0 -> ext.text3
                        net >= 0.0 -> ext.income
                        else -> ext.expense
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Sign + Icon + Color on every money flow metric (§6.3b)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.CallReceived, contentDescription = null, tint = ext.income, modifier = Modifier.size(14.dp))
                    Text(str.earnedLabel, style = type.caption, color = ext.text3, maxLines = 1)
                }
                Text(
                    text = formatTakaAnnotated("+" + BdtFormatter.formatWhole(earned, masked), FontWeight.Bold),
                    style = type.title,
                    color = ext.income,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.CallMade, contentDescription = null, tint = ext.expense, modifier = Modifier.size(14.dp))
                    Text(str.spentLabel, style = type.caption, color = ext.text3, maxLines = 1)
                }
                Text(
                    text = formatTakaAnnotated("\u2212" + BdtFormatter.formatWhole(spent, masked), FontWeight.Bold),
                    style = type.title,
                    color = ext.expense,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val netColor = if (net >= 0.0) ext.primary else ext.expense
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = if (net >= 0.0) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                        contentDescription = null,
                        tint = netColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(str.netFlowLabel, style = type.caption, color = ext.text3, maxLines = 1)
                }
                Text(
                    text = formatTakaAnnotated(BdtFormatter.formatSignedWhole(net, masked), FontWeight.Bold),
                    style = type.title,
                    color = netColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(if (total > 0.0) ext.expense.copy(alpha = 0.25f) else ext.surface2)
        ) {
            if (inFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(inFraction)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(ext.income)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(layout.rMd),
            color = ext.surface2,
            border = BorderStroke(1.dp, ext.outline),
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 48.dp)
                .clip(RoundedCornerShape(layout.rMd))
                .clickable(onClick = onEditEarnTarget)
                .testTag("dashboard_earn_pace_bar")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (periodEarnTarget > 0.0) "EARN PACE (${if (str.isBangla) str.displayPeriod(period) else period.uppercase()})"
                        else if (str.isBangla) "মাসিক আয়ের লক্ষ্য" else "MONTHLY EARNING TARGET",
                        style = type.eyebrow,
                        color = ext.text3
                    )
                    Text(
                        text = if (periodEarnTarget > 0.0) "$earnPacePct% of ${BdtFormatter.formatWhole(periodEarnTarget, masked)}" else "Tap to set target",
                        style = type.caption,
                        color = if (periodEarnTarget > 0.0) ext.income else ext.primary
                    )
                }
                if (periodEarnTarget > 0.0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(ext.outline)
                    ) {
                        val frac = (earned / periodEarnTarget).toFloat().coerceIn(0f, 1f)
                        if (frac > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac.coerceAtLeast(0.04f))
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(ext.income)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletsPoolSection(
    wallets: List<WalletEntity>,
    masked: Boolean,
    onOpenLedger: (String?) -> Unit
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings
    val type = PocketThemeTokens.type
    val hPad = layout.horizontalPadding
    val positiveWallets = wallets.filter { it.balance > 0.0 }
    val shareDenominator = positiveWallets.sumOf { it.balance }.coerceAtLeast(1.0)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (str.isBangla) "${str.walletsHeading} • ${wallets.size}টি অ্যাকাউন্ট" else "ACTIVE WALLETS • ${wallets.size} ACCOUNTS",
                    style = type.eyebrow,
                    color = ext.text3
                )
                Text(
                    text = if (str.isBangla) "ওয়ালেট ব্যালেন্স বণ্টন" else "Liquid Wallet Distribution",
                    style = type.titleLg,
                    color = ext.text
                )
            }
            TextButton(onClick = { onOpenLedger(null) }) {
                Text(str.navLedger, style = type.label, color = ext.primary)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = ext.primary, modifier = Modifier.size(16.dp))
            }
        }

        PocketCard(
            cornerRadius = layout.rLg,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad)
                .testTag("dashboard_wallet_share_strip")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(ext.surface2),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (positiveWallets.isNotEmpty()) {
                    positiveWallets.forEach { w ->
                        val weightVal = (w.balance / shareDenominator).toFloat().coerceAtLeast(0.03f)
                        Box(
                            modifier = Modifier
                                .weight(weightVal)
                                .fillMaxSize()
                                .background(walletAccentColor(w.accentType))
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (positiveWallets.isEmpty()) {
                Text(
                    text = "Your active wallets start at ৳0 — log income or transfers to see live share %.",
                    style = type.caption,
                    color = ext.text3
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    positiveWallets.forEach { w ->
                        val pct = ((w.balance / shareDenominator) * 100).toInt().coerceIn(1, 100)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(walletAccentColor(w.accentType))
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${str.displayWallet(w.name)} $pct%",
                                style = type.caption,
                                color = ext.text2,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = hPad),
            horizontalArrangement = Arrangement.spacedBy(layout.cardGap)
        ) {
            items(wallets, key = { it.id }) { wallet ->
                WalletCarouselCard(
                    wallet = wallet,
                    positiveTotal = shareDenominator,
                    masked = masked,
                    onClick = { onOpenLedger(wallet.name) }
                )
            }
        }
    }
}

@Composable
private fun WalletCarouselCard(
    wallet: WalletEntity,
    positiveTotal: Double,
    masked: Boolean,
    onClick: () -> Unit
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings
    val type = PocketThemeTokens.type
    val accent = walletAccentColor(wallet.accentType)
    val badgeBg = walletContainerColor(wallet.accentType)
    val pct = if (wallet.balance > 0.0) ((wallet.balance / positiveTotal) * 100).toInt().coerceIn(0, 100) else 0

    PocketCard(
        cornerRadius = layout.rLg,
        modifier = Modifier
            .width(layout.walletCardWidth)
            .testTag("dashboard_wallet_${wallet.id}"),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PocketIconWell(
                icon = pocketIconForKey(wallet.iconKey),
                contentDescription = str.displayWallet(wallet.name),
                tint = accent,
                containerColor = badgeBg,
                size = 40.dp,
                iconSize = 20.dp,
                cornerRadius = layout.rMd
            )
            Text(
                text = "$pct%",
                style = type.caption,
                color = ext.text3
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = str.displayWallet(wallet.name),
            style = type.label,
            color = ext.text2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = formatTakaAnnotated(BdtFormatter.formatWhole(wallet.balance, masked), FontWeight.Bold),
            style = type.amountMd,
            color = ext.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(ext.surface2)
        ) {
            if (pct > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((pct / 100f).coerceIn(0.06f, 1f))
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
    }
}

private data class PulseDayBucket(
    val pillLabel: String,
    val fullDateLabel: String,
    val outflow: Double,
    val inflow: Double
)

@Composable
private fun RollingSevenDayPulseCard(
    transactions: List<TransactionEntity>,
    selectedDayIndex: Int,
    showIncomeOverlay: Boolean,
    masked: Boolean,
    onSelectDay: (Int) -> Unit,
    onToggleOverlay: () -> Unit,
    onQuickAddIncome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings
    val type = PocketThemeTokens.type

    val dayBuckets = remember(transactions) {
        val shortDayFmt = SimpleDateFormat("dd", Locale.US)
        val dateMonthFmt = SimpleDateFormat("dd MMM", Locale.US)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStart = cal.timeInMillis
        val dayMs = 86_400_000L

        (6 downTo 0).map { offsetDays ->
            val start = todayStart - offsetDays * dayMs
            val end = start + dayMs
            val dateObj = Date(start)
            val isToday = offsetDays == 0
            val inDay = transactions.filter { it.timestampMillis in start until end && it.type != "transfer" }
            PulseDayBucket(
                pillLabel = if (isToday) "Today" else shortDayFmt.format(dateObj),
                fullDateLabel = if (isToday) "Today (${dateMonthFmt.format(dateObj)})" else dateMonthFmt.format(dateObj),
                outflow = inDay.filter { it.type == "expense" }.sumOf { abs(it.amount) },
                inflow = inDay.filter { it.type == "income" }.sumOf { abs(it.amount) }
            )
        }
    }

    val safeIdx = selectedDayIndex.coerceIn(0, 6)
    val active = dayBuckets[safeIdx]
    val outflows = dayBuckets.map { it.outflow }
    val inflows = dayBuckets.map { it.inflow }
    val total7dSpent = outflows.sum()
    val total7dIn = inflows.sum()
    val isChartEmpty = total7dSpent <= 0.0 && total7dIn <= 0.0
    val dailyAvg = total7dSpent / 7.0
    val peakBucket = dayBuckets.maxByOrNull { it.outflow }

    PocketCard(modifier = modifier.testTag("dashboard_rolling_pulse_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ROLLING 7-DAY PULSE",
                    style = type.eyebrow,
                    color = ext.text3
                )
                Text(
                    text = active.fullDateLabel,
                    style = type.title,
                    color = ext.text,
                    maxLines = 1
                )
            }
            Surface(
                shape = CircleShape,
                color = if (showIncomeOverlay) ext.incomeContainer else ext.surface,
                border = BorderStroke(
                    if (showIncomeOverlay) 1.5.dp else 1.dp,
                    if (showIncomeOverlay) ext.income else ext.outlineStrong
                ),
                modifier = Modifier
                    .sizeIn(minHeight = 38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleOverlay)
                    .testTag("dashboard_pulse_income_toggle")
            ) {
                Text(
                    text = if (showIncomeOverlay) "✓ + Income" else "+ Income",
                    style = type.label,
                    color = if (showIncomeOverlay) ext.income else ext.text2,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Legend & Selected Date Inspector (§6.13)
        Surface(
            shape = RoundedCornerShape(layout.rMd),
            color = ext.surface2,
            border = BorderStroke(1.dp, ext.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(ext.expense))
                    Text("Outflow:", style = type.caption, color = ext.text2)
                    Text(
                        text = formatTakaAnnotated(
                            (if (active.outflow > 0.0) "\u2212" else "") + BdtFormatter.formatWhole(active.outflow, masked),
                            FontWeight.Bold
                        ),
                        style = type.label,
                        color = ext.expense
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(ext.income))
                    Text("Inflow:", style = type.caption, color = ext.text2)
                    Text(
                        text = formatTakaAnnotated("+${BdtFormatter.formatWhole(active.inflow, masked)}", FontWeight.Bold),
                        style = type.label,
                        color = ext.income
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (isChartEmpty) {
            // §6.13 & §6.16: Dedicated Empty State with ghost dashed line + quick add action
            val ghostOutline = ext.outlineStrong
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(layout.rMd))
                    .background(ext.surface2.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    for (i in 1..2) {
                        val y = h * (i / 3f)
                        drawLine(
                            color = ghostOutline.copy(alpha = 0.35f),
                            start = Offset(16f, y),
                            end = Offset(w - 16f, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }
                    drawLine(
                        color = ghostOutline.copy(alpha = 0.45f),
                        start = Offset(20f, h * 0.68f),
                        end = Offset(w - 20f, h * 0.68f),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShowChart,
                        contentDescription = null,
                        tint = ext.text3,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = if (str.isBangla) "এখনও কোনো লেনদেন নেই" else "No activity in the last 7 days",
                        style = type.bodySm,
                        color = ext.text2,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        shape = CircleShape,
                        color = ext.primaryContainer,
                        modifier = Modifier
                            .sizeIn(minHeight = 36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onQuickAddIncome)
                    ) {
                        Text(
                            text = if (str.isBangla) "+ আয় যোগ করুন" else "+ Income",
                            style = type.label,
                            color = ext.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        } else {
            val expenseLine = ext.expense
            val incomeLine = ext.income
            val gridLine = ext.outline
            val pointRing = ext.surface

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val w = size.width
                val h = size.height
                val padX = 14f
                val padY = 16f
                val chartW = (w - padX * 2).coerceAtLeast(1f)
                val maxCombined = (outflows + if (showIncomeOverlay) inflows else emptyList()).maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                for (i in 0..2) {
                    val y = padY + (h - padY * 2) * (i / 2f)
                    drawLine(
                        color = gridLine,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                }

                fun pointsFor(values: List<Double>): List<Offset> {
                    return values.mapIndexed { idx, v ->
                        val x = padX + (chartW / (values.size - 1)) * idx
                        val norm = (v / maxCombined).toFloat().coerceIn(0f, 1f)
                        val y = h - padY - norm * (h - padY * 2)
                        Offset(x, y)
                    }
                }

                val outPts = pointsFor(outflows)
                val outPath = Path().apply {
                    moveTo(outPts.first().x, outPts.first().y)
                    for (i in 1 until outPts.size) {
                        val prev = outPts[i - 1]
                        val curr = outPts[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }
                val outFill = Path().apply {
                    addPath(outPath)
                    lineTo(outPts.last().x, h)
                    lineTo(outPts.first().x, h)
                    close()
                }
                drawPath(outFill, brush = Brush.verticalGradient(listOf(expenseLine.copy(alpha = 0.12f), Color.Transparent)))
                drawPath(outPath, color = expenseLine, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))

                if (showIncomeOverlay) {
                    val inPts = pointsFor(inflows)
                    val inPath = Path().apply {
                        moveTo(inPts.first().x, inPts.first().y)
                        for (i in 1 until inPts.size) {
                            val prev = inPts[i - 1]
                            val curr = inPts[i]
                            val midX = (prev.x + curr.x) / 2f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }
                    val inFill = Path().apply {
                        addPath(inPath)
                        lineTo(inPts.last().x, h)
                        lineTo(inPts.first().x, h)
                        close()
                    }
                    drawPath(inFill, brush = Brush.verticalGradient(listOf(incomeLine.copy(alpha = 0.12f), Color.Transparent)))
                    drawPath(inPath, color = incomeLine, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))

                    val selInPt = inPts[safeIdx]
                    drawCircle(color = pointRing, radius = 6.dp.toPx(), center = selInPt)
                    drawCircle(color = incomeLine, radius = 4.dp.toPx(), center = selInPt)
                }

                val selPt = outPts[safeIdx]
                drawLine(expenseLine.copy(alpha = 0.25f), Offset(selPt.x, padY), Offset(selPt.x, h), strokeWidth = 1.5.dp.toPx())
                drawCircle(color = pointRing, radius = 6.5.dp.toPx(), center = selPt)
                drawCircle(color = expenseLine, radius = 4.5.dp.toPx(), center = selPt)
            }
        }

        Spacer(Modifier.height(10.dp))

        // 7-day rolling pills (§6.13: min 44dp height, >= 12sp caption)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            dayBuckets.forEachIndexed { idx, bucket ->
                val isSel = idx == safeIdx
                Surface(
                    shape = RoundedCornerShape(layout.rMd),
                    color = if (isSel) ext.primary else ext.surface2,
                    border = if (isSel) null else BorderStroke(1.dp, ext.outline),
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = 44.dp)
                        .clip(RoundedCornerShape(layout.rMd))
                        .clickable { onSelectDay(idx) }
                        .testTag("dashboard_pulse_day_$idx")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = bucket.pillLabel,
                            style = type.caption.copy(fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium),
                            color = if (isSel) ext.onPrimary else ext.text2,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = ext.outline)
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("7D SPENT", style = type.caption, color = ext.text3)
                Text(
                    text = formatTakaAnnotated(BdtFormatter.formatWhole(total7dSpent, masked), FontWeight.Bold),
                    style = type.title,
                    color = ext.text,
                    maxLines = 1
                )
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("DAILY AVG", style = type.caption, color = ext.text3)
                Text(
                    text = formatTakaAnnotated(BdtFormatter.formatWhole(dailyAvg, masked), FontWeight.Bold),
                    style = type.title,
                    color = ext.text,
                    maxLines = 1
                )
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text("PEAK DAY", style = type.caption, color = ext.text3)
                Text(
                    text = if (peakBucket != null && peakBucket.outflow > 0.0) peakBucket.pillLabel else "—",
                    style = type.title,
                    color = if (peakBucket != null && peakBucket.outflow > 0.0) ext.expense else ext.text3,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PeopleLedgerCard(
    lentRemaining: Double,
    borrowedRemaining: Double,
    entries: List<PeopleEntryWithHistory>,
    masked: Boolean,
    onAddLent: () -> Unit,
    onAddBorrowed: () -> Unit,
    onSettle: (PeopleEntryWithHistory) -> Unit,
    onEdit: (PeopleEntryWithHistory) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val type = PocketThemeTokens.type
    val netPeople = lentRemaining - borrowedRemaining

    PocketCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PEOPLE LEDGER (দেনা / পাওনা)",
                    style = type.eyebrow,
                    color = ext.text3
                )
                Text(
                    text = "Wallet-to-Wallet Tracking",
                    style = type.titleLg,
                    color = ext.text
                )
            }
            Text(
                text = formatTakaAnnotated("Net ${BdtFormatter.formatSignedWhole(netPeople, masked)}", FontWeight.Bold),
                style = type.label,
                color = if (netPeople >= 0.0) ext.income else ext.expense
            )
        }

        Spacer(Modifier.height(12.dp))

        // §6.14: Lent = incomeContainer + 30% income border; Borrowed = expenseContainer + 30% expense border
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(layout.rMd),
                color = ext.incomeContainer,
                border = BorderStroke(1.dp, ext.income.copy(alpha = 0.30f)),
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minHeight = 88.dp)
                    .clip(RoundedCornerShape(layout.rMd))
                    .clickable(onClick = onAddLent)
                    .testTag("dashboard_add_lent_btn")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "+ Lent (পাওনা)",
                            style = type.label,
                            color = ext.income,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Rounded.Add, contentDescription = "Add Lent", tint = ext.income, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = formatTakaAnnotated(BdtFormatter.formatWhole(lentRemaining, masked), FontWeight.Bold),
                        style = type.amountMd,
                        color = ext.income
                    )
                    Text(
                        text = "Others owe me",
                        style = type.caption,
                        color = ext.text2
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(layout.rMd),
                color = ext.expenseContainer,
                border = BorderStroke(1.dp, ext.expense.copy(alpha = 0.30f)),
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minHeight = 88.dp)
                    .clip(RoundedCornerShape(layout.rMd))
                    .clickable(onClick = onAddBorrowed)
                    .testTag("dashboard_add_borrowed_btn")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "\u2212 Borrowed (দেনা)",
                            style = type.label,
                            color = ext.expense,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Rounded.Add, contentDescription = "Add Borrowed", tint = ext.expense, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = formatTakaAnnotated(BdtFormatter.formatWhole(borrowedRemaining, masked), FontWeight.Bold),
                        style = type.amountMd,
                        color = ext.expense
                    )
                    Text(
                        text = "I owe others",
                        style = type.caption,
                        color = ext.text2
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (entries.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(layout.rMd),
                color = ext.surface2,
                border = BorderStroke(1.dp, ext.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No active Lent (পাওনা) or Borrowed (দেনা) records yet. Tap either card above to track money given or taken with full wallet history.",
                    style = type.bodySm,
                    color = ext.text2,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            entries.forEachIndexed { idx, item ->
                val statusLine = buildPeopleWalletStatusLine(item, masked)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 64.dp)
                        .clip(RoundedCornerShape(layout.rMd))
                        .clickable { onEdit(item) }
                        .padding(vertical = 10.dp, horizontal = 4.dp)
                        .testTag("people_row_${item.entry.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(layout.rMd))
                            .background(if (item.isLent) ext.incomeContainer else ext.expenseContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.entry.personName.take(1).uppercase(),
                            style = type.title,
                            color = if (item.isLent) ext.income else ext.expense
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = item.entry.personName,
                                style = type.title,
                                color = ext.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(
                                text = if (item.isLent) "Lent (পাওনা)" else "Borrowed (দেনা)",
                                style = type.caption,
                                color = if (item.isLent) ext.income else ext.expense
                            )
                        }
                        Text(
                            text = statusLine,
                            style = type.caption,
                            color = ext.text3,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    if (!item.isSettled) {
                        Surface(
                            shape = CircleShape,
                            color = ext.primaryContainer,
                            modifier = Modifier
                                .sizeIn(minHeight = 40.dp)
                                .clip(CircleShape)
                                .clickable { onSettle(item) }
                                .testTag("settle_person_${item.entry.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Settle ${item.entry.personName}",
                                    tint = ext.onPrimaryContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Settle",
                                    style = type.label,
                                    color = ext.onPrimaryContainer
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = ext.incomeContainer
                        ) {
                            Text(
                                text = "Settled",
                                style = type.caption,
                                color = ext.income,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                if (idx < entries.lastIndex) {
                    HorizontalDivider(color = ext.outline)
                }
            }
        }
    }
}

private fun buildPeopleWalletStatusLine(item: PeopleEntryWithHistory, masked: Boolean): String {
    val origin = item.entry.originWalletName
    val lastRepWallet = item.repayments.lastOrNull()?.walletName ?: origin
    val repWalletsSummary = item.repayments
        .groupBy { it.walletName }
        .entries.joinToString(", ") { (w, list) ->
            if (item.isSettled && item.repayments.size == 1) w
            else "$w (${BdtFormatter.formatWhole(list.sumOf { it.amount }, masked)})"
        }

    return if (item.isLent) {
        when {
            item.isSettled -> "Given: $origin  →  Returned: $lastRepWallet  •  ✓ Settled"
            item.isPartial -> "Given: $origin  →  Returned: $repWalletsSummary  •  ${BdtFormatter.formatWhole(item.remainingAmount, masked)} Left"
            else -> "Given via $origin  •  ${BdtFormatter.formatWhole(item.remainingAmount, masked)} Pending"
        }
    } else {
        when {
            item.isSettled -> "Received: $origin  →  Paid via $lastRepWallet  •  ✓ Settled"
            item.isPartial -> "Received: $origin  →  Paid: $repWalletsSummary  •  ${BdtFormatter.formatWhole(item.remainingAmount, masked)} Left"
            else -> "Received in $origin  •  ${BdtFormatter.formatWhole(item.remainingAmount, masked)} Owed"
        }
    }
}

@Composable
private fun FinancialCalendarCard(
    year: Int,
    monthIndex: Int,
    selectedDay: Int,
    transactions: List<TransactionEntity>,
    masked: Boolean,
    onChangeMonth: (Int) -> Unit,
    onSelectDay: (Int) -> Unit,
    onOpenDayInspector: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val type = PocketThemeTokens.type

    val calMeta = remember(year, monthIndex) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthIndex)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val label = SimpleDateFormat("MMM yyyy", Locale.US).format(cal.time)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val startOffset = cal.get(Calendar.DAY_OF_WEEK) - 1
        Triple(label, daysInMonth, startOffset)
    }
    val (monthYearLabel, daysInMonth, startOffset) = calMeta
    val clampedDay = selectedDay.coerceIn(1, daysInMonth)

    val monthTxs = remember(transactions, year, monthIndex) {
        transactions.filter { it.year == year && it.monthIndex == monthIndex }
    }
    val txDaysMap = remember(monthTxs) { monthTxs.groupBy { it.dayOfMonth } }
    val dayTxs = txDaysMap[clampedDay].orEmpty()
    val dayIn = dayTxs.filter { it.type == "income" }.sumOf { abs(it.amount) }
    val dayOut = dayTxs.filter { it.type == "expense" }.sumOf { abs(it.amount) }

    val totalCells = startOffset + daysInMonth
    val rowCount = (totalCells + 6) / 7

    PocketCard(modifier = modifier.testTag("dashboard_calendar_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FINANCIAL CALENDAR",
                style = type.eyebrow,
                color = ext.text3,
                maxLines = 1
            )
            Surface(
                shape = CircleShape,
                color = ext.surface2,
                border = BorderStroke(1.dp, ext.outline)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                            .clip(CircleShape)
                            .clickable { onChangeMonth(-1) }
                            .testTag("calendar_prev_month"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous month",
                            tint = ext.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = monthYearLabel,
                        style = type.label.copy(fontWeight = FontWeight.Bold),
                        color = ext.text,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                            .clip(CircleShape)
                            .clickable { onChangeMonth(1) }
                            .testTag("calendar_next_month"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next month",
                            tint = ext.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                Text(
                    text = d,
                    style = type.caption,
                    color = ext.text3,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (week in 0 until rowCount) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (dow in 0 until 7) {
                        val cellIndex = week * 7 + dow
                        val dayNum = cellIndex - startOffset + 1
                        if (dayNum in 1..daysInMonth) {
                            val isSelected = dayNum == clampedDay
                            val listForDay = txDaysMap[dayNum].orEmpty()
                            val hasIn = listForDay.any { it.type == "income" }
                            val hasOut = listForDay.any { it.type == "expense" }
                            val hasTransfer = listForDay.any { it.type == "transfer" }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .sizeIn(minHeight = 42.dp)
                                    .clip(RoundedCornerShape(layout.rSm))
                                    .background(if (isSelected) ext.primary else ext.surface2)
                                    .clickable {
                                        onSelectDay(dayNum)
                                        onOpenDayInspector()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = type.caption.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) ext.onPrimary else ext.text
                                    )
                                    if (hasIn || hasOut || hasTransfer) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            if (hasIn) Box(Modifier.size(4.dp).clip(CircleShape).background(if (isSelected) ext.onPrimary else ext.income))
                                            if (hasOut) Box(Modifier.size(4.dp).clip(CircleShape).background(if (isSelected) ext.onPrimary.copy(alpha = 0.8f) else ext.expense))
                                            if (hasTransfer && !hasIn && !hasOut) {
                                                Box(Modifier.size(4.dp).clip(CircleShape).background(if (isSelected) ext.onPrimary else ext.transfer))
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(layout.rMd),
            color = ext.surface2,
            border = BorderStroke(1.dp, ext.outline),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(layout.rMd))
                .clickable { onOpenDayInspector() }
                .testTag("calendar_day_summary_strip")
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$clampedDay $monthYearLabel • ${dayTxs.size} ${if (dayTxs.size == 1) "entry" else "entries"}",
                        style = type.label,
                        color = ext.text
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatTakaAnnotated("+${BdtFormatter.formatWhole(dayIn, masked)}", FontWeight.Bold),
                            style = type.caption,
                            color = ext.income
                        )
                        Text(
                            text = formatTakaAnnotated("\u2212${BdtFormatter.formatWhole(dayOut, masked)}", FontWeight.Bold),
                            style = type.caption,
                            color = ext.expense
                        )
                        Text(
                            text = "Inspect",
                            style = type.caption.copy(fontWeight = FontWeight.Bold),
                            color = ext.primary
                        )
                    }
                }
                if (dayTxs.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = ext.outline)
                    Spacer(Modifier.height(6.dp))
                    dayTxs.forEach { tx ->
                        val primaryTitle = tx.displayPrimaryTitle()
                        val extraNote = tx.displayExtraNote()
                        val walletMeta = if (tx.type == "transfer" && tx.toWalletName.isNotBlank()) {
                            "${tx.walletName} → ${tx.toWalletName}"
                        } else {
                            tx.walletName
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 44.dp)
                                .clip(RoundedCornerShape(layout.rSm))
                                .clickable { onEditTransaction(tx) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = primaryTitle,
                                    style = type.bodySm.copy(fontWeight = FontWeight.SemiBold),
                                    color = ext.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (extraNote.isNotBlank()) {
                                    Text(
                                        text = extraNote,
                                        style = type.caption,
                                        color = ext.text2,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${tx.category} • $walletMeta",
                                    style = type.caption,
                                    color = ext.text3,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = formatTakaAnnotated(
                                    if (tx.type == "transfer") BdtFormatter.formatWhole(abs(tx.amount), masked)
                                    else BdtFormatter.formatSignedWhole(tx.amount, masked),
                                    FontWeight.Bold
                                ),
                                style = type.label,
                                color = when (tx.type) {
                                    "income" -> ext.income
                                    "transfer" -> ext.transfer
                                    else -> ext.expense
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayInspectorBottomSheet(
    year: Int,
    monthIndex: Int,
    selectedDay: Int,
    transactions: List<TransactionEntity>,
    masked: Boolean,
    onDismiss: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onRequestDelete: (TransactionEntity) -> Unit,
    onAddForDate: (Long) -> Unit
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val type = PocketThemeTokens.type
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val dayMeta = remember(year, monthIndex, selectedDay) {
        val cal = Calendar.getInstance(ImportPipeline.DHAKA_TZ).apply {
            clear()
            timeZone = ImportPipeline.DHAKA_TZ
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthIndex)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val clampedDay = selectedDay.coerceIn(1, maxDays)
        cal.set(Calendar.DAY_OF_MONTH, clampedDay)
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val fullDate = SimpleDateFormat("dd MMM yyyy", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }.format(cal.time)
        val shortDate = SimpleDateFormat("dd MMM", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }.format(cal.time)
        val isoDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }.format(cal.time)
        listOf(clampedDay.toString(), fullDate, shortDate, isoDate, cal.timeInMillis.toString())
    }
    val clampedDay = dayMeta[0].toInt()
    val fullDateLabel = dayMeta[1]
    val shortDateLabel = dayMeta[2]
    val isoDateLabel = dayMeta[3]
    val selectedDayNoonMillis = dayMeta[4].toLong()

    val dayTxs = remember(transactions, year, monthIndex, clampedDay) {
        transactions.filter { it.year == year && it.monthIndex == monthIndex && it.dayOfMonth == clampedDay }
    }
    val dayIn = remember(dayTxs) { dayTxs.filter { it.type == "income" }.sumOf { abs(it.amount) } }
    val dayOut = remember(dayTxs) { dayTxs.filter { it.type == "expense" }.sumOf { abs(it.amount) } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.surface,
        shape = RoundedCornerShape(topStart = layout.rSheetTop, topEnd = layout.rSheetTop),
        modifier = Modifier.testTag("day_inspector_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Day Inspector",
                        style = type.label.copy(fontWeight = FontWeight.Bold),
                        color = ext.primary
                    )
                    Text(
                        text = fullDateLabel,
                        style = type.headline,
                        color = ext.text
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("day_inspector_close_btn")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Day Inspector", tint = ext.text)
                }
            }

            Spacer(Modifier.height(12.dp))

            // Day Income / Day Expense summary cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(layout.rMd),
                    color = ext.incomeContainer,
                    border = BorderStroke(1.dp, ext.income.copy(alpha = 0.25f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Day Income", style = type.caption, color = ext.text2)
                        Text(
                            text = formatTakaAnnotated(BdtFormatter.formatWhole(dayIn, masked), FontWeight.Bold),
                            style = type.titleLg,
                            color = ext.income
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(layout.rMd),
                    color = ext.expenseContainer,
                    border = BorderStroke(1.dp, ext.expense.copy(alpha = 0.25f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Day Expense", style = type.caption, color = ext.text2)
                        Text(
                            text = formatTakaAnnotated(BdtFormatter.formatWhole(dayOut, masked), FontWeight.Bold),
                            style = type.titleLg,
                            color = ext.expense
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Full scrollable list of ALL entries for the selected day
            if (dayTxs.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(layout.rLg),
                    color = ext.surface2,
                    border = BorderStroke(1.dp, ext.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            tint = ext.text3,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "No entries recorded on $shortDateLabel",
                            style = type.title,
                            color = ext.text
                        )
                        Text(
                            text = "Tap the button below to add an expense, income, or transfer for this date.",
                            style = type.caption,
                            color = ext.text2,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(dayTxs, key = { it.id }) { tx ->
                        val isIncome = tx.type == "income"
                        val isTransfer = tx.type == "transfer"
                        val isTransport = tx.category.equals("Transport", ignoreCase = true) && !isTransfer
                        val walletMeta = if (isTransfer && tx.toWalletName.isNotBlank()) {
                            "${tx.walletName} → ${tx.toWalletName}"
                        } else {
                            tx.walletName
                        }
                        val (rowTint, rowBg) = when {
                            isIncome -> ext.income to ext.incomeContainer
                            isTransfer -> ext.transfer to ext.transferContainer
                            else -> ext.expense to ext.expenseContainer
                        }
                        val primaryTitle = tx.displayPrimaryTitle()
                        val extraNote = tx.displayExtraNote()

                        Surface(
                            shape = RoundedCornerShape(layout.rLg),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(layout.rLg))
                                .clickable { onEditTransaction(tx) }
                                .testTag("day_inspector_tx_${tx.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PocketIconWell(
                                    icon = pocketIconForKey(tx.iconKey),
                                    contentDescription = tx.category,
                                    tint = rowTint,
                                    containerColor = rowBg,
                                    size = 40.dp,
                                    iconSize = 20.dp,
                                    cornerRadius = layout.rMd
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = primaryTitle,
                                            style = type.title,
                                            color = ext.text,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isTransport) {
                                            val transitMode = PocketTaxonomy.inferTransportMode("${tx.title} ${tx.note}")
                                            Surface(shape = CircleShape, color = ext.incomeContainer) {
                                                Text(
                                                    text = transitMode,
                                                    style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                                    color = ext.income,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (extraNote.isNotBlank()) {
                                        Text(
                                            text = extraNote,
                                            style = type.bodySm,
                                            color = ext.text2,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${tx.category} • $walletMeta • $shortDateLabel",
                                        style = type.caption,
                                        color = ext.text3,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatTakaAnnotated(
                                            if (isTransfer) BdtFormatter.formatWhole(abs(tx.amount), masked)
                                            else BdtFormatter.formatSignedWhole(tx.amount, masked),
                                            FontWeight.Bold
                                        ),
                                        style = type.title,
                                        color = rowTint
                                    )
                                    Text(
                                        text = tx.category,
                                        style = type.caption,
                                        color = ext.text3,
                                        maxLines = 1
                                    )
                                }
                                IconButton(
                                    onClick = { onRequestDelete(tx) },
                                    modifier = Modifier
                                        .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                                        .testTag("day_inspector_delete_${tx.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete $primaryTitle",
                                        tint = ext.text3,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = { onAddForDate(selectedDayNoonMillis) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.primary,
                    contentColor = ext.onPrimary
                ),
                shape = RoundedCornerShape(layout.rMd),
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 52.dp)
                    .testTag("day_inspector_add_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Add Record for $isoDateLabel",
                    style = type.label.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun RecentTransactionsCard(
    transactions: List<TransactionEntity>,
    masked: Boolean,
    onViewAll: () -> Unit,
    onAddFirst: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onRequestDelete: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val type = PocketThemeTokens.type

    PocketCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("RECENT ACTIVITY", style = type.eyebrow, color = ext.text3)
                Text("Tap any row to edit", style = type.titleLg, color = ext.text)
            }
            TextButton(onClick = onViewAll) {
                Text("View All", style = type.label, color = ext.primary)
            }
        }

        if (transactions.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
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
                Text("Clean ৳0.00 Starting Ledger", style = type.title, color = ext.text)
                Text(
                    text = "Tap + below or Add First Entry to record your opening income or expense.",
                    style = type.bodySm,
                    color = ext.text2,
                    textAlign = TextAlign.Center
                )
                TextButton(onClick = onAddFirst) {
                    Text("+ Add First Entry", style = type.label, color = ext.primary)
                }
            }
        } else {
            Spacer(Modifier.height(6.dp))
            transactions.forEachIndexed { idx, tx ->
                val isIncome = tx.type == "income"
                val isTransfer = tx.type == "transfer"
                val walletMeta = if (isTransfer && tx.toWalletName.isNotBlank()) {
                    "${tx.walletName} → ${tx.toWalletName}"
                } else {
                    tx.walletName
                }
                val (rowTint, rowBg) = when {
                    isIncome -> ext.income to ext.incomeContainer
                    isTransfer -> ext.transfer to ext.transferContainer
                    else -> ext.expense to ext.expenseContainer
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 64.dp)
                        .clip(RoundedCornerShape(layout.rMd))
                        .clickable { onEditTransaction(tx) }
                        .padding(vertical = 8.dp, horizontal = 2.dp)
                        .testTag("dashboard_recent_tx_${tx.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PocketIconWell(
                        icon = pocketIconForKey(tx.iconKey),
                        contentDescription = tx.category,
                        tint = rowTint,
                        containerColor = rowBg,
                        size = 40.dp,
                        iconSize = 20.dp,
                        cornerRadius = layout.rMd
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val primaryTitle = tx.displayPrimaryTitle()
                        val extraNote = tx.displayExtraNote()
                        Text(
                            text = primaryTitle,
                            style = type.title,
                            color = ext.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (extraNote.isNotBlank()) {
                            Text(
                                text = extraNote,
                                style = type.bodySm,
                                color = ext.text2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${tx.category} • $walletMeta • ${tx.timeLabel}",
                            style = type.caption,
                            color = ext.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatTakaAnnotated(
                            if (isTransfer) BdtFormatter.formatWhole(abs(tx.amount), masked)
                            else BdtFormatter.formatSignedWhole(tx.amount, masked),
                            FontWeight.Bold
                        ),
                        style = type.title,
                        color = rowTint
                    )
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .clickable { onRequestDelete(tx) }
                            .testTag("dashboard_recent_delete_${tx.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Move ${tx.title} to trash",
                            tint = ext.text3,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (idx < transactions.lastIndex) {
                    HorizontalDivider(color = ext.outline)
                }
            }
        }
    }
}
