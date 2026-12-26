package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val PlayfairDisplayFontFamily = FontFamily(
    Font(R.font.playfair_display, FontWeight.Normal),
    Font(R.font.playfair_display, FontWeight.SemiBold),
    Font(R.font.playfair_display, FontWeight.Bold),
)

val PlusJakartaSansFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

val NotoNastaliqUrduFontFamily = FontFamily(
    Font(R.font.noto_nastaliq_urdu, FontWeight.Normal),
    Font(R.font.noto_nastaliq_urdu, FontWeight.Medium),
    Font(R.font.noto_nastaliq_urdu, FontWeight.SemiBold),
    Font(R.font.noto_nastaliq_urdu, FontWeight.Bold),
)

val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = PlayfairDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
    ),
)

fun scaledTypographyForPreset(largePrint: Boolean, isUrdu: Boolean = false): Typography {
    if (!largePrint && !isUrdu) return AppTypography
    val factor = if (largePrint) 1.22f else 1f
    val headlineFactor = if (largePrint) 1.15f else 1f

    if (isUrdu) {
        // Nastaliq has tall diagonal ascenders/descenders — use ~1.95x lineHeight to prevent clipping
        fun nastaliqStyle(
            baseSize: Float,
            weight: FontWeight,
            scale: Float = factor,
        ): TextStyle {
            val size = (baseSize * scale).sp
            return TextStyle(
                fontFamily = NotoNastaliqUrduFontFamily,
                fontWeight = weight,
                fontSize = size,
                lineHeight = (baseSize * scale * 1.95f).sp,
                letterSpacing = 0.sp,
            )
        }
        return Typography(
            displayLarge = nastaliqStyle(28f, FontWeight.Bold, headlineFactor),
            displayMedium = nastaliqStyle(23f, FontWeight.Bold, headlineFactor),
            headlineLarge = nastaliqStyle(20f, FontWeight.Bold),
            headlineMedium = nastaliqStyle(17f, FontWeight.SemiBold),
            titleLarge = nastaliqStyle(16f, FontWeight.SemiBold),
            titleMedium = nastaliqStyle(14f, FontWeight.SemiBold),
            titleSmall = nastaliqStyle(13f, FontWeight.Medium),
            bodyLarge = nastaliqStyle(15f, FontWeight.Normal),
            bodyMedium = nastaliqStyle(13.5f, FontWeight.Normal),
            bodySmall = nastaliqStyle(12f, FontWeight.Normal),
            labelLarge = nastaliqStyle(13.5f, FontWeight.SemiBold),
            labelMedium = nastaliqStyle(12f, FontWeight.Medium),
            labelSmall = nastaliqStyle(11f, FontWeight.Normal),
        )
    }

    return Typography(
        displayLarge = AppTypography.displayLarge.copy(fontSize = (36 * 1.15f).sp, lineHeight = (42 * 1.15f).sp),
        displayMedium = AppTypography.displayMedium.copy(fontSize = (28 * 1.15f).sp, lineHeight = (34 * 1.15f).sp),
        headlineLarge = AppTypography.headlineLarge.copy(fontSize = (24 * factor).sp, lineHeight = (30 * factor).sp),
        headlineMedium = AppTypography.headlineMedium.copy(fontSize = (20 * factor).sp, lineHeight = (26 * factor).sp),
        titleLarge = AppTypography.titleLarge.copy(fontSize = (18 * factor).sp, lineHeight = (24 * factor).sp),
        titleMedium = AppTypography.titleMedium.copy(fontSize = (15 * factor).sp, lineHeight = (21 * factor).sp),
        titleSmall = AppTypography.titleSmall.copy(fontSize = (13 * factor).sp, lineHeight = (18 * factor).sp),
        bodyLarge = AppTypography.bodyLarge.copy(fontSize = (16 * factor).sp, lineHeight = (24 * factor).sp),
        bodyMedium = AppTypography.bodyMedium.copy(fontSize = (14 * factor).sp, lineHeight = (20 * factor).sp),
        bodySmall = AppTypography.bodySmall.copy(fontSize = (12 * factor).sp, lineHeight = (17 * factor).sp),
        labelLarge = AppTypography.labelLarge.copy(fontSize = (14 * factor).sp, lineHeight = (20 * factor).sp),
        labelMedium = AppTypography.labelMedium.copy(fontSize = (12 * factor).sp, lineHeight = (16 * factor).sp),
        labelSmall = AppTypography.labelSmall.copy(fontSize = (10 * factor).sp, lineHeight = (14 * factor).sp),
    )
}
