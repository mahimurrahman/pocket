package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// =============================================================================
// POCKET Design System v1 — Typography (§4)
// Latin + numbers + ৳: Inter (tabular nums, non-slashed zero)
// Bangla: Hind Siliguri (+1sp size, line-height x1.15, never uppercase/tracked)
// =============================================================================

val InterFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val HindSiliguriFamily = FontFamily(
    Font(R.font.hind_siliguri, FontWeight.Normal),
    Font(R.font.hind_siliguri, FontWeight.Medium),
    Font(R.font.hind_siliguri, FontWeight.SemiBold),
    Font(R.font.hind_siliguri, FontWeight.Bold)
)

val NotoSansBengaliFamily = FontFamily(
    Font(R.font.noto_sans_bengali, FontWeight.Normal),
    Font(R.font.noto_sans_bengali, FontWeight.Medium),
    Font(R.font.noto_sans_bengali, FontWeight.SemiBold),
    Font(R.font.noto_sans_bengali, FontWeight.Bold)
)

private const val TABULAR_ZERO_FEATURES = "\"tnum\" 1, \"zero\" 0"

@Immutable
data class PocketTypeTokens(
    val display: TextStyle,
    val amount: TextStyle,
    val amountMd: TextStyle,
    val headline: TextStyle,
    val titleLg: TextStyle,
    val title: TextStyle,
    val body: TextStyle,
    val bodySm: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val eyebrow: TextStyle,
    val navLabel: TextStyle
)

val PocketTypography = Typography(
    // display: 40/48, 700 — Hero balance
    displayLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = TABULAR_ZERO_FEATURES
    ),
    // amount (input field §6.7): 32/40, 700, tabular
    displayMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = TABULAR_ZERO_FEATURES
    ),
    // headline: 24/32, 700 — Screen titles
    headlineLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.2).sp
    ),
    // amount-md: 20/28, 700 — Wallet balance, summary numbers
    headlineMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = TABULAR_ZERO_FEATURES
    ),
    // title-lg: 20/28, 600 — Section titles, card titles
    titleLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    // title: 17/24, 600 — Card headings, list primary
    titleMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontFeatureSettings = TABULAR_ZERO_FEATURES
    ),
    // title compact / primary list item: 15/22, 600
    titleSmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = TABULAR_ZERO_FEATURES
    ),
    // body: 15/22, 400 — Default text
    bodyLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    // body-sm: 14/20, 400 — Secondary text
    bodyMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    // caption minimum: 12/16, 500 — Hints, helper text (absolute minimum 12sp!)
    bodySmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    // label: 13/18, 600 — Chips, buttons, tab labels, eyebrows
    labelLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = TABULAR_ZERO_FEATURES
    ),
    // caption / eyebrow (Latin): 12/16, 600, +0.04em tracking (0.48sp)
    labelMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.48.sp,
        fontFeatureSettings = TABULAR_ZERO_FEATURES
    ),
    // minimum 12/16 (bottom nav uses dedicated navLabel at 11/14!)
    labelSmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.48.sp,
        fontFeatureSettings = TABULAR_ZERO_FEATURES
    )
)

fun scaledPocketTypography(scale: Float, isBangla: Boolean = false): Typography {
    fun TextStyle.adapt(isNumericDisplay: Boolean = false): TextStyle {
        val baseSize = fontSize.value + (if (isBangla && !isNumericDisplay) 1f else 0f)
        val baseLine = if (isBangla && !isNumericDisplay) lineHeight.value * 1.15f else lineHeight.value
        return copy(
            fontFamily = when {
                isNumericDisplay -> InterFamily
                isBangla -> HindSiliguriFamily
                else -> InterFamily
            },
            fontSize = (baseSize * scale).sp,
            lineHeight = (baseLine * scale).sp,
            // §4.3: Never letter-spacing on Bangla
            letterSpacing = if (isBangla) 0.sp else letterSpacing
        )
    }
    return Typography(
        displayLarge = PocketTypography.displayLarge.adapt(isNumericDisplay = true),
        displayMedium = PocketTypography.displayMedium.adapt(isNumericDisplay = true),
        headlineLarge = PocketTypography.headlineLarge.adapt(),
        headlineMedium = PocketTypography.headlineMedium.adapt(isNumericDisplay = true),
        titleLarge = PocketTypography.titleLarge.adapt(),
        titleMedium = PocketTypography.titleMedium.adapt(),
        titleSmall = PocketTypography.titleSmall.adapt(),
        bodyLarge = PocketTypography.bodyLarge.adapt(),
        bodyMedium = PocketTypography.bodyMedium.adapt(),
        bodySmall = PocketTypography.bodySmall.adapt(),
        labelLarge = PocketTypography.labelLarge.adapt(),
        labelMedium = PocketTypography.labelMedium.adapt(),
        labelSmall = PocketTypography.labelSmall.adapt()
    )
}

fun buildPocketTypeTokens(typography: Typography, isBangla: Boolean): PocketTypeTokens {
    return PocketTypeTokens(
        display = typography.displayLarge,
        amount = typography.displayMedium,
        amountMd = typography.headlineMedium,
        headline = typography.headlineLarge,
        titleLg = typography.titleLarge,
        title = typography.titleMedium,
        body = typography.bodyLarge,
        bodySm = typography.bodyMedium,
        label = typography.labelLarge,
        caption = typography.bodySmall,
        eyebrow = typography.labelMedium.copy(
            letterSpacing = if (isBangla) 0.sp else 0.48.sp
        ),
        navLabel = TextStyle(
            fontFamily = if (isBangla) HindSiliguriFamily else InterFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.sp
        )
    )
}

/**
 * Ensures the Bangla Taka sign (৳, U+09F3) renders cleanly in Hind Siliguri at the exact same weight,
 * while all Latin digits keep Inter tabular figures without slashed zero (§4.1).
 */
fun formatTakaAnnotated(text: String, weight: FontWeight = FontWeight.Bold): AnnotatedString {
    if ('৳' !in text) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        text.forEachIndexed { index, ch ->
            if (ch == '৳') {
                addStyle(
                    style = SpanStyle(fontFamily = HindSiliguriFamily, fontWeight = weight),
                    start = index,
                    end = index + 1
                )
            }
        }
    }
}
