package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// =============================================================================
// POCKET Design System v1 — Strict Color Tokens (§3)
// Zero hardcoded hex values allowed outside this file.
// =============================================================================

// --- Light Theme Base Tokens (§3.1 Obsidian & Ivory Private Banking) ---
val LightBg = Color(0xFFF6F7F9)                 // --bg (crisp platinum off-white)
val LightSurface = Color(0xFFFFFFFF)            // --surface (elevated cards)
val LightSurface2 = Color(0xFFEEF1F5)           // --surface-2 (sunken track, input fill, progress track)
val LightOutline = Color(0xFFE3E7EE)            // --outline (hairline dividers & card borders)
val LightOutlineStrong = Color(0xFFC5CDD9)      // --outline-strong (inputs, chips >= 3:1 vs surface)
val LightScrim = Color(0x660B0F19)              // --scrim rgba(11,15,25,.40)

val LightText = Color(0xFF0B0F19)               // --text (obsidian ink)
val LightText2 = Color(0xFF475266)              // --text-2 (slate secondary)
val LightText3 = Color(0xFF69758A)              // --text-3 (muted captions)

val LightPrimary = Color(0xFF0A4DA2)            // --primary (executive cobalt)
val LightOnPrimary = Color(0xFFFFFFFF)          // --on-primary
val LightPrimaryContainer = Color(0xFFE6F0FF)   // --primary-container
val LightOnPrimaryContainer = Color(0xFF08326E) // --on-primary-container

val LightIncome = Color(0xFF057A55)             // --income (deep emerald)
val LightIncomeContainer = Color(0xFFDDF7EC)    // --income-container
val LightExpense = Color(0xFFC81E3A)            // --expense (refined crimson)
val LightExpenseContainer = Color(0xFFFDE8EC)   // --expense-container
val LightTransfer = Color(0xFF0E7490)           // --transfer (deep ocean cyan)
val LightTransferContainer = Color(0xFFE0F5FA)  // --transfer-container
val LightDebt = Color(0xFFB45309)               // --debt (warm sovereign amber)
val LightDebtContainer = Color(0xFFFEF3C7)      // --debt-container

val LightWarningContainer = Color(0xFFFFF4DA)   // --warning-container
val LightOnWarning = Color(0xFF5C3700)          // --on-warning
val LightWarningBorder = Color(0xFFF2D08A)      // --warning-border
val LightDanger = Color(0xFFC81E3A)             // --danger
val LightFocusRing = Color(0xFF0A4DA2)          // --focus-ring

val LightHeroPrimaryStart = Color(0xFF0A1628)
val LightHeroPrimaryEnd = Color(0xFF14356B)
val LightHeroSavingsStart = Color(0xFF063B3A)
val LightHeroSavingsEnd = Color(0xFF0D6B62)
val LightOnHero = Color(0xFFFFFFFF)
val LightOnHero2 = Color(0xD1FFFFFF)            // rgba(255,255,255,.82)
val LightHeroGlass = Color(0x24FFFFFF)          // rgba(255,255,255,.14)
val LightHeroGlassBorder = Color(0x33FFFFFF)    // rgba(255,255,255,.20)
val LightShadowAmbient = Color(0x0F0F172A)
val LightShadowSpot = Color(0x140F172A)
val LightFabShadowColor = Color(0x590A4DA2)

// --- Dark Theme Base Tokens (§3.2 Obsidian & Cobalt Private Banking) ---
val DarkBg = Color(0xFF090B0F)                  // --bg (obsidian midnight, never pure #000)
val DarkSurface = Color(0xFF12161E)             // --surface
val DarkSurface2 = Color(0xFF1A202C)            // --surface-2 (lifted inset tracks)
val DarkOutline = Color(0xFF232B3A)             // --outline
val DarkOutlineStrong = Color(0xFF354156)       // --outline-strong
val DarkScrim = Color(0x99000000)               // --scrim rgba(0,0,0,.60)

val DarkText = Color(0xFFF5F7FA)                // --text
val DarkText2 = Color(0xFFA9B4C7)               // --text-2
val DarkText3 = Color(0xFF7D8A9F)               // --text-3

val DarkPrimary = Color(0xFF5EA0FF)             // --primary (executive electric blue)
val DarkOnPrimary = Color(0xFF061630)           // --on-primary
val DarkPrimaryContainer = Color(0xFF162744)    // --primary-container
val DarkOnPrimaryContainer = Color(0xFFD6E7FF)  // --on-primary-container

val DarkIncome = Color(0xFF34D399)              // --income (luminous emerald)
val DarkIncomeContainer = Color(0xFF0B2C22)     // --income-container
val DarkExpense = Color(0xFFFF6B7A)             // --expense (crisp rose-crimson)
val DarkExpenseContainer = Color(0xFF35141C)    // --expense-container
val DarkTransfer = Color(0xFF38BDF8)            // --transfer
val DarkTransferContainer = Color(0xFF0D2838)   // --transfer-container
val DarkDebt = Color(0xFFFBBF24)                // --debt
val DarkDebtContainer = Color(0xFF33250A)       // --debt-container

val DarkWarningContainer = Color(0xFF2E2208)    // --warning-container
val DarkOnWarning = Color(0xFFFFD28A)           // --on-warning
val DarkWarningBorder = Color(0xFF5A4414)       // --warning-border
val DarkDanger = Color(0xFFFF6B7A)              // --danger
val DarkFocusRing = Color(0xFF5EA0FF)           // --focus-ring

val DarkHeroPrimaryStart = Color(0xFF111827)
val DarkHeroPrimaryEnd = Color(0xFF1B3358)
val DarkHeroSavingsStart = Color(0xFF092A2A)
val DarkHeroSavingsEnd = Color(0xFF0F4C47)
val DarkOnHero = Color(0xFFFFFFFF)
val DarkOnHero2 = Color(0xCCFFFFFF)             // rgba(255,255,255,.80)
val DarkHeroGlass = Color(0x18FFFFFF)           // rgba(255,255,255,.09)
val DarkHeroGlassBorder = Color(0x28FFFFFF)     // rgba(255,255,255,.16)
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
val BrandEmblemStart = Color(0xFF0A1628)
val BrandEmblemMid = Color(0xFF0A4DA2)
val BrandEmblemEnd = Color(0xFF2563EB)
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
    cardShadowElevation = androidx.compose.ui.unit.Dp(4f),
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
