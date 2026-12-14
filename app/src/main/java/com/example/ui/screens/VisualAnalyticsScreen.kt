package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdtFormatter
import com.example.data.PocketLedgerCalculator
import com.example.data.local.PeopleEntryWithHistory
import com.example.data.local.PocketTaxonomy
import com.example.data.local.TransactionEntity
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
import com.example.ui.components.pocketIconForKey
import com.example.ui.theme.PocketThemeTokens
import com.example.ui.theme.formatTakaAnnotated
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualAnalyticsScreen(
    state: PocketUiState,
    onSelectPeriod: (String) -> Unit,
    onOpenEarningTarget: () -> Unit,
    onOpenAiCopilot: () -> Unit,
    onExportCsv: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuickSettings: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit = {},
    onConfirmSoftDeleteTransaction: (TransactionEntity) -> Unit = {},
    onSettlePeopleEntry: (PeopleEntryWithHistory) -> Unit = {},
    onEditPeopleEntry: (PeopleEntryWithHistory) -> Unit = {},
    onOpenTransportHub: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings
    val masked = state.preferences.isPrivacyMasked
    val isAiActive = state.preferences.isAiActiveAndReady

    val deep = remember(
        state.transactions,
        state.commuteLogs,
        state.peopleEntries,
        state.wallets,
        state.totalActiveBalance,
        state.preferences.monthlyEarningTarget,
        state.analyticsPeriod
    ) {
        PocketLedgerCalculator.computeDeepAnalytics(
            transactions = state.transactions,
            commuteLogs = state.commuteLogs,
            peopleItems = state.peopleEntries,
            wallets = state.wallets,
            coreActiveBalance = state.totalActiveBalance,
            monthlyEarningTarget = state.preferences.monthlyEarningTarget,
            period = state.analyticsPeriod
        )
    }

    val summary = deep.summary
    val totalIn = summary.cashflow.earned
    val totalOut = summary.cashflow.spent
    val net = summary.cashflow.net
    val savingsRate = summary.savingsRatePct
    val remainingDaysInMonth = summary.remainingDaysInMonth
    val safeToSpendPerDay = summary.safeToSpendPerDay
    val monthlyEarnTarget = state.preferences.monthlyEarningTarget
    val earnTargetPct = summary.earnTargetPct
    val healthScore = summary.healthScore
    val topEarningSource = summary.topEarningCategory
    val topSpendingPlace = summary.topSpendingCategory
    val hasScopedTxs = (summary.cashflow.incomeCount + summary.cashflow.expenseCount) > 0

    // Interactive chart, weekday, & explorer states
    var trajectoryMode by remember { mutableStateOf("Wave") }
    var selectedDayIndex by remember(deep.dailySeries) {
        mutableIntStateOf((deep.dailySeries.size - 1).coerceAtLeast(0))
    }
    var inspectedWeekdayDow by remember(deep.peakWeekday) {
        mutableIntStateOf(deep.peakWeekday?.calendarDayOfWeek ?: Calendar.WEDNESDAY)
    }
    var explorerQuery by remember { mutableStateOf("") }
    var explorerType by remember { mutableStateOf("All") } // All, Earned, Spent, Transfer, People
    var explorerWallet by remember { mutableStateOf("All") }
    var explorerCategory by remember { mutableStateOf("All") }
    var explorerDateIso by remember { mutableStateOf<String?>(null) }
    var explorerWeekday by remember { mutableStateOf<Int?>(null) }
    var explorerSort by remember { mutableStateOf("Newest") } // Newest | Highest | Oldest
    var pendingSoftDeleteTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val donutColors = remember(ext) {
        listOf(
            ext.primary,
            ext.income,
            ext.expense,
            ext.transfer,
            ext.debt,
            ext.transitViolet,
            ext.walletBkash,
            ext.walletNagad
        )
    }

    val isoFormatter = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = PocketLedgerCalculator.DHAKA_TIME_ZONE
        }
    }

    val filteredExplorerTxs = remember(
        deep.scopedTransactions,
        explorerQuery,
        explorerType,
        explorerWallet,
        explorerCategory,
        explorerDateIso,
        explorerWeekday,
        explorerSort
    ) {
        if (explorerType == "People") emptyList()
        else {
            val q = explorerQuery.trim().lowercase(Locale.US)
            val dowCal = Calendar.getInstance(PocketLedgerCalculator.DHAKA_TIME_ZONE)
            val matches = deep.scopedTransactions.filter { tx ->
                val matchType = when (explorerType) {
                    "Earned" -> tx.type == "income"
                    "Spent" -> tx.type == "expense"
                    "Transfer" -> tx.type == "transfer"
                    else -> true
                }
                val matchWallet = explorerWallet == "All" ||
                    tx.walletId.equals(explorerWallet, ignoreCase = true) ||
                    tx.walletName.equals(explorerWallet, ignoreCase = true) ||
                    tx.toWalletId.equals(explorerWallet, ignoreCase = true) ||
                    tx.toWalletName.equals(explorerWallet, ignoreCase = true)
                val matchCategory = explorerCategory == "All" ||
                    tx.category.equals(explorerCategory, ignoreCase = true)
                val matchDate = explorerDateIso == null ||
                    isoFormatter.format(Date(tx.timestampMillis)) == explorerDateIso
                val matchWeekday = explorerWeekday == null || run {
                    dowCal.timeInMillis = tx.timestampMillis
                    dowCal.get(Calendar.DAY_OF_WEEK) == explorerWeekday
                }
                val cleanTitle = PocketLedgerCalculator.formatCleanTransportTitle(tx).lowercase(Locale.US)
                val matchQuery = q.isEmpty() ||
                    cleanTitle.contains(q) ||
                    tx.displayPrimaryTitle().lowercase(Locale.US).contains(q) ||
                    tx.title.lowercase(Locale.US).contains(q) ||
                    tx.note.lowercase(Locale.US).contains(q) ||
                    tx.category.lowercase(Locale.US).contains(q) ||
                    tx.walletName.lowercase(Locale.US).contains(q) ||
                    tx.dateGroupLabel.lowercase(Locale.US).contains(q) ||
                    tx.tagsCsv.lowercase(Locale.US).contains(q) ||
                    abs(tx.amount).toInt().toString().contains(q)
                matchType && matchWallet && matchCategory && matchDate && matchWeekday && matchQuery
            }
            when (explorerSort) {
                "Highest" -> matches.sortedByDescending { abs(it.amount) }
                "Oldest" -> matches.sortedWith(compareBy<TransactionEntity> { it.timestampMillis }.thenBy { it.id })
                else -> matches.sortedWith(compareByDescending<TransactionEntity> { it.timestampMillis }.thenByDescending { it.id })
            }
        }
    }

    val filteredExplorerPeople = remember(
        deep.scopedPeopleItems,
        explorerQuery,
        explorerType,
        explorerWallet,
        explorerCategory,
        explorerDateIso,
        explorerWeekday,
        explorerSort
    ) {
        if (explorerCategory != "All" ||
            explorerDateIso != null ||
            explorerWeekday != null ||
            (explorerType != "All" && explorerType != "People")
        ) {
            emptyList()
        } else {
            val q = explorerQuery.trim().lowercase(Locale.US)
            val matches = deep.scopedPeopleItems.filter { item ->
                val matchWallet = explorerWallet == "All" ||
                    item.entry.originWalletId.equals(explorerWallet, ignoreCase = true) ||
                    item.entry.originWalletName.equals(explorerWallet, ignoreCase = true)
                val matchQuery = q.isEmpty() ||
                    item.entry.personName.lowercase(Locale.US).contains(q) ||
                    item.entry.note.lowercase(Locale.US).contains(q) ||
                    item.entry.originWalletName.lowercase(Locale.US).contains(q) ||
                    item.entry.principalAmount.toInt().toString().contains(q)
                matchWallet && matchQuery
            }
            when (explorerSort) {
                "Highest" -> matches.sortedByDescending { it.remainingAmount }
                "Oldest" -> matches.sortedBy { it.entry.timestampMillis }
                else -> matches.sortedByDescending { it.entry.timestampMillis }
            }
        }
    }

    pendingSoftDeleteTx?.let { tx ->
        SoftDeleteTwoStepModal(
            itemLabel = PocketLedgerCalculator.formatCleanTransportTitle(tx),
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
            // 1. Period Segmented Control + Executive Cashflow Hero Card
            item {
                val displayPeriod = if (state.analyticsPeriod == "Q3") "90 Days" else state.analyticsPeriod
                PocketSegmentedControl(
                    options = listOf("This Month", "90 Days", "Year", "All"),
                    selected = displayPeriod,
                    onSelect = onSelectPeriod,
                    testTagPrefix = "analytics_period"
                )
            }

            item {
                val displayPeriod = if (state.analyticsPeriod == "Q3") "90 Days" else state.analyticsPeriod
                val periodTag = if (str.isBangla) str.displayPeriod(displayPeriod) else displayPeriod.uppercase(Locale.US)
                PocketHeroCard(isSavings = false, modifier = Modifier.testTag("analytics_hero_card")) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        PocketHeroHeaderRow(
                            eyebrow = if (str.isBangla) "আয়-ব্যয় বিশ্লেষণ • $periodTag" else "NET CASHFLOW • $periodTag",
                            leadingIcon = Icons.Rounded.BarChart,
                            badgeContent = {
                                Surface(
                                    shape = CircleShape,
                                    color = ext.heroGlass,
                                    border = BorderStroke(1.dp, ext.heroGlassBorder)
                                ) {
                                    Text(
                                        text = if (str.isBangla) "সঞ্চয় হার $savingsRate%" else "$savingsRate% Saved",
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
                            amount = net,
                            masked = masked,
                            isBangla = str.isBangla,
                            color = ext.onHero,
                            signed = true,
                            testTag = "analytics_hero_net_amount"
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PocketHeroStatBlock(
                                label = if (str.isBangla) "আয় (${summary.cashflow.incomeCount})" else "EARNED (${summary.cashflow.incomeCount})",
                                value = "+" + BdtFormatter.formatWhole(totalIn, masked),
                                modifier = Modifier.weight(1f)
                            )
                            PocketHeroStatBlock(
                                label = if (str.isBangla) "ব্যয় (${summary.cashflow.expenseCount})" else "SPENT (${summary.cashflow.expenseCount})",
                                value = "\u2212" + BdtFormatter.formatWhole(totalOut, masked),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Algorithmic Smart Financial Signals
            if (deep.insights.isNotEmpty()) {
                item {
                    PocketCard(cornerRadius = layout.rLg, modifier = Modifier.testTag("analytics_signals_card")) {
                        Text("SMART FINANCIAL SIGNALS", style = type.eyebrow, color = ext.primary)
                        Spacer(Modifier.height(2.dp))
                        Text("Algorithmic Money Flow Pulse", style = type.titleLg, color = ext.text)
                        Spacer(Modifier.height(layout.sp12))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            deep.insights.forEach { sig ->
                                val dotColor = when (sig.tone) {
                                    "positive" -> ext.income
                                    "warning" -> ext.expense
                                    else -> ext.primary
                                }
                                val pillBg = when (sig.tone) {
                                    "positive" -> ext.incomeContainer.copy(alpha = 0.45f)
                                    "warning" -> ext.expenseContainer.copy(alpha = 0.45f)
                                    else -> ext.surface2
                                }
                                Surface(
                                    shape = RoundedCornerShape(layout.rMd),
                                    color = pillBg,
                                    border = BorderStroke(1.dp, ext.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 5.dp)
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = sig.title,
                                                style = type.label.copy(fontWeight = FontWeight.Bold),
                                                color = ext.text
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = formatTakaAnnotated(sig.detail, FontWeight.SemiBold),
                                                style = type.caption,
                                                color = ext.text2
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Financial Health Index Gauge (270-degree Sweep + 3 Structured Metric Strips)
            item {
                PocketCard(cornerRadius = layout.rLg, modifier = Modifier.testTag("analytics_health_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            PocketIconWell(
                                icon = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = ext.income,
                                containerColor = ext.incomeContainer
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("HEALTH INDEX", style = type.eyebrow, color = ext.text3)
                                Text("Financial Health Score", style = type.titleLg, color = ext.text)
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (healthScore >= 60) ext.incomeContainer else ext.surface2,
                            border = BorderStroke(1.dp, if (healthScore >= 60) ext.income.copy(alpha = 0.25f) else ext.outline)
                        ) {
                            Text(
                                text = when {
                                    healthScore == 0 -> "READY"
                                    healthScore >= 75 -> "HEALTHY FLOW"
                                    healthScore >= 45 -> "STEADY FLOW"
                                    else -> "DEFICIT WATCH"
                                },
                                style = type.caption.copy(fontWeight = FontWeight.Bold),
                                color = if (healthScore >= 60) ext.income else ext.text2,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(layout.sp16))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val trackColor = ext.surface2
                        val gaugeColor = when {
                            healthScore >= 70 -> ext.income
                            healthScore >= 40 -> ext.debt
                            else -> ext.primary
                        }
                        Canvas(modifier = Modifier.size(164.dp)) {
                            val stroke = 16.dp.toPx()
                            val inset = stroke / 2f
                            val arcSize = Size(size.width - stroke, size.height - stroke)
                            drawArc(
                                color = trackColor,
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = gaugeColor,
                                startAngle = 135f,
                                sweepAngle = 270f * (healthScore / 100f).coerceIn(0.03f, 1f),
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$healthScore / 100",
                                style = type.headline.copy(fontWeight = FontWeight.Bold),
                                color = ext.text
                            )
                            Text(
                                text = if (!hasScopedTxs) "Awaiting activity"
                                else if (deep.runwayDays != null) "~${deep.runwayDays}d cash runway"
                                else "$savingsRate% Net Retained",
                                style = type.caption,
                                color = ext.text3
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnalyticsMetricStrip(
                            label = "Safe to Spend / Day",
                            subtitle = "For remaining $remainingDaysInMonth days in month",
                            value = "${BdtFormatter.formatWhole(safeToSpendPerDay, masked)}/day",
                            valueColor = ext.primary
                        )
                        val targetSubtitle = if (monthlyEarnTarget > 0.0) {
                            val scopedTarget = when (state.analyticsPeriod) {
                                "90 Days", "Q3" -> monthlyEarnTarget * 3.0
                                "Year" -> monthlyEarnTarget * 12.0
                                else -> monthlyEarnTarget
                            }
                            val rem = (scopedTarget - totalIn).coerceAtLeast(0.0)
                            if (rem <= 0.0) "Target achieved (+${BdtFormatter.formatWhole(totalIn - scopedTarget, masked)})"
                            else "Remaining ${BdtFormatter.formatWhole(rem, masked)} of ${BdtFormatter.formatWhole(scopedTarget, masked)}"
                        } else {
                            "Tap to set monthly earning target"
                        }
                        AnalyticsMetricStrip(
                            label = "Monthly Earning Target",
                            subtitle = targetSubtitle,
                            value = if (earnTargetPct != null) "$earnTargetPct%" else "Set +",
                            valueColor = if ((earnTargetPct ?: 0) >= 100) ext.income else ext.debt,
                            onClick = onOpenEarningTarget,
                            modifier = Modifier.testTag("analytics_earn_target_kpi")
                        )
                        AnalyticsMetricStrip(
                            label = "Net Cash Flow",
                            subtitle = if (net >= 0.0) "Healthy surplus (${summary.cashflow.incomeCount} in • ${summary.cashflow.expenseCount} out)"
                            else "Deficit watch (${summary.cashflow.incomeCount} in • ${summary.cashflow.expenseCount} out)",
                            value = BdtFormatter.formatSignedWhole(net, masked),
                            valueColor = if (net >= 0.0) ext.income else ext.expense
                        )
                    }
                }
            }

            // 4. 2x2 Deep KPI Bento Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(layout.cardGap)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(layout.cardGap)
                    ) {
                        PocketCard(
                            cornerRadius = layout.rLg,
                            contentPadding = PaddingValues(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("analytics_top_earning_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PocketIconWell(
                                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                    contentDescription = null,
                                    tint = ext.income,
                                    containerColor = ext.incomeContainer,
                                    size = 30.dp,
                                    iconSize = 16.dp,
                                    cornerRadius = layout.rSm
                                )
                                Text(
                                    text = "TOP EARNING",
                                    style = type.eyebrow,
                                    color = ext.income,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = topEarningSource?.key ?: "No income yet",
                                style = type.title.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatTakaAnnotated(
                                    if (topEarningSource != null) "+${BdtFormatter.formatWhole(topEarningSource.value, masked)}" else "৳0",
                                    FontWeight.Bold
                                ),
                                style = type.amountMd,
                                color = ext.income,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        PocketCard(
                            cornerRadius = layout.rLg,
                            contentPadding = PaddingValues(14.dp),
                            onClick = {
                                topSpendingPlace?.key?.let { cat ->
                                    explorerCategory = if (explorerCategory.equals(cat, true)) "All" else cat
                                    explorerType = "Spent"
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("analytics_top_spending_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PocketIconWell(
                                    icon = Icons.AutoMirrored.Rounded.TrendingDown,
                                    contentDescription = null,
                                    tint = ext.expense,
                                    containerColor = ext.expenseContainer,
                                    size = 30.dp,
                                    iconSize = 16.dp,
                                    cornerRadius = layout.rSm
                                )
                                Text(
                                    text = "TOP SPENDING",
                                    style = type.eyebrow,
                                    color = ext.expense,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = topSpendingPlace?.key ?: "No expenses yet",
                                style = type.title.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatTakaAnnotated(
                                    if (topSpendingPlace != null) "\u2212${BdtFormatter.formatWhole(topSpendingPlace.value, masked)}" else "৳0",
                                    FontWeight.Bold
                                ),
                                style = type.amountMd,
                                color = ext.expense,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(layout.cardGap)
                    ) {
                        PocketCard(
                            cornerRadius = layout.rLg,
                            contentPadding = PaddingValues(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("SAVINGS RATE", style = type.eyebrow, color = ext.primary)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "$savingsRate%",
                                style = type.amountMd.copy(fontWeight = FontWeight.Bold),
                                color = if (savingsRate > 0) ext.income else ext.text
                            )
                            Text(
                                text = formatTakaAnnotated("Of period income", FontWeight.Medium),
                                style = type.caption,
                                color = ext.text2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        PocketCard(
                            cornerRadius = layout.rLg,
                            contentPadding = PaddingValues(14.dp),
                            onClick = {
                                explorerCategory = "Transport"
                                explorerType = "Spent"
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("DAILY BURN RATE", style = type.eyebrow, color = ext.debt)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = formatTakaAnnotated("${BdtFormatter.formatWhole(deep.dailyBurnRate, masked)}/d", FontWeight.Bold),
                                style = type.amountMd,
                                color = ext.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Commute: ${deep.commute.shareOfSpendPct}% • ${deep.activeSpendDays}d active",
                                style = type.caption,
                                color = ext.text2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 5. Interactive Cash Flow Trajectory (Touch & Drag Wave | Bars + Filter Day)
            item {
                PocketCard(cornerRadius = layout.rLg, modifier = Modifier.testTag("analytics_trajectory_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            PocketIconWell(
                                icon = Icons.AutoMirrored.Rounded.ShowChart,
                                contentDescription = null,
                                tint = ext.primary,
                                containerColor = ext.primaryContainer
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("CASH FLOW TRAJECTORY", style = type.eyebrow, color = ext.text3)
                                Text("Tap or drag chart to inspect", style = type.title, color = ext.text)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline)
                        ) {
                            Row(modifier = Modifier.padding(3.dp)) {
                                listOf("Wave", "Bars").forEach { mode ->
                                    val selected = trajectoryMode == mode
                                    Surface(
                                        shape = RoundedCornerShape(layout.rSm),
                                        color = if (selected) ext.primary else Color.Transparent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(layout.rSm))
                                            .clickable { trajectoryMode = mode }
                                    ) {
                                        Text(
                                            text = mode,
                                            style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (selected) ext.onPrimary else ext.text2,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(layout.sp12))
                    if (deep.dailySeries.isEmpty()) {
                        EmptyInsightBox("Log entries across days to plot continuous cash flow wave & bars.")
                    } else {
                        val safeIdx = selectedDayIndex.coerceIn(0, deep.dailySeries.lastIndex)
                        val activePoint = deep.dailySeries[safeIdx]
                        val isDayFiltered = explorerDateIso == activePoint.isoDate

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
                                Text(
                                    text = activePoint.shortDate,
                                    style = type.title.copy(fontWeight = FontWeight.Bold),
                                    color = ext.text
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatTakaAnnotated("In: +${BdtFormatter.formatWhole(activePoint.earned, masked)}", FontWeight.Bold),
                                        style = type.caption,
                                        color = ext.income
                                    )
                                    Text(
                                        text = formatTakaAnnotated("Out: \u2212${BdtFormatter.formatWhole(activePoint.spent, masked)}", FontWeight.Bold),
                                        style = type.caption,
                                        color = ext.expense
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isDayFiltered) ext.primary else ext.primaryContainer,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                explorerDateIso = if (isDayFiltered) null else activePoint.isoDate
                                            }
                                    ) {
                                        Text(
                                            text = if (isDayFiltered) "Clear" else "Filter Day",
                                            style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (isDayFiltered) ext.onPrimary else ext.onPrimaryContainer,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(layout.sp12))
                        if (trajectoryMode == "Wave") {
                            CashflowWaveChart(
                                series = deep.dailySeries,
                                selectedIndex = safeIdx,
                                onSelectIndex = { idx -> selectedDayIndex = idx },
                                incomeColor = ext.income,
                                expenseColor = ext.expense,
                                gridColor = ext.outline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(152.dp)
                            )
                        } else {
                            val maxVal = deep.dailySeries.maxOfOrNull { maxOf(it.earned, it.spent) }?.coerceAtLeast(1.0) ?: 1.0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(152.dp)
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                val shownBars = deep.dailySeries.takeLast(14)
                                val baseIdx = (deep.dailySeries.size - shownBars.size).coerceAtLeast(0)
                                shownBars.forEachIndexed { localIdx, point ->
                                    val globalIdx = baseIdx + localIdx
                                    val isSel = globalIdx == safeIdx
                                    val inFrac = (point.earned / maxVal).toFloat().coerceIn(0f, 1f)
                                    val outFrac = (point.spent / maxVal).toFloat().coerceIn(0f, 1f)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(layout.rSm))
                                            .background(if (isSel) ext.primaryContainer.copy(alpha = 0.45f) else Color.Transparent)
                                            .clickable { selectedDayIndex = globalIdx }
                                            .padding(horizontal = 2.dp, vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Bottom
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalAlignment = Alignment.Bottom
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight(inFrac.coerceAtLeast(0.05f))
                                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                                    .background(ext.income)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight(outFrac.coerceAtLeast(0.05f))
                                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                                    .background(ext.expense)
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = point.dayOfMonth.toString(),
                                            style = type.caption,
                                            color = if (isSel) ext.primary else ext.text3,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(deep.dailySeries.size) { idx ->
                                val pt = deep.dailySeries[idx]
                                PocketSelectChip(
                                    label = pt.shortDate,
                                    selected = idx == safeIdx,
                                    onClick = { selectedDayIndex = idx }
                                )
                            }
                        }
                    }
                }
            }

            // 6. Spending Category Donut Breakdown (Side-by-Side Structured Layout)
            item {
                PocketCard(cornerRadius = layout.rLg, modifier = Modifier.testTag("analytics_donut_card")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PocketIconWell(
                            icon = Icons.Rounded.PieChart,
                            contentDescription = null,
                            tint = ext.expense,
                            containerColor = ext.expenseContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SPENDING CATEGORY DONUT", style = type.eyebrow, color = ext.text3)
                            Text("Tap any category to filter Activity", style = type.title, color = ext.text)
                        }
                    }

                    Spacer(Modifier.height(layout.sp16))
                    if (deep.allExpenseCategories.isEmpty() || totalOut <= 0.0) {
                        EmptyInsightBox("No expenses recorded in this period.")
                    } else {
                        val donutView: @Composable (Modifier) -> Unit = { boxMod ->
                            Box(
                                modifier = boxMod.size(144.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val ringTrack = ext.surface2
                                Canvas(modifier = Modifier.size(140.dp)) {
                                    val strokeWidth = 22.dp.toPx()
                                    val inset = strokeWidth / 2f
                                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                                    drawArc(
                                        color = ringTrack,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth)
                                    )
                                    var startAngle = -90f
                                    deep.allExpenseCategories.forEachIndexed { idx, entry ->
                                        val sweep = ((entry.value / totalOut) * 360.0).toFloat().coerceAtLeast(2f)
                                        val isDimmed = explorerCategory != "All" && !explorerCategory.equals(entry.key, true)
                                        val baseColor = donutColors[idx % donutColors.size]
                                        drawArc(
                                            color = if (isDimmed) baseColor.copy(alpha = 0.22f) else baseColor,
                                            startAngle = startAngle,
                                            sweepAngle = (sweep - 2f).coerceAtLeast(1.5f),
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = arcSize,
                                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                        )
                                        startAngle += sweep
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("TOTAL SPENT", style = type.caption, color = ext.text3)
                                    Text(
                                        text = formatTakaAnnotated(BdtFormatter.formatWhole(totalOut, masked), FontWeight.Bold),
                                        style = type.title,
                                        color = ext.text
                                    )
                                }
                            }
                        }

                        val legendView: @Composable (Modifier) -> Unit = { colMod ->
                            Column(
                                modifier = colMod,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                deep.allExpenseCategories.forEachIndexed { idx, (cat, sum) ->
                                    val pct = ((sum / totalOut) * 100.0).roundToInt().coerceIn(0, 100)
                                    val dotColor = donutColors[idx % donutColors.size]
                                    val isSel = explorerCategory.equals(cat, ignoreCase = true)
                                    Surface(
                                        shape = RoundedCornerShape(layout.rMd),
                                        color = if (isSel) ext.primaryContainer else ext.surface2,
                                        border = BorderStroke(1.dp, if (isSel) ext.primary else ext.outline),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(layout.rMd))
                                            .clickable {
                                                explorerCategory = if (isSel) "All" else cat
                                                explorerType = "Spent"
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                                                Text(
                                                    text = "$cat ($pct%)",
                                                    style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                                    color = if (isSel) ext.onPrimaryContainer else ext.text,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = formatTakaAnnotated(BdtFormatter.formatWhole(sum, masked), FontWeight.Bold),
                                                style = type.caption.copy(fontWeight = FontWeight.Bold),
                                                color = if (isSel) ext.onPrimaryContainer else ext.text2,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (layout.isSmallPhone) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                donutView(Modifier)
                                legendView(Modifier.fillMaxWidth())
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                donutView(Modifier)
                                legendView(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 7. Algorithmic Money Flow: Where Money Is Now + Channels + Deduplicated Places/Purposes
            item {
                PocketCard(cornerRadius = layout.rLg, modifier = Modifier.testTag("analytics_money_paths_card")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PocketIconWell(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = ext.transfer,
                            containerColor = ext.transferContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("WHERE MONEY LIVES & FLOWS", style = type.eyebrow, color = ext.text3)
                            Text("Wallets, Channels & Specific Purposes", style = type.title, color = ext.text)
                        }
                    }

                    // Block A: Live Wallet Balances ("WHERE YOUR MONEY IS NOW")
                    Spacer(Modifier.height(layout.sp16))
                    Text("WHERE YOUR MONEY IS NOW (LIVE WALLETS)", style = type.eyebrow, color = ext.primary)
                    Spacer(Modifier.height(8.dp))
                    val positiveHoldings = deep.walletHoldings.filter { it.currentBalance > 0.0 }
                    if (positiveHoldings.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(ext.surface2),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            positiveHoldings.forEach { wh ->
                                Box(
                                    modifier = Modifier
                                        .weight(wh.currentBalance.toFloat().coerceAtLeast(1f))
                                        .fillMaxHeight()
                                        .background(resolveWalletAccentColor(wh.walletId))
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        deep.walletHoldings.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { wh ->
                                    val wColor = resolveWalletAccentColor(wh.walletId)
                                    val isSel = explorerWallet.equals(wh.walletId, ignoreCase = true)
                                    Surface(
                                        shape = RoundedCornerShape(layout.rMd),
                                        color = if (isSel) ext.primaryContainer else ext.surface2,
                                        border = BorderStroke(1.dp, if (isSel) ext.primary else ext.outline),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(layout.rMd))
                                            .clickable {
                                                explorerWallet = if (isSel) "All" else wh.walletId
                                            }
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Box(Modifier.size(8.dp).clip(CircleShape).background(wColor))
                                                    Text(
                                                        text = wh.walletName,
                                                        style = type.label.copy(fontWeight = FontWeight.SemiBold),
                                                        color = if (isSel) ext.onPrimaryContainer else ext.text,
                                                        maxLines = 1
                                                    )
                                                }
                                                Text(
                                                    text = "${wh.balanceSharePct}%",
                                                    style = type.caption,
                                                    color = ext.text3
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = formatTakaAnnotated(BdtFormatter.formatWhole(wh.currentBalance, masked), FontWeight.Bold),
                                                style = type.title.copy(fontWeight = FontWeight.Bold),
                                                color = if (wh.currentBalance < 0.0) ext.expense else ext.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = formatTakaAnnotated(
                                                    "+${BdtFormatter.formatWhole(wh.periodInflow, masked)} / \u2212${BdtFormatter.formatWhole(wh.periodOutflow, masked)}",
                                                    FontWeight.Medium
                                                ),
                                                style = type.caption,
                                                color = ext.text3,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    // Block B: Payment & Receiving Channels
                    Spacer(Modifier.height(layout.sp16))
                    HorizontalDivider(color = ext.outline)
                    Spacer(Modifier.height(layout.sp12))
                    Text("MOST MONEY GOING THROUGH (PAYMENT METHODS)", style = type.eyebrow, color = ext.expense)
                    Spacer(Modifier.height(8.dp))
                    val displayOutgoingHoldings = deep.walletHoldings.filter {
                        it.walletId in PocketTaxonomy.coreActiveWalletIds || it.outflowTxCount > 0 || it.periodOutflow > 0.0
                    }
                    if (displayOutgoingHoldings.all { it.outflowTxCount == 0 }) {
                        EmptyInsightBox("No outgoing wallet spend in this period.")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            displayOutgoingHoldings.sortedByDescending { it.periodOutflow }.forEach { wh ->
                                AnalyticsProgressRow(
                                    label = "${wh.walletName} (${wh.outflowTxCount} tx • ${wh.outflowSharePct}%)",
                                    amountText = BdtFormatter.formatWhole(wh.periodOutflow, masked),
                                    amountColor = if (wh.periodOutflow > 0.0) ext.expense else ext.text3,
                                    fraction = (wh.outflowSharePct / 100f).coerceIn(0f, 1f),
                                    barColor = resolveWalletAccentColor(wh.walletId),
                                    onClick = {
                                        explorerWallet = wh.walletId
                                        explorerType = "Spent"
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(layout.sp16))
                    Text("MOST MONEY EARNING THROUGH (RECEIVING ACCOUNTS)", style = type.eyebrow, color = ext.income)
                    Spacer(Modifier.height(8.dp))
                    if (deep.incomingByWallet.isEmpty()) {
                        EmptyInsightBox("No incoming wallet deposits in this period.")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            deep.incomingByWallet.forEach { wf ->
                                AnalyticsProgressRow(
                                    label = "${wf.walletName} (${wf.txCount} tx • ${wf.sharePct}%)",
                                    amountText = "+${BdtFormatter.formatWhole(wf.amount, masked)}",
                                    amountColor = ext.income,
                                    fraction = (wf.sharePct / 100f).coerceIn(0f, 1f),
                                    barColor = resolveWalletAccentColor(wf.walletId),
                                    onClick = {
                                        explorerWallet = wf.walletId
                                        explorerType = "Earned"
                                    }
                                )
                            }
                        }
                    }

                    // Block C: Deduplicated Specific Places, Notes & Purposes (Income + Expense)
                    Spacer(Modifier.height(layout.sp16))
                    HorizontalDivider(color = ext.outline)
                    Spacer(Modifier.height(layout.sp12))
                    Text("TOP SPECIFIC PLACES, NOTES & PURPOSES", style = type.eyebrow, color = ext.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Recurring generic transport entries are merged into one summary; tap any row to inspect",
                        style = type.caption,
                        color = ext.text3
                    )
                    Spacer(Modifier.height(8.dp))
                    if (deep.topPurposes.isEmpty()) {
                        EmptyInsightBox("Add entries with notes or categories to highlight top earning & spending sources.")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            deep.topPurposes.forEach { item ->
                                val amtColor = if (item.isIncome) ext.income else ext.expense
                                val amtText = if (item.isIncome) "+${BdtFormatter.formatWhole(item.amount, masked)}"
                                else "\u2212${BdtFormatter.formatWhole(item.amount, masked)}"
                                Surface(
                                    shape = RoundedCornerShape(layout.rMd),
                                    color = ext.surface2,
                                    border = BorderStroke(1.dp, ext.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(layout.rMd))
                                        .clickable {
                                            if (item.isConsolidatedTransport) {
                                                explorerCategory = "Transport"
                                                explorerType = "Spent"
                                                explorerQuery = ""
                                            } else {
                                                explorerCategory = "All"
                                                explorerType = if (item.isIncome) "Earned" else "Spent"
                                                explorerQuery = item.title
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = type.bodySm.copy(fontWeight = FontWeight.SemiBold),
                                                color = ext.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.subtitle,
                                                style = type.caption,
                                                color = ext.text3,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = formatTakaAnnotated(amtText, FontWeight.Bold),
                                            style = type.title.copy(fontWeight = FontWeight.Bold),
                                            color = amtColor,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 8. Dedicated Transport & Commute Intelligence + Vault & People Strip
            item {
                PocketCard(cornerRadius = layout.rLg, modifier = Modifier.testTag("analytics_sections_overview_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            PocketIconWell(
                                icon = Icons.Rounded.DirectionsBus,
                                contentDescription = null,
                                tint = ext.transitViolet,
                                containerColor = ext.transitViolet.copy(alpha = ext.walletContainerAlpha)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("TRANSPORT & COMMUTE INTELLIGENCE", style = type.eyebrow, color = ext.text3)
                                Text(
                                    text = formatTakaAnnotated(
                                        "\u2212${BdtFormatter.formatWhole(deep.commute.totalSpend, masked)} • ${deep.commute.tripCount} rides",
                                        FontWeight.Bold
                                    ),
                                    style = type.title,
                                    color = ext.text
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = ext.primaryContainer,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onOpenTransportHub)
                        ) {
                            Text(
                                text = "Transit →",
                                style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (deep.commute.modalBreakdown.isEmpty()) {
                        Spacer(Modifier.height(layout.sp12))
                        EmptyInsightBox("No transport trips in this period.")
                    } else {
                        Spacer(Modifier.height(layout.sp12))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnalyticsStatPill(
                                label = "SHARE OF SPEND",
                                value = "${deep.commute.shareOfSpendPct}%",
                                color = ext.transitViolet,
                                modifier = Modifier.weight(1f)
                            )
                            AnalyticsStatPill(
                                label = "AVG FARE / RIDE",
                                value = BdtFormatter.formatWhole(deep.commute.avgFare, masked),
                                color = ext.text,
                                modifier = Modifier.weight(1f)
                            )
                            AnalyticsStatPill(
                                label = "TOP VEHICLE",
                                value = deep.commute.topMode ?: "—",
                                color = ext.primary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            deep.commute.modalBreakdown.forEach { m ->
                                val frac = if (deep.commute.totalSpend > 0.0) {
                                    (m.totalSpend / deep.commute.totalSpend).toFloat().coerceIn(0f, 1f)
                                } else 0f
                                val modeAvg = if (m.rideCount > 0) m.totalSpend / m.rideCount.toDouble() else 0.0
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PocketIconWell(
                                        icon = pocketIconForKey(PocketTaxonomy.iconKeyForTransportMode(m.mode)),
                                        contentDescription = m.mode,
                                        tint = ext.transitViolet,
                                        containerColor = ext.transitViolet.copy(alpha = ext.walletContainerAlpha),
                                        size = 34.dp,
                                        iconSize = 18.dp,
                                        cornerRadius = layout.rSm
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        AnalyticsProgressRow(
                                            label = "${m.mode} (${m.rideCount} rides • avg ${BdtFormatter.formatWhole(modeAvg, masked)})",
                                            amountText = "\u2212${BdtFormatter.formatWhole(m.totalSpend, masked)}",
                                            amountColor = ext.expense,
                                            shareText = "${(frac * 100).roundToInt()}%",
                                            fraction = frac,
                                            barColor = ext.transitViolet,
                                            onClick = {
                                                explorerCategory = "Transport"
                                                explorerType = "Spent"
                                                explorerQuery = m.mode.split(" ").first()
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (deep.commute.topRoutes.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text("TOP NAMED ROUTES", style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = ext.text3)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                deep.commute.topRoutes.forEach { (route, spend) ->
                                    Surface(
                                        shape = CircleShape,
                                        color = ext.surface2,
                                        border = BorderStroke(1.dp, ext.outline),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                explorerCategory = "Transport"
                                                explorerQuery = route
                                            }
                                    ) {
                                        Text(
                                            text = formatTakaAnnotated("$route (${BdtFormatter.formatWhole(spend, masked)})", FontWeight.SemiBold),
                                            style = type.caption,
                                            color = ext.text2,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = ext.outline)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnalyticsStatPill(
                            label = "SAVINGS VAULT",
                            value = BdtFormatter.formatWhole(deep.vaultBalance, masked),
                            color = ext.walletSavings,
                            onClick = onOpenVault,
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsStatPill(
                            label = "OWED TO YOU",
                            value = "+${BdtFormatter.formatWhole(deep.peopleLentRemaining, masked)}",
                            color = ext.income,
                            onClick = { explorerType = "People" },
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsStatPill(
                            label = "YOU OWE",
                            value = "\u2212${BdtFormatter.formatWhole(deep.peopleBorrowedRemaining, masked)}",
                            color = ext.debt,
                            onClick = { explorerType = "People" },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 9. Interactive 7-Day Weekday Spending Rhythm
            item {
                PocketCard(cornerRadius = layout.rLg, modifier = Modifier.testTag("analytics_weekday_rhythm_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("7-DAY WEEKDAY RHYTHM", style = type.eyebrow, color = ext.text3)
                            Text("Tap a weekday to inspect or filter", style = type.title, color = ext.text)
                        }
                        deep.peakWeekday?.let { peak ->
                            Surface(
                                shape = CircleShape,
                                color = ext.expenseContainer
                            ) {
                                Text(
                                    text = "Peak: ${peak.shortLabel}",
                                    style = type.caption.copy(fontWeight = FontWeight.Bold),
                                    color = ext.expense,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(layout.sp16))
                    val maxWeek = deep.weekdaySpend.maxOfOrNull { it.totalSpend }?.coerceAtLeast(1.0) ?: 1.0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(144.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        deep.weekdaySpend.forEach { wd ->
                            val isPeak = deep.peakWeekday?.calendarDayOfWeek == wd.calendarDayOfWeek && wd.totalSpend > 0.0
                            val isInspected = inspectedWeekdayDow == wd.calendarDayOfWeek
                            val frac = (wd.totalSpend / maxWeek).toFloat().coerceIn(0f, 1f)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(layout.rSm))
                                    .background(if (isInspected) ext.primaryContainer.copy(alpha = 0.35f) else Color.Transparent)
                                    .clickable { inspectedWeekdayDow = wd.calendarDayOfWeek }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                if (wd.totalSpend > 0.0) {
                                    Text(
                                        text = if (masked) "••" else "${wd.totalSpend.roundToInt()}",
                                        style = type.caption,
                                        color = if (isPeak) ext.expense else ext.text3,
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(0.7f),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(frac.coerceAtLeast(0.06f))
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(
                                                when {
                                                    wd.totalSpend <= 0.0 -> ext.surface2
                                                    isPeak -> ext.expense
                                                    isInspected -> ext.primary
                                                    else -> ext.primary.copy(alpha = 0.65f)
                                                }
                                            )
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = wd.shortLabel,
                                    style = type.caption.copy(fontWeight = if (isPeak || isInspected) FontWeight.Bold else FontWeight.Medium),
                                    color = if (isPeak) ext.expense else if (isInspected) ext.primary else ext.text2
                                )
                            }
                        }
                    }

                    val activeWd = deep.weekdaySpend.firstOrNull { it.calendarDayOfWeek == inspectedWeekdayDow }
                    if (activeWd != null && activeWd.totalSpend > 0.0) {
                        Spacer(Modifier.height(10.dp))
                        val isWdFiltered = explorerWeekday == activeWd.calendarDayOfWeek
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = formatTakaAnnotated("${activeWd.fullLabel} • ${BdtFormatter.formatWhole(activeWd.totalSpend, masked)}", FontWeight.Bold),
                                        style = type.label.copy(fontWeight = FontWeight.Bold),
                                        color = ext.text
                                    )
                                    Text(
                                        text = "${activeWd.txCount} tx${activeWd.topCategory?.let { " • Top: $it" } ?: ""}",
                                        style = type.caption,
                                        color = ext.text3
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (isWdFiltered) ext.primary else ext.primaryContainer,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            explorerWeekday = if (isWdFiltered) null else activeWd.calendarDayOfWeek
                                            explorerType = "Spent"
                                        }
                                ) {
                                    Text(
                                        text = if (isWdFiltered) "Clear ${activeWd.shortLabel}" else "Filter ${activeWd.shortLabel}",
                                        style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isWdFiltered) ext.onPrimary else ext.onPrimaryContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 10. Upgraded All-in-One Activity & Place Explorer
            item {
                val filteredIn = filteredExplorerTxs.filter { it.type == "income" }.sumOf { abs(it.amount) }
                val filteredOut = filteredExplorerTxs.filter { it.type == "expense" }.sumOf { abs(it.amount) }
                val totalMatches = filteredExplorerTxs.size + filteredExplorerPeople.size
                val hasActiveFilter = explorerQuery.isNotBlank() ||
                    explorerType != "All" ||
                    explorerWallet != "All" ||
                    explorerCategory != "All" ||
                    explorerDateIso != null ||
                    explorerWeekday != null

                PocketCard(cornerRadius = layout.rLg, modifier = Modifier.testTag("analytics_explorer_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ACTIVITY & PLACE EXPLORER", style = type.eyebrow, color = ext.text3)
                            Text(
                                text = "$totalMatches matching items",
                                style = type.titleLg,
                                color = ext.text
                            )
                        }
                        if (hasActiveFilter) {
                            Surface(
                                shape = CircleShape,
                                color = ext.primaryContainer,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        explorerQuery = ""
                                        explorerType = "All"
                                        explorerWallet = "All"
                                        explorerCategory = "All"
                                        explorerDateIso = null
                                        explorerWeekday = null
                                    }
                            ) {
                                Text(
                                    text = "Reset All",
                                    style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                    color = ext.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(layout.sp12))
                    OutlinedTextField(
                        value = explorerQuery,
                        onValueChange = { explorerQuery = it },
                        textStyle = type.body,
                        placeholder = {
                            Text(
                                text = "Search place, note, category, person, or ৳...",
                                style = type.bodySm,
                                color = ext.text3
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ext.text3) },
                        trailingIcon = {
                            if (explorerQuery.isNotEmpty()) {
                                IconButton(onClick = { explorerQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = ext.text2)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(layout.rMd),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ext.surface2,
                            unfocusedContainerColor = ext.surface2,
                            focusedBorderColor = ext.focusRing,
                            unfocusedBorderColor = ext.outlineStrong
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("All", "Earned", "Spent", "Transfer", "People")) { t ->
                            PocketSelectChip(
                                label = t,
                                selected = explorerType == t,
                                onClick = { explorerType = t }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("All" to "All Methods") + PocketTaxonomy.walletIds.map { it to PocketTaxonomy.walletNameForId(it) }) { (id, label) ->
                            PocketSelectChip(
                                label = label,
                                selected = explorerWallet.equals(id, ignoreCase = true),
                                onClick = { explorerWallet = id }
                            )
                        }
                    }

                    if (explorerCategory != "All" || explorerDateIso != null || explorerWeekday != null) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (explorerCategory != "All") {
                                DismissibleFilterChip(label = "Category: $explorerCategory") { explorerCategory = "All" }
                            }
                            if (explorerDateIso != null) {
                                DismissibleFilterChip(label = "Date: $explorerDateIso") { explorerDateIso = null }
                            }
                            if (explorerWeekday != null) {
                                val wdName = deep.weekdaySpend.firstOrNull { it.calendarDayOfWeek == explorerWeekday }?.shortLabel ?: ""
                                DismissibleFilterChip(label = "Day: $wdName") { explorerWeekday = null }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    // Filtered Net Summary & Sort Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatTakaAnnotated("In +${BdtFormatter.formatWhole(filteredIn, masked)} • Out \u2212${BdtFormatter.formatWhole(filteredOut, masked)}", FontWeight.SemiBold),
                            style = type.caption,
                            color = ext.text2,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("Newest", "Highest", "Oldest").forEach { mode ->
                                val sel = explorerSort == mode
                                Surface(
                                    shape = CircleShape,
                                    color = if (sel) ext.primary else ext.surface2,
                                    border = BorderStroke(1.dp, if (sel) ext.primary else ext.outline),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { explorerSort = mode }
                                ) {
                                    Text(
                                        text = if (mode == "Highest") "Highest ৳" else mode,
                                        style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (sel) ext.onPrimary else ext.text2,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(layout.sp12))
                    if (filteredExplorerTxs.isEmpty() && filteredExplorerPeople.isEmpty()) {
                        EmptyInsightBox("No matching activity for current filters.")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            filteredExplorerTxs.forEach { tx ->
                                ExplorerTransactionRow(
                                    tx = tx,
                                    masked = masked,
                                    onEdit = { onEditTransaction(tx) },
                                    onRequestDelete = { pendingSoftDeleteTx = tx }
                                )
                            }
                            filteredExplorerPeople.forEach { item ->
                                ExplorerPeopleRow(
                                    item = item,
                                    masked = masked,
                                    onClick = { onSettlePeopleEntry(item) },
                                    onLongEdit = { onEditPeopleEntry(item) }
                                )
                            }
                        }
                    }
                }
            }

            // 11. Deep AI Advice + Export Report Actions
            item {
                PocketCard(cornerRadius = layout.rLg) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isAiActive) "AI Financial Deep Dive & Export" else "Analytics Export Report",
                            style = type.titleLg,
                            color = ext.text
                        )
                        Text(
                            text = if (isAiActive) {
                                "Ask AI Copilot about hidden cash drains, safe spend per day, or export your full analytics & backup."
                            } else {
                                "Export all POCKET ledger & wallet records cleanly into CSV/JSON for offline review."
                            },
                            style = type.bodySm,
                            color = ext.text2
                        )
                        if (isAiActive) {
                            Button(
                                onClick = onOpenAiCopilot,
                                colors = ButtonDefaults.buttonColors(containerColor = ext.primary, contentColor = ext.onPrimary),
                                shape = RoundedCornerShape(layout.rMd),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 48.dp)
                                    .testTag("analytics_ask_ai_btn")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Ask AI for Insights", style = type.label)
                            }
                        }
                        OutlinedButton(
                            onClick = onExportCsv,
                            shape = RoundedCornerShape(layout.rMd),
                            border = BorderStroke(1.dp, ext.outlineStrong),
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 48.dp)
                                .testTag("analytics_export_csv_btn")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = ext.text, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Export Full CSV", style = type.label, color = ext.text)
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

@Composable
private fun CashflowWaveChart(
    series: List<PocketLedgerCalculator.DailyCashflowPoint>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    incomeColor: Color,
    expenseColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    val maxVal = series.maxOfOrNull { maxOf(it.earned, it.spent) }?.coerceAtLeast(1.0) ?: 1.0
    fun indexFromX(x: Float, width: Float): Int {
        if (series.size <= 1 || width <= 0f) return 0
        val ratio = (x / width).coerceIn(0f, 1f)
        return (ratio * (series.size - 1)).roundToInt().coerceIn(0, series.lastIndex)
    }

    Canvas(
        modifier = modifier
            .pointerInput(series) {
                detectTapGestures { offset ->
                    onSelectIndex(indexFromX(offset.x, size.width.toFloat()))
                }
            }
            .pointerInput(series) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSelectIndex(indexFromX(change.position.x, size.width.toFloat()))
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val topPad = 14f
        val bottomPad = 14f
        val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)

        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            val y = topPad + usableH * frac
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )
        }

        fun pointsFor(extractor: (PocketLedgerCalculator.DailyCashflowPoint) -> Double): List<Offset> {
            return if (series.size == 1) {
                val y = topPad + usableH * (1f - (extractor(series.first()) / maxVal).toFloat().coerceIn(0f, 1f))
                listOf(Offset(w * 0.25f, y), Offset(w * 0.75f, y))
            } else {
                val stepX = w / (series.size - 1).coerceAtLeast(1)
                series.mapIndexed { idx, pt ->
                    val frac = (extractor(pt) / maxVal).toFloat().coerceIn(0f, 1f)
                    Offset(idx * stepX, topPad + usableH * (1f - frac))
                }
            }
        }

        fun drawSmoothLineAndFill(pts: List<Offset>, lineColor: Color) {
            if (pts.size < 2) return
            val linePath = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) {
                    val prev = pts[i - 1]
                    val curr = pts[i]
                    val midX = (prev.x + curr.x) / 2f
                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, h - bottomPad)
                lineTo(pts.first().x, h - bottomPad)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.22f), Color.Transparent),
                    startY = topPad,
                    endY = h - bottomPad
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        val inPts = pointsFor { it.earned }
        val outPts = pointsFor { it.spent }
        drawSmoothLineAndFill(inPts, incomeColor)
        drawSmoothLineAndFill(outPts, expenseColor)

        val clampedIdx = selectedIndex.coerceIn(0, series.lastIndex)
        val selX = if (series.size == 1) w * 0.5f else (w / (series.size - 1)) * clampedIdx
        drawLine(
            color = gridColor,
            start = Offset(selX, topPad),
            end = Offset(selX, h - bottomPad),
            strokeWidth = 1.5.dp.toPx()
        )
        val selInY = if (series.size == 1) inPts.first().y else inPts[clampedIdx].y
        val selOutY = if (series.size == 1) outPts.first().y else outPts[clampedIdx].y
        drawCircle(color = incomeColor, radius = 5.dp.toPx(), center = Offset(selX, selInY))
        drawCircle(color = expenseColor, radius = 5.dp.toPx(), center = Offset(selX, selOutY))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExplorerTransactionRow(
    tx: TransactionEntity,
    masked: Boolean,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val type = PocketThemeTokens.type
    val isIncome = tx.type == "income"
    val isTransfer = tx.type == "transfer"
    val isTransport = tx.category.equals("Transport", ignoreCase = true) && !isTransfer
    val (rowTint, rowBg) = when {
        isIncome -> ext.income to ext.incomeContainer
        isTransfer -> ext.transfer to ext.transferContainer
        else -> ext.expense to ext.expenseContainer
    }
    val walletPath = if (isTransfer && tx.toWalletName.isNotBlank()) "${tx.walletName} → ${tx.toWalletName}" else tx.walletName
    val cleanTitle = PocketLedgerCalculator.formatCleanTransportTitle(tx)
    val extraNote = tx.displayExtraNote()

    Surface(
        shape = RoundedCornerShape(layout.rMd),
        color = ext.surface2,
        border = BorderStroke(1.dp, ext.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(layout.rMd))
            .clickable(onClick = onEdit)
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
                size = 38.dp,
                iconSize = 18.dp,
                cornerRadius = layout.rSm
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = cleanTitle,
                        style = type.title.copy(fontWeight = FontWeight.SemiBold),
                        color = ext.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatTakaAnnotated(
                            if (isTransfer) BdtFormatter.formatWhole(abs(tx.amount), masked)
                            else BdtFormatter.formatSignedExact(tx.amount, masked),
                            FontWeight.Bold
                        ),
                        style = type.label.copy(fontWeight = FontWeight.Bold),
                        color = rowTint,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                if (extraNote.isNotBlank() && !extraNote.equals(cleanTitle, ignoreCase = true)) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = extraNote,
                        style = type.bodySm,
                        color = ext.text2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${tx.category} • $walletPath • ${tx.dateGroupLabel} • ${tx.timeLabel}",
                    style = type.caption,
                    color = ext.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isTransport || tx.isAiGenerated || tx.isVerified) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isTransport) {
                            val mode = PocketTaxonomy.inferTransportMode("${tx.title} ${tx.note}")
                            Surface(shape = CircleShape, color = ext.incomeContainer) {
                                Text(
                                    text = mode,
                                    style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                    color = ext.income,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (tx.isAiGenerated) {
                            Surface(shape = CircleShape, color = ext.primaryContainer) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.onPrimaryContainer, modifier = Modifier.size(11.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("AI", style = type.caption, color = ext.onPrimaryContainer, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                        if (tx.isVerified) {
                            Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = ext.income, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
            IconButton(onClick = onRequestDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = ext.text3, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ExplorerPeopleRow(
    item: PeopleEntryWithHistory,
    masked: Boolean,
    onClick: () -> Unit,
    onLongEdit: () -> Unit
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val type = PocketThemeTokens.type
    val tint = if (item.isLent) ext.income else ext.debt
    val bg = if (item.isLent) ext.incomeContainer else ext.debtContainer
    val statusText = when {
        item.isSettled -> "Cleared"
        item.isPartial -> "Partial"
        else -> "Open"
    }
    val dateLabel = remember(item.entry.timestampMillis) {
        SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
            timeZone = PocketLedgerCalculator.DHAKA_TIME_ZONE
        }.format(Date(item.entry.timestampMillis))
    }

    Surface(
        shape = RoundedCornerShape(layout.rMd),
        color = ext.surface2,
        border = BorderStroke(1.dp, ext.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(layout.rMd))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PocketIconWell(
                icon = Icons.Rounded.People,
                contentDescription = item.entry.personName,
                tint = tint,
                containerColor = bg,
                size = 38.dp,
                iconSize = 18.dp,
                cornerRadius = layout.rSm
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.entry.personName,
                    style = type.title.copy(fontWeight = FontWeight.SemiBold),
                    color = ext.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (item.isLent) "Lent" else "Borrowed"} • ${item.entry.originWalletName} • $dateLabel • $statusText",
                    style = type.caption,
                    color = ext.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatTakaAnnotated(
                        if (item.isLent) "+${BdtFormatter.formatWhole(item.remainingAmount, masked)}"
                        else "\u2212${BdtFormatter.formatWhole(item.remainingAmount, masked)}",
                        FontWeight.Bold
                    ),
                    style = type.label.copy(fontWeight = FontWeight.Bold),
                    color = tint,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "Edit",
                    style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = ext.primary,
                    modifier = Modifier.clickable(onClick = onLongEdit)
                )
            }
        }
    }
}

@Composable
private fun DismissibleFilterChip(label: String, onDismiss: () -> Unit) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    Surface(
        shape = CircleShape,
        color = ext.primaryContainer,
        border = BorderStroke(1.dp, ext.primary),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onDismiss)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                color = ext.onPrimaryContainer,
                maxLines = 1,
                softWrap = false
            )
            Icon(Icons.Rounded.Close, contentDescription = "Clear filter", tint = ext.onPrimaryContainer, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun AnalyticsMetricStrip(
    label: String,
    subtitle: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    Surface(
        shape = RoundedCornerShape(layout.rMd),
        color = ext.surface2,
        border = BorderStroke(1.dp, ext.outline),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(layout.rMd))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = type.label.copy(fontWeight = FontWeight.SemiBold), color = ext.text)
                Text(subtitle, style = type.caption, color = ext.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatTakaAnnotated(value, FontWeight.Bold),
                style = type.title.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun AnalyticsProgressRow(
    label: String,
    amountText: String,
    fraction: Float,
    barColor: Color,
    amountColor: Color = PocketThemeTokens.extended.text2,
    shareText: String? = null,
    onClick: (() -> Unit)? = null
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(vertical = 2.dp) else Modifier),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(barColor))
                Text(
                    text = label,
                    style = type.bodySm.copy(fontWeight = FontWeight.Medium),
                    color = ext.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatTakaAnnotated(
                    if (shareText != null) "$amountText • $shareText" else amountText,
                    FontWeight.SemiBold
                ),
                style = type.label,
                color = amountColor,
                maxLines = 1,
                softWrap = false
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(ext.surface2)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun AnalyticsStatPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    Surface(
        shape = RoundedCornerShape(layout.rMd),
        color = ext.surface2,
        border = BorderStroke(1.dp, ext.outline),
        modifier = modifier
            .clip(RoundedCornerShape(layout.rMd))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = type.caption,
                color = ext.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = formatTakaAnnotated(value, FontWeight.Bold),
                style = type.label.copy(fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyInsightBox(message: String) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    Surface(
        shape = RoundedCornerShape(layout.rMd),
        color = ext.surface2,
        border = BorderStroke(1.dp, ext.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = type.bodySm,
            color = ext.text3,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(14.dp)
        )
    }
}

@Composable
private fun resolveWalletAccentColor(walletId: String): Color {
    val ext = PocketThemeTokens.extended
    return when (walletId.lowercase(Locale.US)) {
        "cash" -> ext.walletCash
        "bkash" -> ext.walletBkash
        "nagad" -> ext.walletNagad
        "bank" -> ext.walletBank
        "savings" -> ext.walletSavings
        else -> ext.walletOthers
    }
}
