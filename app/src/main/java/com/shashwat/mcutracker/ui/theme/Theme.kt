package com.shashwat.mcutracker.ui.theme

import android.app.Activity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.shashwat.mcutracker.data.HeroThemeKey

data class HeroPalette(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val darkBg: Color,
    val darkSurface: Color,
    val darkSurface2: Color,
    val darkBorder: Color
)

private val palettes = mapOf(
    HeroThemeKey.STARK to HeroPalette(
        primary = Color(0xFFFBBF24),
        secondary = Color(0xFFEF4444),
        accent = Color(0xFFFCD34D),
        darkBg = Color(0xFF090A0F),
        darkSurface = Color(0xFF151822),
        darkSurface2 = Color(0xFF1E2333),
        darkBorder = Color(0xFF334155)
    ),
    HeroThemeKey.ASGARD to HeroPalette(
        primary = Color(0xFF38BDF8),
        secondary = Color(0xFF818CF8),
        accent = Color(0xFF7DD3FC),
        darkBg = Color(0xFF080F1A),
        darkSurface = Color(0xFF121E36),
        darkSurface2 = Color(0xFF1E293B),
        darkBorder = Color(0xFF334155)
    ),
    HeroThemeKey.HULK to HeroPalette(
        primary = Color(0xFF22C55E),
        secondary = Color(0xFF854D0E),
        accent = Color(0xFF4ADE80),
        darkBg = Color(0xFF061308),
        darkSurface = Color(0xFF0E2A14),
        darkSurface2 = Color(0xFF143A1C),
        darkBorder = Color(0xFF166534)
    ),
    HeroThemeKey.WAKANDA to HeroPalette(
        primary = Color(0xFFA855F7),
        secondary = Color(0xFFF59E0B),
        accent = Color(0xFFC084FC),
        darkBg = Color(0xFF0F0817),
        darkSurface = Color(0xFF23143A),
        darkSurface2 = Color(0xFF2E1B4A),
        darkBorder = Color(0xFF581C87)
    ),
    HeroThemeKey.SANCTUM to HeroPalette(
        primary = Color(0xFFF43F5E),
        secondary = Color(0xFF8B5CF6),
        accent = Color(0xFFFB7185),
        darkBg = Color(0xFF11040A),
        darkSurface = Color(0xFF26101B),
        darkSurface2 = Color(0xFF331624),
        darkBorder = Color(0xFF881337)
    ),
    HeroThemeKey.DOOMSDAY to HeroPalette(
        primary = Color(0xFF84CC16),
        secondary = Color(0xFF475569),
        accent = Color(0xFFA3E635),
        darkBg = Color(0xFF080A08),
        darkSurface = Color(0xFF141A14),
        darkSurface2 = Color(0xFF1A241A),
        darkBorder = Color(0xFF365314)
    ),
    HeroThemeKey.SPIDERVERSE to HeroPalette(
        primary = Color(0xFFEF4444),
        secondary = Color(0xFF3B82F6),
        accent = Color(0xFFF87171),
        darkBg = Color(0xFF0F0202),
        darkSurface = Color(0xFF260A0A),
        darkSurface2 = Color(0xFF331010),
        darkBorder = Color(0xFF7F1D1D)
    )
)

fun heroPalette(key: HeroThemeKey): HeroPalette = palettes[key] ?: palettes.getValue(HeroThemeKey.STARK)

private fun buildColorScheme(key: HeroThemeKey, lightMode: Boolean): ColorScheme {
    val p = heroPalette(key)
    return if (lightMode) {
        lightColorScheme(
            primary = p.primary,
            onPrimary = Color(0xFF0B0E14),
            secondary = p.secondary,
            onSecondary = Color.White,
            tertiary = p.accent,
            background = Color(0xFFF8FAFC),
            onBackground = Color(0xFF0F172A),
            surface = Color.White,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFF1F5F9),
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0xFFCBD5E1),
            error = Color(0xFFDC2626)
        )
    } else {
        darkColorScheme(
            primary = p.primary,
            onPrimary = Color(0xFF05070D),
            secondary = p.secondary,
            onSecondary = Color.White,
            tertiary = p.accent,
            background = p.darkBg,
            onBackground = Color(0xFFF8FAFC),
            surface = p.darkSurface,
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = p.darkSurface2,
            onSurfaceVariant = Color(0xFF9DB4D1),
            outline = p.darkBorder,
            error = Color(0xFFEF4444)
        )
    }
}

@Composable
fun McuTrackerTheme(
    heroTheme: HeroThemeKey,
    lightMode: Boolean,
    content: @Composable () -> Unit
) {
    val colorScheme = buildColorScheme(heroTheme, lightMode)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = colorScheme.background.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = colorScheme.background.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = lightMode
            controller.isAppearanceLightNavigationBars = lightMode
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
