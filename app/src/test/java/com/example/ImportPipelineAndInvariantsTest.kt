package com.example

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupScope
import com.example.data.BdtFormatter
import com.example.data.ImportCommitOutcome
import com.example.data.ImportParseOutcome
import com.example.data.ImportPipeline
import com.example.data.ImportRowKind
import com.example.data.PocketLedgerCalculator
import com.example.data.PocketRepository
import com.example.data.local.CommuteLogEntity
import com.example.data.local.PocketDatabase
import com.example.data.local.PocketPreferencesStore
import com.example.data.local.PocketTaxonomy
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.ui.LedgerFilterState
import com.example.ui.PocketUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImportPipelineAndInvariantsTest {

    private lateinit var context: Context
    private lateinit var realDb: PocketDatabase
    private lateinit var demoDb: PocketDatabase
    private lateinit var prefsStore: PocketPreferencesStore
    private lateinit var repository: PocketRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        realDb = Room.inMemoryDatabaseBuilder(context, PocketDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        demoDb = Room.inMemoryDatabaseBuilder(context, PocketDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefsStore = PocketPreferencesStore(context)
        repository = PocketRepository(context, realDb, demoDb, prefsStore)
        runBlocking {
            prefsStore.setDemoMode(false)
            repository.ensureInitializedEmpty()
            repository.resetAllDataToZero()
        }
    }

    @After
    fun tearDown() {
        realDb.close()
        demoDb.close()
    }

    @Test
    fun `bangla digits currency and negative parentheses convert to exact paisa`() {
        val a = ImportPipeline.parseAmountToPaisa("৳১,২৫০.৫০")
        assertNotNull(a)
        assertEquals(125_050L, a!!.absPaisa)
        assertFalse(a.wasNegative)

        val b = ImportPipeline.parseAmountToPaisa("(৫০০.২৫)")
        assertNotNull(b)
        assertEquals(50_025L, b!!.absPaisa)
        assertTrue(b.wasNegative)

        val c = ImportPipeline.parseAmountToPaisa("-৳1,200")
        assertNotNull(c)
        assertEquals(120_000L, c!!.absPaisa)
        assertTrue(c.wasNegative)
    }

    @Test
    fun `date normalization infers consistent DD-MM vs MM-DD and defaults ambiguous dates to Dhaka day-first`() {
        // Ambiguous file -> Bangladesh day-first DD/MM -> 05/06/2026 = June 5, 2026
        assertTrue(ImportPipeline.detectDayFirstForFile(listOf("05/06/2026", "01/02/2026")))
        val ambiguous = ImportPipeline.parseDhakaDate(dateStr = "05/06/2026", dayFirst = true)
        assertEquals("2026-06-05", ambiguous.dhakaDateIso)

        // File containing second part > 12 -> consistent MM/DD across the whole file
        assertFalse(ImportPipeline.detectDayFirstForFile(listOf("05/18/2026", "05/06/2026")))
        val mmDd = ImportPipeline.parseDhakaDate(dateStr = "05/06/2026", dayFirst = false)
        assertEquals("2026-05-06", mmDd.dhakaDateIso)

        // File containing first part > 12 -> consistent DD/MM across the whole file
        assertTrue(ImportPipeline.detectDayFirstForFile(listOf("22/03/2026", "05/06/2026")))
        val iso = ImportPipeline.parseDhakaDate(isoDate = "2026-12-13T18:30:00")
        assertEquals("2026-12-13", iso.dhakaDateIso)
    }

    @Test
    fun `csv handles UTF-8 BOM quoted commas newlines and rejects bad rows naming field and index`() {
        val csv = "\uFEFFdate,type,category,wallet,title,amount_bdt,note\r\n" +
            "\"13/12/2026\",\"expense\",\"Food\",\"bKash\",\"Kacchi, Dhanmondi\",\"680\",\"Line 1\nLine 2\"\r\n"
        val okOutcome = ImportPipeline.analyzeBytes(csv.toByteArray(Charsets.UTF_8), "valid.csv")
        assertTrue(okOutcome is ImportParseOutcome.Success)
        val row = (okOutcome as ImportParseOutcome.Success).preview.rows.single()
        assertEquals("Kacchi, Dhanmondi", row.title)
        assertEquals("Line 1\nLine 2", row.note)
        assertEquals(68_000L, row.amountPaisa)
        assertEquals("bkash", row.walletId)

        val badCsv = "date,type,category,wallet,title,amount_bdt\r\n13/12/2026,expense,Food,Cash,Lunch,not_a_number\r\n"
        val badOutcome = ImportPipeline.analyzeBytes(badCsv.toByteArray(Charsets.UTF_8), "bad.csv")
        assertTrue(badOutcome is ImportParseOutcome.Failure)
        val failure = badOutcome as ImportParseOutcome.Failure
        assertEquals(2, failure.rowIndex)
        assertTrue(failure.field.contains("amount", ignoreCase = true))

        val badJson = """{"unexpected_root": [1, 2, 3]}"""
        val jsonFail = ImportPipeline.analyzeBytes(badJson.toByteArray(Charsets.UTF_8), "bad.json")
        assertTrue(jsonFail is ImportParseOutcome.Failure)
    }

    @Test
    fun `wallet aliases resolve Bangla and English names and map unknown wallets to others with warning`() {
        val (bkash, bkashUnknown) = PocketTaxonomy.resolveWalletAlias("বিকাশ")
        assertEquals("bkash", bkash)
        assertFalse(bkashUnknown)

        val (nagad, nagadUnknown) = PocketTaxonomy.resolveWalletAlias("নগদ")
        assertEquals("nagad", nagad)
        assertFalse(nagadUnknown)

        val (rocket, rocketUnknown) = PocketTaxonomy.resolveWalletAlias("Rocket Wallet")
        assertEquals("others", rocket)
        assertFalse(rocketUnknown)

        val (others, isUnknown) = PocketTaxonomy.resolveWalletAlias("Payoneer Cryptic")
        assertEquals("others", others)
        assertTrue(isUnknown)
    }

    @Test
    fun `conflicting sign and type routes to Needs Review and Apply-to-Similar fixes matching rows`() {
        val csv = """
            date,type,category,wallet,title,amount_bdt
            13/12/2026,income,Others,Cash,Weird Cafe,-500
            14/12/2026,income,Others,bKash,Weird Cafe,-350
        """.trimIndent()
        val outcome = ImportPipeline.analyzeCsvText(csv, "conflict.csv")
        assertTrue(outcome is ImportParseOutcome.Success)
        val preview = (outcome as ImportParseOutcome.Success).preview
        assertEquals(2, preview.summary.needsReviewCount)
        assertEquals(0, preview.summary.readyCount)

        val firstId = preview.rows.first().rowId
        val fixed = ImportPipeline.applyReviewFix(
            preview = preview,
            rowId = firstId,
            newKind = ImportRowKind.EXPENSE,
            newCategory = "Food",
            newWalletId = "cash",
            applyToSimilar = true
        )
        assertEquals(0, fixed.summary.needsReviewCount)
        assertEquals(2, fixed.summary.readyCount)
        assertTrue(fixed.rows.all { it.kind == ImportRowKind.EXPENSE && it.category == "Food" })
    }

    @Test
    fun `two-leg internal transfer pairs collapse into single transfer excluded from income and expense`() {
        val csv = """
            date,type,wallet,title,amount_bdt
            13/12/2026,transfer,Cash,Transfer to bKash,-2000
            13/12/2026,transfer,bKash,Transfer from Cash,2000
        """.trimIndent()
        val outcome = ImportPipeline.analyzeCsvText(csv, "transfers.csv") as ImportParseOutcome.Success
        val preview = outcome.preview
        assertEquals(1, preview.rows.size)
        val tx = preview.rows.single()
        assertEquals(ImportRowKind.TRANSFER, tx.kind)
        assertEquals("cash", tx.walletId)
        assertEquals("bkash", tx.toWalletId)
        assertTrue(tx.isPairedTransfer)
        assertEquals(200_000L, tx.amountPaisa)
        assertEquals(0, preview.summary.incomeCount)
        assertEquals(0, preview.summary.expenseCount)
        assertEquals(1, preview.summary.transferCount)
    }

    @Test
    fun `transport keywords route to Transport while house rent avoids false positive Transport match`() {
        val csv = """
            date,type,category,wallet,title,amount_bdt
            13/12/2026,expense,,Cash,Rickshaw to Farmgate,60
            13/12/2026,expense,,bKash,মেট্রো ভাড়া উত্তরা,50
            13/12/2026,expense,,Bank,বাসা ভাড়া ১৮০০০,18000
            13/12/2026,expense,,Bank,House rent December,18000
            13/12/2026,expense,,Cash,Flat rent & Mess bill,9500
        """.trimIndent()
        val preview = (ImportPipeline.analyzeCsvText(csv, "routing.csv") as ImportParseOutcome.Success).preview
        assertEquals(5, preview.rows.size)

        val rickshaw = preview.rows[0]
        val metro = preview.rows[1]
        val bashaVara = preview.rows[2]
        val houseRent = preview.rows[3]
        val flatRent = preview.rows[4]

        assertEquals(ImportRowKind.TRANSPORT, rickshaw.kind)
        assertEquals("Transport", rickshaw.category)
        assertEquals("Rickshaw", rickshaw.transportMode)

        assertEquals(ImportRowKind.TRANSPORT, metro.kind)
        assertEquals("Transport", metro.category)
        assertEquals("Metro", metro.transportMode)

        assertEquals(ImportRowKind.EXPENSE, bashaVara.kind)
        assertEquals("Rent", bashaVara.category)
        assertEquals(ImportRowKind.EXPENSE, houseRent.kind)
        assertEquals("Rent", houseRent.category)
        assertEquals(ImportRowKind.EXPENSE, flatRent.kind)
        assertEquals("Rent", flatRent.category)
    }

    @Test
    fun `compact South Asian formatter formats Lakhs and Crores cleanly in English and Bangla`() {
        assertEquals("৳12.5L", BdtFormatter.formatCompactSouthAsian(1_250_000.0, isBangla = false))
        assertEquals("৳1.2Cr", BdtFormatter.formatCompactSouthAsian(12_000_000.0, isBangla = false))
        assertEquals("৳12.5 লাখ", BdtFormatter.formatCompactSouthAsian(1_250_000.0, isBangla = true))
        assertEquals("৳1.2 কোটি", BdtFormatter.formatCompactSouthAsian(12_000_000.0, isBangla = true))
        assertEquals("+৳12.5L", BdtFormatter.formatCompactSouthAsian(1_250_000.0, isBangla = false, signed = true))
    }

    @Test
    fun `atomic repository import deduplicates re-imports preserves all 4 invariants and supports complete Undo`() = runBlocking {
        val csv = """
            date,type,category,wallet,to_wallet,title,amount_bdt
            10/12/2026,income,Salary,Bank,,December Salary,50000
            11/12/2026,expense,,Cash,,Rickshaw to Farmgate,60
            11/12/2026,expense,,Cash,,Local Bus Fare,20
            12/12/2026,expense,,Bank,,বাসা ভাড়া,18000
            12/12/2026,transfer,,Cash,bKash,Cash to bKash,2000
            13/12/2026,vault_deposit,,Bank,Savings,Save to Vault,10000
            13/12/2026,income,Others,Cash,,Unfixed Conflict,-400
        """.trimIndent()
        val bytes = csv.toByteArray(Charsets.UTF_8)

        val preview = (repository.prepareImportPreview(bytes, "mix.csv") as ImportParseOutcome.Success).preview
        assertEquals(6, preview.summary.readyCount)
        assertEquals(1, preview.summary.needsReviewCount)

        val commitOutcome = repository.commitImportPreview(preview)
        assertTrue(commitOutcome is ImportCommitOutcome.Success)
        val success = commitOutcome as ImportCommitOutcome.Success
        assertTrue(success.reconcileReport.passed)
        assertEquals(4, success.reconcileReport.checks.size)
        assertTrue(success.reconcileReport.checks.all { it.passed })

        val wallets = repository.wallets.first().associateBy { it.id }
        // Bank: +50000 - 18000 - 10000 = 22000
        assertEquals(22_000.0, wallets["bank"]!!.balance, 0.01)
        // Cash: -60 - 20 - 2000 = -2080
        assertEquals(-2_080.0, wallets["cash"]!!.balance, 0.01)
        // bKash: +2000
        assertEquals(2_000.0, wallets["bkash"]!!.balance, 0.01)
        // Savings Vault: +10000
        assertEquals(10_000.0, wallets["savings"]!!.balance, 0.01)

        // Transport Invariant: 60 + 20 = 80 matches both Transport txs and commute_logs
        val transportSummary = PocketLedgerCalculator.computeTransportMonthSummary(
            transactions = repository.activeTransactions.first(),
            commuteLogs = repository.activeCommuteLogs.first(),
            year = 2026,
            monthIndex = 11 // December = 11
        )
        assertEquals(80.0, transportSummary.totalMonthlySpend, 0.01)
        assertEquals(2, transportSummary.tripCount)

        // Cashflow Invariant: transfers & unfixed conflict excluded -> Income 50000, Expense 18080, Net 31920
        val cashflow = PocketLedgerCalculator.computeCashflow(repository.activeTransactions.first(), "All")
        assertEquals(50_000.0, cashflow.earned, 0.01)
        assertEquals(18_080.0, cashflow.spent, 0.01)
        assertEquals(31_920.0, cashflow.net, 0.01)

        // Re-importing same file detects all 6 committed rows as duplicates
        val rePreview = (repository.prepareImportPreview(bytes, "mix.csv") as ImportParseOutcome.Success).preview
        assertEquals(6, rePreview.summary.duplicateCount)
        assertEquals(0, rePreview.summary.readyCount)

        // Full Batch Undo restores exact 0.00 state and keeps all 4 invariants passing
        assertTrue(repository.undoImportBatch(success.batch.batchId))
        val afterUndoWallets = repository.wallets.first()
        assertTrue(afterUndoWallets.all { it.balance == 0.0 })
        assertTrue(repository.activeTransactions.first().isEmpty())
        assertTrue(repository.activeCommuteLogs.first().isEmpty())
        assertTrue(repository.activeVaultActivities.first().isEmpty())
        assertTrue(repository.runReconcileCheck().passed)
    }

    @Test
    fun `invariant checker detects drift and Room transaction rollback leaves database clean on failure`() = runBlocking {
        // Seed one valid transaction first
        repository.addTransaction("Initial Salary", "Salary", "bank", 5000.0, "income")
        val beforeCount = repository.activeTransactions.first().size
        val beforeBank = repository.wallets.first().first { it.id == "bank" }.balance

        // Simulate mid-import failure inside withTransaction -> guarantees zero partial writes
        runCatching {
            realDb.withTransaction {
                realDb.pocketDao().insertTransaction(
                    TransactionEntity(
                        title = "Partial Leak",
                        category = "Food",
                        walletId = "cash",
                        walletName = "Cash",
                        amount = -250.0,
                        type = "expense",
                        timestampMillis = System.currentTimeMillis(),
                        dateGroupLabel = "TODAY",
                        timeLabel = "12:00 PM",
                        dayOfMonth = 13,
                        monthIndex = 11,
                        year = 2026,
                        iconKey = "restaurant"
                    )
                )
                throw IllegalStateException("Forced mid-batch failure")
            }
        }
        assertEquals(beforeCount, repository.activeTransactions.first().size)
        assertEquals(beforeBank, repository.wallets.first().first { it.id == "bank" }.balance, 0.001)

        // Also confirm PocketLedgerCalculator.verifyInvariants flags each drift class explicitly
        val brokenReport = PocketLedgerCalculator.verifyInvariants(
            wallets = listOf(WalletEntity("cash", "Cash", "Cash", 999.0, "positive", "payments")),
            transactions = emptyList(),
            commuteLogs = listOf(
                CommuteLogEntity(
                    mode = "Bus", fare = 25.0, routeNote = "Unlinked", iconKey = "directions_bus",
                    walletId = "cash", walletName = "Cash", dayOfMonth = 13, monthIndex = 11,
                    year = 2026, timeLabel = "12:00 PM", timestampMillis = 1L
                )
            ),
            vaultActivities = emptyList(),
            peopleItems = emptyList()
        )
        assertFalse(brokenReport.passed)
        assertTrue(brokenReport.checks.any { it.name.contains("Wallet") && !it.passed })
        assertTrue(brokenReport.checks.any { it.name.contains("Transport") && !it.passed })
    }

    private fun dhakaTimestamp(year: Int, monthOneBased: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(ImportPipeline.DHAKA_TZ).apply {
            clear()
            timeZone = ImportPipeline.DHAKA_TZ
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthOneBased - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `full separated ZIP snapshot restores all 6 wallets transport people vault dates and invariants after wipe`() = runBlocking {
        val ts1 = dhakaTimestamp(2026, 12, 8, 10, 30)
        val ts2 = dhakaTimestamp(2026, 12, 9, 14, 15)
        val ts3 = dhakaTimestamp(2026, 12, 10, 9, 45)
        val ts4 = dhakaTimestamp(2026, 12, 11, 18, 0)

        repository.addTransaction("Monthly Salary", "Salary", "bank", 60_000.0, "income", ts1)
        repository.addTransaction("Grocery Bazar", "Bazar", "bkash", 2_500.0, "expense", ts1)
        repository.addCrossWalletTransfer("bank", "bkash", 10_000.0, "Bank to bKash", timestampMillis = ts2)
        repository.addCrossWalletTransfer("bkash", "nagad", 3_000.0, "bKash to Nagad", timestampMillis = ts2)
        repository.addCrossWalletTransfer("bank", "others", 4_000.0, "Bank to Card", timestampMillis = ts2)
        repository.logCommute("Metro", 60.0, "Uttara to Farmgate", "train", "nagad", ts3)
        repository.logCommute("Rickshaw", 40.0, "Home to Station", "pedal_bike", "cash", ts3)
        repository.addCrossWalletTransfer("bank", "savings", 15_000.0, "Vault Deposit", timestampMillis = ts4)
        val lentId = repository.addPeopleEntry("Tanvir Ahmed", "lent", 5_000.0, "bkash", true, "Dinner split", ts4)
        val lentEntry = repository.activePeopleWithHistory.first().first { it.entry.id == lentId }.entry
        repository.recordPeopleRepayment(lentEntry, 2_000.0, "cash", "Partial return")

        assertTrue(repository.runReconcileCheck().passed)

        val zipBytes = repository.exportSeparatedZipBytes()
        repository.resetAllDataToZero()
        assertTrue(repository.wallets.first().all { it.balance == 0.0 })

        val outcome = repository.prepareImportPreview(zipBytes, "pocket_separated_backup.zip")
        assertTrue(outcome is ImportParseOutcome.Success)
        val preview = (outcome as ImportParseOutcome.Success).preview
        assertTrue(preview.isFullSnapshotBackup)
        assertNotNull(preview.fullSnapshotRawJson)

        val restoredCount = repository.importBackup(preview.fullSnapshotRawJson!!, isJson = true)
        assertTrue(restoredCount > 0)

        val wallets = repository.wallets.first().associateBy { it.id }
        assertEquals(1_960.0, wallets["cash"]!!.balance, 0.01)
        assertEquals(-500.0, wallets["bkash"]!!.balance, 0.01)
        assertEquals(2_940.0, wallets["nagad"]!!.balance, 0.01)
        assertEquals(31_000.0, wallets["bank"]!!.balance, 0.01)
        assertEquals(15_000.0, wallets["savings"]!!.balance, 0.01)
        assertEquals(4_000.0, wallets["others"]!!.balance, 0.01)

        val commutes = repository.activeCommuteLogs.first()
        assertEquals(2, commutes.size)
        val metro = commutes.first { it.mode == "Metro" }
        assertEquals("nagad", metro.walletId)
        assertEquals(60.0, metro.fare, 0.01)
        assertEquals(10, metro.dayOfMonth)
        assertTrue(metro.linkedTransactionId > 0L)

        val people = repository.activePeopleWithHistory.first()
        assertEquals(1, people.size)
        assertEquals("bkash", people.single().entry.originWalletId)
        assertEquals(3_000.0, people.single().remainingAmount, 0.01)
        assertTrue(people.single().isPartial)

        val vaultActs = repository.activeVaultActivities.first()
        assertEquals(1, vaultActs.size)
        assertEquals(15_000.0, vaultActs.single().amount, 0.01)
        assertEquals("bank", vaultActs.single().walletId)

        val report = repository.runReconcileCheck()
        assertTrue(report.summary, report.passed)
    }

    @Test
    fun `separated multi-file ZIP merge and scoped JSON CSV backups preserve non-cash wallets transport people and vault`() = runBlocking {
        val ts1 = dhakaTimestamp(2026, 12, 8, 11, 0)
        val ts2 = dhakaTimestamp(2026, 12, 9, 16, 30)
        val ts3 = dhakaTimestamp(2026, 12, 10, 9, 15)

        repository.addTransaction("Freelance Client", "Freelance", "bank", 40_000.0, "income", ts1)
        repository.addTransaction("Tea & Snacks", "Food", "bkash", 350.0, "expense", ts1)
        repository.addCrossWalletTransfer("bank", "nagad", 5_000.0, "Top up Nagad", timestampMillis = ts2)
        repository.logCommute("Bus", 50.0, "Mirpur Express", "directions_bus", "nagad", ts3)
        repository.addCrossWalletTransfer("bank", "savings", 8_000.0, "Emergency Vault", timestampMillis = ts3)
        val pId = repository.addPeopleEntry("Nadia Islam", "lent", 2_000.0, "bkash", true, "Book share", ts2)
        val pEntry = repository.activePeopleWithHistory.first().first { it.entry.id == pId }.entry
        repository.recordPeopleRepayment(pEntry, 500.0, "bkash", "First part")

        // Export individual scoped artifacts before wipe
        val bkashJson = repository.exportWalletJson("bkash").toByteArray(Charsets.UTF_8)
        val peopleCsv = repository.exportScopedBackup(BackupScope.PEOPLE, isJson = false).second
        val vaultCsv = repository.exportScopedBackup(BackupScope.VAULT, isJson = false).second
        val fullZipBytes = repository.exportSeparatedZipBytes()

        // Build a separated ZIP WITHOUT _restore/full_snapshot_v4.json to test multi-file ZIP merge
        val baos = ByteArrayOutputStream()
        ZipInputStream(ByteArrayInputStream(fullZipBytes)).use { zis ->
            ZipOutputStream(baos).use { zos ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && !entry.name.endsWith("full_snapshot_v4.json")) {
                        zos.putNextEntry(ZipEntry(entry.name))
                        zos.write(zis.readBytes())
                        zos.closeEntry()
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
        val separatedOnlyZip = baos.toByteArray()

        // 1. Scoped bKash JSON is NOT misclassified as a full snapshot and preserves bkash wallet
        val bkashPreview = (repository.prepareImportPreview(bkashJson, "bkash_ledger.json") as ImportParseOutcome.Success).preview
        assertFalse(bkashPreview.isFullSnapshotBackup)
        assertTrue(bkashPreview.rows.all { it.walletId == "bkash" })

        // 2. Wipe and restore via separated multi-file ZIP merge (commitImportPreview)
        repository.resetAllDataToZero()
        val zipPreview = (repository.prepareImportPreview(separatedOnlyZip, "separated.zip") as ImportParseOutcome.Success).preview
        assertFalse(zipPreview.isFullSnapshotBackup)
        val zipCommit = repository.commitImportPreview(zipPreview)
        assertTrue(zipCommit is ImportCommitOutcome.Success)
        assertTrue((zipCommit as ImportCommitOutcome.Success).reconcileReport.passed)

        val walletsAfterZip = repository.wallets.first().associateBy { it.id }
        assertEquals(-1_850.0, walletsAfterZip["bkash"]!!.balance, 0.01)
        assertEquals(4_950.0, walletsAfterZip["nagad"]!!.balance, 0.01)
        assertEquals(27_000.0, walletsAfterZip["bank"]!!.balance, 0.01)
        assertEquals(8_000.0, walletsAfterZip["savings"]!!.balance, 0.01)
        assertEquals(1, repository.activeCommuteLogs.first().size)
        assertEquals("nagad", repository.activeCommuteLogs.first().single().walletId)
        assertEquals(1_500.0, repository.activePeopleWithHistory.first().single().remainingAmount, 0.01)

        // 3. Wipe and import standalone People CSV + Vault CSV -> preserves origin wallets, repayments, and Savings Vault
        repository.resetAllDataToZero()
        val peoplePreview = (repository.prepareImportPreview(peopleCsv, "people.csv") as ImportParseOutcome.Success).preview
        assertEquals(1, peoplePreview.summary.readyCount)
        assertEquals("bkash", peoplePreview.rows.single().walletId)
        assertTrue(repository.commitImportPreview(peoplePreview) is ImportCommitOutcome.Success)
        val restoredPerson = repository.activePeopleWithHistory.first().single()
        assertEquals("bkash", restoredPerson.entry.originWalletId)
        assertEquals(500.0, restoredPerson.repaidTotal, 0.01)
        assertEquals(1_500.0, restoredPerson.remainingAmount, 0.01)

        val vaultPreview = (repository.prepareImportPreview(vaultCsv, "vault.csv") as ImportParseOutcome.Success).preview
        assertEquals(1, vaultPreview.summary.readyCount)
        assertEquals(ImportRowKind.VAULT_DEPOSIT, vaultPreview.rows.single().kind)
        assertEquals("bank", vaultPreview.rows.single().walletId)
        assertTrue(repository.commitImportPreview(vaultPreview) is ImportCommitOutcome.Success)
        val walletsAfterVault = repository.wallets.first().associateBy { it.id }
        assertEquals(8_000.0, walletsAfterVault["savings"]!!.balance, 0.01)
        assertEquals(-8_000.0, walletsAfterVault["bank"]!!.balance, 0.01)
        assertEquals(0.0, walletsAfterVault["cash"]!!.balance, 0.01)
        assertTrue(repository.runReconcileCheck().passed)
    }

    @Test
    fun `transaction display helpers prioritize handwritten description and save note as title when title blank`() = runBlocking {
        val foodTx = TransactionEntity(
            title = "Food",
            category = "Food",
            walletId = "cash",
            walletName = "Cash",
            amount = -100.0,
            type = "expense",
            timestampMillis = 1_765_000_000_000L,
            dateGroupLabel = "08 DEC 2026",
            timeLabel = "04:00 PM",
            dayOfMonth = 8,
            monthIndex = 11,
            year = 2026,
            iconKey = "restaurant",
            note = "tea with friends"
        )
        assertEquals("tea with friends", foodTx.displayPrimaryTitle())
        assertEquals("", foodTx.displayExtraNote())

        val detailedTx = foodTx.copy(title = "Evening Snack", note = "tea with friends")
        assertEquals("Evening Snack", detailedTx.displayPrimaryTitle())
        assertEquals("tea with friends", detailedTx.displayExtraNote())

        repository.addTransaction(
            title = "",
            category = "Food",
            walletIdOrName = "cash",
            amountAbs = 100.0,
            type = "expense",
            note = "tea with friends"
        )
        val saved = repository.activeTransactions.first().single()
        assertEquals("tea with friends", saved.title)
        assertEquals("tea with friends", saved.displayPrimaryTitle())
    }

    @Test
    fun `deep analytics computes multi-day series, wallet splits, purposes, commute share, and ledger hides transport by default`() = runBlocking {
        repository.resetAllDataToZero()
        val now = 1_765_500_000_000L
        val dayMs = 86_400_000L
        repository.addTransaction(
            title = "Salary",
            category = "Salary",
            walletIdOrName = "bank",
            amountAbs = 10_000.0,
            type = "income",
            timestampMillis = now - 9 * dayMs
        )
        repository.addTransaction(
            title = "Tea with friends",
            category = "Food",
            walletIdOrName = "bkash",
            amountAbs = 300.0,
            type = "expense",
            note = "Tea with friends",
            timestampMillis = now - 8 * dayMs
        )
        repository.logCommute(
            mode = "Bus",
            fare = 40.0,
            routeNote = "Motijheel",
            iconKey = "directions_bus",
            walletIdOrName = "cash",
            timestampMillis = now - 2 * dayMs
        )
        repository.logCommute(
            mode = "Rickshaw",
            fare = 65.0,
            routeNote = "Mirpur -> Farmgate",
            iconKey = "pedal_bike",
            walletIdOrName = "cash",
            timestampMillis = now
        )
        repository.logCommute(
            mode = "Rickshaw",
            fare = 30.0,
            routeNote = "Rickshaw trip",
            iconKey = "pedal_bike",
            walletIdOrName = "cash",
            timestampMillis = now
        )
        repository.logCommute(
            mode = "Bus",
            fare = 20.0,
            routeNote = "Bus commute",
            iconKey = "directions_bus",
            walletIdOrName = "cash",
            timestampMillis = now
        )

        val wallets = repository.wallets.first()
        val txs = repository.activeTransactions.first()
        val logs = repository.activeCommuteLogs.first()
        val people = repository.activePeopleWithHistory.first()

        val deep = PocketLedgerCalculator.computeDeepAnalytics(
            transactions = txs,
            commuteLogs = logs,
            peopleItems = people,
            wallets = wallets,
            coreActiveBalance = 9_545.0,
            monthlyEarningTarget = 20_000.0,
            period = "All",
            nowMillis = now + dayMs
        )

        assertEquals(455.0, deep.summary.cashflow.spent, 0.01)
        assertEquals(155.0, deep.commute.totalSpend, 0.01)
        assertEquals(4, deep.commute.tripCount)
        assertEquals(34, deep.commute.shareOfSpendPct)
        // Continuous daily series fills quiet days across the 10-day span
        assertTrue(deep.dailySeries.size >= 10)
        assertTrue(deep.dailySeries.zipWithNext().all { (a, b) -> a.isoDate < b.isoDate })
        assertEquals("bkash", deep.outgoingByWallet.first().walletId)
        assertEquals("bank", deep.incomingByWallet.single().walletId)
        assertEquals(6, deep.walletHoldings.size)
        assertTrue(deep.insights.isNotEmpty())
        assertNotNull(deep.runwayDays)

        // Purposes include both incoming (Salary) and outgoing (Tea with friends) + ONE consolidated generic Transport
        assertEquals("Salary", deep.topPurposes.first().title)
        assertTrue(deep.topPurposes.first().isIncome)
        assertTrue(deep.topPurposes.any { !it.isIncome && it.title == "Tea with friends" })
        val consolidatedTransport = deep.topPurposes.filter { it.isConsolidatedTransport }
        assertEquals(1, consolidatedTransport.size)
        assertEquals(50.0, consolidatedTransport.single().amount, 0.01)
        assertEquals(2, consolidatedTransport.single().txCount)
        assertTrue(deep.commute.topRoutes.any { it.first == "Mirpur -> Farmgate" })
        assertTrue(deep.commute.topRoutes.any { it.first == "Motijheel" })

        val genericRickshawTx = txs.first { it.note == "Rickshaw trip" }
        val namedRouteTx = txs.first { it.note == "Mirpur -> Farmgate" }
        assertEquals("Rickshaw Ride", PocketLedgerCalculator.formatCleanTransportTitle(genericRickshawTx))
        assertEquals("Rickshaw • Mirpur -> Farmgate", PocketLedgerCalculator.formatCleanTransportTitle(namedRouteTx))

        // Newest commute trip appears at index 0
        val commuteSummary = PocketLedgerCalculator.computeTransportMonthSummary(
            transactions = txs,
            commuteLogs = logs,
            year = logs.first().year,
            monthIndex = logs.first().monthIndex
        )
        assertTrue(commuteSummary.monthLogs.zipWithNext().all { (a, b) -> a.timestampMillis >= b.timestampMillis })

        // Ledger isolates Transport trips by default while keeping Food; toggling includes all
        val defaultLedger = PocketUiState(transactions = txs, ledgerFilter = LedgerFilterState()).filteredTransactions
        assertEquals(2, defaultLedger.size)
        assertTrue(defaultLedger.none { it.category == "Transport" })

        val expandedLedger = PocketUiState(
            transactions = txs,
            ledgerFilter = LedgerFilterState(includeTransportInLedger = true)
        ).filteredTransactions
        assertEquals(6, expandedLedger.size)
    }
}
