package com.yiqiu.shirohaquiz.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.yiqiu.shirohaquiz.state.QuizRepository

private val LightColors = lightColorScheme(
    primary = ShirohaColors.BrandPrimary,
    onPrimary = ShirohaColors.TextOnBrand,
    secondary = ShirohaColors.BrandSecondary,
    background = ShirohaColors.BgApp,
    onBackground = ShirohaColors.TextPrimary,
    surface = ShirohaColors.BgElevated,
    onSurface = ShirohaColors.TextPrimary,
    onSurfaceVariant = ShirohaColors.TextSecondary,
    outline = ShirohaColors.LineSoft
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF89A7FF),
    onPrimary = Color(0xFF0F172A),
    secondary = Color(0xFFB7C8FF),
    background = ShirohaColors.BgDeepFocus,
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF13203A),
    onSurface = Color(0xFFF8FAFC),
    onSurfaceVariant = Color(0xFFB8C2D6),
    outline = Color(0x33D7DEEA)
)

@Composable
fun ShirohaQuizTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    ShirohaColors.isDarkMode = darkTheme

    val base = if (darkTheme) DarkColors else LightColors
    val choice = QuizRepository.palette
    val context = androidx.compose.ui.platform.LocalContext.current
    val seed = when {
        choice == "dynamic" && android.os.Build.VERSION.SDK_INT >= 31 ->
            if (darkTheme) androidx.compose.material3.dynamicDarkColorScheme(context).primary
            else androidx.compose.material3.dynamicLightColorScheme(context).primary
        choice.matches(Regex("#[0-9a-fA-F]{6}")) -> Color(android.graphics.Color.parseColor(choice))
        else -> null
    }
    val accent = seed?.let { readableAccent(it, darkTheme) }
    ShirohaColors.accent = accent
    ShirohaColors.accentSurface = accent?.let { lerp(base.surface, it, if (darkTheme) .22f else .11f) }
    val scheme = if (accent == null) base else base.copy(
        primary = accent, secondary = accent, surfaceVariant = ShirohaColors.CardMuted, primaryContainer = ShirohaColors.BrandPrimarySoft,
        onPrimaryContainer = accent, secondaryContainer = ShirohaColors.BrandPrimarySoft,
        onSecondaryContainer = accent, onSecondary = base.onPrimary,
        background = lerp(base.background, accent, .03f)
    )
    MaterialTheme(
        colorScheme = scheme,
        typography = ShirohaTypography,
        content = content
    )
}

internal fun readableAccent(seed: Color, dark: Boolean): Color {
    var result = seed
    while (if (dark) result.luminance() < .40f else result.luminance() > .18f) {
        result = lerp(result, if (dark) Color.White else Color.Black, .06f)
    }
    return result
}
