package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Commute
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AirportShuttle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Commute
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Diversity1
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PedalBike
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BdtFormatter
import com.example.ui.theme.BrandEmblemBadgeEnd
import com.example.ui.theme.BrandEmblemBadgeStart
import com.example.ui.theme.BrandEmblemDotEnd
import com.example.ui.theme.BrandEmblemDotStart
import com.example.ui.theme.BrandEmblemEnd
import com.example.ui.theme.BrandEmblemFlapEnd
import com.example.ui.theme.BrandEmblemFlapStart
import com.example.ui.theme.BrandEmblemMid
import com.example.ui.theme.BrandEmblemStart
import com.example.ui.theme.HindSiliguriFamily
import com.example.ui.theme.PocketMotionTokens
import com.example.ui.theme.PocketThemeTokens
import com.example.ui.theme.formatTakaAnnotated

object Routes {
    const val DASHBOARD = "dashboard"
    const val LEDGER = "ledger"
    const val AI_DASHBOARD = "ai_dashboard"
    const val AI_COPILOT = "ai_copilot"
    const val VAULT = "vault"
    const val COMMUTE = "commute"
    const val ANALYTICS = "analytics"
    const val SETTINGS = "settings"
}

/**
 * Standardized Material Icons Rounded mapper for all 6 wallets, categories, and 7 transit modes.
 */
fun pocketIconForKey(key: String): ImageVector = when (key.lowercase()) {
    "payments" -> Icons.Rounded.Payments
    "smartphone" -> Icons.Rounded.Smartphone
    "wallet", "account_balance_wallet" -> Icons.Rounded.AccountBalanceWallet
    "bank", "account_balance" -> Icons.Rounded.AccountBalance
    "savings" -> Icons.Rounded.Savings
    "credit_card" -> Icons.Rounded.CreditCard
    "directions_car" -> Icons.Rounded.DirectionsCar
    "shopping_cart" -> Icons.Rounded.ShoppingCart
    "shopping_basket" -> Icons.Rounded.ShoppingBasket
    "shopping_bag" -> Icons.Rounded.ShoppingBag
    "train" -> Icons.Rounded.Train
    "local_cafe" -> Icons.Rounded.LocalCafe
    "work" -> Icons.Rounded.Work
    "bolt" -> Icons.Rounded.Bolt
    "home" -> Icons.Rounded.Home
    "medical_services" -> Icons.Rounded.MedicalServices
    "restaurant" -> Icons.Rounded.Restaurant
    "directions_bus" -> Icons.Rounded.DirectionsBus
    "airport_shuttle" -> Icons.Rounded.AirportShuttle
    "person_add" -> Icons.Rounded.PersonAdd
    "person" -> Icons.Rounded.Person
    "pedal_bike" -> Icons.Rounded.PedalBike
    "local_taxi" -> Icons.Rounded.LocalTaxi
    "two_wheeler" -> Icons.Rounded.TwoWheeler
    "directions_walk" -> Icons.Rounded.DirectionsWalk
    "trending_up" -> Icons.AutoMirrored.Rounded.TrendingUp
    "devices" -> Icons.Rounded.Devices
    "school" -> Icons.Rounded.School
    "card_giftcard" -> Icons.Rounded.CardGiftcard
    "family_restroom" -> Icons.Rounded.FamilyRestroom
    "diversity_1" -> Icons.Rounded.Diversity1
    "laptop_mac" -> Icons.Rounded.LaptopMac
    "storefront" -> Icons.Rounded.Storefront
    "replay" -> Icons.Rounded.Replay
    "swap_horiz" -> Icons.Rounded.SwapHoriz
    else -> Icons.Rounded.ReceiptLong
}

/**
 * §3.3 Wallet identity colors — used strictly for icons and progress bars, never for text.
 */
@Composable
fun walletAccentColor(accentType: String): Color {
    val ext = PocketThemeTokens.extended
    return when (accentType.lowercase()) {
        "positive", "cash" -> ext.walletCash
        "negative", "bkash" -> ext.walletBkash
        "tertiary", "nagad" -> ext.walletNagad
        "savings" -> ext.walletSavings
        "others" -> ext.walletOthers
        else -> ext.walletBank
    }
}

/**
 * §3.3 Wallet icon container tint — 14% opacity in light mode, 22% in dark mode.
 */
@Composable
fun walletContainerColor(accentType: String): Color {
    val ext = PocketThemeTokens.extended
    return walletAccentColor(accentType).copy(alpha = ext.walletContainerAlpha)
}

/**
 * Geometric folded-pocket 'P' + '৳' mark driven purely by Color.kt tokens.
 */
@Composable
fun PocketBrandLogo(
    size: Dp = 36.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(listOf(BrandEmblemStart, BrandEmblemMid, BrandEmblemEnd))
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = this.size.minDimension
            fun x(v: Float) = s * (v / 108f)
            fun y(v: Float) = s * (v / 108f)

            val pOuter = Path().apply {
                moveTo(x(22f), y(21f))
                cubicTo(x(22f), y(17.5f), x(24.8f), y(15f), x(28.5f), y(15f))
                lineTo(x(54f), y(15f))
                cubicTo(x(70f), y(15f), x(80f), y(24.5f), x(80f), y(39.5f))
                cubicTo(x(80f), y(54.5f), x(70f), y(64f), x(54f), y(64f))
                lineTo(x(37.5f), y(64f))
                lineTo(x(37.5f), y(86f))
                cubicTo(x(37.5f), y(89.5f), x(34.8f), y(92f), x(31f), y(92f))
                lineTo(x(27.5f), y(92f))
                cubicTo(x(24.2f), y(92f), x(22f), y(89.5f), x(22f), y(86f))
                close()
            }
            drawPath(path = pOuter, color = ext.onHero)

            val pInner = Path().apply {
                moveTo(x(37.5f), y(28f))
                lineTo(x(52.5f), y(28f))
                cubicTo(x(60.5f), y(28f), x(65.5f), y(32.5f), x(65.5f), y(39.5f))
                cubicTo(x(65.5f), y(46.5f), x(60.5f), y(51f), x(52.5f), y(51f))
                lineTo(x(37.5f), y(51f))
                close()
            }
            drawPath(path = pInner, color = BrandEmblemMid)

            val flap = Path().apply {
                moveTo(x(48f), y(15f))
                lineTo(x(74f), y(15f))
                lineTo(x(79.8f), y(32f))
                close()
            }
            drawPath(
                path = flap,
                brush = Brush.linearGradient(
                    colors = listOf(BrandEmblemFlapStart, BrandEmblemFlapEnd),
                    start = Offset(x(48f), y(15f)),
                    end = Offset(x(80f), y(33f))
                )
            )

            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(BrandEmblemDotStart, BrandEmblemDotEnd),
                    start = Offset(x(48f), y(34f)),
                    end = Offset(x(58f), y(44f))
                ),
                radius = s * 0.056f,
                center = Offset(x(52.5f), y(39.5f))
            )

            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(BrandEmblemBadgeStart, BrandEmblemBadgeEnd),
                    start = Offset(x(58f), y(60f)),
                    end = Offset(x(92f), y(94f))
                ),
                radius = s * 0.165f,
                center = Offset(x(75f), y(77f))
            )

            val takaPath = Path().apply {
                moveTo(x(68.2f), y(68.8f))
                cubicTo(x(70.8f), y(66.8f), x(73.2f), y(68f), x(73.2f), y(71f))
                lineTo(x(73.2f), y(81.5f))
                cubicTo(x(73.2f), y(84.4f), x(75.5f), y(86f), x(78.5f), y(85.6f))
                cubicTo(x(81.3f), y(85.2f), x(82.8f), y(83f), x(82.4f), y(80.5f))
                cubicTo(x(82.1f), y(78.3f), x(80.3f), y(77.5f), x(78.4f), y(78.7f))
            }
            drawPath(
                path = takaPath,
                color = ext.onHero,
                style = Stroke(width = s * 0.032f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawLine(
                color = BrandEmblemDotEnd,
                start = Offset(x(68.2f), y(75.2f)),
                end = Offset(x(81.8f), y(75.2f)),
                strokeWidth = s * 0.028f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun PocketIconWell(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color,
    containerColor: Color,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = PocketThemeTokens.layout.rMd
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * §6.5 Standard Card: surface bg, 1dp outline border, r-lg (16dp) radius,
 * padding 16dp, light-only subtle elevation (3dp light / 0dp dark).
 */
@Composable
fun PocketCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = PocketThemeTokens.layout.rLg,
    containerColor: Color = PocketThemeTokens.extended.surface,
    borderColor: Color = PocketThemeTokens.extended.outline,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(PocketThemeTokens.layout.cardPadding),
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = PocketThemeTokens.extended
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .then(
                if (ext.cardShadowElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = ext.cardShadowElevation,
                        shape = shape,
                        ambientColor = ext.shadowAmbient,
                        spotColor = ext.shadowSpot
                    )
                } else Modifier
            )
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

/**
 * §6.3 Unified Hero Card — 1 pattern, 2 gradient variants (primary or savings).
 * Radius 24dp, padding 20dp, 1dp heroGlassBorder, single subtle top-right radial glow <= 11% white.
 */
@Composable
fun PocketHeroCard(
    isSavings: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val shape = RoundedCornerShape(layout.rXl)
    val startColor = if (isSavings) ext.heroSavingsStart else ext.heroPrimaryStart
    val endColor = if (isSavings) ext.heroSavingsEnd else ext.heroPrimaryEnd

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!ext.isDark) {
                    Modifier.shadow(
                        elevation = 12.dp,
                        shape = shape,
                        ambientColor = ext.shadowAmbient,
                        spotColor = ext.shadowSpot
                    )
                } else Modifier
            )
            .clip(shape),
        shape = shape,
        color = startColor,
        border = BorderStroke(1.dp, ext.heroGlassBorder),
        shadowElevation = 0.dp
    ) {
        val midColor = lerp(startColor, endColor, 0.52f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(startColor, midColor, endColor),
                        start = Offset.Zero,
                        end = Offset(1000f, 750f)
                    )
                )
                .drawBehind {
                    val accentCenter = Offset(size.width * 0.90f, size.height * 0.14f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ext.onHero.copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            center = accentCenter,
                            radius = size.minDimension * 0.72f
                        ),
                        radius = size.minDimension * 0.72f,
                        center = accentCenter
                    )
                    drawCircle(
                        color = ext.onHero.copy(alpha = 0.08f),
                        radius = size.minDimension * 0.42f,
                        center = accentCenter,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    drawCircle(
                        color = ext.onHero.copy(alpha = 0.05f),
                        radius = size.minDimension * 0.64f,
                        center = accentCenter,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                .padding(layout.heroPadding),
            content = content
        )
    }
}

/**
 * Shared responsive Hero eyebrow header.
 * Never truncates with ellipsis (allows up to 2 lines); drops badge to its own row when width < 340dp.
 */
@Composable
fun PocketHeroHeaderRow(
    eyebrow: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    badgeContent: (@Composable () -> Unit)? = null
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val stackBadge = badgeContent != null && maxWidth < 340.dp
        if (stackBadge) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = ext.onHero2,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = eyebrow,
                        style = type.eyebrow,
                        color = ext.onHero2,
                        maxLines = 2,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.weight(1f)
                    )
                }
                badgeContent?.invoke()
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = ext.onHero2,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = eyebrow,
                        style = type.eyebrow,
                        color = ext.onHero2,
                        maxLines = 2,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (badgeContent != null) {
                    Spacer(Modifier.width(8.dp))
                    badgeContent()
                }
            }
        }
    }
}

/**
 * Shared single-line FitAmount display for all Hero cards.
 * - Single-line always (`maxLines = 1, softWrap = false`), never ellipsizes.
 * - Starts at 40sp, steps down in 1sp increments to 28sp minimum to fit container width.
 * - If still overflowing at 28sp, switches to South Asian compact format (L/Cr or লাখ/কোটি).
 * - Long-press reveals the full exact ৳ amount in a floating popup.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FitAmount(
    amount: Double,
    masked: Boolean,
    isBangla: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    style: TextStyle = PocketThemeTokens.type.display,
    signed: Boolean = false,
    testTag: String? = null
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val textMeasurer = rememberTextMeasurer()
    var showExactPopup by remember { mutableStateOf(false) }

    val exactText = remember(amount, masked, signed) {
        if (signed) BdtFormatter.formatSignedExact(amount, masked)
        else BdtFormatter.formatExact(amount, masked)
    }
    val compactText = remember(amount, masked, isBangla, signed) {
        BdtFormatter.formatCompactSouthAsian(
            amount = amount,
            isBangla = isBangla,
            masked = masked,
            signed = signed
        )
    }
    val weight = style.fontWeight ?: FontWeight.Bold
    val baseStyle = style.copy(fontFeatureSettings = "\"tnum\" 1, \"zero\" 0")

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .combinedClickable(
                role = Role.Button,
                onClick = { if (!masked && exactText != compactText) showExactPopup = true },
                onLongClick = { if (!masked) showExactPopup = true }
            )
    ) {
        val maxPx = constraints.maxWidth.toFloat()
        var chosenText = exactText
        var chosenSp = 28.sp

        if (maxPx > 0f && constraints.hasBoundedWidth) {
            val annotatedExact = formatTakaAnnotated(exactText, weight)
            var fittedExact = false
            for (spStep in 40 downTo 28) {
                val candidateStyle = baseStyle.copy(
                    fontSize = spStep.sp,
                    lineHeight = (spStep * 1.2f).sp
                )
                val result = textMeasurer.measure(
                    text = annotatedExact,
                    style = candidateStyle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
                if (result.size.width <= maxPx && !result.didOverflowWidth) {
                    chosenSp = spStep.sp
                    fittedExact = true
                    break
                }
            }
            if (!fittedExact) {
                chosenText = compactText
                val annotatedCompact = formatTakaAnnotated(compactText, weight)
                var fittedCompactSp = 24.sp
                for (spStep in 36 downTo 20) {
                    val candidateStyle = baseStyle.copy(
                        fontSize = spStep.sp,
                        lineHeight = (spStep * 1.2f).sp
                    )
                    val result = textMeasurer.measure(
                        text = annotatedCompact,
                        style = candidateStyle,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                    if (result.size.width <= maxPx && !result.didOverflowWidth) {
                        fittedCompactSp = spStep.sp
                        break
                    }
                }
                chosenSp = fittedCompactSp
            }
        } else {
            chosenSp = style.fontSize
        }

        Text(
            text = formatTakaAnnotated(chosenText, weight),
            style = baseStyle.copy(
                fontSize = chosenSp,
                lineHeight = (chosenSp.value * 1.2f).sp
            ),
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )

        DropdownMenu(
            expanded = showExactPopup,
            onDismissRequest = { showExactPopup = false },
            containerColor = ext.surface
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (isBangla) "সম্পূর্ণ পরিমাণ" else "EXACT AMOUNT",
                    style = type.eyebrow,
                    color = ext.text3
                )
                Text(
                    text = formatTakaAnnotated(exactText, FontWeight.Bold),
                    style = type.amountMd,
                    color = ext.text
                )
            }
        }
    }
}

/**
 * §6.3 Translucent metric well inside Hero cards.
 */
@Composable
fun PocketHeroStatBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isTakaValue: Boolean = true
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    Surface(
        shape = RoundedCornerShape(layout.rMd),
        color = ext.heroGlass,
        border = BorderStroke(1.dp, ext.heroGlassBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = type.caption,
                color = ext.onHero2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isTakaValue) {
                Text(
                    text = formatTakaAnnotated(value, FontWeight.Bold),
                    style = type.amountMd,
                    color = ext.onHero,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = value,
                    style = type.title,
                    color = ext.onHero,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * §6.3 Hero white-surface CTA button (same high-contrast surface in light & dark).
 */
@Composable
fun PocketHeroCtaButton(
    text: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type
    val layout = PocketThemeTokens.layout
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(layout.rLg),
        colors = ButtonDefaults.buttonColors(
            containerColor = ext.heroCtaBg,
            contentColor = ext.heroCtaText
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(minHeight = 52.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ext.heroCtaText,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = type.label.copy(fontWeight = FontWeight.Bold),
            color = ext.heroCtaText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * §6.2 Segmented Control: surface-2 track, CircleShape, 4dp padding,
 * selected pill filled with primary / onPrimary and 200ms color transition.
 */
@Composable
fun PocketSegmentedControl(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "seg"
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val type = PocketThemeTokens.type
    val compactText = options.size >= 5 || layout.isSmallPhone
    val pillMinHeight = if (layout.isSmallPhone) 40.dp else 44.dp

    Surface(
        shape = CircleShape,
        color = ext.surface2,
        border = BorderStroke(1.dp, ext.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            options.forEach { option ->
                val active = selected == option
                val bgColor by animateColorAsState(
                    targetValue = if (active) ext.primary else Color.Transparent,
                    animationSpec = tween(durationMillis = PocketMotionTokens.SELECTION_MS),
                    label = "seg_bg"
                )
                val fgColor by animateColorAsState(
                    targetValue = if (active) ext.onPrimary else ext.text2,
                    animationSpec = tween(durationMillis = PocketMotionTokens.SELECTION_MS),
                    label = "seg_fg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = pillMinHeight)
                        .clip(CircleShape)
                        .background(bgColor)
                        .clickable { onSelect(option) }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("${testTagPrefix}_${option.lowercase().replace(" ", "_")}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option,
                        style = if (compactText) {
                            type.caption.copy(fontWeight = FontWeight.SemiBold, letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified)
                        } else {
                            type.label
                        },
                        color = fgColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * §6.6 Select Chips (Tonal Selection — never solid navy, minimum height 40dp, CircleShape).
 */
@Composable
fun PocketSelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    selectedContainerColor: Color? = null,
    selectedBorderColor: Color? = null,
    selectedContentColor: Color? = null,
    showCheckOnSelect: Boolean = true
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type

    val targetBg = if (selected) (selectedContainerColor ?: ext.primaryContainer) else ext.surface
    val targetBorder = if (selected) (selectedBorderColor ?: ext.primary) else ext.outlineStrong
    val targetContent = if (selected) (selectedContentColor ?: ext.onPrimaryContainer) else ext.text2

    val bgColor by animateColorAsState(targetBg, tween(PocketMotionTokens.SELECTION_MS), label = "chip_bg")
    val borderColor by animateColorAsState(targetBorder, tween(PocketMotionTokens.SELECTION_MS), label = "chip_border")
    val contentColor by animateColorAsState(targetContent, tween(PocketMotionTokens.SELECTION_MS), label = "chip_fg")

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .sizeIn(minHeight = 40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected && leadingIcon == null && showCheckOnSelect) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            } else if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = type.label.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * §6.1 Sticky Top Header: 56dp height + status bar, 36dp emblem, "POCKET" title + status pill,
 * 40dp circular utility icon buttons (44dp touch target) with surface-2 bg and no heavy border.
 */
@Composable
fun PocketStickyHeader(
    subtitle: String = "Personal Ledger",
    displayName: String = "",
    isDarkTheme: Boolean,
    isBangla: Boolean = false,
    isPrivacyMasked: Boolean,
    isAiActive: Boolean,
    isDemoMode: Boolean = false,
    isAccountMenuOpen: Boolean,
    onToggleLanguage: () -> Unit = {},
    onTogglePrivacy: () -> Unit,
    onToggleTheme: () -> Unit,
    onAccountMenuDismiss: () -> Unit,
    onAccountMenuOpen: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuickSettings: () -> Unit
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings
    val type = PocketThemeTokens.type
    val cleanDisplayName = displayName.trim()
    val effectiveSubtitle = if (cleanDisplayName.isNotBlank() && (subtitle == "Personal Ledger" || subtitle == str.subHome)) {
        cleanDisplayName
    } else subtitle

    Surface(
        color = ext.bg,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = 56.dp)
                    .padding(horizontal = layout.horizontalPadding, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    PocketBrandLogo(
                        size = 36.dp,
                        cornerRadius = layout.rMd
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "POCKET",
                                style = type.title.copy(fontWeight = FontWeight.Bold),
                                color = ext.text,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (isDemoMode) {
                                Surface(
                                    shape = CircleShape,
                                    color = ext.warningContainer,
                                    border = BorderStroke(1.dp, ext.warningBorder),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = onOpenSettings)
                                        .testTag("header_demo_mode_pill")
                                ) {
                                    Text(
                                        text = "DEMO",
                                        style = type.caption,
                                        color = ext.onWarning,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isAiActive) ext.incomeContainer else ext.surface2
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(if (isAiActive) ext.income else ext.text3)
                                        )
                                        Text(
                                            text = if (isAiActive) str.aiOnBadge else str.localBadge,
                                            style = type.caption,
                                            color = if (isAiActive) ext.income else ext.text2,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = effectiveSubtitle,
                            style = type.caption,
                            color = ext.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    shape = CircleShape,
                    color = ext.surface,
                    border = BorderStroke(1.dp, ext.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // 1-tap Bilingual Switcher (EN <-> বাং)
                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 38.dp, minHeight = 38.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onToggleLanguage)
                                .testTag("header_language_toggle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isBangla) ext.primaryContainer else ext.surface2,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (isBangla) "বাং" else "EN",
                                        style = type.caption.copy(
                                            fontFamily = HindSiliguriFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isBangla) ext.onPrimaryContainer else ext.text2,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 38.dp, minHeight = 38.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onTogglePrivacy)
                                .testTag("header_privacy_toggle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isPrivacyMasked) ext.primaryContainer else ext.surface2,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPrivacyMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (isPrivacyMasked) "Show balances" else "Hide balances",
                                        tint = if (isPrivacyMasked) ext.onPrimaryContainer else ext.text2,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = 38.dp, minHeight = 38.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onToggleTheme)
                                .testTag("header_theme_toggle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = ext.surface2,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                        contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode",
                                        tint = ext.text2,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Box {
                            Box(
                                modifier = Modifier
                                    .sizeIn(minWidth = 38.dp, minHeight = 38.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onAccountMenuOpen)
                                    .testTag("header_account_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = ext.primaryContainer,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (cleanDisplayName.isNotEmpty()) {
                                            Text(
                                                text = cleanDisplayName.first().uppercase(),
                                                style = type.label.copy(fontWeight = FontWeight.Bold),
                                                color = ext.onPrimaryContainer
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Person,
                                                contentDescription = "Profile and Settings",
                                                tint = ext.onPrimaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            DropdownMenu(
                                expanded = isAccountMenuOpen,
                                onDismissRequest = onAccountMenuDismiss
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                    Text(
                                        text = cleanDisplayName.ifBlank { "Personal Ledger" },
                                        style = type.title,
                                        color = ext.text
                                    )
                                    Text(
                                        text = if (isDemoMode) "Demo Sandbox Active" else "On-Device SQLite • AES-256",
                                        style = type.caption,
                                        color = ext.text3
                                    )
                                }
                                HorizontalDivider(color = ext.outline)
                                DropdownMenuItem(
                                    text = { Text(str.menuSettingsAi, style = type.bodySm) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        onAccountMenuDismiss()
                                        onOpenSettings()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(str.menuQuickBackup, style = type.bodySm) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        onAccountMenuDismiss()
                                        onOpenQuickSettings()
                                    }
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = ext.outline)
        }
    }
}

private data class NavSlot(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

/**
 * §6.10 Docked Bottom Navigation Bar (Replaces Floating Pill).
 * Full-width surface bar, 1dp top outline hairline, 3 items | 72dp FAB gap | 3 items,
 * 56dp center FAB raised above the bar top edge, 56x28dp active indicator pill.
 */
@Composable
fun FloatingGlassDock(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    onQuickAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val str = PocketThemeTokens.strings
    val leftSlots = listOf(
        NavSlot(Routes.DASHBOARD, str.navHome, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
        NavSlot(Routes.LEDGER, str.navLedger, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_ledger"),
        NavSlot(Routes.AI_DASHBOARD, str.navAi, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai")
    )
    val rightSlots = listOf(
        NavSlot(Routes.VAULT, str.navVault, Icons.Rounded.Savings, Icons.Outlined.Savings, "nav_vault"),
        NavSlot(Routes.COMMUTE, str.navTransport, Icons.Rounded.Commute, Icons.Outlined.Commute, "nav_commute"),
        NavSlot(Routes.ANALYTICS, str.navStats, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_stats")
    )

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Docked bar surface sitting flush on bottom + navigation bar inset
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (!ext.isDark) {
                        Modifier.shadow(
                            elevation = 12.dp,
                            ambientColor = ext.shadowAmbient,
                            spotColor = ext.shadowSpot
                        )
                    } else Modifier
                ),
            color = ext.surface,
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.navigationBarsPadding()) {
                HorizontalDivider(thickness = 1.dp, color = ext.outline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    leftSlots.forEach { slot ->
                        val isSelected = currentRoute == slot.route ||
                            (slot.route == Routes.AI_DASHBOARD && currentRoute == Routes.AI_COPILOT)
                        DockNavItem(
                            slot = slot,
                            isSelected = isSelected,
                            onClick = { onNavigate(slot.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Reserved 72dp gap for raised centered FAB
                    Spacer(Modifier.width(72.dp))

                    rightSlots.forEach { slot ->
                        val isSelected = currentRoute == slot.route
                        DockNavItem(
                            slot = slot,
                            isSelected = isSelected,
                            onClick = { onNavigate(slot.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Centered 56dp FAB raised 20dp above the docked bar
        Box(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(bottom = 32.dp)
                .size(56.dp)
                .shadow(
                    elevation = ext.fabShadowElevation,
                    shape = CircleShape,
                    ambientColor = ext.fabShadowColor,
                    spotColor = ext.fabShadowColor
                )
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(ext.heroPrimaryEnd, ext.primary)
                    )
                )
                .border(2.dp, ext.bg, CircleShape)
                .clickable(onClick = onQuickAddClick)
                .testTag("nav_quick_add_fab"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Quick add entry",
                tint = ext.onHero,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/**
 * Canonical Material 3 NavigationRail used automatically on medium/expanded screens (>= 600dp).
 */
@Composable
fun PocketNavigationRail(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    onQuickAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val str = PocketThemeTokens.strings
    val allSlots = listOf(
        NavSlot(Routes.DASHBOARD, str.navHome, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
        NavSlot(Routes.LEDGER, str.navLedger, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_ledger"),
        NavSlot(Routes.AI_DASHBOARD, str.navAi, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai"),
        NavSlot(Routes.VAULT, str.navVault, Icons.Rounded.Savings, Icons.Outlined.Savings, "nav_vault"),
        NavSlot(Routes.COMMUTE, str.navTransport, Icons.Rounded.Commute, Icons.Outlined.Commute, "nav_commute"),
        NavSlot(Routes.ANALYTICS, str.navStats, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_stats")
    )

    Surface(
        color = ext.surface,
        border = BorderStroke(1.dp, ext.outline),
        modifier = modifier
            .fillMaxHeight()
            .width(84.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(
                        elevation = ext.fabShadowElevation,
                        shape = CircleShape,
                        ambientColor = ext.fabShadowColor,
                        spotColor = ext.fabShadowColor
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(ext.heroPrimaryEnd, ext.primary)
                        )
                    )
                    .border(2.dp, ext.surface, CircleShape)
                    .clickable(onClick = onQuickAddClick)
                    .testTag("nav_quick_add_fab"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Quick add entry",
                    tint = ext.onHero,
                    modifier = Modifier.size(26.dp)
                )
            }

            HorizontalDivider(
                color = ext.outline,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            allSlots.forEach { slot ->
                val isSelected = currentRoute == slot.route ||
                    (slot.route == Routes.AI_DASHBOARD && currentRoute == Routes.AI_COPILOT)
                DockNavItem(
                    slot = slot,
                    isSelected = isSelected,
                    onClick = { onNavigate(slot.route) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DockNavItem(
    slot: NavSlot,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val type = PocketThemeTokens.type

    Column(
        modifier = modifier
            .sizeIn(minHeight = 52.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag(slot.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 28.dp)
                .clip(CircleShape)
                .background(if (isSelected) ext.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isSelected) slot.selectedIcon else slot.unselectedIcon,
                contentDescription = slot.label,
                tint = if (isSelected) {
                    if (ext.isDark) ext.onPrimaryContainer else ext.primary
                } else ext.text3,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = slot.label,
            style = type.navLabel.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isSelected) ext.text else ext.text3,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PocketFooterControls(
    onOpenSettings: () -> Unit,
    onOpenQuickSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = PocketThemeTokens.extended
    val layout = PocketThemeTokens.layout
    val str = PocketThemeTokens.strings
    val type = PocketThemeTokens.type
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = layout.dockBottomClearance),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "POCKET",
                style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                color = ext.text3
            )
            Text("•", style = type.caption, color = ext.outlineStrong)
            Text(
                text = str.footerSettings,
                style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                color = ext.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(layout.rSm))
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("footer_settings_link")
            )
            Text("•", style = type.caption, color = ext.outlineStrong)
            Text(
                text = str.footerBackupReset,
                style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                color = ext.text2,
                modifier = Modifier
                    .clip(RoundedCornerShape(layout.rSm))
                    .clickable(onClick = onOpenQuickSettings)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("footer_quick_controls")
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = str.footerSecurity,
            style = type.caption,
            color = ext.text3
        )
    }
}
