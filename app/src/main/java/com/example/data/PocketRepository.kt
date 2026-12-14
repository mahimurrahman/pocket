package com.example.data

import android.content.Context
import androidx.room.withTransaction
import com.example.BuildConfig
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.ApiHealthStatus
import com.example.data.local.CommuteLogEntity
import com.example.data.local.ImportBatchEntity
import com.example.data.local.PeopleEntryEntity
import com.example.data.local.PeopleEntryWithHistory
import com.example.data.local.PeopleRepaymentEntity
import com.example.data.local.PocketDao
import com.example.data.local.PocketDatabase
import com.example.data.local.PocketPreferences
import com.example.data.local.PocketPreferencesStore
import com.example.data.local.PocketTaxonomy
import com.example.data.local.TransactionEntity
import com.example.data.local.TrashItemKind
import com.example.data.local.UnifiedTrashItem
import com.example.data.local.VaultActivityEntity
import com.example.data.local.WalletEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.abs

enum class BackupScope(val id: String, val label: String, val fileBaseName: String) {
    ALL_SEPARATED_ZIP("all", "All (Separated ZIP)", "pocket_separated_backup"),
    FULL_BACKUP("full", "Full Ledger", "pocket_full_backup"),
    CASH("cash", "Cash", "pocket_cash"),
    BKASH("bkash", "bKash", "pocket_bkash"),
    NAGAD("nagad", "Nagad", "pocket_nagad"),
    BANK("bank", "Bank", "pocket_bank"),
    SAVINGS("savings", "Savings", "pocket_savings"),
    OTHERS("others", "Others", "pocket_others"),
    TRANSPORT("transport", "Transport", "pocket_transport_commute"),
    PEOPLE("people", "People", "pocket_people_ledger"),
    VAULT("vault", "Vault", "pocket_savings_vault")
}

sealed interface ImportCommitOutcome {
    data class Success(
        val batch: ImportBatchEntity,
        val reconcileReport: PocketLedgerCalculator.ReconcileReport
    ) : ImportCommitOutcome

    data class Failure(val reason: String) : ImportCommitOutcome
}

@OptIn(ExperimentalCoroutinesApi::class)
class PocketRepository(
    private val appContext: Context,
    private val realDb: PocketDatabase,
    private val demoDb: PocketDatabase,
    private val prefsStore: PocketPreferencesStore
) {
    private val realDao: PocketDao = realDb.pocketDao()
    private val demoDao: PocketDao = demoDb.pocketDao()

    val preferences: StateFlow<PocketPreferences> = prefsStore.preferencesFlow

    private val isDemoFlow: Flow<Boolean> = preferences
        .map { it.isDemoModeEffective }
        .distinctUntilChanged()

    private fun activeDb(): PocketDatabase =
        if (preferences.value.isDemoModeEffective) demoDb else realDb

    private fun activeDao(): PocketDao =
        if (preferences.value.isDemoModeEffective) demoDao else realDao

    val wallets: Flow<List<WalletEntity>> = isDemoFlow.flatMapLatest { demo ->
        (if (demo) demoDao else realDao).observeWallets()
    }

    val activeTransactions: Flow<List<TransactionEntity>> = isDemoFlow.flatMapLatest { demo ->
        (if (demo) demoDao else realDao).observeActiveTransactions()
    }

    val activeCommuteLogs: Flow<List<CommuteLogEntity>> = isDemoFlow.flatMapLatest { demo ->
        (if (demo) demoDao else realDao).observeActiveCommuteLogs()
    }

    val activeVaultActivities: Flow<List<VaultActivityEntity>> = isDemoFlow.flatMapLatest { demo ->
        (if (demo) demoDao else realDao).observeActiveVaultActivity()
    }

    val aiChatMessages: Flow<List<AiChatMessageEntity>> = isDemoFlow.flatMapLatest { demo ->
        (if (demo) demoDao else realDao).observeAiChatMessages()
    }

    val importBatches: Flow<List<ImportBatchEntity>> = isDemoFlow.flatMapLatest { demo ->
        (if (demo) demoDao else realDao).observeImportBatches()
    }

    val activePeopleWithHistory: Flow<List<PeopleEntryWithHistory>> = isDemoFlow.flatMapLatest { demo ->
        val d = if (demo) demoDao else realDao
        combine(d.observeActivePeopleEntries(), d.observeAllRepayments()) { entries, repayments ->
            val byEntry = repayments.groupBy { it.peopleEntryId }
            entries.map { entry ->
                PeopleEntryWithHistory(
                    entry = entry,
                    repayments = byEntry[entry.id].orEmpty()
                )
            }
        }
    }

    val unifiedTrashItems: Flow<List<UnifiedTrashItem>> = isDemoFlow.flatMapLatest { demo ->
        val d = if (demo) demoDao else realDao
        combine(
            d.observeTrashTransactions(),
            d.observeTrashPeopleEntries(),
            d.observeTrashCommuteLogs(),
            d.observeTrashVaultActivity()
        ) { txs, people, commutes, vaults ->
            val items = mutableListOf<UnifiedTrashItem>()
            txs.forEach { t ->
                val walletPath = if (t.type == "transfer" && t.toWalletName.isNotBlank()) {
                    "${t.walletName} → ${t.toWalletName}"
                } else t.walletName
                items.add(
                    UnifiedTrashItem(
                        key = "tx_${t.id}",
                        kind = TrashItemKind.TRANSACTION,
                        entityId = t.id,
                        title = t.title,
                        subtitle = "${t.category} • $walletPath",
                        amount = t.amount,
                        deletedAt = t.deletedAt ?: t.timestampMillis
                    )
                )
            }
            people.forEach { p ->
                val label = if (p.entryType == "lent") "Lent (পাওনা)" else "Borrowed (দেনা)"
                items.add(
                    UnifiedTrashItem(
                        key = "people_${p.id}",
                        kind = TrashItemKind.PEOPLE,
                        entityId = p.id,
                        title = p.personName,
                        subtitle = "$label • ${p.originWalletName}",
                        amount = if (p.entryType == "lent") -p.principalAmount else p.principalAmount,
                        deletedAt = p.deletedAt ?: p.timestampMillis
                    )
                )
            }
            commutes.forEach { c ->
                items.add(
                    UnifiedTrashItem(
                        key = "commute_${c.id}",
                        kind = TrashItemKind.COMMUTE,
                        entityId = c.id,
                        title = c.mode,
                        subtitle = "${c.routeNote} • ${c.walletName}",
                        amount = -c.fare,
                        deletedAt = c.deletedAt ?: c.timestampMillis
                    )
                )
            }
            vaults.forEach { v ->
                items.add(
                    UnifiedTrashItem(
                        key = "vault_${v.id}",
                        kind = TrashItemKind.VAULT,
                        entityId = v.id,
                        title = v.title,
                        subtitle = v.subtitle,
                        amount = v.amount,
                        deletedAt = v.deletedAt ?: v.timestampMillis
                    )
                )
            }
            items.sortedByDescending { it.deletedAt }
        }
    }

    /**
     * Initializes a clean public-ready 0.00 BDT ledger across all 6 wallets on fresh install.
     * Ensures newly added wallets ('savings', 'others') are also inserted for existing users.
     */
    suspend fun ensureInitializedEmpty() {
        val existing = realDao.getWalletsOnce()
        val existingIds = existing.map { it.id }.toSet()
        val missing = defaultEmptyWallets().filter { it.id !in existingIds }
        if (missing.isNotEmpty()) {
            realDao.insertWallets(missing)
        }
        if (!preferences.value.initialized) {
            prefsStore.markInitialized()
            autoMirrorLocalSnapshots()
        }
        // If Debug Demo Mode was left ON from a prior session, make sure demo wallets exist
        if (preferences.value.isDemoModeEffective && demoDao.getWalletsOnce().isEmpty()) {
            seedRichBangladeshiDemoData()
        }
    }

    private fun defaultEmptyWallets(): List<WalletEntity> = listOf(
        WalletEntity("cash", "Cash", "Cash", 0.0, "positive", "payments"),
        WalletEntity("bkash", "bKash", "bKash", 0.0, "negative", "smartphone"),
        WalletEntity("nagad", "Nagad", "Nagad", 0.0, "tertiary", "wallet"),
        WalletEntity("bank", "Bank", "Bank", 0.0, "primary", "bank"),
        WalletEntity("savings", "Savings", "Savings", 0.0, "savings", "savings"),
        WalletEntity("others", "Others", "Others", 0.0, "others", "credit_card")
    )

    suspend fun resetAllDataToZero() {
        val d = activeDao()
        d.clearWallets()
        d.clearAllTransactions()
        d.clearAllRepayments()
        d.clearPeopleEntries()
        d.clearCommuteLogs()
        d.clearVaultActivity()
        d.clearAiChatMessages()
        d.clearImportBatches()
        d.insertWallets(defaultEmptyWallets())
        if (!preferences.value.isDemoModeEffective) {
            prefsStore.markInitialized()
            autoMirrorLocalSnapshots()
        }
    }

    // ─── Debug-Only Reversible Demo Mode (Isolated pocket_demo.db) ──────────
    suspend fun setDemoModeEnabled(enabled: Boolean) {
        if (!BuildConfig.DEBUG) {
            prefsStore.setDemoMode(false)
            return
        }
        if (enabled) {
            seedRichBangladeshiDemoData()
            prefsStore.setDemoMode(true)
        } else {
            prefsStore.setDemoMode(false)
            clearDaoAll(demoDao)
        }
    }

    private suspend fun clearDaoAll(d: PocketDao) {
        d.clearWallets()
        d.clearAllTransactions()
        d.clearAllRepayments()
        d.clearPeopleEntries()
        d.clearCommuteLogs()
        d.clearVaultActivity()
        d.clearAiChatMessages()
        d.clearImportBatches()
    }

    private suspend fun seedRichBangladeshiDemoData() = withContext(Dispatchers.IO) {
        clearDaoAll(demoDao)
        // Seed 6 realistic wallets
        demoDao.insertWallets(
            listOf(
                WalletEntity("cash", "Cash", "Cash", 6_450.0, "positive", "payments"),
                WalletEntity("bkash", "bKash", "bKash", 14_820.0, "negative", "smartphone"),
                WalletEntity("nagad", "Nagad", "Nagad", 5_340.0, "tertiary", "wallet"),
                WalletEntity("bank", "Bank", "Bank", 48_900.0, "primary", "bank"),
                WalletEntity("savings", "Savings", "Savings", 125_000.0, "savings", "savings"),
                WalletEntity("others", "Others", "Others", 4_200.0, "others", "credit_card")
            )
        )

        val nowCal = Calendar.getInstance()
        val curYear = nowCal.get(Calendar.YEAR)
        val curMonth = nowCal.get(Calendar.MONTH)
        val curDay = nowCal.get(Calendar.DAY_OF_MONTH)

        fun tsOffsetDays(daysAgo: Int, hour: Int = 10, min: Int = 30): Long {
            return Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, min)
                set(Calendar.SECOND, 0)
            }.timeInMillis
        }

        fun tsMonthDay(monthOffset: Int, day: Int, hour: Int = 11, min: Int = 15): Long {
            return Calendar.getInstance().apply {
                add(Calendar.MONTH, monthOffset)
                val maxD = getActualMaximum(Calendar.DAY_OF_MONTH)
                set(Calendar.DAY_OF_MONTH, day.coerceIn(1, maxD))
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, min)
                set(Calendar.SECOND, 0)
            }.timeInMillis
        }

        fun buildTx(
            title: String,
            category: String,
            walletId: String,
            amountAbs: Double,
            type: String,
            ts: Long,
            toWalletId: String = "",
            note: String = ""
        ): TransactionEntity {
            val cal = Calendar.getInstance().apply { timeInMillis = ts }
            val signed = if (type == "income") abs(amountAbs) else -abs(amountAbs)
            return TransactionEntity(
                title = title,
                category = category,
                walletId = walletId,
                walletName = PocketTaxonomy.walletNameForId(walletId),
                toWalletId = toWalletId,
                toWalletName = if (toWalletId.isNotBlank()) PocketTaxonomy.walletNameForId(toWalletId) else "",
                amount = signed,
                type = type,
                timestampMillis = ts,
                dateGroupLabel = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(ts)).uppercase(Locale.US),
                timeLabel = SimpleDateFormat("hh:mm a", Locale.US).format(Date(ts)),
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                monthIndex = cal.get(Calendar.MONTH),
                year = cal.get(Calendar.YEAR),
                iconKey = PocketTaxonomy.iconKeyForCategory(category, type),
                note = note
            )
        }

        val demoTxs = listOf(
            // Current month income & expenses across rolling 7 days + earlier days
            buildTx("Monthly Salary", "Salary", "bank", 65_000.0, "income", tsMonthDay(0, 1, 9, 30), note = "Direct bank credit"),
            buildTx("UI Design Freelance", "Freelance", "bkash", 18_500.0, "income", tsOffsetDays(3, 16, 20), note = "Client milestone"),
            buildTx("Parents Support", "Parents", "nagad", 6_000.0, "income", tsOffsetDays(5, 11, 0), note = "Family gift"),
            buildTx("House Rent", "Rent", "bank", 18_000.0, "expense", tsMonthDay(0, 2, 10, 0), note = "Dhanmondi flat"),
            buildTx("Shwapno Bazar", "Bazar", "bkash", 3_450.0, "expense", tsOffsetDays(0, 18, 15), note = "Weekly groceries"),
            buildTx("Kacchi & Cha", "Food", "cash", 680.0, "expense", tsOffsetDays(0, 14, 10), note = "Lunch with friends"),
            buildTx("DESCO Electricity", "Bills", "nagad", 2_180.0, "expense", tsOffsetDays(1, 12, 45), note = "Prepaid meter"),
            buildTx("Star Kabab Dinner", "Food", "bkash", 940.0, "expense", tsOffsetDays(1, 20, 30)),
            buildTx("Fiber Internet Bill", "Bills", "bkash", 1_200.0, "expense", tsOffsetDays(2, 11, 15)),
            buildTx("Pharmacy & Meds", "Health", "cash", 520.0, "expense", tsOffsetDays(2, 17, 40)),
            buildTx("Aarong Apparel", "Shopping", "others", 2_850.0, "expense", tsOffsetDays(4, 19, 10), note = "Card purchase"),
            buildTx("Coffee & Snacks", "Food", "cash", 340.0, "expense", tsOffsetDays(5, 16, 0)),
            buildTx("USB-C Hub & Cable", "Tech", "bank", 1_950.0, "expense", tsOffsetDays(6, 15, 25)),
            buildTx("Transfer Bank → Savings", "Vault", "bank", 15_000.0, "transfer", tsOffsetDays(4, 10, 0), toWalletId = "savings", note = "Monthly reserve"),
            buildTx("Transfer Savings → bKash", "Wallet Move", "savings", 3_000.0, "transfer", tsOffsetDays(2, 9, 15), toWalletId = "bkash", note = "Emergency buffer"),
            // Previous month history (for < Prev Month > calendar & analytics)
            buildTx("Monthly Salary", "Salary", "bank", 65_000.0, "income", tsMonthDay(-1, 1, 9, 30)),
            buildTx("Tuition Fee Income", "Tuition", "cash", 12_000.0, "income", tsMonthDay(-1, 12, 18, 0)),
            buildTx("House Rent", "Rent", "bank", 18_000.0, "expense", tsMonthDay(-1, 3, 10, 0)),
            buildTx("Karwan Bazar Groceries", "Bazar", "cash", 4_600.0, "expense", tsMonthDay(-1, 9, 8, 30)),
            buildTx("Internet & Gas Bill", "Bills", "bkash", 2_350.0, "expense", tsMonthDay(-1, 15, 13, 20)),
            buildTx("Dining Out", "Food", "bkash", 1_850.0, "expense", tsMonthDay(-1, 21, 20, 45)),
            // Two months ago (for Q3 / Year / All history)
            buildTx("Monthly Salary", "Salary", "bank", 62_000.0, "income", tsMonthDay(-2, 2, 9, 30)),
            buildTx("House Rent", "Rent", "bank", 18_000.0, "expense", tsMonthDay(-2, 4, 10, 0)),
            buildTx("Bazar & Household", "Bazar", "nagad", 5_100.0, "expense", tsMonthDay(-2, 14, 11, 0))
        )
        demoDao.insertTransactions(demoTxs)

        // Seed Dhaka Commute logs covering ALL 4 fare brackets (৳1-20, ৳21-50, ৳51-100, ৳100+) across current + previous month
        data class DemoRide(val mode: String, val fare: Double, val note: String, val icon: String, val wId: String, val ts: Long)
        val demoRides = listOf(
            // Current month — spans all 4 brackets cleanly
            DemoRide("Bus", 20.0, "Office commute", "directions_bus", "cash", tsOffsetDays(0, 8, 45)),
            DemoRide("Metro", 40.0, "Metro connect", "train", "bkash", tsOffsetDays(0, 17, 50)),
            DemoRide("Rickshaw", 60.0, "Return trip home", "pedal_bike", "cash", tsOffsetDays(1, 18, 20)),
            DemoRide("Bus", 15.0, "Campus / Class", "directions_bus", "cash", tsOffsetDays(1, 9, 10)),
            DemoRide("CNG / Auto", 240.0, "Airport drop", "local_taxi", "bkash", tsOffsetDays(2, 11, 30)),
            DemoRide("Leguna", 15.0, "Farmgate hop", "airport_shuttle", "cash", tsOffsetDays(2, 16, 15)),
            DemoRide("Metro", 50.0, "Motijheel → Uttara", "train", "nagad", tsOffsetDays(3, 9, 0)),
            DemoRide("Ride / Bike", 145.0, "Office commute", "two_wheeler", "bkash", tsOffsetDays(4, 8, 30)),
            DemoRide("Rickshaw", 80.0, "Bazar return", "pedal_bike", "cash", tsOffsetDays(5, 19, 10)),
            DemoRide("Bus", 20.0, "Office commute", "directions_bus", "cash", tsOffsetDays(6, 8, 50)),
            DemoRide("Metro", 40.0, "Return trip home", "train", "cash", tsMonthDay(0, (curDay - 7).coerceAtLeast(1), 18, 0)),
            // Previous month rides so < Prev Month > switcher in Commute Hub shows rich history
            DemoRide("Metro", 40.0, "Office commute", "train", "bkash", tsMonthDay(-1, 5, 9, 0)),
            DemoRide("Rickshaw", 70.0, "Return trip home", "pedal_bike", "cash", tsMonthDay(-1, 7, 18, 15)),
            DemoRide("Bus", 20.0, "Campus / Class", "directions_bus", "cash", tsMonthDay(-1, 7, 9, 20)),
            DemoRide("CNG / Auto", 220.0, "Rainy commute", "local_taxi", "nagad", tsMonthDay(-1, 14, 19, 0)),
            DemoRide("Ride / Bike", 160.0, "Client meeting", "two_wheeler", "bkash", tsMonthDay(-1, 20, 14, 30)),
            DemoRide("Leguna", 15.0, "Short link", "airport_shuttle", "cash", tsMonthDay(-1, 24, 17, 0))
        )
        demoRides.forEach { r ->
            val cal = Calendar.getInstance().apply { timeInMillis = r.ts }
            val dateFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(r.ts))
            val txId = demoDao.insertTransaction(
                buildTx("${r.mode} • ${r.note}", "Transport", r.wId, r.fare, "expense", r.ts, note = "Commute")
            )
            demoDao.insertCommuteLog(
                CommuteLogEntity(
                    mode = r.mode,
                    fare = r.fare,
                    routeNote = r.note,
                    iconKey = r.icon,
                    walletId = r.wId,
                    walletName = PocketTaxonomy.walletNameForId(r.wId),
                    dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                    monthIndex = cal.get(Calendar.MONTH),
                    year = cal.get(Calendar.YEAR),
                    timeLabel = dateFmt,
                    linkedTransactionId = txId,
                    timestampMillis = r.ts
                )
            )
        }

        // Seed Savings Vault Activity
        demoDao.insertVaultActivity(
            VaultActivityEntity(
                title = "Deposit from Bank",
                subtitle = "Monthly Savings Allocation",
                amount = 15_000.0,
                walletId = "bank",
                walletName = "Bank",
                iconKey = "savings",
                timestampMillis = tsOffsetDays(4, 10, 0)
            )
        )
        demoDao.insertVaultActivity(
            VaultActivityEntity(
                title = "Withdraw to bKash",
                subtitle = "Transfer Savings → bKash",
                amount = -3_000.0,
                walletId = "bkash",
                walletName = "bKash",
                iconKey = "swap_horiz",
                timestampMillis = tsOffsetDays(2, 9, 15)
            )
        )

        // Seed People Ledger (দেনা / পাওনা) with partial & active wallet flows
        val lentId = demoDao.insertPeopleEntry(
            PeopleEntryEntity(
                personName = "Tanvir Ahmed",
                entryType = "lent",
                principalAmount = 5_000.0,
                originWalletId = "bkash",
                originWalletName = "bKash",
                adjustOriginWallet = true,
                note = "Shared dinner & tickets",
                timestampMillis = tsOffsetDays(6, 20, 0)
            )
        )
        demoDao.insertRepayment(
            PeopleRepaymentEntity(
                peopleEntryId = lentId,
                amount = 2_000.0,
                walletId = "cash",
                walletName = "Cash",
                note = "Partial return",
                timestampMillis = tsOffsetDays(2, 15, 0)
            )
        )
        demoDao.insertPeopleEntry(
            PeopleEntryEntity(
                personName = "Farhan Karim",
                entryType = "borrowed",
                principalAmount = 1_500.0,
                originWalletId = "cash",
                originWalletName = "Cash",
                adjustOriginWallet = true,
                note = "Quick cash cover",
                timestampMillis = tsOffsetDays(3, 13, 0)
            )
        )
    }

    // ─── Transactions & Universal Cross-Wallet Transfers ────────────────────
    suspend fun addTransaction(
        title: String,
        category: String,
        walletIdOrName: String,
        amountAbs: Double,
        type: String,
        timestampMillis: Long = System.currentTimeMillis(),
        isAiGenerated: Boolean = false,
        tagsCsv: String = "",
        note: String = "",
        fingerprint: String = "",
        importBatchId: String = "",
        skipCommuteSync: Boolean = false
    ): Long {
        val d = activeDao()
        val walletId = PocketTaxonomy.resolveWalletId(walletIdOrName)
        val walletName = PocketTaxonomy.walletNameForId(walletId)
        val cleanType = type.lowercase()
        val signedAmount = if (cleanType == "income") abs(amountAbs) else -abs(amountAbs)
        val cal = Calendar.getInstance(ImportPipeline.DHAKA_TZ).apply { timeInMillis = timestampMillis }
        val dateLabel = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
            .format(Date(timestampMillis)).uppercase(Locale.US)
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
            .format(Date(timestampMillis))
        val isoDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
            .format(Date(timestampMillis))

        val effectiveTitle = title.trim().ifBlank { note.trim() }.ifBlank { category }

        val effectiveFp = fingerprint.ifBlank {
            ImportPipeline.computeFingerprint(
                dhakaDateIso = isoDate,
                amountPaisa = PocketLedgerCalculator.toPaisa(abs(amountAbs)),
                kind = if (cleanType == "income") ImportRowKind.INCOME else ImportRowKind.EXPENSE,
                walletId = walletId,
                toWalletId = "",
                description = "$effectiveTitle $note"
            )
        }

        val tx = TransactionEntity(
            title = effectiveTitle,
            category = category,
            walletId = walletId,
            walletName = walletName,
            amount = signedAmount,
            type = cleanType,
            timestampMillis = timestampMillis,
            dateGroupLabel = dateLabel,
            timeLabel = timeFmt,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            monthIndex = cal.get(Calendar.MONTH),
            year = cal.get(Calendar.YEAR),
            iconKey = PocketTaxonomy.iconKeyForCategory(category, cleanType),
            tagsCsv = tagsCsv,
            isAiGenerated = isAiGenerated,
            note = note,
            fingerprint = effectiveFp,
            importBatchId = importBatchId
        )
        val id = d.insertTransaction(tx)
        d.adjustWalletBalance(walletId, signedAmount)

        // Maintain Invariant 3 (Transport total == Σ Transport expenses) even for direct Transport transactions
        if (cleanType == "expense" && category.equals("Transport", ignoreCase = true) && !skipCommuteSync) {
            val mode = PocketTaxonomy.inferTransportMode("$title $note")
            d.insertCommuteLog(
                CommuteLogEntity(
                    mode = mode,
                    fare = abs(amountAbs),
                    routeNote = title.ifBlank { "$mode trip" },
                    iconKey = PocketTaxonomy.iconKeyForTransportMode(mode),
                    walletId = walletId,
                    walletName = walletName,
                    dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                    monthIndex = cal.get(Calendar.MONTH),
                    year = cal.get(Calendar.YEAR),
                    timeLabel = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
                        .format(Date(timestampMillis)),
                    linkedTransactionId = id,
                    timestampMillis = timestampMillis,
                    fingerprint = effectiveFp,
                    importBatchId = importBatchId
                )
            )
        }

        mirrorIfReal()
        return id
    }

    /**
     * Full direct two-way transfer between ANY two of the 6 wallets (Cash, bKash, Nagad, Bank, Savings, Others).
     * Automatically syncs Savings Vault Activity whenever 'savings' is source or destination.
     */
    suspend fun addCrossWalletTransfer(
        fromWalletIdOrName: String,
        toWalletIdOrName: String,
        amountAbs: Double,
        title: String = "",
        note: String = "",
        timestampMillis: Long = System.currentTimeMillis(),
        fingerprint: String = "",
        importBatchId: String = ""
    ): Long {
        val d = activeDao()
        val amt = abs(amountAbs)
        if (amt <= 0.0) return -1L
        val fromId = PocketTaxonomy.resolveWalletId(fromWalletIdOrName)
        val toId = PocketTaxonomy.resolveWalletId(toWalletIdOrName)
        if (fromId == toId) return -1L

        val fromName = PocketTaxonomy.walletNameForId(fromId)
        val toName = PocketTaxonomy.walletNameForId(toId)
        val cal = Calendar.getInstance(ImportPipeline.DHAKA_TZ).apply { timeInMillis = timestampMillis }
        val dateLabel = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
            .format(Date(timestampMillis)).uppercase(Locale.US)
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
            .format(Date(timestampMillis))
        val dateShort = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
            .format(Date(timestampMillis))

        val txTitle = title.trim().ifBlank { note.trim() }.ifBlank { "$fromName → $toName" }
        val category = if (fromId == "savings" || toId == "savings") "Vault" else "Wallet Move"

        val tx = TransactionEntity(
            title = txTitle,
            category = category,
            walletId = fromId,
            walletName = fromName,
            toWalletId = toId,
            toWalletName = toName,
            amount = -amt,
            type = "transfer",
            timestampMillis = timestampMillis,
            dateGroupLabel = dateLabel,
            timeLabel = timeFmt,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            monthIndex = cal.get(Calendar.MONTH),
            year = cal.get(Calendar.YEAR),
            iconKey = if (category == "Vault") "savings" else "swap_horiz",
            note = note.trim(),
            fingerprint = fingerprint,
            importBatchId = importBatchId
        )
        val id = d.insertTransaction(tx)
        d.adjustWalletBalance(fromId, -amt)
        d.adjustWalletBalance(toId, amt)

        // Keep Vault Activity in sync whenever Savings participates
        if (toId == "savings") {
            d.insertVaultActivity(
                VaultActivityEntity(
                    title = "Deposit from $fromName",
                    subtitle = "$dateShort • Transfer $fromName → Savings",
                    amount = amt,
                    walletId = fromId,
                    walletName = fromName,
                    iconKey = "savings",
                    timestampMillis = timestampMillis,
                    fingerprint = fingerprint,
                    importBatchId = importBatchId
                )
            )
        } else if (fromId == "savings") {
            d.insertVaultActivity(
                VaultActivityEntity(
                    title = "Withdraw to $toName",
                    subtitle = "$dateShort • Transfer Savings → $toName",
                    amount = -amt,
                    walletId = toId,
                    walletName = toName,
                    iconKey = "swap_horiz",
                    timestampMillis = timestampMillis,
                    fingerprint = fingerprint,
                    importBatchId = importBatchId
                )
            )
        }

        mirrorIfReal()
        return id
    }

    suspend fun updateTransaction(updated: TransactionEntity, oldTx: TransactionEntity) {
        val d = activeDao()
        // 1. Reverse old wallet impacts
        d.adjustWalletBalance(oldTx.walletId, -oldTx.amount)
        if (oldTx.type == "transfer" && oldTx.toWalletId.isNotBlank()) {
            d.adjustWalletBalance(oldTx.toWalletId, -abs(oldTx.amount))
        }

        // 2. Persist updated record with refreshed date components
        val cal = Calendar.getInstance(ImportPipeline.DHAKA_TZ).apply { timeInMillis = updated.timestampMillis }
        val normalized = updated.copy(
            dateGroupLabel = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
                .format(Date(updated.timestampMillis)).uppercase(Locale.US),
            timeLabel = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
                .format(Date(updated.timestampMillis)),
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            monthIndex = cal.get(Calendar.MONTH),
            year = cal.get(Calendar.YEAR)
        )
        d.updateTransaction(normalized)

        // 3. Apply new wallet impacts
        d.adjustWalletBalance(normalized.walletId, normalized.amount)
        if (normalized.type == "transfer" && normalized.toWalletId.isNotBlank()) {
            d.adjustWalletBalance(normalized.toWalletId, abs(normalized.amount))
        }

        // 4. Sync linked CommuteLogEntity so Invariant 3 always holds
        val linkedCommute = d.getCommuteByLinkedTxId(oldTx.id)
        if (linkedCommute != null && !linkedCommute.isDeleted) {
            if (normalized.type == "expense" && normalized.category.equals("Transport", ignoreCase = true)) {
                d.updateCommuteLog(
                    linkedCommute.copy(
                        fare = abs(normalized.amount),
                        walletId = normalized.walletId,
                        walletName = normalized.walletName,
                        routeNote = normalized.title,
                        dayOfMonth = normalized.dayOfMonth,
                        monthIndex = normalized.monthIndex,
                        year = normalized.year,
                        timeLabel = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
                            .format(Date(normalized.timestampMillis)),
                        timestampMillis = normalized.timestampMillis
                    )
                )
            } else {
                d.softDeleteCommuteLog(linkedCommute.id, System.currentTimeMillis())
            }
        }
        mirrorIfReal()
    }

    suspend fun softDeleteTransaction(tx: TransactionEntity) {
        val d = activeDao()
        val now = System.currentTimeMillis()
        d.softDeleteTransaction(tx.id, now)
        d.adjustWalletBalance(tx.walletId, -tx.amount)
        if (tx.type == "transfer" && tx.toWalletId.isNotBlank()) {
            d.adjustWalletBalance(tx.toWalletId, -abs(tx.amount))
        }
        val linkedCommute = d.getCommuteByLinkedTxId(tx.id)
        if (linkedCommute != null && !linkedCommute.isDeleted) {
            d.softDeleteCommuteLog(linkedCommute.id, now)
        }
        mirrorIfReal()
    }

    suspend fun undoTransactions(ids: List<Long>) {
        val d = activeDao()
        val active = d.getActiveTransactionsOnce()
        val idSet = ids.toSet()
        // Remove any Transport (commute_logs) entries linked to these transactions
        d.getActiveCommuteLogsOnce()
            .filter { it.linkedTransactionId > 0L && it.linkedTransactionId in idSet }
            .forEach { d.permanentlyDeleteCommuteLog(it.id) }
        ids.forEach { id ->
            val match = active.firstOrNull { it.id == id }
            if (match != null) {
                d.permanentlyDeleteTransaction(match.id)
                d.adjustWalletBalance(match.walletId, -match.amount)
                if (match.type == "transfer" && match.toWalletId.isNotBlank()) {
                    d.adjustWalletBalance(match.toWalletId, -abs(match.amount))
                }
            }
        }
        mirrorIfReal()
    }

    // ─── People Ledger (দেনা / পাওনা) with Wallet-to-Wallet Tracking ─────────
    suspend fun addPeopleEntry(
        personName: String,
        entryType: String,
        principalAmount: Double,
        originWalletIdOrName: String,
        adjustOriginWallet: Boolean,
        note: String = "",
        timestampMillis: Long = System.currentTimeMillis()
    ): Long {
        val d = activeDao()
        val cleanType = if (entryType.lowercase() == "borrowed" || entryType.lowercase() == "dena") "borrowed" else "lent"
        val walletId = PocketTaxonomy.resolveWalletId(originWalletIdOrName)
        val walletName = PocketTaxonomy.walletNameForId(walletId)
        val amt = abs(principalAmount)

        val isoDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
            .format(Date(timestampMillis))
        val fp = ImportPipeline.computeFingerprint(
            dhakaDateIso = isoDate,
            amountPaisa = PocketLedgerCalculator.toPaisa(amt),
            kind = if (cleanType == "borrowed") ImportRowKind.BORROWED else ImportRowKind.LENT,
            walletId = walletId,
            toWalletId = "",
            description = "${personName.trim().ifBlank { "Contact" }} ${note.trim()}"
        )

        val entry = PeopleEntryEntity(
            personName = personName.trim().ifBlank { "Contact" },
            entryType = cleanType,
            principalAmount = amt,
            originWalletId = walletId,
            originWalletName = walletName,
            adjustOriginWallet = adjustOriginWallet,
            note = note.trim(),
            timestampMillis = timestampMillis,
            fingerprint = fp
        )
        val id = d.insertPeopleEntry(entry)
        if (adjustOriginWallet) {
            val delta = if (cleanType == "lent") -amt else amt
            d.adjustWalletBalance(walletId, delta)
        }
        mirrorIfReal()
        return id
    }

    suspend fun recordPeopleRepayment(
        entry: PeopleEntryEntity,
        amountAbs: Double,
        returnWalletIdOrName: String,
        note: String = ""
    ) {
        val d = activeDao()
        val amt = abs(amountAbs)
        if (amt <= 0.0) return
        val walletId = PocketTaxonomy.resolveWalletId(returnWalletIdOrName)
        val walletName = PocketTaxonomy.walletNameForId(walletId)

        d.insertRepayment(
            PeopleRepaymentEntity(
                peopleEntryId = entry.id,
                amount = amt,
                walletId = walletId,
                walletName = walletName,
                note = note.trim()
            )
        )
        val delta = if (entry.entryType == "lent") amt else -amt
        d.adjustWalletBalance(walletId, delta)
        mirrorIfReal()
    }

    suspend fun updatePeopleEntryAndRepayments(
        oldWithHistory: PeopleEntryWithHistory,
        newPersonName: String,
        newPrincipalAmount: Double,
        newOriginWalletId: String,
        newAdjustOriginWallet: Boolean,
        newNote: String,
        updatedRepayments: List<PeopleRepaymentEntity>
    ) {
        val d = activeDao()
        val oldEntry = oldWithHistory.entry
        val isLent = oldEntry.entryType == "lent"

        if (oldEntry.adjustOriginWallet) {
            val oldOriginDelta = if (isLent) -oldEntry.principalAmount else oldEntry.principalAmount
            d.adjustWalletBalance(oldEntry.originWalletId, -oldOriginDelta)
        }
        oldWithHistory.repayments.forEach { rep ->
            val oldRepDelta = if (isLent) rep.amount else -rep.amount
            d.adjustWalletBalance(rep.walletId, -oldRepDelta)
        }

        val cleanOriginId = PocketTaxonomy.resolveWalletId(newOriginWalletId)
        val updatedEntry = oldEntry.copy(
            personName = newPersonName.trim().ifBlank { oldEntry.personName },
            principalAmount = abs(newPrincipalAmount).coerceAtLeast(1.0),
            originWalletId = cleanOriginId,
            originWalletName = PocketTaxonomy.walletNameForId(cleanOriginId),
            adjustOriginWallet = newAdjustOriginWallet,
            note = newNote.trim()
        )
        d.updatePeopleEntry(updatedEntry)

        if (updatedEntry.adjustOriginWallet) {
            val newOriginDelta = if (isLent) -updatedEntry.principalAmount else updatedEntry.principalAmount
            d.adjustWalletBalance(updatedEntry.originWalletId, newOriginDelta)
        }

        d.deleteRepaymentsForEntry(oldEntry.id)
        updatedRepayments.forEach { rep ->
            if (rep.amount > 0.0) {
                val repWalletId = PocketTaxonomy.resolveWalletId(rep.walletId)
                val cleanRep = rep.copy(
                    id = 0,
                    peopleEntryId = oldEntry.id,
                    walletId = repWalletId,
                    walletName = PocketTaxonomy.walletNameForId(repWalletId)
                )
                d.insertRepayment(cleanRep)
                val newRepDelta = if (isLent) cleanRep.amount else -cleanRep.amount
                d.adjustWalletBalance(cleanRep.walletId, newRepDelta)
            }
        }
        mirrorIfReal()
    }

    suspend fun softDeletePeopleEntry(item: PeopleEntryWithHistory) {
        val d = activeDao()
        val entry = item.entry
        val isLent = entry.entryType == "lent"
        d.softDeletePeopleEntry(entry.id, System.currentTimeMillis())
        if (entry.adjustOriginWallet) {
            val originDelta = if (isLent) -entry.principalAmount else entry.principalAmount
            d.adjustWalletBalance(entry.originWalletId, -originDelta)
        }
        item.repayments.forEach { rep ->
            val repDelta = if (isLent) rep.amount else -rep.amount
            d.adjustWalletBalance(rep.walletId, -repDelta)
        }
        mirrorIfReal()
    }

    // ─── Dhaka Commute Hub (Log, Tap-to-Edit, Soft-Delete) ──────────────────
    suspend fun logCommute(
        mode: String,
        fare: Double,
        routeNote: String,
        iconKey: String,
        walletIdOrName: String = "cash",
        timestampMillis: Long = System.currentTimeMillis()
    ): Long {
        val d = activeDao()
        val amt = abs(fare)
        val walletId = PocketTaxonomy.resolveWalletId(walletIdOrName)
        val walletName = PocketTaxonomy.walletNameForId(walletId)
        val cal = Calendar.getInstance(ImportPipeline.DHAKA_TZ).apply { timeInMillis = timestampMillis }
        val timeFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
            .apply { timeZone = ImportPipeline.DHAKA_TZ }
            .format(Date(timestampMillis))
        val isoDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            .apply { timeZone = ImportPipeline.DHAKA_TZ }
            .format(Date(timestampMillis))
        val note = routeNote.trim().ifBlank { "$mode Trip" }
        val fp = ImportPipeline.computeFingerprint(
            dhakaDateIso = isoDate,
            amountPaisa = PocketLedgerCalculator.toPaisa(amt),
            kind = ImportRowKind.TRANSPORT,
            walletId = walletId,
            toWalletId = "",
            description = "$mode • $note"
        )

        val linkedTxId = if (amt > 0.0) {
            addTransaction(
                title = "$mode • $note",
                category = "Transport",
                walletIdOrName = walletId,
                amountAbs = amt,
                type = "expense",
                timestampMillis = timestampMillis,
                tagsCsv = "#commute,#${mode.lowercase().replace(" ", "")}",
                note = note,
                fingerprint = fp,
                skipCommuteSync = true
            )
        } else 0L

        d.insertCommuteLog(
            CommuteLogEntity(
                mode = mode,
                fare = amt,
                routeNote = note,
                iconKey = iconKey,
                walletId = walletId,
                walletName = walletName,
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                monthIndex = cal.get(Calendar.MONTH),
                year = cal.get(Calendar.YEAR),
                timeLabel = timeFmt,
                linkedTransactionId = linkedTxId,
                timestampMillis = timestampMillis,
                fingerprint = fp
            )
        )
        prefsStore.setTransportPreference(mode = mode, fare = amt, walletId = walletId)
        mirrorIfReal()
        return linkedTxId
    }

    suspend fun updateCommuteLog(updated: CommuteLogEntity, oldLog: CommuteLogEntity) {
        val d = activeDao()
        val cal = Calendar.getInstance().apply { timeInMillis = updated.timestampMillis }
        val normalized = updated.copy(
            walletId = PocketTaxonomy.resolveWalletId(updated.walletId),
            walletName = PocketTaxonomy.walletNameForId(PocketTaxonomy.resolveWalletId(updated.walletId)),
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            monthIndex = cal.get(Calendar.MONTH),
            year = cal.get(Calendar.YEAR),
            timeLabel = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(updated.timestampMillis))
        )
        d.updateCommuteLog(normalized)

        // Reconcile linked ledger transaction or direct wallet delta
        val linkedTx = if (oldLog.linkedTransactionId > 0L) d.getTransactionById(oldLog.linkedTransactionId) else null
        if (linkedTx != null && !linkedTx.isDeleted) {
            updateTransaction(
                updated = linkedTx.copy(
                    title = "${normalized.mode} • ${normalized.routeNote}",
                    walletId = normalized.walletId,
                    walletName = normalized.walletName,
                    amount = -abs(normalized.fare),
                    timestampMillis = normalized.timestampMillis
                ),
                oldTx = linkedTx
            )
        } else {
            if (oldLog.fare > 0.0) d.adjustWalletBalance(oldLog.walletId, oldLog.fare)
            if (normalized.fare > 0.0) d.adjustWalletBalance(normalized.walletId, -normalized.fare)
            mirrorIfReal()
        }
    }

    suspend fun softDeleteCommuteLog(log: CommuteLogEntity) {
        val d = activeDao()
        d.softDeleteCommuteLog(log.id, System.currentTimeMillis())
        val linkedTx = if (log.linkedTransactionId > 0L) d.getTransactionById(log.linkedTransactionId) else null
        if (linkedTx != null && !linkedTx.isDeleted) {
            d.softDeleteTransaction(linkedTx.id, System.currentTimeMillis())
            d.adjustWalletBalance(linkedTx.walletId, -linkedTx.amount)
        } else if (log.fare > 0.0) {
            d.adjustWalletBalance(log.walletId, log.fare)
        }
        mirrorIfReal()
    }

    // ─── Savings Vault (Unified with 'savings' Wallet) ──────────────────────
    suspend fun executeVaultTransfer(
        isDeposit: Boolean,
        amountAbs: Double,
        walletIdOrName: String,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        val walletId = PocketTaxonomy.resolveWalletId(walletIdOrName)
        if (walletId == "savings") return
        val amount = abs(amountAbs)
        if (amount <= 0.0) return

        if (isDeposit) {
            addCrossWalletTransfer(
                fromWalletIdOrName = walletId,
                toWalletIdOrName = "savings",
                amountAbs = amount,
                title = "Deposit to Savings",
                note = "Vault Allocation",
                timestampMillis = timestampMillis
            )
        } else {
            val currentSavings = activeDao().getWalletById("savings")?.balance ?: 0.0
            val capped = amount.coerceAtMost(currentSavings.coerceAtLeast(0.0))
            if (capped <= 0.0) return
            addCrossWalletTransfer(
                fromWalletIdOrName = "savings",
                toWalletIdOrName = walletId,
                amountAbs = capped,
                title = "Withdraw from Savings",
                note = "Liquidity Release",
                timestampMillis = timestampMillis
            )
        }
    }

    suspend fun softDeleteVaultActivity(activity: VaultActivityEntity) {
        val d = activeDao()
        d.softDeleteVaultActivity(activity.id, System.currentTimeMillis())
        // Reverse savings & counterparty wallet delta
        if (activity.amount >= 0) {
            d.adjustWalletBalance(activity.walletId, activity.amount)
            d.adjustWalletBalance("savings", -activity.amount)
        } else {
            val amt = abs(activity.amount)
            d.adjustWalletBalance(activity.walletId, -amt)
            d.adjustWalletBalance("savings", amt)
        }
        mirrorIfReal()
    }

    // ─── Unified Trash Recovery & Permanent Deletion ────────────────────────
    suspend fun recoverTrashItem(item: UnifiedTrashItem) {
        val d = activeDao()
        when (item.kind) {
            TrashItemKind.TRANSACTION -> {
                val tx = d.getTransactionById(item.entityId) ?: return
                d.restoreTransaction(tx.id)
                d.adjustWalletBalance(tx.walletId, tx.amount)
                if (tx.type == "transfer" && tx.toWalletId.isNotBlank()) {
                    d.adjustWalletBalance(tx.toWalletId, abs(tx.amount))
                }
                val linkedCommute = d.getCommuteByLinkedTxId(tx.id)
                if (linkedCommute != null && linkedCommute.isDeleted) {
                    d.restoreCommuteLog(linkedCommute.id)
                }
            }
            TrashItemKind.PEOPLE -> {
                val entry = d.getPeopleEntryById(item.entityId) ?: return
                val reps = d.getRepaymentsForEntryOnce(entry.id)
                val isLent = entry.entryType == "lent"
                d.restorePeopleEntry(entry.id)
                if (entry.adjustOriginWallet) {
                    val delta = if (isLent) -entry.principalAmount else entry.principalAmount
                    d.adjustWalletBalance(entry.originWalletId, delta)
                }
                reps.forEach { rep ->
                    val rDelta = if (isLent) rep.amount else -rep.amount
                    d.adjustWalletBalance(rep.walletId, rDelta)
                }
            }
            TrashItemKind.COMMUTE -> {
                val log = d.getCommuteLogById(item.entityId) ?: return
                d.restoreCommuteLog(log.id)
                val linkedTx = if (log.linkedTransactionId > 0L) d.getTransactionById(log.linkedTransactionId) else null
                if (linkedTx != null && linkedTx.isDeleted) {
                    d.restoreTransaction(linkedTx.id)
                    d.adjustWalletBalance(linkedTx.walletId, linkedTx.amount)
                } else if (log.fare > 0.0) {
                    d.adjustWalletBalance(log.walletId, -log.fare)
                }
            }
            TrashItemKind.VAULT -> {
                val act = d.getVaultActivityById(item.entityId) ?: return
                d.restoreVaultActivity(act.id)
                if (act.amount >= 0) {
                    d.adjustWalletBalance(act.walletId, -act.amount)
                    d.adjustWalletBalance("savings", act.amount)
                } else {
                    val amt = abs(act.amount)
                    d.adjustWalletBalance(act.walletId, amt)
                    d.adjustWalletBalance("savings", -amt)
                }
            }
        }
        mirrorIfReal()
    }

    suspend fun permanentlyDeleteTrashItem(item: UnifiedTrashItem) {
        val d = activeDao()
        when (item.kind) {
            TrashItemKind.TRANSACTION -> d.permanentlyDeleteTransaction(item.entityId)
            TrashItemKind.PEOPLE -> {
                d.deleteRepaymentsForEntry(item.entityId)
                d.permanentlyDeletePeopleEntry(item.entityId)
            }
            TrashItemKind.COMMUTE -> d.permanentlyDeleteCommuteLog(item.entityId)
            TrashItemKind.VAULT -> d.permanentlyDeleteVaultActivity(item.entityId)
        }
        mirrorIfReal()
    }

    suspend fun emptyAllTrash() {
        val d = activeDao()
        val trashPeople = d.getTrashPeopleEntriesOnce()
        trashPeople.forEach { d.deleteRepaymentsForEntry(it.id) }
        d.emptyTrashTransactions()
        d.emptyTrashPeopleEntries()
        d.emptyTrashCommuteLogs()
        d.emptyTrashVaultActivity()
        mirrorIfReal()
    }

    // ─── AI Chat Persistence ────────────────────────────────────────────────
    suspend fun saveAiChatRecord(role: String, text: String, isVoice: Boolean = false, payloadJson: String = "") {
        activeDao().insertAiChatMessage(
            AiChatMessageEntity(
                role = role,
                text = text,
                isVoice = isVoice,
                payloadJson = payloadJson
            )
        )
        mirrorIfReal()
    }

    // ─── Preferences Proxy ──────────────────────────────────────────────────
    fun setDarkTheme(dark: Boolean) = prefsStore.setDarkTheme(dark)
    fun setPrivacyMasked(masked: Boolean) = prefsStore.setPrivacyMasked(masked)
    fun setDisplayName(name: String) = prefsStore.setDisplayName(name)
    fun setMonthlyEarningTarget(target: Double) = prefsStore.setMonthlyEarningTarget(target)
    fun setAiEnabled(enabled: Boolean) = prefsStore.setAiEnabled(enabled)
    fun saveGroqApiKey(key: String) = prefsStore.saveGroqApiKey(key)
    fun updateApiHealth(status: ApiHealthStatus, detail: String, qwenSlug: String? = null) =
        prefsStore.updateApiHealth(status, detail, qwenSlug)
    fun setSelectedLlmModel(modelId: String) = prefsStore.setSelectedLlmModel(modelId)
    fun setQwenModelSlug(slug: String) = prefsStore.setQwenModelSlug(slug)
    fun setSelectedWhisperModel(modelId: String) = prefsStore.setSelectedWhisperModel(modelId)
    fun setSelectedOrpheusVoice(voice: String) = prefsStore.setSelectedOrpheusVoice(voice)
    fun setAppLanguage(langCode: String) = prefsStore.setAppLanguage(langCode)
    fun setVaultGoal(goal: Double) = prefsStore.setVaultGoal(goal)

    // ─── Separated Local Mirroring (Per-Wallet + Transport + People) & ZIP/JSON/CSV Export/Import ─
    private fun backupsDir(): File {
        return File(appContext.filesDir, "backups").apply { if (!exists()) mkdirs() }
    }

    private suspend fun mirrorIfReal() {
        if (!preferences.value.isDemoModeEffective) {
            autoMirrorLocalSnapshots()
        }
    }

    suspend fun getLatestMirroredFile(isJson: Boolean): File =
        getMirroredFileForScope(BackupScope.ALL_SEPARATED_ZIP, isJson)

    suspend fun getMirroredFileForScope(scope: BackupScope, isJson: Boolean): File = withContext(Dispatchers.IO) {
        val (fileName, bytes) = exportScopedBackup(scope, isJson)
        val outDir = when (scope) {
            BackupScope.ALL_SEPARATED_ZIP, BackupScope.FULL_BACKUP -> backupsDir()
            BackupScope.TRANSPORT -> File(backupsDir(), "transport").apply { mkdirs() }
            BackupScope.PEOPLE -> File(backupsDir(), "people").apply { mkdirs() }
            BackupScope.VAULT -> File(backupsDir(), "vault").apply { mkdirs() }
            else -> File(backupsDir(), "wallets").apply { mkdirs() }
        }
        val file = File(outDir, fileName)
        file.writeBytes(bytes)
        file
    }

    /**
     * Automatically mirrors separate per-wallet JSON & CSV files (`backups/wallets/<wallet>.json|.csv`),
     * separate transportation commute files (`backups/transport/commute_costs.json|.csv`),
     * separate People Ledger files (`backups/people/people_ledger.json|.csv`),
     * separate Savings Vault activity (`backups/vault/savings_vault_activity.json|.csv`),
     * and an organized ZIP archive (`backups/pocket_separated_backup.zip`).
     */
    suspend fun autoMirrorLocalSnapshots() = withContext(Dispatchers.IO) {
        runCatching {
            val rootDir = backupsDir()
            val walletsDir = File(rootDir, "wallets").apply { mkdirs() }
            val transportDir = File(rootDir, "transport").apply { mkdirs() }
            val peopleDir = File(rootDir, "people").apply { mkdirs() }
            val vaultDir = File(rootDir, "vault").apply { mkdirs() }

            PocketTaxonomy.walletIds.forEach { wId ->
                File(walletsDir, "${wId}_ledger.json").writeText(exportWalletJson(wId), Charsets.UTF_8)
                File(walletsDir, "${wId}_ledger.csv").writeText(exportWalletCsv(wId), Charsets.UTF_8)
            }
            File(transportDir, "commute_costs.json").writeText(exportTransportJson(), Charsets.UTF_8)
            File(transportDir, "commute_costs.csv").writeText(exportTransportCsv(), Charsets.UTF_8)
            File(peopleDir, "people_ledger.json").writeText(exportPeopleJson(), Charsets.UTF_8)
            File(peopleDir, "people_ledger.csv").writeText(exportPeopleCsv(), Charsets.UTF_8)
            File(vaultDir, "savings_vault_activity.json").writeText(exportVaultActivityJson(), Charsets.UTF_8)
            File(vaultDir, "savings_vault_activity.csv").writeText(exportVaultActivityCsv(), Charsets.UTF_8)
            File(rootDir, "manifest.json").writeText(exportManifestJson(), Charsets.UTF_8)
            File(rootDir, "pocket_separated_backup.zip").writeBytes(exportSeparatedZipBytes())
        }
    }

    suspend fun exportScopedBackup(scope: BackupScope, isJson: Boolean): Pair<String, ByteArray> = withContext(Dispatchers.IO) {
        val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US)
            .apply { timeZone = ImportPipeline.DHAKA_TZ }
            .format(Date())
        when (scope) {
            BackupScope.ALL_SEPARATED_ZIP -> {
                val name = "${scope.fileBaseName}_$dateStamp.zip"
                name to exportSeparatedZipBytes()
            }
            BackupScope.FULL_BACKUP -> {
                val ext = if (isJson) "json" else "csv"
                val content = if (isJson) exportFullJsonBackup() else exportUtf8BomCsv()
                "${scope.fileBaseName}_$dateStamp.$ext" to content.toByteArray(Charsets.UTF_8)
            }
            BackupScope.TRANSPORT -> {
                val ext = if (isJson) "json" else "csv"
                val content = if (isJson) exportTransportJson() else exportTransportCsv()
                "${scope.fileBaseName}_$dateStamp.$ext" to content.toByteArray(Charsets.UTF_8)
            }
            BackupScope.PEOPLE -> {
                val ext = if (isJson) "json" else "csv"
                val content = if (isJson) exportPeopleJson() else exportPeopleCsv()
                "${scope.fileBaseName}_$dateStamp.$ext" to content.toByteArray(Charsets.UTF_8)
            }
            BackupScope.VAULT -> {
                val ext = if (isJson) "json" else "csv"
                val content = if (isJson) exportVaultActivityJson() else exportVaultActivityCsv()
                "${scope.fileBaseName}_$dateStamp.$ext" to content.toByteArray(Charsets.UTF_8)
            }
            else -> {
                val ext = if (isJson) "json" else "csv"
                val content = if (isJson) exportWalletJson(scope.id) else exportWalletCsv(scope.id)
                "${scope.fileBaseName}_$dateStamp.$ext" to content.toByteArray(Charsets.UTF_8)
            }
        }
    }

    suspend fun exportSeparatedZipBytes(): ByteArray = withContext(Dispatchers.IO) {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun addTextEntry(path: String, text: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(text.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addTextEntry("manifest.json", exportManifestJson())
            PocketTaxonomy.walletIds.forEach { wId ->
                addTextEntry("wallets/${wId}_ledger.json", exportWalletJson(wId))
                addTextEntry("wallets/${wId}_ledger.csv", exportWalletCsv(wId))
            }
            addTextEntry("transport/commute_costs.json", exportTransportJson())
            addTextEntry("transport/commute_costs.csv", exportTransportCsv())
            addTextEntry("people/people_ledger.json", exportPeopleJson())
            addTextEntry("people/people_ledger.csv", exportPeopleCsv())
            addTextEntry("vault/savings_vault_activity.json", exportVaultActivityJson())
            addTextEntry("vault/savings_vault_activity.csv", exportVaultActivityCsv())
            addTextEntry("_restore/full_snapshot_v4.json", exportFullJsonBackup())
        }
        baos.toByteArray()
    }

    private suspend fun exportManifestJson(): String {
        val d = activeDao()
        val wallets = d.getWalletsOnce()
        val commutes = d.getActiveCommuteLogsOnce()
        val people = d.getActivePeopleEntriesOnce()
        val dhakaNow = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            .apply { timeZone = ImportPipeline.DHAKA_TZ }
            .format(Date())
        return JSONObject().apply {
            put("app", "POCKET")
            put("format", "separated_multi_file_v1")
            put("exportedAt", dhakaNow)
            put("wallets", JSONArray().apply {
                wallets.forEach { w ->
                    put(
                        JSONObject()
                            .put("id", w.id)
                            .put("name", w.name)
                            .put("balance_bdt", w.balance)
                            .put("json_file", "wallets/${w.id}_ledger.json")
                            .put("csv_file", "wallets/${w.id}_ledger.csv")
                    )
                }
            })
            put("transport_files", JSONObject()
                .put("json_file", "transport/commute_costs.json")
                .put("csv_file", "transport/commute_costs.csv")
                .put("trip_count", commutes.size)
                .put("total_spend_bdt", commutes.sumOf { it.fare })
            )
            put("people_files", JSONObject()
                .put("json_file", "people/people_ledger.json")
                .put("csv_file", "people/people_ledger.csv")
                .put("record_count", people.size)
            )
            put("vault_files", JSONObject()
                .put("json_file", "vault/savings_vault_activity.json")
                .put("csv_file", "vault/savings_vault_activity.csv")
            )
        }.toString(2)
    }

    suspend fun exportWalletJson(walletId: String): String = withContext(Dispatchers.IO) {
        val d = activeDao()
        val cleanId = PocketTaxonomy.resolveWalletId(walletId)
        val wName = PocketTaxonomy.walletNameForId(cleanId)
        val wallet = d.getWalletById(cleanId)
        val txs = d.getActiveTransactionsOnce().filter { it.walletId == cleanId || it.toWalletId == cleanId }
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val expFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }

        JSONObject().apply {
            put("app", "POCKET")
            put("schemaVersion", 4)
            put("scope", "wallet")
            put("walletId", cleanId)
            put("walletName", wName)
            put("balance", wallet?.balance ?: 0.0)
            put("exportedAt", expFmt.format(Date()))
            put("transactions", JSONArray().apply {
                txs.forEach { t ->
                    val dt = Date(t.timestampMillis)
                    put(
                        JSONObject()
                            .put("id", t.id)
                            .put("title", t.title)
                            .put("category", t.category)
                            .put("walletId", t.walletId)
                            .put("walletName", t.walletName)
                            .put("toWalletId", t.toWalletId)
                            .put("toWalletName", t.toWalletName)
                            .put("amount", t.amount)
                            .put("type", t.type)
                            .put("timestampMillis", t.timestampMillis)
                            .put("isoDate", isoFmt.format(dt))
                            .put("dayOfWeek", dayFmt.format(dt))
                            .put("dateGroupLabel", t.dateGroupLabel)
                            .put("timeLabel", t.timeLabel)
                            .put("dayOfMonth", t.dayOfMonth)
                            .put("monthIndex", t.monthIndex)
                            .put("year", t.year)
                            .put("iconKey", t.iconKey)
                            .put("tagsCsv", t.tagsCsv)
                            .put("note", t.note)
                            .put("fingerprint", t.fingerprint)
                    )
                }
            })
        }.toString(2)
    }

    suspend fun exportWalletCsv(walletId: String): String = withContext(Dispatchers.IO) {
        val cleanId = PocketTaxonomy.resolveWalletId(walletId)
        val txs = activeDao().getActiveTransactionsOnce().filter { it.walletId == cleanId || it.toWalletId == cleanId }
        formatTransactionsCsv(txs)
    }

    suspend fun exportTransportJson(): String = withContext(Dispatchers.IO) {
        val commutes = activeDao().getActiveCommuteLogsOnce()
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val expFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        JSONObject().apply {
            put("app", "POCKET")
            put("schemaVersion", 4)
            put("scope", "transport")
            put("exportedAt", expFmt.format(Date()))
            put("tripCount", commutes.size)
            put("totalTransportSpendBdt", commutes.sumOf { it.fare })
            put("commuteLogs", JSONArray().apply {
                commutes.forEach { c ->
                    val dt = Date(c.timestampMillis)
                    put(
                        JSONObject()
                            .put("id", c.id)
                            .put("mode", c.mode)
                            .put("fare", c.fare)
                            .put("routeNote", c.routeNote)
                            .put("iconKey", c.iconKey)
                            .put("walletId", c.walletId)
                            .put("walletName", c.walletName)
                            .put("dayOfMonth", c.dayOfMonth)
                            .put("monthIndex", c.monthIndex)
                            .put("year", c.year)
                            .put("timeLabel", c.timeLabel)
                            .put("linkedTransactionId", c.linkedTransactionId)
                            .put("timestampMillis", c.timestampMillis)
                            .put("isoDate", isoFmt.format(dt))
                            .put("dayOfWeek", dayFmt.format(dt))
                            .put("fingerprint", c.fingerprint)
                    )
                }
            })
        }.toString(2)
    }

    suspend fun exportTransportCsv(): String = withContext(Dispatchers.IO) {
        val commutes = activeDao().getActiveCommuteLogsOnce()
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val humanDateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("id,iso_date,day_of_week,date,time,timestamp_ms,mode,fare_bdt,wallet,route_note\r\n")
        commutes.forEach { c ->
            val dt = Date(c.timestampMillis)
            sb.append(c.id).append(',')
            sb.append(csvEscape(isoFmt.format(dt))).append(',')
            sb.append(csvEscape(dayFmt.format(dt))).append(',')
            sb.append(csvEscape(humanDateFmt.format(dt).uppercase(Locale.US))).append(',')
            sb.append(csvEscape(c.timeLabel)).append(',')
            sb.append(c.timestampMillis).append(',')
            sb.append(csvEscape(c.mode)).append(',')
            sb.append(String.format(Locale.US, "%.2f", c.fare)).append(',')
            sb.append(csvEscape(c.walletName)).append(',')
            sb.append(csvEscape(c.routeNote)).append("\r\n")
        }
        sb.toString()
    }

    suspend fun exportPeopleJson(): String = withContext(Dispatchers.IO) {
        val d = activeDao()
        val people = d.getActivePeopleEntriesOnce()
        val repayments = d.getAllRepaymentsOnce()
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val expFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        JSONObject().apply {
            put("app", "POCKET")
            put("schemaVersion", 4)
            put("scope", "people")
            put("exportedAt", expFmt.format(Date()))
            put("peopleLedger", JSONArray().apply {
                people.forEach { p ->
                    val dt = Date(p.timestampMillis)
                    put(
                        JSONObject()
                            .put("id", p.id)
                            .put("personName", p.personName)
                            .put("entryType", p.entryType)
                            .put("principalAmount", p.principalAmount)
                            .put("originWalletId", p.originWalletId)
                            .put("originWalletName", p.originWalletName)
                            .put("adjustOriginWallet", p.adjustOriginWallet)
                            .put("note", p.note)
                            .put("timestampMillis", p.timestampMillis)
                            .put("isoDate", isoFmt.format(dt))
                            .put("dayOfWeek", dayFmt.format(dt))
                            .put("fingerprint", p.fingerprint)
                    )
                }
            })
            put("peopleRepayments", JSONArray().apply {
                repayments.forEach { r ->
                    val dt = Date(r.timestampMillis)
                    put(
                        JSONObject()
                            .put("id", r.id)
                            .put("peopleEntryId", r.peopleEntryId)
                            .put("amount", r.amount)
                            .put("walletId", r.walletId)
                            .put("walletName", r.walletName)
                            .put("note", r.note)
                            .put("timestampMillis", r.timestampMillis)
                            .put("isoDate", isoFmt.format(dt))
                            .put("dayOfWeek", dayFmt.format(dt))
                    )
                }
            })
        }.toString(2)
    }

    suspend fun exportPeopleCsv(): String = withContext(Dispatchers.IO) {
        val d = activeDao()
        val people = d.getActivePeopleEntriesOnce()
        val repsByEntry = d.getAllRepaymentsOnce().groupBy { it.peopleEntryId }
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("id,iso_date,day_of_week,timestamp_ms,entry_type,person_name,principal_bdt,repaid_bdt,remaining_bdt,origin_wallet,adjust_origin_wallet,status,note\r\n")
        people.forEach { p ->
            val dt = Date(p.timestampMillis)
            val repaid = repsByEntry[p.id].orEmpty().sumOf { it.amount }
            val rem = (p.principalAmount - repaid).coerceAtLeast(0.0)
            val status = when {
                rem <= 0.009 -> "SETTLED"
                repaid > 0.009 -> "PARTIAL"
                else -> "OPEN"
            }
            sb.append(p.id).append(',')
            sb.append(csvEscape(isoFmt.format(dt))).append(',')
            sb.append(csvEscape(dayFmt.format(dt))).append(',')
            sb.append(p.timestampMillis).append(',')
            sb.append(csvEscape(p.entryType)).append(',')
            sb.append(csvEscape(p.personName)).append(',')
            sb.append(String.format(Locale.US, "%.2f", p.principalAmount)).append(',')
            sb.append(String.format(Locale.US, "%.2f", repaid)).append(',')
            sb.append(String.format(Locale.US, "%.2f", rem)).append(',')
            sb.append(csvEscape(p.originWalletName)).append(',')
            sb.append(p.adjustOriginWallet).append(',')
            sb.append(csvEscape(status)).append(',')
            sb.append(csvEscape(p.note)).append("\r\n")
        }
        sb.toString()
    }

    private suspend fun exportVaultActivityJson(): String {
        val acts = activeDao().getActiveVaultActivityOnce()
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val expFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        return JSONObject().apply {
            put("app", "POCKET")
            put("schemaVersion", 4)
            put("scope", "vault")
            put("exportedAt", expFmt.format(Date()))
            put("vaultActivities", JSONArray().apply {
                acts.forEach { v ->
                    val dt = Date(v.timestampMillis)
                    put(
                        JSONObject()
                            .put("id", v.id)
                            .put("type", if (v.amount >= 0.0) "vault_deposit" else "vault_withdraw")
                            .put("title", v.title)
                            .put("subtitle", v.subtitle)
                            .put("amount", v.amount)
                            .put("walletId", v.walletId)
                            .put("walletName", v.walletName)
                            .put("timestampMillis", v.timestampMillis)
                            .put("isoDate", isoFmt.format(dt))
                            .put("dayOfWeek", dayFmt.format(dt))
                            .put("fingerprint", v.fingerprint)
                    )
                }
            })
        }.toString(2)
    }

    private suspend fun exportVaultActivityCsv(): String {
        val acts = activeDao().getActiveVaultActivityOnce()
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("id,iso_date,day_of_week,timestamp_ms,type,title,wallet,to_wallet,amount_bdt,subtitle\r\n")
        acts.forEach { v ->
            val dt = Date(v.timestampMillis)
            val isDeposit = v.amount >= 0.0
            val fromW = if (isDeposit) v.walletName else "Savings"
            val toW = if (isDeposit) "Savings" else v.walletName
            sb.append(v.id).append(',')
            sb.append(csvEscape(isoFmt.format(dt))).append(',')
            sb.append(csvEscape(dayFmt.format(dt))).append(',')
            sb.append(v.timestampMillis).append(',')
            sb.append(csvEscape(if (isDeposit) "vault_deposit" else "vault_withdraw")).append(',')
            sb.append(csvEscape(v.title)).append(',')
            sb.append(csvEscape(fromW)).append(',')
            sb.append(csvEscape(toW)).append(',')
            sb.append(String.format(Locale.US, "%.2f", abs(v.amount))).append(',')
            sb.append(csvEscape(v.subtitle)).append("\r\n")
        }
        return sb.toString()
    }

    private fun formatTransactionsCsv(txs: List<TransactionEntity>): String {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val humanDateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("id,iso_date,day_of_week,date,time,timestamp_ms,type,category,wallet,to_wallet,title,amount_bdt,note\r\n")
        txs.forEach { t ->
            val dt = Date(t.timestampMillis)
            sb.append(t.id).append(',')
            sb.append(csvEscape(isoFmt.format(dt))).append(',')
            sb.append(csvEscape(dayFmt.format(dt))).append(',')
            sb.append(csvEscape(humanDateFmt.format(dt).uppercase(Locale.US))).append(',')
            sb.append(csvEscape(t.timeLabel)).append(',')
            sb.append(t.timestampMillis).append(',')
            sb.append(csvEscape(t.type)).append(',')
            sb.append(csvEscape(t.category)).append(',')
            sb.append(csvEscape(t.walletName)).append(',')
            sb.append(csvEscape(t.toWalletName)).append(',')
            sb.append(csvEscape(t.title)).append(',')
            sb.append(String.format(Locale.US, "%.2f", t.amount)).append(',')
            sb.append(csvEscape(t.note)).append("\r\n")
        }
        return sb.toString()
    }

    suspend fun exportFullJsonBackup(): String = withContext(Dispatchers.IO) {
        val d = activeDao()
        val wallets = d.getWalletsOnce()
        val activeTxs = d.getActiveTransactionsOnce()
        val trashTxs = d.getTrashTransactionsOnce()
        val activePeople = d.getActivePeopleEntriesOnce()
        val trashPeople = d.getTrashPeopleEntriesOnce()
        val repayments = d.getAllRepaymentsOnce()
        val activeCommutes = d.getActiveCommuteLogsOnce()
        val trashCommutes = d.getTrashCommuteLogsOnce()
        val activeVaults = d.getActiveVaultActivityOnce()
        val trashVaults = d.getTrashVaultActivityOnce()
        val chats = d.getAiChatMessagesOnce()
        val prefs = preferences.value
        val savingsBalance = wallets.firstOrNull { it.id == "savings" }?.balance ?: 0.0

        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val expFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }

        val root = JSONObject()
        root.put("app", "POCKET")
        root.put("format", "full_snapshot_v4")
        root.put("schemaVersion", 4)
        root.put("exportedAt", expFmt.format(Date()))
        root.put("displayName", prefs.displayName)
        root.put("monthlyEarningTarget", prefs.monthlyEarningTarget)
        root.put("vaultPrincipal", savingsBalance)
        root.put("vaultGoal", prefs.vaultGoal)

        root.put("wallets", JSONArray().apply {
            wallets.forEach { w ->
                put(JSONObject().put("id", w.id).put("name", w.name).put("balance", w.balance))
            }
        })

        fun txToJson(t: TransactionEntity) = JSONObject().apply {
            val dt = Date(t.timestampMillis)
            put("id", t.id)
            put("title", t.title)
            put("category", t.category)
            put("walletId", t.walletId)
            put("walletName", t.walletName)
            put("toWalletId", t.toWalletId)
            put("toWalletName", t.toWalletName)
            put("amount", t.amount)
            put("type", t.type)
            put("timestampMillis", t.timestampMillis)
            put("isoDate", isoFmt.format(dt))
            put("dayOfWeek", dayFmt.format(dt))
            put("dateGroupLabel", t.dateGroupLabel)
            put("timeLabel", t.timeLabel)
            put("dayOfMonth", t.dayOfMonth)
            put("monthIndex", t.monthIndex)
            put("year", t.year)
            put("iconKey", t.iconKey)
            put("tagsCsv", t.tagsCsv)
            put("isAiGenerated", t.isAiGenerated)
            put("isDeleted", t.isDeleted)
            put("deletedAt", t.deletedAt ?: JSONObject.NULL)
            put("note", t.note)
            put("fingerprint", t.fingerprint)
        }
        root.put("transactions", JSONArray().apply { (activeTxs + trashTxs).forEach { put(txToJson(it)) } })

        fun peopleToJson(p: PeopleEntryEntity) = JSONObject().apply {
            val dt = Date(p.timestampMillis)
            put("id", p.id)
            put("personName", p.personName)
            put("entryType", p.entryType)
            put("principalAmount", p.principalAmount)
            put("originWalletId", p.originWalletId)
            put("originWalletName", p.originWalletName)
            put("adjustOriginWallet", p.adjustOriginWallet)
            put("note", p.note)
            put("isDeleted", p.isDeleted)
            put("deletedAt", p.deletedAt ?: JSONObject.NULL)
            put("timestampMillis", p.timestampMillis)
            put("isoDate", isoFmt.format(dt))
            put("dayOfWeek", dayFmt.format(dt))
            put("fingerprint", p.fingerprint)
        }
        root.put("peopleLedger", JSONArray().apply { (activePeople + trashPeople).forEach { put(peopleToJson(it)) } })

        root.put("peopleRepayments", JSONArray().apply {
            repayments.forEach { r ->
                val dt = Date(r.timestampMillis)
                put(
                    JSONObject()
                        .put("id", r.id)
                        .put("peopleEntryId", r.peopleEntryId)
                        .put("amount", r.amount)
                        .put("walletId", r.walletId)
                        .put("walletName", r.walletName)
                        .put("note", r.note)
                        .put("timestampMillis", r.timestampMillis)
                        .put("isoDate", isoFmt.format(dt))
                        .put("dayOfWeek", dayFmt.format(dt))
                )
            }
        })

        root.put("commuteLogs", JSONArray().apply {
            (activeCommutes + trashCommutes).forEach { c ->
                val dt = Date(c.timestampMillis)
                put(
                    JSONObject()
                        .put("id", c.id)
                        .put("mode", c.mode)
                        .put("fare", c.fare)
                        .put("routeNote", c.routeNote)
                        .put("iconKey", c.iconKey)
                        .put("walletId", c.walletId)
                        .put("walletName", c.walletName)
                        .put("dayOfMonth", c.dayOfMonth)
                        .put("monthIndex", c.monthIndex)
                        .put("year", c.year)
                        .put("timeLabel", c.timeLabel)
                        .put("linkedTransactionId", c.linkedTransactionId)
                        .put("isDeleted", c.isDeleted)
                        .put("deletedAt", c.deletedAt ?: JSONObject.NULL)
                        .put("timestampMillis", c.timestampMillis)
                        .put("isoDate", isoFmt.format(dt))
                        .put("dayOfWeek", dayFmt.format(dt))
                        .put("fingerprint", c.fingerprint)
                )
            }
        })

        root.put("vaultActivities", JSONArray().apply {
            (activeVaults + trashVaults).forEach { v ->
                val dt = Date(v.timestampMillis)
                put(
                    JSONObject()
                        .put("id", v.id)
                        .put("type", if (v.amount >= 0.0) "vault_deposit" else "vault_withdraw")
                        .put("title", v.title)
                        .put("subtitle", v.subtitle)
                        .put("amount", v.amount)
                        .put("walletId", v.walletId)
                        .put("walletName", v.walletName)
                        .put("iconKey", v.iconKey)
                        .put("isDeleted", v.isDeleted)
                        .put("deletedAt", v.deletedAt ?: JSONObject.NULL)
                        .put("timestampMillis", v.timestampMillis)
                        .put("isoDate", isoFmt.format(dt))
                        .put("dayOfWeek", dayFmt.format(dt))
                        .put("fingerprint", v.fingerprint)
                )
            }
        })

        root.put("aiChats", JSONArray().apply {
            chats.forEach { ch ->
                put(
                    JSONObject()
                        .put("role", ch.role)
                        .put("text", ch.text)
                        .put("isVoice", ch.isVoice)
                        .put("timestampMillis", ch.timestampMillis)
                )
            }
        })

        root.toString(2)
    }

    suspend fun exportUtf8BomCsv(): String = withContext(Dispatchers.IO) {
        val txs = activeDao().getActiveTransactionsOnce()
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val humanDateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("id,iso_date,day_of_week,date,time,timestamp_ms,type,category,wallet,to_wallet,title,amount_bdt,note\r\n")
        txs.forEach { t ->
            val dt = Date(t.timestampMillis)
            sb.append(t.id).append(',')
            sb.append(csvEscape(isoFmt.format(dt))).append(',')
            sb.append(csvEscape(dayFmt.format(dt))).append(',')
            sb.append(csvEscape(humanDateFmt.format(dt).uppercase(Locale.US))).append(',')
            sb.append(csvEscape(t.timeLabel)).append(',')
            sb.append(t.timestampMillis).append(',')
            sb.append(csvEscape(t.type)).append(',')
            sb.append(csvEscape(t.category)).append(',')
            sb.append(csvEscape(t.walletName)).append(',')
            sb.append(csvEscape(t.toWalletName)).append(',')
            sb.append(csvEscape(t.title)).append(',')
            sb.append(String.format(Locale.US, "%.2f", t.amount)).append(',')
            sb.append(csvEscape(t.note)).append("\r\n")
        }
        sb.toString()
    }

    private fun csvEscape(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""

    /**
     * Lossless multi-format date & time parser for both JSON and CSV restores.
     * Guarantees re-uploaded local files preserve exact original calendar dates and times
     * instead of overwriting them with today's timestamp.
     */
    private fun resolveRestoredTimestamp(
        timestampMillisRaw: Long? = null,
        isoDate: String = "",
        dateStr: String = "",
        timeStr: String = "",
        dayOfMonth: Int? = null,
        monthIndex: Int? = null,
        year: Int? = null
    ): Long {
        if (timestampMillisRaw != null && timestampMillisRaw > 946_684_800_000L) { // > Year 2000
            return timestampMillisRaw
        }

        val cleanIso = isoDate.trim()
        // Strip optional weekday prefix like "SUN, 13 DEC 2026" -> "13 DEC 2026"
        val cleanDate = dateStr.trim().replace(Regex("^[A-Za-z]{3},\\s*"), "")
        val cleanTime = timeStr.trim()

        val candidates = buildList {
            if (cleanIso.isNotBlank() && cleanTime.isNotBlank()) add("$cleanIso $cleanTime")
            if (cleanIso.isNotBlank()) add(cleanIso)
            if (cleanDate.isNotBlank() && cleanTime.isNotBlank()) add("$cleanDate $cleanTime")
            if (cleanDate.isNotBlank()) add(cleanDate)
        }

        val patterns = listOf(
            "yyyy-MM-dd hh:mm a",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd",
            "dd MMM yyyy hh:mm a",
            "dd MMM yyyy HH:mm:ss",
            "dd MMM yyyy HH:mm",
            "dd MMM yyyy",
            "dd/MM/yyyy hh:mm a",
            "dd/MM/yyyy HH:mm",
            "dd/MM/yyyy",
            "MM/dd/yyyy hh:mm a",
            "MM/dd/yyyy",
            "dd-MM-yyyy hh:mm a",
            "dd-MM-yyyy",
            "yyyy/MM/dd"
        )

        for (candidate in candidates) {
            for (pattern in patterns) {
                val parsed = runCatching {
                    val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = ImportPipeline.DHAKA_TZ
                        isLenient = false
                    }
                    sdf.parse(candidate)
                }.getOrNull()
                if (parsed != null) {
                    val cal = Calendar.getInstance(ImportPipeline.DHAKA_TZ).apply { time = parsed }
                    // If pattern had no time component, anchor cleanly to 12:00 PM local to avoid timezone day-shift
                    if (!pattern.contains("H") && !pattern.contains("h")) {
                        cal.set(Calendar.HOUR_OF_DAY, 12)
                        cal.set(Calendar.MINUTE, 0)
                        cal.set(Calendar.SECOND, 0)
                        cal.set(Calendar.MILLISECOND, 0)
                    }
                    return cal.timeInMillis
                }
            }
        }

        if (year != null && year in 2000..2100 && monthIndex != null && monthIndex in 0..11 && dayOfMonth != null && dayOfMonth in 1..31) {
            return Calendar.getInstance(ImportPipeline.DHAKA_TZ).apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, monthIndex)
                set(Calendar.DAY_OF_MONTH, dayOfMonth)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        return System.currentTimeMillis()
    }

    // ─── Phase D6: Import Preview, Single Atomic Batch Commit, Undo & Phase E Reconcile ─

    suspend fun prepareImportPreview(
        bytes: ByteArray,
        fileName: String = "",
        isJsonHint: Boolean? = null
    ): ImportParseOutcome = withContext(Dispatchers.IO) {
        val d = activeDao()
        val existingFingerprints = buildSet {
            addAll(d.getActiveTransactionFingerprints())
            addAll(d.getActivePeopleFingerprints())
            addAll(d.getActiveCommuteFingerprints())
            addAll(d.getActiveVaultFingerprints())
        }
        ImportPipeline.analyzeBytes(
            bytes = bytes,
            fileName = fileName,
            existingFingerprints = existingFingerprints,
            isJsonHint = isJsonHint
        )
    }

    suspend fun commitImportPreview(preview: ImportPreviewData): ImportCommitOutcome = withContext(Dispatchers.IO) {
        val db = activeDb()
        val d = activeDao()
        val insertable = preview.rows.filter { it.isInsertable }
        if (insertable.isEmpty()) {
            return@withContext ImportCommitOutcome.Failure("No non-duplicate ready rows to import.")
        }

        val batchId = "imp_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val importedAt = System.currentTimeMillis()

        try {
            var reportOut: PocketLedgerCalculator.ReconcileReport? = null
            var batchEntityOut: ImportBatchEntity? = null

            db.withTransaction {
                val beforeWallets = PocketLedgerCalculator.computeWalletSummary(d.getWalletsOnce())
                val beforeCashflow = PocketLedgerCalculator.computeCashflow(d.getActiveTransactionsOnce(), "All")
                val beforeSavingsPaisa = PocketLedgerCalculator.toPaisa(beforeWallets.savingsBalance)

                var batchIncomePaisa = 0L
                var batchExpensePaisa = 0L
                var batchPeopleWalletDeltaPaisa = 0L
                var batchVaultNetDeltaPaisa = 0L
                var batchTransportPaisa = 0L
                var transportCount = 0
                var transferCount = 0
                var peopleCount = 0

                for (row in insertable) {
                    val amtBdt = row.amountBdt
                    when (row.kind) {
                        ImportRowKind.INCOME -> {
                            addTransaction(
                                title = row.title,
                                category = row.category,
                                walletIdOrName = row.walletId,
                                amountAbs = amtBdt,
                                type = "income",
                                timestampMillis = row.timestampMillis,
                                note = row.note,
                                fingerprint = row.fingerprint,
                                importBatchId = batchId
                            )
                            batchIncomePaisa += row.amountPaisa
                        }
                        ImportRowKind.EXPENSE -> {
                            addTransaction(
                                title = row.title,
                                category = row.category,
                                walletIdOrName = row.walletId,
                                amountAbs = amtBdt,
                                type = "expense",
                                timestampMillis = row.timestampMillis,
                                note = row.note,
                                fingerprint = row.fingerprint,
                                importBatchId = batchId
                            )
                            batchExpensePaisa += row.amountPaisa
                        }
                        ImportRowKind.TRANSPORT -> {
                            val mode = row.transportMode.ifBlank { PocketTaxonomy.inferTransportMode("${row.title} ${row.note}") }
                            val cal = Calendar.getInstance(ImportPipeline.DHAKA_TZ).apply { timeInMillis = row.timestampMillis }
                            val linkedTxId = if (amtBdt > 0.0) {
                                addTransaction(
                                    title = row.title.ifBlank { "$mode trip" },
                                    category = "Transport",
                                    walletIdOrName = row.walletId,
                                    amountAbs = amtBdt,
                                    type = "expense",
                                    timestampMillis = row.timestampMillis,
                                    note = row.note,
                                    tagsCsv = "#commute,#imported",
                                    fingerprint = row.fingerprint,
                                    importBatchId = batchId,
                                    skipCommuteSync = true
                                )
                            } else 0L
                            d.insertCommuteLog(
                                CommuteLogEntity(
                                    mode = mode,
                                    fare = amtBdt,
                                    routeNote = row.note.ifBlank { row.title }.ifBlank { "$mode commute" },
                                    iconKey = PocketTaxonomy.iconKeyForTransportMode(mode),
                                    walletId = row.walletId,
                                    walletName = PocketTaxonomy.walletNameForId(row.walletId),
                                    dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                                    monthIndex = cal.get(Calendar.MONTH),
                                    year = cal.get(Calendar.YEAR),
                                    timeLabel = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
                                        .apply { timeZone = ImportPipeline.DHAKA_TZ }
                                        .format(Date(row.timestampMillis)),
                                    linkedTransactionId = linkedTxId,
                                    timestampMillis = row.timestampMillis,
                                    fingerprint = row.fingerprint,
                                    importBatchId = batchId
                                )
                            )
                            batchExpensePaisa += row.amountPaisa
                            batchTransportPaisa += row.amountPaisa
                            transportCount++
                        }
                        ImportRowKind.TRANSFER -> {
                            val toId = row.toWalletId.takeIf { it.isNotBlank() && it != row.walletId }
                            if (toId != null) {
                                addCrossWalletTransfer(
                                    fromWalletIdOrName = row.walletId,
                                    toWalletIdOrName = toId,
                                    amountAbs = amtBdt,
                                    title = row.title,
                                    note = row.note,
                                    timestampMillis = row.timestampMillis,
                                    fingerprint = row.fingerprint,
                                    importBatchId = batchId
                                )
                                if (toId == "savings") batchVaultNetDeltaPaisa += row.amountPaisa
                                if (row.walletId == "savings") batchVaultNetDeltaPaisa -= row.amountPaisa
                                transferCount++
                            }
                        }
                        ImportRowKind.VAULT_DEPOSIT -> {
                            val src = if (row.walletId == "savings") "cash" else row.walletId
                            addCrossWalletTransfer(
                                fromWalletIdOrName = src,
                                toWalletIdOrName = "savings",
                                amountAbs = amtBdt,
                                title = row.title.ifBlank { "Deposit to Savings" },
                                note = row.note,
                                timestampMillis = row.timestampMillis,
                                fingerprint = row.fingerprint,
                                importBatchId = batchId
                            )
                            batchVaultNetDeltaPaisa += row.amountPaisa
                            transferCount++
                        }
                        ImportRowKind.VAULT_WITHDRAW -> {
                            val dest = when {
                                row.toWalletId.isNotBlank() && row.toWalletId != "savings" -> row.toWalletId
                                row.walletId.isNotBlank() && row.walletId != "savings" -> row.walletId
                                else -> "cash"
                            }
                            addCrossWalletTransfer(
                                fromWalletIdOrName = "savings",
                                toWalletIdOrName = dest,
                                amountAbs = amtBdt,
                                title = row.title.ifBlank { "Withdraw from Savings" },
                                note = row.note,
                                timestampMillis = row.timestampMillis,
                                fingerprint = row.fingerprint,
                                importBatchId = batchId
                            )
                            batchVaultNetDeltaPaisa -= row.amountPaisa
                            transferCount++
                        }
                        ImportRowKind.LENT, ImportRowKind.BORROWED -> {
                            val isLent = row.kind == ImportRowKind.LENT
                            val newPeopleId = d.insertPeopleEntry(
                                PeopleEntryEntity(
                                    personName = row.personName.ifBlank { row.title }.ifBlank { "Contact" },
                                    entryType = if (isLent) "lent" else "borrowed",
                                    principalAmount = amtBdt,
                                    originWalletId = row.walletId,
                                    originWalletName = PocketTaxonomy.walletNameForId(row.walletId),
                                    adjustOriginWallet = row.adjustOriginWallet,
                                    note = row.note,
                                    timestampMillis = row.timestampMillis,
                                    fingerprint = row.fingerprint,
                                    importBatchId = batchId
                                )
                            )
                            if (row.adjustOriginWallet) {
                                val delta = if (isLent) -amtBdt else amtBdt
                                d.adjustWalletBalance(row.walletId, delta)
                                batchPeopleWalletDeltaPaisa += if (isLent) -row.amountPaisa else row.amountPaisa
                            }
                            row.repayments.forEach { rep ->
                                if (rep.amountPaisa > 0L) {
                                    val repAmt = rep.amountPaisa / 100.0
                                    val repWallet = PocketTaxonomy.resolveWalletId(rep.walletId)
                                    d.insertRepayment(
                                        PeopleRepaymentEntity(
                                            peopleEntryId = newPeopleId,
                                            amount = repAmt,
                                            walletId = repWallet,
                                            walletName = PocketTaxonomy.walletNameForId(repWallet),
                                            note = rep.note,
                                            timestampMillis = rep.timestampMillis.takeIf { it > 0L } ?: row.timestampMillis
                                        )
                                    )
                                    val repDelta = if (isLent) repAmt else -repAmt
                                    d.adjustWalletBalance(repWallet, repDelta)
                                    batchPeopleWalletDeltaPaisa += if (isLent) rep.amountPaisa else -rep.amountPaisa
                                }
                            }
                            peopleCount++
                        }
                        ImportRowKind.NEEDS_REVIEW -> Unit
                    }
                }

                // Post-commit invariant verification inside the same atomic SQLite transaction
                val afterWallets = PocketLedgerCalculator.computeWalletSummary(d.getWalletsOnce())
                val afterTxs = d.getActiveTransactionsOnce()
                val afterCashflow = PocketLedgerCalculator.computeCashflow(afterTxs, "All")
                val afterCommutes = d.getActiveCommuteLogsOnce()
                val afterSavingsPaisa = PocketLedgerCalculator.toPaisa(afterWallets.savingsBalance)

                val expectedWalletDeltaPaisa = batchIncomePaisa - batchExpensePaisa + batchPeopleWalletDeltaPaisa
                val actualWalletDeltaPaisa = afterWallets.totalAllWalletsPaisa - beforeWallets.totalAllWalletsPaisa
                val walletDeltaDiff = abs(actualWalletDeltaPaisa - expectedWalletDeltaPaisa)

                val actualNetDeltaPaisa = afterCashflow.netPaisa - beforeCashflow.netPaisa
                val expectedNetDeltaPaisa = batchIncomePaisa - batchExpensePaisa
                val netDeltaDiff = abs(actualNetDeltaPaisa - expectedNetDeltaPaisa)

                val actualVaultDeltaPaisa = afterSavingsPaisa - beforeSavingsPaisa
                val vaultDeltaDiff = abs(actualVaultDeltaPaisa - batchVaultNetDeltaPaisa)

                val commutePaisa = afterCommutes.sumOf { abs(PocketLedgerCalculator.toPaisa(it.fare)) }
                val transportTxPaisa = afterTxs
                    .filter { it.type == "expense" && it.category.equals("Transport", ignoreCase = true) }
                    .sumOf { abs(PocketLedgerCalculator.toPaisa(it.amount)) }
                val transportDiff = abs(commutePaisa - transportTxPaisa)

                if (walletDeltaDiff > 1L || netDeltaDiff > 1L || vaultDeltaDiff > 1L || transportDiff > 1L) {
                    throw IllegalStateException(
                        "Post-import invariant check failed (walletDiff=${walletDeltaDiff}p, netDiff=${netDeltaDiff}p, vaultDiff=${vaultDeltaDiff}p, transportDiff=${transportDiff}p)"
                    )
                }

                val batch = ImportBatchEntity(
                    batchId = batchId,
                    fileName = preview.fileName,
                    format = preview.formatLabel,
                    importedAt = importedAt,
                    insertedCount = insertable.size,
                    skippedDuplicates = preview.rows.count { it.isDuplicate },
                    transportCount = transportCount,
                    totalIncomePaisa = batchIncomePaisa,
                    totalExpensePaisa = batchExpensePaisa,
                    transferCount = transferCount,
                    peopleCount = peopleCount,
                    isUndone = false
                )
                d.insertImportBatch(batch)
                batchEntityOut = batch

                reportOut = runReconcileCheckInternal(d)
            }

            mirrorIfReal()
            ImportCommitOutcome.Success(
                batch = batchEntityOut!!,
                reconcileReport = reportOut!!
            )
        } catch (e: Exception) {
            ImportCommitOutcome.Failure(
                reason = "Import rolled back atomically — zero changes written: ${e.message ?: "Invariant failure"}"
            )
        }
    }

    suspend fun undoImportBatch(batchId: String): Boolean = withContext(Dispatchers.IO) {
        val db = activeDb()
        val d = activeDao()
        val batch = d.getImportBatchById(batchId) ?: return@withContext false
        if (batch.isUndone) return@withContext false

        db.withTransaction {
            val txs = d.getTransactionsByImportBatch(batchId)
            txs.filter { !it.isDeleted }.forEach { tx ->
                d.adjustWalletBalance(tx.walletId, -tx.amount)
                if (tx.type == "transfer" && tx.toWalletId.isNotBlank()) {
                    d.adjustWalletBalance(tx.toWalletId, -abs(tx.amount))
                }
            }
            val people = d.getPeopleByImportBatch(batchId)
            people.forEach { p ->
                val reps = d.getRepaymentsForEntryOnce(p.id)
                if (!p.isDeleted) {
                    if (p.adjustOriginWallet) {
                        val originDelta = if (p.entryType == "lent") -p.principalAmount else p.principalAmount
                        d.adjustWalletBalance(p.originWalletId, -originDelta)
                    }
                    reps.forEach { rep ->
                        val repDelta = if (p.entryType == "lent") rep.amount else -rep.amount
                        d.adjustWalletBalance(rep.walletId, -repDelta)
                    }
                }
                d.deleteRepaymentsForEntry(p.id)
            }
            d.deleteCommutesByImportBatch(batchId)
            d.deleteVaultActivitiesByImportBatch(batchId)
            d.deletePeopleByImportBatch(batchId)
            d.deleteTransactionsByImportBatch(batchId)
            d.markImportBatchUndone(batchId)
        }
        mirrorIfReal()
        true
    }

    suspend fun runReconcileCheck(): PocketLedgerCalculator.ReconcileReport = withContext(Dispatchers.IO) {
        runReconcileCheckInternal(activeDao())
    }

    private suspend fun runReconcileCheckInternal(d: PocketDao): PocketLedgerCalculator.ReconcileReport {
        val wallets = d.getWalletsOnce()
        val txs = d.getActiveTransactionsOnce()
        val commutes = d.getActiveCommuteLogsOnce()
        val vaults = d.getActiveVaultActivityOnce()
        val people = d.getActivePeopleEntriesOnce()
        val repaymentsByEntry = d.getAllRepaymentsOnce().groupBy { it.peopleEntryId }
        val peopleWithHistory = people.map { entry ->
            PeopleEntryWithHistory(entry, repaymentsByEntry[entry.id].orEmpty())
        }
        return PocketLedgerCalculator.verifyInvariants(
            wallets = wallets,
            transactions = txs,
            commuteLogs = commutes,
            vaultActivities = vaults,
            peopleItems = peopleWithHistory
        )
    }

    suspend fun importBackupBytes(bytes: ByteArray, isJsonHint: Boolean): Int = withContext(Dispatchers.IO) {
        if (bytes.isEmpty()) return@withContext 0
        // Detect ZIP archive (PK\x03\x04)
        val isZip = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()

        if (isZip) {
            val entries = mutableMapOf<String, String>()
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val content = zis.readBytes().toString(Charsets.UTF_8)
                        entries[entry.name.lowercase(Locale.US)] = content
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            // Prefer atomic full snapshot inside separated ZIP pack for exact zero-duplicate restore
            val fullSnap = entries["_restore/full_snapshot_v4.json"]
                ?: entries.entries.firstOrNull { it.key.endsWith("full_snapshot_v4.json") }?.value
            if (!fullSnap.isNullOrBlank()) {
                return@withContext importBackup(fullSnap, isJson = true)
            }
            // Otherwise merge individual separated JSON files (wallets/*.json, transport/*.json, people/*.json)
            var total = 0
            val seenTransferKeys = mutableSetOf<String>()
            entries.filterKeys { it.startsWith("wallets/") && it.endsWith(".json") }.values.forEach { wJson ->
                total += importScopedJson(JSONObject(wJson.removePrefix("\uFEFF").trim()), seenTransferKeys)
            }
            entries.filterKeys { it.startsWith("transport/") && it.endsWith(".json") }.values.forEach { tJson ->
                total += importScopedJson(JSONObject(tJson.removePrefix("\uFEFF").trim()), seenTransferKeys)
            }
            entries.filterKeys { it.startsWith("people/") && it.endsWith(".json") }.values.forEach { pJson ->
                total += importScopedJson(JSONObject(pJson.removePrefix("\uFEFF").trim()), seenTransferKeys)
            }
            entries.filterKeys { it.startsWith("vault/") && it.endsWith(".json") }.values.forEach { vJson ->
                total += importScopedJson(JSONObject(vJson.removePrefix("\uFEFF").trim()), seenTransferKeys)
            }
            mirrorIfReal()
            return@withContext total
        }

        val text = bytes.toString(Charsets.UTF_8)
        importBackup(text, isJsonHint)
    }

    private suspend fun importScopedJson(
        obj: JSONObject,
        seenTransferKeys: MutableSet<String> = mutableSetOf()
    ): Int {
        val d = activeDao()
        val scope = obj.optString("scope", "").lowercase(Locale.US)
        var count = 0

        when (scope) {
            "wallet" -> {
                val targetWalletId = PocketTaxonomy.resolveWalletId(obj.optString("walletId", obj.optString("walletName", "cash")))
                obj.optJSONArray("transactions")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val t = arr.optJSONObject(i) ?: continue
                        val fromId = PocketTaxonomy.resolveWalletId(t.optString("walletId", t.optString("walletName", targetWalletId)))
                        val toRaw = t.optString("toWalletId", t.optString("toWalletName", ""))
                        val toId = if (toRaw.isNotBlank()) PocketTaxonomy.resolveWalletId(toRaw) else ""
                        val amt = t.optDouble("amount", 0.0)
                        val type = t.optString("type", if (amt >= 0) "income" else "expense").lowercase(Locale.US)
                        val ts = resolveRestoredTimestamp(
                            timestampMillisRaw = if (t.has("timestampMillis")) t.optLong("timestampMillis", 0L) else null,
                            isoDate = t.optString("isoDate", ""),
                            dateStr = t.optString("dateGroupLabel", t.optString("date", "")),
                            timeStr = t.optString("timeLabel", t.optString("time", "")),
                            dayOfMonth = if (t.has("dayOfMonth")) t.optInt("dayOfMonth") else null,
                            monthIndex = if (t.has("monthIndex")) t.optInt("monthIndex") else null,
                            year = if (t.has("year")) t.optInt("year") else null
                        )
                        val title = t.optString("title", "Imported")
                        val category = t.optString("category", "Others")
                        val note = t.optString("note", "")
                        if (type == "transfer" && toId.isNotBlank()) {
                            val key = "$fromId|$toId|${abs(amt)}|$ts"
                            if (seenTransferKeys.add(key)) {
                                addCrossWalletTransfer(fromId, toId, abs(amt), title, note, ts)
                                count++
                            }
                        } else if (amt != 0.0) {
                            addTransaction(title, category, fromId, abs(amt), type, ts, note = note)
                            count++
                        }
                    }
                }
            }
            "transport" -> {
                val cal = Calendar.getInstance(ImportPipeline.DHAKA_TZ)
                val timeFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
                val activeTxs = d.getActiveTransactionsOnce()
                obj.optJSONArray("commuteLogs")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val c = arr.optJSONObject(i) ?: continue
                        val wId = PocketTaxonomy.resolveWalletId(
                            c.optString("walletId", c.optString("walletName", c.optString("wallet", "cash")))
                        )
                        val ts = resolveRestoredTimestamp(
                            timestampMillisRaw = if (c.has("timestampMillis")) c.optLong("timestampMillis", 0L) else null,
                            isoDate = c.optString("isoDate", ""),
                            dateStr = c.optString("date", ""),
                            timeStr = c.optString("timeLabel", c.optString("time", "")),
                            dayOfMonth = if (c.has("dayOfMonth")) c.optInt("dayOfMonth") else null,
                            monthIndex = if (c.has("monthIndex")) c.optInt("monthIndex") else null,
                            year = if (c.has("year")) c.optInt("year") else null
                        )
                        cal.timeInMillis = ts
                        val fare = abs(c.optDouble("fare", 0.0))
                        val mode = c.optString("mode", "Rickshaw")
                        val routeNote = c.optString("routeNote", "$mode commute")
                        val existingTx = activeTxs.firstOrNull { tx ->
                            tx.type == "expense" &&
                                tx.category.equals("Transport", ignoreCase = true) &&
                                tx.walletId == wId &&
                                abs(abs(tx.amount) - fare) < 0.01 &&
                                tx.timestampMillis == ts
                        }
                        val linkedId = if (existingTx != null) {
                            existingTx.id
                        } else if (fare > 0.0) {
                            addTransaction(
                                title = "$mode • $routeNote",
                                category = "Transport",
                                walletIdOrName = wId,
                                amountAbs = fare,
                                type = "expense",
                                timestampMillis = ts,
                                tagsCsv = "#commute,#imported",
                                skipCommuteSync = true
                            )
                        } else 0L
                        d.insertCommuteLog(
                            CommuteLogEntity(
                                mode = mode,
                                fare = fare,
                                routeNote = routeNote,
                                iconKey = c.optString("iconKey", PocketTaxonomy.iconKeyForTransportMode(mode)),
                                walletId = wId,
                                walletName = PocketTaxonomy.walletNameForId(wId),
                                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                                monthIndex = cal.get(Calendar.MONTH),
                                year = cal.get(Calendar.YEAR),
                                timeLabel = c.optString("timeLabel", timeFmt.format(Date(ts))),
                                linkedTransactionId = linkedId,
                                timestampMillis = ts
                            )
                        )
                        count++
                    }
                }
            }
            "people" -> {
                val idMap = mutableMapOf<Long, Long>()
                val entryTypesByNewId = mutableMapOf<Long, String>()
                obj.optJSONArray("peopleLedger")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val p = arr.optJSONObject(i) ?: continue
                        val oldId = p.optLong("id", -1L)
                        val entryType = p.optString("entryType", "lent")
                        val ts = resolveRestoredTimestamp(
                            timestampMillisRaw = if (p.has("timestampMillis")) p.optLong("timestampMillis", 0L) else null,
                            isoDate = p.optString("isoDate", "")
                        )
                        val newId = addPeopleEntry(
                            personName = p.optString("personName", "Contact"),
                            entryType = entryType,
                            principalAmount = abs(p.optDouble("principalAmount", 0.0)),
                            originWalletIdOrName = p.optString("originWalletId", p.optString("originWalletName", "cash")),
                            adjustOriginWallet = p.optBoolean("adjustOriginWallet", false),
                            note = p.optString("note", ""),
                            timestampMillis = ts
                        )
                        if (oldId > 0L) {
                            idMap[oldId] = newId
                            entryTypesByNewId[newId] = entryType.lowercase(Locale.US)
                        }
                        count++
                    }
                }
                obj.optJSONArray("peopleRepayments")?.let { rArr ->
                    for (i in 0 until rArr.length()) {
                        val r = rArr.optJSONObject(i) ?: continue
                        val newEntryId = idMap[r.optLong("peopleEntryId", -1L)] ?: continue
                        val repWalletId = PocketTaxonomy.resolveWalletId(r.optString("walletId", r.optString("walletName", "cash")))
                        val repAmt = abs(r.optDouble("amount", 0.0))
                        if (repAmt <= 0.0) continue
                        val ts = resolveRestoredTimestamp(
                            timestampMillisRaw = if (r.has("timestampMillis")) r.optLong("timestampMillis", 0L) else null,
                            isoDate = r.optString("isoDate", "")
                        )
                        d.insertRepayment(
                            PeopleRepaymentEntity(
                                peopleEntryId = newEntryId,
                                amount = repAmt,
                                walletId = repWalletId,
                                walletName = PocketTaxonomy.walletNameForId(repWalletId),
                                note = r.optString("note", ""),
                                timestampMillis = ts
                            )
                        )
                        val isLent = entryTypesByNewId[newEntryId] != "borrowed"
                        d.adjustWalletBalance(repWalletId, if (isLent) repAmt else -repAmt)
                    }
                }
            }
            "vault" -> {
                obj.optJSONArray("vaultActivities")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val v = arr.optJSONObject(i) ?: continue
                        val rawAmt = v.optDouble("amount", 0.0)
                        val amtAbs = abs(rawAmt)
                        if (amtAbs <= 0.0) continue
                        val wId = PocketTaxonomy.resolveWalletId(v.optString("walletId", v.optString("walletName", "cash")))
                        val ts = resolveRestoredTimestamp(
                            timestampMillisRaw = if (v.has("timestampMillis")) v.optLong("timestampMillis", 0L) else null,
                            isoDate = v.optString("isoDate", "")
                        )
                        val vType = v.optString("type", "").lowercase(Locale.US)
                        val isWithdraw = vType == "vault_withdraw" || rawAmt < 0.0 ||
                            v.optString("title", "").contains("withdraw", ignoreCase = true)
                        val fromId = if (isWithdraw) "savings" else wId
                        val toId = if (isWithdraw) wId else "savings"
                        val key = "$fromId|$toId|$amtAbs|$ts"
                        if (seenTransferKeys.add(key)) {
                            addCrossWalletTransfer(
                                fromWalletIdOrName = fromId,
                                toWalletIdOrName = toId,
                                amountAbs = amtAbs,
                                title = v.optString("title", ""),
                                note = v.optString("subtitle", ""),
                                timestampMillis = ts
                            )
                            count++
                        }
                    }
                }
            }
        }
        return count
    }

    suspend fun importBackup(rawText: String, isJson: Boolean): Int = withContext(Dispatchers.IO) {
        val d = activeDao()
        val cleaned = rawText.removePrefix("\uFEFF").trim()
        if (cleaned.isBlank()) return@withContext 0
        var importedCount = 0

        // Auto-detect JSON cleanly even if user selected a .json file from the CSV button
        val effectiveIsJson = isJson || cleaned.startsWith("{")

        if (effectiveIsJson) {
            val obj = JSONObject(cleaned)

            // Handle scoped single-wallet / transport / people / vault JSON cleanly without wiping other accounts!
            val scope = obj.optString("scope", "").lowercase(Locale.US)
            if (scope in listOf("wallet", "transport", "people", "vault")) {
                importedCount = importScopedJson(obj)
                mirrorIfReal()
                return@withContext importedCount
            }

            // Atomic replace-restore for full snapshot so reinstalling NEVER creates duplicates or drifted balances
            val dhakaIsoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
            val dhakaDateFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
            val dhakaTimeFmt = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }
            val dhakaCommuteTimeFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).apply { timeZone = ImportPipeline.DHAKA_TZ }

            activeDb().withTransaction {
                d.clearAllTransactions()
                d.clearAllRepayments()
                d.clearPeopleEntries()
                d.clearCommuteLogs()
                d.clearVaultActivity()
                d.clearAiChatMessages()
                d.insertWallets(defaultEmptyWallets())

                val hasExplicitWallets = obj.optJSONArray("wallets")?.let { wArr ->
                    var found = false
                    for (i in 0 until wArr.length()) {
                        val w = wArr.optJSONObject(i) ?: continue
                        val id = PocketTaxonomy.resolveWalletId(w.optString("id", w.optString("name", "cash")))
                        d.setWalletBalance(id, w.optDouble("balance", 0.0))
                        found = true
                    }
                    found
                } ?: false

                if (obj.has("vaultPrincipal") && (d.getWalletById("savings")?.balance ?: 0.0) == 0.0) {
                    d.setWalletBalance("savings", obj.optDouble("vaultPrincipal", 0.0))
                }
                if (obj.has("monthlyEarningTarget")) {
                    prefsStore.setMonthlyEarningTarget(obj.optDouble("monthlyEarningTarget", 0.0))
                }
                if (obj.has("vaultGoal")) {
                    prefsStore.setVaultGoal(obj.optDouble("vaultGoal", 500_000.0))
                }
                if (obj.has("displayName")) {
                    prefsStore.setDisplayName(obj.optString("displayName", ""))
                }

                val txIdMap = mutableMapOf<Long, Long>()
                val restoredTransportTxs = mutableListOf<Pair<Long, TransactionEntity>>()
                val restoredVaultTransfers = mutableListOf<TransactionEntity>()

                obj.optJSONArray("transactions")?.let { txArr ->
                    for (i in 0 until txArr.length()) {
                        val t = txArr.optJSONObject(i) ?: continue
                        val oldTxId = t.optLong("id", -1L)
                        val walletId = PocketTaxonomy.resolveWalletId(
                            t.optString("walletId", t.optString("walletName", t.optString("wallet", "cash")))
                        )
                        val toWIdRaw = t.optString("toWalletId", t.optString("toWalletName", t.optString("to_wallet", "")))
                        val toWId = if (toWIdRaw.isNotBlank()) PocketTaxonomy.resolveWalletId(toWIdRaw) else ""
                        val amt = t.optDouble("amount", 0.0)
                        val type = t.optString("type", if (amt >= 0) "income" else "expense")
                        val cat = t.optString("category", "Others")
                        val ts = resolveRestoredTimestamp(
                            timestampMillisRaw = if (t.has("timestampMillis")) t.optLong("timestampMillis", 0L) else null,
                            isoDate = t.optString("isoDate", ""),
                            dateStr = t.optString("dateGroupLabel", t.optString("date", "")),
                            timeStr = t.optString("timeLabel", t.optString("time", "")),
                            dayOfMonth = if (t.has("dayOfMonth")) t.optInt("dayOfMonth") else null,
                            monthIndex = if (t.has("monthIndex")) t.optInt("monthIndex") else null,
                            year = if (t.has("year")) t.optInt("year") else null
                        )
                        val cal = Calendar.getInstance(ImportPipeline.DHAKA_TZ).apply { timeInMillis = ts }
                        val restoredDateLabel = dhakaDateFmt.format(Date(ts)).uppercase(Locale.US)
                        val restoredTimeLabel = t.optString("timeLabel", "").ifBlank { dhakaTimeFmt.format(Date(ts)) }
                        val isDeleted = t.optBoolean("isDeleted", false)
                        val title = t.optString("title", cat)
                        val note = t.optString("note", "")
                        val fpKind = when {
                            type == "income" -> ImportRowKind.INCOME
                            type == "transfer" && toWId == "savings" -> ImportRowKind.VAULT_DEPOSIT
                            type == "transfer" && walletId == "savings" -> ImportRowKind.VAULT_WITHDRAW
                            type == "transfer" -> ImportRowKind.TRANSFER
                            cat.equals("Transport", ignoreCase = true) -> ImportRowKind.TRANSPORT
                            else -> ImportRowKind.EXPENSE
                        }
                        val fp = t.optString("fingerprint", "").ifBlank {
                            ImportPipeline.computeFingerprint(
                                dhakaDateIso = dhakaIsoFmt.format(Date(ts)),
                                amountPaisa = PocketLedgerCalculator.toPaisa(abs(amt)),
                                kind = fpKind,
                                walletId = walletId,
                                toWalletId = toWId,
                                description = "$title $note"
                            )
                        }

                        val entity = TransactionEntity(
                            title = title,
                            category = cat,
                            walletId = walletId,
                            walletName = PocketTaxonomy.walletNameForId(walletId),
                            toWalletId = toWId,
                            toWalletName = if (toWId.isNotBlank()) PocketTaxonomy.walletNameForId(toWId) else "",
                            amount = amt,
                            type = type,
                            timestampMillis = ts,
                            dateGroupLabel = restoredDateLabel,
                            timeLabel = restoredTimeLabel,
                            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                            monthIndex = cal.get(Calendar.MONTH),
                            year = cal.get(Calendar.YEAR),
                            iconKey = t.optString("iconKey", PocketTaxonomy.iconKeyForCategory(cat, type)),
                            tagsCsv = t.optString("tagsCsv", ""),
                            isAiGenerated = t.optBoolean("isAiGenerated", false),
                            isDeleted = isDeleted,
                            deletedAt = if (t.isNull("deletedAt")) null else t.optLong("deletedAt"),
                            note = note,
                            fingerprint = fp
                        )
                        val newTxId = d.insertTransaction(entity)
                        if (oldTxId > 0L) txIdMap[oldTxId] = newTxId
                        if (!isDeleted && type == "expense" && cat.equals("Transport", ignoreCase = true)) {
                            restoredTransportTxs.add(newTxId to entity)
                        }
                        if (!isDeleted && type == "transfer" && (walletId == "savings" || toWId == "savings")) {
                            restoredVaultTransfers.add(entity)
                        }
                        if (!hasExplicitWallets && !isDeleted) {
                            d.adjustWalletBalance(walletId, amt)
                            if (type == "transfer" && toWId.isNotBlank()) {
                                d.adjustWalletBalance(toWId, abs(amt))
                            }
                        }
                        importedCount++
                    }
                }

                val peopleIdMap = mutableMapOf<Long, Long>()
                val peopleByNewId = mutableMapOf<Long, PeopleEntryEntity>()
                obj.optJSONArray("peopleLedger")?.let { pArr ->
                    for (i in 0 until pArr.length()) {
                        val p = pArr.optJSONObject(i) ?: continue
                        val oldId = p.optLong("id", -1L)
                        val wId = PocketTaxonomy.resolveWalletId(
                            p.optString("originWalletId", p.optString("originWalletName", p.optString("wallet", "cash")))
                        )
                        val ts = resolveRestoredTimestamp(
                            timestampMillisRaw = if (p.has("timestampMillis")) p.optLong("timestampMillis", 0L) else null,
                            isoDate = p.optString("isoDate", "")
                        )
                        val personName = p.optString("personName", "Contact")
                        val entryType = p.optString("entryType", "lent")
                        val principal = abs(p.optDouble("principalAmount", 0.0))
                        val adjustOrigin = p.optBoolean("adjustOriginWallet", true)
                        val isDeleted = p.optBoolean("isDeleted", false)
                        val note = p.optString("note", "")
                        val fp = p.optString("fingerprint", "").ifBlank {
                            ImportPipeline.computeFingerprint(
                                dhakaDateIso = dhakaIsoFmt.format(Date(ts)),
                                amountPaisa = PocketLedgerCalculator.toPaisa(principal),
                                kind = if (entryType.equals("borrowed", ignoreCase = true)) ImportRowKind.BORROWED else ImportRowKind.LENT,
                                walletId = wId,
                                toWalletId = "",
                                description = "$personName $note"
                            )
                        }
                        val entity = PeopleEntryEntity(
                            personName = personName,
                            entryType = entryType,
                            principalAmount = principal,
                            originWalletId = wId,
                            originWalletName = PocketTaxonomy.walletNameForId(wId),
                            adjustOriginWallet = adjustOrigin,
                            note = note,
                            isDeleted = isDeleted,
                            deletedAt = if (p.isNull("deletedAt")) null else p.optLong("deletedAt"),
                            timestampMillis = ts,
                            fingerprint = fp
                        )
                        val newId = d.insertPeopleEntry(entity)
                        if (oldId > 0L) peopleIdMap[oldId] = newId
                        peopleByNewId[newId] = entity
                        if (!hasExplicitWallets && !isDeleted && adjustOrigin) {
                            val originDelta = if (entryType.equals("lent", ignoreCase = true)) -principal else principal
                            d.adjustWalletBalance(wId, originDelta)
                        }
                        importedCount++
                    }
                }

                obj.optJSONArray("peopleRepayments")?.let { rArr ->
                    for (i in 0 until rArr.length()) {
                        val r = rArr.optJSONObject(i) ?: continue
                        val mappedParentId = peopleIdMap[r.optLong("peopleEntryId", -1L)] ?: continue
                        val wId = PocketTaxonomy.resolveWalletId(r.optString("walletId", r.optString("walletName", "cash")))
                        val repAmt = abs(r.optDouble("amount", 0.0))
                        val ts = resolveRestoredTimestamp(
                            timestampMillisRaw = if (r.has("timestampMillis")) r.optLong("timestampMillis", 0L) else null,
                            isoDate = r.optString("isoDate", "")
                        )
                        d.insertRepayment(
                            PeopleRepaymentEntity(
                                peopleEntryId = mappedParentId,
                                amount = repAmt,
                                walletId = wId,
                                walletName = PocketTaxonomy.walletNameForId(wId),
                                note = r.optString("note", ""),
                                timestampMillis = ts
                            )
                        )
                        val parent = peopleByNewId[mappedParentId]
                        if (!hasExplicitWallets && parent != null && !parent.isDeleted) {
                            val repDelta = if (parent.entryType.equals("lent", ignoreCase = true)) repAmt else -repAmt
                            d.adjustWalletBalance(wId, repDelta)
                        }
                    }
                }

                val linkedTxIdsUsed = mutableSetOf<Long>()
                obj.optJSONArray("commuteLogs")?.let { cArr ->
                    for (i in 0 until cArr.length()) {
                        val c = cArr.optJSONObject(i) ?: continue
                        val wId = PocketTaxonomy.resolveWalletId(
                            c.optString("walletId", c.optString("walletName", c.optString("wallet", "cash")))
                        )
                        val ts = resolveRestoredTimestamp(
                            timestampMillisRaw = if (c.has("timestampMillis")) c.optLong("timestampMillis", 0L) else null,
                            isoDate = c.optString("isoDate", ""),
                            dayOfMonth = if (c.has("dayOfMonth")) c.optInt("dayOfMonth") else null,
                            monthIndex = if (c.has("monthIndex")) c.optInt("monthIndex") else null,
                            year = if (c.has("year")) c.optInt("year") else null
                        )
                        val cal = Calendar.getInstance(ImportPipeline.DHAKA_TZ).apply { timeInMillis = ts }
                        val mode = c.optString("mode", "Rickshaw")
                        val fare = abs(c.optDouble("fare", 0.0))
                        val routeNote = c.optString("routeNote", "")
                        val isDeleted = c.optBoolean("isDeleted", false)
                        val oldLinkedId = c.optLong("linkedTransactionId", 0L)
                        var mappedLinkedId = if (oldLinkedId > 0L) txIdMap[oldLinkedId] ?: 0L else 0L
                        if (mappedLinkedId == 0L && !isDeleted) {
                            val match = restoredTransportTxs.firstOrNull { (id, tx) ->
                                id !in linkedTxIdsUsed &&
                                    tx.walletId == wId &&
                                    abs(abs(tx.amount) - fare) < 0.01 &&
                                    tx.timestampMillis == ts
                            }
                            if (match != null) mappedLinkedId = match.first
                        }
                        if (mappedLinkedId > 0L) linkedTxIdsUsed.add(mappedLinkedId)

                        val fp = c.optString("fingerprint", "").ifBlank {
                            ImportPipeline.computeFingerprint(
                                dhakaDateIso = dhakaIsoFmt.format(Date(ts)),
                                amountPaisa = PocketLedgerCalculator.toPaisa(fare),
                                kind = ImportRowKind.TRANSPORT,
                                walletId = wId,
                                toWalletId = "",
                                description = "$mode • $routeNote"
                            )
                        }
                        d.insertCommuteLog(
                            CommuteLogEntity(
                                mode = mode,
                                fare = fare,
                                routeNote = routeNote,
                                iconKey = c.optString("iconKey", PocketTaxonomy.iconKeyForTransportMode(mode)),
                                walletId = wId,
                                walletName = PocketTaxonomy.walletNameForId(wId),
                                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                                monthIndex = cal.get(Calendar.MONTH),
                                year = cal.get(Calendar.YEAR),
                                timeLabel = c.optString("timeLabel", "").ifBlank { dhakaCommuteTimeFmt.format(Date(ts)) },
                                linkedTransactionId = mappedLinkedId,
                                isDeleted = isDeleted,
                                deletedAt = if (c.isNull("deletedAt")) null else c.optLong("deletedAt"),
                                timestampMillis = ts,
                                fingerprint = fp
                            )
                        )
                        importedCount++
                    }
                }

                // Guarantee every restored active Transport transaction has a Commute Hub row
                restoredTransportTxs.forEach { (txId, tx) ->
                    if (txId !in linkedTxIdsUsed) {
                        val mode = PocketTaxonomy.inferTransportMode("${tx.title} ${tx.note}")
                        d.insertCommuteLog(
                            CommuteLogEntity(
                                mode = mode,
                                fare = abs(tx.amount),
                                routeNote = tx.title,
                                iconKey = PocketTaxonomy.iconKeyForTransportMode(mode),
                                walletId = tx.walletId,
                                walletName = tx.walletName,
                                dayOfMonth = tx.dayOfMonth,
                                monthIndex = tx.monthIndex,
                                year = tx.year,
                                timeLabel = dhakaCommuteTimeFmt.format(Date(tx.timestampMillis)),
                                linkedTransactionId = txId,
                                timestampMillis = tx.timestampMillis,
                                fingerprint = tx.fingerprint
                            )
                        )
                    }
                }

                var activeVaultCount = 0
                obj.optJSONArray("vaultActivities")?.let { vArr ->
                    for (i in 0 until vArr.length()) {
                        val v = vArr.optJSONObject(i) ?: continue
                        val wId = PocketTaxonomy.resolveWalletId(
                            v.optString("walletId", v.optString("walletName", v.optString("wallet", "cash")))
                        )
                        val ts = resolveRestoredTimestamp(
                            timestampMillisRaw = if (v.has("timestampMillis")) v.optLong("timestampMillis", 0L) else null,
                            isoDate = v.optString("isoDate", "")
                        )
                        val amt = v.optDouble("amount", 0.0)
                        val title = v.optString("title", "Vault Entry")
                        val subtitle = v.optString("subtitle", "")
                        val isDeleted = v.optBoolean("isDeleted", false)
                        val fp = v.optString("fingerprint", "").ifBlank {
                            ImportPipeline.computeFingerprint(
                                dhakaDateIso = dhakaIsoFmt.format(Date(ts)),
                                amountPaisa = PocketLedgerCalculator.toPaisa(abs(amt)),
                                kind = if (amt >= 0.0) ImportRowKind.VAULT_DEPOSIT else ImportRowKind.VAULT_WITHDRAW,
                                walletId = if (amt >= 0.0) wId else "savings",
                                toWalletId = if (amt >= 0.0) "savings" else wId,
                                description = "$title $subtitle"
                            )
                        }
                        d.insertVaultActivity(
                            VaultActivityEntity(
                                title = title,
                                subtitle = subtitle,
                                amount = amt,
                                walletId = wId,
                                walletName = PocketTaxonomy.walletNameForId(wId),
                                iconKey = v.optString("iconKey", "savings"),
                                isDeleted = isDeleted,
                                deletedAt = if (v.isNull("deletedAt")) null else v.optLong("deletedAt"),
                                timestampMillis = ts,
                                fingerprint = fp
                            )
                        )
                        if (!isDeleted) activeVaultCount++
                        importedCount++
                    }
                }

                // Synthesize vault activities from Vault transfers if older snapshot omitted vaultActivities
                if (activeVaultCount == 0 && restoredVaultTransfers.isNotEmpty()) {
                    restoredVaultTransfers.forEach { tx ->
                        val isDeposit = tx.toWalletId == "savings"
                        val counterpartyId = if (isDeposit) tx.walletId else tx.toWalletId
                        val counterpartyName = PocketTaxonomy.walletNameForId(counterpartyId)
                        d.insertVaultActivity(
                            VaultActivityEntity(
                                title = if (isDeposit) "Deposit from $counterpartyName" else "Withdraw to $counterpartyName",
                                subtitle = "${tx.dateGroupLabel} • ${tx.title}",
                                amount = if (isDeposit) abs(tx.amount) else -abs(tx.amount),
                                walletId = counterpartyId,
                                walletName = counterpartyName,
                                iconKey = if (isDeposit) "savings" else "swap_horiz",
                                timestampMillis = tx.timestampMillis,
                                fingerprint = tx.fingerprint
                            )
                        )
                    }
                }
            }
        } else {
            val allLines = cleaned.lines().filter { it.isNotBlank() }
            if (allLines.isEmpty()) return@withContext 0

            val headerCols = parseCsvLine(allLines.first()).map { it.lowercase(Locale.US).trim() }
            val hasHeader = headerCols.any { it in listOf("date", "iso_date", "amount_bdt", "fare_bdt", "category", "wallet", "type", "mode") }
            val dataLines = if (hasHeader) allLines.drop(1) else allLines

            // Header-driven column resolution with graceful backward compatibility for 13-col, 10-col, and 8/9-col CSVs
            fun idxOf(vararg names: String): Int = names.firstNotNullOfOrNull { n -> headerCols.indexOf(n).takeIf { it >= 0 } } ?: -1

            // Detect Transport / Commute CSV (`mode` + `fare_bdt`)
            val isTransportCsv = idxOf("fare_bdt") >= 0 && idxOf("mode") >= 0
            if (isTransportCsv) {
                val isoIdx = idxOf("iso_date")
                val dateIdx = idxOf("date")
                val timeIdx = idxOf("time")
                val tsIdx = idxOf("timestamp_ms", "timestampmillis", "timestamp")
                val modeIdx = idxOf("mode")
                val fareIdx = idxOf("fare_bdt", "fare")
                val walletIdx = idxOf("wallet")
                val routeIdx = idxOf("route_note", "route", "note")
                val cal = Calendar.getInstance()
                val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)

                dataLines.forEach { line ->
                    val cols = parseCsvLine(line)
                    if (cols.size >= 6) {
                        val restoredTs = resolveRestoredTimestamp(
                            timestampMillisRaw = if (tsIdx >= 0) cols.getOrElse(tsIdx) { "" }.toLongOrNull() else null,
                            isoDate = if (isoIdx >= 0) cols.getOrElse(isoIdx) { "" } else "",
                            dateStr = if (dateIdx >= 0) cols.getOrElse(dateIdx) { "" } else "",
                            timeStr = if (timeIdx >= 0) cols.getOrElse(timeIdx) { "" } else ""
                        )
                        cal.timeInMillis = restoredTs
                        val mode = cols.getOrElse(modeIdx) { "Rickshaw" }.ifBlank { "Rickshaw" }
                        val fare = abs(cols.getOrElse(fareIdx) { "0" }.replace(",", "").toDoubleOrNull() ?: 0.0)
                        val wId = PocketTaxonomy.resolveWalletId(if (walletIdx >= 0) cols.getOrElse(walletIdx) { "Cash" } else "Cash")
                        val routeNote = if (routeIdx >= 0) cols.getOrElse(routeIdx) { "" }.ifBlank { "$mode commute" } else "$mode commute"
                        d.insertCommuteLog(
                            CommuteLogEntity(
                                mode = mode,
                                fare = fare,
                                routeNote = routeNote,
                                iconKey = "pedal_bike",
                                walletId = wId,
                                walletName = PocketTaxonomy.walletNameForId(wId),
                                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                                monthIndex = cal.get(Calendar.MONTH),
                                year = cal.get(Calendar.YEAR),
                                timeLabel = if (timeIdx >= 0 && cols.getOrElse(timeIdx) { "" }.isNotBlank()) cols[timeIdx] else timeFmt.format(Date(restoredTs)),
                                timestampMillis = restoredTs
                            )
                        )
                        importedCount++
                    }
                }
                mirrorIfReal()
                return@withContext importedCount
            }

            val isoIdx = idxOf("iso_date")
            val dateIdx = idxOf("date")
            val timeIdx = idxOf("time")
            val tsIdx = idxOf("timestamp_ms", "timestampmillis", "timestamp")
            val typeIdx = idxOf("type")
            val catIdx = idxOf("category")
            val walletIdx = idxOf("wallet", "from_wallet")
            val toWalletIdx = idxOf("to_wallet")
            val titleIdx = idxOf("title", "description")
            val amountIdx = idxOf("amount_bdt", "amount")
            val noteIdx = idxOf("note", "notes")

            dataLines.forEach { line ->
                val cols = parseCsvLine(line)
                if (cols.size >= 8) {
                    val isRich13 = tsIdx >= 0 || cols.size >= 13
                    val hasToWallet10 = toWalletIdx >= 0 || cols.size >= 10

                    val isoDate = if (isoIdx >= 0) cols.getOrElse(isoIdx) { "" } else if (isRich13) cols.getOrElse(1) { "" } else ""
                    val dateStr = when {
                        dateIdx >= 0 -> cols.getOrElse(dateIdx) { "" }
                        isRich13 -> cols.getOrElse(3) { "" }
                        else -> cols.getOrElse(1) { "" }
                    }
                    val timeStr = when {
                        timeIdx >= 0 -> cols.getOrElse(timeIdx) { "" }
                        isRich13 -> cols.getOrElse(4) { "" }
                        else -> cols.getOrElse(2) { "" }
                    }
                    val tsRaw = when {
                        tsIdx >= 0 -> cols.getOrElse(tsIdx) { "" }.toLongOrNull()
                        isRich13 -> cols.getOrElse(5) { "" }.toLongOrNull()
                        else -> null
                    }
                    val restoredTs = resolveRestoredTimestamp(
                        timestampMillisRaw = tsRaw,
                        isoDate = isoDate,
                        dateStr = dateStr,
                        timeStr = timeStr
                    )

                    val type = when {
                        typeIdx >= 0 -> cols.getOrElse(typeIdx) { "expense" }
                        isRich13 -> cols.getOrElse(6) { "expense" }
                        else -> cols.getOrElse(3) { "expense" }
                    }.ifBlank { "expense" }.lowercase(Locale.US)

                    val category = when {
                        catIdx >= 0 -> cols.getOrElse(catIdx) { "Others" }
                        isRich13 -> cols.getOrElse(7) { "Others" }
                        else -> cols.getOrElse(4) { "Others" }
                    }.ifBlank { "Others" }

                    val wallet = when {
                        walletIdx >= 0 -> cols.getOrElse(walletIdx) { "Cash" }
                        isRich13 -> cols.getOrElse(8) { "Cash" }
                        else -> cols.getOrElse(5) { "Cash" }
                    }.ifBlank { "Cash" }

                    val toWallet = when {
                        toWalletIdx >= 0 -> cols.getOrElse(toWalletIdx) { "" }
                        isRich13 -> cols.getOrElse(9) { "" }
                        hasToWallet10 -> cols.getOrElse(6) { "" }
                        else -> ""
                    }

                    val title = when {
                        titleIdx >= 0 -> cols.getOrElse(titleIdx) { category }
                        isRich13 -> cols.getOrElse(10) { category }
                        hasToWallet10 -> cols.getOrElse(7) { category }
                        else -> cols.getOrElse(6) { category }
                    }.ifBlank { category }

                    val amount = when {
                        amountIdx >= 0 -> cols.getOrElse(amountIdx) { "0" }
                        isRich13 -> cols.getOrElse(11) { "0" }
                        hasToWallet10 -> cols.getOrElse(8) { "0" }
                        else -> cols.getOrElse(7) { "0" }
                    }.replace(",", "").toDoubleOrNull() ?: 0.0

                    val note = when {
                        noteIdx >= 0 -> cols.getOrElse(noteIdx) { "" }
                        isRich13 -> cols.getOrElse(12) { "" }
                        hasToWallet10 -> cols.getOrElse(9) { "" }
                        else -> cols.getOrElse(8) { "" }
                    }

                    if (amount != 0.0) {
                        if (type == "transfer" && toWallet.isNotBlank()) {
                            addCrossWalletTransfer(
                                fromWalletIdOrName = wallet,
                                toWalletIdOrName = toWallet,
                                amountAbs = abs(amount),
                                title = title,
                                note = note,
                                timestampMillis = restoredTs
                            )
                        } else {
                            addTransaction(
                                title = title,
                                category = category,
                                walletIdOrName = wallet,
                                amountAbs = abs(amount),
                                type = type,
                                timestampMillis = restoredTs,
                                note = note
                            )
                        }
                        importedCount++
                    }
                }
            }
        }

        mirrorIfReal()
        importedCount
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    sb.append('"')
                    i++
                }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    result.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(c)
            }
            i++
        }
        result.add(sb.toString().trim())
        return result
    }
}
