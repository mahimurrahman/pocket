package com.example.data

import com.example.data.local.CommuteLogEntity
import com.example.data.local.PeopleEntryWithHistory
import com.example.data.local.PocketTaxonomy
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

data class ParsedDraftEntry(
    val id: Long,
    val title: String,
    val category: String,
    val walletId: String,
    val walletName: String,
    val amount: Double, // negative for expense, positive for income
    val type: String,   // "expense", "income", "transfer", "lent", "borrowed"
    val iconKey: String,
    val personName: String = "",
    val note: String = "",
    val timestampMillis: Long = System.currentTimeMillis(),
    val transportMode: String = "",
    val toWalletId: String = ""
)

sealed interface GroqActionKind {
    data class EditTransaction(
        val transactionId: Long,
        val newTitle: String,
        val newAmountAbs: Double,
        val newWalletId: String,
        val newCategory: String,
        val newTimestampMillis: Long,
        val newNote: String
    ) : GroqActionKind

    data class DeleteTransaction(
        val transactionId: Long,
        val title: String,
        val amountLabel: String,
        val walletName: String
    ) : GroqActionKind

    data class EditCommute(
        val commuteId: Long,
        val newMode: String,
        val newFareAbs: Double,
        val newWalletId: String,
        val newRouteNote: String,
        val newTimestampMillis: Long
    ) : GroqActionKind

    data class DeleteCommute(
        val commuteId: Long,
        val mode: String,
        val fareLabel: String,
        val walletName: String
    ) : GroqActionKind

    data class VaultTransfer(
        val isDeposit: Boolean,
        val amountAbs: Double,
        val walletId: String
    ) : GroqActionKind

    data class UpdateProfile(
        val newDisplayName: String? = null,
        val newMonthlyEarningTarget: Double? = null,
        val newVaultGoal: Double? = null,
        val newDarkTheme: Boolean? = null,
        val newPrivacyMasked: Boolean? = null
    ) : GroqActionKind
}

data class GroqPendingAction(
    val id: Long,
    val badge: String,
    val title: String,
    val subtitle: String,
    val amountLabel: String,
    val kind: GroqActionKind,
    val isConfirmed: Boolean = false,
    val isDismissed: Boolean = false
)

data class GroqCopilotPlanResult(
    val intent: String, // "entries" | "actions" | "question"
    val entries: List<ParsedDraftEntry> = emptyList(),
    val actions: List<GroqPendingAction> = emptyList()
)

data class LocalMathAnswer(
    val queryTitle: String,
    val metric1Label: String,
    val metric1Value: String,
    val metric2Label: String,
    val metric2Value: String,
    val metric3Label: String,
    val metric3Value: String,
    val progressLabel: String,
    val progressRatioText: String,
    val progressFraction: Float,
    val narrativeEn: String,
    val narrativeBn: String,
    val poweredByGroq: Boolean = false,
    val providerBadge: String = ""
)

data class AiBriefingSummary(
    val spokenTitle: String,
    val transcriptEn: String,
    val transcriptBn: String,
    val eyebrow: String,
    val heading: String,
    val pillText: String,
    val inflow: Double,
    val outflow: Double,
    val net: Double,
    val bars: List<Triple<String, Double, Float>>,
    val actionTitle: String,
    val actionImpact: String,
    val actionAmount: Double,
    val actionWalletId: String,
    val actionWalletName: String,
    val actionDesc: String,
    val actionKind: String // "vault_deposit" or "none"
)

data class GroqVerifyResult(
    val isWorking: Boolean,
    val statusDetail: String,
    val discoveredQwenSlug: String? = null
)

data class DailyBriefMathMetrics(
    val totalLiquidBalance: Double,
    val savingsBalance: Double,
    val walletBalances: Map<String, Double>,
    val todaySpent: Double,
    val todayEarned: Double,
    val todayNet: Double,
    val monthEarned: Double,
    val monthSpent: Double,
    val monthlyEarningTarget: Double,
    val safeToSpendPerDay: Double,
    val topCategoryLabel: String,
    val topCategoryAmount: Double,
    val topCategoryScope: String, // "today" or "this week"
    val todayCommuteSpend: Double,
    val todayCommuteTrips: Int,
    val monthCommuteSpend: Double,
    val monthCommuteTrips: Int,
    val topCommuteMode: String,
    val activeLentOut: Double,
    val activeBorrowed: Double,
    val recentHighlights: List<String>
)

/**
 * Direct HTTPS Groq-only AI Engine using OkHttp.
 * Zero background calls when AI Access is OFF.
 * AI Chat operates strictly in English; all financial math is computed deterministically in Kotlin from local Room data.
 */
class GroqAiEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val BASE_URL = "https://api.groq.com/openai/v1"
        private const val WHISPER_CONTEXT_HINT_EN =
            "BDT, taka, bKash, Nagad, Bank, Cash, Savings, Vault, Others, rickshaw, bus, metro, CNG, auto, leguna, Uber, Pathao, transport, commute, fare, lent, borrowed, transfer, salary, groceries, food, yesterday, edit, update, change, rename, delete, remove, earning target, dark mode"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    suspend fun verifyApiKey(apiKey: String): GroqVerifyResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext GroqVerifyResult(false, "API Not Configured")
        }
        try {
            val req = Request.Builder()
                .url("$BASE_URL/models")
                .header("Authorization", "Bearer $cleanKey")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = runCatching {
                        JSONObject(bodyStr).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("")
                    return@withContext GroqVerifyResult(
                        isWorking = false,
                        statusDetail = if (resp.code == 401) "Invalid API Key (401)"
                        else "Connection Failed (${resp.code})${if (msg.isNotBlank()) ": ${msg.take(36)}" else ""}"
                    )
                }

                val dataArr = runCatching { JSONObject(bodyStr).optJSONArray("data") }.getOrNull()
                var bestQwen: String? = null
                if (dataArr != null) {
                    val slugs = (0 until dataArr.length()).mapNotNull { i ->
                        dataArr.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() }
                    }
                    bestQwen = slugs.firstOrNull { it.equals("qwen/qwen3.8-27b", ignoreCase = true) }
                        ?: slugs.firstOrNull { it.contains("qwen", ignoreCase = true) && it.contains("27b", ignoreCase = true) }
                        ?: slugs.firstOrNull { it.contains("qwen", ignoreCase = true) && it.contains("3", ignoreCase = true) }
                        ?: slugs.firstOrNull { it.contains("qwen", ignoreCase = true) }
                }

                GroqVerifyResult(
                    isWorking = true,
                    statusDetail = "API Working",
                    discoveredQwenSlug = bestQwen
                )
            }
        } catch (e: Exception) {
            GroqVerifyResult(
                isWorking = false,
                statusDetail = "Connection Failed: ${e.localizedMessage?.take(36) ?: "Network error"}"
            )
        }
    }

    suspend fun transcribeAudio(
        apiKey: String,
        audioFile: File,
        whisperModel: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fileBody = audioFile.asRequestBody("audio/mp4".toMediaType())
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("model", whisperModel)
                .addFormDataPart("prompt", WHISPER_CONTEXT_HINT_EN)
                .addFormDataPart("language", "en")
                .addFormDataPart("temperature", "0")
                .addFormDataPart("response_format", "json")
                .addFormDataPart("file", audioFile.name, fileBody)
                .build()

            val req = Request.Builder()
                .url("$BASE_URL/audio/transcriptions")
                .header("Authorization", "Bearer ${apiKey.trim()}")
                .post(multipart)
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    throw IllegalStateException(errMsg ?: "Groq Whisper error (${resp.code})")
                }
                val text = JSONObject(raw).optString("text", "").trim()
                if (text.isBlank()) throw IllegalStateException("No speech detected in audio")
                text
            }
        }
    }

    internal fun buildEntryParserSystemPrompt(): Pair<String, String> {
        val todayCal = Calendar.getInstance()
        val todayIso = String.format(
            Locale.US,
            "%04d-%02d-%02d",
            todayCal.get(Calendar.YEAR),
            todayCal.get(Calendar.MONTH) + 1,
            todayCal.get(Calendar.DAY_OF_MONTH)
        )
        val todayHuman = java.text.SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.US).format(todayCal.time)

        val systemPrompt = """
            You are POCKET's English BDT financial entry parser.
            Today's local date is $todayHuman ($todayIso).
            Extract one or more transactions, Transport trips, cross-wallet transfers, or People Ledger entries from natural English text.
            Return ONLY valid JSON: {"entries": [ ... ]} with no markdown fences.
            Allowed wallets (exact): "Cash", "bKash", "Nagad", "Bank", "Savings", "Others". Default to "Cash" if unspecified.
            Allowed types: "expense", "income", "transfer", "lent", "borrowed".
            Allowed expense categories (13): Food, Bazar, Transport, Shopping, Bills, Rent, Health, Education, Tech, Gift, Family, Personal, Others.
            Allowed income categories (10): Salary, Family, Parents, Freelance, Business, Gift, Refund, Yield, Tuition, Others.
            Allowed transportMode values (ONLY when category is "Transport"): "Rickshaw", "Bus", "Metro", "CNG / Auto", "Leguna", "Ride / Bike", "On Foot". Leave "" for non-Transport items.
            Rules:
            - ANY transportation, transit, commute, fare, rickshaw, bus, metro, CNG, auto, leguna, uber, pathao, bike ride, train -> type "expense", category "Transport", and MUST fill transportMode with the closest of the 7 allowed transportMode values.
            - "add to savings" or moving money between two wallets (e.g. bKash to Nagad, Cash to Savings) -> type "transfer", wallet = source wallet, toWallet = destination wallet, category "Transfer".
            - Money from parents (mom/dad/parents) -> type "income", category "Parents" (NEVER "Family").
            - Money from family/siblings -> type "income", category "Family".
            - Gift given -> type "expense", category "Gift". Gift received -> type "income", category "Gift".
            - Lent / owes me -> type "lent", personName filled, category "Personal".
            - Borrowed / I owe -> type "borrowed", personName filled, category "Personal".
            - DATE RULE (CRITICAL): If the user mentions ANY specific or relative date (e.g. "13 December", "Dec 13", "yesterday", "2 days ago", "last Friday"), compute the exact YYYY-MM-DD relative to today ($todayIso) and put it in "date". Otherwise set "date" to "$todayIso".
            - Write crisp, clean English titles preserving the user's handwritten description/reason (never replace a real description with just a category name like "Food" or "Others"), and put extra details in "note".
            Each object fields: title (string), category (string), wallet (string), toWallet (string, empty unless transfer), amount (positive number), type (string), personName (string, empty if not lent/borrowed), note (string), date (string "YYYY-MM-DD"), transportMode (string, one of the 7 modes if Transport else "").
        """.trimIndent()
        return systemPrompt to todayIso
    }

    /**
     * Unified English-only Groq planner supporting:
     * 1. Adding new entries (expenses, income, transfers, transport rides, lent/borrowed)
     * 2. Editing or soft-deleting existing transactions and transport rides
     * 3. Savings Vault deposits & withdrawals
     * 4. Profile & appearance updates (display name, monthly earning target, vault goal, dark/light theme, privacy mask)
     * 5. Financial Q&A routing
     */
    suspend fun planCopilotTurnWithGroq(
        apiKey: String,
        modelSlug: String,
        userInput: String,
        wallets: List<WalletEntity>,
        transactions: List<TransactionEntity>,
        commutes: List<CommuteLogEntity>,
        vaultPrincipal: Double,
        vaultGoal: Double,
        displayName: String,
        monthlyEarningTarget: Double,
        isDarkTheme: Boolean,
        isPrivacyMasked: Boolean
    ): Result<GroqCopilotPlanResult> = withContext(Dispatchers.IO) {
        runCatching {
            val todayCal = Calendar.getInstance()
            val todayIso = String.format(
                Locale.US,
                "%04d-%02d-%02d",
                todayCal.get(Calendar.YEAR),
                todayCal.get(Calendar.MONTH) + 1,
                todayCal.get(Calendar.DAY_OF_MONTH)
            )
            val todayHuman = java.text.SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.US).format(todayCal.time)
            val dateFmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)

            val snapshotJson = JSONObject().apply {
                put("today_iso", todayIso)
                put("profile", JSONObject().apply {
                    put("display_name", displayName.ifBlank { "Personal Ledger" })
                    put("monthly_earning_target_bdt", monthlyEarningTarget)
                    put("vault_principal_bdt", vaultPrincipal)
                    put("vault_goal_bdt", vaultGoal)
                    put("dark_theme", isDarkTheme)
                    put("privacy_masked", isPrivacyMasked)
                })
                put("wallets", JSONArray().apply {
                    wallets.forEach { w ->
                        put(JSONObject().put("id", w.id).put("name", w.name).put("balance_bdt", w.balance))
                    }
                })
                put("recent_transactions", JSONArray().apply {
                    transactions.take(35).forEach { tx ->
                        put(
                            JSONObject()
                                .put("id", tx.id)
                                .put("title", tx.title)
                                .put("type", tx.type)
                                .put("category", tx.category)
                                .put("wallet", tx.walletName)
                                .put("amount_bdt", abs(tx.amount))
                                .put("date", dateFmt.format(java.util.Date(tx.timestampMillis)))
                                .put("note", tx.note)
                        )
                    }
                })
                put("recent_transport_trips", JSONArray().apply {
                    commutes.take(20).forEach { c ->
                        put(
                            JSONObject()
                                .put("id", c.id)
                                .put("mode", c.mode)
                                .put("fare_bdt", c.fare)
                                .put("wallet", c.walletName)
                                .put("route_note", c.routeNote)
                                .put("date", dateFmt.format(java.util.Date(c.timestampMillis)))
                        )
                    }
                })
            }

            val systemPrompt = """
                You are POCKET's English BDT financial command planner.
                Today's local date is $todayHuman ($todayIso).
                Inspect the user's English message and the local SQLite snapshot JSON, then return ONLY valid JSON (no markdown fences) with this exact top-level shape:
                {
                  "intent": "entries" | "actions" | "question",
                  "entries": [ ... ],
                  "actions": [ ... ]
                }

                WHEN TO PICK EACH INTENT:
                1. "intent": "entries" -> User wants to ADD new spending, income, wallet-to-wallet transfer, Transport trip, or Lent/Borrowed entry.
                   Each item in "entries": {"title": string, "category": string, "wallet": "Cash"|"bKash"|"Nagad"|"Bank"|"Savings"|"Others", "toWallet": string, "amount": positive number, "type": "expense"|"income"|"transfer"|"lent"|"borrowed", "personName": string, "note": string, "date": "YYYY-MM-DD", "transportMode": "Rickshaw"|"Bus"|"Metro"|"CNG / Auto"|"Leguna"|"Ride / Bike"|"On Foot"|""}
                   - Allowed expense categories: Food, Bazar, Transport, Shopping, Bills, Rent, Health, Education, Tech, Gift, Family, Personal, Others.
                   - Allowed income categories: Salary, Family, Parents, Freelance, Business, Gift, Refund, Yield, Tuition, Others.
                   - Transport trips ALWAYS have category "Transport", type "expense", and transportMode set.

                2. "intent": "actions" -> User wants to EDIT, UPDATE, CHANGE, RENAME, MOVE, or DELETE existing transactions or Transport trips, move money into/out of Savings Vault, or update profile settings (display name, monthly earning target, vault goal, dark/light theme, privacy mode).
                   Allowed objects in "actions":
                   - {"action": "edit_transaction", "transactionId": number, "matchQuery": string, "newTitle": string, "newAmount": number_or_null, "newWallet": string_or_empty, "newCategory": string_or_empty, "newDate": "YYYY-MM-DD_or_empty", "newNote": string_or_empty}
                   - {"action": "delete_transaction", "transactionId": number, "matchQuery": string}
                   - {"action": "edit_commute", "commuteId": number, "matchQuery": string, "newMode": string_or_empty, "newFare": number_or_null, "newWallet": string_or_empty, "newRouteNote": string_or_empty, "newDate": "YYYY-MM-DD_or_empty"}
                   - {"action": "delete_commute", "commuteId": number, "matchQuery": string}
                   - {"action": "vault_transfer", "direction": "deposit"|"withdraw", "amount": positive number, "wallet": "Cash"|"bKash"|"Nagad"|"Bank"|"Others"}
                   - {"action": "update_profile", "displayName": string_or_null, "monthlyEarningTarget": number_or_null, "vaultGoal": number_or_null, "darkTheme": boolean_or_null, "privacyMasked": boolean_or_null}

                3. "intent": "question" -> User is asking a question about balances, spending, transport, people ledger, or savings. Leave "entries" and "actions" empty.

                Rules:
                - For edit/delete actions, match the exact ID from "recent_transactions" or "recent_transport_trips" whenever possible, and also fill "matchQuery" with the item title/keyword/note. If user says "last entry" or "latest transaction", pick the first transaction in "recent_transactions".
                - When the user asks to edit or change a transaction's description or note, update "newTitle" and/or "newNote" with the user's exact text (never leave a generic category name like "Food" as "newTitle" if the user provided a real description).
                - Output clean English strings everywhere.
            """.trimIndent()

            val userMsg = "SQLITE SNAPSHOT:\n$snapshotJson\n\nUSER COMMAND:\n$userInput"

            val payload = JSONObject().apply {
                put("model", modelSlug)
                put("temperature", 0.1)
                put("response_format", JSONObject().put("type", "json_object"))
                put(
                    "messages",
                    JSONArray()
                        .put(JSONObject().put("role", "system").put("content", systemPrompt))
                        .put(JSONObject().put("role", "user").put("content", userMsg))
                )
            }

            val jsonResp = executeChatCompletion(apiKey, payload)
            val content = jsonResp
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .optString("content", "{}")

            parseCopilotPlanFromJson(
                rawContent = content,
                userInput = userInput,
                todayIso = todayIso,
                transactions = transactions,
                commutes = commutes
            )
        }
    }

    internal fun parseCopilotPlanFromJson(
        rawContent: String,
        userInput: String,
        todayIso: String,
        transactions: List<TransactionEntity>,
        commutes: List<CommuteLogEntity>
    ): GroqCopilotPlanResult {
        val stripped = rawContent
            .replace(Regex("(?s)<think>.*?</think>"), "")
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val jsonStart = stripped.indexOf('{')
        val jsonEnd = stripped.lastIndexOf('}')
        val cleaned = if (jsonStart >= 0 && jsonEnd > jsonStart) {
            stripped.substring(jsonStart, jsonEnd + 1)
        } else stripped

        val root = runCatching { JSONObject(cleaned) }.getOrNull() ?: JSONObject()
        val rawIntent = root.optString("intent", "").trim().lowercase()
        val entries = parseDraftEntriesFromJson(cleaned, userInput, todayIso)
        val actionsArr = root.optJSONArray("actions") ?: JSONArray()
        val parsedActions = parsePendingActionsFromJson(
            actionsArr = actionsArr,
            userInput = userInput,
            todayIso = todayIso,
            transactions = transactions,
            commutes = commutes
        )

        val resolvedIntent = when {
            parsedActions.isNotEmpty() -> "actions"
            entries.isNotEmpty() -> "entries"
            rawIntent == "question" -> "question"
            else -> "question"
        }
        return GroqCopilotPlanResult(
            intent = resolvedIntent,
            entries = entries,
            actions = parsedActions
        )
    }

    private fun parsePendingActionsFromJson(
        actionsArr: JSONArray,
        userInput: String,
        todayIso: String,
        transactions: List<TransactionEntity>,
        commutes: List<CommuteLogEntity>
    ): List<GroqPendingAction> {
        var seedId = System.currentTimeMillis()
        val dateFmt = java.text.SimpleDateFormat("dd MMM yyyy", Locale.US)

        fun findTx(idVal: Long, matchQuery: String): TransactionEntity? {
            if (idVal > 0L) {
                transactions.firstOrNull { it.id == idVal }?.let { return it }
            }
            val q = matchQuery.trim().lowercase()
            if (q.isNotBlank()) {
                transactions.firstOrNull {
                    it.title.lowercase().contains(q) ||
                        it.category.lowercase().contains(q) ||
                        it.walletName.lowercase().contains(q) ||
                        it.note.lowercase().contains(q)
                }?.let { return it }
            }
            val lowerInput = userInput.lowercase()
            if ("last" in lowerInput || "latest" in lowerInput || "recent" in lowerInput) {
                return transactions.firstOrNull()
            }
            return null
        }

        fun findCommute(idVal: Long, matchQuery: String): CommuteLogEntity? {
            if (idVal > 0L) {
                commutes.firstOrNull { it.id == idVal }?.let { return it }
            }
            val q = matchQuery.trim().lowercase()
            if (q.isNotBlank()) {
                commutes.firstOrNull {
                    it.mode.lowercase().contains(q) ||
                        it.routeNote.lowercase().contains(q) ||
                        it.walletName.lowercase().contains(q)
                }?.let { return it }
            }
            val lowerInput = userInput.lowercase()
            if ("last" in lowerInput || "latest" in lowerInput || "recent" in lowerInput) {
                return commutes.firstOrNull()
            }
            return null
        }

        return buildList {
            for (i in 0 until actionsArr.length()) {
                val obj = actionsArr.optJSONObject(i) ?: continue
                when (obj.optString("action", "").trim().lowercase()) {
                    "edit_transaction" -> {
                        val tx = findTx(obj.optLong("transactionId", -1L), obj.optString("matchQuery", ""))
                            ?: continue
                        val rawNewTitle = obj.optString("newTitle", "").trim()
                        val rawNewNote = obj.optString("newNote", "").trim()
                        val newNote = rawNewNote.ifBlank { tx.note }
                        val newTitle = when {
                            rawNewTitle.isNotBlank() -> rawNewTitle
                            rawNewNote.isNotBlank() && (tx.title.isBlank() || tx.title.equals(tx.category, ignoreCase = true)) -> rawNewNote
                            else -> tx.title
                        }
                        val rawAmt = if (obj.isNull("newAmount")) abs(tx.amount) else abs(obj.optDouble("newAmount", abs(tx.amount)))
                        val finalAmt = if (rawAmt > 0.0) rawAmt else abs(tx.amount)
                        val rawWallet = obj.optString("newWallet", "").trim()
                        val newWalletId = if (rawWallet.isNotBlank()) PocketTaxonomy.resolveWalletId(rawWallet) else tx.walletId
                        val rawCat = obj.optString("newCategory", "").trim()
                        val newCat = if (rawCat.isNotBlank()) normalizeCategory(rawCat, tx.type) else tx.category
                        val rawDate = obj.optString("newDate", "").trim()
                        val newTs = if (rawDate.isNotBlank()) {
                            resolveDraftTimestamp(rawDate, rawDate, todayIso)
                        } else {
                            tx.timestampMillis
                        }
                        val wName = PocketTaxonomy.walletNameForId(newWalletId)
                        val noteSuffix = if (newNote.isNotBlank() && !newNote.equals(newTitle, ignoreCase = true)) " • $newNote" else ""
                        add(
                            GroqPendingAction(
                                id = seedId++,
                                badge = "EDIT TRANSACTION",
                                title = if (newTitle != tx.displayPrimaryTitle()) "${tx.displayPrimaryTitle()} → $newTitle" else newTitle,
                                subtitle = "$newCat • $wName • ${dateFmt.format(java.util.Date(newTs))}$noteSuffix",
                                amountLabel = BdtFormatter.formatWhole(finalAmt),
                                kind = GroqActionKind.EditTransaction(
                                    transactionId = tx.id,
                                    newTitle = newTitle,
                                    newAmountAbs = finalAmt,
                                    newWalletId = newWalletId,
                                    newCategory = newCat,
                                    newTimestampMillis = newTs,
                                    newNote = newNote
                                )
                            )
                        )
                    }

                    "delete_transaction" -> {
                        val tx = findTx(obj.optLong("transactionId", -1L), obj.optString("matchQuery", ""))
                            ?: continue
                        add(
                            GroqPendingAction(
                                id = seedId++,
                                badge = "MOVE TO TRASH",
                                title = tx.title,
                                subtitle = "${tx.category} • ${tx.walletName} • ${dateFmt.format(java.util.Date(tx.timestampMillis))}",
                                amountLabel = BdtFormatter.formatSignedWhole(tx.amount),
                                kind = GroqActionKind.DeleteTransaction(
                                    transactionId = tx.id,
                                    title = tx.title,
                                    amountLabel = BdtFormatter.formatWhole(abs(tx.amount)),
                                    walletName = tx.walletName
                                )
                            )
                        )
                    }

                    "edit_commute" -> {
                        val log = findCommute(obj.optLong("commuteId", -1L), obj.optString("matchQuery", ""))
                            ?: continue
                        val rawMode = obj.optString("newMode", "").trim()
                        val newMode = if (rawMode.isNotBlank()) PocketTaxonomy.inferTransportMode(rawMode) else log.mode
                        val rawFare = if (obj.isNull("newFare")) log.fare else abs(obj.optDouble("newFare", log.fare))
                        val newFare = if (rawFare > 0.0) rawFare else log.fare
                        val rawWallet = obj.optString("newWallet", "").trim()
                        val newWalletId = if (rawWallet.isNotBlank()) PocketTaxonomy.resolveWalletId(rawWallet) else log.walletId
                        val newNote = obj.optString("newRouteNote", "").trim().ifBlank { log.routeNote }
                        val rawDate = obj.optString("newDate", "").trim()
                        val newTs = if (rawDate.isNotBlank()) resolveDraftTimestamp(rawDate, rawDate, todayIso) else log.timestampMillis
                        add(
                            GroqPendingAction(
                                id = seedId++,
                                badge = "EDIT TRANSPORT",
                                title = "$newMode • $newNote",
                                subtitle = "${PocketTaxonomy.walletNameForId(newWalletId)} • ${dateFmt.format(java.util.Date(newTs))}",
                                amountLabel = BdtFormatter.formatWhole(newFare),
                                kind = GroqActionKind.EditCommute(
                                    commuteId = log.id,
                                    newMode = newMode,
                                    newFareAbs = newFare,
                                    newWalletId = newWalletId,
                                    newRouteNote = newNote,
                                    newTimestampMillis = newTs
                                )
                            )
                        )
                    }

                    "delete_commute" -> {
                        val log = findCommute(obj.optLong("commuteId", -1L), obj.optString("matchQuery", ""))
                            ?: continue
                        add(
                            GroqPendingAction(
                                id = seedId++,
                                badge = "DELETE TRANSPORT",
                                title = "${log.mode} • ${log.routeNote}",
                                subtitle = "${log.walletName} • ${dateFmt.format(java.util.Date(log.timestampMillis))}",
                                amountLabel = BdtFormatter.formatWhole(log.fare),
                                kind = GroqActionKind.DeleteCommute(
                                    commuteId = log.id,
                                    mode = log.mode,
                                    fareLabel = BdtFormatter.formatWhole(log.fare),
                                    walletName = log.walletName
                                )
                            )
                        )
                    }

                    "vault_transfer" -> {
                        val isDeposit = !obj.optString("direction", "deposit").equals("withdraw", ignoreCase = true)
                        val amt = abs(obj.optDouble("amount", 0.0))
                        if (amt <= 0.0) continue
                        val rawW = obj.optString("wallet", "Cash")
                        var wId = PocketTaxonomy.resolveWalletId(rawW)
                        if (wId == "savings") wId = "cash"
                        val wName = PocketTaxonomy.walletNameForId(wId)
                        add(
                            GroqPendingAction(
                                id = seedId++,
                                badge = if (isDeposit) "VAULT DEPOSIT" else "VAULT WITHDRAWAL",
                                title = if (isDeposit) "$wName → Savings Vault" else "Savings Vault → $wName",
                                subtitle = "Local Savings Vault Transfer",
                                amountLabel = BdtFormatter.formatWhole(amt),
                                kind = GroqActionKind.VaultTransfer(
                                    isDeposit = isDeposit,
                                    amountAbs = amt,
                                    walletId = wId
                                )
                            )
                        )
                    }

                    "update_profile" -> {
                        val newName = if (obj.isNull("displayName")) null else obj.optString("displayName", "").trim().takeIf { it.isNotEmpty() }
                        val newTarget = if (obj.isNull("monthlyEarningTarget")) null else abs(obj.optDouble("monthlyEarningTarget", -1.0)).takeIf { it >= 0.0 }
                        val newGoal = if (obj.isNull("vaultGoal")) null else abs(obj.optDouble("vaultGoal", -1.0)).takeIf { it >= 1000.0 }
                        val newDark = if (obj.isNull("darkTheme")) null else obj.optBoolean("darkTheme")
                        val newPrivacy = if (obj.isNull("privacyMasked")) null else obj.optBoolean("privacyMasked")
                        if (newName == null && newTarget == null && newGoal == null && newDark == null && newPrivacy == null) continue

                        val summaryParts = buildList {
                            if (newName != null) add("Name: $newName")
                            if (newTarget != null) add("Earning Target: ${BdtFormatter.formatWhole(newTarget)}")
                            if (newGoal != null) add("Vault Goal: ${BdtFormatter.formatWhole(newGoal)}")
                            if (newDark != null) add(if (newDark) "Dark Mode" else "Light Mode")
                            if (newPrivacy != null) add(if (newPrivacy) "Hide Balances ON" else "Hide Balances OFF")
                        }
                        add(
                            GroqPendingAction(
                                id = seedId++,
                                badge = "PROFILE & SETTINGS",
                                title = summaryParts.joinToString(" • "),
                                subtitle = "Update local app configuration",
                                amountLabel = "Settings",
                                kind = GroqActionKind.UpdateProfile(
                                    newDisplayName = newName,
                                    newMonthlyEarningTarget = newTarget,
                                    newVaultGoal = newGoal,
                                    newDarkTheme = newDark,
                                    newPrivacyMasked = newPrivacy
                                )
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun parseEntriesWithGroq(
        apiKey: String,
        modelSlug: String,
        userInput: String
    ): Result<List<ParsedDraftEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val (systemPrompt, todayIso) = buildEntryParserSystemPrompt()

            val payload = JSONObject().apply {
                put("model", modelSlug)
                put("temperature", 0.1)
                put("response_format", JSONObject().put("type", "json_object"))
                put(
                    "messages",
                    JSONArray()
                        .put(JSONObject().put("role", "system").put("content", systemPrompt))
                        .put(JSONObject().put("role", "user").put("content", userInput))
                )
            }

            val req = Request.Builder()
                .url("$BASE_URL/chat/completions")
                .header("Authorization", "Bearer ${apiKey.trim()}")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    throw IllegalStateException(errMsg ?: "Groq parse error (${resp.code})")
                }
                val content = JSONObject(raw)
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .optString("content", "{}")

                parseDraftEntriesFromJson(content, userInput, todayIso)
            }
        }
    }

    internal fun parseDraftEntriesFromJson(
        rawContent: String,
        userInput: String,
        todayIso: String
    ): List<ParsedDraftEntry> {
        val stripped = rawContent
            .replace(Regex("(?s)<think>.*?</think>"), "")
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val jsonStart = stripped.indexOf('{')
        val jsonEnd = stripped.lastIndexOf('}')
        val cleaned = if (jsonStart >= 0 && jsonEnd > jsonStart) {
            stripped.substring(jsonStart, jsonEnd + 1)
        } else stripped
        val arr = runCatching { JSONObject(cleaned).optJSONArray("entries") }.getOrNull() ?: JSONArray()
        var seedId = System.currentTimeMillis()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val amt = abs(obj.optDouble("amount", 0.0))
                if (amt <= 0.0) continue
                val rawType = obj.optString("type", "expense").lowercase()
                val type = when (rawType) {
                    "income", "transfer", "lent", "borrowed" -> rawType
                    else -> "expense"
                }
                val walletId = PocketTaxonomy.resolveWalletId(obj.optString("wallet", "Cash"))
                val walletName = PocketTaxonomy.walletNameForId(walletId)
                val rawToWallet = obj.optString("toWallet", "").trim()
                val toWalletId = if (type == "transfer" && rawToWallet.isNotBlank()) {
                    PocketTaxonomy.resolveWalletId(rawToWallet)
                } else ""
                val rawCategory = obj.optString("category", "Others")
                val personName = obj.optString("personName", "").trim()
                val rawNote = obj.optString("note", "").trim()
                val rawTitle = obj.optString("title", "").trim()
                val rawTransportMode = obj.optString("transportMode", "").trim()
                val rawIsoDate = obj.optString("date", "").trim()

                val isTransportEntry = type == "expense" && (
                    rawCategory.equals("Transport", ignoreCase = true) ||
                        rawTransportMode.isNotBlank() ||
                        PocketTaxonomy.isTransportKeyword("$rawTitle $rawCategory $rawNote")
                    )
                val category = if (isTransportEntry) {
                    "Transport"
                } else {
                    normalizeCategory(rawCategory, type)
                }
                val resolvedTransportMode = if (isTransportEntry) {
                    PocketTaxonomy.inferTransportMode("$rawTransportMode $rawTitle $rawNote $userInput")
                } else ""

                val title = rawTitle.ifBlank {
                    rawNote.ifBlank {
                        when {
                            personName.isNotBlank() -> personName
                            isTransportEntry -> "$resolvedTransportMode Trip"
                            type == "transfer" && toWalletId.isNotBlank() ->
                                "$walletName → ${PocketTaxonomy.walletNameForId(toWalletId)}"
                            else -> category
                        }
                    }
                }
                val signedAmount = when (type) {
                    "income", "borrowed" -> amt
                    else -> -amt
                }
                val entryTimestamp = resolveDraftTimestamp(
                    rawIsoDate = rawIsoDate,
                    userInput = userInput,
                    todayIso = todayIso
                )
                val iconKey = when {
                    type == "lent" || type == "borrowed" -> "person_add"
                    isTransportEntry -> PocketTaxonomy.iconKeyForTransportMode(resolvedTransportMode)
                    else -> PocketTaxonomy.iconKeyForCategory(category, type)
                }
                add(
                    ParsedDraftEntry(
                        id = seedId++,
                        title = title,
                        category = category,
                        walletId = walletId,
                        walletName = walletName,
                        amount = signedAmount,
                        type = type,
                        iconKey = iconKey,
                        personName = personName,
                        note = rawNote,
                        timestampMillis = entryTimestamp,
                        transportMode = resolvedTransportMode,
                        toWalletId = toWalletId
                    )
                )
            }
        }
    }

    /**
     * Resolves an exact local calendar timestamp from YYYY-MM-DD output,
     * with a deterministic local Kotlin fallback for English/Bangla date phrases
     * ("13 December", "Dec 13", "yesterday", "গতকাল", "2 days ago", "13/12").
     */
    internal fun resolveDraftTimestamp(
        rawIsoDate: String,
        userInput: String,
        todayIso: String
    ): Long {
        val nowCal = Calendar.getInstance()

        fun buildLocalMillis(year: Int, monthZeroBased: Int, day: Int): Long {
            return Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, monthZeroBased.coerceIn(0, 11))
                val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                set(Calendar.DAY_OF_MONTH, day.coerceIn(1, maxDay))
                // Keep current local time-of-day (or noon if past day) so timezone offsets never shift date
                if (year != nowCal.get(Calendar.YEAR) ||
                    monthZeroBased != nowCal.get(Calendar.MONTH) ||
                    day != nowCal.get(Calendar.DAY_OF_MONTH)
                ) {
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
            }.timeInMillis
        }

        // 1. If Groq returned a valid YYYY-MM-DD that differs from today, trust it directly
        val isoRegex = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""")
        val isoMatch = isoRegex.find(rawIsoDate)
        if (isoMatch != null && rawIsoDate != todayIso) {
            val y = isoMatch.groupValues[1].toIntOrNull()
            val m = isoMatch.groupValues[2].toIntOrNull()
            val d = isoMatch.groupValues[3].toIntOrNull()
            if (y != null && m != null && d != null && m in 1..12 && d in 1..31) {
                return buildLocalMillis(y, m - 1, d)
            }
        }

        // 2. Deterministic local fallback if user text explicitly mentions a past/specific date
        val normalized = normalizeBanglaDigits(userInput).lowercase(Locale.US)

        if (normalized.contains("day before yesterday") || normalized.contains("গত পরশু") || normalized.contains("পরশু")) {
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -2) }
            return buildLocalMillis(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
        }
        if (normalized.contains("yesterday") || normalized.contains("গতকাল")) {
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
            return buildLocalMillis(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
        }
        val daysAgoMatch = Regex("""(\d{1,2})\s+days?\s+ago""").find(normalized)
        if (daysAgoMatch != null) {
            val delta = daysAgoMatch.groupValues[1].toIntOrNull() ?: 0
            if (delta in 1..365) {
                val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -delta) }
                return buildLocalMillis(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
            }
        }

        val monthMap = mapOf(
            "jan" to 0, "january" to 0, "জানুয়ারি" to 0,
            "feb" to 1, "february" to 1, "ফেব্রুয়ারি" to 1,
            "mar" to 2, "march" to 2, "মার্চ" to 2,
            "apr" to 3, "april" to 3, "এপ্রিল" to 3,
            "may" to 4, "মে" to 4,
            "jun" to 5, "june" to 5, "জুন" to 5,
            "jul" to 6, "july" to 6, "জুলাই" to 6,
            "aug" to 7, "august" to 7, "আগস্ট" to 7,
            "sep" to 8, "sept" to 8, "september" to 8, "সেপ্টেম্বর" to 8,
            "oct" to 9, "october" to 9, "অক্টোবর" to 9,
            "nov" to 10, "november" to 10, "নভেম্বর" to 10,
            "dec" to 11, "december" to 11, "ডিসেম্বর" to 11
        )
        val monthAlternation = monthMap.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }

        // "13 December [2026]" or "13th Dec" (pick last match in case user said "today is 14 December, add ... from 13 December")
        val dayMonthRegex = Regex("""\b(\d{1,2})(?:st|nd|rd|th)?\s+($monthAlternation)(?:\s*,?\s*(\d{4}))?\b""")
        val dmMatches = dayMonthRegex.findAll(normalized).toList()
        if (dmMatches.isNotEmpty()) {
            val chosen = dmMatches.last()
            val d = chosen.groupValues[1].toIntOrNull()
            val m = monthMap[chosen.groupValues[2]]
            val y = chosen.groupValues[3].toIntOrNull() ?: nowCal.get(Calendar.YEAR)
            if (d != null && m != null && d in 1..31) {
                return buildLocalMillis(y, m, d)
            }
        }

        // "December 13 [2026]" or "Dec 13th"
        val monthDayRegex = Regex("""\b($monthAlternation)\s+(\d{1,2})(?:st|nd|rd|th)?(?:\s*,?\s*(\d{4}))?\b""")
        val mdMatches = monthDayRegex.findAll(normalized).toList()
        if (mdMatches.isNotEmpty()) {
            val chosen = mdMatches.last()
            val m = monthMap[chosen.groupValues[1]]
            val d = chosen.groupValues[2].toIntOrNull()
            val y = chosen.groupValues[3].toIntOrNull() ?: nowCal.get(Calendar.YEAR)
            if (d != null && m != null && d in 1..31) {
                return buildLocalMillis(y, m, d)
            }
        }

        // 3. Fallback to valid ISO match if it equaled today, or current time
        if (isoMatch != null) {
            val y = isoMatch.groupValues[1].toIntOrNull()
            val m = isoMatch.groupValues[2].toIntOrNull()
            val d = isoMatch.groupValues[3].toIntOrNull()
            if (y != null && m != null && d != null && m in 1..12 && d in 1..31) {
                return buildLocalMillis(y, m - 1, d)
            }
        }
        return System.currentTimeMillis()
    }

    private fun normalizeBanglaDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(
                when (ch) {
                    '০' -> '0'
                    '১' -> '1'
                    '২' -> '2'
                    '৩' -> '3'
                    '৪' -> '4'
                    '৫' -> '5'
                    '৬' -> '6'
                    '৭' -> '7'
                    '৮' -> '8'
                    '৯' -> '9'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    /**
     * Answers financial questions using Groq OpenAI-compatible Function Calling where ALL math
     * is executed strictly in Kotlin over local Room snapshots. Groq only explains verified figures.
     */
    suspend fun answerQueryWithGroqTools(
        apiKey: String,
        modelSlug: String,
        query: String,
        wallets: List<WalletEntity>,
        transactions: List<TransactionEntity>,
        people: List<PeopleEntryWithHistory>,
        commutes: List<CommuteLogEntity>,
        vaultPrincipal: Double,
        vaultGoal: Double
    ): Result<LocalMathAnswer> = withContext(Dispatchers.IO) {
        runCatching {
            val localBaseline = computeLocalMathSnapshot(
                query = query,
                wallets = wallets,
                transactions = transactions,
                people = people,
                commutes = commutes,
                vaultPrincipal = vaultPrincipal,
                vaultGoal = vaultGoal
            )

            val tools = buildLocalDaoToolSpecs()
            val systemPrompt = """
                You are POCKET, a warm, optimistic, personal BDT ledger assistant.
                NEVER invent or calculate financial numbers yourself. ALWAYS call one of the provided local SQLite tools to read exact Kotlin-computed figures, and then write a concise, encouraging 2-sentence English explanation citing ONLY those exact tool numbers.
                Highlight positive momentum (like available liquidity, savings progress, or mindful control) while staying 100% honest and accurate.
                Respond strictly in clear, natural English using exact ৳ figures. Never use Bangla script.
            """.trimIndent()

            val messages = JSONArray()
                .put(JSONObject().put("role", "system").put("content", systemPrompt))
                .put(JSONObject().put("role", "user").put("content", query))

            val firstReqBody = JSONObject().apply {
                put("model", modelSlug)
                put("temperature", 0.25)
                put("tools", tools)
                put("tool_choice", "auto")
                put("messages", messages)
            }

            val firstJson = executeChatCompletion(apiKey, firstReqBody)
            val firstMsg = firstJson.getJSONArray("choices").getJSONObject(0).getJSONObject("message")
            val toolCalls = firstMsg.optJSONArray("tool_calls")

            val rawFinalText = if (toolCalls != null && toolCalls.length() > 0) {
                messages.put(firstMsg)
                for (i in 0 until toolCalls.length()) {
                    val call = toolCalls.getJSONObject(i)
                    val callId = call.getString("id")
                    val fnName = call.getJSONObject("function").getString("name")
                    val toolResult = executeLocalKotlinTool(
                        fnName = fnName,
                        wallets = wallets,
                        transactions = transactions,
                        people = people,
                        commutes = commutes,
                        vaultPrincipal = vaultPrincipal,
                        vaultGoal = vaultGoal
                    )
                    messages.put(
                        JSONObject()
                            .put("role", "tool")
                            .put("tool_call_id", callId)
                            .put("content", toolResult)
                    )
                }
                val secondReqBody = JSONObject().apply {
                    put("model", modelSlug)
                    put("temperature", 0.25)
                    put("messages", messages)
                }
                val secondJson = executeChatCompletion(apiKey, secondReqBody)
                secondJson.getJSONArray("choices").getJSONObject(0).getJSONObject("message")
                    .optString("content", "").trim()
            } else {
                firstMsg.optString("content", "").trim()
            }

            val cleanedText = rawFinalText.replace(Regex("(?s)<think>.*?</think>"), " ").trim()
            val explanation = cleanedText.ifBlank { localBaseline.narrativeEn }
            localBaseline.copy(
                queryTitle = "GROQ + LOCAL SQLITE MATH",
                narrativeEn = explanation,
                narrativeBn = explanation,
                poweredByGroq = true,
                providerBadge = "GROQ"
            )
        }
    }

    /**
     * 100% deterministic local Kotlin math over Room SQLite snapshots for the Daily Financial Voice Brief.
     * Zero LLM arithmetic — every figure is pre-computed here before calling Groq.
     */
    fun computeDailyBriefMetrics(
        wallets: List<WalletEntity>,
        transactions: List<TransactionEntity>,
        people: List<PeopleEntryWithHistory>,
        commutes: List<CommuteLogEntity>,
        monthlyEarningTarget: Double
    ): DailyBriefMathMetrics {
        val nowCal = Calendar.getInstance(PocketLedgerCalculator.DHAKA_TIME_ZONE)
        val nowMillis = nowCal.timeInMillis
        val todayYear = nowCal.get(Calendar.YEAR)
        val todayMonth = nowCal.get(Calendar.MONTH)
        val todayDay = nowCal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = nowCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val remainingDaysInMonth = (daysInMonth - todayDay + 1).coerceAtLeast(1)

        val todayStartCal = Calendar.getInstance(PocketLedgerCalculator.DHAKA_TIME_ZONE).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStartMs = todayStartCal.timeInMillis
        val weekStartMs = todayStartMs - 6L * 86_400_000L

        val walletSummary = PocketLedgerCalculator.computeWalletSummary(wallets)
        val totalLiquid = walletSummary.coreActiveBalance
        val savingsBal = walletSummary.savingsBalance
        val walletMap = wallets.associate { it.name to it.balance }

        val nonTransferTxs = transactions.filter { !it.isDeleted && it.type != "transfer" }
        val todayTxs = nonTransferTxs.filter {
            it.year == todayYear && it.monthIndex == todayMonth && it.dayOfMonth == todayDay
        }
        val todayCashflow = PocketLedgerCalculator.computeCashflow(transactions, "Day", nowMillis)
        val monthCashflow = PocketLedgerCalculator.computeCashflow(transactions, "This Month", nowMillis)

        val todaySpent = todayCashflow.spent
        val todayEarned = todayCashflow.earned
        val todayNet = todayCashflow.net

        val monthEarned = monthCashflow.earned
        val monthSpent = monthCashflow.spent
        val safePerDay = (totalLiquid.coerceAtLeast(0.0)) / remainingDaysInMonth

        val todayTopCat = todayCashflow.expenseCategoryTotals.firstOrNull()
        val weekTopCat = if (todayTopCat == null) {
            PocketLedgerCalculator.computeCashflow(transactions, "Week", nowMillis)
                .expenseCategoryTotals.firstOrNull()
        } else null

        val topCatLabel = todayTopCat?.key ?: weekTopCat?.key ?: "None"
        val topCatAmount = todayTopCat?.value ?: weekTopCat?.value ?: 0.0
        val topCatScope = if (todayTopCat != null) "today" else "this week"

        val todayCommutes = commutes.filter { !it.isDeleted && it.timestampMillis >= todayStartMs }
        val todayCommuteSpend = todayCommutes.sumOf { it.fare }
        val todayCommuteTrips = todayCommutes.size

        val monthCommuteSummary = PocketLedgerCalculator.computeTransportMonthSummary(
            transactions = transactions,
            commuteLogs = commutes,
            year = todayYear,
            monthIndex = todayMonth
        )
        val monthCommuteSpend = monthCommuteSummary.totalMonthlySpend
        val monthCommuteTrips = monthCommuteSummary.tripCount
        val topCommuteMode = monthCommuteSummary.modalBreakdown.firstOrNull()?.mode ?: "None"

        val peopleSummary = PocketLedgerCalculator.computePeopleSummary(people)
        val lentOut = peopleSummary.totalLentRemaining
        val borrowed = peopleSummary.totalBorrowedRemaining

        val highlightSource = if (todayTxs.isNotEmpty()) todayTxs else nonTransferTxs.take(5)
        val recentHighlights = highlightSource.take(3).map { tx ->
            val verb = if (tx.type == "income") "earned" else "spent"
            val amt = String.format(Locale.US, "%,d taka", abs(tx.amount).roundToInt())
            "$verb $amt on ${tx.title} (${tx.category}) via ${tx.walletName}"
        }

        return DailyBriefMathMetrics(
            totalLiquidBalance = totalLiquid,
            savingsBalance = savingsBal,
            walletBalances = walletMap,
            todaySpent = todaySpent,
            todayEarned = todayEarned,
            todayNet = todayNet,
            monthEarned = monthEarned,
            monthSpent = monthSpent,
            monthlyEarningTarget = monthlyEarningTarget,
            safeToSpendPerDay = safePerDay,
            topCategoryLabel = topCatLabel,
            topCategoryAmount = topCatAmount,
            topCategoryScope = topCatScope,
            todayCommuteSpend = todayCommuteSpend,
            todayCommuteTrips = todayCommuteTrips,
            monthCommuteSpend = monthCommuteSpend,
            monthCommuteTrips = monthCommuteTrips,
            topCommuteMode = topCommuteMode,
            activeLentOut = lentOut,
            activeBorrowed = borrowed,
            recentHighlights = recentHighlights
        )
    }

    /**
     * Step 1 of Daily Financial Voice Brief:
     * Researches all verified local Room SQLite balances, transactions, commutes, and People Ledger records,
     * then asks the selected Groq LLM for a crisp, warm 3-to-4 sentence spoken English briefing.
     *
     * Handles reasoning models (`openai/gpt-oss-120b`, Qwen) safely with high `max_completion_tokens`,
     * `reasoning_effort = "low"`, `<think>` stripping, and a verified local English fallback so Orpheus TTS
     * NEVER fails with an empty script.
     */
    suspend fun generateDailyVoiceBriefScript(
        apiKey: String,
        modelSlug: String,
        metrics: DailyBriefMathMetrics,
        displayName: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) { "Configure your Groq API key in Settings first." }

            fun wholeTaka(v: Double): String {
                val rounded = abs(v).roundToInt()
                return String.format(Locale.US, "%,d taka", rounded)
            }

            val walletsJson = JSONObject().apply {
                metrics.walletBalances.forEach { (name, bal) ->
                    put(name, wholeTaka(bal))
                }
            }
            val highlightsArr = JSONArray().apply {
                metrics.recentHighlights.forEach { put(it) }
            }

            val factsJson = JSONObject().apply {
                put("user_first_name", displayName.trim().split(" ").firstOrNull().orEmpty())
                put("total_liquid_balance", wholeTaka(metrics.totalLiquidBalance))
                put("savings_vault_balance", wholeTaka(metrics.savingsBalance))
                put("wallet_balances", walletsJson)
                put("today_spent", wholeTaka(metrics.todaySpent))
                put("today_earned", wholeTaka(metrics.todayEarned))
                put("today_net", (if (metrics.todayNet < 0) "minus " else "") + wholeTaka(metrics.todayNet))
                put("month_earned_so_far", wholeTaka(metrics.monthEarned))
                put("month_spent_so_far", wholeTaka(metrics.monthSpent))
                if (metrics.monthlyEarningTarget > 0.0) {
                    val remaining = (metrics.monthlyEarningTarget - metrics.monthEarned).coerceAtLeast(0.0)
                    put("monthly_earning_target", wholeTaka(metrics.monthlyEarningTarget))
                    put("earning_target_remaining", wholeTaka(remaining))
                }
                put("safe_to_spend_per_day", wholeTaka(metrics.safeToSpendPerDay))
                put("top_spending_category", metrics.topCategoryLabel)
                put("top_spending_category_amount", wholeTaka(metrics.topCategoryAmount))
                put("top_spending_category_scope", metrics.topCategoryScope)
                put("today_commute_trips", metrics.todayCommuteTrips)
                put("today_commute_spend", wholeTaka(metrics.todayCommuteSpend))
                put("month_commute_trips", metrics.monthCommuteTrips)
                put("month_commute_spend", wholeTaka(metrics.monthCommuteSpend))
                put("top_commute_mode", metrics.topCommuteMode)
                put("active_lent_out", wholeTaka(metrics.activeLentOut))
                put("active_borrowed", wholeTaka(metrics.activeBorrowed))
                put("recent_activity_highlights", highlightsArr)
                put("is_fresh_zero_activity_day", metrics.todaySpent == 0.0 && metrics.todayEarned == 0.0 && metrics.todayCommuteTrips == 0)
            }

            val systemPrompt = """
                You are POCKET, a warm, upbeat personal CFO delivering a Daily Financial Voice Brief in clear, natural English.
                STRICT RULES:
                1. Write 3 to 4 crisp spoken sentences (around 360 to 520 characters total) summarizing the user's real financial picture.
                2. Use ONLY the verified facts in the provided JSON. NEVER do new math or invent numbers.
                3. Output 100% plain spoken English prose ONLY. Write currency strictly as "taka" (for example: "1,450 taka").
                4. NEVER use the ৳ symbol, emojis, markdown, asterisks, bullet points, headings, or Bangla script. Refer to receivables as "lent out" and payables as "borrowed".
                5. Mention their active liquid balance across wallets, savings reserve if non-zero, today's or this month's earnings/spending highlights (including commute or top category when relevant), and any active lent out or borrowed balances in an encouraging, natural tone.
                6. Output ONLY the final spoken briefing text — no preamble, no quotes, no commentary.
            """.trimIndent()

            val userPrompt = "Write today's spoken English Personal CFO audio brief from these verified local ledger facts:\n$factsJson"

            val payload = JSONObject().apply {
                put("model", modelSlug)
                put("temperature", 0.35)
                // Reasoning models (gpt-oss-120b / Qwen 3) need generous completion headroom so content is never truncated empty
                put("max_completion_tokens", 1200)
                if (modelSlug.contains("gpt-oss", ignoreCase = true)) {
                    put("reasoning_effort", "low")
                }
                put(
                    "messages",
                    JSONArray()
                        .put(JSONObject().put("role", "system").put("content", systemPrompt))
                        .put(JSONObject().put("role", "user").put("content", userPrompt))
                )
            }

            val rawLlmContent = runCatching {
                val json = executeChatCompletion(cleanKey, payload)
                val msgObj = json
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                val rawContent = msgObj.optString("content", "")
                    .replace(Regex("(?s)<think>.*?</think>"), " ")
                    .trim()
                OrpheusTtsClient.sanitizeForOrpheusEnglish(rawContent)
            }.getOrDefault("")

            // Guarantee we ALWAYS hand a verified, natural spoken English script to Groq Orpheus TTS
            if (rawLlmContent.length >= 25) {
                rawLlmContent
            } else {
                buildDeterministicEnglishBrief(metrics, displayName)
            }
        }
    }

    private fun buildDeterministicEnglishBrief(
        metrics: DailyBriefMathMetrics,
        displayName: String
    ): String {
        fun taka(v: Double): String = String.format(Locale.US, "%,d taka", abs(v).roundToInt())
        val firstName = displayName.trim().split(" ").firstOrNull().orEmpty()
        val greeting = if (firstName.isNotBlank()) "Hello $firstName, here is your daily financial brief." else "Here is your daily financial brief."

        val liquidSentence = buildString {
            append("Your active liquid balance across Cash, bKash, Nagad, and Bank is ${taka(metrics.totalLiquidBalance)}")
            if (metrics.savingsBalance > 0.0) {
                append(", with ${taka(metrics.savingsBalance)} safely set aside in your Savings Vault")
            }
            append(".")
        }

        val activitySentence = when {
            metrics.todaySpent > 0.0 || metrics.todayEarned > 0.0 -> buildString {
                append("Today you earned ${taka(metrics.todayEarned)} and spent ${taka(metrics.todaySpent)}")
                if (metrics.topCategoryLabel != "None" && metrics.topCategoryAmount > 0.0) {
                    append(", led by ${metrics.topCategoryLabel} at ${taka(metrics.topCategoryAmount)}")
                }
                if (metrics.todayCommuteTrips > 0) {
                    append(", including ${metrics.todayCommuteTrips} commute ${if (metrics.todayCommuteTrips == 1) "trip" else "trips"} for ${taka(metrics.todayCommuteSpend)}")
                }
                append(".")
            }
            metrics.monthEarned > 0.0 || metrics.monthSpent > 0.0 -> {
                "No transactions are logged yet today, while this month shows ${taka(metrics.monthEarned)} earned and ${taka(metrics.monthSpent)} spent with a daily pace of ${taka(metrics.safeToSpendPerDay)}."
            }
            else -> {
                "Today is a clean slate with zero spending logged so far, giving you a fresh start to track your wallets and commute costs."
            }
        }

        val closingSentence = when {
            metrics.activeLentOut > 0.0 && metrics.activeBorrowed > 0.0 ->
                "On your people ledger, you have ${taka(metrics.activeLentOut)} lent out and ${taka(metrics.activeBorrowed)} borrowed."
            metrics.activeLentOut > 0.0 ->
                "On your people ledger, you currently have ${taka(metrics.activeLentOut)} lent out waiting to be collected."
            metrics.activeBorrowed > 0.0 ->
                "Keep in mind you currently have ${taka(metrics.activeBorrowed)} borrowed on your people ledger."
            metrics.monthlyEarningTarget > 0.0 -> {
                val rem = (metrics.monthlyEarningTarget - metrics.monthEarned).coerceAtLeast(0.0)
                if (rem <= 0.0) "Congratulations, you have already met your monthly earning target of ${taka(metrics.monthlyEarningTarget)}."
                else "You have ${taka(rem)} left to reach your monthly earning target of ${taka(metrics.monthlyEarningTarget)}."
            }
            else -> "Your accounts are balanced and ready for the day ahead."
        }

        return OrpheusTtsClient.sanitizeForOrpheusEnglish("$greeting $liquidSentence $activitySentence $closingSentence")
    }

    private fun executeChatCompletion(apiKey: String, body: JSONObject): JSONObject {
        val req = Request.Builder()
            .url("$BASE_URL/chat/completions")
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val errMsg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message")
                }.getOrNull()
                throw IllegalStateException(errMsg ?: "Groq API error (${resp.code})")
            }
            return JSONObject(raw)
        }
    }

    private fun buildLocalDaoToolSpecs(): JSONArray {
        fun tool(name: String, desc: String) = JSONObject().apply {
            put("type", "function")
            put(
                "function",
                JSONObject().apply {
                    put("name", name)
                    put("description", desc)
                    put(
                        "parameters",
                        JSONObject().put("type", "object").put("properties", JSONObject())
                    )
                }
            )
        }
        return JSONArray()
            .put(tool("get_wallet_balances", "Get exact live BDT balances of Cash, bKash, Nagad, Bank and total liquid balance"))
            .put(tool("get_spending_summary", "Get exact Kotlin-computed total income, expense, net cashflow, and category breakdown"))
            .put(tool("get_people_ledger_summary", "Get exact Lent (পাওনা) receivables, Borrowed (দেনা) payables, and active people balances"))
            .put(tool("get_commute_summary", "Get exact Dhaka commute spend, trip count, average fare, and top transit mode"))
            .put(tool("get_vault_status", "Get exact Savings Vault principal, emergency goal, and completion percentage"))
    }

    private fun executeLocalKotlinTool(
        fnName: String,
        wallets: List<WalletEntity>,
        transactions: List<TransactionEntity>,
        people: List<PeopleEntryWithHistory>,
        commutes: List<CommuteLogEntity>,
        vaultPrincipal: Double,
        vaultGoal: Double
    ): String {
        val obj = JSONObject()
        when (fnName) {
            "get_wallet_balances" -> {
                val walletSummary = PocketLedgerCalculator.computeWalletSummary(wallets)
                obj.put("total_liquid_bdt", walletSummary.coreActiveBalance)
                obj.put("savings_vault_bdt", walletSummary.savingsBalance)
                val arr = JSONArray()
                wallets.forEach { arr.put(JSONObject().put("wallet", it.name).put("balance_bdt", it.balance)) }
                obj.put("wallets", arr)
            }
            "get_spending_summary" -> {
                val cashflow = PocketLedgerCalculator.computeCashflow(transactions, "All")
                obj.put("total_income_bdt", cashflow.earned)
                obj.put("total_expense_bdt", cashflow.spent)
                obj.put("net_cashflow_bdt", cashflow.net)
                obj.put("transaction_count", cashflow.incomeCount + cashflow.expenseCount)
                val cats = JSONObject()
                cashflow.expenseCategoryTotals.forEach { (k, v) -> cats.put(k, v) }
                obj.put("expense_by_category", cats)
            }
            "get_people_ledger_summary" -> {
                val peopleSummary = PocketLedgerCalculator.computePeopleSummary(people)
                val lentRemaining = peopleSummary.totalLentRemaining
                val borrowedRemaining = peopleSummary.totalBorrowedRemaining
                obj.put("lent_pawna_remaining_bdt", lentRemaining)
                obj.put("borrowed_dena_remaining_bdt", borrowedRemaining)
                obj.put("net_people_position_bdt", lentRemaining - borrowedRemaining)
                val arr = JSONArray()
                people.filter { !it.isSettled }.forEach {
                    arr.put(
                        JSONObject()
                            .put("person", it.entry.personName)
                            .put("type", it.entry.entryType)
                            .put("remaining_bdt", it.remainingAmount)
                            .put("origin_wallet", it.entry.originWalletName)
                    )
                }
                obj.put("open_records", arr)
            }
            "get_commute_summary" -> {
                val nowCal = Calendar.getInstance(PocketLedgerCalculator.DHAKA_TIME_ZONE)
                val monthSummary = PocketLedgerCalculator.computeTransportMonthSummary(
                    transactions = transactions,
                    commuteLogs = commutes,
                    year = nowCal.get(Calendar.YEAR),
                    monthIndex = nowCal.get(Calendar.MONTH)
                )
                obj.put("total_commute_bdt", monthSummary.totalMonthlySpend)
                obj.put("trip_count", monthSummary.tripCount)
                obj.put("average_fare_bdt", monthSummary.avgFare)
                obj.put("top_mode", monthSummary.modalBreakdown.firstOrNull()?.mode ?: "None")
            }
            "get_vault_status" -> {
                val pct = if (vaultGoal > 0) (vaultPrincipal / vaultGoal) * 100.0 else 0.0
                obj.put("vault_principal_bdt", vaultPrincipal)
                obj.put("vault_goal_bdt", vaultGoal)
                obj.put("goal_progress_percent", pct)
            }
        }
        return obj.toString()
    }

    fun computeLocalMathSnapshot(
        query: String,
        wallets: List<WalletEntity>,
        transactions: List<TransactionEntity>,
        people: List<PeopleEntryWithHistory>,
        commutes: List<CommuteLogEntity>,
        vaultPrincipal: Double,
        vaultGoal: Double
    ): LocalMathAnswer {
        val lower = query.lowercase()
        val walletSummary = PocketLedgerCalculator.computeWalletSummary(wallets)
        val totalLiquid = walletSummary.coreActiveBalance
        val allCashflow = PocketLedgerCalculator.computeCashflow(transactions, "All")
        val totalIn = allCashflow.earned
        val totalOut = allCashflow.spent
        val net = allCashflow.net

        return when {
            "owe" in lower || "pawna" in lower || "dena" in lower || "lent" in lower || "borrowed" in lower || "দেনা" in lower || "পাওনা" in lower -> {
                val peopleSummary = PocketLedgerCalculator.computePeopleSummary(people)
                val lent = peopleSummary.totalLentRemaining
                val borrowed = peopleSummary.totalBorrowedRemaining
                val peopleNet = lent - borrowed
                val ratio = if (lent + borrowed > 0) (lent / (lent + borrowed)).toFloat().coerceIn(0f, 1f) else 0f
                LocalMathAnswer(
                    queryTitle = "LOCAL SQLITE MATH • PEOPLE LEDGER",
                    metric1Label = "LENT (RECEIVABLE)",
                    metric1Value = BdtFormatter.formatCompact(lent),
                    metric2Label = "BORROWED (PAYABLE)",
                    metric2Value = BdtFormatter.formatCompact(borrowed),
                    metric3Label = "NET",
                    metric3Value = BdtFormatter.formatSignedCompact(peopleNet),
                    progressLabel = "Open Receivables Share",
                    progressRatioText = "${people.count { !it.isSettled }} active records",
                    progressFraction = ratio,
                    narrativeEn = "Local Room math: Others owe you ${BdtFormatter.formatWhole(lent)} and you owe ${BdtFormatter.formatWhole(borrowed)} (Net ${BdtFormatter.formatSignedWhole(peopleNet)}).",
                    narrativeBn = "স্থানীয় হিসাব: পাওনা ${BdtFormatter.formatWhole(lent)} এবং দেনা ${BdtFormatter.formatWhole(borrowed)} (নিট ${BdtFormatter.formatSignedWhole(peopleNet)})।"
                )
            }

            "commute" in lower || "transport" in lower || "rickshaw" in lower || "metro" in lower || "cng" in lower || "ভাড়া" in lower || "রিকশা" in lower || "ট্রান্সপোর্ট" in lower || "যাতায়াত" in lower || "মেট্রো" in lower || "বাস" in lower -> {
                val nowCal = Calendar.getInstance(PocketLedgerCalculator.DHAKA_TIME_ZONE)
                val monthSummary = PocketLedgerCalculator.computeTransportMonthSummary(
                    transactions = transactions,
                    commuteLogs = commutes,
                    year = nowCal.get(Calendar.YEAR),
                    monthIndex = nowCal.get(Calendar.MONTH)
                )
                val commuteSum = monthSummary.totalMonthlySpend
                val count = monthSummary.tripCount
                val avg = monthSummary.avgFare
                val cap = 6000.0
                val ratio = (commuteSum / cap).toFloat().coerceIn(0f, 1f)
                LocalMathAnswer(
                    queryTitle = "LOCAL SQLITE MATH • TRANSPORT",
                    metric1Label = "TOTAL SPEND",
                    metric1Value = BdtFormatter.formatWhole(commuteSum),
                    metric2Label = "TRIPS",
                    metric2Value = "$count",
                    metric3Label = "AVG FARE",
                    metric3Value = BdtFormatter.formatWhole(avg),
                    progressLabel = "Monthly Transport Reference",
                    progressRatioText = "${BdtFormatter.formatWhole(commuteSum)} / ${BdtFormatter.formatWhole(cap)}",
                    progressFraction = ratio,
                    narrativeEn = "This month you've tracked $count transport trips totaling ${BdtFormatter.formatWhole(commuteSum)} (avg ${BdtFormatter.formatWhole(avg)} per trip) — great visibility on your daily travel!",
                    narrativeBn = "দারুণ! এই মাসে ${count}টি যাতায়াতে আপনার ট্রান্সপোর্ট খরচ ${BdtFormatter.formatWhole(commuteSum)} (প্রতি ট্রিপে গড়ে ${BdtFormatter.formatWhole(avg)})।"
                )
            }

            "vault" in lower || "save" in lower || "saving" in lower || "সঞ্চয়" in lower || "সেভিংস" in lower || "ভল্ট" in lower -> {
                val ratio = if (vaultGoal > 0) (vaultPrincipal / vaultGoal).toFloat().coerceIn(0f, 1f) else 0f
                LocalMathAnswer(
                    queryTitle = "LOCAL SQLITE MATH • VAULT",
                    metric1Label = "VAULT",
                    metric1Value = BdtFormatter.formatCompact(vaultPrincipal),
                    metric2Label = "LIQUID",
                    metric2Value = BdtFormatter.formatCompact(totalLiquid),
                    metric3Label = "GOAL",
                    metric3Value = "${(ratio * 100).roundToInt()}%",
                    progressLabel = "Savings Goal Progress",
                    progressRatioText = "${BdtFormatter.formatCompact(vaultPrincipal)} / ${BdtFormatter.formatCompact(vaultGoal)}",
                    progressFraction = ratio,
                    narrativeEn = "Your Savings Vault holds ${BdtFormatter.formatWhole(vaultPrincipal)} (${(ratio * 100).roundToInt()}% toward your goal), with ${BdtFormatter.formatWhole(totalLiquid)} ready across your wallets — steady progress!",
                    narrativeBn = "চমৎকার অগ্রগতি! আপনার সেভিংস ভল্টে ${BdtFormatter.formatWhole(vaultPrincipal)} জমা আছে (লক্ষ্যের ${(ratio * 100).roundToInt()}%) এবং ওয়ালেটগুলোতে ${BdtFormatter.formatWhole(totalLiquid)} ব্যালেন্স রয়েছে।"
                )
            }

            else -> {
                val savingsRate = if (totalIn > 0) ((net / totalIn) * 100.0).coerceIn(0.0, 100.0) else 0.0
                LocalMathAnswer(
                    queryTitle = "LOCAL SQLITE MATH • CASHFLOW",
                    metric1Label = "INFLOW",
                    metric1Value = "+" + BdtFormatter.formatCompact(totalIn),
                    metric2Label = "OUTFLOW",
                    metric2Value = "-" + BdtFormatter.formatCompact(totalOut),
                    metric3Label = "LIQUID",
                    metric3Value = BdtFormatter.formatCompact(totalLiquid),
                    progressLabel = "Savings Efficiency",
                    progressRatioText = "${savingsRate.roundToInt()}% retained",
                    progressFraction = (savingsRate / 100.0).toFloat(),
                    narrativeEn = if (allCashflow.incomeCount + allCashflow.expenseCount == 0) {
                        "Your ledger is currently at ৳0.00. Log your first income or expense to unlock live cashflow analytics."
                    } else {
                        "Local Room math: Total inflow is ${BdtFormatter.formatWhole(totalIn)} against ${BdtFormatter.formatWhole(totalOut)} outflow, leaving ${BdtFormatter.formatWhole(totalLiquid)} across your 4 wallets."
                    },
                    narrativeBn = if (allCashflow.incomeCount + allCashflow.expenseCount == 0) {
                        "আপনার লেজারটি এখন ৳0.00 থেকে শুরু হয়েছে। প্রথম আয় বা ব্যয় যোগ করলে লাইভ বিশ্লেষণ দেখাবে।"
                    } else {
                        "স্থানীয় হিসাব: মোট আয় ${BdtFormatter.formatWhole(totalIn)} এবং ব্যয় ${BdtFormatter.formatWhole(totalOut)}। ৪টি ওয়ালেটে মোট ${BdtFormatter.formatWhole(totalLiquid)} আছে।"
                    }
                )
            }
        }
    }

    fun buildLocalBriefing(
        horizon: String,
        wallets: List<WalletEntity>,
        transactions: List<TransactionEntity>,
        people: List<PeopleEntryWithHistory>,
        commutes: List<CommuteLogEntity>
    ): AiBriefingSummary {
        val periodKey = when (horizon) {
            "daily" -> "Day"
            "weekly" -> "Week"
            else -> "This Month"
        }
        val cashflow = PocketLedgerCalculator.computeCashflow(transactions, periodKey)
        val inflow = cashflow.earned
        val outflow = cashflow.spent
        val net = cashflow.net

        val topCategories = cashflow.expenseCategoryTotals.take(3)
        val maxCat = topCategories.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
        val bars = topCategories.map { (cat, sum) ->
            Triple(cat, sum, (sum / maxCat).toFloat().coerceIn(0.08f, 1f))
        }

        val richestWallet = wallets
            .filter { it.id in PocketTaxonomy.coreActiveWalletIds }
            .maxByOrNull { it.balance }
        val canRecommendSweep = richestWallet != null && richestWallet.balance >= 1000.0 && net > 0.0
        val sweepAmt = if (canRecommendSweep) {
            ((richestWallet!!.balance * 0.2).coerceAtMost(5000.0) / 100.0).roundToInt() * 100.0
        } else 0.0

        val labelUpper = when (horizon) {
            "weekly" -> "7 DAYS"
            "monthly" -> "30 DAYS"
            else -> "TODAY"
        }

        val hasData = (cashflow.incomeCount + cashflow.expenseCount) > 0
        val enSummary = if (!hasData) {
            "No entries recorded for this $horizon window yet. Log an income, expense, or Dhaka commute to generate your live BDT briefing."
        } else {
            "For this $horizon window, inflow totaled ${BdtFormatter.formatWhole(inflow)} against ${BdtFormatter.formatWhole(outflow)} outflow, leaving a net cashflow of ${BdtFormatter.formatSignedWhole(net)}."
        }
        val bnSummary = if (!hasData) {
            "এই সময়ে এখনো কোনো লেনদেন যোগ হয়নি। প্রথম আয় বা ব্যয় যোগ করলে লাইভ সারাংশ তৈরি হবে।"
        } else {
            "এই সময়ে মোট আয় ${BdtFormatter.formatWhole(inflow)} এবং ব্যয় ${BdtFormatter.formatWhole(outflow)} হয়েছে। নিট অবস্থান ${BdtFormatter.formatSignedWhole(net)}।"
        }

        return AiBriefingSummary(
            spokenTitle = "${horizon.replaceFirstChar { it.uppercase() }} Financial Briefing",
            transcriptEn = enSummary,
            transcriptBn = bnSummary,
            eyebrow = "VISUAL SUMMARY • $labelUpper",
            heading = if (hasData) "Cashflow & Category Pulse" else "Ready for Your First Entry",
            pillText = if (!hasData) "৳0 Baseline" else if (net >= 0) "Net Positive" else "Watch Burn",
            inflow = inflow,
            outflow = outflow,
            net = net,
            bars = bars,
            actionTitle = if (canRecommendSweep) "Recommended Vault Sweep" else "Build Your Liquidity Base",
            actionImpact = if (canRecommendSweep) "${richestWallet!!.name} → Savings Vault" else "No pending mutation",
            actionAmount = sweepAmt,
            actionWalletId = richestWallet?.id ?: "cash",
            actionWalletName = richestWallet?.name ?: "Cash",
            actionDesc = if (canRecommendSweep) {
                "Move ${BdtFormatter.formatWhole(sweepAmt)} surplus from ${richestWallet!!.name} into your Savings Vault? Nothing changes without your approval."
            } else {
                "Record income into any wallet to receive permission-gated savings recommendations."
            },
            actionKind = if (canRecommendSweep) "vault_deposit" else "none"
        )
    }

    private fun normalizeCategory(raw: String, type: String): String {
        val list = when (type) {
            "income" -> PocketTaxonomy.incomeCategories
            "transfer" -> PocketTaxonomy.transferCategories
            else -> PocketTaxonomy.expenseCategories
        }
        return list.firstOrNull { it.equals(raw.trim(), ignoreCase = true) } ?: "Others"
    }
}

object BdtFormatter {
    private const val MINUS = "\u2212"

    fun formatExact(amount: Double, masked: Boolean = false): String {
        if (masked) return "৳•••••"
        val sign = if (amount < -0.004) MINUS else ""
        val absVal = abs(amount)
        val whole = absVal.toLong()
        val frac = ((absVal - whole) * 100.0).roundToInt().coerceIn(0, 99)
        return "${sign}৳${formatIndianNumber(whole)}.${frac.toString().padStart(2, '0')}"
    }

    fun formatWhole(amount: Double, masked: Boolean = false): String {
        if (masked) return "৳•••••"
        val sign = if (amount < -0.49) MINUS else ""
        return "${sign}৳${formatIndianNumber(abs(amount).roundToLong())}"
    }

    fun formatSignedExact(amount: Double, masked: Boolean = false): String {
        if (masked) return "৳•••••"
        val sign = if (amount >= 0) "+" else MINUS
        return "$sign${formatExact(abs(amount), false)}"
    }

    fun formatSignedWhole(amount: Double, masked: Boolean = false): String {
        if (masked) return "৳•••••"
        val sign = if (amount >= 0) "+" else MINUS
        return "$sign${formatWhole(abs(amount), false)}"
    }

    fun formatCompact(amount: Double, masked: Boolean = false): String {
        if (masked) return "৳•••••"
        val sign = if (amount < -0.004) MINUS else ""
        val a = abs(amount)
        return sign + when {
            a >= 10_000_000.0 -> String.format(Locale.US, "৳%.2fCr", a / 10_000_000.0)
            a >= 100_000.0 -> String.format(Locale.US, "৳%.2fL", a / 100_000.0)
            a >= 10_000.0 -> String.format(Locale.US, "৳%.1fk", a / 1_000.0)
            else -> formatWhole(a, false)
        }
    }

    /**
     * Compact South Asian formatter for single-line hero FitAmount fallback (e.g., ৳12.5L / ৳1.2Cr; Bangla: লাখ/কোটি).
     */
    fun formatCompactSouthAsian(
        amount: Double,
        isBangla: Boolean = false,
        masked: Boolean = false,
        signed: Boolean = false
    ): String {
        if (masked) return "৳•••••"
        val sign = when {
            signed -> if (amount >= 0.0) "+" else MINUS
            amount < -0.004 -> MINUS
            else -> ""
        }
        val a = abs(amount)
        fun trimDec(value: Double, decimals: Int = 2): String {
            val raw = String.format(Locale.US, "%.${decimals}f", value)
            return raw.trimEnd('0').trimEnd('.')
        }
        val body = when {
            a >= 10_000_000.0 -> {
                val unit = if (isBangla) " কোটি" else "Cr"
                "৳${trimDec(a / 10_000_000.0, 2)}$unit"
            }
            a >= 100_000.0 -> {
                val unit = if (isBangla) " লাখ" else "L"
                "৳${trimDec(a / 100_000.0, 2)}$unit"
            }
            a >= 10_000.0 -> {
                val unit = if (isBangla) " হা." else "k"
                "৳${trimDec(a / 1_000.0, 1)}$unit"
            }
            else -> formatWhole(a, false)
        }
        return "$sign$body"
    }

    fun formatSignedCompact(amount: Double, masked: Boolean = false): String {
        if (masked) return "৳•••••"
        val sign = if (amount >= 0) "+" else MINUS
        return "$sign${formatCompact(abs(amount), false)}"
    }

    fun formatIndianNumber(value: Long): String {
        val str = value.toString()
        if (str.length <= 3) return str
        val lastThree = str.takeLast(3)
        val rest = str.dropLast(3)
        val grouped = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$grouped,$lastThree"
    }

    private fun Double.roundToLong(): Long = kotlin.math.round(this).toLong()
}
