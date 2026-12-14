package com.example.data

import com.example.data.local.PocketTaxonomy
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.roundToLong

enum class ImportRowKind(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer"),
    VAULT_DEPOSIT("Vault Deposit"),
    VAULT_WITHDRAW("Vault Withdraw"),
    LENT("Lent (পাওনা)"),
    BORROWED("Borrowed (দেনা)"),
    TRANSPORT("Transport"),
    NEEDS_REVIEW("Needs Review")
}

data class ImportRepaymentSeed(
    val amountPaisa: Long,
    val walletId: String,
    val note: String = "",
    val timestampMillis: Long = 0L
)

data class ImportPreviewRow(
    val rowId: String,
    val sourceRowNumber: Int,
    val title: String,
    val note: String,
    val category: String,
    val kind: ImportRowKind,
    val walletId: String,
    val toWalletId: String = "",
    val amountPaisa: Long,
    val dhakaDateIso: String,
    val timestampMillis: Long,
    val transportMode: String = "",
    val personName: String = "",
    val fingerprint: String,
    val sourceId: String = "",
    val isDuplicate: Boolean = false,
    val needsReviewReason: String = "",
    val warning: String = "",
    val adjustOriginWallet: Boolean = false,
    val isPairedTransfer: Boolean = false,
    val repayments: List<ImportRepaymentSeed> = emptyList()
) {
    val amountBdt: Double get() = amountPaisa / 100.0
    val isNeedsReview: Boolean get() = kind == ImportRowKind.NEEDS_REVIEW
    val isInsertable: Boolean get() = !isDuplicate && !isNeedsReview && (amountPaisa > 0L || (kind == ImportRowKind.TRANSPORT && transportMode == "On Foot"))
}

data class ImportPreviewSummary(
    val totalRowsFound: Int,
    val readyCount: Int,
    val duplicateCount: Int,
    val needsReviewCount: Int,
    val incomeCount: Int,
    val incomeTotalPaisa: Long,
    val expenseCount: Int,
    val expenseTotalPaisa: Long,
    val transportCount: Int,
    val transportTotalPaisa: Long,
    val transferCount: Int,
    val transferTotalPaisa: Long,
    val vaultCount: Int,
    val vaultTotalPaisa: Long,
    val lentCount: Int,
    val lentTotalPaisa: Long,
    val borrowedCount: Int,
    val borrowedTotalPaisa: Long
)

data class ImportPreviewData(
    val fileName: String,
    val formatLabel: String,
    val rows: List<ImportPreviewRow>,
    val warnings: List<String>,
    val isFullSnapshotBackup: Boolean = false,
    val fullSnapshotRawJson: String? = null
) {
    val summary: ImportPreviewSummary
        get() {
            val ready = rows.filter { it.isInsertable }
            val incomeRows = ready.filter { it.kind == ImportRowKind.INCOME }
            val expenseRows = ready.filter { it.kind == ImportRowKind.EXPENSE || it.kind == ImportRowKind.TRANSPORT }
            val transportRows = ready.filter { it.kind == ImportRowKind.TRANSPORT }
            val transferRows = ready.filter { it.kind == ImportRowKind.TRANSFER }
            val vaultRows = ready.filter { it.kind == ImportRowKind.VAULT_DEPOSIT || it.kind == ImportRowKind.VAULT_WITHDRAW }
            val lentRows = ready.filter { it.kind == ImportRowKind.LENT }
            val borrowedRows = ready.filter { it.kind == ImportRowKind.BORROWED }
            return ImportPreviewSummary(
                totalRowsFound = rows.size,
                readyCount = ready.size,
                duplicateCount = rows.count { it.isDuplicate },
                needsReviewCount = rows.count { !it.isDuplicate && it.isNeedsReview },
                incomeCount = incomeRows.size,
                incomeTotalPaisa = incomeRows.sumOf { it.amountPaisa },
                expenseCount = expenseRows.size,
                expenseTotalPaisa = expenseRows.sumOf { it.amountPaisa },
                transportCount = transportRows.size,
                transportTotalPaisa = transportRows.sumOf { it.amountPaisa },
                transferCount = transferRows.size,
                transferTotalPaisa = transferRows.sumOf { it.amountPaisa },
                vaultCount = vaultRows.size,
                vaultTotalPaisa = vaultRows.sumOf { it.amountPaisa },
                lentCount = lentRows.size,
                lentTotalPaisa = lentRows.sumOf { it.amountPaisa },
                borrowedCount = borrowedRows.size,
                borrowedTotalPaisa = borrowedRows.sumOf { it.amountPaisa }
            )
        }
}

sealed interface ImportParseOutcome {
    data class Success(val preview: ImportPreviewData) : ImportParseOutcome
    data class Failure(
        val field: String,
        val rowIndex: Int? = null,
        val message: String
    ) : ImportParseOutcome
}

data class ParsedAmount(
    val absPaisa: Long,
    val wasNegative: Boolean
)

/**
 * Deterministic Phase D import pipeline:
 * D1 Parse & Detect (JSON / CSV / ZIP)
 * D2 Normalize (Bangla digits, paisa minor units, Asia/Dhaka date consistency, wallet aliases)
 * D3 Classify & Two-leg transfer pairing + conflict "Needs review"
 * D4 Transport routing with Rent false-positive exclusions
 * D5 SHA-256 Dedupe fingerprint & preview review fixes
 */
object ImportPipeline {

    val DHAKA_TZ: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    private val expenseKeywords = setOf(
        "expense", "spent", "spend", "debit", "dr", "cost", "out", "paid", "payment",
        "ব্যয়", "খরচ", "খরচ হয়েছে"
    )
    private val incomeKeywords = setOf(
        "income", "earning", "earned", "salary", "credit", "cr", "in", "received", "deposit_income",
        "আয়", "ইনকাম", "বেতন"
    )
    private val transferKeywords = setOf(
        "transfer", "wallet move", "wallet_move", "move", "contra", "internal transfer",
        "ট্রান্সফার", "স্থানান্তর"
    )
    private val lentKeywords = setOf(
        "lent", "paona", "receivable", "পাওনা", "ধার দেওয়া"
    )
    private val borrowedKeywords = setOf(
        "borrowed", "dena", "loan", "debt", "payable", "দেনা", "ধার নেওয়া"
    )
    private val vaultDepositKeywords = setOf(
        "vault_deposit", "savings_deposit", "save", "deposit to savings", "vault in",
        "সেভিংসে জমা", "ভল্টে জমা"
    )
    private val vaultWithdrawKeywords = setOf(
        "vault_withdraw", "savings_withdraw", "withdraw from savings", "vault out",
        "সেভিংস থেকে তোলা", "ভল্ট থেকে তোলা"
    )

    private data class RawImportRow(
        val rowNumber: Int,
        val sourceId: String = "",
        val title: String = "",
        val note: String = "",
        val categoryRaw: String = "",
        val typeRaw: String = "",
        val amountRaw: String = "",
        val dateRaw: String = "",
        val timeRaw: String = "",
        val isoDateRaw: String = "",
        val timestampRaw: Long? = null,
        val walletRaw: String = "",
        val toWalletRaw: String = "",
        val transportModeRaw: String = "",
        val personNameRaw: String = "",
        val adjustOriginWallet: Boolean = false,
        val dayOfMonth: Int? = null,
        val monthIndex: Int? = null,
        val year: Int? = null,
        val repayments: List<ImportRepaymentSeed> = emptyList()
    )

    // ─── D2 Helpers ──────────────────────────────────────────────────────────

    fun normalizeBanglaDigits(raw: String): String {
        if (raw.isEmpty()) return raw
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch in '\u09E6'..'\u09EF') {
                sb.append(('0'.code + (ch.code - '\u09E6'.code)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseAmountToPaisa(rawInput: String): ParsedAmount? {
        var s = normalizeBanglaDigits(rawInput).trim()
        if (s.isEmpty()) return null

        var negative = false
        if (s.startsWith("(") && s.endsWith(")")) {
            negative = true
            s = s.substring(1, s.length - 1).trim()
        }
        if (s.startsWith("-") || s.startsWith("\u2212")) {
            negative = true
            s = s.substring(1).trim()
        } else if (s.startsWith("+")) {
            s = s.substring(1).trim()
        }

        // Strip currency markers, commas, spaces
        s = s.replace("৳", "")
            .replace("BDT", "", ignoreCase = true)
            .replace("Taka", "", ignoreCase = true)
            .replace("টাকা", "")
            .replace("Tk.", "", ignoreCase = true)
            .replace("Tk", "", ignoreCase = true)
            .replace(",", "")
            .replace(" ", "")
            .trim()

        if (s.startsWith("-") || s.startsWith("\u2212")) {
            negative = true
            s = s.substring(1).trim()
        }

        if (s.isEmpty()) return null
        val numeric = s.toDoubleOrNull() ?: return null
        if (numeric.isNaN() || numeric.isInfinite()) return null

        val paisa = (abs(numeric) * 100.0).roundToLong()
        return ParsedAmount(absPaisa = paisa, wasNegative = negative || numeric < 0.0)
    }

    /**
     * Scans all slash/dash dates in a file to determine consistent DD/MM vs MM/DD ordering.
     * Defaults to Bangladesh standard day-first (true) whenever ambiguous (all parts <= 12).
     */
    fun detectDayFirstForFile(rawDates: List<String>): Boolean {
        val numericRegex = Regex("^(\\d{1,2})[/-](\\d{1,2})[/-](\\d{2,4})$")
        var sawFirstGt12 = false
        var sawSecondGt12 = false
        for (raw in rawDates) {
            val clean = normalizeBanglaDigits(raw).trim().substringBefore("T").substringBefore(" ")
            val m = numericRegex.matchEntire(clean) ?: continue
            val first = m.groupValues[1].toIntOrNull() ?: continue
            val second = m.groupValues[2].toIntOrNull() ?: continue
            if (first > 12) sawFirstGt12 = true
            if (second > 12) sawSecondGt12 = true
        }
        return when {
            sawFirstGt12 -> true
            sawSecondGt12 -> false
            else -> true // Bangladesh day-first default
        }
    }

    data class NormalizedDate(
        val timestampMillis: Long,
        val dhakaDateIso: String,
        val warning: String = ""
    )

    fun parseDhakaDate(
        timestampMillisRaw: Long? = null,
        isoDate: String = "",
        dateStr: String = "",
        timeStr: String = "",
        dayOfMonth: Int? = null,
        monthIndex: Int? = null,
        year: Int? = null,
        dayFirst: Boolean = true,
        fallbackMillis: Long = System.currentTimeMillis()
    ): NormalizedDate {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = DHAKA_TZ }

        if (timestampMillisRaw != null && timestampMillisRaw > 0L) {
            val ms = if (timestampMillisRaw < 10_000_000_000L) timestampMillisRaw * 1000L else timestampMillisRaw
            return NormalizedDate(ms, isoFmt.format(Date(ms)))
        }

        val cleanIso = normalizeBanglaDigits(isoDate).trim()
        val cleanDate = normalizeBanglaDigits(dateStr).trim()
        val cleanTime = normalizeBanglaDigits(timeStr).trim()

        // Try ISO YYYY-MM-DD[THH:mm:ss...]
        val isoCandidate = when {
            cleanIso.matches(Regex("^\\d{4}-\\d{1,2}-\\d{1,2}.*")) -> cleanIso
            cleanDate.matches(Regex("^\\d{4}[-/]\\d{1,2}[-/]\\d{1,2}.*")) -> cleanDate.replace('/', '-')
            else -> ""
        }
        if (isoCandidate.isNotEmpty()) {
            val parts = isoCandidate.substringBefore("T").substringBefore(" ").split("-")
            if (parts.size == 3) {
                val y = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                val d = parts[2].toIntOrNull()
                if (y != null && m in 1..12 && d in 1..31) {
                    val cal = buildDhakaCalendar(y, m!! - 1, d!!, cleanTime.ifBlank {
                        isoCandidate.substringAfter("T", "").substringAfter(" ", "")
                    })
                    return NormalizedDate(cal.timeInMillis, isoFmt.format(cal.time))
                }
            }
        }

        // Numeric A/B/Y or A-B-Y
        val numMatch = Regex("^(\\d{1,2})[/-](\\d{1,2})[/-](\\d{2,4}).*$")
            .matchEntire(cleanDate.substringBefore(" "))
        if (numMatch != null) {
            val p1 = numMatch.groupValues[1].toIntOrNull() ?: 1
            val p2 = numMatch.groupValues[2].toIntOrNull() ?: 1
            var y = numMatch.groupValues[3].toIntOrNull() ?: 2026
            if (y < 100) y += 2000

            val (day, month) = when {
                p1 > 12 -> p1 to p2
                p2 > 12 -> p2 to p1
                dayFirst -> p1 to p2
                else -> p2 to p1
            }
            if (month in 1..12 && day in 1..31) {
                val cal = buildDhakaCalendar(y, month - 1, day, cleanTime)
                return NormalizedDate(cal.timeInMillis, isoFmt.format(cal.time))
            }
        }

        // Named month patterns (e.g., "14 Dec 2026", "MON, 14 DEC 2026", "Dec 14, 2026")
        val namedFormats = listOf("EEE, dd MMM yyyy", "dd MMM yyyy", "dd MMMM yyyy", "MMM dd, yyyy", "dd MMM")
        for (pattern in namedFormats) {
            val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = DHAKA_TZ
                isLenient = false
            }
            val parsed = runCatching { fmt.parse(cleanDate) }.getOrNull()
            if (parsed != null) {
                val tmp = Calendar.getInstance(DHAKA_TZ).apply { time = parsed }
                val yr = if (pattern == "dd MMM") {
                    Calendar.getInstance(DHAKA_TZ).get(Calendar.YEAR)
                } else tmp.get(Calendar.YEAR)
                val cal = buildDhakaCalendar(yr, tmp.get(Calendar.MONTH), tmp.get(Calendar.DAY_OF_MONTH), cleanTime)
                return NormalizedDate(cal.timeInMillis, isoFmt.format(cal.time))
            }
        }

        if (year != null && monthIndex != null && dayOfMonth != null && year >= 2000 && monthIndex in 0..11 && dayOfMonth in 1..31) {
            val cal = buildDhakaCalendar(year, monthIndex, dayOfMonth, cleanTime)
            return NormalizedDate(cal.timeInMillis, isoFmt.format(cal.time))
        }

        val fbCal = Calendar.getInstance(DHAKA_TZ).apply { timeInMillis = fallbackMillis }
        val warn = if (cleanDate.isNotBlank() || cleanIso.isNotBlank()) {
            "Unrecognized date '${cleanDate.ifBlank { cleanIso }}' defaulted to today (Asia/Dhaka)"
        } else ""
        return NormalizedDate(fbCal.timeInMillis, isoFmt.format(fbCal.time), warn)
    }

    private fun buildDhakaCalendar(year: Int, monthZeroBased: Int, day: Int, timeRaw: String): Calendar {
        val cal = Calendar.getInstance(DHAKA_TZ).apply {
            clear()
            timeZone = DHAKA_TZ
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day.coerceIn(1, 31))
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val cleanTime = timeRaw.trim()
        if (cleanTime.isNotEmpty()) {
            val timePatterns = listOf("hh:mm a", "HH:mm:ss", "HH:mm", "h:mm a")
            for (tp in timePatterns) {
                val fmt = SimpleDateFormat(tp, Locale.US).apply {
                    timeZone = DHAKA_TZ
                    isLenient = false
                }
                val parsed = runCatching { fmt.parse(cleanTime.uppercase(Locale.US)) }.getOrNull()
                if (parsed != null) {
                    val tCal = Calendar.getInstance(DHAKA_TZ).apply { time = parsed }
                    cal.set(Calendar.HOUR_OF_DAY, tCal.get(Calendar.HOUR_OF_DAY))
                    cal.set(Calendar.MINUTE, tCal.get(Calendar.MINUTE))
                    cal.set(Calendar.SECOND, tCal.get(Calendar.SECOND))
                    break
                }
            }
        }
        return cal
    }

    // ─── D5 Fingerprint ──────────────────────────────────────────────────────

    fun computeFingerprint(
        dhakaDateIso: String,
        amountPaisa: Long,
        kind: ImportRowKind,
        walletId: String,
        toWalletId: String,
        description: String,
        sourceId: String = ""
    ): String {
        val canonicalDesc = normalizeBanglaDigits(description)
            .lowercase(Locale.US)
            .replace(Regex("\\s+"), " ")
            .trim()
        val canonicalKind = when (kind) {
            ImportRowKind.TRANSPORT -> "expense"
            ImportRowKind.VAULT_DEPOSIT, ImportRowKind.VAULT_WITHDRAW -> "transfer"
            else -> kind.name.lowercase(Locale.US)
        }
        val base = "$dhakaDateIso|$amountPaisa|$canonicalKind|$walletId|$toWalletId|$canonicalDesc"
        val fullKey = if (sourceId.isNotBlank()) "$base|id:${sourceId.trim().lowercase(Locale.US)}" else base
        val digest = MessageDigest.getInstance("SHA-256").digest(fullKey.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    // ─── D1 Entry Points ─────────────────────────────────────────────────────

    fun analyzeBytes(
        bytes: ByteArray,
        fileName: String = "",
        existingFingerprints: Set<String> = emptySet(),
        isJsonHint: Boolean? = null
    ): ImportParseOutcome {
        if (bytes.isEmpty()) {
            return ImportParseOutcome.Failure(
                field = "file",
                message = "The selected file is empty (0 bytes)."
            )
        }

        val isZip = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()

        if (isZip) {
            return parseZipArchive(bytes, fileName, existingFingerprints)
        }

        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").trim()
        if (text.isBlank()) {
            return ImportParseOutcome.Failure(
                field = "file",
                message = "The file contains no readable data."
            )
        }

        val looksLikeJson = text.startsWith("{") || text.startsWith("[") ||
            (isJsonHint == true && !text.contains(",")) ||
            fileName.endsWith(".json", ignoreCase = true)

        return if (looksLikeJson) {
            analyzeJsonText(text, fileName.ifBlank { "import.json" }, existingFingerprints)
        } else {
            analyzeCsvText(text, fileName.ifBlank { "import.csv" }, existingFingerprints)
        }
    }

    private fun inferWalletFromFileName(fileName: String): String {
        val lower = fileName.lowercase(Locale.US)
        return when {
            "bkash" in lower -> "bkash"
            "nagad" in lower -> "nagad"
            "bank" in lower -> "bank"
            "savings" in lower && "vault" !in lower -> "savings"
            "others" in lower -> "others"
            "cash" in lower -> "cash"
            else -> ""
        }
    }

    private fun parseZipArchive(
        bytes: ByteArray,
        fileName: String,
        existingFingerprints: Set<String>
    ): ImportParseOutcome {
        val entries = mutableMapOf<String, String>()
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val content = zis.readBytes().toString(Charsets.UTF_8).removePrefix("\uFEFF").trim()
                        entries[entry.name.lowercase(Locale.US)] = content
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } catch (e: Exception) {
            return ImportParseOutcome.Failure(
                field = "zip",
                message = "Failed to read ZIP archive: ${e.message ?: "corrupted archive"}"
            )
        }

        val fullSnap = entries["_restore/full_snapshot_v4.json"]
            ?: entries.entries.firstOrNull { it.key.endsWith("full_snapshot_v4.json") }?.value
        if (!fullSnap.isNullOrBlank()) {
            return analyzeJsonText(fullSnap, fileName.ifBlank { "pocket_separated_backup.zip" }, existingFingerprints, formatLabel = "ZIP Snapshot")
        }

        val rawRows = mutableListOf<RawImportRow>()
        val warnings = mutableListOf<String>()
        val jsonStems = entries.keys
            .filter { it.endsWith(".json") && !it.endsWith("manifest.json") }
            .map { it.removeSuffix(".json") }
            .toSet()
        val hasSavingsWalletFile = entries.keys.any { it.startsWith("wallets/savings_ledger") }
        val hasWalletFiles = entries.keys.any { it.startsWith("wallets/") }

        fun isEmptyFileNotice(err: EitherRaw.Err): Boolean =
            err.field == "rows" && (err.message.contains("No importable rows") || err.message.contains("all data rows were empty"))

        fun mergeOrAppendRows(sourceName: String, parsedRows: List<RawImportRow>) {
            if (hasWalletFiles && sourceName.startsWith("transport/")) {
                parsedRows.forEach { tRow ->
                    val tPaisa = parseAmountToPaisa(tRow.amountRaw)?.absPaisa ?: 0L
                    val tWallet = PocketTaxonomy.resolveWalletId(tRow.walletRaw)
                    val matchIdx = rawRows.indexOfFirst { existing ->
                        val eCat = existing.categoryRaw.trim().lowercase(Locale.US)
                        val ePaisa = parseAmountToPaisa(existing.amountRaw)?.absPaisa ?: -1L
                        val eWallet = PocketTaxonomy.resolveWalletId(existing.walletRaw)
                        val sameDate = (tRow.timestampRaw != null && existing.timestampRaw == tRow.timestampRaw) ||
                            (tRow.isoDateRaw.isNotBlank() && existing.isoDateRaw == tRow.isoDateRaw)
                        eCat == "transport" && ePaisa == tPaisa && eWallet == tWallet && sameDate
                    }
                    if (matchIdx >= 0) {
                        val ex = rawRows[matchIdx]
                        rawRows[matchIdx] = ex.copy(
                            transportModeRaw = ex.transportModeRaw.ifBlank { tRow.transportModeRaw },
                            note = ex.note.ifBlank { tRow.note }
                        )
                    } else {
                        rawRows.add(tRow)
                    }
                }
            } else {
                rawRows += parsedRows
            }
        }

        // Order wallets & people before transport & vault so cross-file transport/vault deduplication works cleanly
        val orderedEntries = entries.entries.sortedWith(
            compareBy<Map.Entry<String, String>> { (k, _) ->
                when {
                    k.startsWith("wallets/") -> 0
                    k.startsWith("people/") -> 1
                    k.startsWith("transport/") -> 2
                    k.startsWith("vault/") -> 3
                    else -> 4
                }
            }.thenBy { it.key }
        )

        orderedEntries.forEach { (name, content) ->
            if (name == "manifest.json" || name.endsWith("/manifest.json")) return@forEach
            if (hasSavingsWalletFile && name.startsWith("vault/")) return@forEach
            if (name.endsWith(".json")) {
                when (val outcome = parseJsonToRawRows(content)) {
                    is EitherRaw.Err -> {
                        if (!isEmptyFileNotice(outcome)) {
                            return ImportParseOutcome.Failure(outcome.field, outcome.rowIndex, "$name: ${outcome.message}")
                        }
                    }
                    is EitherRaw.Ok -> {
                        mergeOrAppendRows(name, outcome.rows)
                        warnings += outcome.warnings
                    }
                }
            } else if (name.endsWith(".csv")) {
                // When both <stem>.json and <stem>.csv exist in a separated ZIP, parse JSON only to avoid duplicating records
                val stem = name.removeSuffix(".csv")
                if (stem in jsonStems) return@forEach
                when (val outcome = parseCsvToRawRows(content, name)) {
                    is EitherRaw.Err -> {
                        if (!isEmptyFileNotice(outcome)) {
                            return ImportParseOutcome.Failure(outcome.field, outcome.rowIndex, "$name: ${outcome.message}")
                        }
                    }
                    is EitherRaw.Ok -> {
                        mergeOrAppendRows(name, outcome.rows)
                        warnings += outcome.warnings
                    }
                }
            }
        }

        if (rawRows.isEmpty()) {
            return ImportParseOutcome.Failure(
                field = "zip",
                message = "No supported JSON or CSV transaction files found inside the ZIP archive."
            )
        }
        return ImportParseOutcome.Success(
            buildPreview(
                fileName = fileName.ifBlank { "backup.zip" },
                formatLabel = "ZIP",
                rawRows = rawRows,
                initialWarnings = warnings,
                existingFingerprints = existingFingerprints
            )
        )
    }

    fun analyzeJsonText(
        rawText: String,
        fileName: String = "import.json",
        existingFingerprints: Set<String> = emptySet(),
        formatLabel: String = "JSON"
    ): ImportParseOutcome {
        val text = rawText.removePrefix("\uFEFF").trim()
        if (!text.startsWith("{") && !text.startsWith("[")) {
            return ImportParseOutcome.Failure(
                field = "json",
                rowIndex = 1,
                message = "Invalid JSON: expected an object '{' or array '['."
            )
        }
        return when (val parsed = parseJsonToRawRows(text)) {
            is EitherRaw.Err -> ImportParseOutcome.Failure(parsed.field, parsed.rowIndex, parsed.message)
            is EitherRaw.Ok -> ImportParseOutcome.Success(
                buildPreview(
                    fileName = fileName,
                    formatLabel = formatLabel,
                    rawRows = parsed.rows,
                    initialWarnings = parsed.warnings,
                    existingFingerprints = existingFingerprints,
                    isFullSnapshotBackup = parsed.isFullSnapshotBackup,
                    fullSnapshotRawJson = if (parsed.isFullSnapshotBackup) text else null
                )
            )
        }
    }

    fun analyzeCsvText(
        rawText: String,
        fileName: String = "import.csv",
        existingFingerprints: Set<String> = emptySet()
    ): ImportParseOutcome {
        return when (val parsed = parseCsvToRawRows(rawText, fileName)) {
            is EitherRaw.Err -> ImportParseOutcome.Failure(parsed.field, parsed.rowIndex, parsed.message)
            is EitherRaw.Ok -> ImportParseOutcome.Success(
                buildPreview(
                    fileName = fileName,
                    formatLabel = "CSV",
                    rawRows = parsed.rows,
                    initialWarnings = parsed.warnings,
                    existingFingerprints = existingFingerprints
                )
            )
        }
    }

    private sealed interface EitherRaw {
        data class Ok(
            val rows: List<RawImportRow>,
            val warnings: List<String> = emptyList(),
            val isFullSnapshotBackup: Boolean = false
        ) : EitherRaw

        data class Err(
            val field: String,
            val rowIndex: Int? = null,
            val message: String
        ) : EitherRaw
    }

    private fun parseJsonToRawRows(text: String): EitherRaw {
        val rows = mutableListOf<RawImportRow>()
        val warnings = mutableListOf<String>()
        var isFullSnapshot = false
        var rowCounter = 1

        try {
            if (text.startsWith("[")) {
                val arr = JSONArray(text)
                if (arr.length() == 0) {
                    return EitherRaw.Err("json", message = "JSON array contains 0 rows.")
                }
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i)
                        ?: return EitherRaw.Err("rows[$i]", rowIndex = i + 1, message = "Row ${i + 1} is not a valid JSON object.")
                    rows.add(jsonObjectToRawTransaction(item, rowCounter++))
                }
                return EitherRaw.Ok(rows, warnings)
            }

            val obj = JSONObject(text)
            val fileScope = obj.optString("scope", "").trim().lowercase(Locale.US)
            val fileWalletFallback = optAnyString(obj, "walletId", "walletName", "wallet") ?: ""
            val knownKeys = listOf("transactions", "rows", "entries", "records", "data", "commuteLogs", "peopleLedger", "vaultActivities")
            if (knownKeys.none { obj.has(it) }) {
                val keysPreview = obj.keys().asSequence().take(5).joinToString(", ")
                return EitherRaw.Err(
                    field = "root",
                    message = "Unrecognized JSON schema (keys found: ${keysPreview.ifBlank { "none" }}). Expected 'transactions', 'rows', 'commuteLogs', 'peopleLedger', or 'vaultActivities'."
                )
            }

            isFullSnapshot = fileScope.isBlank() && obj.has("schemaVersion") && obj.has("wallets")

            val txArray = obj.optJSONArray("transactions")
                ?: obj.optJSONArray("rows")
                ?: obj.optJSONArray("entries")
                ?: obj.optJSONArray("records")
                ?: obj.optJSONArray("data")

            val txIndicesById = mutableMapOf<Long, Int>()
            val transportRowByKey = mutableMapOf<String, Int>()
            val vaultTxKeys = mutableSetOf<String>()

            if (txArray != null) {
                for (i in 0 until txArray.length()) {
                    val item = txArray.optJSONObject(i)
                        ?: return EitherRaw.Err("transactions[$i]", rowIndex = i + 1, message = "Item ${i + 1} in array is not a JSON object.")
                    if (item.optBoolean("isDeleted", false)) continue

                    val raw = jsonObjectToRawTransaction(item, rowCounter++, fileWalletFallback)
                    val idx = rows.size
                    rows.add(raw)
                    raw.sourceId.toLongOrNull()?.let { idVal ->
                        if (idVal > 0L) txIndicesById[idVal] = idx
                    }

                    val absPaisa = parseAmountToPaisa(raw.amountRaw)?.absPaisa ?: 0L
                    val lowerCat = raw.categoryRaw.trim().lowercase(Locale.US)
                    val lowerType = raw.typeRaw.trim().lowercase(Locale.US)
                    if (lowerCat == "transport" && lowerType == "expense") {
                        raw.timestampRaw?.let { ts -> transportRowByKey["$ts|$absPaisa"] = idx }
                        if (raw.isoDateRaw.isNotBlank()) transportRowByKey["${raw.isoDateRaw}|$absPaisa"] = idx
                    }
                    if (lowerCat == "vault" || lowerType in vaultDepositKeywords || lowerType in vaultWithdrawKeywords ||
                        raw.walletRaw.equals("savings", ignoreCase = true) || raw.toWalletRaw.equals("savings", ignoreCase = true)
                    ) {
                        raw.timestampRaw?.let { ts -> vaultTxKeys.add("$ts|$absPaisa") }
                        if (raw.isoDateRaw.isNotBlank()) vaultTxKeys.add("${raw.isoDateRaw}|$absPaisa")
                    }
                }
            }

            obj.optJSONArray("commuteLogs")?.let { cArr ->
                for (i in 0 until cArr.length()) {
                    val c = cArr.optJSONObject(i) ?: continue
                    if (c.optBoolean("isDeleted", false)) continue

                    val linkedId = c.optLong("linkedTransactionId", 0L)
                    val fareRaw = optAnyString(c, "fare", "fare_bdt", "amount", "amount_bdt") ?: "0"
                    val absPaisa = parseAmountToPaisa(fareRaw)?.absPaisa ?: 0L
                    val tsRaw = if (c.has("timestampMillis") && !c.isNull("timestampMillis")) {
                        c.optLong("timestampMillis", 0L).takeIf { it > 0L }
                    } else null
                    val isoRaw = optAnyString(c, "isoDate", "iso_date") ?: ""
                    val mode = optAnyString(c, "mode", "transport_mode", "vehicle") ?: "Rickshaw"
                    val note = optAnyString(c, "routeNote", "route_note", "note") ?: "$mode commute"

                    val matchedIdx = txIndicesById[linkedId]
                        ?: tsRaw?.let { transportRowByKey["$it|$absPaisa"] }
                        ?: isoRaw.takeIf { it.isNotBlank() }?.let { transportRowByKey["$it|$absPaisa"] }

                    if (matchedIdx != null && matchedIdx in rows.indices) {
                        val existing = rows[matchedIdx]
                        rows[matchedIdx] = existing.copy(
                            transportModeRaw = existing.transportModeRaw.ifBlank { mode },
                            note = existing.note.ifBlank { note }
                        )
                        continue
                    }

                    rows.add(
                        RawImportRow(
                            rowNumber = rowCounter++,
                            sourceId = optAnyString(c, "id", "sourceId") ?: "",
                            title = if (note.startsWith(mode, ignoreCase = true)) note else "$mode • $note",
                            note = note,
                            categoryRaw = "Transport",
                            typeRaw = "expense",
                            amountRaw = fareRaw,
                            dateRaw = optAnyString(c, "date", "dateGroupLabel") ?: "",
                            timeRaw = optAnyString(c, "timeLabel", "time") ?: "",
                            isoDateRaw = isoRaw,
                            timestampRaw = tsRaw,
                            walletRaw = optAnyString(c, "walletId", "walletName", "wallet")
                                ?: fileWalletFallback.ifBlank { "Cash" },
                            transportModeRaw = mode,
                            dayOfMonth = if (c.has("dayOfMonth")) c.optInt("dayOfMonth") else null,
                            monthIndex = if (c.has("monthIndex")) c.optInt("monthIndex") else null,
                            year = if (c.has("year")) c.optInt("year") else null
                        )
                    )
                }
            }

            val repaymentsByEntry = mutableMapOf<Long, MutableList<ImportRepaymentSeed>>()
            obj.optJSONArray("peopleRepayments")?.let { rArr ->
                for (i in 0 until rArr.length()) {
                    val r = rArr.optJSONObject(i) ?: continue
                    if (r.optBoolean("isDeleted", false)) continue
                    val entryId = r.optLong("peopleEntryId", -1L)
                    val amtPaisa = parseAmountToPaisa(optAnyString(r, "amount", "amount_bdt") ?: "0")?.absPaisa ?: 0L
                    if (entryId > 0L && amtPaisa > 0L) {
                        val wId = PocketTaxonomy.resolveWalletId(
                            optAnyString(r, "walletId", "walletName", "wallet") ?: "cash"
                        )
                        val rTs = if (r.has("timestampMillis") && !r.isNull("timestampMillis")) {
                            r.optLong("timestampMillis", 0L).coerceAtLeast(0L)
                        } else 0L
                        repaymentsByEntry.getOrPut(entryId) { mutableListOf() }.add(
                            ImportRepaymentSeed(
                                amountPaisa = amtPaisa,
                                walletId = wId,
                                note = optAnyString(r, "note") ?: "",
                                timestampMillis = rTs
                            )
                        )
                    }
                }
            }

            obj.optJSONArray("peopleLedger")?.let { pArr ->
                for (i in 0 until pArr.length()) {
                    val p = pArr.optJSONObject(i) ?: continue
                    if (p.optBoolean("isDeleted", false)) continue
                    val entryId = p.optLong("id", -1L)
                    val entryType = optAnyString(p, "entryType", "type") ?: "lent"
                    val person = optAnyString(p, "personName", "person", "name") ?: "Contact"
                    val originWallet = optAnyString(
                        p,
                        "originWalletId", "originWalletName", "walletId", "walletName", "wallet"
                    ) ?: fileWalletFallback.ifBlank { "Cash" }
                    rows.add(
                        RawImportRow(
                            rowNumber = rowCounter++,
                            sourceId = optAnyString(p, "id", "sourceId") ?: "",
                            title = person,
                            note = optAnyString(p, "note") ?: "",
                            categoryRaw = if (entryType.equals("borrowed", ignoreCase = true)) "Borrowed" else "Lent",
                            typeRaw = entryType,
                            amountRaw = optAnyString(p, "principalAmount", "amount", "amount_bdt") ?: "0",
                            dateRaw = optAnyString(p, "date") ?: "",
                            isoDateRaw = optAnyString(p, "isoDate", "iso_date") ?: "",
                            timestampRaw = if (p.has("timestampMillis") && !p.isNull("timestampMillis")) {
                                p.optLong("timestampMillis", 0L).takeIf { it > 0L }
                            } else null,
                            walletRaw = originWallet,
                            personNameRaw = person,
                            adjustOriginWallet = p.optBoolean("adjustOriginWallet", false),
                            repayments = if (entryId > 0L) repaymentsByEntry[entryId].orEmpty() else emptyList()
                        )
                    )
                }
            }

            obj.optJSONArray("vaultActivities")?.let { vArr ->
                for (i in 0 until vArr.length()) {
                    val v = vArr.optJSONObject(i) ?: continue
                    if (v.optBoolean("isDeleted", false)) continue
                    val amtRaw = optAnyString(v, "amount", "amount_bdt", "value") ?: "0"
                    val parsedAmt = parseAmountToPaisa(amtRaw) ?: continue
                    val absPaisa = parsedAmt.absPaisa
                    if (absPaisa <= 0L) continue
                    val tsRaw = if (v.has("timestampMillis") && !v.isNull("timestampMillis")) {
                        v.optLong("timestampMillis", 0L).takeIf { it > 0L }
                    } else null
                    val isoRaw = optAnyString(v, "isoDate", "iso_date") ?: ""
                    if ((tsRaw != null && "$tsRaw|$absPaisa" in vaultTxKeys) ||
                        (isoRaw.isNotBlank() && "$isoRaw|$absPaisa" in vaultTxKeys)
                    ) {
                        continue
                    }
                    val vTitle = optAnyString(v, "title") ?: ""
                    val vType = (optAnyString(v, "type", "tx_type", "kind") ?: "").lowercase(Locale.US)
                    val isWithdraw = vType in vaultWithdrawKeywords ||
                        parsedAmt.wasNegative ||
                        vTitle.contains("withdraw", ignoreCase = true)
                    val counterparty = optAnyString(
                        v,
                        "walletId", "walletName", "wallet", "toWalletId", "toWalletName"
                    ) ?: "Cash"
                    val cleanMag = String.format(Locale.US, "%.2f", absPaisa / 100.0)
                    rows.add(
                        RawImportRow(
                            rowNumber = rowCounter++,
                            sourceId = optAnyString(v, "id", "sourceId") ?: "",
                            title = vTitle.ifBlank { if (isWithdraw) "Withdraw from Savings" else "Deposit to Savings" },
                            note = optAnyString(v, "subtitle", "note") ?: "",
                            categoryRaw = "Vault",
                            typeRaw = if (isWithdraw) "vault_withdraw" else "vault_deposit",
                            amountRaw = cleanMag,
                            dateRaw = optAnyString(v, "date") ?: "",
                            isoDateRaw = isoRaw,
                            timestampRaw = tsRaw,
                            walletRaw = if (isWithdraw) "savings" else counterparty,
                            toWalletRaw = if (isWithdraw) counterparty else "savings"
                        )
                    )
                }
            }

            if (rows.isEmpty()) {
                return EitherRaw.Err("rows", message = "No importable rows found in JSON file.")
            }
            return EitherRaw.Ok(rows, warnings, isFullSnapshot)
        } catch (e: JSONException) {
            return EitherRaw.Err(
                field = "json",
                message = "Invalid JSON syntax: ${e.message ?: "malformed JSON"}"
            )
        }
    }

    private fun jsonObjectToRawTransaction(
        t: JSONObject,
        rowNumber: Int,
        defaultWallet: String = ""
    ): RawImportRow {
        val tsRaw = when {
            t.has("timestampMillis") && !t.isNull("timestampMillis") -> t.optLong("timestampMillis", 0L).takeIf { it > 0L }
            t.has("timestamp_ms") && !t.isNull("timestamp_ms") -> t.optLong("timestamp_ms", 0L).takeIf { it > 0L }
            t.has("timestamp") && !t.isNull("timestamp") -> t.optLong("timestamp", 0L).takeIf { it > 0L }
            else -> null
        }
        return RawImportRow(
            rowNumber = rowNumber,
            sourceId = optAnyString(t, "sourceId", "source_id", "id") ?: "",
            title = optAnyString(t, "title", "description", "desc", "merchant", "name", "particulars") ?: "",
            note = optAnyString(t, "note", "notes", "memo", "remarks") ?: "",
            categoryRaw = optAnyString(t, "category", "cat") ?: "",
            typeRaw = optAnyString(t, "type", "tx_type", "entryType", "kind", "direction") ?: "",
            amountRaw = optAnyString(t, "amount", "amount_bdt", "fare_bdt", "fare", "value") ?: "",
            dateRaw = optAnyString(t, "date", "dateGroupLabel", "tx_date") ?: "",
            timeRaw = optAnyString(t, "time", "timeLabel") ?: "",
            isoDateRaw = optAnyString(t, "isoDate", "iso_date") ?: "",
            timestampRaw = tsRaw,
            walletRaw = optAnyString(
                t,
                "walletId", "walletName", "wallet",
                "originWalletId", "originWalletName",
                "fromWalletId", "fromWalletName", "from_wallet", "source_wallet",
                "account", "accountName"
            ) ?: defaultWallet,
            toWalletRaw = optAnyString(
                t,
                "toWalletId", "toWalletName", "to_wallet", "destination_wallet", "destinationWallet"
            ) ?: "",
            transportModeRaw = optAnyString(t, "transport_mode", "transportMode", "mode", "vehicle") ?: "",
            personNameRaw = optAnyString(t, "personName", "person", "counterparty") ?: "",
            adjustOriginWallet = t.optBoolean("adjustOriginWallet", false),
            dayOfMonth = if (t.has("dayOfMonth")) t.optInt("dayOfMonth") else null,
            monthIndex = if (t.has("monthIndex")) t.optInt("monthIndex") else null,
            year = if (t.has("year")) t.optInt("year") else null
        )
    }

    private fun optAnyString(obj: JSONObject, vararg keys: String): String? {
        for (k in keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val raw = obj.opt(k)?.toString()?.trim()
                if (!raw.isNullOrEmpty() && raw != "null") return raw
            }
        }
        return null
    }

    private fun parseCsvToRawRows(rawText: String, fileName: String = ""): EitherRaw {
        val fileWalletFallback = inferWalletFromFileName(fileName)
        val text = rawText.removePrefix("\uFEFF").trim()
        val records = splitCsvRecords(text).filter { it.isNotBlank() }
        if (records.size < 2) {
            return EitherRaw.Err(
                field = "csv",
                rowIndex = 1,
                message = "CSV must include a header row and at least one data row."
            )
        }

        val headerCols = parseCsvLine(records.first()).map { it.lowercase(Locale.US).trim() }
        fun idxOf(vararg names: String): Int =
            names.firstNotNullOfOrNull { n -> headerCols.indexOf(n).takeIf { it >= 0 } } ?: -1

        val isoIdx = idxOf("iso_date", "isodate")
        val dateIdx = idxOf("date", "tx_date", "transaction_date", "দৈনিক তারিখ")
        val timeIdx = idxOf("time", "timelabel")
        val tsIdx = idxOf("timestamp_ms", "timestampmillis", "timestamp")
        val idIdx = idxOf("id", "source_id", "sourceid", "reference", "ref")
        val typeIdx = idxOf("type", "tx_type", "entry_type", "direction", "kind")
        val catIdx = idxOf("category", "cat")
        val walletIdx = idxOf(
            "wallet_id", "wallet_name", "wallet",
            "from_wallet", "from_wallet_id",
            "origin_wallet", "origin_wallet_id",
            "source_wallet", "account", "account_name", "payment_method"
        )
        val toWalletIdx = idxOf("to_wallet_id", "to_wallet_name", "to_wallet", "destination_wallet", "target_wallet")
        val titleIdx = idxOf("title", "description", "desc", "particulars", "details", "merchant")
        val amountIdx = idxOf("amount_bdt", "amount", "principal_bdt", "principal_amount", "value", "taka", "bdt")
        val fareIdx = idxOf("fare_bdt", "fare")
        val modeIdx = idxOf("mode", "transport_mode", "vehicle")
        val routeIdx = idxOf("route_note", "route")
        val noteIdx = idxOf("note", "notes", "memo", "remarks")
        val personIdx = idxOf("person", "person_name", "counterparty")
        val repaidIdx = idxOf("repaid_bdt")
        val adjustIdx = idxOf("adjust_origin_wallet")
        val subtitleIdx = idxOf("subtitle")

        val isTransportCsv = fareIdx >= 0 && modeIdx >= 0
        val isPeopleCsv = !isTransportCsv && personIdx >= 0 && idxOf("principal_bdt", "principal_amount") >= 0
        val isVaultCsv = !isTransportCsv && !isPeopleCsv && subtitleIdx >= 0 && typeIdx < 0
        val effectiveAmountIdx = if (amountIdx >= 0) amountIdx else fareIdx
        if (effectiveAmountIdx < 0) {
            return EitherRaw.Err(
                field = "amount / amount_bdt",
                rowIndex = 1,
                message = "Missing required amount column in CSV header (expected 'amount', 'amount_bdt', or 'fare_bdt')."
            )
        }
        val hasAnyDateCol = isoIdx >= 0 || dateIdx >= 0 || tsIdx >= 0
        if (!hasAnyDateCol) {
            return EitherRaw.Err(
                field = "date / iso_date",
                rowIndex = 1,
                message = "Missing required date column in CSV header (expected 'date', 'iso_date', or 'timestamp_ms')."
            )
        }

        val rows = mutableListOf<RawImportRow>()
        val warnings = mutableListOf<String>()

        records.drop(1).forEachIndexed { idx, record ->
            val rowNum = idx + 2
            val cols = parseCsvLine(record)
            if (cols.all { it.isBlank() }) return@forEachIndexed
            if (cols.size < 2) {
                return EitherRaw.Err(
                    field = "row",
                    rowIndex = rowNum,
                    message = "CSV row $rowNum has too few columns (${cols.size})."
                )
            }
            fun col(i: Int): String = if (i in cols.indices) cols[i].trim() else ""

            val rawAmt = col(effectiveAmountIdx)
            val parsedAmt = if (rawAmt.isNotBlank()) parseAmountToPaisa(rawAmt) else null
            if (rawAmt.isNotBlank() && parsedAmt == null) {
                return EitherRaw.Err(
                    field = headerCols.getOrElse(effectiveAmountIdx) { "amount" },
                    rowIndex = rowNum,
                    message = "Row $rowNum has unreadable amount '$rawAmt'."
                )
            }

            when {
                isPeopleCsv -> {
                    val personName = col(personIdx).ifBlank { col(titleIdx) }.ifBlank { "Contact" }
                    val rawEntryType = col(typeIdx).ifBlank { "lent" }
                    val originWallet = col(walletIdx).ifBlank { fileWalletFallback.ifBlank { "Cash" } }
                    val repaidPaisa = col(repaidIdx).let { parseAmountToPaisa(it) }?.absPaisa ?: 0L
                    val repSeeds = if (repaidPaisa > 0L) {
                        listOf(
                            ImportRepaymentSeed(
                                amountPaisa = repaidPaisa,
                                walletId = PocketTaxonomy.resolveWalletId(originWallet),
                                note = "Restored repayment"
                            )
                        )
                    } else emptyList()
                    val adjustOrigin = if (adjustIdx >= 0) col(adjustIdx).equals("true", ignoreCase = true) else false

                    rows.add(
                        RawImportRow(
                            rowNumber = rowNum,
                            sourceId = col(idIdx),
                            title = personName,
                            note = col(noteIdx),
                            categoryRaw = if (rawEntryType.equals("borrowed", ignoreCase = true)) "Borrowed" else "Lent",
                            typeRaw = rawEntryType,
                            amountRaw = rawAmt,
                            dateRaw = col(dateIdx),
                            timeRaw = col(timeIdx),
                            isoDateRaw = col(isoIdx),
                            timestampRaw = col(tsIdx).let { normalizeBanglaDigits(it).toLongOrNull() },
                            walletRaw = originWallet,
                            personNameRaw = personName,
                            adjustOriginWallet = adjustOrigin,
                            repayments = repSeeds
                        )
                    )
                }
                isVaultCsv -> {
                    val vTitle = col(titleIdx).ifBlank { "Vault Transfer" }
                    val isWithdraw = (parsedAmt?.wasNegative == true) || vTitle.contains("withdraw", ignoreCase = true)
                    val counterparty = col(toWalletIdx).ifBlank { col(walletIdx) }.ifBlank { fileWalletFallback.ifBlank { "Cash" } }
                    val cleanMag = parsedAmt?.let { String.format(Locale.US, "%.2f", it.absPaisa / 100.0) } ?: rawAmt
                    rows.add(
                        RawImportRow(
                            rowNumber = rowNum,
                            sourceId = col(idIdx),
                            title = vTitle,
                            note = col(noteIdx).ifBlank { col(subtitleIdx) },
                            categoryRaw = "Vault",
                            typeRaw = if (isWithdraw) "vault_withdraw" else "vault_deposit",
                            amountRaw = cleanMag,
                            dateRaw = col(dateIdx),
                            timeRaw = col(timeIdx),
                            isoDateRaw = col(isoIdx),
                            timestampRaw = col(tsIdx).let { normalizeBanglaDigits(it).toLongOrNull() },
                            walletRaw = if (isWithdraw) "savings" else counterparty,
                            toWalletRaw = if (isWithdraw) counterparty else "savings"
                        )
                    )
                }
                else -> {
                    val rawTitle = when {
                        isTransportCsv -> {
                            val m = col(modeIdx)
                            val r = col(routeIdx).ifBlank { col(noteIdx) }
                            if (r.isNotBlank()) "$m • $r" else m
                        }
                        else -> col(titleIdx)
                    }
                    val rawCat = if (isTransportCsv) "Transport" else col(catIdx)
                    val rawType = if (isTransportCsv) "expense" else col(typeIdx)
                    val rawWallet = col(walletIdx).ifBlank { fileWalletFallback }

                    rows.add(
                        RawImportRow(
                            rowNumber = rowNum,
                            sourceId = col(idIdx),
                            title = rawTitle,
                            note = col(noteIdx).ifBlank { col(routeIdx) }.ifBlank { col(subtitleIdx) },
                            categoryRaw = rawCat,
                            typeRaw = rawType,
                            amountRaw = rawAmt,
                            dateRaw = col(dateIdx),
                            timeRaw = col(timeIdx),
                            isoDateRaw = col(isoIdx),
                            timestampRaw = col(tsIdx).let { normalizeBanglaDigits(it).toLongOrNull() },
                            walletRaw = rawWallet,
                            toWalletRaw = col(toWalletIdx),
                            transportModeRaw = col(modeIdx),
                            personNameRaw = col(personIdx)
                        )
                    )
                }
            }
        }

        if (rows.isEmpty()) {
            return EitherRaw.Err(field = "rows", message = "CSV header found, but all data rows were empty.")
        }
        return EitherRaw.Ok(rows, warnings)
    }

    // ─── D2 -> D5 Unified Processing & Two-Leg Pairing ───────────────────────

    private fun buildPreview(
        fileName: String,
        formatLabel: String,
        rawRows: List<RawImportRow>,
        initialWarnings: List<String>,
        existingFingerprints: Set<String>,
        isFullSnapshotBackup: Boolean = false,
        fullSnapshotRawJson: String? = null
    ): ImportPreviewData {
        val warnings = initialWarnings.toMutableList()
        val dayFirst = detectDayFirstForFile(rawRows.map { it.dateRaw })

        data class IntermediateRow(
            val raw: RawImportRow,
            val normDate: NormalizedDate,
            val parsedAmount: ParsedAmount?,
            val walletId: String,
            val toWalletId: String,
            val walletWarning: String,
            var kind: ImportRowKind,
            var category: String,
            var transportMode: String,
            var needsReviewReason: String,
            val hadExplicitType: Boolean,
            val wasSignNegative: Boolean,
            var consumedByPair: Boolean = false,
            var isPairedTransfer: Boolean = false,
            var pairedTitleOverride: String? = null
        )

        val intermediates = rawRows.map { r ->
            val normDate = parseDhakaDate(
                timestampMillisRaw = r.timestampRaw,
                isoDate = r.isoDateRaw,
                dateStr = r.dateRaw,
                timeStr = r.timeRaw,
                dayOfMonth = r.dayOfMonth,
                monthIndex = r.monthIndex,
                year = r.year,
                dayFirst = dayFirst
            )
            if (normDate.warning.isNotBlank()) warnings.add("Row ${r.rowNumber}: ${normDate.warning}")

            val parsedAmount = parseAmountToPaisa(r.amountRaw)
            val (resolvedWallet, unknownWallet) = PocketTaxonomy.resolveWalletAlias(r.walletRaw)
            val walletWarn = if (unknownWallet) {
                "Row ${r.rowNumber}: Unknown wallet '${r.walletRaw}' mapped to Others"
            } else ""
            if (walletWarn.isNotBlank()) warnings.add(walletWarn)

            val toWalletClean = if (r.toWalletRaw.isNotBlank()) {
                PocketTaxonomy.resolveWalletAlias(r.toWalletRaw).first
            } else ""

            val cleanType = r.typeRaw.trim().lowercase(Locale.US)
            val cleanCat = r.categoryRaw.trim()
            val combinedText = "${r.categoryRaw} ${r.title} ${r.note}".trim()
            val lowerCombined = combinedText.lowercase(Locale.US)

            // Classification heuristics & conflict checks
            val explicitKind: ImportRowKind? = when {
                cleanType in vaultDepositKeywords -> ImportRowKind.VAULT_DEPOSIT
                cleanType in vaultWithdrawKeywords -> ImportRowKind.VAULT_WITHDRAW
                cleanType in transferKeywords || (toWalletClean.isNotBlank() && toWalletClean != resolvedWallet) -> {
                    when {
                        toWalletClean == "savings" -> ImportRowKind.VAULT_DEPOSIT
                        resolvedWallet == "savings" && toWalletClean.isNotBlank() -> ImportRowKind.VAULT_WITHDRAW
                        else -> ImportRowKind.TRANSFER
                    }
                }
                cleanType in lentKeywords -> ImportRowKind.LENT
                cleanType in borrowedKeywords -> ImportRowKind.BORROWED
                cleanType in incomeKeywords -> ImportRowKind.INCOME
                cleanType in expenseKeywords -> ImportRowKind.EXPENSE
                cleanType.isBlank() -> null
                else -> null
            }

            val isConflict = when {
                explicitKind == ImportRowKind.INCOME && parsedAmount?.wasNegative == true -> true
                explicitKind == ImportRowKind.EXPENSE && incomeKeywords.any { kw -> kw == cleanCat.lowercase(Locale.US) } -> true
                else -> false
            }

            val keywordKind: ImportRowKind? = when {
                vaultDepositKeywords.any { it in lowerCombined } -> ImportRowKind.VAULT_DEPOSIT
                vaultWithdrawKeywords.any { it in lowerCombined } -> ImportRowKind.VAULT_WITHDRAW
                lentKeywords.any { Regex("\\b${Regex.escape(it)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(lowerCombined) || it in lowerCombined } -> ImportRowKind.LENT
                borrowedKeywords.any { Regex("\\b${Regex.escape(it)}\\b", RegexOption.IGNORE_CASE).containsMatchIn(lowerCombined) || it in lowerCombined } -> ImportRowKind.BORROWED
                transferKeywords.any { it in lowerCombined } -> ImportRowKind.TRANSFER
                parsedAmount?.wasNegative == true -> ImportRowKind.EXPENSE
                else -> null
            }

            var kind: ImportRowKind
            var reviewReason = ""

            if (parsedAmount == null) {
                kind = ImportRowKind.NEEDS_REVIEW
                reviewReason = "Unreadable or missing amount '${r.amountRaw}'"
            } else if (isConflict) {
                kind = ImportRowKind.NEEDS_REVIEW
                reviewReason = "Type '${r.typeRaw}' conflicts with sign/category"
            } else if (cleanType.isNotBlank() && explicitKind == null) {
                kind = ImportRowKind.NEEDS_REVIEW
                reviewReason = "Unrecognized type '${r.typeRaw}'"
            } else if (explicitKind != null) {
                kind = explicitKind
            } else if (keywordKind != null) {
                kind = keywordKind
            } else {
                // Positive unsigned amount without explicit type -> only auto-classify if strong income/expense category keyword exists
                val inferredIncomeCat = PocketTaxonomy.inferCategory(combinedText, "income")
                val inferredExpenseCat = PocketTaxonomy.inferCategory(combinedText, "expense")
                when {
                    inferredIncomeCat != null && inferredExpenseCat == null -> kind = ImportRowKind.INCOME
                    inferredExpenseCat != null && inferredIncomeCat == null -> kind = ImportRowKind.EXPENSE
                    else -> {
                        kind = ImportRowKind.NEEDS_REVIEW
                        reviewReason = "Missing type for amount '${r.amountRaw}'"
                    }
                }
            }

            // D4 Transport Routing with false-positive exclusions
            var resolvedCategory = cleanCat
            var transportMode = r.transportModeRaw.trim()
            val explicitTransportCat = cleanCat.lowercase(Locale.US) in setOf(
                "transport", "transportation", "transit", "commute", "ট্রান্সপোর্ট", "যাতায়াত", "পরিবহন"
            )
            if (kind == ImportRowKind.EXPENSE) {
                val isTransport = explicitTransportCat ||
                    transportMode.isNotBlank() ||
                    PocketTaxonomy.isTransportKeyword(combinedText)
                if (isTransport) {
                    kind = ImportRowKind.TRANSPORT
                    resolvedCategory = "Transport"
                    if (transportMode.isBlank()) {
                        transportMode = PocketTaxonomy.inferTransportMode(combinedText)
                    }
                } else {
                    if (resolvedCategory.isBlank()) {
                        resolvedCategory = PocketTaxonomy.inferCategory(combinedText, "expense") ?: "Others"
                    }
                }
            } else if (kind == ImportRowKind.INCOME) {
                if (resolvedCategory.isBlank()) {
                    resolvedCategory = PocketTaxonomy.inferCategory(combinedText, "income") ?: "Others"
                }
            } else if (kind == ImportRowKind.TRANSFER) {
                if (resolvedCategory.isBlank()) resolvedCategory = "Wallet Move"
            } else if (kind == ImportRowKind.VAULT_DEPOSIT || kind == ImportRowKind.VAULT_WITHDRAW) {
                if (resolvedCategory.isBlank()) resolvedCategory = "Vault"
            } else if (kind == ImportRowKind.LENT) {
                if (resolvedCategory.isBlank()) resolvedCategory = "Lent"
            } else if (kind == ImportRowKind.BORROWED) {
                if (resolvedCategory.isBlank()) resolvedCategory = "Borrowed"
            }

            if (parsedAmount != null && parsedAmount.absPaisa == 0L && !(kind == ImportRowKind.TRANSPORT && transportMode == "On Foot")) {
                kind = ImportRowKind.NEEDS_REVIEW
                if (reviewReason.isBlank()) reviewReason = "Zero amount transaction"
            }

            IntermediateRow(
                raw = r,
                normDate = normDate,
                parsedAmount = parsedAmount,
                walletId = resolvedWallet,
                toWalletId = toWalletClean,
                walletWarning = walletWarn,
                kind = kind,
                category = resolvedCategory.ifBlank { "Others" },
                transportMode = transportMode,
                needsReviewReason = reviewReason,
                hadExplicitType = explicitKind != null,
                wasSignNegative = parsedAmount?.wasNegative == true
            )
        }.toMutableList()

        // D3 Two-leg Transfer Pairing:
        // Collapse matching opposite-direction legs (same date, equal paisa, different wallets, transfer context) into 1 Transfer/Vault row.
        for (i in intermediates.indices) {
            val a = intermediates[i]
            if (a.consumedByPair) continue
            val amtA = a.parsedAmount?.absPaisa ?: continue
            if (amtA <= 0L) continue
            if (a.toWalletId.isNotBlank()) continue // already single-row transfer

            val aLooksOut = a.wasSignNegative || a.kind == ImportRowKind.EXPENSE || a.kind == ImportRowKind.TRANSFER
            val aLooksIn = !a.wasSignNegative && (a.kind == ImportRowKind.INCOME || a.kind == ImportRowKind.TRANSFER)

            for (j in (i + 1) until intermediates.size) {
                val b = intermediates[j]
                if (b.consumedByPair) continue
                val amtB = b.parsedAmount?.absPaisa ?: continue
                if (amtA != amtB) continue
                if (a.normDate.dhakaDateIso != b.normDate.dhakaDateIso) continue
                if (a.walletId == b.walletId) continue
                if (b.toWalletId.isNotBlank()) continue

                val bLooksIn = !b.wasSignNegative && (b.kind == ImportRowKind.INCOME || b.kind == ImportRowKind.TRANSFER)
                val bLooksOut = b.wasSignNegative || b.kind == ImportRowKind.EXPENSE || b.kind == ImportRowKind.TRANSFER
                val oppositeFlow = (aLooksOut && bLooksIn) || (bLooksOut && aLooksIn)
                if (!oppositeFlow) continue

                val textAB = "${a.raw.title} ${a.raw.note} ${a.raw.categoryRaw} ${b.raw.title} ${b.raw.note} ${b.raw.categoryRaw}".lowercase(Locale.US)
                val hasTransferCue = transferKeywords.any { it in textAB } ||
                    a.kind == ImportRowKind.TRANSFER || b.kind == ImportRowKind.TRANSFER ||
                    a.walletId == "savings" || b.walletId == "savings" ||
                    b.walletId in a.raw.title.lowercase(Locale.US) || a.walletId in b.raw.title.lowercase(Locale.US)

                if (!hasTransferCue) continue

                val (outLeg, inLeg) = if (aLooksOut && bLooksIn) a to b else b to a
                val mergedKind = when {
                    inLeg.walletId == "savings" -> ImportRowKind.VAULT_DEPOSIT
                    outLeg.walletId == "savings" -> ImportRowKind.VAULT_WITHDRAW
                    else -> ImportRowKind.TRANSFER
                }
                val fromName = PocketTaxonomy.walletNameForId(outLeg.walletId)
                val toName = PocketTaxonomy.walletNameForId(inLeg.walletId)

                intermediates[i] = a.copy(
                    walletId = outLeg.walletId,
                    toWalletId = inLeg.walletId,
                    kind = mergedKind,
                    category = if (mergedKind == ImportRowKind.TRANSFER) "Wallet Move" else "Vault",
                    needsReviewReason = "",
                    isPairedTransfer = true,
                    pairedTitleOverride = outLeg.raw.title.ifBlank { "$fromName → $toName" }
                )
                intermediates[j].consumedByPair = true
                warnings.add("Paired transfer rows ${outLeg.raw.rowNumber} & ${inLeg.raw.rowNumber} ($fromName → $toName) into 1 transfer.")
                break
            }
        }

        // D5 Dedupe against DB fingerprints + intra-file duplicates
        val seenFingerprints = mutableSetOf<String>()
        val finalRows = mutableListOf<ImportPreviewRow>()
        for (item in intermediates) {
            if (item.consumedByPair) continue
            val title = (item.pairedTitleOverride ?: item.raw.title).trim().ifBlank {
                if (item.kind == ImportRowKind.LENT || item.kind == ImportRowKind.BORROWED) {
                    item.raw.personNameRaw.ifBlank { item.category }
                } else item.category
            }
            val personName = item.raw.personNameRaw.ifBlank {
                if (item.kind == ImportRowKind.LENT || item.kind == ImportRowKind.BORROWED) title else ""
            }
            val amtPaisa = item.parsedAmount?.absPaisa ?: 0L
            val effectiveToWallet = when (item.kind) {
                ImportRowKind.VAULT_DEPOSIT -> "savings"
                ImportRowKind.VAULT_WITHDRAW -> when {
                    item.toWalletId.isNotBlank() && item.toWalletId != "savings" -> item.toWalletId
                    item.walletId != "savings" -> item.walletId
                    else -> "cash"
                }
                else -> item.toWalletId
            }
            val effectiveFromWallet = when (item.kind) {
                ImportRowKind.VAULT_WITHDRAW -> "savings"
                else -> item.walletId
            }
            val fp = computeFingerprint(
                dhakaDateIso = item.normDate.dhakaDateIso,
                amountPaisa = amtPaisa,
                kind = item.kind,
                walletId = effectiveFromWallet,
                toWalletId = effectiveToWallet,
                description = "$title ${item.raw.note}",
                sourceId = item.raw.sourceId
            )
            val isDup = fp in existingFingerprints || !seenFingerprints.add(fp)

            finalRows.add(
                ImportPreviewRow(
                    rowId = "row_${item.raw.rowNumber}_${finalRows.size}",
                    sourceRowNumber = item.raw.rowNumber,
                    title = title,
                    note = item.raw.note,
                    category = item.category,
                    kind = item.kind,
                    walletId = effectiveFromWallet,
                    toWalletId = effectiveToWallet,
                    amountPaisa = amtPaisa,
                    dhakaDateIso = item.normDate.dhakaDateIso,
                    timestampMillis = item.normDate.timestampMillis,
                    transportMode = item.transportMode,
                    personName = personName,
                    fingerprint = fp,
                    sourceId = item.raw.sourceId,
                    isDuplicate = isDup,
                    needsReviewReason = item.needsReviewReason,
                    warning = item.walletWarning,
                    adjustOriginWallet = item.raw.adjustOriginWallet,
                    isPairedTransfer = item.isPairedTransfer,
                    repayments = item.raw.repayments
                )
            )
        }

        return ImportPreviewData(
            fileName = fileName,
            formatLabel = formatLabel,
            rows = finalRows,
            warnings = warnings.distinct(),
            isFullSnapshotBackup = isFullSnapshotBackup,
            fullSnapshotRawJson = fullSnapshotRawJson
        )
    }

    /**
     * Phase D6 Preview Review Fix: allows 1-tap fixing of type/category/wallet on any "Needs review" row
     * and optionally propagating the fix to all similar rows (matching title/reason/category signature).
     */
    fun applyReviewFix(
        preview: ImportPreviewData,
        rowId: String,
        newKind: ImportRowKind,
        newCategory: String,
        newWalletId: String,
        toWalletId: String = "",
        applyToSimilar: Boolean = false
    ): ImportPreviewData {
        val target = preview.rows.firstOrNull { it.rowId == rowId } ?: return preview
        val targetKey = target.title.trim().lowercase(Locale.US)

        val updatedRows = preview.rows.map { row ->
            val isMatch = row.rowId == rowId || (applyToSimilar && row.isNeedsReview && (
                row.title.trim().lowercase(Locale.US) == targetKey ||
                    row.needsReviewReason == target.needsReviewReason
                ))
            if (!isMatch) return@map row

            val cleanCat = when (newKind) {
                ImportRowKind.TRANSPORT -> "Transport"
                ImportRowKind.TRANSFER -> newCategory.ifBlank { "Wallet Move" }
                ImportRowKind.VAULT_DEPOSIT, ImportRowKind.VAULT_WITHDRAW -> "Vault"
                else -> newCategory.ifBlank { "Others" }
            }
            val cleanTransportMode = if (newKind == ImportRowKind.TRANSPORT) {
                row.transportMode.ifBlank { PocketTaxonomy.inferTransportMode("${row.title} ${row.note}") }
            } else ""
            val cleanWallet = PocketTaxonomy.resolveWalletId(newWalletId)
            val effectiveFromWallet = if (newKind == ImportRowKind.VAULT_WITHDRAW) "savings" else cleanWallet
            val cleanToWallet = when (newKind) {
                ImportRowKind.VAULT_DEPOSIT -> "savings"
                ImportRowKind.VAULT_WITHDRAW -> if (toWalletId.isNotBlank() && toWalletId != "savings") {
                    PocketTaxonomy.resolveWalletId(toWalletId)
                } else if (cleanWallet != "savings") cleanWallet else "cash"
                ImportRowKind.TRANSFER -> if (toWalletId.isNotBlank() && toWalletId != cleanWallet) toWalletId else ""
                else -> ""
            }
            val updatedFp = computeFingerprint(
                dhakaDateIso = row.dhakaDateIso,
                amountPaisa = row.amountPaisa,
                kind = newKind,
                walletId = effectiveFromWallet,
                toWalletId = cleanToWallet,
                description = "${row.title} ${row.note}",
                sourceId = row.sourceId
            )
            row.copy(
                kind = newKind,
                category = cleanCat,
                walletId = effectiveFromWallet,
                toWalletId = cleanToWallet,
                transportMode = cleanTransportMode,
                fingerprint = updatedFp,
                needsReviewReason = ""
            )
        }
        return preview.copy(rows = updatedRows)
    }

    /**
     * Splits CSV text into logical records preserving embedded newlines inside quoted fields.
     */
    fun splitCsvRecords(text: String): List<String> {
        val records = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '"') {
                if (inQuotes && i + 1 < text.length && text[i + 1] == '"') {
                    current.append("\"\"")
                    i++
                } else {
                    inQuotes = !inQuotes
                    current.append(c)
                }
            } else if ((c == '\n' || c == '\r') && !inQuotes) {
                if (current.isNotEmpty()) {
                    records.add(current.toString())
                    current.clear()
                }
                if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
            } else {
                current.append(c)
            }
            i++
        }
        if (current.isNotEmpty()) records.add(current.toString())
        return records
    }

    fun parseCsvLine(line: String): List<String> {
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
