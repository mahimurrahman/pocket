package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.DailyVoiceBriefUiState
import com.example.ui.theme.PocketThemeTokens
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

private val WaveformProfile = listOf(
    0.34f, 0.62f, 0.48f, 0.88f, 0.56f, 0.96f, 0.68f, 0.42f,
    0.82f, 0.54f, 1.00f, 0.72f, 0.46f, 0.78f, 0.52f, 0.36f
)

/**
 * §6.11 Voice Brief Card — calm surface styling, tabular time counter,
 * tonal warning banner using warning-container / on-warning / warning-border tokens,
 * and minimum 12sp typography throughout.
 */
@Composable
fun DailyVoiceBriefCard(
    briefState: DailyVoiceBriefUiState,
    selectedVoice: String,
    isAiActive: Boolean,
    expandedDefault: Boolean,
    onPlayPause: () -> Unit,
    onReplay: () -> Unit,
    onRefresh: () -> Unit,
    onSeek: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "voice_brief"
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    val cached = briefState.hasCachedAudio
    val voiceDisplay = remember(briefState.voice, selectedVoice, cached) {
        val raw = if (cached && briefState.voice.isNotBlank()) briefState.voice else selectedVoice
        raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }

    var transcriptExpanded by remember(expandedDefault) { mutableStateOf(expandedDefault) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValueMs by remember { mutableFloatStateOf(0f) }

    val durationMs = briefState.durationMs.coerceAtLeast(0)
    val effectivePosMs = if (isScrubbing) scrubValueMs.toInt() else briefState.positionMs.coerceIn(0, durationMs.coerceAtLeast(1))
    val progressFraction = if (durationMs > 0) (effectivePosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val infiniteTransition = rememberInfiniteTransition(label = "orpheus_wave_anim")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val borderColor = when {
        briefState.isPlaying || briefState.isGenerating -> ext.primary.copy(alpha = 0.55f)
        cached -> ext.primary.copy(alpha = 0.25f)
        else -> ext.outline
    }

    PocketCard(
        cornerRadius = layout.rLg,
        borderColor = borderColor,
        contentPadding = PaddingValues(layout.cardPadding),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card")
    ) {
        // 1. Header Row: Icon Well + Eyebrow + Meta Pill + Refresh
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
                    icon = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = ext.onPrimaryContainer,
                    containerColor = ext.primaryContainer,
                    size = 40.dp,
                    iconSize = 20.dp,
                    cornerRadius = layout.rMd
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "DAILY VOICE BRIEF",
                            style = type.eyebrow,
                            color = ext.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                        Surface(
                            shape = CircleShape,
                            color = ext.surface2
                        ) {
                            Text(
                                text = "$voiceDisplay • EN",
                                style = type.caption,
                                color = ext.text3,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Personal CFO Audio Brief",
                            style = type.title,
                            color = ext.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (cached) {
                            Surface(
                                shape = CircleShape,
                                color = ext.incomeContainer
                            ) {
                                Text(
                                    text = if (durationMs > 0) "Audio ${formatBriefDuration(durationMs)}" else "Audio Ready",
                                    style = type.caption,
                                    color = ext.income,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        } else if (briefState.script.isNotBlank() && !briefState.isGenerating) {
                            Surface(
                                shape = CircleShape,
                                color = ext.warningContainer
                            ) {
                                Text(
                                    text = "Pending",
                                    style = type.caption,
                                    color = ext.onWarning,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isAiActive && !briefState.isGenerating) {
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onRefresh)
                        .testTag("${testTagPrefix}_refresh_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ext.surface2,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh daily financial voice brief",
                                tint = ext.text2,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 2. Player Controls Strip
        Surface(
            shape = RoundedCornerShape(layout.rMd),
            color = ext.surface2,
            border = BorderStroke(1.dp, ext.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ext.primary)
                            .clickable(enabled = !briefState.isGenerating, onClick = onPlayPause)
                            .testTag("${testTagPrefix}_play_pause_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            briefState.isGenerating -> {
                                CircularProgressIndicator(
                                    color = ext.onPrimary,
                                    strokeWidth = 2.4.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            briefState.isPlaying -> {
                                Icon(
                                    imageVector = Icons.Rounded.Pause,
                                    contentDescription = "Pause daily voice brief",
                                    tint = ext.onPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play daily voice brief",
                                    tint = ext.onPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WaveformProfile.forEachIndexed { idx, baseHeight ->
                                val animatedFactor = when {
                                    briefState.isPlaying -> {
                                        val wave = 0.55f + 0.45f * abs(sin(wavePhase + idx * 0.65f))
                                        (baseHeight * wave).coerceIn(0.24f, 1f)
                                    }
                                    briefState.isGenerating -> {
                                        val wave = 0.4f + 0.35f * abs(sin(wavePhase * 0.7f + idx * 0.45f))
                                        (baseHeight * wave).coerceIn(0.22f, 0.85f)
                                    }
                                    cached -> (baseHeight * 0.65f).coerceIn(0.24f, 0.85f)
                                    else -> (baseHeight * 0.38f).coerceIn(0.20f, 0.48f)
                                }

                                val barPos = (idx + 0.5f) / WaveformProfile.size.toFloat()
                                val barColor = when {
                                    briefState.isGenerating -> ext.primary.copy(alpha = 0.65f)
                                    cached && barPos <= progressFraction -> ext.primary
                                    briefState.isPlaying -> ext.primary.copy(alpha = 0.38f)
                                    else -> ext.outlineStrong
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height((24f * animatedFactor).dp)
                                        .clip(CircleShape)
                                        .background(barColor)
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        val statusText = when {
                            briefState.isGenerating -> briefState.generationStage.ifBlank { "Generating English audio brief..." }
                            briefState.isPlaying -> "Playing Orpheus English audio..."
                            cached -> "Audio ready offline • Tap Play to listen"
                            briefState.script.isNotBlank() && isAiActive -> "Transcript ready • Tap Play to synthesize"
                            isAiActive -> "Tap Play for today's spoken brief"
                            else -> "Groq AI required for audio brief"
                        }
                        Text(
                            text = statusText,
                            style = type.caption,
                            color = if (briefState.isGenerating || briefState.isPlaying) ext.primary else ext.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (cached && !briefState.isGenerating) {
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onReplay)
                                .testTag("${testTagPrefix}_replay_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = ext.surface,
                                border = BorderStroke(1.dp, ext.outlineStrong),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Replay,
                                        contentDescription = "Replay daily voice brief from start",
                                        tint = ext.text,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (cached) {
                    val safeDuration = durationMs.coerceAtLeast(1000)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Slider(
                            value = effectivePosMs.toFloat().coerceIn(0f, safeDuration.toFloat()),
                            onValueChange = { nextVal ->
                                isScrubbing = true
                                scrubValueMs = nextVal
                            },
                            onValueChangeFinished = {
                                isScrubbing = false
                                onSeek(scrubValueMs.toInt())
                            },
                            valueRange = 0f..safeDuration.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = ext.primary,
                                activeTrackColor = ext.primary,
                                inactiveTrackColor = ext.outlineStrong.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .testTag("${testTagPrefix}_scrubber")
                        )
                        Text(
                            text = "${formatBriefDuration(effectivePosMs)} / ${formatBriefDuration(safeDuration)}",
                            style = type.caption,
                            color = ext.text2,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("${testTagPrefix}_time_counter")
                        )
                    }
                }
            }
        }

        // 3. Calm Warning / Gate Prompt (§6.11: warning-container, 1dp warning-border, r-md, leading info icon)
        val promptMessage = briefState.inlinePrompt ?: if (!isAiActive && !cached) {
            "Enable AI & configure Groq API in Settings to hear your Daily Voice Brief"
        } else null

        if (promptMessage != null) {
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(layout.rMd),
                color = ext.warningContainer,
                border = BorderStroke(1.dp, ext.warningBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_inline_prompt")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = ext.onWarning,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(18.dp)
                        )
                        Text(
                            text = promptMessage,
                            style = type.bodySm,
                            color = ext.onWarning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isAiActive && !briefState.isGenerating) {
                            Surface(
                                shape = CircleShape,
                                color = ext.primary,
                                modifier = Modifier
                                    .sizeIn(minHeight = 40.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onPlayPause)
                                    .testTag("${testTagPrefix}_retry_audio_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = ext.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Retry Audio",
                                        style = type.label,
                                        color = ext.onPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = ext.primaryContainer,
                            modifier = Modifier
                                .sizeIn(minHeight = 40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onOpenSettings)
                                .testTag("${testTagPrefix}_open_settings_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    tint = ext.onPrimaryContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Settings",
                                    style = type.label,
                                    color = ext.onPrimaryContainer,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Collapsible English Transcript
        if (briefState.script.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 40.dp)
                    .clip(RoundedCornerShape(layout.rSm))
                    .clickable { transcriptExpanded = !transcriptExpanded }
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .testTag("${testTagPrefix}_transcript_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (transcriptExpanded) "Hide English Transcript" else "Read English Transcript",
                    style = type.label,
                    color = ext.primary
                )
                Icon(
                    imageVector = if (transcriptExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (transcriptExpanded) "Collapse transcript" else "Expand transcript",
                    tint = ext.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = transcriptExpanded) {
                Surface(
                    shape = RoundedCornerShape(layout.rMd),
                    color = ext.surface2,
                    border = BorderStroke(1.dp, ext.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    Text(
                        text = briefState.script,
                        style = type.bodySm,
                        color = ext.text2,
                        modifier = Modifier
                            .padding(12.dp)
                            .testTag("${testTagPrefix}_transcript_body")
                    )
                }
            }
        }
    }
}

private fun formatBriefDuration(ms: Int): String {
    val totalSec = (ms.coerceAtLeast(0) / 1000)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
