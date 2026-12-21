package com.autohedef.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle

private fun Palette.applyTo(base: ColorScheme) = base.copy(
    primary = Color(primary), onPrimary = Color(onPrimary),
    primaryContainer = Color(primaryContainer), onPrimaryContainer = Color(onPrimaryContainer),
    secondary = Color(secondary), onSecondary = Color(onSecondary),
    secondaryContainer = Color(secondaryContainer), onSecondaryContainer = Color(onSecondaryContainer),
    tertiary = Color(tertiary), onTertiary = Color(onTertiary),
    tertiaryContainer = Color(tertiaryContainer), onTertiaryContainer = Color(onTertiaryContainer),
    error = Color(error), onError = Color(onError),
    errorContainer = Color(errorContainer), onErrorContainer = Color(onErrorContainer),
    background = Color(surface), onBackground = Color(onSurface),
    surface = Color(surface), onSurface = Color(onSurface),
    surfaceVariant = Color(surfaceVariant), onSurfaceVariant = Color(onSurfaceVariant),
    surfaceTint = Color(primary),
    surfaceContainerLowest = Color(containerLowest), surfaceContainerLow = Color(containerLow),
    surfaceContainer = Color(container), surfaceContainerHigh = Color(containerHigh),
    surfaceContainerHighest = Color(containerHighest),
    outline = Color(outline), outlineVariant = Color(outlineVariant),
)

@Composable
fun AutoHedefTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkPalette.applyTo(darkColorScheme())
        else -> LightPalette.applyTo(lightColorScheme())
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/** Saat ve sayılar değişirken yerleşim oynamasın. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")
