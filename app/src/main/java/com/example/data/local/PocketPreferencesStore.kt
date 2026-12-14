package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

enum class ApiHealthStatus {
    VERIFIED,
    UNCONFIGURED,
    FAILED
}

data class PocketPreferences(
    val isDarkTheme: Boolean = false,
    val isPrivacyMasked: Boolean = false,
    val displayName: String = "",
    val monthlyEarningTarget: Double = 0.0, // Confirmed: Earning Target ONLY (no spend budget)
    val vaultGoal: Double = 500_000.0,
    val isDemoMode: Boolean = false,        // Strictly BuildConfig.DEBUG only
    // ─── Groq API Configuration ─────────────────────────────────────────────
    val groqApiKey: String = "",
    val aiEnabled: Boolean = false,
    val apiHealthStatus: ApiHealthStatus = ApiHealthStatus.UNCONFIGURED,
    val apiHealthDetail: String = "API Not Configured",
    val selectedLlmModel: String = MODEL_GPT_OSS_120B,
    val qwenModelSlug: String = MODEL_QWEN_38_27B_DEFAULT,
    val selectedWhisperModel: String = WHISPER_LARGE_V3,
    val selectedOrpheusVoice: String = ORPHEUS_VOICE_DEFAULT,
    // ─── App Language & Transport Memory ─────────────────────────────────────
    val appLanguage: String = LANG_EN,
    val lastTransportWalletId: String = "cash",
    val lastTransportFares: Map<String, Double> = emptyMap(),
    val initialized: Boolean = false
) {
    val isBangla: Boolean
        get() = appLanguage == LANG_BN

    val isAiActiveAndReady: Boolean
        get() = aiEnabled && groqApiKey.isNotBlank()

    val isDemoModeEffective: Boolean
        get() = BuildConfig.DEBUG && isDemoMode

    val effectiveLlmSlug: String
        get() = if (selectedLlmModel == MODEL_GPT_OSS_120B) MODEL_GPT_OSS_120B
        else qwenModelSlug.ifBlank { MODEL_QWEN_38_27B_DEFAULT }

    companion object {
        const val LANG_EN = "en"
        const val LANG_BN = "bn"

        // Groq constants
        const val MODEL_GPT_OSS_120B = "openai/gpt-oss-120b"
        const val MODEL_QWEN_38_27B_DEFAULT = "qwen/qwen3.8-27b"
        const val WHISPER_LARGE_V3 = "whisper-large-v3"
        const val WHISPER_LARGE_V3_TURBO = "whisper-large-v3-turbo"
        const val ORPHEUS_MODEL_ENGLISH = "canopylabs/orpheus-v1-english"
        const val ORPHEUS_VOICE_DEFAULT = "troy"
        val ORPHEUS_VOICES = listOf("troy", "daniel", "austin", "diana", "hannah", "autumn")
    }
}

/**
 * Local encrypted preferences backed by Android Keystore AES-256 via EncryptedSharedPreferences.
 */
class PocketPreferencesStore(context: Context) {

    private val prefs: SharedPreferences = createSecurePrefs(context.applicationContext)

    private val _preferencesFlow = MutableStateFlow(readAll())
    val preferencesFlow: StateFlow<PocketPreferences> = _preferencesFlow.asStateFlow()

    private fun createSecurePrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "pocket_secure_prefs_v2",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            context.getSharedPreferences("pocket_secure_prefs_fallback", Context.MODE_PRIVATE)
        }
    }

    private object Keys {
        const val DARK_THEME = "dark_theme"
        const val PRIVACY_MASKED = "privacy_masked"
        const val DISPLAY_NAME = "display_name"
        const val MONTHLY_EARNING_TARGET = "monthly_earning_target"
        const val VAULT_GOAL = "vault_goal"
        const val DEMO_MODE = "demo_mode_debug_only"
        // Groq
        const val GROQ_API_KEY = "groq_api_key"
        const val AI_ENABLED = "ai_enabled"
        const val API_HEALTH_STATUS = "api_health_status"
        const val API_HEALTH_DETAIL = "api_health_detail"
        const val SELECTED_LLM = "selected_llm_model"
        const val QWEN_SLUG = "qwen_model_slug"
        const val SELECTED_WHISPER = "selected_whisper_model"
        const val SELECTED_ORPHEUS_VOICE = "selected_orpheus_voice"
        // Language, Transport Memory & Init
        const val APP_LANGUAGE = "app_language"
        const val LAST_TRANSPORT_WALLET = "last_transport_wallet"
        const val LAST_TRANSPORT_FARES = "last_transport_fares_json"
        const val INITIALIZED = "initialized_empty_v3"
    }

    private fun readAll(): PocketPreferences {
        val statusName = prefs.getString(Keys.API_HEALTH_STATUS, ApiHealthStatus.UNCONFIGURED.name)
        val status = runCatching { ApiHealthStatus.valueOf(statusName ?: "") }
            .getOrDefault(ApiHealthStatus.UNCONFIGURED)
        val key = prefs.getString(Keys.GROQ_API_KEY, "") ?: ""
        val effectiveStatus = if (key.isBlank()) ApiHealthStatus.UNCONFIGURED else status
        val detail = if (key.isBlank()) "API Not Configured"
        else prefs.getString(Keys.API_HEALTH_DETAIL, "Key Saved — Tap Verify") ?: "Key Saved — Tap Verify"

        val savedVoice = (prefs.getString(Keys.SELECTED_ORPHEUS_VOICE, PocketPreferences.ORPHEUS_VOICE_DEFAULT)
            ?: PocketPreferences.ORPHEUS_VOICE_DEFAULT).lowercase()
        val safeVoice = if (savedVoice in PocketPreferences.ORPHEUS_VOICES) savedVoice else PocketPreferences.ORPHEUS_VOICE_DEFAULT

        return PocketPreferences(
            isDarkTheme = prefs.getBoolean(Keys.DARK_THEME, false),
            isPrivacyMasked = prefs.getBoolean(Keys.PRIVACY_MASKED, false),
            displayName = prefs.getString(Keys.DISPLAY_NAME, "") ?: "",
            monthlyEarningTarget = java.lang.Double.longBitsToDouble(
                prefs.getLong(Keys.MONTHLY_EARNING_TARGET, java.lang.Double.doubleToRawLongBits(0.0))
            ).coerceAtLeast(0.0),
            vaultGoal = java.lang.Double.longBitsToDouble(
                prefs.getLong(Keys.VAULT_GOAL, java.lang.Double.doubleToRawLongBits(500_000.0))
            ).coerceAtLeast(1000.0),
            isDemoMode = BuildConfig.DEBUG && prefs.getBoolean(Keys.DEMO_MODE, false),
            groqApiKey = key,
            aiEnabled = prefs.getBoolean(Keys.AI_ENABLED, false),
            apiHealthStatus = effectiveStatus,
            apiHealthDetail = detail,
            selectedLlmModel = prefs.getString(Keys.SELECTED_LLM, PocketPreferences.MODEL_GPT_OSS_120B)
                ?: PocketPreferences.MODEL_GPT_OSS_120B,
            qwenModelSlug = prefs.getString(Keys.QWEN_SLUG, PocketPreferences.MODEL_QWEN_38_27B_DEFAULT)
                ?: PocketPreferences.MODEL_QWEN_38_27B_DEFAULT,
            selectedWhisperModel = prefs.getString(Keys.SELECTED_WHISPER, PocketPreferences.WHISPER_LARGE_V3)
                ?: PocketPreferences.WHISPER_LARGE_V3,
            selectedOrpheusVoice = safeVoice,
            appLanguage = prefs.getString(Keys.APP_LANGUAGE, PocketPreferences.LANG_EN)
                ?.takeIf { it == PocketPreferences.LANG_BN || it == PocketPreferences.LANG_EN }
                ?: PocketPreferences.LANG_EN,
            lastTransportWalletId = PocketTaxonomy.resolveWalletId(
                prefs.getString(Keys.LAST_TRANSPORT_WALLET, "cash") ?: "cash"
            ),
            lastTransportFares = parseFareMap(prefs.getString(Keys.LAST_TRANSPORT_FARES, "{}")),
            initialized = prefs.getBoolean(Keys.INITIALIZED, false)
        )
    }

    private fun parseFareMap(rawJson: String?): Map<String, Double> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(rawJson)
            val result = mutableMapOf<String, Double>()
            obj.keys().forEach { key ->
                val v = obj.optDouble(key, -1.0)
                if (v >= 0.0 && !v.isNaN()) result[key] = v
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun updatePrefs(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
        _preferencesFlow.value = readAll()
    }

    fun setDarkTheme(dark: Boolean) = updatePrefs { putBoolean(Keys.DARK_THEME, dark) }

    fun setPrivacyMasked(masked: Boolean) = updatePrefs { putBoolean(Keys.PRIVACY_MASKED, masked) }

    fun setDisplayName(name: String) = updatePrefs { putString(Keys.DISPLAY_NAME, name.trim()) }

    fun setMonthlyEarningTarget(target: Double) = updatePrefs {
        putLong(Keys.MONTHLY_EARNING_TARGET, java.lang.Double.doubleToRawLongBits(target.coerceAtLeast(0.0)))
    }

    fun setDemoMode(enabled: Boolean) = updatePrefs {
        putBoolean(Keys.DEMO_MODE, BuildConfig.DEBUG && enabled)
    }

    // ─── Groq Setters ───────────────────────────────────────────────────────
    fun setAiEnabled(enabled: Boolean) = updatePrefs { putBoolean(Keys.AI_ENABLED, enabled) }

    fun saveGroqApiKey(apiKey: String) = updatePrefs {
        val clean = apiKey.trim()
        putString(Keys.GROQ_API_KEY, clean)
        if (clean.isBlank()) {
            putString(Keys.API_HEALTH_STATUS, ApiHealthStatus.UNCONFIGURED.name)
            putString(Keys.API_HEALTH_DETAIL, "API Not Configured")
            putBoolean(Keys.AI_ENABLED, false)
        } else {
            putString(Keys.API_HEALTH_STATUS, ApiHealthStatus.FAILED.name)
            putString(Keys.API_HEALTH_DETAIL, "Not Verified — Tap Verify API")
        }
    }

    fun updateApiHealth(status: ApiHealthStatus, detail: String, discoveredQwenSlug: String? = null) = updatePrefs {
        putString(Keys.API_HEALTH_STATUS, status.name)
        putString(Keys.API_HEALTH_DETAIL, detail)
        if (!discoveredQwenSlug.isNullOrBlank()) {
            putString(Keys.QWEN_SLUG, discoveredQwenSlug)
        }
    }

    fun setSelectedLlmModel(modelId: String) = updatePrefs {
        putString(Keys.SELECTED_LLM, modelId)
    }

    fun setQwenModelSlug(slug: String) = updatePrefs {
        putString(Keys.QWEN_SLUG, slug.trim().ifBlank { PocketPreferences.MODEL_QWEN_38_27B_DEFAULT })
    }

    fun setSelectedWhisperModel(modelId: String) = updatePrefs {
        putString(Keys.SELECTED_WHISPER, modelId)
    }

    fun setSelectedOrpheusVoice(voice: String) = updatePrefs {
        val clean = voice.trim().lowercase()
        val valid = if (clean in PocketPreferences.ORPHEUS_VOICES) clean else PocketPreferences.ORPHEUS_VOICE_DEFAULT
        putString(Keys.SELECTED_ORPHEUS_VOICE, valid)
    }

    fun setAppLanguage(langCode: String) = updatePrefs {
        val clean = if (langCode.equals(PocketPreferences.LANG_BN, ignoreCase = true) || langCode == "বাংলা") {
            PocketPreferences.LANG_BN
        } else {
            PocketPreferences.LANG_EN
        }
        putString(Keys.APP_LANGUAGE, clean)
    }

    fun setVaultGoal(goal: Double) = updatePrefs {
        putLong(Keys.VAULT_GOAL, java.lang.Double.doubleToRawLongBits(goal.coerceAtLeast(1000.0)))
    }

    fun setTransportPreference(mode: String, fare: Double, walletId: String) = updatePrefs {
        val cleanWallet = PocketTaxonomy.resolveWalletId(walletId)
        putString(Keys.LAST_TRANSPORT_WALLET, cleanWallet)
        val existing = parseFareMap(prefs.getString(Keys.LAST_TRANSPORT_FARES, "{}")).toMutableMap()
        if (fare > 0.0 || mode == "On Foot") {
            existing[mode] = fare.coerceAtLeast(0.0)
        }
        val json = JSONObject()
        existing.forEach { (k, v) -> json.put(k, v) }
        putString(Keys.LAST_TRANSPORT_FARES, json.toString())
    }

    fun markInitialized() = updatePrefs { putBoolean(Keys.INITIALIZED, true) }
}
