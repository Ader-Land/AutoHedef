package com.autohedef.ui.theme

/** Duvar kâğıdı rengi olmayan telefonlar (Android 8–11) için okul laciverti kaynaklı renkler. */
data class Palette(
    val primary: Long, val onPrimary: Long, val primaryContainer: Long, val onPrimaryContainer: Long,
    val secondary: Long, val onSecondary: Long, val secondaryContainer: Long, val onSecondaryContainer: Long,
    val tertiary: Long, val onTertiary: Long, val tertiaryContainer: Long, val onTertiaryContainer: Long,
    val error: Long, val onError: Long, val errorContainer: Long, val onErrorContainer: Long,
    val surface: Long, val onSurface: Long, val surfaceVariant: Long, val onSurfaceVariant: Long,
    val containerLowest: Long, val containerLow: Long, val container: Long,
    val containerHigh: Long, val containerHighest: Long,
    val outline: Long, val outlineVariant: Long,
)

val LightPalette = Palette(
    primary = 0xFF00497F, onPrimary = 0xFFFFFFFF, primaryContainer = 0xFFD2E4FF, onPrimaryContainer = 0xFF001C37,
    secondary = 0xFF526070, onSecondary = 0xFFFFFFFF, secondaryContainer = 0xFFD5E4F7, onSecondaryContainer = 0xFF0F1D2A,
    tertiary = 0xFF7A5200, onTertiary = 0xFFFFFFFF, tertiaryContainer = 0xFFFFDEA8, onTertiaryContainer = 0xFF271900,
    error = 0xFFB3261E, onError = 0xFFFFFFFF, errorContainer = 0xFFF9DEDC, onErrorContainer = 0xFF410E0B,
    surface = 0xFFF8F9FC, onSurface = 0xFF191C20, surfaceVariant = 0xFFDFE3EB, onSurfaceVariant = 0xFF43474E,
    containerLowest = 0xFFFFFFFF, containerLow = 0xFFF2F4F8, container = 0xFFECEFF3,
    containerHigh = 0xFFE6E9ED, containerHighest = 0xFFE1E3E8,
    outline = 0xFF73777F, outlineVariant = 0xFFC3C7CF,
)

val DarkPalette = Palette(
    primary = 0xFFA0CAFF, onPrimary = 0xFF003259, primaryContainer = 0xFF00497F, onPrimaryContainer = 0xFFD2E4FF,
    secondary = 0xFFB9C8DA, onSecondary = 0xFF243240, secondaryContainer = 0xFF3A4857, onSecondaryContainer = 0xFFD5E4F7,
    tertiary = 0xFFF5BD5B, onTertiary = 0xFF412D00, tertiaryContainer = 0xFF5D4200, onTertiaryContainer = 0xFFFFDEA8,
    error = 0xFFF2B8B5, onError = 0xFF601410, errorContainer = 0xFF8C1D18, onErrorContainer = 0xFFF9DEDC,
    surface = 0xFF111418, onSurface = 0xFFE1E2E8, surfaceVariant = 0xFF43474E, onSurfaceVariant = 0xFFC3C7CF,
    containerLowest = 0xFF0C0E13, containerLow = 0xFF191C20, container = 0xFF1D2024,
    containerHigh = 0xFF272A2F, containerHighest = 0xFF32353A,
    outline = 0xFF8D9199, outlineVariant = 0xFF43474E,
)
