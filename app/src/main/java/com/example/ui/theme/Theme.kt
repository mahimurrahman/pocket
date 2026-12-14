package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val PocketLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightIncome,
    onSecondary = LightOnPrimary,
    secondaryContainer = LightIncomeContainer,
    onSecondaryContainer = LightIncome,
    tertiary = LightDebt,
    onTertiary = LightOnPrimary,
    tertiaryContainer = LightDebtContainer,
    onTertiaryContainer = LightDebt,
    error = LightExpense,
    onError = LightOnPrimary,
    errorContainer = LightExpenseContainer,
    onErrorContainer = LightExpense,
    background = LightBg,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightSurface2,
    onSurfaceVariant = LightText2,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurface2,
    surfaceContainerHigh = LightSurface2,
    outline = LightOutlineStrong,
    outlineVariant = LightOutline,
    inverseSurface = LightPrimary,
    inverseOnSurface = LightOnPrimary,
    scrim = LightScrim
)

private val PocketDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkIncome,
    onSecondary = DarkOnPrimary,
    secondaryContainer = DarkIncomeContainer,
    onSecondaryContainer = DarkIncome,
    tertiary = DarkDebt,
    onTertiary = DarkOnPrimary,
    tertiaryContainer = DarkDebtContainer,
    onTertiaryContainer = DarkDebt,
    error = DarkExpense,
    onError = DarkOnPrimary,
    errorContainer = DarkExpenseContainer,
    onErrorContainer = DarkExpense,
    background = DarkBg,
    onBackground = DarkText,
    surface = DarkSurface,
    onSurface = DarkText,
    surfaceVariant = DarkSurface2,
    onSurfaceVariant = DarkText2,
    surfaceContainerLowest = DarkSurface,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface2,
    surfaceContainerHigh = DarkSurface2,
    outline = DarkOutlineStrong,
    outlineVariant = DarkOutline,
    inverseSurface = DarkPrimary,
    inverseOnSurface = DarkOnPrimary,
    scrim = DarkScrim
)

// 5-Step Radius Scale (§5): r-sm 8, r-md 12, r-lg 16, r-xl 24, r-sheet 28
val PocketShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object PocketMotionTokens {
    const val PRESS_MS = 120
    const val SELECTION_MS = 200
    const val SHEET_OPEN_MS = 280
    const val SHEET_CLOSE_MS = 220
    const val COUNT_UP_MS = 400
    const val PAGE_CHANGE_MS = 180
}

val LocalPocketExtendedColors = staticCompositionLocalOf { LightPocketExtendedColors }
val LocalPocketTypeTokens = staticCompositionLocalOf {
    buildPocketTypeTokens(PocketTypography, isBangla = false)
}

object PocketThemeTokens {
    val extended: PocketExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPocketExtendedColors.current

    val layout: PocketLayoutMetrics
        @Composable
        @ReadOnlyComposable
        get() = LocalPocketLayoutMetrics.current

    val strings: PocketStrings
        @Composable
        @ReadOnlyComposable
        get() = LocalPocketStrings.current

    val type: PocketTypeTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalPocketTypeTokens.current
}

@Composable
fun PocketTheme(
    darkTheme: Boolean = false,
    isBangla: Boolean = false,
    layoutMetrics: PocketLayoutMetrics = PocketLayoutMetrics(),
    content: @Composable () -> Unit
) {
    val targetScheme = if (darkTheme) PocketDarkColorScheme else PocketLightColorScheme
    val targetExtended = if (darkTheme) DarkPocketExtendedColors else LightPocketExtendedColors

    // §8.3: Cross-fade theme change 200ms on background, surface, text, border colors
    val themeAnimSpec = tween<androidx.compose.ui.graphics.Color>(durationMillis = PocketMotionTokens.SELECTION_MS)
    val animatedBg by animateColorAsState(targetExtended.bg, animationSpec = themeAnimSpec, label = "theme_bg")
    val animatedSurface by animateColorAsState(targetExtended.surface, animationSpec = themeAnimSpec, label = "theme_surface")
    val animatedSurface2 by animateColorAsState(targetExtended.surface2, animationSpec = themeAnimSpec, label = "theme_surface2")
    val animatedOutline by animateColorAsState(targetExtended.outline, animationSpec = themeAnimSpec, label = "theme_outline")
    val animatedText by animateColorAsState(targetExtended.text, animationSpec = themeAnimSpec, label = "theme_text")
    val animatedText2 by animateColorAsState(targetExtended.text2, animationSpec = themeAnimSpec, label = "theme_text2")

    val colorScheme = remember(targetScheme, animatedBg, animatedSurface, animatedSurface2, animatedOutline, animatedText, animatedText2) {
        targetScheme.copy(
            background = animatedBg,
            surface = animatedSurface,
            surfaceVariant = animatedSurface2,
            surfaceContainerLowest = animatedSurface,
            surfaceContainerLow = animatedSurface,
            surfaceContainer = animatedSurface2,
            surfaceContainerHigh = animatedSurface2,
            outlineVariant = animatedOutline,
            onBackground = animatedText,
            onSurface = animatedText,
            onSurfaceVariant = animatedText2
        )
    }

    val extended = remember(targetExtended, animatedBg, animatedSurface, animatedSurface2, animatedOutline, animatedText, animatedText2) {
        targetExtended.copy(
            bg = animatedBg,
            surface = animatedSurface,
            surface2 = animatedSurface2,
            outline = animatedOutline,
            text = animatedText,
            text2 = animatedText2,
            cardSurface = animatedSurface,
            cardBorder = animatedOutline,
            trackSurface = animatedSurface2,
            subtleSurface = animatedSurface2,
            elevatedSurface = animatedSurface,
            headerGlass = animatedBg,
            dockGlass = animatedSurface
        )
    }

    val strings = if (isBangla) BanglaPocketStrings else EnglishPocketStrings
    val adaptiveTypography = remember(layoutMetrics.typeScaleFactor, isBangla) {
        scaledPocketTypography(layoutMetrics.typeScaleFactor, isBangla)
    }
    val typeTokens = remember(adaptiveTypography, isBangla) {
        buildPocketTypeTokens(adaptiveTypography, isBangla)
    }

    // §8.2: Android status-bar and nav-bar colors = --bg; icon appearance flips per theme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = targetExtended.bg.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = targetExtended.surface.toArgb()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalPocketExtendedColors provides extended,
        LocalPocketLayoutMetrics provides layoutMetrics,
        LocalPocketStrings provides strings,
        LocalPocketTypeTokens provides typeTokens
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = adaptiveTypography,
            shapes = PocketShapes,
            content = content
        )
    }
}
