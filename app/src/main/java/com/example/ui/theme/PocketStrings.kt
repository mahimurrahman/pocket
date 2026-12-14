package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Optimistic, warm bilingual (English + natural Bangladeshi Bangla) UI string pack.
 * Canonical database keys remain English internally so SQLite math & JSON/CSV backups stay 100% consistent.
 */
@Immutable
data class PocketStrings(
    val isBangla: Boolean,
    // Navigation & Header
    val navHome: String,
    val navLedger: String,
    val navAi: String,
    val navVault: String,
    val navTransport: String,
    val navStats: String,
    val subHome: String,
    val subLedger: String,
    val subAi: String,
    val subVault: String,
    val subTransport: String,
    val subStats: String,
    val aiOnBadge: String,
    val localBadge: String,
    val menuSettingsAi: String,
    val menuQuickBackup: String,
    val footerSettings: String,
    val footerBackupReset: String,
    val footerSecurity: String,
    // Dashboard
    val activeLiquidBalance: String,
    val earnedLabel: String,
    val spentLabel: String,
    val netFlowLabel: String,
    val quickExpense: String,
    val quickIncome: String,
    val quickTransfer: String,
    val quickVoiceAi: String,
    val walletsHeading: String,
    val peopleLedgerHeading: String,
    val dailyCalendarHeading: String,
    // Quick Entry
    val quickEntryTitle: String,
    val editEntryTitle: String,
    val quickEntrySubtitle: String,
    val saveToLedger: String,
    val saveToTransport: String,
    val transferNow: String,
    val saveChanges: String,
    val cancel: String,
    val openTransport: String,
    val transportModeTitle: String,
    val transportModeHint: String,
    // Transport Hub
    val transportHubEyebrow: String,
    val monthlyTransportAnalytics: String,
    val transportSpendSuffix: String,
    val oneTapTransportLogger: String,
    val selectVehicleFareWallet: String,
    val voiceLog: String,
    // AI Dashboard & Copilot
    val aiCopilotTitle: String,
    val aiActiveHeroTitle: String,
    val aiLocalHeroTitle: String,
    val aiActiveHeroDesc: String,
    val aiLocalHeroDesc: String,
    val openAiCopilot: String,
    val enableGroqInSettings: String,
    val configure: String,
    val reviewFirstTitle: String,
    val reviewFirstSub: String,
    val reviewFirstBody: String,
    val composerPlaceholder: String,
    val whisperListeningTitle: String,
    val whisperListeningHint: String,
    val transcribeAndParse: String,
    val processingGroq: String,
    val reviewBeforeSaving: String,
    val savedToLedger: String,
    val confirmSaveAll: String,
    val undoSavedBatch: String,
    val editAiDraftTitle: String,
    val updateDraftBtn: String,
    // Settings
    val settingsTitle: String,
    val settingsSubtitle: String,
    val languageSectionLabel: String,
    val languageSectionTitle: String,
    val languageSectionDesc: String,
    val whisperSectionLabel: String,
    val whisperBilingualHint: String
) {
    fun displayPeriod(period: String): String = if (!isBangla) period else when (period) {
        "Day" -> "দিন"
        "Week" -> "সপ্তাহ"
        "Month" -> "মাস"
        "Year" -> "বছর"
        "All" -> "সব"
        else -> period
    }

    fun displayWallet(walletNameOrId: String): String = if (!isBangla) walletNameOrId else when (walletNameOrId.lowercase()) {
        "cash" -> "ক্যাশ"
        "bkash" -> "বিকাশ"
        "nagad" -> "নগদ"
        "bank" -> "ব্যাংক"
        "savings" -> "সেভিংস"
        "others" -> "অন্যান্য"
        else -> walletNameOrId
    }

    fun displayCategory(category: String): String = if (!isBangla) category else when (category.lowercase()) {
        "food" -> "খাবার"
        "bazar" -> "বাজার"
        "transport" -> "ট্রান্সপোর্ট"
        "shopping" -> "শপিং"
        "bills" -> "বিল"
        "rent" -> "বাসা ভাড়া"
        "health" -> "স্বাস্থ্য"
        "education" -> "শিক্ষা"
        "tech" -> "টেক"
        "gift" -> "উপহার"
        "family" -> "পরিবার"
        "parents" -> "বাবা-মা"
        "personal" -> "ব্যক্তিগত"
        "salary" -> "বেতন"
        "freelance" -> "ফ্রিল্যান্স"
        "business" -> "ব্যবসা"
        "refund" -> "রিফান্ড"
        "yield" -> "মুনাফা"
        "tuition" -> "টিউশনি"
        "transfer" -> "ট্রান্সফার"
        "others" -> "অন্যান্য"
        else -> category
    }

    fun displayTransportMode(mode: String): String = if (!isBangla) mode else when (mode.lowercase()) {
        "rickshaw" -> "রিকশা"
        "bus" -> "বাস"
        "metro" -> "মেট্রো"
        "cng / auto" -> "সিএনজি / অটো"
        "leguna" -> "লেগুনা"
        "ride / bike" -> "বাইক / রাইড"
        "on foot" -> "হেঁটে"
        else -> mode
    }

    fun displayQuickEntryMode(name: String): String = if (!isBangla) {
        when (name) {
            "EXPENSE" -> "Expense"
            "INCOME" -> "Income"
            "TRANSFER" -> "Transfer"
            "LENT" -> "Lent (পাওনা)"
            "BORROWED" -> "Borrowed (দেনা)"
            else -> name
        }
    } else {
        when (name) {
            "EXPENSE" -> "ব্যয়"
            "INCOME" -> "আয়"
            "TRANSFER" -> "ট্রান্সফার"
            "LENT" -> "পাওনা (Lent)"
            "BORROWED" -> "দেনা (Borrowed)"
            else -> name
        }
    }
}

val EnglishPocketStrings = PocketStrings(
    isBangla = false,
    navHome = "HOME",
    navLedger = "LEDGER",
    navAi = "AI",
    navVault = "VAULT",
    navTransport = "TRANSPORT",
    navStats = "STATS",
    subHome = "Personal Ledger",
    subLedger = "Transaction Ledger",
    subAi = "AI Insights",
    subVault = "Savings Vault",
    subTransport = "Transport Hub",
    subStats = "Visual Analytics",
    aiOnBadge = "AI ON",
    localBadge = "Local",
    menuSettingsAi = "Settings & Groq AI",
    menuQuickBackup = "Quick Backup & Reset",
    footerSettings = "Settings",
    footerBackupReset = "Backup & Reset",
    footerSecurity = "100% Local SQLite • Android Keystore AES-256",
    activeLiquidBalance = "ACTIVE LIQUID BALANCE",
    earnedLabel = "Earned",
    spentLabel = "Spent",
    netFlowLabel = "Net Flow",
    quickExpense = "Expense",
    quickIncome = "Income",
    quickTransfer = "Transfer",
    quickVoiceAi = "Voice AI",
    walletsHeading = "Active Wallets",
    peopleLedgerHeading = "People Ledger (পাওনা / দেনা)",
    dailyCalendarHeading = "Daily Financial Calendar",
    quickEntryTitle = "Quick Ledger Entry",
    editEntryTitle = "Edit Entry",
    quickEntrySubtitle = "6 Wallets • Instant Local SQLite Sync",
    saveToLedger = "Save to Ledger",
    saveToTransport = "Save to Transport",
    transferNow = "Transfer Now",
    saveChanges = "Save Changes",
    cancel = "Cancel",
    openTransport = "Open Transport",
    transportModeTitle = "TRANSPORT MODE",
    transportModeHint = "Saves directly into your Monthly Transport Analytics & Trip Log",
    transportHubEyebrow = "TRANSPORT HUB",
    monthlyTransportAnalytics = "Monthly Transport Analytics",
    transportSpendSuffix = "TRANSPORT SPEND",
    oneTapTransportLogger = "1-TAP TRANSPORT LOGGER",
    selectVehicleFareWallet = "Select vehicle, fare & wallet",
    voiceLog = "Voice Log",
    aiCopilotTitle = "POCKET AI Copilot",
    aiActiveHeroTitle = "POCKET AI Insights & Copilot",
    aiLocalHeroTitle = "Local Ledger Intelligence",
    aiActiveHeroDesc = "Groq LLM & Whisper v3 ready for English voice logging, ledger editing, and verified local SQLite math.",
    aiLocalHeroDesc = "AI Access is OFF. Every insight below runs 100% offline from your device SQLite database. Enable Groq AI in Settings anytime.",
    openAiCopilot = "Open AI Copilot",
    enableGroqInSettings = "Enable Groq AI in Settings",
    configure = "Configure",
    reviewFirstTitle = "Review-First Groq AI (English)",
    reviewFirstSub = "Nothing auto-saves — review entries, edits & tap Confirm",
    reviewFirstBody = "Speak or type in English via Groq AI & Whisper v3. Add expenses, income, Transport rides, past dates, edit or delete entries, move Savings Vault funds, or update profile settings.",
    composerPlaceholder = "Speak or type in English (add, edit, ask)...",
    whisperListeningTitle = "Listening in English...",
    whisperListeningHint = "Try: \"Rickshaw 80 cash, metro 60 cash\" or \"Edit last lunch to 320 taka from bKash\"",
    transcribeAndParse = "Transcribe & Send",
    processingGroq = "Processing with Groq AI...",
    reviewBeforeSaving = "REVIEW BEFORE SAVING",
    savedToLedger = "SAVED TO LOCAL LEDGER",
    confirmSaveAll = "Confirm & Save All to Ledger",
    undoSavedBatch = "Undo Saved Batch",
    editAiDraftTitle = "Edit AI Draft Entry",
    updateDraftBtn = "Update Draft",
    settingsTitle = "Settings",
    settingsSubtitle = "Local Security • Groq AI • Backups",
    languageSectionLabel = "APP INTERFACE LANGUAGE",
    languageSectionTitle = "English & বাংলা Experience",
    languageSectionDesc = "Switch the app interface between English and Bangla. Groq AI Chat operates strictly in English for highest accuracy.",
    whisperSectionLabel = "VOICE SPEECH-TO-TEXT (GROQ WHISPER • ENGLISH)",
    whisperBilingualHint = "Optimized for English voice recognition across AI Chat commands, ledger edits & amounts"
)

val BanglaPocketStrings = PocketStrings(
    isBangla = true,
    navHome = "হোম",
    navLedger = "লেজার",
    navAi = "এআই",
    navVault = "ভল্ট",
    navTransport = "ট্রান্সপোর্ট",
    navStats = "হিসাব",
    subHome = "ব্যক্তিগত হিসাব",
    subLedger = "লেনদেন তালিকা",
    subAi = "এআই বিশ্লেষণ",
    subVault = "সেভিংস ভল্ট",
    subTransport = "ট্রান্সপোর্ট হাব",
    subStats = "ভিজ্যুয়াল হিসাব",
    aiOnBadge = "এআই চালু",
    localBadge = "লোকাল",
    menuSettingsAi = "সেটিংস ও গ্রক এআই",
    menuQuickBackup = "দ্রুত ব্যাকআপ ও রিসেট",
    footerSettings = "সেটিংস",
    footerBackupReset = "ব্যাকআপ ও রিসেট",
    footerSecurity = "১০০% লোকাল SQLite • Android Keystore AES-256",
    activeLiquidBalance = "মোট সক্রিয় ব্যালেন্স",
    earnedLabel = "আয়",
    spentLabel = "ব্যয়",
    netFlowLabel = "নিট প্রবাহ",
    quickExpense = "ব্যয়",
    quickIncome = "আয়",
    quickTransfer = "ট্রান্সফার",
    quickVoiceAi = "ভয়েস এআই",
    walletsHeading = "সক্রিয় ওয়ালেটসমূহ",
    peopleLedgerHeading = "পাওনা ও দেনার হিসাব",
    dailyCalendarHeading = "দৈনিক আর্থিক ক্যালেন্ডার",
    quickEntryTitle = "দ্রুত হিসাব যোগ করুন",
    editEntryTitle = "হিসাব সম্পাদনা",
    quickEntrySubtitle = "৬টি ওয়ালেট • তাৎক্ষণিক লোকাল সিঙ্ক",
    saveToLedger = "হিসাবে সংরক্ষণ করুন",
    saveToTransport = "ট্রান্সপোর্টে সংরক্ষণ করুন",
    transferNow = "ট্রান্সফার করুন",
    saveChanges = "পরিবর্তন সংরক্ষণ",
    cancel = "বাতিল",
    openTransport = "ট্রান্সপোর্ট খুলুন",
    transportModeTitle = "যাতায়াতের মাধ্যম",
    transportModeHint = "সরাসরি আপনার মাসিক ট্রান্সপোর্ট বিশ্লেষণ ও ট্রিপ লগে যুক্ত হবে",
    transportHubEyebrow = "ট্রান্সপোর্ট হাব",
    monthlyTransportAnalytics = "মাসিক ট্রান্সপোর্ট বিশ্লেষণ",
    transportSpendSuffix = "ট্রান্সপোর্ট ব্যয়",
    oneTapTransportLogger = "১-ট্যাপ ট্রান্সপোর্ট লগার",
    selectVehicleFareWallet = "যানবাহন, ভাড়া ও ওয়ালেট নির্বাচন করুন",
    voiceLog = "ভয়েস লগ",
    aiCopilotTitle = "POCKET এআই কোপাইলট",
    aiActiveHeroTitle = "POCKET এআই বিশ্লেষণ ও কোপাইলট",
    aiLocalHeroTitle = "লোকাল আর্থিক বিশ্লেষণ",
    aiActiveHeroDesc = "ইংরেজি ভয়েস লগিং, হিসাব সম্পাদনা এবং নির্ভুল লোকাল SQLite হিসাবের জন্য গ্রক এআই ও হুইস্পার প্রস্তুত।",
    aiLocalHeroDesc = "এআই বন্ধ আছে। নিচের সব বিশ্লেষণ আপনার ফোনের SQLite থেকে ১০০% অফলাইনে চলছে। যেকোনো সময় সেটিংস থেকে চালু করুন।",
    openAiCopilot = "এআই কোপাইলট খুলুন",
    enableGroqInSettings = "সেটিংসে গ্রক এআই চালু করুন",
    configure = "সেটিংস",
    reviewFirstTitle = "Review-First Groq AI (English)",
    reviewFirstSub = "Nothing auto-saves — review entries, edits & tap Confirm",
    reviewFirstBody = "Speak or type in English via Groq AI & Whisper v3. Add expenses, income, Transport rides, past dates, edit or delete entries, move Savings Vault funds, or update profile settings.",
    composerPlaceholder = "Speak or type in English (add, edit, ask)...",
    whisperListeningTitle = "Listening in English...",
    whisperListeningHint = "Try: \"Rickshaw 80 cash, metro 60 cash\" or \"Edit last lunch to 320 taka from bKash\"",
    transcribeAndParse = "Transcribe & Send",
    processingGroq = "Processing with Groq AI...",
    reviewBeforeSaving = "REVIEW BEFORE SAVING",
    savedToLedger = "SAVED TO LOCAL LEDGER",
    confirmSaveAll = "Confirm & Save All to Ledger",
    undoSavedBatch = "Undo Saved Batch",
    editAiDraftTitle = "Edit AI Draft Entry",
    updateDraftBtn = "Update Draft",
    settingsTitle = "Settings",
    settingsSubtitle = "লোকাল নিরাপত্তা • গ্রক এআই • ব্যাকআপ",
    languageSectionLabel = "অ্যাপ ইন্টারফেসের ভাষা",
    languageSectionTitle = "English এবং বাংলা অভিজ্ঞতা",
    languageSectionDesc = "অ্যাপের মেনু ও স্ক্রিন ইংরেজি বা বাংলায় দেখুন। এআই চ্যাট নির্ভুল কাজের জন্য সম্পূর্ণ ইংরেজিতে পরিচালিত হয়।",
    whisperSectionLabel = "ভয়েস স্পিচ-টু-টেক্সট (GROQ WHISPER • ENGLISH)",
    whisperBilingualHint = "AI Chat কমান্ড, হিসাব সম্পাদনা ও পরিমাণের জন্য ইংরেজি ভয়েস রিকগনিশনে অপ্টিমাইজড"
)

val LocalPocketStrings = staticCompositionLocalOf { EnglishPocketStrings }
