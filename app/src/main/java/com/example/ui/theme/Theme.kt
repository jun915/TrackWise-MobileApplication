package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class AppThemePreset(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val darkBg: Color,
    val darkSurface: Color,
    val darkSurfaceCard: Color,
    val lightBg: Color,
    val lightSurface: Color,
    val lightSurfaceVariant: Color,
    val darkGradient: List<Color>,
    val lightGradient: List<Color>
)

val CuratedAppThemes: List<AppThemePreset> = listOf(
    AppThemePreset(
        id = "Default Violet",
        displayName = "Royal Violet",
        subtitle = "Signature violet & cyan",
        primary = Color(0xFF7C3AED),
        secondary = Color(0xFF06B6D4),
        tertiary = Color(0xFFEC4899),
        darkBg = Color(0xFF0B0A14),
        darkSurface = Color(0xFF131122),
        darkSurfaceCard = Color(0xFF1E1B33),
        lightBg = Color(0xFFF6F4FF),
        lightSurface = Color(0xFFFFFFFF),
        lightSurfaceVariant = Color(0xFFECE8FF),
        darkGradient = listOf(Color(0xFF1D0B33), Color(0xFF0C0418), Color(0xFF03010A)),
        lightGradient = listOf(Color(0xFFE9D5FF), Color(0xFFF5F3FF), Color(0xFFFFFFFF))
    ),
    AppThemePreset(
        id = "Ocean Blue",
        displayName = "Ocean Slate",
        subtitle = "Crisp cobalt & sky",
        primary = Color(0xFF2563EB),
        secondary = Color(0xFF0EA5E9),
        tertiary = Color(0xFF10B981),
        darkBg = Color(0xFF090D16),
        darkSurface = Color(0xFF0F172A),
        darkSurfaceCard = Color(0xFF1E293B),
        lightBg = Color(0xFFF1F5F9),
        lightSurface = Color(0xFFFFFFFF),
        lightSurfaceVariant = Color(0xFFE2E8F0),
        darkGradient = listOf(Color(0xFF0F172A), Color(0xFF0B1120), Color(0xFF070A13)),
        lightGradient = listOf(Color(0xFFDBEAFE), Color(0xFFF1F5F9), Color(0xFFFFFFFF))
    ),
    AppThemePreset(
        id = "Forest Green",
        displayName = "Emerald Forest",
        subtitle = "Calm botanical green",
        primary = Color(0xFF059669),
        secondary = Color(0xFF14B8A6),
        tertiary = Color(0xFFF59E0B),
        darkBg = Color(0xFF040A08),
        darkSurface = Color(0xFF081410),
        darkSurfaceCard = Color(0xFF0E221B),
        lightBg = Color(0xFFF0FDF4),
        lightSurface = Color(0xFFFFFFFF),
        lightSurfaceVariant = Color(0xFFDCFCE7),
        darkGradient = listOf(Color(0xFF063A25), Color(0xFF021B10), Color(0xFF010704)),
        lightGradient = listOf(Color(0xFFA7F3D0), Color(0xFFECFDF5), Color(0xFFFFFFFF))
    ),
    AppThemePreset(
        id = "Sunset Orange",
        displayName = "Sunset Terracotta",
        subtitle = "Warm amber & coral",
        primary = Color(0xFFEA580C),
        secondary = Color(0xFFF59E0B),
        tertiary = Color(0xFFE11D48),
        darkBg = Color(0xFF0C0805),
        darkSurface = Color(0xFF160F0A),
        darkSurfaceCard = Color(0xFF241810),
        lightBg = Color(0xFFFFF7ED),
        lightSurface = Color(0xFFFFFFFF),
        lightSurfaceVariant = Color(0xFFFFEDD5),
        darkGradient = listOf(Color(0xFF4A1A05), Color(0xFF210901), Color(0xFF080200)),
        lightGradient = listOf(Color(0xFFFFEDD5), Color(0xFFFFF7ED), Color(0xFFFFFFFF))
    ),
    AppThemePreset(
        id = "Crimson Red",
        displayName = "Crimson Velvet",
        subtitle = "Bold ruby & rose",
        primary = Color(0xFFDC2626),
        secondary = Color(0xFFEC4899),
        tertiary = Color(0xFFF97316),
        darkBg = Color(0xFF0C0507),
        darkSurface = Color(0xFF160A0D),
        darkSurfaceCard = Color(0xFF241014),
        lightBg = Color(0xFFFFF1F2),
        lightSurface = Color(0xFFFFFFFF),
        lightSurfaceVariant = Color(0xFFFFE4E6),
        darkGradient = listOf(Color(0xFF450614), Color(0xFF1C0106), Color(0xFF070001)),
        lightGradient = listOf(Color(0xFFFECDD3), Color(0xFFFFF1F2), Color(0xFFFFFFFF))
    ),
    AppThemePreset(
        id = "Midnight Indigo",
        displayName = "Midnight Indigo",
        subtitle = "Deep astral focus",
        primary = Color(0xFF4F46E5),
        secondary = Color(0xFF38BDF8),
        tertiary = Color(0xFFA855F7),
        darkBg = Color(0xFF060918),
        darkSurface = Color(0xFF0E142D),
        darkSurfaceCard = Color(0xFF192247),
        lightBg = Color(0xFFEEF2FF),
        lightSurface = Color(0xFFFFFFFF),
        lightSurfaceVariant = Color(0xFFE0E7FF),
        darkGradient = listOf(Color(0xFF1E1B4B), Color(0xFF0C0F29), Color(0xFF050714)),
        lightGradient = listOf(Color(0xFFC7D2FE), Color(0xFFEEF2FF), Color(0xFFFFFFFF))
    ),
    AppThemePreset(
        id = "Golden Amber",
        displayName = "Golden Amber",
        subtitle = "Rich honey & teal",
        primary = Color(0xFFD97706),
        secondary = Color(0xFF0D9488),
        tertiary = Color(0xFFEA580C),
        darkBg = Color(0xFF0E0B05),
        darkSurface = Color(0xFF191308),
        darkSurfaceCard = Color(0xFF291F0D),
        lightBg = Color(0xFFFFFBEB),
        lightSurface = Color(0xFFFFFFFF),
        lightSurfaceVariant = Color(0xFFFEF3C7),
        darkGradient = listOf(Color(0xFF451A03), Color(0xFF1F0C02), Color(0xFF0A0501)),
        lightGradient = listOf(Color(0xFFFDE68A), Color(0xFFFFFBEB), Color(0xFFFFFFFF))
    ),
    AppThemePreset(
        id = "Rose Quartz",
        displayName = "Rose Quartz",
        subtitle = "Soft magenta & orchid",
        primary = Color(0xFFDB2777),
        secondary = Color(0xFF8B5CF6),
        tertiary = Color(0xFFF43F5E),
        darkBg = Color(0xFF10060C),
        darkSurface = Color(0xFF1C0B15),
        darkSurfaceCard = Color(0xFF2E1222),
        lightBg = Color(0xFFFDF2F8),
        lightSurface = Color(0xFFFFFFFF),
        lightSurfaceVariant = Color(0xFFFCE7F3),
        darkGradient = listOf(Color(0xFF500724), Color(0xFF240412), Color(0xFF0A0105)),
        lightGradient = listOf(Color(0xFFFBCFE8), Color(0xFFFDF2F8), Color(0xFFFFFFFF))
    )
)

fun resolveThemePreset(accent: String): AppThemePreset {
    val clean = accent.trim()
    return CuratedAppThemes.firstOrNull {
        it.id.equals(clean, ignoreCase = true) || it.displayName.equals(clean, ignoreCase = true)
    } ?: CuratedAppThemes.first()
}

fun createTypography(fontSize: String, fontStyle: String): Typography {
    // Unified scaling is applied cleanly via LocalDensity.fontScale in MyApplicationTheme
    // so both MaterialTheme.typography and explicit .sp sizes scale identically without double-scaling.
    val multiplier = 1.0f

    val family = when (fontStyle) {
        "Sans Serif" -> FontFamily.SansSerif
        "Serif" -> FontFamily.Serif
        "Monospace" -> FontFamily.Monospace
        "Cursive" -> FontFamily.Cursive
        else -> FontFamily.Default
    }

    return Typography(
        displayLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (57 * multiplier).sp,
            lineHeight = (64 * multiplier).sp,
            letterSpacing = (-0.25).sp
        ),
        displayMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (45 * multiplier).sp,
            lineHeight = (52 * multiplier).sp,
            letterSpacing = 0.sp
        ),
        displaySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (36 * multiplier).sp,
            lineHeight = (44 * multiplier).sp,
            letterSpacing = 0.sp
        ),
        headlineLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (32 * multiplier).sp,
            lineHeight = (40 * multiplier).sp,
            letterSpacing = 0.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (28 * multiplier).sp,
            lineHeight = (36 * multiplier).sp,
            letterSpacing = 0.sp
        ),
        headlineSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (24 * multiplier).sp,
            lineHeight = (32 * multiplier).sp,
            letterSpacing = 0.sp
        ),
        titleLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (22 * multiplier).sp,
            lineHeight = (28 * multiplier).sp,
            letterSpacing = 0.sp
        ),
        titleMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = (16 * multiplier).sp,
            lineHeight = (24 * multiplier).sp,
            letterSpacing = 0.15.sp
        ),
        titleSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = (14 * multiplier).sp,
            lineHeight = (20 * multiplier).sp,
            letterSpacing = 0.1.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (16 * multiplier).sp,
            lineHeight = (24 * multiplier).sp,
            letterSpacing = 0.5.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (14 * multiplier).sp,
            lineHeight = (20 * multiplier).sp,
            letterSpacing = 0.25.sp
        ),
        bodySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (12 * multiplier).sp,
            lineHeight = (16 * multiplier).sp,
            letterSpacing = 0.4.sp
        ),
        labelLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = (14 * multiplier).sp,
            lineHeight = (20 * multiplier).sp,
            letterSpacing = 0.1.sp
        ),
        labelMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = (12 * multiplier).sp,
            lineHeight = (16 * multiplier).sp,
            letterSpacing = 0.5.sp
        ),
        labelSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = (11 * multiplier).sp,
            lineHeight = (16 * multiplier).sp,
            letterSpacing = 0.5.sp
        )
    )
}

fun getThemeGradientColors(themeAccent: String, darkTheme: Boolean, amoledDark: Boolean = false): List<Color> {
    if (darkTheme && amoledDark) {
        return listOf(Color(0xFF000000), Color(0xFF050507), Color(0xFF000000))
    }
    val preset = resolveThemePreset(themeAccent)
    return if (darkTheme) preset.darkGradient else preset.lightGradient
}

fun buildPreviewColorScheme(
    themeAccent: String,
    darkTheme: Boolean,
    amoledDark: Boolean = false
): ColorScheme {
    val preset = resolveThemePreset(themeAccent)
    return if (darkTheme) {
        darkColorScheme(
            primary = preset.primary,
            onPrimary = Color.White,
            primaryContainer = preset.primary.copy(alpha = 0.18f),
            onPrimaryContainer = Color(0xFFF8FAFC),
            secondary = preset.secondary,
            onSecondary = Color(0xFF082F49),
            secondaryContainer = preset.secondary.copy(alpha = 0.18f),
            onSecondaryContainer = Color(0xFFECFEFF),
            tertiary = preset.tertiary,
            onTertiary = Color.White,
            tertiaryContainer = preset.tertiary.copy(alpha = 0.18f),
            onTertiaryContainer = Color(0xFFFCE7F3),
            background = if (amoledDark) Color(0xFF000000) else preset.darkBg,
            onBackground = Color(0xFFF1F5F9),
            surface = if (amoledDark) Color(0xFF0A0A0D) else preset.darkSurface,
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = if (amoledDark) Color(0xFF16161C) else preset.darkSurfaceCard,
            onSurfaceVariant = Color(0xFFCBD5E1),
            outline = if (amoledDark) Color(0xFF33333F) else Color(0xFF475569)
        )
    } else {
        lightColorScheme(
            primary = preset.primary,
            onPrimary = Color.White,
            primaryContainer = preset.primary.copy(alpha = 0.14f),
            onPrimaryContainer = preset.primary,
            secondary = preset.secondary,
            onSecondary = Color.White,
            secondaryContainer = preset.secondary.copy(alpha = 0.14f),
            onSecondaryContainer = Color(0xFF0F172A),
            tertiary = preset.tertiary,
            onTertiary = Color.White,
            tertiaryContainer = preset.tertiary.copy(alpha = 0.14f),
            onTertiaryContainer = Color(0xFF500724),
            background = preset.lightBg,
            onBackground = Color(0xFF0F172A),
            surface = preset.lightSurface,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = preset.lightSurfaceVariant,
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0xFF94A3B8)
        )
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeAccent: String = "Default Violet",
    fontSize: String = "Medium",
    fontStyle: String = "Default",
    dynamicColor: Boolean = false,
    amoledDark: Boolean = false,
    bgType: String = "none",
    bgColorName: String = "",
    bgGradientName: String = "",
    bgImageName: String = "",
    content: @Composable () -> Unit,
) {
    val preset = resolveThemePreset(themeAccent)

    var primaryColor = preset.primary
    var secondaryColor = preset.secondary
    var tertiaryColor = preset.tertiary

    // Optionally adapt brand hues when user explicitly sets a themed solid/gradient/photo canvas
    if (!dynamicColor) {
        if (bgType == "color") {
            val name = bgColorName.lowercase()
            if (name.contains("lavender") || name.contains("purple") || name.contains("plum")) {
                primaryColor = Color(0xFF8B5CF6); secondaryColor = Color(0xFFD946EF); tertiaryColor = Color(0xFF06B6D4)
            } else if (name.contains("sky") || name.contains("ocean") || name.contains("periwinkle")) {
                primaryColor = Color(0xFF2563EB); secondaryColor = Color(0xFF06B6D4); tertiaryColor = Color(0xFF6366F1)
            } else if (name.contains("mint") || name.contains("forest") || name.contains("sage") || name.contains("olive")) {
                primaryColor = Color(0xFF10B981); secondaryColor = Color(0xFF14B8A6); tertiaryColor = Color(0xFFF59E0B)
            } else if (name.contains("rose") || name.contains("burgundy") || name.contains("crimson")) {
                primaryColor = Color(0xFFEF4444); secondaryColor = Color(0xFFEC4899); tertiaryColor = Color(0xFFF97316)
            } else if (name.contains("amber") || name.contains("rust") || name.contains("peach") || name.contains("terracotta") || name.contains("coral") || name.contains("gold") || name.contains("bronze")) {
                primaryColor = Color(0xFFF97316); secondaryColor = Color(0xFFF59E0B); tertiaryColor = Color(0xFFEF4444)
            } else if (name.contains("teal") || name.contains("marine")) {
                primaryColor = Color(0xFF0D9488); secondaryColor = Color(0xFF0891B2); tertiaryColor = Color(0xFF059669)
            }
        } else if (bgType == "gradient") {
            val name = bgGradientName.lowercase()
            if (name.contains("sunset")) {
                primaryColor = Color(0xFFF97316); secondaryColor = Color(0xFFEF4444); tertiaryColor = Color(0xFFF59E0B)
            } else if (name.contains("ocean")) {
                primaryColor = Color(0xFF0284C7); secondaryColor = Color(0xFF0891B2); tertiaryColor = Color(0xFF0D9488)
            } else if (name.contains("emerald") || name.contains("forest")) {
                primaryColor = Color(0xFF059669); secondaryColor = Color(0xFF10B981); tertiaryColor = Color(0xFF84CC16)
            } else if (name.contains("aurora")) {
                primaryColor = Color(0xFF7C3AED); secondaryColor = Color(0xFF6366F1); tertiaryColor = Color(0xFFEC4899)
            } else if (name.contains("cosmic")) {
                primaryColor = Color(0xFF8B5CF6); secondaryColor = Color(0xFFD946EF); tertiaryColor = Color(0xFFEF4444)
            } else if (name.contains("volcanic") || name.contains("ash")) {
                primaryColor = Color(0xFF64748B); secondaryColor = Color(0xFF71717A); tertiaryColor = Color(0xFF3B82F6)
            } else if (name.contains("royal") || name.contains("silk")) {
                primaryColor = Color(0xFF6D28D9); secondaryColor = Color(0xFFDB2777); tertiaryColor = Color(0xFF2563EB)
            }
        } else if (bgType == "image") {
            val url = bgImageName.lowercase()
            if (url.contains("forest") || url.contains("wood") || url.contains("grass") || url.contains("leaves") || url.contains("olive") || url.contains("green")) {
                primaryColor = Color(0xFF10B981); secondaryColor = Color(0xFF14B8A6); tertiaryColor = Color(0xFFF59E0B)
            } else if (url.contains("sunset") || url.contains("desert") || url.contains("sand") || url.contains("orange") || url.contains("gold") || url.contains("rust")) {
                primaryColor = Color(0xFFF97316); secondaryColor = Color(0xFFF59E0B); tertiaryColor = Color(0xFFEF4444)
            } else if (url.contains("beach") || url.contains("ocean") || url.contains("sea") || url.contains("water") || url.contains("sky") || url.contains("blue")) {
                primaryColor = Color(0xFF0EA5E9); secondaryColor = Color(0xFF06B6D4); tertiaryColor = Color(0xFF6366F1)
            } else if (url.contains("lavender") || url.contains("flower") || url.contains("purple") || url.contains("rose")) {
                primaryColor = Color(0xFF8B5CF6); secondaryColor = Color(0xFFEC4899); tertiaryColor = Color(0xFF0EA5E9)
            }
        }
    }

    // Sync legacy mutable brand globals so existing screens referencing BrandViolet/Cyan/Pink stay cohesive
    BrandViolet = primaryColor
    BrandCyan = secondaryColor
    BrandPink = tertiaryColor

    val baseDarkScheme = darkColorScheme(
        primary = primaryColor,
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = primaryColor.copy(alpha = 0.16f),
        onPrimaryContainer = Color(0xFFEDE9FE),
        secondary = secondaryColor,
        onSecondary = Color(0xFF083344),
        secondaryContainer = Color(0xFF083344),
        onSecondaryContainer = Color(0xFFECFEFF),
        tertiary = tertiaryColor,
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFF500724),
        onTertiaryContainer = Color(0xFFFCE7F3),
        background = if (amoledDark) Color(0xFF000000) else preset.darkBg,
        onBackground = Color(0xFFF1F5F9),
        surface = if (amoledDark) Color(0xFF0A0A0D) else preset.darkSurface,
        onSurface = Color(0xFFF1F5F9),
        surfaceVariant = if (amoledDark) Color(0xFF16161C) else preset.darkSurfaceCard,
        onSurfaceVariant = Color(0xFFCBD5E1),
        outline = if (amoledDark) Color(0xFF33333F) else Color(0xFF475569)
    )

    val baseLightScheme = lightColorScheme(
        primary = primaryColor,
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = primaryColor.copy(alpha = 0.15f),
        onPrimaryContainer = Color(0xFF1E1B4B),
        secondary = secondaryColor,
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFECFEFF),
        onSecondaryContainer = Color(0xFF164E63),
        tertiary = tertiaryColor,
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFCE7F3),
        onTertiaryContainer = Color(0xFF500724),
        background = preset.lightBg,
        onBackground = Color(0xFF0F172A),
        surface = preset.lightSurface,
        onSurface = Color(0xFF0F172A),
        surfaceVariant = preset.lightSurfaceVariant,
        onSurfaceVariant = Color(0xFF475569),
        outline = Color(0xFF94A3B8)
    )

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) {
                val dyn = dynamicDarkColorScheme(context)
                if (amoledDark) {
                    dyn.copy(
                        background = Color(0xFF000000),
                        surface = Color(0xFF0A0A0D),
                        surfaceVariant = Color(0xFF16161C)
                    )
                } else dyn
            } else {
                dynamicLightColorScheme(context)
            }
        }
        darkTheme -> baseDarkScheme
        else -> baseLightScheme
    }

    val trackWiseShapes = remember {
        Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(20.dp),
            extraLarge = RoundedCornerShape(24.dp)
        )
    }

    val typography = remember(fontSize, fontStyle) {
        createTypography(fontSize, fontStyle)
    }

    val baseDensity = LocalDensity.current
    val systemFontScale = baseDensity.fontScale
    val inAppMultiplier = com.example.ui.fontSizePresetMultiplier(fontSize)
    val effectiveFontScale = (systemFontScale * inAppMultiplier).coerceIn(0.82f, 1.85f)
    val adaptiveDensity = remember(baseDensity.density, effectiveFontScale) {
        Density(density = baseDensity.density, fontScale = effectiveFontScale)
    }

    CompositionLocalProvider(
        LocalDensity provides adaptiveDensity,
        com.example.ui.LocalSystemFontScale provides systemFontScale,
        com.example.ui.LocalEffectiveFontScale provides effectiveFontScale,
        com.example.ui.LocalIsLargeFont provides (effectiveFontScale >= 1.25f),
        com.example.ui.LocalIsExtraLargeFont provides (effectiveFontScale >= 1.45f)
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = trackWiseShapes,
            content = content
        )
    }
}
