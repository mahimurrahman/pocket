package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.BackupScope
import com.example.data.BdtFormatter
import com.example.data.local.ApiHealthStatus
import com.example.data.local.PocketPreferences
import com.example.data.local.UnifiedTrashItem
import com.example.ui.PocketUiState
import com.example.ui.components.HighSecurityThreeStepModal
import com.example.ui.components.PocketBrandLogo
import com.example.ui.components.PocketCard
import com.example.ui.components.PocketIconWell
import com.example.ui.components.PocketSegmentedControl
import com.example.ui.components.PocketSelectChip
import com.example.ui.theme.PocketMotionTokens
import com.example.ui.theme.PocketThemeTokens
import com.example.ui.theme.formatTakaAnnotated
import java.util.Locale
import kotlin.math.abs

private sealed interface SecurityConfirmTarget {
    data class DeleteTrashItem(val item: UnifiedTrashItem) : SecurityConfirmTarget
    data object EmptyAllTrash : SecurityConfirmTarget
    data object FullLocalReset : SecurityConfirmTarget
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: PocketUiState,
    onBack: () -> Unit,
    onSetAppLanguage: (String) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetPrivacyMask: (Boolean) -> Unit,
    onSaveDisplayName: (String) -> Unit,
    onOpenEarningTarget: () -> Unit,
    onSetDemoMode: (Boolean) -> Unit,
    onSetAiEnabled: (Boolean) -> Unit,
    onSaveAndVerifyGroqKey: (String) -> Unit,
    onSelectLlmModel: (String) -> Unit,
    onSaveQwenSlug: (String) -> Unit,
    onSelectWhisperModel: (String) -> Unit,
    onSelectOrpheusVoice: (String) -> Unit,
    onExportScoped: (BackupScope, Boolean) -> Unit,
    onShareScoped: (BackupScope, Boolean) -> Unit,
    onImportBackup: (Boolean) -> Unit,
    onRecoverTrashItem: (UnifiedTrashItem) -> Unit,
    onPermanentlyDeleteTrashItem: (UnifiedTrashItem) -> Unit,
    onEmptyAllTrash: () -> Unit,
    onResetAllData: () -> Unit,
    onUndoImportBatch: (String) -> Unit = {},
    onRunDebugReconcile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings
    val prefs = state.preferences

    var displayNameDraft by remember(prefs.displayName) { mutableStateOf(prefs.displayName) }
    var groqKeyDraft by remember(prefs.groqApiKey) { mutableStateOf(prefs.groqApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var qwenSlugDraft by remember(prefs.qwenModelSlug) { mutableStateOf(prefs.qwenModelSlug) }
    var selectedBackupScope by remember { mutableStateOf(BackupScope.ALL_SEPARATED_ZIP) }
    var securityTarget by remember { mutableStateOf<SecurityConfirmTarget?>(null) }

    when (val target = securityTarget) {
        is SecurityConfirmTarget.DeleteTrashItem -> {
            HighSecurityThreeStepModal(
                title = "Delete Forever?",
                warningSummary = "Permanently delete \"${target.item.title}\" (${target.item.kind.label}) from your device SQLite database? It cannot be recovered.",
                finalButtonLabel = "Delete Forever",
                onDismiss = { securityTarget = null },
                onConfirmed = {
                    securityTarget = null
                    onPermanentlyDeleteTrashItem(target.item)
                }
            )
        }
        SecurityConfirmTarget.EmptyAllTrash -> {
            HighSecurityThreeStepModal(
                title = "Empty Trash Bin?",
                warningSummary = "Permanently erase all ${state.trashItems.size} items currently in the Trash Bin? This cannot be undone.",
                finalButtonLabel = "Empty Trash Forever",
                onDismiss = { securityTarget = null },
                onConfirmed = {
                    securityTarget = null
                    onEmptyAllTrash()
                }
            )
        }
        SecurityConfirmTarget.FullLocalReset -> {
            HighSecurityThreeStepModal(
                title = "Full Local Data Reset",
                warningSummary = "Erase all 6 wallets, transactions, People Ledger records, commute logs, Savings Vault balances, and Trash Bin? Your ledger will reset to ৳0.00.",
                finalButtonLabel = "Wipe Everything",
                onDismiss = { securityTarget = null },
                onConfirmed = {
                    securityTarget = null
                    onResetAllData()
                }
            )
        }
        null -> Unit
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ext.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Sticky Settings Top Bar (§6.1)
        Surface(
            color = ext.bg,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = 56.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("settings_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ext.text)
                    }
                    PocketBrandLogo(size = 36.dp, cornerRadius = layout.rMd)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(str.settingsTitle, style = type.titleLg, color = ext.text)
                        Text(
                            text = str.settingsSubtitle,
                            style = type.caption,
                            color = ext.text3
                        )
                    }
                }
                HorizontalDivider(color = ext.outline)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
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
                    bottom = layout.sp24
                ),
                verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing)
            ) {
                // 0. DEBUG/PREVIEW-ONLY DEMO MODE CARD
                if (BuildConfig.DEBUG) {
                    item {
                        PocketCard(
                            cornerRadius = layout.rLg,
                            borderColor = if (prefs.isDemoModeEffective) ext.warningBorder else ext.outline,
                            modifier = Modifier.testTag("settings_demo_mode_card")
                        ) {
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
                                        icon = Icons.Rounded.Science,
                                        contentDescription = null,
                                        tint = ext.onWarning,
                                        containerColor = ext.warningContainer
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("PREVIEW SANDBOX • DEBUG ONLY", style = type.eyebrow, color = ext.onWarning)
                                        Text("Demo Mode", style = type.titleLg, color = ext.text)
                                    }
                                }
                                Switch(
                                    checked = prefs.isDemoModeEffective,
                                    onCheckedChange = onSetDemoMode,
                                    modifier = Modifier.testTag("settings_demo_mode_switch")
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (prefs.isDemoModeEffective) {
                                    "ON — Viewing isolated sample data across all 6 wallets, Dhaka commutes, Vault transfers, and People Ledger. Turn OFF to clear the sandbox and return to your untouched local ledger."
                                } else {
                                    "OFF — Toggle ON to inspect every chart, calendar, and wallet with realistic sample data in an isolated preview database. Excluded from release mobile installs."
                                },
                                style = type.bodySm,
                                color = ext.text2
                            )
                        }
                    }
                }

                // 1. Public Profile, Appearance & Monthly Earning Target
                item {
                    PocketCard(cornerRadius = layout.rLg) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PocketIconWell(
                                icon = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = ext.primary,
                                containerColor = ext.primaryContainer
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("PROFILE & APPEARANCE", style = type.eyebrow, color = ext.text3)
                                Text("Personalize POCKET", style = type.titleLg, color = ext.text)
                            }
                        }

                        Spacer(Modifier.height(layout.sp16))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = displayNameDraft,
                                onValueChange = { displayNameDraft = it },
                                label = { Text("Display Name (Optional)", style = type.caption) },
                                placeholder = { Text("Personal Ledger", style = type.bodySm, color = ext.text3) },
                                shape = RoundedCornerShape(layout.rMd),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = ext.outlineStrong,
                                    focusedBorderColor = ext.focusRing,
                                    unfocusedContainerColor = ext.surface2,
                                    focusedContainerColor = ext.surface
                                ),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_display_name_input")
                            )
                            Button(
                                onClick = { onSaveDisplayName(displayNameDraft) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ext.primary,
                                    contentColor = ext.onPrimary
                                ),
                                shape = RoundedCornerShape(layout.rMd),
                                modifier = Modifier
                                    .sizeIn(minHeight = 52.dp)
                                    .testTag("settings_display_name_save_btn")
                            ) {
                                Text("Save", style = type.label.copy(fontWeight = FontWeight.Bold), color = ext.onPrimary)
                            }
                        }

                        Spacer(Modifier.height(layout.sp16))
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 64.dp)
                                .clip(RoundedCornerShape(layout.rMd))
                                .clickable(onClick = onOpenEarningTarget)
                                .testTag("settings_earning_target_row")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    PocketIconWell(
                                        icon = Icons.Rounded.Flag,
                                        contentDescription = null,
                                        tint = ext.income,
                                        containerColor = ext.incomeContainer,
                                        size = 38.dp,
                                        iconSize = 18.dp,
                                        cornerRadius = layout.rSm
                                    )
                                    Column {
                                        Text("Monthly Earning Target", style = type.title.copy(fontWeight = FontWeight.SemiBold), color = ext.text)
                                        Text(
                                            text = formatTakaAnnotated(
                                                if (prefs.monthlyEarningTarget > 0.0) {
                                                    BdtFormatter.formatWhole(prefs.monthlyEarningTarget, prefs.isPrivacyMasked) + " / month"
                                                } else {
                                                    "Not set — tap to configure"
                                                },
                                                FontWeight.SemiBold
                                            ),
                                            style = type.caption,
                                            color = if (prefs.monthlyEarningTarget > 0.0) ext.income else ext.text3
                                        )
                                    }
                                }
                                Text(
                                    text = "Edit",
                                    style = type.label.copy(fontWeight = FontWeight.Bold),
                                    color = ext.primary
                                )
                            }
                        }

                        Spacer(Modifier.height(layout.sp16))
                        Text(str.languageSectionLabel, style = type.eyebrow, color = ext.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = str.languageSectionDesc,
                            style = type.caption,
                            color = ext.text3
                        )
                        Spacer(Modifier.height(8.dp))
                        PocketSegmentedControl(
                            options = listOf("English", "বাংলা (Bangla)"),
                            selected = if (prefs.isBangla) "বাংলা (Bangla)" else "English",
                            onSelect = { picked ->
                                onSetAppLanguage(if (picked.startsWith("বাংলা")) PocketPreferences.LANG_BN else PocketPreferences.LANG_EN)
                            },
                            testTagPrefix = "settings_language"
                        )

                        Spacer(Modifier.height(layout.sp16))
                        Text(
                            text = if (str.isBangla) "থিম" else "THEME",
                            style = type.eyebrow,
                            color = ext.text3
                        )
                        Spacer(Modifier.height(8.dp))
                        PocketSegmentedControl(
                            options = if (str.isBangla) listOf("লাইট মোড", "ডার্ক মোড") else listOf("Light Mode", "Dark Mode"),
                            selected = if (str.isBangla) {
                                if (prefs.isDarkTheme) "ডার্ক মোড" else "লাইট মোড"
                            } else {
                                if (prefs.isDarkTheme) "Dark Mode" else "Light Mode"
                            },
                            onSelect = { onSetDarkTheme(it == "Dark Mode" || it == "ডার্ক মোড") },
                            testTagPrefix = "settings_theme"
                        )

                        Spacer(Modifier.height(layout.sp16))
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Hide Balances (Privacy Mode)", style = type.title.copy(fontWeight = FontWeight.SemiBold), color = ext.text)
                                    Text(
                                        text = formatTakaAnnotated("Preview: ${BdtFormatter.formatExact(state.totalActiveBalance, prefs.isPrivacyMasked)}", FontWeight.Medium),
                                        style = type.caption,
                                        color = ext.text3
                                    )
                                }
                                Switch(
                                    checked = prefs.isPrivacyMasked,
                                    onCheckedChange = onSetPrivacyMask,
                                    modifier = Modifier.testTag("settings_privacy_switch")
                                )
                            }
                        }
                    }
                }

                // 2. Groq API Configuration Card
                item {
                    val isVerified = prefs.apiHealthStatus == ApiHealthStatus.VERIFIED && prefs.groqApiKey.isNotBlank()
                    val statusLabel = when {
                        isVerified -> "API Working"
                        prefs.groqApiKey.isBlank() -> "API Not Configured"
                        else -> "Connection Failed"
                    }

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
                                    icon = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = ext.onPrimaryContainer,
                                    containerColor = ext.primaryContainer
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("GROQ API • ENCRYPTED AES-256", style = type.eyebrow, color = ext.primary)
                                    Text("Groq API Configuration", style = type.titleLg, color = ext.text)
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = if (isVerified) ext.incomeContainer else ext.expenseContainer,
                                border = BorderStroke(
                                    1.dp,
                                    if (isVerified) ext.income.copy(alpha = 0.4f) else ext.expense.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.testTag("groq_health_status_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isVerified) ext.income else ext.expense)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = statusLabel,
                                        style = type.caption.copy(fontWeight = FontWeight.Bold),
                                        color = if (isVerified) ext.income else ext.expense
                                    )
                                }
                            }
                        }

                        if (prefs.apiHealthDetail.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = prefs.apiHealthDetail,
                                style = type.caption,
                                color = if (isVerified) ext.income else ext.text3
                            )
                        }

                        Spacer(Modifier.height(layout.sp12))

                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = if (prefs.aiEnabled) ext.incomeContainer.copy(alpha = 0.65f) else ext.surface2,
                            border = BorderStroke(
                                1.dp,
                                if (prefs.aiEnabled) ext.income.copy(alpha = 0.45f) else ext.outline
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("AI Access (Enable / Disable AI)", style = type.title.copy(fontWeight = FontWeight.SemiBold), color = ext.text)
                                    Text(
                                        text = if (prefs.aiEnabled) "Groq LLM & Whisper active when you ask"
                                        else "OFF — App runs 100% locally with zero AI calls",
                                        style = type.caption,
                                        color = ext.text2
                                    )
                                }
                                Switch(
                                    checked = prefs.aiEnabled,
                                    onCheckedChange = onSetAiEnabled,
                                    modifier = Modifier.testTag("settings_master_ai_switch")
                                )
                            }
                        }

                        Spacer(Modifier.height(layout.sp12))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = groqKeyDraft,
                                onValueChange = { groqKeyDraft = it },
                                label = { Text("Groq API Key", style = type.caption) },
                                placeholder = { Text("gsk_...", style = type.bodySm, color = ext.text3) },
                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = ext.text3, modifier = Modifier.size(18.dp)) },
                                trailingIcon = {
                                    IconButton(onClick = { showApiKey = !showApiKey }) {
                                        Icon(
                                            imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showApiKey) "Hide key" else "Show key",
                                            tint = ext.text2,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                shape = RoundedCornerShape(layout.rMd),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = ext.outlineStrong,
                                    focusedBorderColor = ext.focusRing,
                                    unfocusedContainerColor = ext.surface2,
                                    focusedContainerColor = ext.surface
                                ),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_groq_key_input")
                            )

                            Button(
                                onClick = { onSaveAndVerifyGroqKey(groqKeyDraft) },
                                enabled = !state.isVerifyingApi,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ext.primary,
                                    contentColor = ext.onPrimary,
                                    disabledContainerColor = ext.surface2,
                                    disabledContentColor = ext.text3
                                ),
                                shape = RoundedCornerShape(layout.rMd),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                modifier = Modifier
                                    .sizeIn(minHeight = 52.dp)
                                    .testTag("settings_verify_groq_btn")
                            ) {
                                if (state.isVerifyingApi) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = ext.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Verify API", style = type.label.copy(fontWeight = FontWeight.Bold), color = ext.onPrimary, maxLines = 1)
                                }
                            }
                        }

                        Spacer(Modifier.height(layout.sp16))
                        Text("LANGUAGE MODEL (GROQ)", style = type.eyebrow, color = ext.text3)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isGpt = prefs.selectedLlmModel == PocketPreferences.MODEL_GPT_OSS_120B
                            ModelOptionTile(
                                title = "GPT OSS 120B",
                                subtitle = "Default • Reasoning",
                                selected = isGpt,
                                onClick = { onSelectLlmModel(PocketPreferences.MODEL_GPT_OSS_120B) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_llm_gpt_oss")
                            )
                            ModelOptionTile(
                                title = "Qwen 3.8 27B",
                                subtitle = "Fast • Multilingual",
                                selected = !isGpt,
                                onClick = { onSelectLlmModel(PocketPreferences.MODEL_QWEN_38_27B_DEFAULT) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_llm_qwen")
                            )
                        }

                        if (prefs.selectedLlmModel != PocketPreferences.MODEL_GPT_OSS_120B) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = qwenSlugDraft,
                                    onValueChange = { qwenSlugDraft = it },
                                    label = { Text("Qwen Groq Model Slug", style = type.caption) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(layout.rMd),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedBorderColor = ext.outlineStrong,
                                        focusedBorderColor = ext.focusRing,
                                        unfocusedContainerColor = ext.surface2,
                                        focusedContainerColor = ext.surface
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onSaveQwenSlug(qwenSlugDraft) },
                                    shape = RoundedCornerShape(layout.rMd),
                                    border = BorderStroke(1.dp, ext.outlineStrong),
                                    modifier = Modifier.sizeIn(minHeight = 52.dp)
                                ) { Text("Set", style = type.label, color = ext.primary) }
                            }
                        }

                        Spacer(Modifier.height(layout.sp16))
                        Text(str.whisperSectionLabel, style = type.eyebrow, color = ext.text3)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = str.whisperBilingualHint,
                            style = type.caption,
                            color = ext.text3
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isTurbo = prefs.selectedWhisperModel == PocketPreferences.WHISPER_LARGE_V3_TURBO
                            ModelOptionTile(
                                title = "Whisper Large v3",
                                subtitle = "Best English Accuracy",
                                selected = !isTurbo,
                                onClick = { onSelectWhisperModel(PocketPreferences.WHISPER_LARGE_V3) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_whisper_v3")
                            )
                            ModelOptionTile(
                                title = "Whisper v3 Turbo",
                                subtitle = "Fast English Voice",
                                selected = isTurbo,
                                onClick = { onSelectWhisperModel(PocketPreferences.WHISPER_LARGE_V3_TURBO) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_whisper_turbo")
                            )
                        }

                        Spacer(Modifier.height(layout.sp16))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "DAILY VOICE BRIEF PERSONA",
                                    style = type.eyebrow,
                                    color = ext.text3
                                )
                                Text(
                                    text = PocketPreferences.ORPHEUS_MODEL_ENGLISH,
                                    style = type.caption,
                                    color = ext.text3
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = ext.primaryContainer
                            ) {
                                Text(
                                    text = "Orpheus English",
                                    style = type.caption.copy(fontWeight = FontWeight.Bold),
                                    color = ext.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PocketPreferences.ORPHEUS_VOICES.forEach { voiceId ->
                                val selected = prefs.selectedOrpheusVoice.equals(voiceId, ignoreCase = true)
                                val label = voiceId.replaceFirstChar {
                                    if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
                                }
                                PocketSelectChip(
                                    label = label,
                                    selected = selected,
                                    onClick = { onSelectOrpheusVoice(voiceId) },
                                    leadingIcon = if (selected) Icons.Rounded.RecordVoiceOver else null,
                                    modifier = Modifier.testTag("settings_orpheus_voice_$voiceId")
                                )
                            }
                        }
                    }
                }

                // 3. Separated Local File Storage
                item {
                    val isZipPack = selectedBackupScope == BackupScope.ALL_SEPARATED_ZIP
                    PocketCard(cornerRadius = layout.rLg) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PocketIconWell(
                                icon = Icons.Rounded.Backup,
                                contentDescription = null,
                                tint = ext.income,
                                containerColor = ext.incomeContainer
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("SEPARATED LOCAL FILES • ZERO CLOUD", style = type.eyebrow, color = ext.income)
                                Text("Backup, Restore & Share", style = type.titleLg, color = ext.text)
                            }
                        }

                        Spacer(Modifier.height(layout.sp12))
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = ext.income, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Stored in separate local files per wallet (Cash, bKash, Nagad, Bank, Savings, Others), separate Transport commute files, and People Ledger — preserving exact dates & categories across reinstalls.",
                                    style = type.caption,
                                    color = ext.text2
                                )
                            }
                        }

                        Spacer(Modifier.height(layout.sp12))
                        Text(
                            text = "CHOOSE FILE / ACCOUNT TO EXPORT OR SHARE",
                            style = type.eyebrow,
                            color = ext.text3
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BackupScope.entries.forEach { scope ->
                                PocketSelectChip(
                                    label = scope.label,
                                    selected = selectedBackupScope == scope,
                                    onClick = { selectedBackupScope = scope },
                                    modifier = Modifier.testTag("settings_backup_scope_${scope.id}")
                                )
                            }
                        }

                        Spacer(Modifier.height(layout.sp12))
                        if (isZipPack) {
                            Text(
                                text = "ZIP Pack contains separate folders: wallets/ (6 JSON + 6 CSV), transport/ (commute JSON + CSV), people/, and vault/.",
                                style = type.caption,
                                color = ext.text2
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onExportScoped(BackupScope.ALL_SEPARATED_ZIP, true) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.primary,
                                        contentColor = ext.onPrimary
                                    ),
                                    shape = RoundedCornerShape(layout.rMd),
                                    modifier = Modifier
                                        .weight(1f)
                                        .sizeIn(minHeight = 48.dp)
                                        .testTag("settings_export_zip_btn")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, tint = ext.onPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Export ZIP Pack", style = type.label.copy(fontWeight = FontWeight.Bold), color = ext.onPrimary, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onShareScoped(BackupScope.ALL_SEPARATED_ZIP, true) },
                                    shape = RoundedCornerShape(layout.rMd),
                                    border = BorderStroke(1.dp, ext.outlineStrong),
                                    modifier = Modifier
                                        .weight(1f)
                                        .sizeIn(minHeight = 48.dp)
                                        .testTag("settings_share_zip_btn")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, tint = ext.primary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share ZIP", style = type.label, color = ext.primary, maxLines = 1)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { onImportBackup(true) },
                                shape = RoundedCornerShape(layout.rMd),
                                border = BorderStroke(1.dp, ext.outlineStrong),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 48.dp)
                                    .testTag("settings_restore_any_btn")
                            ) {
                                Icon(Icons.Rounded.Upload, contentDescription = null, tint = ext.primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Restore Backup (.zip / .json / .csv)", style = type.label, color = ext.primary, maxLines = 1)
                            }
                        } else {
                            val scopeLabel = selectedBackupScope.label
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onExportScoped(selectedBackupScope, true) },
                                    shape = RoundedCornerShape(layout.rMd),
                                    border = BorderStroke(1.dp, ext.outlineStrong),
                                    modifier = Modifier
                                        .weight(1f)
                                        .sizeIn(minHeight = 48.dp)
                                        .testTag("settings_export_json_btn")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, tint = ext.primary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("$scopeLabel JSON", style = type.label, color = ext.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { onExportScoped(selectedBackupScope, false) },
                                    shape = RoundedCornerShape(layout.rMd),
                                    border = BorderStroke(1.dp, ext.outlineStrong),
                                    modifier = Modifier
                                        .weight(1f)
                                        .sizeIn(minHeight = 48.dp)
                                        .testTag("settings_export_csv_btn")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, tint = ext.primary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("$scopeLabel CSV", style = type.label, color = ext.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onShareScoped(selectedBackupScope, true) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.primary,
                                        contentColor = ext.onPrimary
                                    ),
                                    shape = RoundedCornerShape(layout.rMd),
                                    modifier = Modifier
                                        .weight(1f)
                                        .sizeIn(minHeight = 48.dp)
                                        .testTag("settings_share_json_btn")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, tint = ext.onPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share JSON", style = type.label.copy(fontWeight = FontWeight.Bold), color = ext.onPrimary, maxLines = 1)
                                }
                                Button(
                                    onClick = { onShareScoped(selectedBackupScope, false) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.primary,
                                        contentColor = ext.onPrimary
                                    ),
                                    shape = RoundedCornerShape(layout.rMd),
                                    modifier = Modifier
                                        .weight(1f)
                                        .sizeIn(minHeight = 48.dp)
                                        .testTag("settings_share_csv_btn")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, tint = ext.onPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share CSV", style = type.label.copy(fontWeight = FontWeight.Bold), color = ext.onPrimary, maxLines = 1)
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { onImportBackup(true) },
                                shape = RoundedCornerShape(layout.rMd),
                                border = BorderStroke(1.dp, ext.outlineStrong),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = 48.dp)
                                    .testTag("settings_import_json_btn")
                            ) {
                                Icon(Icons.Rounded.Upload, contentDescription = null, tint = ext.primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import $scopeLabel File (.json / .csv / .zip)", style = type.label, color = ext.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        val latestUndoableBatch = state.lastCommittedImportBatch?.takeIf { !it.isUndone }
                            ?: state.importBatches.firstOrNull { !it.isUndone }
                        if (latestUndoableBatch != null) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(layout.rMd),
                                color = ext.primaryContainer,
                                border = BorderStroke(1.dp, ext.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Last Import: ${latestUndoableBatch.fileName.ifBlank { latestUndoableBatch.format }}",
                                            style = type.label.copy(fontWeight = FontWeight.Bold),
                                            color = ext.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${latestUndoableBatch.insertedCount} inserted • ${latestUndoableBatch.skippedDuplicates} duplicates skipped",
                                            style = type.caption,
                                            color = ext.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { onUndoImportBatch(latestUndoableBatch.batchId) },
                                        border = BorderStroke(1.dp, ext.primary),
                                        shape = RoundedCornerShape(layout.rSm),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .sizeIn(minHeight = 40.dp)
                                            .testTag("settings_undo_import_btn")
                                    ) {
                                        Icon(Icons.Rounded.Undo, contentDescription = null, tint = ext.primary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Undo Import", style = type.caption.copy(fontWeight = FontWeight.Bold), color = ext.primary)
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Unified Trash Bin & High-Security Reset Card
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
                                    icon = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = ext.danger,
                                    containerColor = ext.expenseContainer
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("SAFE RECOVERY • 3-STEP LOCK", style = type.eyebrow, color = ext.danger)
                                    Text("Trash Bin (${state.trashItems.size})", style = type.titleLg, color = ext.text)
                                }
                            }

                            if (state.trashItems.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { securityTarget = SecurityConfirmTarget.EmptyAllTrash },
                                    border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.55f)),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .sizeIn(minHeight = 40.dp)
                                        .testTag("settings_empty_trash_btn")
                                ) {
                                    Text("Empty Trash", color = ext.danger, style = type.label)
                                }
                            }
                        }

                        Spacer(Modifier.height(layout.sp12))
                        if (state.trashItems.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(layout.rMd),
                                color = ext.surface2,
                                border = BorderStroke(1.dp, ext.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Trash Bin is empty. Any deleted transaction, People Ledger entry, commute trip, or vault activity appears here first for safe recovery.",
                                    style = type.bodySm,
                                    color = ext.text3,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.trashItems.forEach { item ->
                                    Surface(
                                        shape = RoundedCornerShape(layout.rMd),
                                        color = ext.surface2,
                                        border = BorderStroke(1.dp, ext.outline),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Surface(
                                                        shape = RoundedCornerShape(layout.rSm),
                                                        color = ext.surface,
                                                        border = BorderStroke(1.dp, ext.outline)
                                                    ) {
                                                        Text(
                                                            text = item.kind.label.uppercase(Locale.US),
                                                            style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                                            color = ext.text3,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        text = item.title,
                                                        style = type.title.copy(fontWeight = FontWeight.SemiBold),
                                                        color = ext.text,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Spacer(Modifier.height(3.dp))
                                                Text(
                                                    text = formatTakaAnnotated("${item.subtitle} • ${BdtFormatter.formatWhole(abs(item.amount))}", FontWeight.SemiBold),
                                                    style = type.caption,
                                                    color = ext.text3,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = { onRecoverTrashItem(item) },
                                                modifier = Modifier
                                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("trash_recover_${item.kind}_${item.entityId}")
                                            ) {
                                                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Recover item", tint = ext.income)
                                            }
                                            IconButton(
                                                onClick = { securityTarget = SecurityConfirmTarget.DeleteTrashItem(item) },
                                                modifier = Modifier
                                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("trash_perm_delete_${item.kind}_${item.entityId}")
                                            ) {
                                                Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete forever", tint = ext.danger)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = ext.outline)
                        Spacer(Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = { securityTarget = SecurityConfirmTarget.FullLocalReset },
                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(layout.rLg),
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 52.dp)
                                .testTag("settings_full_reset_btn")
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = ext.danger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = formatTakaAnnotated("Full Local Reset to ৳0.00 (3-Step Lock)", FontWeight.Bold),
                                style = type.label.copy(fontWeight = FontWeight.Bold),
                                color = ext.danger
                            )
                        }
                    }
                }

                // 5. DEBUG-ONLY LEDGER RECONCILE CHECK (Phase E)
                if (BuildConfig.DEBUG) {
                    item {
                        val report = state.debugReconcileReport
                        PocketCard(
                            cornerRadius = layout.rLg,
                            borderColor = when {
                                report == null -> ext.outline
                                report.passed -> ext.income.copy(alpha = 0.45f)
                                else -> ext.danger.copy(alpha = 0.65f)
                            },
                            modifier = Modifier.testTag("settings_reconcile_card")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("PHASE E • DEBUG DIAGNOSTIC", style = type.eyebrow, color = ext.primary)
                                    Text("Ledger Reconcile Check", style = type.titleLg, color = ext.text)
                                }
                                Button(
                                    onClick = onRunDebugReconcile,
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.primary, contentColor = ext.onPrimary),
                                    shape = RoundedCornerShape(layout.rMd),
                                    modifier = Modifier
                                        .sizeIn(minHeight = 48.dp)
                                        .testTag("settings_reconcile_check_btn")
                                ) {
                                    Text("Run Check", style = type.label.copy(fontWeight = FontWeight.Bold))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            if (report == null) {
                                Text(
                                    text = "Verifies Wallet Conservation, Net Cashflow, Transport Sync, and Vault Principal invariants in integer paisa.",
                                    style = type.bodySm,
                                    color = ext.text2
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(layout.rMd),
                                    color = if (report.passed) ext.incomeContainer else ext.expenseContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = report.summary,
                                            style = type.label.copy(fontWeight = FontWeight.Bold),
                                            color = if (report.passed) ext.income else ext.danger
                                        )
                                        report.checks.forEach { check ->
                                            Text(
                                                text = "${if (check.passed) "✓" else "✗"} ${check.name}: ${check.detail}",
                                                style = type.caption,
                                                color = ext.text
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. Security Footer Badge
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = ext.text3, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "POCKET • 100% Local SQLite & Android Keystore AES-256",
                            style = type.caption,
                            color = ext.text3
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelOptionTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    val bg by animateColorAsState(
        targetValue = if (selected) ext.primaryContainer else ext.surface,
        animationSpec = tween(PocketMotionTokens.SELECTION_MS),
        label = "model_bg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) ext.primary else ext.outlineStrong,
        animationSpec = tween(PocketMotionTokens.SELECTION_MS),
        label = "model_border"
    )

    Surface(
        shape = RoundedCornerShape(layout.rLg),
        color = bg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, border),
        modifier = modifier
            .sizeIn(minHeight = 64.dp)
            .clip(RoundedCornerShape(layout.rLg))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = type.title.copy(fontWeight = FontWeight.SemiBold),
                    color = if (selected) ext.onPrimaryContainer else ext.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = ext.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = type.caption,
                color = if (selected) ext.onPrimaryContainer.copy(alpha = 0.85f) else ext.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
