package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Responsive display tier derived dynamically from available container bounds (`BoxWithConstraints`),
 * ensuring seamless adaptation across small phones (<360dp), standard phones (360-599dp),
 * foldables/medium screens (600-839dp), and tablets/landscape (>=840dp).
 *
 * Spacing follows the 4pt grid (§5): 4, 8, 12, 16, 20, 24, 32, 40.
 */
enum class PocketWindowClass {
    COMPACT_SMALL,
    COMPACT,
    MEDIUM,
    EXPANDED
}

@Immutable
data class PocketLayoutMetrics(
    val windowClass: PocketWindowClass = PocketWindowClass.COMPACT,
    val availableWidth: Dp = 390.dp,
    val availableHeight: Dp = 844.dp,
    // 4pt Spacing Scale (§5)
    val sp4: Dp = 4.dp,
    val sp8: Dp = 8.dp,
    val sp12: Dp = 12.dp,
    val sp16: Dp = 16.dp,
    val sp20: Dp = 20.dp,
    val sp24: Dp = 24.dp,
    val sp32: Dp = 32.dp,
    val sp40: Dp = 40.dp,
    // Screen & Card Layout Metrics (§5)
    val horizontalPadding: Dp = 16.dp,
    val sectionSpacing: Dp = 20.dp,
    val cardGap: Dp = 12.dp,
    val cardPadding: Dp = 16.dp,
    val heroPadding: Dp = 20.dp,
    // 5-Step Radius Scale (§5): 8, 12, 16, 24, 999 (plus sheet top 28)
    val rSm: Dp = 8.dp,
    val rMd: Dp = 12.dp,
    val rLg: Dp = 18.dp,
    val rXl: Dp = 22.dp,
    val rSheetTop: Dp = 28.dp,
    val cardCornerRadius: Dp = 18.dp,
    val heroCornerRadius: Dp = 22.dp,
    val contentMaxWidth: Dp = 640.dp,
    val walletCardWidth: Dp = 148.dp,
    // Docked Nav Bar 64dp + 24dp breathing room (§6.10)
    val dockBottomClearance: Dp = 96.dp,
    val useNavigationRail: Boolean = false,
    val useTwoColumnGrid: Boolean = false,
    val isSmallPhone: Boolean = false,
    val typeScaleFactor: Float = 1f
) {
    companion object {
        fun fromConstraints(maxWidth: Dp, maxHeight: Dp, fontScale: Float = 1f): PocketLayoutMetrics {
            val windowClass = when {
                maxWidth < 360.dp -> PocketWindowClass.COMPACT_SMALL
                maxWidth < 600.dp -> PocketWindowClass.COMPACT
                maxWidth < 840.dp -> PocketWindowClass.MEDIUM
                else -> PocketWindowClass.EXPANDED
            }
            val widthScale = when (windowClass) {
                PocketWindowClass.COMPACT_SMALL -> 0.94f
                PocketWindowClass.COMPACT -> 1.0f
                PocketWindowClass.MEDIUM -> 1.03f
                PocketWindowClass.EXPANDED -> 1.06f
            }
            // §9 Accessibility: Support OS font scale cleanly up to 1.3x without clipping
            val safeScale = if (fontScale > 1.28f) (widthScale * 0.96f) else widthScale

            val useRail = maxWidth >= 600.dp
            val useTwoCol = maxWidth >= 660.dp

            // §6.12 Wallet balance cards: width 148dp on standard phones with peek affordance
            val walletWidth = when (windowClass) {
                PocketWindowClass.COMPACT_SMALL -> 140.dp
                PocketWindowClass.COMPACT -> 148.dp
                PocketWindowClass.MEDIUM -> 160.dp
                PocketWindowClass.EXPANDED -> 172.dp
            }

            return PocketLayoutMetrics(
                windowClass = windowClass,
                availableWidth = maxWidth,
                availableHeight = maxHeight,
                horizontalPadding = when (windowClass) {
                    PocketWindowClass.COMPACT_SMALL -> 16.dp
                    PocketWindowClass.COMPACT -> 16.dp
                    PocketWindowClass.MEDIUM -> 24.dp
                    PocketWindowClass.EXPANDED -> 32.dp
                },
                sectionSpacing = when (windowClass) {
                    PocketWindowClass.COMPACT_SMALL -> 16.dp
                    PocketWindowClass.COMPACT -> 20.dp
                    PocketWindowClass.MEDIUM -> 24.dp
                    PocketWindowClass.EXPANDED -> 24.dp
                },
                cardGap = 12.dp,
                cardPadding = 16.dp,
                heroPadding = 20.dp,
                rSm = 8.dp,
                rMd = 12.dp,
                rLg = 18.dp,
                rXl = 22.dp,
                rSheetTop = 28.dp,
                cardCornerRadius = 18.dp,
                heroCornerRadius = 22.dp,
                contentMaxWidth = when (windowClass) {
                    PocketWindowClass.COMPACT_SMALL, PocketWindowClass.COMPACT -> 620.dp
                    PocketWindowClass.MEDIUM -> 760.dp
                    PocketWindowClass.EXPANDED -> 980.dp
                },
                walletCardWidth = walletWidth,
                dockBottomClearance = if (useRail) 24.dp else 96.dp,
                useNavigationRail = useRail,
                useTwoColumnGrid = useTwoCol,
                isSmallPhone = windowClass == PocketWindowClass.COMPACT_SMALL,
                typeScaleFactor = safeScale
            )
        }
    }
}

val LocalPocketLayoutMetrics = staticCompositionLocalOf { PocketLayoutMetrics() }
