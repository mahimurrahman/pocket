package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Calendar

object PocketTaxonomy {
    /** All 6 accounts supported across POCKET. */
    val walletIds = listOf("cash", "bkash", "nagad", "bank", "savings", "others")
    val walletNames = listOf("Cash", "bKash", "Nagad", "Bank", "Savings", "Others")

    /** Core operational wallets summed in the Home Hero Total Active Balance. */
    val coreActiveWalletIds = listOf("cash", "bkash", "nagad", "bank")

    val expenseCategories = listOf(
        "Food",
        "Bazar",
        "Transport",
        "Shopping",
        "Bills",
        "Rent",
        "Health",
        "Education",
        "Tech",
        "Gift",
        "Family",
        "Personal",
        "Others"
    )

    val incomeCategories = listOf(
        "Salary",
        "Family",
        "Parents",
        "Freelance",
        "Business",
        "Gift",
        "Refund",
        "Yield",
        "Tuition",
        "Others"
    )

    val transferCategories = listOf(
        "Wallet Move",
        "Vault",
        "Card Pay",
        "Others"
    )

    val transportModes = listOf(
        "Rickshaw",
        "Bus",
        "Metro",
        "CNG / Auto",
        "Leguna",
        "Ride / Bike",
        "On Foot"
    )

    fun iconKeyForTransportMode(mode: String): String = when (mode.lowercase()) {
        "rickshaw" -> "pedal_bike"
        "bus" -> "directions_bus"
        "metro" -> "train"
        "cng / auto", "cng", "auto" -> "local_taxi"
        "leguna" -> "airport_shuttle"
        "ride / bike", "bike", "ride", "uber", "pathao" -> "two_wheeler"
        "on foot", "walk" -> "directions_walk"
        else -> "directions_bus"
    }

    private val rentExclusionRegex = Regex(
        "(house\\s*rent|flat\\s*rent|room\\s*rent|office\\s*rent|shop\\s*rent|apartment\\s*rent|\\bmess\\b|বাসা|বাড়ি\\s*ভাড়া|ফ্ল্যাট\\s*ভাড়া|রুম\\s*ভাড়া|দোকান\\s*ভাড়া|মেস)",
        RegexOption.IGNORE_CASE
    )

    private val transportWordPatterns = listOf(
        Regex("\\b(transport|transportation|transit|commute|rickshaw|riksha|metro|mrt|bus|cng|auto|leguna|laguna|tempo|uber|pathao|motorbike|scooter|bike|ride|train|rail|fare|vara)\\b", RegexOption.IGNORE_CASE),
        Regex("(?:^|[\\s,•\\-/])(রিকশা|ভ্যান|মেট্রো|ট্রেন|সিএনজি|অটো|ট্যাক্সি|লেগুনা|টেম্পো|উবার|পাঠাও|বাইক|রাইড|যাতায়াত|পরিবহন|হেঁটে)(?:ে|ের|গুলো)?(?=$|[\\s,•\\-/!?.])"),
        Regex("(?:^|[\\s,•\\-/])বাস(?:ে|ের|গুলো)?(?=$|[\\s,•\\-/!?.])")
    )

    private val explicitTransitVehiclePatterns = listOf(
        Regex("\\b(rickshaw|riksha|metro|mrt|cng|leguna|laguna|uber|pathao|motorbike|train)\\b", RegexOption.IGNORE_CASE),
        Regex("(?:^|[\\s,•\\-/])(রিকশা|মেট্রো|সিএনজি|লেগুনা|উবার|পাঠাও|ট্রেন)(?:ে|ের|গুলো)?(?=$|[\\s,•\\-/!?.])")
    )

    fun inferTransportMode(raw: String): String {
        val t = raw.lowercase()
        return when {
            Regex("\\b(metro|mrt|train|rail)\\b").containsMatchIn(t) || "মেট্রো" in t || "ট্রেন" in t -> "Metro"
            Regex("\\b(cng|auto|taxi)\\b").containsMatchIn(t) || "সিএনজি" in t || "অটো" in t || "ট্যাক্সি" in t -> "CNG / Auto"
            Regex("\\b(leguna|laguna|tempo)\\b").containsMatchIn(t) || "লেগুনা" in t || "টেম্পো" in t -> "Leguna"
            Regex("\\b(uber|pathao|bike|ride|motorbike|scooter)\\b").containsMatchIn(t) || listOf("উবার", "পাঠাও", "বাইক", "রাইড").any { it in t } -> "Ride / Bike"
            Regex("\\b(walk|on foot)\\b").containsMatchIn(t) || "হেঁটে" in t || "হাঁটা" in t -> "On Foot"
            Regex("\\bbus\\b").containsMatchIn(t) || Regex("(?:^|[\\s,•\\-/])বাস(?:ে|ের|গুলো)?(?=$|[\\s,•\\-/!?.])").containsMatchIn(t) -> "Bus"
            Regex("\\b(rickshaw|riksha|van)\\b").containsMatchIn(t) || "রিকশা" in t || "ভ্যান" in t -> "Rickshaw"
            else -> "Rickshaw"
        }
    }

    fun isTransportKeyword(raw: String): Boolean {
        val t = raw.trim()
        if (t.isEmpty()) return false
        val hasRentMarker = rentExclusionRegex.containsMatchIn(t)
        if (hasRentMarker && explicitTransitVehiclePatterns.none { it.containsMatchIn(t) }) {
            return false
        }
        if (transportWordPatterns.any { it.containsMatchIn(t) }) return true
        // Only treat "ভাড়া" as transport fare if NOT paired with housing/shop words
        val hasBanglaFare = Regex("(?:^|[\\s,•\\-/])ভাড়া(?=$|[\\s,•\\-/!?.])").containsMatchIn(t)
        return hasBanglaFare && !hasRentMarker
    }

    fun walletNameForId(id: String): String = when (id.lowercase()) {
        "bkash" -> "bKash"
        "nagad" -> "Nagad"
        "bank" -> "Bank"
        "savings" -> "Savings"
        "others" -> "Others"
        else -> "Cash"
    }

    fun resolveWalletAlias(nameOrId: String): Pair<String, Boolean> {
        val lower = nameOrId.trim().lowercase()
        if (lower.isEmpty()) return "cash" to false
        return when {
            lower == "cash" || "cash" in lower || "ক্যাশ" in lower || "নগদ টাকা" in lower || "hand" in lower -> "cash" to false
            lower == "bkash" || "bkash" in lower || "b-kash" in lower || "বিকাশ" in lower -> "bkash" to false
            lower == "nagad" || "nagad" in lower || "নগদ" in lower -> "nagad" to false
            lower == "bank" || "bank" in lower || "ব্যাংক" in lower || "city" in lower || "brac" in lower || "dbbl" in lower || "ebl" in lower || "islami" in lower -> "bank" to false
            lower == "savings" || "saving" in lower || "vault" in lower || "সেভিংস" in lower || "সঞ্চয়" in lower || "ভল্ট" in lower -> "savings" to false
            lower == "others" || "other" in lower || "rocket" in lower || "upay" in lower || "card" in lower || "অন্যান্য" in lower -> "others" to false
            else -> "others" to true
        }
    }

    fun resolveWalletId(nameOrId: String): String = resolveWalletAlias(nameOrId).first

    fun iconKeyForCategory(category: String, type: String = "expense"): String {
        return when (category.lowercase()) {
            "food" -> "restaurant"
            "bazar" -> "shopping_basket"
            "transport" -> "directions_bus"
            "shopping" -> "shopping_bag"
            "bills" -> "bolt"
            "rent" -> "home"
            "health" -> "medical_services"
            "education", "tuition" -> "school"
            "tech" -> "devices"
            "gift" -> "card_giftcard"
            "family" -> "family_restroom"
            "parents" -> "diversity_1"
            "personal" -> "person"
            "salary" -> "work"
            "freelance" -> "laptop_mac"
            "business" -> "storefront"
            "refund" -> "replay"
            "yield" -> "trending_up"
            "vault", "savings" -> "savings"
            "wallet move", "card pay" -> "swap_horiz"
            else -> if (type == "income") "payments" else "receipt_long"
        }
    }

    /**
     * Deterministic smart category inference from user description (Bangla & English keywords).
     * Returns null when no strong keyword matches so manual selection stays undisturbed.
     */
    fun inferCategory(description: String, type: String): String? {
        val text = description.trim().lowercase()
        if (text.length < 2) return null
        return if (type == "income") {
            when {
                listOf("salary", "বেতন", "payroll", "bonus", "বোনাস").any { it in text } -> "Salary"
                listOf("parent", "abbu", "ammu", "baba", "ma ", "dad", "mom", "আব্বু", "আম্মু", "বাবা", "মা").any { it in text } -> "Parents"
                listOf("family", "bhai", "apu", "sister", "brother", "পরিবার", "ভাই", "আপু").any { it in text } -> "Family"
                listOf("freelance", "client", "upwork", "fiverr", "project", "প্রজেক্ট").any { it in text } -> "Freelance"
                listOf("tuition", "student", "teach", "টিউশন").any { it in text } -> "Tuition"
                listOf("business", "shop", "sale", "profit", "ব্যবসা").any { it in text } -> "Business"
                listOf("refund", "cashback", "return", "রিফান্ড").any { it in text } -> "Refund"
                listOf("gift", "salami", "eidi", "উপহার", "সালামি").any { it in text } -> "Gift"
                listOf("interest", "dividend", "yield", "dps", "fdr", "সুদ", "মুনাফা").any { it in text } -> "Yield"
                else -> null
            }
        } else {
            when {
                isTransportKeyword(text) || listOf("fuel", "petrol", "octane").any { it in text } -> "Transport"
                listOf("bazar", "bazaar", "grocery", "groceries", "vegetable", "fish", "meat", "rice", "চাল", "বাজার", "সবজি", "মাছ", "মাংস", "shwapno", "chaldal").any { it in text } -> "Bazar"
                listOf("food", "lunch", "dinner", "breakfast", "tea", "cha", "coffee", "biryani", "burger", "pizza", "snack", "খাবার", "নাস্তা", "চা", "কফি", "বিরিয়ানি", "ভাত", "restaurant", "cafe").any { it in text } -> "Food"
                listOf("rent", "house", "flat", "mess", "seat", "বাসা", "মেস").any { it in text } -> "Rent"
                listOf("bill", "wifi", "net", "internet", "electric", "desco", "dpdc", "gas", "water", "wasa", "recharge", "flexiload", "বিল", "কারেন্ট", "গ্যাস", "রিচার্জ").any { it in text } -> "Bills"
                listOf("medicine", "doctor", "pharmacy", "hospital", "clinic", "test", "ওষুধ", "ডাক্তার", "ফার্মেসি").any { it in text } -> "Health"
                listOf("book", "course", "tuition", "exam", "university", "college", "school", "pen", "notebook", "বই", "কোর্স", "ফটোকপি").any { it in text } -> "Education"
                listOf("laptop", "phone", "mobile", "charger", "earphone", "mouse", "keyboard", "ssd", "app", "software", "subscription").any { it in text } -> "Tech"
                listOf("shop", "shirt", "pant", "shoe", "dress", "daraz", "aarong", "cloth", "কাপড়", "জুতা", "শপিং").any { it in text } -> "Shopping"
                listOf("gift", "birthday", "present", "উপহার").any { it in text } -> "Gift"
                listOf("family", "home", "abbu", "ammu", "parents", "পরিবার", "বাড়ি").any { it in text } -> "Family"
                listOf("salon", "haircut", "gym", "laundry", "personal", "চুল", "জিম").any { it in text } -> "Personal"
                else -> null
            }
        }
    }
}

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey val id: String,      // "cash", "bkash", "nagad", "bank", "savings", "others"
    val name: String,                // "Cash", "bKash", "Nagad", "Bank", "Savings", "Others"
    val shortName: String,
    val balance: Double,
    val accentType: String,          // "positive", "negative", "tertiary", "primary", "savings", "others"
    val iconKey: String              // "payments", "smartphone", "wallet", "bank", "savings", "credit_card"
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val walletId: String,
    val walletName: String,
    val toWalletId: String = "",
    val toWalletName: String = "",
    val amount: Double,              // positive for income, negative for expense/transfer out
    val type: String,                // "expense", "income", "transfer"
    val timestampMillis: Long,
    val dateGroupLabel: String,
    val timeLabel: String,
    val dayOfMonth: Int,
    val monthIndex: Int,             // 0..11 (Calendar.MONTH)
    val year: Int = Calendar.getInstance().get(Calendar.YEAR),
    val iconKey: String,
    val tagsCsv: String = "",
    val isAiGenerated: Boolean = false,
    val isVerified: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val note: String = "",
    val fingerprint: String = "",
    val importBatchId: String = ""
) {
    fun displayPrimaryTitle(): String {
        val cleanTitle = title.trim()
        val cleanNote = note.trim()
        val titleIsJustCategory = cleanTitle.isBlank() || cleanTitle.equals(category.trim(), ignoreCase = true)
        return when {
            !titleIsJustCategory -> cleanTitle
            cleanNote.isNotBlank() -> cleanNote
            cleanTitle.isNotBlank() -> cleanTitle
            else -> category.ifBlank { "Transaction" }
        }
    }

    fun displayExtraNote(): String {
        val primary = displayPrimaryTitle()
        val cleanNote = note.trim()
        return if (cleanNote.isNotBlank() && !cleanNote.equals(primary, ignoreCase = true)) {
            cleanNote
        } else ""
    }
}

@Entity(tableName = "people_ledger")
data class PeopleEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val entryType: String,           // "lent" (পাওনা) or "borrowed" (দেনা)
    val principalAmount: Double,
    val originWalletId: String,      // any of the 6 wallets
    val originWalletName: String,
    val adjustOriginWallet: Boolean = true,
    val note: String = "",
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
    val fingerprint: String = "",
    val importBatchId: String = ""
)

@Entity(tableName = "people_repayments")
data class PeopleRepaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val peopleEntryId: Long,
    val amount: Double,
    val walletId: String,
    val walletName: String,
    val note: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "commute_logs")
data class CommuteLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: String,
    val fare: Double,
    val routeNote: String,
    val iconKey: String,
    val walletId: String = "cash",
    val walletName: String = "Cash",
    val dayOfMonth: Int,
    val monthIndex: Int = Calendar.getInstance().get(Calendar.MONTH),
    val year: Int = Calendar.getInstance().get(Calendar.YEAR),
    val timeLabel: String,
    val linkedTransactionId: Long = 0L,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
    val fingerprint: String = "",
    val importBatchId: String = ""
)

@Entity(tableName = "vault_activity")
data class VaultActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subtitle: String,
    val amount: Double,              // positive for deposit into savings, negative for withdrawal from savings
    val walletId: String = "cash",   // counterparty wallet id
    val walletName: String,
    val iconKey: String,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
    val fingerprint: String = "",
    val importBatchId: String = ""
)

@Entity(tableName = "import_batches")
data class ImportBatchEntity(
    @PrimaryKey val batchId: String,
    val fileName: String,
    val format: String,
    val importedAt: Long,
    val insertedCount: Int,
    val skippedDuplicates: Int,
    val transportCount: Int,
    val totalIncomePaisa: Long,
    val totalExpensePaisa: Long,
    val transferCount: Int,
    val peopleCount: Int,
    val isUndone: Boolean = false
)

@Entity(tableName = "ai_chat_messages")
data class AiChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String,                // "user", "assistant", "batch"
    val text: String,
    val isVoice: Boolean = false,
    val payloadJson: String = "",
    val timestampMillis: Long = System.currentTimeMillis()
)

data class PeopleEntryWithHistory(
    val entry: PeopleEntryEntity,
    val repayments: List<PeopleRepaymentEntity>
) {
    val repaidTotal: Double
        get() = repayments.sumOf { it.amount }

    val remainingAmount: Double
        get() = (entry.principalAmount - repaidTotal).coerceAtLeast(0.0)

    val isSettled: Boolean
        get() = remainingAmount <= 0.009

    val isPartial: Boolean
        get() = repaidTotal > 0.009 && !isSettled

    val isLent: Boolean
        get() = entry.entryType == "lent"
}

enum class TrashItemKind(val label: String) {
    TRANSACTION("Transaction"),
    PEOPLE("People Ledger"),
    COMMUTE("Commute"),
    VAULT("Vault")
}

data class UnifiedTrashItem(
    val key: String,
    val kind: TrashItemKind,
    val entityId: Long,
    val title: String,
    val subtitle: String,
    val amount: Double,
    val deletedAt: Long
)
