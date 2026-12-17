package com.hearme.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.hearme.app.domain.ThemeChoice

/** Shared HearMe tokens from the Figma design. */
object HM {
    val Primary = Color(0xFF0F5F73)
    val Body = Color(0xFF14212B)
    val Secondary = Color(0xFF6B7C88)
    val Critical = Color(0xFFB3261E)
    val High = Color(0xFFB45309)
    val Medium = Color(0xFF2F4BC0)
    val Low = Color(0xFF5F6B73)
    val Custom = Color(0xFF0F5F73)
    val Success = Color(0xFF1B6E3C)
    val CriticalTint = Color(0xFFFDECEA)
    val SurfaceTint = Color(0xFFCFEAF1)
    val Off = Color(0xFF5F6770)
    val Accent = Color(0xFF79C8CA)
    val Background = Color(0xFFF7FAFB)
    val CardOutline = Color(0xFFDBE6E8)
    val CriticalAlert = Color(0xFF93000A)
    val HighAlert = Color(0xFF7A3E00)
    val MediumAlert = Color(0xFF1F2F8F)
}

private val LightColors = lightColorScheme(
    primary = HM.Primary, onPrimary = Color.White,
    primaryContainer = HM.SurfaceTint, onPrimaryContainer = HM.Primary,
    secondary = HM.Success, onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3F2E8), onSecondaryContainer = Color(0xFF0F4425),
    tertiary = HM.Custom, onTertiary = Color.White,
    background = HM.Background, onBackground = HM.Body,
    surface = Color.White, onSurface = HM.Body,
    surfaceVariant = HM.SurfaceTint, onSurfaceVariant = HM.Secondary,
    surfaceContainer = Color(0xFFF1F5FA), surfaceContainerHigh = Color(0xFFEAF1F8),
    surfaceContainerLow = Color.White, surfaceContainerLowest = Color.White,
    error = HM.Critical, onError = Color.White,
    errorContainer = HM.CriticalTint, onErrorContainer = HM.Critical,
    outline = Color(0xFF6B7580), outlineVariant = Color(0xFFC9D2DC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF99DDF0), onPrimary = Color(0xFF12242C),
    primaryContainer = Color(0xFF234654), onPrimaryContainer = Color(0xFFEAF4F8),
    secondary = Color(0xFF8ED8A6), onSecondary = Color(0xFF00391B),
    secondaryContainer = Color(0xFF1B4D2E), onSecondaryContainer = Color(0xFFC6F0D3),
    tertiary = Color(0xFFD2BCF5), onTertiary = Color(0xFF3A2463),
    background = Color(0xFF11161C), onBackground = Color(0xFFE6EAF0),
    surface = Color(0xFF151B22), onSurface = Color(0xFFE6EAF0),
    surfaceVariant = Color(0xFF26303B), onSurfaceVariant = Color(0xFFBCC6D0),
    surfaceContainer = Color(0xFF1B222B), surfaceContainerHigh = Color(0xFF222A34),
    surfaceContainerLow = Color(0xFF151B22), surfaceContainerLowest = Color(0xFF0E1318),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF5C1712), onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8C96A1), outlineVariant = Color(0xFF3A444F),
)

/** DP14: legibility outdoors. Pure black/white with yellow accents. */
private val HighContrastColors = darkColorScheme(
    primary = Color(0xFFFFD60A), onPrimary = Color.Black,
    primaryContainer = Color(0xFFFFD60A), onPrimaryContainer = Color.Black,
    secondary = Color(0xFF7CFC9A), onSecondary = Color.Black,
    secondaryContainer = Color(0xFF003D14), onSecondaryContainer = Color.White,
    tertiary = Color(0xFFE5D4FF), onTertiary = Color.Black,
    background = Color.Black, onBackground = Color.White,
    surface = Color.Black, onSurface = Color.White,
    surfaceVariant = Color(0xFF1A1A1A), onSurfaceVariant = Color.White,
    surfaceContainer = Color(0xFF121212), surfaceContainerHigh = Color(0xFF1C1C1C),
    surfaceContainerLow = Color.Black, surfaceContainerLowest = Color.Black,
    error = Color(0xFFFF8A80), onError = Color.Black,
    errorContainer = Color(0xFF3B0000), onErrorContainer = Color.White,
    outline = Color.White, outlineVariant = Color(0xFFBDBDBD),
)

/** Typography from spec 6.1: body 16sp minimum, labels never below 12sp. */
private val HearMeTypography = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 40.sp),
        headlineSmall = t.headlineSmall.copy(fontSize = 24.sp, fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Medium),
        titleMedium = t.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = t.bodyMedium.copy(fontSize = 15.sp, lineHeight = 22.sp),
        labelLarge = t.labelLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        labelMedium = t.labelMedium.copy(fontSize = 14.sp),
        labelSmall = t.labelSmall.copy(fontSize = 12.sp),
    )
}

val CaptionStyle = TextStyle(fontSize = 22.sp, lineHeight = 31.sp)

val LocalHighContrast = staticCompositionLocalOf { false }

@Composable
fun HearMeTheme(theme: ThemeChoice = ThemeChoice.SYSTEM, textScale: Float = 1f, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = when (theme) {
        ThemeChoice.SYSTEM -> if (dark) DarkColors else LightColors
        ThemeChoice.LIGHT -> LightColors
        ThemeChoice.DARK -> DarkColors
        ThemeChoice.HIGH_CONTRAST -> HighContrastColors
    }
    val base = LocalDensity.current
    // In-app text size multiplies the system font size (WCAG 1.4.4: text in sp, tested at 200%).
    CompositionLocalProvider(
        LocalDensity provides Density(base.density, base.fontScale * textScale),
        LocalHighContrast provides (theme == ThemeChoice.HIGH_CONTRAST),
    ) {
        MaterialTheme(colorScheme = colors, typography = HearMeTypography, content = content)
    }
}
