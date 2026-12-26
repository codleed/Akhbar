package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.EnglishStrings
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.UrduStrings
import com.example.feature.epaper.model.ReadingPreset

private val LightPressColorScheme = lightColorScheme(
    primary = PressCrimson,
    onPrimary = Color.White,
    primaryContainer = PressCrimsonLight,
    onPrimaryContainer = PressCrimsonDark,
    secondary = CedarEmerald,
    onSecondary = Color.White,
    secondaryContainer = CedarEmeraldContainer,
    onSecondaryContainer = Color(0xFF0E2B26),
    tertiary = BrassOchre,
    onTertiary = Color.White,
    tertiaryContainer = BrassOchreContainer,
    onTertiaryContainer = Color(0xFF4D2907),
    background = VellumBackground,
    onBackground = InkPrimary,
    surface = VellumBackground,
    onSurface = InkPrimary,
    surfaceVariant = VellumSurfaceHigh,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Color(0xFFFFFDFA),
    surfaceContainerLow = VellumSurfaceLow,
    surfaceContainer = VellumSurface,
    surfaceContainerHigh = VellumSurfaceHigh,
    surfaceContainerHighest = VellumSurfaceHighest,
    outline = VellumOutline,
    outlineVariant = VellumOutlineVariant,
    error = Color(0xFFBA1A1A),
    onError = Color.White,
)

private val HighContrastLightColorScheme = lightColorScheme(
    primary = Color(0xFF6B000A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9DB),
    onPrimaryContainer = Color(0xFF2B0002),
    secondary = Color(0xFF003B33),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFBDE8E0),
    onSecondaryContainer = Color(0xFF00201B),
    tertiary = Color(0xFF6B3400),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDEC0),
    onTertiaryContainer = Color(0xFF281200),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFEBEBEB),
    onSurfaceVariant = Color(0xFF141414),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F6F6),
    surfaceContainer = Color(0xFFEEEEEE),
    surfaceContainerHigh = Color(0xFFE0E0E0),
    surfaceContainerHighest = Color(0xFFD2D2D2),
    outline = Color(0xFF000000),
    outlineVariant = Color(0xFF424242),
)

private val DarkOledColorScheme = darkColorScheme(
    primary = DarkCrimson,
    onPrimary = Color(0xFF3E060B),
    primaryContainer = DarkCrimsonContainer,
    onPrimaryContainer = Color(0xFFFFDAD9),
    secondary = DarkCedar,
    onSecondary = Color(0xFF042621),
    secondaryContainer = DarkCedarContainer,
    onSecondaryContainer = Color(0xFFBEEFE5),
    tertiary = DarkBrass,
    onTertiary = Color(0xFF381F04),
    tertiaryContainer = DarkBrassContainer,
    onTertiaryContainer = Color(0xFFFFDFC0),
    background = OledBackground,
    onBackground = DarkInk,
    surface = OledBackground,
    onSurface = DarkInk,
    surfaceVariant = OledSurfaceHigh,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = OledSurface,
    surfaceContainer = OledSurface,
    surfaceContainerHigh = OledSurfaceHigh,
    surfaceContainerHighest = OledSurfaceHighest,
    outline = OledOutline,
    outlineVariant = Color(0xFF2C2823),
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun QalamReaderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    readingPreset: ReadingPreset = ReadingPreset.STANDARD,
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit,
) {
    val isUrdu = appLanguage == AppLanguage.URDU
    val colorScheme = when {
        readingPreset == ReadingPreset.HIGH_CONTRAST && !darkTheme -> HighContrastLightColorScheme
        darkTheme -> DarkOledColorScheme
        else -> LightPressColorScheme
    }
    val typography = scaledTypographyForPreset(
        largePrint = readingPreset == ReadingPreset.LARGE_PRINT,
        isUrdu = isUrdu,
    )
    val layoutDirection = if (isUrdu) LayoutDirection.Rtl else LayoutDirection.Ltr
    val strings = if (isUrdu) UrduStrings else EnglishStrings

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalAppStrings provides strings,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
