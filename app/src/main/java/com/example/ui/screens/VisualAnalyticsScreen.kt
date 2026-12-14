package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdtFormatter
import com.example.data.PocketLedgerCalculator
import com.example.ui.PocketUiState
import com.example.ui.components.FitAmount
import com.example.ui.components.PocketCard
import com.example.ui.components.PocketFooterControls
import com.example.ui.components.PocketHeroCard
import com.example.ui.components.PocketHeroHeaderRow
import com.example.ui.components.PocketHeroStatBlock
import com.example.ui.components.PocketIconWell
import com.example.ui.components.PocketSegmentedControl
import com.example.ui.theme.PocketThemeTokens
import com.example.ui.theme.formatTakaAnnotated
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

@Composable
fun VisualAnalyticsScreen(
    state: PocketUiState,
    onSelectPeriod: (String) -> Unit,
    onOpenEarningTarget: () -> Unit,
    onOpenAiCopilot: () -> Unit,
    onExportCsv: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuickSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    val masked = state.preferences.isPrivacyMasked
    val isAiActive = state.preferences.isAiActiveAndReady

    val analyticsSummary = remember(
        state.transactions,
        state.totalActiveBalance,
        state.preferences.monthlyEarningTarget,
        state.analyticsPeriod
    ) {
        PocketLedgerCalculator.computeAnalyticsSummary(
            transactions = state.transactions,
            coreActiveBalance = state.totalActiveBalance,
            monthlyEarningTarget = state.preferences.monthlyEarningTarget,
            period = state.analyticsPeriod
        )
    }

    val totalIn = analyticsSummary.cashflow.earned
    val totalOut = analyticsSummary.cashflow.spent
    val net = analyticsSummary.cashflow.net
    val savingsRate = analyticsSummary.savingsRatePct
    val remainingDaysInMonth = analyticsSummary.remainingDaysInMonth
    val safeToSpendPerDay = analyticsSummary.safeToSpendPerDay
    val monthlyEarnTarget = state.preferences.monthlyEarningTarget
    val earnTargetPct = analyticsSummary.earnTargetPct
    val healthScore = analyticsSummary.healthScore
    val topEarningSource = analyticsSummary.topEarningCategory
    val topSpendingPlace = analyticsSummary.topSpendingCategory
    val categoryTotals = remember(analyticsSummary) {
        analyticsSummary.cashflow.expenseCategoryTotals.take(6)
    }
    val dayLedger = analyticsSummary.cashflow.dayBuckets
    val hasScopedTxs = (analyticsSummary.cashflow.incomeCount + analyticsSummary.cashflow.expenseCount) > 0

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
            // 1. Period Segmented Toggle (This Month | 90 Days | Year | All)
            item {
                val displayPeriod = if (state.analyticsPeriod == "Q3") "90 Days" else state.analyticsPeriod
                PocketSegmentedControl(
                    options = listOf("This Month", "90 Days", "Year", "All"),
                    selected = displayPeriod,
                    onSelect = onSelectPeriod,
                    testTagPrefix = "analytics_period"
                )
            }

            // 1b. Unified Analytics Hero Card (Phase B — shared HeroCard + FitAmount + responsive eyebrow)
            item {
                val str = PocketThemeTokens.strings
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
                                label = if (str.isBangla) "আয়" else "EARNED",
                                value = "+" + BdtFormatter.formatWhole(totalIn, masked),
                                modifier = Modifier.weight(1f)
                            )
                            PocketHeroStatBlock(
                                label = if (str.isBangla) "ব্যয়" else "SPENT",
                                value = "\u2212" + BdtFormatter.formatWhole(totalOut, masked),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Financial Health Score Gauge + 3 Live KPIs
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
                                Text("FINANCIAL HEALTH", style = type.eyebrow, color = ext.text3)
                                Text("Score & Liquidity Pace", style = type.titleLg, color = ext.text)
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (healthScore >= 60) ext.incomeContainer else ext.surface2
                        ) {
                            Text(
                                text = when {
                                    healthScore == 0 -> "READY"
                                    healthScore >= 75 -> "STRONG"
                                    healthScore >= 45 -> "STEADY"
                                    else -> "WATCH"
                                },
                                style = type.caption.copy(fontWeight = FontWeight.Bold),
                                color = if (healthScore >= 60) ext.income else ext.text3,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(layout.sp16))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        val trackColor = ext.surface2
                        val gaugeColor = when {
                            healthScore >= 70 -> ext.income
                            healthScore >= 40 -> ext.debt
                            else -> ext.primary
                        }
                        Canvas(modifier = Modifier.size(214.dp, 122.dp)) {
                            val stroke = 18.dp.toPx()
                            val arcSize = Size(size.width - stroke, size.width - stroke)
                            val topLeft = Offset(stroke / 2f, stroke / 2f)
                            drawArc(
                                color = trackColor,
                                startAngle = 180f,
                                sweepAngle = 180f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = gaugeColor,
                                startAngle = 180f,
                                sweepAngle = 180f * (healthScore / 100f).coerceIn(0.04f, 1f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            Text(
                                text = "$healthScore",
                                style = type.amount,
                                color = ext.text
                            )
                            Text(
                                text = if (!hasScopedTxs) "Awaiting entries" else "Health Score / 100 • $savingsRate% Net",
                                style = type.caption,
                                color = ext.text3
                            )
                        }
                    }

                    Spacer(Modifier.height(layout.sp12))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnalyticsStatPill(
                            label = "SAFE / DAY",
                            value = BdtFormatter.formatWhole(safeToSpendPerDay, masked),
                            color = ext.primary,
                            modifier = Modifier.weight(1f)
                        )
                        AnalyticsStatPill(
                            label = "EARN TARGET",
                            value = if (earnTargetPct != null) "$earnTargetPct%" else "Set +",
                            color = if ((earnTargetPct ?: 0) >= 100) ext.income else ext.debt,
                            onClick = onOpenEarningTarget,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("analytics_earn_target_kpi")
                        )
                        AnalyticsStatPill(
                            label = "NET FLOW",
                            value = BdtFormatter.formatSignedWhole(net, masked),
                            color = if (net >= 0.0) ext.income else ext.expense,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3. Top Earning Source & Top Spending Place Summary Cards (sign + icon + semantic color)
            item {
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
                                size = 32.dp,
                                iconSize = 18.dp,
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
                            maxLines = 1
                        )
                        val share = if (topEarningSource != null && totalIn > 0.0) ((topEarningSource.value / totalIn) * 100).toInt() else 0
                        Text(
                            text = if (topEarningSource != null) "$share% of period income" else "Log income to track",
                            style = type.caption,
                            color = ext.text3,
                            maxLines = 1
                        )
                    }

                    PocketCard(
                        cornerRadius = layout.rLg,
                        contentPadding = PaddingValues(14.dp),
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
                                size = 32.dp,
                                iconSize = 18.dp,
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
                            text = topSpendingPlace?.key ?: "No spend yet",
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
                            maxLines = 1
                        )
                        val share = if (topSpendingPlace != null && totalOut > 0.0) ((topSpendingPlace.value / totalOut) * 100).toInt() else 0
                        Text(
                            text = if (topSpendingPlace != null) "$share% of period spend" else "Log expenses to track",
                            style = type.caption,
                            color = ext.text3,
                            maxLines = 1
                        )
                    }
                }
            }

            // 4. Category Concentration Breakdown
            item {
                val barColors = listOf(
                    ext.primary,
                    ext.transfer,
                    ext.transitViolet,
                    ext.debt,
                    ext.expense,
                    ext.income
                )
                PocketCard(cornerRadius = layout.rLg) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PocketIconWell(
                            icon = Icons.Rounded.PieChart,
                            contentDescription = null,
                            tint = ext.primary,
                            containerColor = ext.primaryContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("CATEGORY BREAKDOWN", style = type.eyebrow, color = ext.text3)
                            Text("Top Expense Share", style = type.titleLg, color = ext.text)
                        }
                    }

                    Spacer(Modifier.height(layout.sp12))
                    if (categoryTotals.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No expense categories recorded in ${state.analyticsPeriod} yet.",
                                style = type.bodySm,
                                color = ext.text3,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        val maxCat = categoryTotals.first().value.coerceAtLeast(1.0)
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            categoryTotals.forEachIndexed { idx, (cat, amt) ->
                                val share = if (totalOut > 0.0) ((amt / totalOut) * 100).toInt() else 0
                                val barColor = barColors[idx % barColors.size]
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(Modifier.size(8.dp).clip(CircleShape).background(barColor))
                                            Text(
                                                text = "$cat ($share%)",
                                                style = type.bodySm.copy(fontWeight = FontWeight.Medium),
                                                color = ext.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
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
                                                .fillMaxWidth((amt / maxCat).toFloat().coerceIn(0.06f, 1f))
                                                .height(8.dp)
                                                .clip(CircleShape)
                                                .background(barColor)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Dual-Spline Income vs Expense Trajectory
            item {
                PocketCard(cornerRadius = layout.rLg) {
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
                                icon = Icons.Rounded.BarChart,
                                contentDescription = null,
                                tint = ext.primary,
                                containerColor = ext.primaryContainer
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("FLOW TRAJECTORY", style = type.eyebrow, color = ext.text3)
                                Text("Earned vs Spent Curve", style = type.titleLg, color = ext.text)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(ext.income))
                                Spacer(Modifier.width(4.dp))
                                Text("In", style = type.caption, color = ext.text2)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(ext.expense))
                                Spacer(Modifier.width(4.dp))
                                Text("Out", style = type.caption, color = ext.text2)
                            }
                        }
                    }

                    Spacer(Modifier.height(layout.sp12))
                    if (dayLedger.size < 2) {
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                                    contentDescription = null,
                                    tint = ext.text3,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "Log transactions across 2+ days to plot your Earned vs Spent trajectory.",
                                    style = type.bodySm,
                                    color = ext.text3
                                )
                            }
                        }
                    } else {
                        val ordered = dayLedger.reversed()
                        val maxVal = ordered.maxOf { maxOf(it.second, it.third) }.coerceAtLeast(1.0)
                        val inColor = ext.income
                        val outColor = ext.expense
                        val gridColor = ext.outlineStrong
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(136.dp)
                        ) {
                            val padY = 12f
                            val stepX = size.width / (ordered.size - 1)
                            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                            for (i in 0..2) {
                                val y = padY + (size.height - padY * 2) * (i / 2f)
                                drawLine(
                                    color = gridColor.copy(alpha = 0.65f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = dash
                                )
                            }
                            val inPts = ordered.mapIndexed { idx, (_, dIn, _) ->
                                Offset(idx * stepX, size.height - padY - ((dIn / maxVal).toFloat() * (size.height - padY * 2)))
                            }
                            val outPts = ordered.mapIndexed { idx, (_, _, dOut) ->
                                Offset(idx * stepX, size.height - padY - ((dOut / maxVal).toFloat() * (size.height - padY * 2)))
                            }
                            fun smoothPath(pts: List<Offset>): Path = Path().apply {
                                moveTo(pts.first().x, pts.first().y)
                                for (i in 1 until pts.size) {
                                    val prev = pts[i - 1]
                                    val curr = pts[i]
                                    val midX = (prev.x + curr.x) / 2f
                                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                                }
                            }
                            val inPath = smoothPath(inPts)
                            val outPath = smoothPath(outPts)
                            val inFill = Path().apply {
                                addPath(inPath)
                                lineTo(inPts.last().x, size.height)
                                lineTo(inPts.first().x, size.height)
                                close()
                            }
                            val outFill = Path().apply {
                                addPath(outPath)
                                lineTo(outPts.last().x, size.height)
                                lineTo(outPts.first().x, size.height)
                                close()
                            }
                            drawPath(inFill, brush = Brush.verticalGradient(listOf(inColor.copy(alpha = 0.2f), Color.Transparent)))
                            drawPath(outFill, brush = Brush.verticalGradient(listOf(outColor.copy(alpha = 0.16f), Color.Transparent)))
                            drawPath(inPath, color = inColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                            drawPath(outPath, color = outColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                        }
                    }

                    if (isAiActive) {
                        Spacer(Modifier.height(layout.sp12))
                        Button(
                            onClick = onOpenAiCopilot,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.primary,
                                contentColor = ext.onPrimary
                            ),
                            shape = RoundedCornerShape(layout.rLg),
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 52.dp)
                                .testTag("analytics_ask_ai_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = ext.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Ask POCKET AI About These Trends",
                                style = type.label.copy(fontWeight = FontWeight.Bold),
                                color = ext.onPrimary
                            )
                        }
                    }
                }
            }

            // 6. Day-by-Day Summary & UTF-8 BOM CSV Export
            item {
                PocketCard(cornerRadius = layout.rLg) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("DAY-BY-DAY LEDGER", style = type.eyebrow, color = ext.text3)
                        OutlinedButton(
                            onClick = onExportCsv,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, ext.outlineStrong),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .sizeIn(minHeight = 40.dp)
                                .testTag("analytics_export_csv_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = ext.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Download CSV", style = type.label, color = ext.primary)
                        }
                    }
                    Spacer(Modifier.height(layout.sp12))
                    if (dayLedger.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No daily totals yet.",
                                style = type.bodySm,
                                color = ext.text3,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            dayLedger.forEach { (dateLabel, dIn, dOut) ->
                                Surface(
                                    shape = RoundedCornerShape(layout.rMd),
                                    color = ext.surface2,
                                    border = BorderStroke(1.dp, ext.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = dateLabel,
                                            style = type.title.copy(fontWeight = FontWeight.SemiBold),
                                            color = ext.text
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(
                                                text = formatTakaAnnotated("+${BdtFormatter.formatWhole(dIn, masked)}", FontWeight.Bold),
                                                style = type.label.copy(fontWeight = FontWeight.Bold),
                                                color = ext.income
                                            )
                                            Text(
                                                text = formatTakaAnnotated("\u2212${BdtFormatter.formatWhole(dOut, masked)}", FontWeight.Bold),
                                                style = type.label.copy(fontWeight = FontWeight.Bold),
                                                color = ext.expense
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
