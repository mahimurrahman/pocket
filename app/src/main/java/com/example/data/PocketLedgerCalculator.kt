package com.example.data

import com.example.data.local.CommuteLogEntity
import com.example.data.local.PeopleEntryWithHistory
import com.example.data.local.PocketTaxonomy
import com.example.data.local.TransactionEntity
import com.example.data.local.VaultActivityEntity
import com.example.data.local.WalletEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Phase E — Single deterministic source of truth for all POCKET monetary totals,
 * period breakdowns, Health Score, Transport analytics, Vault math, and runtime invariant checks.
 * Uses integer paisa (1 BDT = 100 paisa) internally to eliminate floating-point drift.
 */
object PocketLedgerCalculator {

    val DHAKA_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    fun toPaisa(amount: Double): Long = (amount * 100.0).roundToLong()

    fun fromPaisa(paisa: Long): Double = paisa / 100.0

    data class WalletSummary(
        val walletMap: Map<String, WalletEntity>,
        val coreActiveBalance: Double,
        val savingsBalance: Double,
        val othersBalance: Double,
        val totalPositiveBalance: Double,
        val totalAllWalletsBalance: Double,
        val totalAllWalletsPaisa: Long
    )

    data class PeriodCashflow(
        val earned: Double,
        val spent: Double,
        val net: Double,
        val earnedPaisa: Long,
        val spentPaisa: Long,
        val netPaisa: Long,
        val incomeCount: Int,
        val expenseCount: Int,
        val expenseCategoryTotals: List<Map.Entry<String, Double>>,
        val incomeCategoryTotals: List<Map.Entry<String, Double>>,
        val dayBuckets: List<Triple<String, Double, Double>>
    )

    data class FareBracketStat(
        val label: String,
        val rideCount: Int,
        val totalSpend: Double,
        val sharePct: Int
    )

    data class ModalBreakdownItem(
        val mode: String,
        val totalSpend: Double,
        val rideCount: Int,
        val accentKey: String
    )

    data class TransportMonthSummary(
        val monthYearLabel: String,
        val shortMonthLabel: String,
        val daysInMonth: Int,
        val startDayOffset: Int,
        val monthLogs: List<CommuteLogEntity>,
        val totalMonthlySpend: Double,
        val totalMonthlySpendPaisa: Long,
        val tripCount: Int,
        val avgFare: Double,
        val spendByDay: Map<Int, Double>,
        val peakDayText: String,
        val modalBreakdown: List<ModalBreakdownItem>,
        val fareBrackets: List<FareBracketStat>
    )

    data class VaultSummary(
        val vaultBalance: Double,
        val vaultBalancePaisa: Long,
        val depositedMonth: Double,
        val withdrawnMonth: Double,
        val depositedAllTime: Double,
        val withdrawnAllTime: Double,
        val depositedMonthPaisa: Long,
        val withdrawnMonthPaisa: Long
    )

    data class PeopleSummary(
        val totalLentRemaining: Double,
        val totalBorrowedRemaining: Double,
        val lentNetWalletDeltaPaisa: Long,
        val borrowedNetWalletDeltaPaisa: Long,
        val combinedPeopleWalletEffectPaisa: Long
    )

    data class AnalyticsSummary(
        val cashflow: PeriodCashflow,
        val savingsRatePct: Int,
        val remainingDaysInMonth: Int,
        val safeToSpendPerDay: Double,
        val earnTargetPct: Int?,
        val healthScore: Int,
        val topEarningCategory: Map.Entry<String, Double>?,
        val topSpendingCategory: Map.Entry<String, Double>?
    )

    data class DailyCashflowPoint(
        val isoDate: String,
        val shortDate: String,
        val dayOfMonth: Int,
        val earned: Double,
        val spent: Double,
        val earnedPaisa: Long,
        val spentPaisa: Long
    )

    data class WeekdaySpendPoint(
        val calendarDayOfWeek: Int,
        val shortLabel: String,
        val fullLabel: String,
        val totalSpend: Double,
        val txCount: Int,
        val avgPerTx: Double = 0.0,
        val topCategory: String? = null
    )

    data class WalletFlowBreakdown(
        val walletId: String,
        val walletName: String,
        val amount: Double,
        val txCount: Int,
        val sharePct: Int
    )

    data class WalletHoldingFlow(
        val walletId: String,
        val walletName: String,
        val currentBalance: Double,
        val balanceSharePct: Int,
        val periodInflow: Double,
        val periodOutflow: Double,
        val periodNetFlow: Double,
        val inflowTxCount: Int,
        val outflowTxCount: Int,
        val inflowSharePct: Int,
        val outflowSharePct: Int
    )

    data class FinancialInsightSignal(
        val title: String,
        val detail: String,
        val tone: String // "positive" | "warning" | "neutral"
    )

    data class PurposeFlowItem(
        val title: String,
        val subtitle: String,
        val category: String,
        val amount: Double,
        val txCount: Int,
        val sharePct: Int,
        val isIncome: Boolean,
        val isConsolidatedTransport: Boolean = false
    )

    data class CommuteAnalyticsSlice(
        val totalSpend: Double,
        val shareOfSpendPct: Int,
        val tripCount: Int,
        val avgFare: Double,
        val topMode: String?,
        val modalBreakdown: List<ModalBreakdownItem>,
        val topRoutes: List<Pair<String, Double>> = emptyList()
    )

    data class DeepAnalyticsSnapshot(
        val summary: AnalyticsSummary,
        val scopedTransactions: List<TransactionEntity>,
        val scopedPeopleItems: List<PeopleEntryWithHistory>,
        val dailySeries: List<DailyCashflowPoint>,
        val activeSpendDays: Int,
        val dailyBurnRate: Double,
        val runwayDays: Int?,
        val projectedMonthSpend: Double,
        val commute: CommuteAnalyticsSlice,
        val allExpenseCategories: List<Map.Entry<String, Double>>,
        val weekdaySpend: List<WeekdaySpendPoint>,
        val peakWeekday: WeekdaySpendPoint?,
        val walletHoldings: List<WalletHoldingFlow>,
        val outgoingByWallet: List<WalletFlowBreakdown>,
        val incomingByWallet: List<WalletFlowBreakdown>,
        val topPurposes: List<PurposeFlowItem>,
        val insights: List<FinancialInsightSignal>,
        val vaultBalance: Double,
        val transferCount: Int,
        val transferVolume: Double,
        val peopleLentRemaining: Double,
        val peopleBorrowedRemaining: Double
    )

    data class InvariantCheck(
        val name: String,
        val passed: Boolean,
        val expectedPaisa: Long,
        val actualPaisa: Long,
        val diffPaisa: Long,
        val detail: String
    )

    data class ReconcileReport(
        val passed: Boolean,
        val checks: List<InvariantCheck>,
        val summary: String
    )

    fun computeWalletSummary(wallets: List<WalletEntity>): WalletSummary {
        val walletMap = wallets.associateBy { it.id }
        val coreIds = PocketTaxonomy.coreActiveWalletIds.toSet()
        val corePaisa = wallets.filter { it.id in coreIds }.sumOf { toPaisa(it.balance) }
        val savingsPaisa = toPaisa(walletMap["savings"]?.balance ?: 0.0)
        val othersPaisa = toPaisa(walletMap["others"]?.balance ?: 0.0)
        val totalAllPaisa = wallets.sumOf { toPaisa(it.balance) }
        val totalPositivePaisa = wallets.filter { it.balance > 0.0 }.sumOf { toPaisa(it.balance) }
        return WalletSummary(
            walletMap = walletMap,
            coreActiveBalance = fromPaisa(corePaisa),
            savingsBalance = fromPaisa(savingsPaisa),
            othersBalance = fromPaisa(othersPaisa),
            totalPositiveBalance = fromPaisa(totalPositivePaisa),
            totalAllWalletsBalance = fromPaisa(totalAllPaisa),
            totalAllWalletsPaisa = totalAllPaisa
        )
    }

    fun periodWindowBounds(
        period: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<Long, Long>? {
        val cal = Calendar.getInstance(DHAKA_TIME_ZONE).apply { timeInMillis = nowMillis }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        return when (period) {
            "Day" -> cal.timeInMillis to nowMillis
            "Week" -> {
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.timeInMillis to nowMillis
            }
            "This Month", "Month" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.timeInMillis to nowMillis
            }
            "90 Days", "Q3" -> {
                cal.add(Calendar.DAY_OF_YEAR, -89)
                cal.timeInMillis to nowMillis
            }
            "Year" -> {
                cal.set(Calendar.DAY_OF_YEAR, 1)
                cal.timeInMillis to nowMillis
            }
            else -> null // "All"
        }
    }

    /**
     * Invariant 1 core formula:
     * Net == Σ income − Σ expense (transfers and deleted items are NEVER counted in income or expense).
     */
    fun computeCashflow(
        transactions: List<TransactionEntity>,
        period: String = "All",
        nowMillis: Long = System.currentTimeMillis()
    ): PeriodCashflow {
        val bounds = periodWindowBounds(period, nowMillis)
        val activeNonTransfers = transactions.filter { tx ->
            !tx.isDeleted &&
                tx.type != "transfer" &&
                (bounds == null || (tx.timestampMillis >= bounds.first && tx.timestampMillis <= nowMillis))
        }

        val incomes = activeNonTransfers.filter { it.type == "income" }
        val expenses = activeNonTransfers.filter { it.type == "expense" }

        val earnedPaisa = incomes.sumOf { abs(toPaisa(it.amount)) }
        val spentPaisa = expenses.sumOf { abs(toPaisa(it.amount)) }
        val netPaisa = earnedPaisa - spentPaisa

        val expenseCatTotals = expenses
            .groupBy { it.category }
            .mapValues { (_, list) -> fromPaisa(list.sumOf { abs(toPaisa(it.amount)) }) }
            .entries
            .sortedByDescending { it.value }

        val incomeCatTotals = incomes
            .groupBy { it.category }
            .mapValues { (_, list) -> fromPaisa(list.sumOf { abs(toPaisa(it.amount)) }) }
            .entries
            .sortedByDescending { it.value }

        val dayBuckets = activeNonTransfers
            .groupBy { it.dateGroupLabel }
            .entries
            .take(7)
            .map { (label, txs) ->
                val dayIn = fromPaisa(txs.filter { it.type == "income" }.sumOf { abs(toPaisa(it.amount)) })
                val dayOut = fromPaisa(txs.filter { it.type == "expense" }.sumOf { abs(toPaisa(it.amount)) })
                Triple(label, dayIn, dayOut)
            }

        return PeriodCashflow(
            earned = fromPaisa(earnedPaisa),
            spent = fromPaisa(spentPaisa),
            net = fromPaisa(netPaisa),
            earnedPaisa = earnedPaisa,
            spentPaisa = spentPaisa,
            netPaisa = netPaisa,
            incomeCount = incomes.size,
            expenseCount = expenses.size,
            expenseCategoryTotals = expenseCatTotals,
            incomeCategoryTotals = incomeCatTotals,
            dayBuckets = dayBuckets
        )
    }

    /**
     * Invariant 3 single source of truth:
     * Canonical Transport monthly total == Σ active expenses where category == "Transport".
     * Uses linked CommuteLogEntity rows for vehicle/fare-bracket breakdowns and ৳0 On Foot counts.
     */
    fun computeTransportMonthSummary(
        transactions: List<TransactionEntity>,
        commuteLogs: List<CommuteLogEntity>,
        year: Int,
        monthIndex: Int,
        masked: Boolean = false
    ): TransportMonthSummary {
        val calMeta = Calendar.getInstance(DHAKA_TIME_ZONE).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthIndex)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val monthYearLabel = SimpleDateFormat("MMM yyyy", Locale.US).apply {
            timeZone = DHAKA_TIME_ZONE
        }.format(calMeta.time)
        val shortMonthLabel = SimpleDateFormat("MMM", Locale.US).apply {
            timeZone = DHAKA_TIME_ZONE
        }.format(calMeta.time)
        val daysInMonth = calMeta.getActualMaximum(Calendar.DAY_OF_MONTH)
        val startOffset = calMeta.get(Calendar.DAY_OF_WEEK) - 1

        val activeLogs = commuteLogs.filter { !it.isDeleted && it.year == year && it.monthIndex == monthIndex }
        val activeTransportTxs = transactions.filter {
            !it.isDeleted &&
                it.type == "expense" &&
                it.category.equals("Transport", ignoreCase = true) &&
                it.year == year &&
                it.monthIndex == monthIndex
        }

        // Canonical Invariant 3 monetary sum from Transport expense transactions when present;
        // if an unlinked ৳0 On Foot log exists, total remains exact.
        val txPaisa = activeTransportTxs.sumOf { abs(toPaisa(it.amount)) }
        val logPaisa = activeLogs.sumOf { abs(toPaisa(it.fare)) }
        val canonicalTotalPaisa = if (activeTransportTxs.isNotEmpty() || activeLogs.isEmpty()) txPaisa else logPaisa
        val totalMonthlySpend = fromPaisa(canonicalTotalPaisa)
        val tripCount = maxOf(activeLogs.size, activeTransportTxs.size)
        val avgFare = if (tripCount > 0) totalMonthlySpend / tripCount else 0.0

        val accentLookup = mapOf(
            "Rickshaw" to "income",
            "Bus" to "primary",
            "Metro" to "transfer",
            "CNG / Auto" to "debt",
            "Leguna" to "violet",
            "Ride / Bike" to "expense",
            "On Foot" to "neutral"
        )

        // Include any unlinked Transport expenses in daily & modal breakdowns seamlessly
        val linkedTxIds = activeLogs.mapNotNull { it.linkedTransactionId.takeIf { id -> id > 0L } }.toSet()
        val unlinkedTransportTxs = activeTransportTxs.filter { it.id !in linkedTxIds }

        val effectiveLogs = activeLogs + unlinkedTransportTxs.map { tx ->
            val mode = PocketTaxonomy.inferTransportMode("${tx.title} ${tx.note}")
            CommuteLogEntity(
                id = -tx.id,
                mode = mode,
                fare = abs(tx.amount),
                routeNote = tx.title,
                iconKey = PocketTaxonomy.iconKeyForTransportMode(mode),
                walletId = tx.walletId,
                walletName = tx.walletName,
                dayOfMonth = tx.dayOfMonth,
                monthIndex = tx.monthIndex,
                year = tx.year,
                timeLabel = tx.timeLabel,
                linkedTransactionId = tx.id,
                timestampMillis = tx.timestampMillis
            )
        }

        val spendByDay = mutableMapOf<Int, Double>()
        val cal = Calendar.getInstance(DHAKA_TIME_ZONE)
        effectiveLogs.forEach { log ->
            cal.timeInMillis = log.timestampMillis
            val day = cal.get(Calendar.DAY_OF_MONTH)
            spendByDay[day] = (spendByDay[day] ?: 0.0) + abs(log.fare)
        }
        val peakEntry = spendByDay.maxByOrNull { it.value }
        val peakDayText = if (peakEntry != null && peakEntry.value > 0.0) {
            "${peakEntry.key.toString().padStart(2, '0')} $shortMonthLabel (${BdtFormatter.formatWhole(peakEntry.value, masked)})"
        } else "—"

        val modalBreakdown = effectiveLogs
            .groupBy { it.mode }
            .entries
            .map { (mode, list) ->
                ModalBreakdownItem(
                    mode = mode,
                    totalSpend = fromPaisa(list.sumOf { abs(toPaisa(it.fare)) }),
                    rideCount = list.size,
                    accentKey = accentLookup[mode] ?: "primary"
                )
            }
            .sortedByDescending { it.totalSpend }

        val paid = effectiveLogs.filter { it.fare > 0.0 }
        val totalPaidCount = paid.size.coerceAtLeast(1)
        fun bracket(label: String, pred: (Double) -> Boolean): FareBracketStat {
            val matched = paid.filter { pred(it.fare) }
            val sum = fromPaisa(matched.sumOf { abs(toPaisa(it.fare)) })
            val pct = if (paid.isEmpty()) 0 else ((matched.size * 100.0) / totalPaidCount).toInt()
            return FareBracketStat(label, matched.size, sum, pct)
        }
        val brackets = listOf(
            bracket("৳1 – ৳20") { it in 1.0..20.0 },
            bracket("৳21 – ৳50") { it > 20.0 && it <= 50.0 },
            bracket("৳51 – ৳100") { it > 50.0 && it <= 100.0 },
            bracket("৳100+") { it > 100.0 }
        )

        return TransportMonthSummary(
            monthYearLabel = monthYearLabel,
            shortMonthLabel = shortMonthLabel,
            daysInMonth = daysInMonth,
            startDayOffset = startOffset,
            monthLogs = effectiveLogs.sortedWith(
                compareByDescending<CommuteLogEntity> { it.timestampMillis }.thenByDescending { it.id }
            ),
            totalMonthlySpend = totalMonthlySpend,
            totalMonthlySpendPaisa = canonicalTotalPaisa,
            tripCount = effectiveLogs.size,
            avgFare = avgFare,
            spendByDay = spendByDay,
            peakDayText = peakDayText,
            modalBreakdown = modalBreakdown,
            fareBrackets = brackets
        )
    }

    /**
     * Invariant 4 summary: Vault flows from active VaultActivityEntity + Savings wallet principal.
     */
    fun computeVaultSummary(
        vaultActivities: List<VaultActivityEntity>,
        savingsWalletBalance: Double,
        year: Int = Calendar.getInstance(DHAKA_TIME_ZONE).get(Calendar.YEAR),
        monthIndex: Int = Calendar.getInstance(DHAKA_TIME_ZONE).get(Calendar.MONTH)
    ): VaultSummary {
        val active = vaultActivities.filter { !it.isDeleted }
        val monthItems = active.filter { act ->
            val cal = Calendar.getInstance(DHAKA_TIME_ZONE).apply { timeInMillis = act.timestampMillis }
            cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == monthIndex
        }
        val depMonthPaisa = monthItems.filter { it.amount > 0.0 }.sumOf { toPaisa(it.amount) }
        val witMonthPaisa = monthItems.filter { it.amount < 0.0 }.sumOf { abs(toPaisa(it.amount)) }
        val depAllPaisa = active.filter { it.amount > 0.0 }.sumOf { toPaisa(it.amount) }
        val witAllPaisa = active.filter { it.amount < 0.0 }.sumOf { abs(toPaisa(it.amount)) }
        val balPaisa = toPaisa(savingsWalletBalance)

        return VaultSummary(
            vaultBalance = fromPaisa(balPaisa),
            vaultBalancePaisa = balPaisa,
            depositedMonth = fromPaisa(depMonthPaisa),
            withdrawnMonth = fromPaisa(witMonthPaisa),
            depositedAllTime = fromPaisa(depAllPaisa),
            withdrawnAllTime = fromPaisa(witAllPaisa),
            depositedMonthPaisa = depMonthPaisa,
            withdrawnMonthPaisa = witMonthPaisa
        )
    }

    fun computePeopleSummary(items: List<PeopleEntryWithHistory>): PeopleSummary {
        val active = items.filter { !it.entry.isDeleted }
        val totalLentRemPaisa = active.filter { it.isLent }.sumOf { toPaisa(it.remainingAmount) }
        val totalBorrowedRemPaisa = active.filter { !it.isLent }.sumOf { toPaisa(it.remainingAmount) }

        var lentEffectPaisa = 0L
        var borrowedEffectPaisa = 0L
        active.forEach { item ->
            val e = item.entry
            val repaidPaisa = item.repayments.sumOf { toPaisa(it.amount) }
            val principalPaisa = toPaisa(e.principalAmount)
            if (e.entryType == "lent") {
                if (e.adjustOriginWallet) lentEffectPaisa -= principalPaisa
                lentEffectPaisa += repaidPaisa
            } else {
                if (e.adjustOriginWallet) borrowedEffectPaisa += principalPaisa
                borrowedEffectPaisa -= repaidPaisa
            }
        }
        return PeopleSummary(
            totalLentRemaining = fromPaisa(totalLentRemPaisa),
            totalBorrowedRemaining = fromPaisa(totalBorrowedRemPaisa),
            lentNetWalletDeltaPaisa = lentEffectPaisa,
            borrowedNetWalletDeltaPaisa = borrowedEffectPaisa,
            combinedPeopleWalletEffectPaisa = lentEffectPaisa + borrowedEffectPaisa
        )
    }

    fun computeAnalyticsSummary(
        transactions: List<TransactionEntity>,
        coreActiveBalance: Double,
        monthlyEarningTarget: Double,
        period: String,
        nowMillis: Long = System.currentTimeMillis()
    ): AnalyticsSummary {
        val cashflow = computeCashflow(transactions, period, nowMillis)
        val savingsRatePct = if (cashflow.earnedPaisa > 0L) {
            ((cashflow.netPaisa.toDouble() / cashflow.earnedPaisa.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        } else 0

        val cal = Calendar.getInstance(DHAKA_TIME_ZONE).apply { timeInMillis = nowMillis }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val remainingDays = (maxDay - today + 1).coerceAtLeast(1)
        val safePerDay = coreActiveBalance.coerceAtLeast(0.0) / remainingDays

        val scopedEarnTarget = when (period) {
            "90 Days", "Q3" -> monthlyEarningTarget * 3.0
            "Year" -> monthlyEarningTarget * 12.0
            else -> monthlyEarningTarget
        }
        val earnTargetPct = if (scopedEarnTarget > 0.0) {
            ((cashflow.earned / scopedEarnTarget) * 100.0).toInt().coerceIn(0, 999)
        } else null

        val healthScore = if (cashflow.incomeCount + cashflow.expenseCount == 0 && coreActiveBalance <= 0.0) {
            0
        } else {
            val baseRate = (savingsRatePct * 0.65).toInt().coerceIn(0, 65)
            val liquidityPts = if (coreActiveBalance > 0.0) 20 else 5
            val earnPts = when {
                earnTargetPct == null -> if (cashflow.earnedPaisa > 0L) 15 else 0
                earnTargetPct >= 100 -> 15
                else -> ((earnTargetPct / 100.0) * 15.0).toInt()
            }
            (baseRate + liquidityPts + earnPts).coerceIn(0, 100)
        }

        return AnalyticsSummary(
            cashflow = cashflow,
            savingsRatePct = savingsRatePct,
            remainingDaysInMonth = remainingDays,
            safeToSpendPerDay = safePerDay,
            earnTargetPct = earnTargetPct,
            healthScore = healthScore,
            topEarningCategory = cashflow.incomeCategoryTotals.firstOrNull(),
            topSpendingCategory = cashflow.expenseCategoryTotals.firstOrNull()
        )
    }

    private val genericTransportPhrases = setOf(
        "transport", "transportation", "commute", "fare", "ride", "trip",
        "rickshaw", "rickshaw trip", "rickshaw commute", "rickshaw ride", "rickshaw fare",
        "bus", "bus trip", "bus commute", "bus ride", "bus fare",
        "metro", "metro trip", "metro commute", "metro rail",
        "cng", "cng trip", "cng commute", "cng auto", "cng auto trip", "cng auto commute",
        "auto", "auto trip", "leguna", "leguna trip", "leguna commute",
        "bike", "bike trip", "ride bike", "ride bike commute", "ride bike trip",
        "on foot", "on foot walk", "on foot commute", "walk"
    )

    fun isGenericTransportLabel(rawTitle: String, category: String): Boolean {
        if (!category.equals("Transport", ignoreCase = true)) return false
        val normalized = rawTitle
            .trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return normalized.isEmpty() || normalized in genericTransportPhrases
    }

    fun formatCleanTransportTitle(tx: TransactionEntity): String {
        val raw = tx.displayPrimaryTitle()
        if (tx.category.equals("Transport", ignoreCase = true) && isGenericTransportLabel(raw, tx.category)) {
            val mode = PocketTaxonomy.inferTransportMode("${tx.title} ${tx.note}")
            return if (mode == "On Foot") "On Foot Walk" else "$mode Ride"
        }
        return raw
    }

    fun computeDeepAnalytics(
        transactions: List<TransactionEntity>,
        commuteLogs: List<CommuteLogEntity>,
        peopleItems: List<PeopleEntryWithHistory>,
        wallets: List<WalletEntity>,
        coreActiveBalance: Double,
        monthlyEarningTarget: Double,
        period: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DeepAnalyticsSnapshot {
        val summary = computeAnalyticsSummary(
            transactions = transactions,
            coreActiveBalance = coreActiveBalance,
            monthlyEarningTarget = monthlyEarningTarget,
            period = period,
            nowMillis = nowMillis
        )
        val bounds = periodWindowBounds(period, nowMillis)
        val scopedTxs = transactions.filter { tx ->
            !tx.isDeleted &&
                (bounds == null || (tx.timestampMillis >= bounds.first && tx.timestampMillis <= nowMillis))
        }.sortedWith(compareByDescending<TransactionEntity> { it.timestampMillis }.thenByDescending { it.id })

        val nonTransfers = scopedTxs.filter { it.type != "transfer" }
        val incomes = nonTransfers.filter { it.type == "income" }
        val expenses = nonTransfers.filter { it.type == "expense" }
        val transfers = scopedTxs.filter { it.type == "transfer" }

        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = DHAKA_TIME_ZONE }
        val shortFmt = SimpleDateFormat("dd MMM", Locale.US).apply { timeZone = DHAKA_TIME_ZONE }
        val dayCal = Calendar.getInstance(DHAKA_TIME_ZONE)

        val groupedByIso = nonTransfers.groupBy { isoFmt.format(Date(it.timestampMillis)) }
        val sortedIsoKeys = groupedByIso.keys.sorted()
        val dailySeries = if (sortedIsoKeys.isEmpty()) {
            emptyList()
        } else if (sortedIsoKeys.size == 1) {
            val isoDate = sortedIsoKeys.first()
            val dayTxs = groupedByIso[isoDate].orEmpty()
            val sampleTs = dayTxs.first().timestampMillis
            dayCal.timeInMillis = sampleTs
            val inPaisa = dayTxs.filter { it.type == "income" }.sumOf { abs(toPaisa(it.amount)) }
            val outPaisa = dayTxs.filter { it.type == "expense" }.sumOf { abs(toPaisa(it.amount)) }
            listOf(
                DailyCashflowPoint(
                    isoDate = isoDate,
                    shortDate = shortFmt.format(Date(sampleTs)),
                    dayOfMonth = dayCal.get(Calendar.DAY_OF_MONTH),
                    earned = fromPaisa(inPaisa),
                    spent = fromPaisa(outPaisa),
                    earnedPaisa = inPaisa,
                    spentPaisa = outPaisa
                )
            )
        } else {
            val firstDate = runCatching { isoFmt.parse(sortedIsoKeys.first()) }.getOrNull()
            val lastDate = runCatching { isoFmt.parse(sortedIsoKeys.last()) }.getOrNull()
            val spanDays = if (firstDate != null && lastDate != null) {
                ((lastDate.time - firstDate.time) / 86_400_000L).toInt()
            } else Int.MAX_VALUE
            if (firstDate != null && spanDays in 1..31) {
                val fillCal = Calendar.getInstance(DHAKA_TIME_ZONE).apply { time = firstDate }
                (0..spanDays).map {
                    val curIso = isoFmt.format(fillCal.time)
                    val dayTxs = groupedByIso[curIso].orEmpty()
                    val inPaisa = dayTxs.filter { it.type == "income" }.sumOf { abs(toPaisa(it.amount)) }
                    val outPaisa = dayTxs.filter { it.type == "expense" }.sumOf { abs(toPaisa(it.amount)) }
                    val point = DailyCashflowPoint(
                        isoDate = curIso,
                        shortDate = shortFmt.format(fillCal.time),
                        dayOfMonth = fillCal.get(Calendar.DAY_OF_MONTH),
                        earned = fromPaisa(inPaisa),
                        spent = fromPaisa(outPaisa),
                        earnedPaisa = inPaisa,
                        spentPaisa = outPaisa
                    )
                    fillCal.add(Calendar.DAY_OF_MONTH, 1)
                    point
                }
            } else {
                sortedIsoKeys.map { isoDate ->
                    val dayTxs = groupedByIso[isoDate].orEmpty()
                    val sampleTs = dayTxs.first().timestampMillis
                    dayCal.timeInMillis = sampleTs
                    val inPaisa = dayTxs.filter { it.type == "income" }.sumOf { abs(toPaisa(it.amount)) }
                    val outPaisa = dayTxs.filter { it.type == "expense" }.sumOf { abs(toPaisa(it.amount)) }
                    DailyCashflowPoint(
                        isoDate = isoDate,
                        shortDate = shortFmt.format(Date(sampleTs)),
                        dayOfMonth = dayCal.get(Calendar.DAY_OF_MONTH),
                        earned = fromPaisa(inPaisa),
                        spent = fromPaisa(outPaisa),
                        earnedPaisa = inPaisa,
                        spentPaisa = outPaisa
                    )
                }
            }
        }

        val activeSpendDays = expenses.map { isoFmt.format(Date(it.timestampMillis)) }.distinct().size
        val dailyBurnRate = if (activeSpendDays > 0 && summary.cashflow.spentPaisa > 0L) {
            summary.cashflow.spent / activeSpendDays.toDouble()
        } else 0.0
        val runwayDays = if (dailyBurnRate > 0.0 && coreActiveBalance > 0.0) {
            (coreActiveBalance / dailyBurnRate).toInt().coerceAtLeast(1)
        } else null
        dayCal.timeInMillis = nowMillis
        val daysInCurrentMonth = dayCal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val projectedMonthSpend = if (dailyBurnRate > 0.0) dailyBurnRate * daysInCurrentMonth.toDouble() else 0.0

        // Transport / Commute scoped breakdown (reconciles linked CommuteLogEntity + unlinked Transport expenses)
        val scopedLogs = commuteLogs.filter { log ->
            !log.isDeleted &&
                (bounds == null || (log.timestampMillis >= bounds.first && log.timestampMillis <= nowMillis))
        }
        val scopedTransportTxs = expenses.filter { it.category.equals("Transport", ignoreCase = true) }
        val linkedTxIds = scopedLogs.mapNotNull { it.linkedTransactionId.takeIf { id -> id > 0L } }.toSet()
        val unlinkedTransportTxs = scopedTransportTxs.filter { it.id !in linkedTxIds }
        val effectiveTransportLogs = scopedLogs + unlinkedTransportTxs.map { tx ->
            val mode = PocketTaxonomy.inferTransportMode("${tx.title} ${tx.note}")
            CommuteLogEntity(
                id = -tx.id,
                mode = mode,
                fare = abs(tx.amount),
                routeNote = tx.displayPrimaryTitle(),
                iconKey = PocketTaxonomy.iconKeyForTransportMode(mode),
                walletId = tx.walletId,
                walletName = tx.walletName,
                dayOfMonth = tx.dayOfMonth,
                monthIndex = tx.monthIndex,
                year = tx.year,
                timeLabel = tx.timeLabel,
                linkedTransactionId = tx.id,
                timestampMillis = tx.timestampMillis
            )
        }
        val transportTxPaisa = scopedTransportTxs.sumOf { abs(toPaisa(it.amount)) }
        val transportLogPaisa = effectiveTransportLogs.sumOf { abs(toPaisa(it.fare)) }
        val canonicalTransportPaisa = if (scopedTransportTxs.isNotEmpty() || effectiveTransportLogs.isEmpty()) transportTxPaisa else transportLogPaisa
        val commuteSpend = fromPaisa(canonicalTransportPaisa)
        val commuteSharePct = if (summary.cashflow.spentPaisa > 0L) {
            ((canonicalTransportPaisa * 100.0) / summary.cashflow.spentPaisa.toDouble()).roundToInt().coerceIn(0, 100)
        } else 0
        val commuteAccentLookup = mapOf(
            "Rickshaw" to "income",
            "Bus" to "primary",
            "Metro" to "transfer",
            "CNG / Auto" to "debt",
            "Leguna" to "violet",
            "Ride / Bike" to "expense",
            "On Foot" to "neutral"
        )
        val commuteModalBreakdown = effectiveTransportLogs
            .groupBy { it.mode }
            .entries
            .map { (mode, list) ->
                ModalBreakdownItem(
                    mode = mode,
                    totalSpend = fromPaisa(list.sumOf { abs(toPaisa(it.fare)) }),
                    rideCount = list.size,
                    accentKey = commuteAccentLookup[mode] ?: "primary"
                )
            }
            .sortedByDescending { it.totalSpend }
        val topNamedRoutes = effectiveTransportLogs
            .filter { !isGenericTransportLabel(it.routeNote, "Transport") }
            .groupBy { it.routeNote.trim().lowercase(Locale.US) }
            .values
            .map { list ->
                list.first().routeNote.trim() to fromPaisa(list.sumOf { abs(toPaisa(it.fare)) })
            }
            .sortedByDescending { it.second }
            .take(4)
        val commuteSlice = CommuteAnalyticsSlice(
            totalSpend = commuteSpend,
            shareOfSpendPct = commuteSharePct,
            tripCount = maxOf(effectiveTransportLogs.size, scopedTransportTxs.size),
            avgFare = if (effectiveTransportLogs.isNotEmpty()) commuteSpend / effectiveTransportLogs.size else 0.0,
            topMode = commuteModalBreakdown.firstOrNull()?.mode,
            modalBreakdown = commuteModalBreakdown,
            topRoutes = topNamedRoutes
        )

        // 7-day weekday rhythm (Sun -> Sat)
        val weekdayMeta = listOf(
            Triple(Calendar.SUNDAY, "Sun", "Sunday"),
            Triple(Calendar.MONDAY, "Mon", "Monday"),
            Triple(Calendar.TUESDAY, "Tue", "Tuesday"),
            Triple(Calendar.WEDNESDAY, "Wed", "Wednesday"),
            Triple(Calendar.THURSDAY, "Thu", "Thursday"),
            Triple(Calendar.FRIDAY, "Fri", "Friday"),
            Triple(Calendar.SATURDAY, "Sat", "Saturday")
        )
        val expensesByDow = expenses.groupBy { tx ->
            dayCal.timeInMillis = tx.timestampMillis
            dayCal.get(Calendar.DAY_OF_WEEK)
        }
        val weekdaySpend = weekdayMeta.map { (dow, shortLbl, fullLbl) ->
            val list = expensesByDow[dow].orEmpty()
            val totalDay = fromPaisa(list.sumOf { abs(toPaisa(it.amount)) })
            val topCat = list
                .groupBy { it.category }
                .maxByOrNull { (_, catList) -> catList.sumOf { abs(toPaisa(it.amount)) } }
                ?.key
            WeekdaySpendPoint(
                calendarDayOfWeek = dow,
                shortLabel = shortLbl,
                fullLabel = fullLbl,
                totalSpend = totalDay,
                txCount = list.size,
                avgPerTx = if (list.isNotEmpty()) totalDay / list.size.toDouble() else 0.0,
                topCategory = topCat
            )
        }
        val peakWeekday = weekdaySpend.filter { it.totalSpend > 0.0 }.maxByOrNull { it.totalSpend }

        // Canonical Wallet Holdings + Inflow/Outflow
        val walletSummary = computeWalletSummary(wallets)
        val expensesByWallet = expenses.groupBy { PocketTaxonomy.resolveWalletId(it.walletId.ifBlank { it.walletName }) }
        val incomesByWallet = incomes.groupBy { PocketTaxonomy.resolveWalletId(it.walletId.ifBlank { it.walletName }) }
        val totalPositivePaisa = toPaisa(walletSummary.totalPositiveBalance)

        val walletHoldings = PocketTaxonomy.walletIds.map { wId ->
            val bal = walletSummary.walletMap[wId]?.balance ?: 0.0
            val balPaisa = toPaisa(bal)
            val balShare = if (totalPositivePaisa > 0L && balPaisa > 0L) {
                ((balPaisa * 100.0) / totalPositivePaisa.toDouble()).roundToInt().coerceIn(0, 100)
            } else 0
            val inList = incomesByWallet[wId].orEmpty()
            val outList = expensesByWallet[wId].orEmpty()
            val inPaisa = inList.sumOf { abs(toPaisa(it.amount)) }
            val outPaisa = outList.sumOf { abs(toPaisa(it.amount)) }
            val inShare = if (summary.cashflow.earnedPaisa > 0L) {
                ((inPaisa * 100.0) / summary.cashflow.earnedPaisa.toDouble()).roundToInt().coerceIn(0, 100)
            } else 0
            val outShare = if (summary.cashflow.spentPaisa > 0L) {
                ((outPaisa * 100.0) / summary.cashflow.spentPaisa.toDouble()).roundToInt().coerceIn(0, 100)
            } else 0
            WalletHoldingFlow(
                walletId = wId,
                walletName = PocketTaxonomy.walletNameForId(wId),
                currentBalance = bal,
                balanceSharePct = balShare,
                periodInflow = fromPaisa(inPaisa),
                periodOutflow = fromPaisa(outPaisa),
                periodNetFlow = fromPaisa(inPaisa - outPaisa),
                inflowTxCount = inList.size,
                outflowTxCount = outList.size,
                inflowSharePct = inShare,
                outflowSharePct = outShare
            )
        }

        val outgoingByWallet = walletHoldings
            .filter { it.outflowTxCount > 0 || it.periodOutflow > 0.0 }
            .map {
                WalletFlowBreakdown(
                    walletId = it.walletId,
                    walletName = it.walletName,
                    amount = it.periodOutflow,
                    txCount = it.outflowTxCount,
                    sharePct = it.outflowSharePct
                )
            }
            .sortedByDescending { it.amount }

        val incomingByWallet = walletHoldings
            .filter { it.inflowTxCount > 0 || it.periodInflow > 0.0 }
            .map {
                WalletFlowBreakdown(
                    walletId = it.walletId,
                    walletName = it.walletName,
                    amount = it.periodInflow,
                    txCount = it.inflowTxCount,
                    sharePct = it.inflowSharePct
                )
            }
            .sortedByDescending { it.amount }

        // Specific Places, Notes & Purposes (BOTH Earned & Spent, consolidating generic Transport duplicates)
        val genericTransportExpenses = expenses.filter {
            isGenericTransportLabel(it.displayPrimaryTitle(), it.category)
        }
        val specificExpenses = expenses.filterNot {
            isGenericTransportLabel(it.displayPrimaryTitle(), it.category)
        }

        val purposeItems = mutableListOf<PurposeFlowItem>()
        if (genericTransportExpenses.isNotEmpty()) {
            val sumPaisa = genericTransportExpenses.sumOf { abs(toPaisa(it.amount)) }
            val share = if (summary.cashflow.spentPaisa > 0L) {
                ((sumPaisa * 100.0) / summary.cashflow.spentPaisa.toDouble()).roundToInt().coerceIn(0, 100)
            } else 0
            val topTransportLabel = commuteSlice.topMode ?: "Transit"
            purposeItems.add(
                PurposeFlowItem(
                    title = "Commute & Transport",
                    subtitle = "${genericTransportExpenses.size} rides • Top: $topTransportLabel",
                    category = "Transport",
                    amount = fromPaisa(sumPaisa),
                    txCount = genericTransportExpenses.size,
                    sharePct = share,
                    isIncome = false,
                    isConsolidatedTransport = true
                )
            )
        }

        specificExpenses
            .groupBy { it.displayPrimaryTitle().trim().lowercase(Locale.US) }
            .values
            .forEach { list ->
                val sumPaisa = list.sumOf { abs(toPaisa(it.amount)) }
                val dominantCategory = list.groupBy { it.category }.maxByOrNull { it.value.size }?.key ?: "Others"
                val share = if (summary.cashflow.spentPaisa > 0L) {
                    ((sumPaisa * 100.0) / summary.cashflow.spentPaisa.toDouble()).roundToInt().coerceIn(0, 100)
                } else 0
                purposeItems.add(
                    PurposeFlowItem(
                        title = list.first().displayPrimaryTitle(),
                        subtitle = "$dominantCategory • ${list.size}x ($share%)",
                        category = dominantCategory,
                        amount = fromPaisa(sumPaisa),
                        txCount = list.size,
                        sharePct = share,
                        isIncome = false
                    )
                )
            }

        incomes
            .groupBy { it.displayPrimaryTitle().trim().lowercase(Locale.US) }
            .values
            .forEach { list ->
                val sumPaisa = list.sumOf { abs(toPaisa(it.amount)) }
                val dominantCategory = list.groupBy { it.category }.maxByOrNull { it.value.size }?.key ?: "Others"
                val share = if (summary.cashflow.earnedPaisa > 0L) {
                    ((sumPaisa * 100.0) / summary.cashflow.earnedPaisa.toDouble()).roundToInt().coerceIn(0, 100)
                } else 0
                purposeItems.add(
                    PurposeFlowItem(
                        title = list.first().displayPrimaryTitle(),
                        subtitle = "$dominantCategory • ${list.size}x ($share%)",
                        category = dominantCategory,
                        amount = fromPaisa(sumPaisa),
                        txCount = list.size,
                        sharePct = share,
                        isIncome = true
                    )
                )
            }

        val topPurposes = purposeItems.sortedByDescending { it.amount }.take(12)

        // Algorithmic Financial Insights
        val insights = mutableListOf<FinancialInsightSignal>()
        if (summary.cashflow.incomeCount + summary.cashflow.expenseCount == 0) {
            insights.add(
                FinancialInsightSignal(
                    title = "Ready for analysis",
                    detail = "Record or import transactions to generate live cashflow & channel intelligence.",
                    tone = "neutral"
                )
            )
        } else {
            if (summary.cashflow.netPaisa >= 0L) {
                insights.add(
                    FinancialInsightSignal(
                        title = "Healthy surplus (${summary.savingsRatePct}% retained)",
                        detail = "Earned ${BdtFormatter.formatWhole(summary.cashflow.earned)} vs spent ${BdtFormatter.formatWhole(summary.cashflow.spent)} in window.",
                        tone = "positive"
                    )
                )
            } else {
                insights.add(
                    FinancialInsightSignal(
                        title = "Deficit watch (${BdtFormatter.formatSignedWhole(summary.cashflow.net)})",
                        detail = "Outflows exceeded inflows across ${summary.cashflow.expenseCount} expense entries.",
                        tone = "warning"
                    )
                )
            }

            if (dailyBurnRate > 0.0) {
                val runwayPart = if (runwayDays != null) "Liquid wallets cover ~$runwayDays days." else "Add wallet balance for runway estimate."
                insights.add(
                    FinancialInsightSignal(
                        title = "Burn pace ${BdtFormatter.formatWhole(dailyBurnRate)}/day",
                        detail = "Est. ${BdtFormatter.formatWhole(projectedMonthSpend)}/mo pace. $runwayPart",
                        tone = if (runwayDays != null && runwayDays < 14) "warning" else "neutral"
                    )
                )
            }

            val topCats = summary.cashflow.expenseCategoryTotals.take(2)
            if (topCats.isNotEmpty() && summary.cashflow.spent > 0.0) {
                val topSum = topCats.sumOf { it.value }
                val pct = ((topSum / summary.cashflow.spent) * 100.0).roundToInt().coerceIn(0, 100)
                val catNames = topCats.joinToString(" & ") { it.key }
                insights.add(
                    FinancialInsightSignal(
                        title = "$catNames drive $pct% of spend",
                        detail = "Top category: ${topCats.first().key} (${BdtFormatter.formatWhole(topCats.first().value)}).",
                        tone = if (pct >= 75) "warning" else "neutral"
                    )
                )
            }

            val topOut = outgoingByWallet.firstOrNull()
            val topIn = incomingByWallet.firstOrNull()
            if (topOut != null || topIn != null) {
                val outDesc = topOut?.let { "${it.walletName} (${it.sharePct}% out)" }
                val inDesc = topIn?.let { "${it.walletName} (${it.sharePct}% in)" }
                val joined = listOfNotNull(inDesc, outDesc).joinToString(" • ")
                insights.add(
                    FinancialInsightSignal(
                        title = "Primary money channels",
                        detail = joined,
                        tone = "neutral"
                    )
                )
            }

            val activeWeekdays = weekdaySpend.filter { it.totalSpend > 0.0 }
            if (peakWeekday != null && activeWeekdays.size >= 2) {
                val avgDaySpend = activeWeekdays.sumOf { it.totalSpend } / activeWeekdays.size.toDouble()
                if (avgDaySpend > 0.0 && peakWeekday.totalSpend >= avgDaySpend * 1.25) {
                    val mult = (peakWeekday.totalSpend / avgDaySpend)
                    val multStr = String.format(Locale.US, "%.1fx", mult)
                    insights.add(
                        FinancialInsightSignal(
                            title = "${peakWeekday.fullLabel} is your peak spend day ($multStr avg)",
                            detail = "${BdtFormatter.formatWhole(peakWeekday.totalSpend)} spent across ${peakWeekday.txCount} transactions.",
                            tone = "neutral"
                        )
                    )
                }
            }
        }

        val scopedPeople = peopleItems.filter { item ->
            !item.entry.isDeleted &&
                (bounds == null || (item.entry.timestampMillis >= bounds.first && item.entry.timestampMillis <= nowMillis))
        }.sortedByDescending { it.entry.timestampMillis }
        val peopleSummary = computePeopleSummary(scopedPeople)

        return DeepAnalyticsSnapshot(
            summary = summary,
            scopedTransactions = scopedTxs,
            scopedPeopleItems = scopedPeople,
            dailySeries = dailySeries,
            activeSpendDays = activeSpendDays,
            dailyBurnRate = dailyBurnRate,
            runwayDays = runwayDays,
            projectedMonthSpend = projectedMonthSpend,
            commute = commuteSlice,
            allExpenseCategories = summary.cashflow.expenseCategoryTotals,
            weekdaySpend = weekdaySpend,
            peakWeekday = peakWeekday,
            walletHoldings = walletHoldings,
            outgoingByWallet = outgoingByWallet,
            incomingByWallet = incomingByWallet,
            topPurposes = topPurposes,
            insights = insights,
            vaultBalance = walletSummary.savingsBalance,
            transferCount = transfers.size,
            transferVolume = fromPaisa(transfers.sumOf { abs(toPaisa(it.amount)) }),
            peopleLentRemaining = peopleSummary.totalLentRemaining,
            peopleBorrowedRemaining = peopleSummary.totalBorrowedRemaining
        )
    }

    /**
     * Verifies all core mathematical ledger invariants against current SQLite snapshot.
     * Supports optional opening balance (0L for clean ledger, or demo seed opening balances).
     */
    fun verifyInvariants(
        wallets: List<WalletEntity>,
        transactions: List<TransactionEntity>,
        commuteLogs: List<CommuteLogEntity>,
        vaultActivities: List<VaultActivityEntity>,
        peopleItems: List<PeopleEntryWithHistory>,
        openingWalletSumPaisa: Long = 0L,
        openingVaultBalancePaisa: Long = 0L,
        tolerancePaisa: Long = 1L
    ): ReconcileReport {
        val checks = mutableListOf<InvariantCheck>()
        val activeTxs = transactions.filter { !it.isDeleted }
        val cashflow = computeCashflow(activeTxs, period = "All")

        // Invariant 1: Net == Σ income − Σ expense (transfers excluded)
        val expectedNet = cashflow.earnedPaisa - cashflow.spentPaisa
        val netDiff = abs(cashflow.netPaisa - expectedNet)
        checks.add(
            InvariantCheck(
                name = "Invariant 1: Net Cashflow",
                passed = netDiff <= tolerancePaisa,
                expectedPaisa = expectedNet,
                actualPaisa = cashflow.netPaisa,
                diffPaisa = netDiff,
                detail = "Net (${fromPaisa(cashflow.netPaisa)}) == Income (${fromPaisa(cashflow.earnedPaisa)}) - Expense (${fromPaisa(cashflow.spentPaisa)})"
            )
        )

        // Invariant 2: Wallet Conservation
        // Σ wallet balances == opening balances + Σ income - Σ expense + people wallet delta (transfers net 0)
        val walletSummary = computeWalletSummary(wallets)
        val peopleSummary = computePeopleSummary(peopleItems)
        val expectedWalletSum = openingWalletSumPaisa + cashflow.earnedPaisa - cashflow.spentPaisa + peopleSummary.combinedPeopleWalletEffectPaisa
        val walletDiff = abs(walletSummary.totalAllWalletsPaisa - expectedWalletSum)
        checks.add(
            InvariantCheck(
                name = "Invariant 2: Wallet Conservation",
                passed = walletDiff <= tolerancePaisa,
                expectedPaisa = expectedWalletSum,
                actualPaisa = walletSummary.totalAllWalletsPaisa,
                diffPaisa = walletDiff,
                detail = "Wallets sum (${fromPaisa(walletSummary.totalAllWalletsPaisa)}) vs expected (${fromPaisa(expectedWalletSum)})"
            )
        )

        // Invariant 3: Transport Consistency
        // Σ active commute_logs.fare == Σ active expense where category == "Transport"
        val commuteSumPaisa = commuteLogs.filter { !it.isDeleted }.sumOf { abs(toPaisa(it.fare)) }
        val transportTxSumPaisa = activeTxs
            .filter { it.type == "expense" && it.category.equals("Transport", ignoreCase = true) }
            .sumOf { abs(toPaisa(it.amount)) }
        val transportDiff = abs(commuteSumPaisa - transportTxSumPaisa)
        checks.add(
            InvariantCheck(
                name = "Invariant 3: Transport Consistency",
                passed = transportDiff <= tolerancePaisa,
                expectedPaisa = transportTxSumPaisa,
                actualPaisa = commuteSumPaisa,
                diffPaisa = transportDiff,
                detail = "Commute logs (${fromPaisa(commuteSumPaisa)}) == Transport expenses (${fromPaisa(transportTxSumPaisa)})"
            )
        )

        // Invariant 4: Vault Consistency
        // Vault balance == opening vault + Σ deposits - Σ withdrawals
        val activeVault = vaultActivities.filter { !it.isDeleted }
        val depositsPaisa = activeVault.filter { it.amount > 0.0 }.sumOf { toPaisa(it.amount) }
        val withdrawalsPaisa = activeVault.filter { it.amount < 0.0 }.sumOf { abs(toPaisa(it.amount)) }
        val expectedVault = openingVaultBalancePaisa + depositsPaisa - withdrawalsPaisa
        val actualVault = toPaisa(walletSummary.savingsBalance)
        val vaultDiff = abs(actualVault - expectedVault)
        checks.add(
            InvariantCheck(
                name = "Invariant 4: Vault Consistency",
                passed = vaultDiff <= tolerancePaisa,
                expectedPaisa = expectedVault,
                actualPaisa = actualVault,
                diffPaisa = vaultDiff,
                detail = "Vault balance (${fromPaisa(actualVault)}) == Deposits (${fromPaisa(depositsPaisa)}) - Withdrawals (${fromPaisa(withdrawalsPaisa)})"
            )
        )

        val allPassed = checks.all { it.passed }
        val summary = if (allPassed) {
            "All 4 ledger invariants verified (0 paisa drift)."
        } else {
            val failedNames = checks.filter { !it.passed }.joinToString("; ") { "${it.name} (diff ${fromPaisa(it.diffPaisa)})" }
            "Invariant check failed: $failedNames"
        }
        return ReconcileReport(passed = allPassed, checks = checks, summary = summary)
    }
}
