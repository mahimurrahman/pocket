package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Commute
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BdtFormatter
import com.example.data.PocketLedgerCalculator
import com.example.data.local.CommuteLogEntity
import com.example.data.local.PocketTaxonomy
import com.example.ui.PocketUiState
import com.example.ui.components.FitAmount
import com.example.ui.components.PocketCard
import com.example.ui.components.PocketFooterControls
import com.example.ui.components.PocketHeroCard
import com.example.ui.components.PocketHeroHeaderRow
import com.example.ui.components.PocketHeroStatBlock
import com.example.ui.components.PocketIconWell
import com.example.ui.components.PocketSelectChip
import com.example.ui.components.SoftDeleteTwoStepModal
import com.example.ui.components.pocketIconForKey
import com.example.ui.theme.PocketMotionTokens
import com.example.ui.theme.PocketThemeTokens
import com.example.ui.theme.formatTakaAnnotated
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class TransitModeTile(
    val mode: String,
    val iconKey: String,
    val accentKey: String
)

@Composable
private fun resolveTransitAccentColor(accentKey: String): Color {
    val ext = PocketThemeTokens.extended
    return when (accentKey) {
        "income" -> ext.income
        "primary" -> ext.primary
        "transfer" -> ext.transfer
        "debt" -> ext.debt
        "violet" -> ext.transitViolet
        "expense" -> ext.expense
        else -> ext.text3
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommuteHubScreen(
    state: PocketUiState,
    onLogTrip: (mode: String, fare: Double, routeNote: String, iconKey: String, walletId: String) -> Unit,
    onChangeCommuteMonth: (Int) -> Unit,
    onSelectCommuteDay: (Int?) -> Unit,
    onEditCommuteLog: (CommuteLogEntity) -> Unit,
    onConfirmSoftDeleteCommute: (CommuteLogEntity) -> Unit,
    onOpenVoiceCopilot: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuickSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings
    val masked = state.preferences.isPrivacyMasked
    val isAiActive = state.preferences.isAiActiveAndReady

    val transitModes = remember {
        listOf(
            TransitModeTile("Rickshaw", "pedal_bike", "income"),
            TransitModeTile("Bus", "directions_bus", "primary"),
            TransitModeTile("Metro", "train", "transfer"),
            TransitModeTile("CNG / Auto", "local_taxi", "debt"),
            TransitModeTile("Leguna", "airport_shuttle", "violet"),
            TransitModeTile("Ride / Bike", "two_wheeler", "expense"),
            TransitModeTile("On Foot", "directions_walk", "neutral")
        )
    }

    val quickRoutes = remember {
        listOf("Office commute", "Return trip home", "Metro connect", "Campus / Class")
    }

    val quickFarePresets = remember { listOf(10, 20, 30, 40, 50, 60, 100) }
    val lastFares = state.preferences.lastTransportFares
    fun formatFareText(amount: Double): String {
        if (amount <= 0.0) return ""
        val asInt = amount.toInt()
        return if (kotlin.math.abs(amount - asInt.toDouble()) < 0.005) asInt.toString() else amount.toString()
    }

    var selectedPreset by remember { mutableStateOf(transitModes.first()) }
    var selectedWalletId by remember { mutableStateOf(state.preferences.lastTransportWalletId) }
    var fareText by remember {
        mutableStateOf(formatFareText(lastFares[transitModes.first().mode] ?: 0.0))
    }
    var showCustomFare by remember {
        val initial = lastFares[transitModes.first().mode]
        mutableStateOf(initial != null && initial > 0.0 && initial.toInt() !in quickFarePresets)
    }
    var routeNote by remember { mutableStateOf("") }
    var pendingSoftDeleteLog by remember { mutableStateOf<CommuteLogEntity?>(null) }
    val fareFocusRequester = remember { FocusRequester() }
    val quickFareRowState = rememberLazyListState()

    LaunchedEffect(state.preferences.lastTransportWalletId) {
        selectedWalletId = state.preferences.lastTransportWalletId
    }

    val transportSummary = remember(
        state.transactions,
        state.commuteLogs,
        state.commuteYear,
        state.commuteMonthIndex,
        masked
    ) {
        PocketLedgerCalculator.computeTransportMonthSummary(
            transactions = state.transactions,
            commuteLogs = state.commuteLogs,
            year = state.commuteYear,
            monthIndex = state.commuteMonthIndex,
            masked = masked
        )
    }
    val monthYearLabel = transportSummary.monthYearLabel
    val shortMonthLabel = transportSummary.shortMonthLabel
    val daysInMonth = transportSummary.daysInMonth
    val startOffset = transportSummary.startDayOffset
    val monthLogs = transportSummary.monthLogs
    val totalMonthlySpend = transportSummary.totalMonthlySpend
    val tripCount = transportSummary.tripCount
    val avgFare = transportSummary.avgFare
    val spendByDay = transportSummary.spendByDay
    val peakDayText = transportSummary.peakDayText
    val modalBreakdown = transportSummary.modalBreakdown
    val fareBrackets = transportSummary.fareBrackets

    val displayedLogs = remember(monthLogs, state.selectedCommuteDay) {
        val dayFilter = state.selectedCommuteDay
        if (dayFilter == null) monthLogs
        else {
            val cal = Calendar.getInstance(PocketLedgerCalculator.DHAKA_TIME_ZONE)
            monthLogs.filter {
                cal.timeInMillis = it.timestampMillis
                cal.get(Calendar.DAY_OF_MONTH) == dayFilter
            }
        }
    }

    pendingSoftDeleteLog?.let { targetLog ->
        SoftDeleteTwoStepModal(
            itemLabel = "${targetLog.mode} (${BdtFormatter.formatWhole(targetLog.fare)})",
            impactNote = "The trip will be moved to Trash Bin and can be recovered anytime from Settings.",
            onDismiss = { pendingSoftDeleteLog = null },
            onConfirmed = {
                pendingSoftDeleteLog = null
                onConfirmSoftDeleteCommute(targetLog)
            }
        )
    }

    val stickyBarBottomOffset = if (layout.useNavigationRail) 0.dp else 90.dp
    val listBottomPadding = layout.dockBottomClearance + 124.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ext.bg),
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
                bottom = listBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(layout.sectionSpacing)
        ) {
            // 1. Monthly Switcher (< Dec 2026 >)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (str.isBangla) str.transportHubEyebrow else str.transportHubEyebrow.uppercase(Locale.US),
                            style = type.eyebrow,
                            color = ext.text3
                        )
                        Text(
                            text = str.monthlyTransportAnalytics,
                            style = type.titleLg,
                            color = ext.text
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = ext.surface,
                        border = BorderStroke(1.dp, ext.outline)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                                    .clip(CircleShape)
                                    .clickable { onChangeCommuteMonth(-1) }
                                    .testTag("commute_prev_month"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous month",
                                    tint = ext.text2,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = monthYearLabel,
                                style = type.label,
                                color = ext.text,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                                    .clip(CircleShape)
                                    .clickable { onChangeCommuteMonth(1) }
                                    .testTag("commute_next_month"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next month",
                                    tint = ext.text2,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Unified Monthly Commute KPI Hero Card (§6.3 + Phase B)
            item {
                PocketHeroCard(isSavings = false) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        val heroEyebrow = if (str.isBangla) {
                            "$monthYearLabel ${str.transportSpendSuffix}"
                        } else {
                            "${monthYearLabel.uppercase(Locale.US)} ${str.transportSpendSuffix}"
                        }
                        PocketHeroHeaderRow(
                            eyebrow = heroEyebrow,
                            leadingIcon = Icons.Rounded.Commute,
                            badgeContent = if (isAiActive) {
                                {
                                    Surface(
                                        shape = CircleShape,
                                        color = ext.heroGlass,
                                        border = BorderStroke(1.dp, ext.heroGlassBorder),
                                        modifier = Modifier
                                            .sizeIn(minHeight = 36.dp)
                                            .clip(CircleShape)
                                            .clickable(onClick = onOpenVoiceCopilot)
                                            .testTag("commute_voice_log_pill")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Mic,
                                                contentDescription = str.voiceLog,
                                                tint = ext.onHero,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = str.voiceLog,
                                                style = type.caption,
                                                color = ext.onHero,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            } else null
                        )

                        FitAmount(
                            amount = totalMonthlySpend,
                            masked = masked,
                            isBangla = str.isBangla,
                            color = ext.onHero,
                            testTag = "commute_monthly_total"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PocketHeroStatBlock(
                                label = if (str.isBangla) "ট্রিপ" else "Trips",
                                value = "$tripCount",
                                isTakaValue = false,
                                modifier = Modifier.weight(0.72f)
                            )
                            PocketHeroStatBlock(
                                label = if (str.isBangla) "গড় ভাড়া" else "Avg Fare",
                                value = BdtFormatter.formatWhole(avgFare, masked),
                                isTakaValue = true,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(layout.rMd),
                                color = ext.heroGlass,
                                border = BorderStroke(1.dp, ext.heroGlassBorder),
                                modifier = Modifier.weight(1.28f)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (str.isBangla) "সর্বোচ্চ দিন" else "Peak Day",
                                        style = type.caption,
                                        color = ext.onHero2,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = formatTakaAnnotated(peakDayText, FontWeight.Bold),
                                        style = type.label.copy(fontWeight = FontWeight.Bold),
                                        color = ext.onHero,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. 1-Tap Dhaka Transit Logger (Phase C: Uniform 72dp 2-col grid + full-span 7th tile + snapping quick fares)
            item {
                val selectMode: (TransitModeTile) -> Unit = { preset ->
                    selectedPreset = preset
                    val remembered = lastFares[preset.mode]
                    if (remembered != null && remembered > 0.0) {
                        fareText = formatFareText(remembered)
                        showCustomFare = (remembered.toInt().toDouble() != remembered || remembered.toInt() !in quickFarePresets)
                    } else if (preset.mode == "On Foot") {
                        fareText = ""
                        showCustomFare = false
                    }
                }

                PocketCard(cornerRadius = layout.rLg) {
                    Text(
                        text = if (str.isBangla) str.oneTapTransportLogger else str.oneTapTransportLogger.uppercase(Locale.US),
                        style = type.eyebrow,
                        color = ext.primary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = str.selectVehicleFareWallet,
                        style = type.titleLg,
                        color = ext.text
                    )
                    Spacer(Modifier.height(layout.sp12))

                    // 2-column grid of exact 72dp tiles; 7th tile ("On Foot") spans both columns
                    val pairedModes = transitModes.take(6).chunked(2)
                    val seventhMode = transitModes.drop(6).firstOrNull()
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        pairedModes.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { preset ->
                                    TransportVehicleTile(
                                        preset = preset,
                                        selected = selectedPreset.mode == preset.mode,
                                        displayLabel = str.displayTransportMode(preset.mode),
                                        accentColor = resolveTransitAccentColor(preset.accentKey),
                                        onClick = { selectMode(preset) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        if (seventhMode != null) {
                            TransportVehicleTile(
                                preset = seventhMode,
                                selected = selectedPreset.mode == seventhMode.mode,
                                displayLabel = str.displayTransportMode(seventhMode.mode),
                                accentColor = resolveTransitAccentColor(seventhMode.accentKey),
                                onClick = { selectMode(seventhMode) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Spacer(Modifier.height(layout.sp16))
                    Text(
                        text = if (str.isBangla) "দ্রুত ভাড়া (৳)" else "QUICK FARE (৳)",
                        style = type.eyebrow,
                        color = ext.text3
                    )
                    Spacer(Modifier.height(layout.sp8))

                    // Horizontal snapping LazyRow of 40dp fare pills + Custom trigger
                    LazyRow(
                        state = quickFareRowState,
                        flingBehavior = rememberSnapFlingBehavior(lazyListState = quickFareRowState),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("commute_quick_fare_row")
                    ) {
                        items(quickFarePresets) { presetFare ->
                            val isSelFare = !showCustomFare && fareText == presetFare.toString()
                            Surface(
                                shape = CircleShape,
                                color = if (isSelFare) ext.primaryContainer else ext.surface2,
                                border = if (isSelFare) BorderStroke(1.5.dp, ext.primary) else BorderStroke(1.dp, ext.outlineStrong),
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        fareText = presetFare.toString()
                                        showCustomFare = false
                                    }
                                    .testTag("commute_quick_fare_$presetFare")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = formatTakaAnnotated("৳$presetFare", FontWeight.SemiBold),
                                        style = type.label,
                                        color = if (isSelFare) ext.onPrimaryContainer else ext.text,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        item {
                            val isCustomSelected = showCustomFare ||
                                (fareText.isNotBlank() && fareText.toIntOrNull() !in quickFarePresets)
                            Surface(
                                shape = CircleShape,
                                color = if (isCustomSelected) ext.primaryContainer else ext.surface2,
                                border = if (isCustomSelected) BorderStroke(1.5.dp, ext.primary) else BorderStroke(1.dp, ext.outlineStrong),
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        showCustomFare = !showCustomFare
                                    }
                                    .testTag("commute_quick_fare_custom")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = if (isCustomSelected) ext.onPrimaryContainer else ext.text2,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (str.isBangla) "কাস্টম" else "Custom",
                                        style = type.label,
                                        color = if (isCustomSelected) ext.onPrimaryContainer else ext.text,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showCustomFare) {
                        LaunchedEffect(Unit) {
                            runCatching { fareFocusRequester.requestFocus() }
                        }
                        Column {
                            Spacer(Modifier.height(layout.sp12))
                            OutlinedTextField(
                                value = fareText,
                                onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) fareText = it },
                                label = { Text(if (str.isBangla) "কাস্টম ভাড়া (৳)" else "Custom Fare (৳)", style = type.caption) },
                                prefix = { Text(formatTakaAnnotated("৳ ", FontWeight.Bold), style = type.title) },
                                textStyle = type.title,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(layout.rMd),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = ext.outlineStrong,
                                    focusedBorderColor = ext.focusRing,
                                    unfocusedContainerColor = ext.surface2,
                                    focusedContainerColor = ext.surface
                                ),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(fareFocusRequester)
                                    .testTag("commute_fare_input")
                            )
                        }
                    }

                    Spacer(Modifier.height(layout.sp12))
                    OutlinedTextField(
                        value = routeNote,
                        onValueChange = { routeNote = it },
                        label = { Text(if (str.isBangla) "রুট নোট (ঐচ্ছিক)" else "Route Note (Optional)", style = type.caption) },
                        placeholder = { Text("e.g. Mirpur → Farmgate", style = type.bodySm, color = ext.text3) },
                        shape = RoundedCornerShape(layout.rMd),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = ext.outlineStrong,
                            focusedBorderColor = ext.focusRing,
                            unfocusedContainerColor = ext.surface2,
                            focusedContainerColor = ext.surface
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("commute_route_input")
                    )

                    Spacer(Modifier.height(layout.sp12))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickRoutes.forEach { tag ->
                            PocketSelectChip(
                                label = tag,
                                selected = routeNote.equals(tag, ignoreCase = true),
                                onClick = { routeNote = tag }
                            )
                        }
                    }

                    Spacer(Modifier.height(layout.sp16))
                    Text(
                        text = if (str.isBangla) "ওয়ালেট নির্বাচন (৬টি অ্যাকাউন্ট)" else "PAID VIA WALLET (6 ACCOUNTS)",
                        style = type.eyebrow,
                        color = ext.text3
                    )
                    Spacer(Modifier.height(layout.sp8))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PocketTaxonomy.walletIds.forEach { wId ->
                            PocketSelectChip(
                                label = str.displayWallet(PocketTaxonomy.walletNameForId(wId)),
                                selected = selectedWalletId == wId,
                                onClick = { selectedWalletId = wId },
                                modifier = Modifier.testTag("commute_wallet_$wId")
                            )
                        }
                    }
                }
            }

            // 4. Modal Spend Share Card (Monthly)
            item {
                PocketCard(cornerRadius = layout.rLg, modifier = Modifier.testTag("commute_modal_share_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("MODAL SPEND SHARE", style = type.eyebrow, color = ext.text3)
                            Text("$monthYearLabel Breakdown", style = type.titleLg, color = ext.text)
                        }
                        val topMode = modalBreakdown.firstOrNull()
                        if (topMode != null && topMode.totalSpend > 0.0) {
                            Surface(
                                shape = CircleShape,
                                color = ext.warningContainer,
                                border = BorderStroke(1.dp, ext.warningBorder)
                            ) {
                                Text(
                                    text = "#1 ${topMode.mode}",
                                    style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                    color = ext.onWarning,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(layout.sp12))
                    if (modalBreakdown.isEmpty() || totalMonthlySpend <= 0.0) {
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No paid commute trips in $monthYearLabel yet. Log trips above to see mode share.",
                                style = type.bodySm,
                                color = ext.text3,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        val paidModes = modalBreakdown.filter { it.totalSpend > 0.0 }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(ext.surface2),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            paidModes.forEach { item ->
                                val w = (item.totalSpend / totalMonthlySpend).toFloat().coerceAtLeast(0.04f)
                                Box(
                                    modifier = Modifier
                                        .weight(w)
                                        .fillMaxSize()
                                        .background(resolveTransitAccentColor(item.accentKey))
                                )
                            }
                        }

                        Spacer(Modifier.height(layout.sp12))

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            modalBreakdown.forEachIndexed { idx, item ->
                                val mode = item.mode
                                val spend = item.totalSpend
                                val count = item.rideCount
                                val accentKey = item.accentKey
                                val sharePct = if (totalMonthlySpend > 0.0) ((spend / totalMonthlySpend) * 100).toInt() else 0
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(resolveTransitAccentColor(accentKey))
                                        )
                                        Text(
                                            text = str.displayTransportMode(mode),
                                            style = type.title.copy(fontWeight = FontWeight.SemiBold),
                                            color = ext.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (idx == 0 && spend > 0.0) {
                                            Surface(shape = CircleShape, color = ext.incomeContainer) {
                                                Text(
                                                    text = "Top",
                                                    style = type.caption.copy(fontWeight = FontWeight.Bold),
                                                    color = ext.income,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "$count ${if (count == 1) "ride" else "rides"} • $sharePct%",
                                            style = type.caption,
                                            color = ext.text3
                                        )
                                        Text(
                                            text = formatTakaAnnotated(BdtFormatter.formatWhole(spend, masked), FontWeight.Bold),
                                            style = type.label.copy(fontWeight = FontWeight.Bold),
                                            color = ext.text
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. 2x2 Fare Bracket Frequency Card
            item {
                PocketCard(cornerRadius = layout.rLg, modifier = Modifier.testTag("commute_fare_brackets_card")) {
                    Text("FARE BRACKET FREQUENCY", style = type.eyebrow, color = ext.text3)
                    Spacer(Modifier.height(2.dp))
                    Text("$monthYearLabel Ride Cost Tiers", style = type.titleLg, color = ext.text)
                    Spacer(Modifier.height(layout.sp12))

                    val bracketRows = fareBrackets.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        bracketRows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { stat ->
                                    Surface(
                                        shape = RoundedCornerShape(layout.rMd),
                                        color = ext.surface2,
                                        border = BorderStroke(1.dp, ext.outline),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = formatTakaAnnotated(stat.label, FontWeight.SemiBold),
                                                    style = type.label.copy(fontWeight = FontWeight.SemiBold),
                                                    color = ext.text,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (stat.rideCount > 0) ext.primaryContainer else ext.surface
                                                ) {
                                                    Text(
                                                        text = "${stat.rideCount}x",
                                                        style = type.caption.copy(fontWeight = FontWeight.Bold),
                                                        color = if (stat.rideCount > 0) ext.onPrimaryContainer else ext.text3,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = formatTakaAnnotated(BdtFormatter.formatWhole(stat.totalSpend, masked), FontWeight.Bold),
                                                style = type.amountMd,
                                                color = if (stat.totalSpend > 0.0) ext.primary else ext.text3,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${stat.sharePct}% of paid rides",
                                                style = type.caption,
                                                color = ext.text3,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Interactive Monthly Commute Heatmap
            item {
                val totalCells = startOffset + daysInMonth
                val rowCount = (totalCells + 6) / 7
                val maxDaySpend = (spendByDay.values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)

                PocketCard(cornerRadius = layout.rLg, modifier = Modifier.testTag("commute_heatmap_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("MONTHLY HEATMAP", style = type.eyebrow, color = ext.text3)
                            Text("$monthYearLabel Daily Intensity", style = type.titleLg, color = ext.text)
                        }
                        Text(
                            text = "${spendByDay.size} active days",
                            style = type.label,
                            color = ext.primary
                        )
                    }

                    Spacer(Modifier.height(layout.sp12))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                            Text(
                                text = d,
                                style = type.caption,
                                color = ext.text3,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (week in 0 until rowCount) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                for (dow in 0 until 7) {
                                    val day = week * 7 + dow - startOffset + 1
                                    if (day in 1..daysInMonth) {
                                        val spend = spendByDay[day] ?: 0.0
                                        val ratio = (spend / maxDaySpend).toFloat().coerceIn(0f, 1f)
                                        val isSelected = state.selectedCommuteDay == day
                                        val cellColor = when {
                                            isSelected -> ext.primaryContainer
                                            spend <= 0.0 -> ext.surface2
                                            ratio < 0.35f -> ext.primary.copy(alpha = 0.22f)
                                            ratio < 0.7f -> ext.primary.copy(alpha = 0.56f)
                                            else -> ext.primary
                                        }
                                        val textColor = when {
                                            isSelected -> ext.onPrimaryContainer
                                            ratio >= 0.7f && spend > 0.0 -> ext.onPrimary
                                            spend > 0.0 -> ext.text
                                            else -> ext.text3
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(layout.rSm),
                                            color = cellColor,
                                            border = if (isSelected) BorderStroke(1.5.dp, ext.primary) else null,
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1.05f)
                                                .clip(RoundedCornerShape(layout.rSm))
                                                .clickable { onSelectCommuteDay(day) }
                                                .testTag("commute_heatmap_day_$day")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "$day",
                                                    style = type.caption.copy(
                                                        fontWeight = if (isSelected || spend > 0.0) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = textColor
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    if (state.selectedCommuteDay != null) {
                        val selDay = state.selectedCommuteDay
                        val selSpend = spendByDay[selDay] ?: 0.0
                        Spacer(Modifier.height(layout.sp12))
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.primaryContainer,
                            border = BorderStroke(1.dp, ext.primary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatTakaAnnotated(
                                        "Filtered: $selDay $shortMonthLabel • ${displayedLogs.size} trips (${BdtFormatter.formatWhole(selSpend, masked)})",
                                        FontWeight.SemiBold
                                    ),
                                    style = type.label,
                                    color = ext.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = ext.surface,
                                    modifier = Modifier
                                        .sizeIn(minHeight = 36.dp)
                                        .clip(CircleShape)
                                        .clickable { onSelectCommuteDay(null) }
                                        .testTag("commute_clear_day_filter")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear day filter",
                                            tint = ext.text,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("All", style = type.caption, color = ext.text)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Commute Logs List
            item {
                PocketCard(cornerRadius = layout.rLg) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (state.selectedCommuteDay != null) {
                                    "TRIPS ON ${state.selectedCommuteDay} ${shortMonthLabel.uppercase(Locale.US)} (${displayedLogs.size})"
                                } else {
                                    "${monthYearLabel.uppercase(Locale.US)} TRIPS (${displayedLogs.size})"
                                },
                                style = type.eyebrow,
                                color = ext.text3
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Tap any trip to edit",
                                style = type.caption,
                                color = ext.text3
                            )
                        }
                    }

                    Spacer(Modifier.height(layout.sp12))
                    if (displayedLogs.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(layout.rMd),
                            color = ext.surface2,
                            border = BorderStroke(1.dp, ext.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No commute trips found for this view. Tap any transit tile above to log a trip.",
                                style = type.bodySm,
                                color = ext.text3,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            displayedLogs.forEach { log ->
                                val modeAccentKey = transitModes.firstOrNull {
                                    it.mode.equals(log.mode, ignoreCase = true)
                                }?.accentKey ?: "primary"
                                val modeAccent = resolveTransitAccentColor(modeAccentKey)

                                Surface(
                                    shape = RoundedCornerShape(layout.rMd),
                                    color = ext.surface2,
                                    border = BorderStroke(1.dp, ext.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sizeIn(minHeight = 64.dp)
                                        .clip(RoundedCornerShape(layout.rMd))
                                        .clickable { onEditCommuteLog(log) }
                                        .testTag("commute_log_card_${log.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PocketIconWell(
                                            icon = pocketIconForKey(log.iconKey),
                                            contentDescription = log.mode,
                                            tint = modeAccent,
                                            containerColor = modeAccent.copy(alpha = ext.walletContainerAlpha),
                                            size = 40.dp,
                                            iconSize = 20.dp,
                                            cornerRadius = layout.rMd
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = str.displayTransportMode(log.mode),
                                                style = type.title.copy(fontWeight = FontWeight.SemiBold),
                                                color = ext.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${log.routeNote} • ${log.walletName} • ${log.timeLabel}",
                                                style = type.caption,
                                                color = ext.text3,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = formatTakaAnnotated(
                                                if (log.fare > 0.0) "\u2212${BdtFormatter.formatWhole(log.fare, masked)}"
                                                else BdtFormatter.formatWhole(log.fare, masked),
                                                FontWeight.Bold
                                            ),
                                            style = type.label.copy(fontWeight = FontWeight.Bold),
                                            color = if (log.fare > 0.0) ext.expense else ext.income
                                        )
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                .clip(CircleShape)
                                                .clickable { pendingSoftDeleteLog = log }
                                                .testTag("commute_delete_${log.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Move commute trip to Trash Bin",
                                                tint = ext.text3,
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

            item {
                PocketFooterControls(
                    onOpenSettings = onOpenSettings,
                    onOpenQuickSettings = onOpenQuickSettings
                )
            }
        }

        // Sticky docked CTA bar positioned cleanly above bottom nav dock / center FAB
        val fareVal = fareText.toDoubleOrNull() ?: 0.0
        val canSubmit = fareVal > 0.0 || selectedPreset.mode == "On Foot"
        val displayModeLabel = str.displayTransportMode(selectedPreset.mode)
        val displayWalletLabel = str.displayWallet(PocketTaxonomy.walletNameForId(selectedWalletId))
        val pendingSummary = when {
            selectedPreset.mode == "On Foot" && fareVal == 0.0 ->
                "$displayModeLabel • ৳0 • $displayWalletLabel"
            fareVal > 0.0 ->
                "$displayModeLabel • ${BdtFormatter.formatWhole(fareVal)} • $displayWalletLabel"
            str.isBangla -> "$displayModeLabel • ভাড়া নির্বাচন করুন • $displayWalletLabel"
            else -> "$displayModeLabel • Select fare • $displayWalletLabel"
        }

        Surface(
            color = ext.surface,
            tonalElevation = 0.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = layout.contentMaxWidth)
                .padding(bottom = stickyBarBottomOffset)
                .then(
                    if (!ext.isDark) {
                        Modifier.shadow(
                            elevation = 10.dp,
                            ambientColor = ext.shadowAmbient,
                            spotColor = ext.shadowSpot
                        )
                    } else Modifier
                )
                .testTag("commute_sticky_cta_bar")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 1.dp, color = ext.outline)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = layout.horizontalPadding, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatTakaAnnotated(pendingSummary, FontWeight.SemiBold),
                            style = type.label.copy(fontWeight = FontWeight.SemiBold),
                            color = if (canSubmit) ext.text else ext.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!canSubmit) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (str.isBangla) "ভাড়া দিন" else "Enter fare",
                                style = type.caption,
                                color = ext.debt,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (canSubmit) {
                                onLogTrip(
                                    selectedPreset.mode,
                                    fareVal,
                                    routeNote.trim().ifBlank { "${selectedPreset.mode} commute" },
                                    selectedPreset.iconKey,
                                    selectedWalletId
                                )
                                routeNote = ""
                            }
                        },
                        enabled = canSubmit,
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
                            .testTag("commute_log_trip_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (canSubmit) ext.onPrimary else ext.text3,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = formatTakaAnnotated(
                                when {
                                    selectedPreset.mode == "On Foot" && fareVal == 0.0 ->
                                        if (str.isBangla) "হেঁটে যাতায়াত যোগ করুন" else "Log On Foot Walk"
                                    fareVal <= 0.0 ->
                                        if (str.isBangla) "ভাড়া লিখুন বা নির্বাচন করুন" else "Select or Enter Fare to Log"
                                    str.isBangla -> "$displayModeLabel (৳${fareVal.toInt()}) সংরক্ষণ"
                                    else -> "Log $displayModeLabel (৳${fareVal.toInt()})"
                                },
                                FontWeight.Bold
                            ),
                            style = type.label.copy(fontWeight = FontWeight.Bold),
                            color = if (canSubmit) ext.onPrimary else ext.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransportVehicleTile(
    preset: TransitModeTile,
    selected: Boolean,
    displayLabel: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    val tileBg by animateColorAsState(
        targetValue = if (selected) ext.primaryContainer else ext.surface,
        animationSpec = tween(PocketMotionTokens.SELECTION_MS),
        label = "mode_bg"
    )
    val tileBorder by animateColorAsState(
        targetValue = if (selected) ext.primary else ext.outlineStrong,
        animationSpec = tween(PocketMotionTokens.SELECTION_MS),
        label = "mode_border"
    )

    Surface(
        shape = RoundedCornerShape(layout.rLg),
        color = tileBg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, tileBorder),
        modifier = modifier
            .height(72.dp)
            .clip(RoundedCornerShape(layout.rLg))
            .clickable(onClick = onClick)
            .testTag("commute_mode_${preset.mode.lowercase(Locale.US).replace(" ", "_").replace("/", "")}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PocketIconWell(
                    icon = pocketIconForKey(preset.iconKey),
                    contentDescription = preset.mode,
                    tint = accentColor,
                    containerColor = accentColor.copy(alpha = ext.walletContainerAlpha),
                    size = 40.dp,
                    iconSize = 21.dp,
                    cornerRadius = layout.rMd
                )
                Text(
                    text = displayLabel,
                    style = type.title,
                    color = if (selected) ext.onPrimaryContainer else ext.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(ext.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = ext.onPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}
