package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AudioRecorderManager
import com.example.data.BdtFormatter
import com.example.data.ParsedDraftEntry
import com.example.data.local.PocketPreferences
import com.example.data.local.PocketTaxonomy
import com.example.ui.CopilotMessage
import com.example.ui.PocketUiState
import com.example.ui.components.DateStepperBar
import com.example.ui.components.PocketCard
import com.example.ui.components.PocketIconWell
import com.example.ui.components.PocketSelectChip
import com.example.ui.components.pocketIconForKey
import com.example.ui.theme.PocketThemeTokens
import com.example.ui.theme.formatTakaAnnotated
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
private fun CopilotSheetDragHandle() {
    val ext = PocketThemeTokens.extended
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 4.dp)
                .clip(CircleShape)
                .background(ext.outlineStrong)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiCopilotScreen(
    state: PocketUiState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSubmitPrompt: (String, Boolean) -> Unit,
    onTranscribeAudioFile: (File, (String) -> Unit) -> Unit,
    onUpdateDraftEntry: (
        cardId: Long,
        entryId: Long,
        title: String,
        amountAbs: Double,
        walletId: String,
        category: String,
        timestampMillis: Long,
        transportMode: String
    ) -> Unit,
    onRemoveDraftEntry: (cardId: Long, entryId: Long) -> Unit,
    onCommitBatch: (Long) -> Unit,
    onUndoBatch: (Long) -> Unit,
    onConfirmAction: (cardId: Long, actionId: Long) -> Unit,
    onDismissAction: (cardId: Long, actionId: Long) -> Unit,
    onEmitMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    val context = LocalContext.current
    val prefs = state.preferences
    val aiActive = prefs.isAiActiveAndReady

    var inputText by remember { mutableStateOf("") }
    var editingTarget by remember { mutableStateOf<Pair<Long, ParsedDraftEntry>?>(null) }

    // Groq Whisper Audio Recording state (strictly gated behind AI ON + RECORD_AUDIO permission)
    val recorder = remember { AudioRecorderManager(context) }
    var isRecordingSheetVisible by remember { mutableStateOf(false) }
    var isCurrentlyRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var liveVoiceLevel by remember { mutableFloatStateOf(0.25f) }

    val listState = rememberLazyListState()

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopAndDiscard()
        }
    }

    LaunchedEffect(isCurrentlyRecording) {
        if (isCurrentlyRecording) {
            recordSeconds = 0
            var elapsedMs = 0L
            while (isCurrentlyRecording) {
                delay(100L)
                elapsedMs += 100L
                val amp = recorder.getNormalizedAmplitude()
                liveVoiceLevel = (liveVoiceLevel * 0.45f + amp.coerceAtLeast(0.18f) * 0.55f).coerceIn(0.18f, 1f)
                recordSeconds = (elapsedMs / 1000L).toInt()
                if (recordSeconds >= 45) {
                    val file = recorder.stopRecording()
                    isCurrentlyRecording = false
                    isRecordingSheetVisible = false
                    if (file != null) {
                        onTranscribeAudioFile(file) { transcript ->
                            onSubmitPrompt(transcript, true)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(state.copilotMessages.size, state.isAiBusy) {
        if (state.copilotMessages.isNotEmpty()) {
            listState.animateScrollToItem(state.copilotMessages.size)
        }
    }

    fun startWhisperCapture() {
        val started = recorder.startRecording()
        started.onSuccess {
            isRecordingSheetVisible = true
            isCurrentlyRecording = true
        }.onFailure { err ->
            onEmitMessage("Microphone error: ${err.message ?: "Unable to start recording"}")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startWhisperCapture()
        } else {
            onEmitMessage("Microphone permission is needed for Groq Whisper voice capture")
        }
    }

    fun requestWhisperVoice() {
        if (!aiActive) {
            onEmitMessage("Enable Groq API in Settings first.")
            return
        }
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            startWhisperCapture()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Draft Entry Inline Editor Bottom Sheet
    val editTargetVal = editingTarget
    if (editTargetVal != null) {
        val (cardId, entry) = editTargetVal
        DraftEntryEditorSheet(
            entry = entry,
            onDismiss = { editingTarget = null },
            onSave = { title, amtAbs, walletId, category, tsMillis, transportMode ->
                onUpdateDraftEntry(cardId, entry.id, title, amtAbs, walletId, category, tsMillis, transportMode)
                editingTarget = null
            }
        )
    }

    // Groq Whisper Audio Recording Bottom Sheet
    if (isRecordingSheetVisible) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val infinite = rememberInfiniteTransition(label = "whisper_rec")
        val wave by infinite.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
            label = "whisper_wave"
        )
        ModalBottomSheet(
            onDismissRequest = {
                recorder.stopAndDiscard()
                isCurrentlyRecording = false
                isRecordingSheetVisible = false
            },
            sheetState = sheetState,
            containerColor = ext.surface,
            scrimColor = ext.scrim,
            shape = RoundedCornerShape(topStart = layout.rSheetTop, topEnd = layout.rSheetTop),
            dragHandle = { CopilotSheetDragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = ext.expenseContainer
                ) {
                    Text(
                        text = "GROQ WHISPER • ENGLISH • ${if (prefs.selectedWhisperModel == PocketPreferences.WHISPER_LARGE_V3_TURBO) "LARGE V3 TURBO" else "LARGE V3"}",
                        style = type.caption.copy(fontWeight = FontWeight.Bold),
                        color = ext.expense,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Text(
                    text = "Listening in English...",
                    style = type.titleLg,
                    color = ext.text
                )
                Text(
                    text = String.format(Locale.US, "00:%02d", recordSeconds),
                    style = type.display,
                    color = ext.expense
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(0.45f, 0.85f, 0.65f, 1.0f, 0.72f, 0.96f, 0.58f, 0.90f, 0.68f, 0.50f).forEachIndexed { idx, base ->
                        val pulse = if (idx % 2 == 0) base * wave else base * (1.2f - wave * 0.4f)
                        val h = (pulse * (0.45f + liveVoiceLevel * 0.85f)).coerceIn(0.22f, 1f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height((40f * h).dp)
                                .clip(CircleShape)
                                .background(ext.primary)
                        )
                    }
                }
                Text(
                    text = "Try: \"Rickshaw 80 cash\" or \"Edit last lunch to 320 taka from bKash\"",
                    style = type.bodySm,
                    color = ext.text3
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            recorder.stopAndDiscard()
                            isCurrentlyRecording = false
                            isRecordingSheetVisible = false
                        },
                        shape = RoundedCornerShape(layout.rLg),
                        border = BorderStroke(1.dp, ext.outlineStrong),
                        modifier = Modifier
                            .weight(1f)
                            .sizeIn(minHeight = 52.dp)
                    ) { Text("Cancel", style = type.label, color = ext.text2) }

                    Button(
                        onClick = {
                            val file = recorder.stopRecording()
                            isCurrentlyRecording = false
                            isRecordingSheetVisible = false
                            if (file != null) {
                                onTranscribeAudioFile(file) { transcript ->
                                    onSubmitPrompt(transcript, true)
                                }
                            } else {
                                onEmitMessage("Recording too short — speak for at least 1 second")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.primary,
                            contentColor = ext.onPrimary
                        ),
                        shape = RoundedCornerShape(layout.rLg),
                        modifier = Modifier
                            .weight(1.5f)
                            .sizeIn(minHeight = 52.dp)
                            .testTag("whisper_stop_and_send_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            tint = ext.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Transcribe & Send",
                            style = type.label.copy(fontWeight = FontWeight.Bold),
                            color = ext.onPrimary
                        )
                    }
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ext.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top Copilot Header (§6.1)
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("copilot_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ext.text)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "POCKET AI Copilot",
                                    style = type.title.copy(fontWeight = FontWeight.Bold),
                                    color = ext.text
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (aiActive) ext.incomeContainer else ext.expenseContainer
                                ) {
                                    Text(
                                        text = if (aiActive) "GROQ ON • EN" else "AI OFF",
                                        style = type.caption.copy(fontWeight = FontWeight.Bold),
                                        color = if (aiActive) ext.income else ext.expense,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            val subtitleEngine = if (aiActive) {
                                val llmName = if (prefs.selectedLlmModel == PocketPreferences.MODEL_GPT_OSS_120B) "GPT OSS 120B" else "Qwen 3.8 27B"
                                val sttName = if (prefs.selectedWhisperModel == PocketPreferences.WHISPER_LARGE_V3_TURBO) "Whisper v3 Turbo" else "Whisper v3"
                                "$llmName • $sttName • English Only"
                            } else {
                                "Configure Groq API in Settings"
                            }
                            Text(
                                text = subtitleEngine,
                                style = type.caption,
                                color = ext.text3,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("copilot_settings_btn")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "AI Settings", tint = ext.text2)
                    }
                }
                HorizontalDivider(color = ext.outline)
            }
        }

        if (!aiActive) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(layout.horizontalPadding),
                contentAlignment = Alignment.Center
            ) {
                PocketCard(
                    cornerRadius = layout.rXl,
                    contentPadding = PaddingValues(if (layout.isSmallPhone) 18.dp else 24.dp),
                    modifier = Modifier.widthIn(max = 520.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PocketIconWell(
                            icon = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = ext.onPrimaryContainer,
                            containerColor = ext.primaryContainer,
                            size = 56.dp,
                            iconSize = 28.dp,
                            cornerRadius = layout.rLg
                        )
                        Text(
                            text = if (prefs.groqApiKey.isBlank()) "Configure Groq API" else "AI Access is Disabled",
                            style = type.titleLg,
                            color = ext.text
                        )
                        Text(
                            text = "POCKET runs 100% locally by default. Add and enable your Groq API key in Settings to unlock English voice commands, ledger editing, and verified local SQLite Q&A.",
                            style = type.bodySm,
                            color = ext.text2
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onOpenSettings,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.primary,
                                contentColor = ext.onPrimary
                            ),
                            shape = RoundedCornerShape(layout.rLg),
                            modifier = Modifier
                                .fillMaxWidth()
                                .sizeIn(minHeight = 52.dp)
                                .testTag("copilot_disabled_open_settings_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = ext.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Open AI Settings",
                                style = type.label.copy(fontWeight = FontWeight.Bold),
                                color = ext.onPrimary
                            )
                        }
                    }
                }
            }
        } else {
            // Active Groq English Copilot Chat Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = layout.contentMaxWidth)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(horizontal = layout.horizontalPadding, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.copilotMessages.isEmpty()) {
                    item {
                        PocketCard(cornerRadius = layout.rLg) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PocketIconWell(
                                    icon = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = ext.onPrimaryContainer,
                                    containerColor = ext.primaryContainer
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Review-First Groq AI (English)", style = type.title, color = ext.text)
                                    Text(
                                        text = "Nothing auto-saves — review entries, edits & tap Confirm",
                                        style = type.caption,
                                        color = ext.text3
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Speak or type in English via Groq AI & Whisper v3. Add entries or Transport rides with any date, edit or delete existing transactions, transfer Savings Vault funds, or update profile settings.",
                                style = type.bodySm,
                                color = ext.text2
                            )
                        }
                    }
                }

                items(state.copilotMessages, key = { it.id }) { msg ->
                    when (msg) {
                        is CopilotMessage.UserBubble -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(
                                        topStart = layout.rLg,
                                        topEnd = layout.rLg,
                                        bottomStart = layout.rLg,
                                        bottomEnd = 4.dp
                                    ),
                                    color = ext.primary,
                                    modifier = Modifier.widthIn(max = 316.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        if (msg.isVoiceTranscript) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(bottom = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.GraphicEq,
                                                    contentDescription = null,
                                                    tint = ext.onPrimary.copy(alpha = 0.82f),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = msg.providerBadge.ifBlank { "GROQ WHISPER • EN" }.uppercase(Locale.US),
                                                    style = type.caption,
                                                    color = ext.onPrimary.copy(alpha = 0.82f)
                                                )
                                            }
                                        }
                                        Text(
                                            text = msg.text,
                                            style = type.bodySm,
                                            color = ext.onPrimary
                                        )
                                    }
                                }
                            }
                        }

                        is CopilotMessage.BatchDraftCard -> {
                            BatchDraftReviewCard(
                                card = msg,
                                onEditEntry = { entry -> editingTarget = msg.id to entry },
                                onRemoveEntry = { entryId -> onRemoveDraftEntry(msg.id, entryId) },
                                onCommit = { onCommitBatch(msg.id) },
                                onUndo = { onUndoBatch(msg.id) }
                            )
                        }

                        is CopilotMessage.ActionReviewCard -> {
                            GroqActionReviewCard(
                                card = msg,
                                onConfirmAction = { actionId -> onConfirmAction(msg.id, actionId) },
                                onDismissAction = { actionId -> onDismissAction(msg.id, actionId) }
                            )
                        }

                        is CopilotMessage.MathAnswerCard -> {
                            val ans = msg.answer
                            PocketCard(cornerRadius = layout.rLg) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(ans.queryTitle, style = type.title, color = ext.text, modifier = Modifier.weight(1f))
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = ext.primaryContainer
                                    ) {
                                        Text(
                                            text = when {
                                                ans.providerBadge.isNotBlank() -> "${ans.providerBadge.uppercase(Locale.US)} • LOCAL SQL"
                                                ans.poweredByGroq -> "AI + LOCAL SQL"
                                                else -> "LOCAL SQL MATH"
                                            },
                                            style = type.caption.copy(fontWeight = FontWeight.Bold),
                                            color = ext.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MathMetricBox(ans.metric1Label, ans.metric1Value, Modifier.weight(1f))
                                    MathMetricBox(ans.metric2Label, ans.metric2Value, Modifier.weight(1f))
                                    MathMetricBox(ans.metric3Label, ans.metric3Value, Modifier.weight(1f))
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(ans.progressLabel, style = type.caption, color = ext.text3)
                                    Text(ans.progressRatioText, style = type.caption, color = ext.text2)
                                }
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(ext.surface2)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ans.progressFraction.coerceIn(0f, 1f))
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(ext.primary)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = formatTakaAnnotated(ans.narrativeEn, FontWeight.SemiBold),
                                    style = type.bodySm,
                                    color = ext.text
                                )
                            }
                        }

                        is CopilotMessage.NoticeBubble -> {
                            PocketCard(
                                cornerRadius = layout.rLg,
                                containerColor = if (msg.isError) ext.expenseContainer else ext.surface2,
                                borderColor = if (msg.isError) ext.expense.copy(alpha = 0.45f) else ext.outline
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = if (msg.isError) ext.expense else ext.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = msg.title,
                                        style = type.title.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (msg.isError) ext.expense else ext.text
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = msg.message,
                                    style = type.bodySm,
                                    color = if (msg.isError) ext.expense else ext.text2
                                )
                            }
                        }
                    }
                }

                if (state.isAiBusy) {
                    item {
                        PocketCard(cornerRadius = layout.rLg) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = ext.primary
                                )
                                Text(
                                    text = "Processing with Groq AI...",
                                    style = type.bodySm,
                                    color = ext.text2
                                )
                            }
                        }
                    }
                }
            }

            // Starter Prompt Chips (100% English)
            val prompts = remember {
                listOf(
                    "Rickshaw 80 cash, metro 60 cash",
                    "Add 5000 taka from bKash from yesterday",
                    "Edit my last transaction to 300 taka",
                    "Move 1000 taka from Cash to Savings Vault",
                    "Set monthly earning target to 50000",
                    "What is my current balance?"
                )
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = layout.horizontalPadding, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(prompts) { prompt ->
                    Surface(
                        shape = CircleShape,
                        color = ext.surface2,
                        modifier = Modifier
                            .sizeIn(minHeight = 40.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !state.isAiBusy) {
                                onSubmitPrompt(prompt, false)
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = prompt,
                                style = type.label,
                                color = ext.text2
                            )
                        }
                    }
                }
            }

            // Bottom Composer Bar
            Surface(
                color = ext.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    HorizontalDivider(color = ext.outline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ext.primaryContainer,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !state.isAiBusy) { requestWhisperVoice() }
                                .testTag("copilot_whisper_mic_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "English Voice to Text",
                                    tint = ext.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = {
                                Text(
                                    text = "Speak or type in English (add, edit, ask)...",
                                    style = type.bodySm,
                                    color = ext.text3,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            shape = RoundedCornerShape(layout.rLg),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = ext.outlineStrong,
                                focusedBorderColor = ext.focusRing,
                                unfocusedContainerColor = ext.surface2,
                                focusedContainerColor = ext.surface
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("copilot_text_input")
                        )

                        val canSend = inputText.isNotBlank() && !state.isAiBusy
                        Surface(
                            shape = CircleShape,
                            color = if (canSend) ext.primary else ext.surface2,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = canSend) {
                                    val text = inputText.trim()
                                    inputText = ""
                                    onSubmitPrompt(text, false)
                                }
                                .testTag("copilot_send_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send to Groq Copilot",
                                    tint = if (canSend) ext.onPrimary else ext.text3,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroqActionReviewCard(
    card: CopilotMessage.ActionReviewCard,
    onConfirmAction: (Long) -> Unit,
    onDismissAction: (Long) -> Unit
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    PocketCard(cornerRadius = layout.rLg) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "REVIEW BEFORE APPLYING",
                    style = type.eyebrow,
                    color = ext.primary
                )
                Text(
                    text = "${card.actions.size} Proposed ${if (card.actions.size == 1) "Change" else "Changes"}",
                    style = type.titleLg,
                    color = ext.text
                )
            }
            Surface(shape = CircleShape, color = ext.primaryContainer) {
                Text(
                    text = "GROQ",
                    style = type.caption.copy(fontWeight = FontWeight.Bold),
                    color = ext.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            card.actions.forEach { action ->
                Surface(
                    shape = RoundedCornerShape(layout.rMd),
                    color = ext.surface2,
                    border = BorderStroke(
                        1.dp,
                        when {
                            action.isConfirmed -> ext.income.copy(alpha = 0.45f)
                            action.isDismissed -> ext.outline
                            else -> ext.primary.copy(alpha = 0.45f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = CircleShape, color = ext.primaryContainer) {
                                Text(
                                    text = action.badge,
                                    style = type.caption.copy(fontWeight = FontWeight.Bold),
                                    color = ext.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = formatTakaAnnotated(action.amountLabel, FontWeight.Bold),
                                style = type.label.copy(fontWeight = FontWeight.Bold),
                                color = ext.text
                            )
                        }
                        Text(
                            text = action.title,
                            style = type.title.copy(fontWeight = FontWeight.SemiBold),
                            color = ext.text
                        )
                        Text(
                            text = action.subtitle,
                            style = type.bodySm,
                            color = ext.text2
                        )
                        when {
                            action.isConfirmed -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Applied",
                                        tint = ext.income,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Applied to local ledger", style = type.caption, color = ext.income)
                                }
                            }
                            action.isDismissed -> {
                                Text("Dismissed", style = type.caption, color = ext.text3)
                            }
                            else -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onDismissAction(action.id) },
                                        shape = RoundedCornerShape(layout.rMd),
                                        border = BorderStroke(1.dp, ext.outlineStrong),
                                        modifier = Modifier
                                            .weight(1f)
                                            .sizeIn(minHeight = 48.dp)
                                    ) {
                                        Text("Dismiss", style = type.label, color = ext.text2)
                                    }
                                    Button(
                                        onClick = { onConfirmAction(action.id) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ext.primary,
                                            contentColor = ext.onPrimary
                                        ),
                                        shape = RoundedCornerShape(layout.rMd),
                                        modifier = Modifier
                                            .weight(1.4f)
                                            .sizeIn(minHeight = 48.dp)
                                            .testTag("copilot_confirm_action_btn")
                                    ) {
                                        Text(
                                            text = "Confirm & Apply",
                                            style = type.label.copy(fontWeight = FontWeight.Bold),
                                            color = ext.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchDraftReviewCard(
    card: CopilotMessage.BatchDraftCard,
    onEditEntry: (ParsedDraftEntry) -> Unit,
    onRemoveEntry: (Long) -> Unit,
    onCommit: () -> Unit,
    onUndo: () -> Unit
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    PocketCard(cornerRadius = layout.rLg) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (card.isCommitted) "SAVED TO LOCAL LEDGER" else "REVIEW BEFORE SAVING",
                    style = type.eyebrow,
                    color = if (card.isCommitted) ext.income else ext.primary
                )
                Text(
                    text = "${card.entries.size} Parsed ${if (card.entries.size == 1) "Entry" else "Entries"}",
                    style = type.titleLg,
                    color = ext.text
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (card.providerBadge.isNotBlank()) {
                    Surface(shape = CircleShape, color = ext.primaryContainer) {
                        Text(
                            text = card.providerBadge,
                            style = type.caption.copy(fontWeight = FontWeight.Bold),
                            color = ext.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (card.isCommitted) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Saved",
                        tint = ext.income,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            card.entries.forEach { entry ->
                val isPositive = entry.type == "income" || entry.type == "borrowed"
                val isTransport = entry.type == "expense" && (entry.category.equals("Transport", ignoreCase = true) || entry.transportMode.isNotBlank())
                val formattedDate = remember(entry.timestampMillis) { dateFmt.format(Date(entry.timestampMillis)) }
                val walletDesc = if (entry.type == "transfer" && entry.toWalletId.isNotBlank()) {
                    "${entry.walletName} → ${PocketTaxonomy.walletNameForId(entry.toWalletId)}"
                } else {
                    entry.walletName
                }
                Surface(
                    shape = RoundedCornerShape(layout.rMd),
                    color = ext.surface2,
                    border = BorderStroke(1.dp, ext.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PocketIconWell(
                            icon = pocketIconForKey(entry.iconKey),
                            contentDescription = null,
                            tint = if (isPositive) ext.income else ext.expense,
                            containerColor = if (isPositive) ext.incomeContainer else ext.expenseContainer,
                            size = 38.dp,
                            iconSize = 18.dp,
                            cornerRadius = layout.rSm
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = entry.title,
                                style = type.title.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${entry.category} • $walletDesc • $formattedDate",
                                style = type.caption,
                                color = ext.text3,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isTransport) {
                                Surface(
                                    shape = CircleShape,
                                    color = ext.primaryContainer
                                ) {
                                    Text(
                                        text = "→ Transport (${entry.transportMode.ifBlank { "Rickshaw" }})",
                                        style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                        color = ext.onPrimaryContainer,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = formatTakaAnnotated(BdtFormatter.formatSignedWhole(entry.amount), FontWeight.Bold),
                            style = type.label.copy(fontWeight = FontWeight.Bold),
                            color = if (isPositive) ext.income else ext.expense
                        )
                        if (!card.isCommitted) {
                            IconButton(
                                onClick = { onEditEntry(entry) },
                                modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit draft", tint = ext.text2, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { onRemoveEntry(entry.id) },
                                modifier = Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove draft", tint = ext.expense, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        if (!card.isCommitted) {
            Button(
                onClick = onCommit,
                enabled = card.entries.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.primary,
                    contentColor = ext.onPrimary,
                    disabledContainerColor = ext.surface2,
                    disabledContentColor = ext.text3
                ),
                shape = RoundedCornerShape(layout.rLg),
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 52.dp)
                    .testTag("copilot_confirm_batch_btn")
            ) {
                Text(
                    text = "Confirm & Save All to Ledger",
                    style = type.label.copy(fontWeight = FontWeight.Bold),
                    color = if (card.entries.isNotEmpty()) ext.onPrimary else ext.text3
                )
            }
        } else if (card.committedTxIds.isNotEmpty()) {
            OutlinedButton(
                onClick = onUndo,
                shape = RoundedCornerShape(layout.rLg),
                border = BorderStroke(1.dp, ext.outlineStrong),
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 48.dp)
                    .testTag("copilot_undo_batch_btn")
            ) {
                Icon(Icons.Rounded.Undo, contentDescription = null, tint = ext.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Undo Saved Batch", style = type.label, color = ext.primary)
            }
        }
    }
}

@Composable
private fun MathMetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    Surface(
        shape = RoundedCornerShape(layout.rMd),
        color = ext.surface2,
        border = BorderStroke(1.dp, ext.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = type.caption, color = ext.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(
                text = formatTakaAnnotated(value, FontWeight.Bold),
                style = type.label.copy(fontWeight = FontWeight.Bold),
                color = ext.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DraftEntryEditorSheet(
    entry: ParsedDraftEntry,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        amountAbs: Double,
        walletId: String,
        category: String,
        timestampMillis: Long,
        transportMode: String
    ) -> Unit
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(entry) { mutableStateOf(entry.title) }
    var amountStr by remember(entry) { mutableStateOf(abs(entry.amount).toInt().toString()) }
    var walletId by remember(entry) { mutableStateOf(entry.walletId) }
    var selectedTimestamp by remember(entry) { mutableLongStateOf(entry.timestampMillis) }
    val cats = remember(entry.type) {
        when (entry.type) {
            "income" -> PocketTaxonomy.incomeCategories
            "transfer" -> PocketTaxonomy.transferCategories
            else -> PocketTaxonomy.expenseCategories
        }
    }
    var category by remember(entry) { mutableStateOf(entry.category.takeIf { it in cats } ?: cats.first()) }
    var transportMode by remember(entry) {
        mutableStateOf(
            entry.transportMode.ifBlank { PocketTaxonomy.inferTransportMode("${entry.title} ${entry.note}") }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.surface,
        scrimColor = ext.scrim,
        shape = RoundedCornerShape(topStart = layout.rSheetTop, topEnd = layout.rSheetTop),
        dragHandle = { CopilotSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Edit AI Draft Entry", style = type.titleLg, color = ext.text)
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ext.text2)
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title", style = type.caption) },
                shape = RoundedCornerShape(layout.rMd),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = ext.outlineStrong,
                    focusedBorderColor = ext.focusRing,
                    unfocusedContainerColor = ext.surface2,
                    focusedContainerColor = ext.surface
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = amountStr,
                onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) amountStr = it },
                label = { Text("Amount (৳)", style = type.caption) },
                textStyle = type.amountMd,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(layout.rMd),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = ext.outlineStrong,
                    focusedBorderColor = ext.focusRing,
                    unfocusedContainerColor = ext.surface2,
                    focusedContainerColor = ext.surface
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("DATE (TAP TO PICK ANY PAST OR FUTURE DAY)", style = type.eyebrow, color = ext.text3)
            DateStepperBar(
                timestampMillis = selectedTimestamp,
                onTimestampChange = { selectedTimestamp = it }
            )
            Text("WALLET", style = type.eyebrow, color = ext.text3)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PocketTaxonomy.walletIds.forEach { wId ->
                    PocketSelectChip(
                        label = PocketTaxonomy.walletNameForId(wId),
                        selected = walletId == wId,
                        onClick = { walletId = wId }
                    )
                }
            }
            Text("CATEGORY", style = type.eyebrow, color = ext.text3)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cats.forEach { cat ->
                    PocketSelectChip(
                        label = cat,
                        selected = category == cat,
                        onClick = { category = cat }
                    )
                }
            }
            if (entry.type == "expense" && category.equals("Transport", ignoreCase = true)) {
                Text(
                    text = "TRANSPORT MODE (SAVES DIRECTLY TO TRANSPORT)",
                    style = type.eyebrow,
                    color = ext.primary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PocketTaxonomy.transportModes.forEach { mode ->
                        PocketSelectChip(
                            label = mode,
                            selected = transportMode == mode,
                            leadingIcon = pocketIconForKey(PocketTaxonomy.iconKeyForTransportMode(mode)),
                            onClick = { transportMode = mode }
                        )
                    }
                }
            }
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: abs(entry.amount)
                    val resolvedMode = if (entry.type == "expense" && category.equals("Transport", ignoreCase = true)) {
                        transportMode
                    } else ""
                    onSave(
                        title.trim().ifBlank { entry.title },
                        amt,
                        walletId,
                        category,
                        selectedTimestamp,
                        resolvedMode
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.primary,
                    contentColor = ext.onPrimary
                ),
                shape = RoundedCornerShape(layout.rLg),
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 52.dp)
            ) {
                Text("Update Draft", style = type.label.copy(fontWeight = FontWeight.Bold), color = ext.onPrimary)
            }
        }
    }
}
