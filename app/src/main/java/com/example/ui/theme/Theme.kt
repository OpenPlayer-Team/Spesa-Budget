package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val LightColorScheme = lightColorScheme(
    primary = MercatoLightPrimary,
    onPrimary = MercatoLightOnPrimary,
    primaryContainer = MercatoLightPrimaryContainer,
    onPrimaryContainer = MercatoLightOnPrimaryContainer,
    secondary = MercatoLightSecondary,
    secondaryContainer = MercatoLightSecondaryContainer,
    onSecondaryContainer = MercatoLightOnSecondaryContainer,
    tertiary = MercatoLightTertiary,
    tertiaryContainer = MercatoLightTertiaryContainer,
    onTertiaryContainer = MercatoLightOnTertiaryContainer,
    background = MercatoLightBackground,
    onBackground = MercatoLightOnBackground,
    surface = MercatoLightSurface,
    onSurface = MercatoLightOnSurface,
    surfaceVariant = MercatoLightSurfaceVariant,
    onSurfaceVariant = MercatoLightOnSurfaceVariant,
    surfaceContainerLowest = MercatoLightSurfaceContainerLowest,
    surfaceContainerLow = MercatoLightSurfaceContainerLow,
    surfaceContainer = MercatoLightSurfaceContainer,
    surfaceContainerHigh = MercatoLightSurfaceContainerHigh,
    surfaceContainerHighest = MercatoLightSurfaceContainerHighest,
    outline = MercatoLightOutline,
    outlineVariant = MercatoLightOutlineVariant,
    error = MercatoLightError
)

private val DarkColorScheme = darkColorScheme(
    primary = MercatoDarkPrimary,
    onPrimary = MercatoDarkOnPrimary,
    primaryContainer = MercatoDarkPrimaryContainer,
    onPrimaryContainer = MercatoDarkOnPrimaryContainer,
    secondary = MercatoDarkSecondary,
    secondaryContainer = MercatoDarkSecondaryContainer,
    tertiary = MercatoDarkTertiary,
    tertiaryContainer = MercatoDarkTertiaryContainer,
    onTertiaryContainer = MercatoDarkOnTertiaryContainer,
    background = MercatoDarkBackground,
    onBackground = MercatoDarkOnSurface,
    surface = MercatoDarkSurface,
    onSurface = MercatoDarkOnSurface,
    surfaceVariant = MercatoDarkSurfaceVariant,
    onSurfaceVariant = MercatoDarkOnSurfaceVariant,
    surfaceContainerLowest = MercatoDarkSurfaceContainerLowest,
    surfaceContainerLow = MercatoDarkSurfaceContainerLow,
    surfaceContainer = MercatoDarkSurfaceContainer,
    surfaceContainerHigh = MercatoDarkSurfaceContainerHigh,
    surfaceContainerHighest = MercatoDarkSurfaceContainerHighest,
    outline = MercatoDarkOutline,
    outlineVariant = MercatoDarkOutlineVariant,
    error = MercatoLightError
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
