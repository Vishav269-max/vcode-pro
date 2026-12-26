package com.vcodepro.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.vcodepro.app.R
import com.vcodepro.app.data.ThemeMode

/**
 * Vcode Pro palette and type scale. Every colour in UI code comes from [VcColors] or
 * MaterialTheme.colorScheme; raw hex values live only here, mirroring replica/design/tokens.json.
 */
@Immutable
data class VcColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val border: Color,
    val borderInput: Color,
    val text: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val onAccentSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val tile1: Color,
    val tile1Ink: Color,
    val tile2: Color,
    val tile2Ink: Color,
    val tile3: Color,
    val tile3Ink: Color,
    val tile4: Color,
    val tile4Ink: Color,
) {
    fun tileBg(slot: Int): Color = when (((slot % 4) + 4) % 4) {
        0 -> tile1
        1 -> tile2
        2 -> tile3
        else -> tile4
    }

    fun tileInk(slot: Int): Color = when (((slot % 4) + 4) % 4) {
        0 -> tile1Ink
        1 -> tile2Ink
        2 -> tile3Ink
        else -> tile4Ink
    }
}

val DarkVcColors = VcColors(
    isDark = true,
    bg = Color(0xFF07110F),
    surface = Color(0xFF0E1B18),
    surfaceRaised = Color(0xFF152622),
    border = Color(0xFF223832),
    borderInput = Color(0xFF708C83),
    text = Color(0xFFF1FAF6),
    textMuted = Color(0xFFA3B8B0),
    accent = Color(0xFF62E6C8),
    accentSoft = Color(0xFF113A33),
    onAccent = Color(0xFF032019),
    onAccentSoft = Color(0xFFCFFCF1),
    danger = Color(0xFFFF8A8A),
    dangerSoft = Color(0xFF3A1B1B),
    success = Color(0xFF7CE3A0),
    successSoft = Color(0xFF113326),
    warning = Color(0xFFF2C66D),
    warningSoft = Color(0xFF3A2D12),
    tile1 = Color(0xFF113A33),
    tile1Ink = Color(0xFFCFFCF1),
    tile2 = Color(0xFF3A2D12),
    tile2Ink = Color(0xFFF6E2A0),
    tile3 = Color(0xFF122E3E),
    tile3Ink = Color(0xFFBFE5FA),
    tile4 = Color(0xFF3A1E2B),
    tile4Ink = Color(0xFFF7C6D8),
)

val LightVcColors = VcColors(
    isDark = false,
    bg = Color(0xFFF3F9F6),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFE8F2EE),
    border = Color(0xFFD2E0DA),
    borderInput = Color(0xFF5F7B72),
    text = Color(0xFF081713),
    textMuted = Color(0xFF465F56),
    accent = Color(0xFF0B745F),
    accentSoft = Color(0xFFD6F3EB),
    onAccent = Color(0xFFFFFFFF),
    onAccentSoft = Color(0xFF063D32),
    danger = Color(0xFFB3261E),
    dangerSoft = Color(0xFFFCE8E6),
    success = Color(0xFF176B45),
    successSoft = Color(0xFFDDF3E6),
    warning = Color(0xFF7A4B00),
    warningSoft = Color(0xFFFDF0D5),
    tile1 = Color(0xFFD6F3EB),
    tile1Ink = Color(0xFF063D32),
    tile2 = Color(0xFFFBEFD0),
    tile2Ink = Color(0xFF5A3B00),
    tile3 = Color(0xFFDCEFFA),
    tile3Ink = Color(0xFF0B3B57),
    tile4 = Color(0xFFFBE2EC),
    tile4Ink = Color(0xFF5C1B38),
)

val LocalVcColors = staticCompositionLocalOf { DarkVcColors }

object VcTheme {
    val colors: VcColors
        @Composable get() = LocalVcColors.current
}

val VcSans = FontFamily(
    Font(R.font.manrope, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.manrope, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.manrope, FontWeight.SemiBold, FontStyle.Normal),
    Font(R.font.manrope, FontWeight.Bold, FontStyle.Normal),
    Font(R.font.manrope, FontWeight.ExtraBold, FontStyle.Normal),
)

val VcMono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Bold, FontStyle.Normal),
)

private val VcTypography = Typography(
    displayLarge = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.6).sp),
    displayMedium = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp),
    displaySmall = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.4).sp),
    headlineLarge = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 28.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = VcSans, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

private fun buildColorScheme(colors: VcColors, dynamicBase: ColorScheme?): ColorScheme {
    val base = dynamicBase ?: if (colors.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        primaryContainer = colors.accentSoft,
        onPrimaryContainer = colors.onAccentSoft,
        secondary = colors.accent,
        onSecondary = colors.onAccent,
        secondaryContainer = colors.accentSoft,
        onSecondaryContainer = colors.onAccentSoft,
        tertiary = colors.accent,
        onTertiary = colors.onAccent,
        background = colors.bg,
        onBackground = colors.text,
        surface = colors.surface,
        onSurface = colors.text,
        surfaceVariant = colors.surfaceRaised,
        onSurfaceVariant = colors.textMuted,
        outline = colors.border,
        outlineVariant = colors.border,
        error = colors.danger,
        onError = if (colors.isDark) colors.bg else Color.White,
        errorContainer = colors.dangerSoft,
        onErrorContainer = colors.danger,
        surfaceContainerLowest = colors.bg,
        surfaceContainerLow = colors.surface,
        surfaceContainer = colors.surface,
        surfaceContainerHigh = colors.surfaceRaised,
        surfaceContainerHighest = colors.surfaceRaised,
        scrim = Color.Black,
    )
}

@Composable
fun VcTheme(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val base = if (dark) DarkVcColors else LightVcColors
    val dynamicScheme: ColorScheme? = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null
    // Dynamic colour borrows Android's accent roles; surfaces and text stay Vcode pine/paper.
    val colors = if (dynamicScheme != null) {
        base.copy(
            accent = dynamicScheme.primary,
            onAccent = dynamicScheme.onPrimary,
            accentSoft = dynamicScheme.primaryContainer,
            onAccentSoft = dynamicScheme.onPrimaryContainer,
        )
    } else base
    val scheme = buildColorScheme(colors, dynamicScheme)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(LocalVcColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = VcTypography,
            content = content,
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
