package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// =============================================================================
// POCKET Design System v1 — Strict Color Tokens (§3)
// Zero hardcoded hex values allowed outside this file.
// =============================================================================

// --- Light Theme Base Tokens (§3.1) ---
val LightBg = Color(0xFFF5F7FB)                 // --bg (never pure white)
val LightSurface = Color(0xFFFFFFFF)            // --surface (cards)
val LightSurface2 = Color(0xFFEDF0F7)           // --surface-2 (sunken track, input fill, progress track)
val LightOutline = Color(0xFFDDE2EC)            // --outline (dividers, card borders)
val LightOutlineStrong = Color(0xFFB9C1D2)      // --outline-strong (inputs, chips >= 3:1 vs surface)
val LightScrim = Color(0x660B1220)              // --scrim rgba(11,18,32,.40)

val LightText = Color(0xFF0B1220)               // --text (~18:1)
val LightText2 = Color(0xFF3F4A5F)              // --text-2 (~8.9:1)
val LightText3 = Color(0xFF5B667A)              // --text-3 (~5.8:1 — smallest allowed text color)

val LightPrimary = Color(0xFF1E40AF)            // --primary (~8.7:1 on white)
val LightOnPrimary = Color(0xFFFFFFFF)          // --on-primary
val LightPrimaryContainer = Color(0xFFE3EAFF)   // --primary-container
val LightOnPrimaryContainer = Color(0xFF14246B) // --on-primary-container

val LightIncome = Color(0xFF0B6E43)             // --income
val LightIncomeContainer = Color(0xFFDDF5E8)    // --income-container
val LightExpense = Color(0xFFB91C33)            // --expense
val LightExpenseContainer = Color(0xFFFDE4E7)   // --expense-container
val LightTransfer = Color(0xFF086A7D)           // --transfer
val LightTransferContainer = Color(0xFFD9F3F8)  // --transfer-container
val LightDebt = Color(0xFF9A5B00)               // --debt
val LightDebtContainer = Color(0xFFFFF0D1)      // --debt-container

val LightWarningContainer = Color(0xFFFFF4DA)   // --warning-container
val LightOnWarning = Color(0xFF5C3700)          // --on-warning
val LightWarningBorder = Color(0xFFF2D08A)      // --warning-border
val LightDanger = Color(0xFFB91C33)             // --danger
val LightFocusRing = Color(0xFF1E40AF)          // --focus-ring

val LightHeroPrimaryStart = Color(0xFF1E3A8A)
val LightHeroPrimaryEnd = Color(0xFF2748C7)
val LightHeroSavingsStart = Color(0xFF0A5C63)
val LightHeroSavingsEnd = Color(0xFF0B7A70)
val LightOnHero = Color(0xFFFFFFFF)
val LightOnHero2 = Color(0xD1FFFFFF)            // rgba(255,255,255,.82)
val LightHeroGlass = Color(0x24FFFFFF)          // rgba(255,255,255,.14)
val LightHeroGlassBorder = Color(0x33FFFFFF)    // rgba(255,255,255,.20)
val LightShadowAmbient = Color(0x0F0F172A)
val LightShadowSpot = Color(0x140F172A)
val LightFabShadowColor = Color(0x591E40AF)

// --- Dark Theme Base Tokens (§3.2) ---
val DarkBg = Color(0xFF0A0E17)                  // --bg (never #000)
val DarkSurface = Color(0xFF121826)             // --surface
val DarkSurface2 = Color(0xFF0E1320)            // --surface-2
val DarkOutline = Color(0xFF243049)             // --outline
val DarkOutlineStrong = Color(0xFF3A4764)       // --outline-strong
val DarkScrim = Color(0x99000000)               // --scrim rgba(0,0,0,.60)

val DarkText = Color(0xFFEEF2FA)                // --text (~16:1)
val DarkText2 = Color(0xFFB6C0D4)               // --text-2 (~10:1)
val DarkText3 = Color(0xFF8C98B0)               // --text-3 (~6:1)

val DarkPrimary = Color(0xFF8FA8FF)             // --primary (~7.8:1 on surface)
val DarkOnPrimary = Color(0xFF0B1440)           // --on-primary
val DarkPrimaryContainer = Color(0xFF1B2A63)    // --primary-container
val DarkOnPrimaryContainer = Color(0xFFD6E0FF)  // --on-primary-container

val DarkIncome = Color(0xFF3DD68C)              // --income
val DarkIncomeContainer = Color(0xFF0F3324)     // --income-container
val DarkExpense = Color(0xFFFF7A88)             // --expense
val DarkExpenseContainer = Color(0xFF3D1620)    // --expense-container
val DarkTransfer = Color(0xFF4CCBE0)            // --transfer
val DarkTransferContainer = Color(0xFF0D3440)   // --transfer-container
val DarkDebt = Color(0xFFFFB84D)                // --debt
val DarkDebtContainer = Color(0xFF3A2A0A)       // --debt-container

val DarkWarningContainer = Color(0xFF2E2208)    // --warning-container
val DarkOnWarning = Color(0xFFFFD28A)           // --on-warning
val DarkWarningBorder = Color(0xFF5A4414)       // --warning-border
val DarkDanger = Color(0xFFFF7A88)              // --danger
val DarkFocusRing = Color(0xFF8FA8FF)           // --focus-ring

val DarkHeroPrimaryStart = Color(0xFF16235A)
val DarkHeroPrimaryEnd = Color(0xFF22337F)
val DarkHeroSavingsStart = Color(0xFF0B3F45)
val DarkHeroSavingsEnd = Color(0xFF0E5A55)
val DarkOnHero = Color(0xFFFFFFFF)
val DarkOnHero2 = Color(0xCCFFFFFF)             // rgba(255,255,255,.80)
val DarkHeroGlass = Color(0x14FFFFFF)           // rgba(255,255,255,.08)
val DarkHeroGlassBorder = Color(0x24FFFFFF)     // rgba(255,255,255,.14)
val DarkShadowAmbient = Color(0x80000000)
val DarkShadowSpot = Color(0x80000000)
val DarkFabShadowColor = Color(0x80000000)

// --- Shared Hero CTA & Track Tokens (§6.3) ---
val HeroCtaSurface = Color(0xFFFFFFFF)          // White surface button same in both themes
val HeroCtaTextDark = Color(0xFF14246B)         // --primary-dark text
val HeroProgressTrack = Color(0x3DFFFFFF)       // rgba(255,255,255,.24)
val HeroProgressFill = Color(0xFFFFFFFF)        // #FFFFFF

// --- Wallet Identity Colors (§3.3 — icons + progress bars ONLY, never text) ---
val WalletCashLight = Color(0xFF16A34A)
val WalletCashDark = Color(0xFF4ADE80)
val WalletBkashLight = Color(0xFFE2136E)
val WalletBkashDark = Color(0xFFFF5CA8)
val WalletNagadLight = Color(0xFFF26A21)
val WalletNagadDark = Color(0xFFFF9A5C)
val WalletBankLight = Color(0xFF2563EB)
val WalletBankDark = Color(0xFF7FA2FF)
val WalletSavingsLight = Color(0xFF0D9488)
val WalletSavingsDark = Color(0xFF2DD4BF)
val WalletOthersLight = Color(0xFF64748B)
val WalletOthersDark = Color(0xFF94A3B8)

// --- Transport Mode Hue Tokens (§6.15 — adapted per theme) ---
val TransitVioletLight = Color(0xFF6D28D9)
val TransitVioletDark = Color(0xFFA78BFA)

// --- Brand Emblem Tokens (Geometric Folded-Pocket Mark) ---
val BrandEmblemStart = Color(0xFF1E3A8A)
val BrandEmblemMid = Color(0xFF1E40AF)
val BrandEmblemEnd = Color(0xFF2748C7)
val BrandEmblemFlapStart = Color(0xFFBFDBFE)
val BrandEmblemFlapEnd = Color(0xFF93C5FD)
val BrandEmblemDotStart = Color(0xFF4ADE80)
val BrandEmblemDotEnd = Color(0xFFFDE68A)
val BrandEmblemBadgeStart = Color(0xFF10B981)
val BrandEmblemBadgeEnd = Color(0xFF0D9488)

@Immutable
data class PocketExtendedColors(
    val isDark: Boolean,
    // Core Surfaces & Borders
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val outline: Color,
    val outlineStrong: Color,
    val scrim: Color,
    // Text
    val text: Color,
    val text2: Color,
    val text3: Color,
    // Brand
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    // Money Semantics (text/icon + container)
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val transfer: Color,
    val transferContainer: Color,
    val debt: Color,
    val debtContainer: Color,
    // Status
    val warningContainer: Color,
    val onWarning: Color,
    val warningBorder: Color,
    val danger: Color,
    val focusRing: Color,
    // Hero Cards
    val heroPrimaryStart: Color,
    val heroPrimaryEnd: Color,
    val heroSavingsStart: Color,
    val heroSavingsEnd: Color,
    val onHero: Color,
    val onHero2: Color,
    val heroGlass: Color,
    val heroGlassBorder: Color,
    val heroCtaBg: Color,
    val heroCtaText: Color,
    val heroProgressTrack: Color,
    val heroProgressFill: Color,
    // Wallet Identity Colors (Icons & Progress Bars only)
    val walletCash: Color,
    val walletBkash: Color,
    val walletNagad: Color,
    val walletBank: Color,
    val walletSavings: Color,
    val walletOthers: Color,
    val walletContainerAlpha: Float,
    // Transport extra hue
    val transitViolet: Color,
    // Elevation Tokens
    val cardShadowElevation: androidx.compose.ui.unit.Dp,
    val sheetShadowElevation: androidx.compose.ui.unit.Dp,
    val fabShadowElevation: androidx.compose.ui.unit.Dp,
    val shadowAmbient: Color,
    val shadowSpot: Color,
    val fabShadowColor: Color,
    // Backward-compatible semantic aliases mapping cleanly to design.md tokens
    val sapphire: Color,
    val sapphireBright: Color,
    val onSapphire: Color,
    val positive: Color,
    val positiveContainer: Color,
    val onPositiveContainer: Color,
    val negative: Color,
    val negativeContainer: Color,
    val onNegativeContainer: Color,
    val savingsTeal: Color,
    val savingsContainer: Color,
    val othersViolet: Color,
    val othersContainer: Color,
    val aiIndigo: Color,
    val aiCyan: Color,
    val aiContainer: Color,
    val onAiContainer: Color,
    val amberBadge: Color,
    val onAmberBadge: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val cardGlassSheen: Color,
    val trackSurface: Color,
    val subtleSurface: Color,
    val elevatedSurface: Color,
    val activePillBg: Color,
    val activePillText: Color,
    val headerGlass: Color,
    val dockGlass: Color
)

val LightPocketExtendedColors = PocketExtendedColors(
    isDark = false,
    bg = LightBg,
    surface = LightSurface,
    surface2 = LightSurface2,
    outline = LightOutline,
    outlineStrong = LightOutlineStrong,
    scrim = LightScrim,
    text = LightText,
    text2 = LightText2,
    text3 = LightText3,
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    income = LightIncome,
    incomeContainer = LightIncomeContainer,
    expense = LightExpense,
    expenseContainer = LightExpenseContainer,
    transfer = LightTransfer,
    transferContainer = LightTransferContainer,
    debt = LightDebt,
    debtContainer = LightDebtContainer,
    warningContainer = LightWarningContainer,
    onWarning = LightOnWarning,
    warningBorder = LightWarningBorder,
    danger = LightDanger,
    focusRing = LightFocusRing,
    heroPrimaryStart = LightHeroPrimaryStart,
    heroPrimaryEnd = LightHeroPrimaryEnd,
    heroSavingsStart = LightHeroSavingsStart,
    heroSavingsEnd = LightHeroSavingsEnd,
    onHero = LightOnHero,
    onHero2 = LightOnHero2,
    heroGlass = LightHeroGlass,
    heroGlassBorder = LightHeroGlassBorder,
    heroCtaBg = HeroCtaSurface,
    heroCtaText = HeroCtaTextDark,
    heroProgressTrack = HeroProgressTrack,
    heroProgressFill = HeroProgressFill,
    walletCash = WalletCashLight,
    walletBkash = WalletBkashLight,
    walletNagad = WalletNagadLight,
    walletBank = WalletBankLight,
    walletSavings = WalletSavingsLight,
    walletOthers = WalletOthersLight,
    walletContainerAlpha = 0.14f,
    transitViolet = TransitVioletLight,
    cardShadowElevation = androidx.compose.ui.unit.Dp(3f),
    sheetShadowElevation = androidx.compose.ui.unit.Dp(8f),
    fabShadowElevation = androidx.compose.ui.unit.Dp(10f),
    shadowAmbient = LightShadowAmbient,
    shadowSpot = LightShadowSpot,
    fabShadowColor = LightFabShadowColor,
    // Aliases
    sapphire = LightPrimary,
    sapphireBright = LightHeroPrimaryEnd,
    onSapphire = LightOnPrimary,
    positive = LightIncome,
    positiveContainer = LightIncomeContainer,
    onPositiveContainer = LightIncome,
    negative = LightExpense,
    negativeContainer = LightExpenseContainer,
    onNegativeContainer = LightExpense,
    savingsTeal = WalletSavingsLight,
    savingsContainer = LightTransferContainer,
    othersViolet = TransitVioletLight,
    othersContainer = LightSurface2,
    aiIndigo = LightPrimary,
    aiCyan = LightTransfer,
    aiContainer = LightPrimaryContainer,
    onAiContainer = LightOnPrimaryContainer,
    amberBadge = LightWarningContainer,
    onAmberBadge = LightOnWarning,
    cardSurface = LightSurface,
    cardBorder = LightOutline,
    cardGlassSheen = Color.Transparent,
    trackSurface = LightSurface2,
    subtleSurface = LightSurface2,
    elevatedSurface = LightSurface,
    activePillBg = LightPrimary,
    activePillText = LightOnPrimary,
    headerGlass = LightBg,
    dockGlass = LightSurface
)

val DarkPocketExtendedColors = PocketExtendedColors(
    isDark = true,
    bg = DarkBg,
    surface = DarkSurface,
    surface2 = DarkSurface2,
    outline = DarkOutline,
    outlineStrong = DarkOutlineStrong,
    scrim = DarkScrim,
    text = DarkText,
    text2 = DarkText2,
    text3 = DarkText3,
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    income = DarkIncome,
    incomeContainer = DarkIncomeContainer,
    expense = DarkExpense,
    expenseContainer = DarkExpenseContainer,
    transfer = DarkTransfer,
    transferContainer = DarkTransferContainer,
    debt = DarkDebt,
    debtContainer = DarkDebtContainer,
    warningContainer = DarkWarningContainer,
    onWarning = DarkOnWarning,
    warningBorder = DarkWarningBorder,
    danger = DarkDanger,
    focusRing = DarkFocusRing,
    heroPrimaryStart = DarkHeroPrimaryStart,
    heroPrimaryEnd = DarkHeroPrimaryEnd,
    heroSavingsStart = DarkHeroSavingsStart,
    heroSavingsEnd = DarkHeroSavingsEnd,
    onHero = DarkOnHero,
    onHero2 = DarkOnHero2,
    heroGlass = DarkHeroGlass,
    heroGlassBorder = DarkHeroGlassBorder,
    heroCtaBg = HeroCtaSurface,
    heroCtaText = HeroCtaTextDark,
    heroProgressTrack = HeroProgressTrack,
    heroProgressFill = HeroProgressFill,
    walletCash = WalletCashDark,
    walletBkash = WalletBkashDark,
    walletNagad = WalletNagadDark,
    walletBank = WalletBankDark,
    walletSavings = WalletSavingsDark,
    walletOthers = WalletOthersDark,
    walletContainerAlpha = 0.22f,
    transitViolet = TransitVioletDark,
    cardShadowElevation = androidx.compose.ui.unit.Dp(0f), // Dark = no shadow, elevation = lighter surface + hairline (§3.2)
    sheetShadowElevation = androidx.compose.ui.unit.Dp(0f),
    fabShadowElevation = androidx.compose.ui.unit.Dp(10f),
    shadowAmbient = DarkShadowAmbient,
    shadowSpot = DarkShadowSpot,
    fabShadowColor = DarkFabShadowColor,
    // Aliases
    sapphire = DarkPrimary,
    sapphireBright = DarkHeroPrimaryEnd,
    onSapphire = DarkOnPrimary,
    positive = DarkIncome,
    positiveContainer = DarkIncomeContainer,
    onPositiveContainer = DarkIncome,
    negative = DarkExpense,
    negativeContainer = DarkExpenseContainer,
    onNegativeContainer = DarkExpense,
    savingsTeal = WalletSavingsDark,
    savingsContainer = DarkTransferContainer,
    othersViolet = TransitVioletDark,
    othersContainer = DarkSurface2,
    aiIndigo = DarkPrimary,
    aiCyan = DarkTransfer,
    aiContainer = DarkPrimaryContainer,
    onAiContainer = DarkOnPrimaryContainer,
    amberBadge = DarkWarningContainer,
    onAmberBadge = DarkOnWarning,
    cardSurface = DarkSurface,
    cardBorder = DarkOutline,
    cardGlassSheen = Color.Transparent,
    trackSurface = DarkSurface2,
    subtleSurface = DarkSurface2,
    elevatedSurface = DarkSurface,
    activePillBg = DarkPrimary,
    activePillText = DarkOnPrimary,
    headerGlass = DarkBg,
    dockGlass = DarkSurface
)
