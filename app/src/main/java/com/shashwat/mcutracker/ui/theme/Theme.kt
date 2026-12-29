package com.shashwat.mcutracker.ui.theme

import android.app.Activity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.shashwat.mcutracker.R
import com.shashwat.mcutracker.data.HeroThemeKey

val OrbitronFontFamily = FontFamily(
    Font(R.font.orbitron_regular, FontWeight.Normal),
    Font(R.font.orbitron_semibold, FontWeight.SemiBold),
    Font(R.font.orbitron_bold, FontWeight.Bold),
    Font(R.font.orbitron_extrabold, FontWeight.ExtraBold),
    Font(R.font.orbitron_black, FontWeight.Black)
)

private val McuTypography = Typography(
    displayLarge = TextStyle(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Black, fontSize = 32.sp, lineHeight = 36.sp),
    headlineLarge = TextStyle(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Black, fontSize = 24.sp, lineHeight = 29.sp),
    headlineMedium = TextStyle(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, lineHeight = 25.sp),
    titleLarge = TextStyle(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    titleSmall = TextStyle(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    bodySmall = TextStyle(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 15.sp),
    labelLarge = TextStyle(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp),
    labelMedium = TextStyle(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp),
    labelSmall = TextStyle(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 9.sp)
)

@Immutable
data class HeroPalette(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val accent2: Color,
    val glow: Color,
    val bg: Color,
    val bg2: Color,
    val card: Color,
    val card2: Color,
    val text: Color,
    val muted: Color,
    val border: Color,
    val gridLine: Color,
    val gold: Color,
    val success: Color = Color(0xFF10B981),
    val danger: Color = Color(0xFFEF4444),
    val isLight: Boolean = false
)

// Exact values from website css/themes.css
private val darkPalettes = mapOf(
    HeroThemeKey.CAP to HeroPalette(
        primary = Color(0xFF3B82F6),
        secondary = Color(0xFFEF4444),
        accent = Color(0xFF60A5FA),
        accent2 = Color(0xFF93C5FD),
        glow = Color(0x4D3B82F6),
        bg = Color(0xFF060B18),
        bg2 = Color(0xFF0C152B),
        card = Color(0xFF101C36),
        card2 = Color(0xFF17274A),
        text = Color(0xFFF8FAFC),
        muted = Color(0xFF93C5FD),
        border = Color(0xFF1E3A8A),
        gridLine = Color(0x0D60A5FA),
        gold = Color(0xFFE2E8F0)
    ),
    HeroThemeKey.ASGARD to HeroPalette(
        primary = Color(0xFF38BDF8),
        secondary = Color(0xFF818CF8),
        accent = Color(0xFF38BDF8),
        accent2 = Color(0xFF7DD3FC),
        glow = Color(0x4D38BDF8),
        bg = Color(0xFF080F1A),
        bg2 = Color(0xFF0F172A),
        card = Color(0xFF121E36),
        card2 = Color(0xFF1E293B),
        text = Color(0xFFF8FAFC),
        muted = Color(0xFF94A3B8),
        border = Color(0xFF334155),
        gridLine = Color(0x0D38BDF8),
        gold = Color(0xFFFBBF24)
    ),
    HeroThemeKey.HULK to HeroPalette(
        primary = Color(0xFF22C55E),
        secondary = Color(0xFF854D0E),
        accent = Color(0xFF22C55E),
        accent2 = Color(0xFF4ADE80),
        glow = Color(0x4D22C55E),
        bg = Color(0xFF061308),
        bg2 = Color(0xFF0A1F0E),
        card = Color(0xFF0E2A14),
        card2 = Color(0xFF143A1C),
        text = Color(0xFFDCFCE7),
        muted = Color(0xFF86EFAC),
        border = Color(0xFF166534),
        gridLine = Color(0x0D22C55E),
        gold = Color(0xFFFBBF24)
    ),
    HeroThemeKey.WAKANDA to HeroPalette(
        primary = Color(0xFFA855F7),
        secondary = Color(0xFFF59E0B),
        accent = Color(0xFFA855F7),
        accent2 = Color(0xFFC084FC),
        glow = Color(0x4DA855F7),
        bg = Color(0xFF0F0817),
        bg2 = Color(0xFF1A0F29),
        card = Color(0xFF23143A),
        card2 = Color(0xFF2E1B4A),
        text = Color(0xFFF3E8FF),
        muted = Color(0xFFD8B4FE),
        border = Color(0xFF581C87),
        gridLine = Color(0x0DA855F7),
        gold = Color(0xFFFBBF24)
    ),
    HeroThemeKey.SANCTUM to HeroPalette(
        primary = Color(0xFFF43F5E),
        secondary = Color(0xFF8B5CF6),
        accent = Color(0xFFF43F5E),
        accent2 = Color(0xFFFB7185),
        glow = Color(0x4DF43F5E),
        bg = Color(0xFF11040A),
        bg2 = Color(0xFF1C0A13),
        card = Color(0xFF26101B),
        card2 = Color(0xFF331624),
        text = Color(0xFFFFE4E6),
        muted = Color(0xFFFDA4AF),
        border = Color(0xFF881337),
        gridLine = Color(0x0DF43F5E),
        gold = Color(0xFFFBBF24)
    ),
    // Exact Doomsday values from website css/themes.css
    HeroThemeKey.DOOMSDAY to HeroPalette(
        primary = Color(0xFF64748B),
        secondary = Color(0xFF84CC16),
        accent = Color(0xFF84CC16),
        accent2 = Color(0xFFA3E635),
        glow = Color(0x4D84CC16),
        bg = Color(0xFF080A08),
        bg2 = Color(0xFF0F140F),
        card = Color(0xFF141A14),
        card2 = Color(0xFF1A241A),
        text = Color(0xFFF1F5F9),
        muted = Color(0xFF94A3B8),
        border = Color(0xFF334155),
        gridLine = Color(0x0D84CC16),
        gold = Color(0xFFA3E635)
    ),
    HeroThemeKey.SPIDERVERSE to HeroPalette(
        primary = Color(0xFFEF4444),
        secondary = Color(0xFF3B82F6),
        accent = Color(0xFFEF4444),
        accent2 = Color(0xFFF87171),
        glow = Color(0x4DEF4444),
        bg = Color(0xFF0F0202),
        bg2 = Color(0xFF1A0505),
        card = Color(0xFF260A0A),
        card2 = Color(0xFF331010),
        text = Color(0xFFFEE2E2),
        muted = Color(0xFFFCA5A5),
        border = Color(0xFF7F1D1D),
        gridLine = Color(0x0DEF4444),
        gold = Color(0xFFFBBF24)
    ),
    HeroThemeKey.DEADPOOL to HeroPalette(
        primary = Color(0xFFDC2626),
        secondary = Color(0xFFFACC15),
        accent = Color(0xFFEF4444),
        accent2 = Color(0xFFF87171),
        glow = Color(0x4DDC2626),
        bg = Color(0xFF0B0505),
        bg2 = Color(0xFF160909),
        card = Color(0xFF1E0D0D),
        card2 = Color(0xFF2A1212),
        text = Color(0xFFFEF2F2),
        muted = Color(0xFFFCA5A5),
        border = Color(0xFF7F1D1D),
        gridLine = Color(0x0DDC2626),
        gold = Color(0xFFFACC15)
    ),
    HeroThemeKey.LOKI to HeroPalette(
        primary = Color(0xFF10B981),
        secondary = Color(0xFFD97706),
        accent = Color(0xFF34D399),
        accent2 = Color(0xFFFBBF24),
        glow = Color(0x4D10B981),
        bg = Color(0xFF050E0B),
        bg2 = Color(0xFF0B1C16),
        card = Color(0xFF0F261E),
        card2 = Color(0xFF16352A),
        text = Color(0xFFECFDF5),
        muted = Color(0xFF6EE7B7),
        border = Color(0xFF065F46),
        gridLine = Color(0x0D10B981),
        gold = Color(0xFFFBBF24)
    )
)

fun heroPalette(key: HeroThemeKey, lightMode: Boolean = false): HeroPalette {
    val base = darkPalettes[key] ?: darkPalettes.getValue(HeroThemeKey.CAP)
    if (!lightMode) return base
    // Light mode preserves selected hero accent exactly like css/themes.css body.light-mode
    return base.copy(
        bg = Color(0xFFF8FAFC),
        bg2 = Color(0xFFFFFFFF),
        card = Color(0xFFFFFFFF),
        card2 = Color(0xFFF1F5F9),
        text = Color(0xFF0F172A),
        muted = Color(0xFF475569),
        border = Color(0xFFCBD5E1),
        gridLine = Color(0x0D000000),
        isLight = true
    )
}

val LocalHeroPalette = staticCompositionLocalOf { heroPalette(HeroThemeKey.CAP, false) }

private fun buildColorScheme(p: HeroPalette): ColorScheme {
    return if (p.isLight) {
        lightColorScheme(
            primary = p.accent,
            onPrimary = Color(0xFF0B0E14),
            secondary = p.secondary,
            onSecondary = Color.White,
            tertiary = p.accent2,
            background = p.bg,
            onBackground = p.text,
            surface = p.card,
            onSurface = p.text,
            surfaceVariant = p.card2,
            onSurfaceVariant = p.muted,
            outline = p.border,
            error = Color(0xFFDC2626)
        )
    } else {
        darkColorScheme(
            primary = p.accent,
            onPrimary = Color(0xFF05070D),
            secondary = p.secondary,
            onSecondary = Color.White,
            tertiary = p.accent2,
            background = p.bg,
            onBackground = p.text,
            surface = p.card,
            onSurface = p.text,
            surfaceVariant = p.card2,
            onSurfaceVariant = p.muted,
            outline = p.border,
            error = p.danger
        )
    }
}

@Composable
fun McuTrackerTheme(
    heroTheme: HeroThemeKey,
    lightMode: Boolean,
    content: @Composable () -> Unit
) {
    val palette = heroPalette(heroTheme, lightMode)
    val colorScheme = buildColorScheme(palette)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = lightMode
            controller.isAppearanceLightNavigationBars = lightMode
        }
    }

    CompositionLocalProvider(LocalHeroPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = McuTypography,
            content = content
        )
    }
}
