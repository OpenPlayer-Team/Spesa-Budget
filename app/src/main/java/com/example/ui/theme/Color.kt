package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Light palette — "Mercato" warm paper & deep basil
val MercatoLightPrimary = Color(0xFF1B6A43)
val MercatoLightOnPrimary = Color(0xFFFFFFFF)
val MercatoLightPrimaryContainer = Color(0xFFB7F0CB)
val MercatoLightOnPrimaryContainer = Color(0xFF00391F)
val MercatoLightSecondary = Color(0xFF4C6355)
val MercatoLightSecondaryContainer = Color(0xFFCEE9D6)
val MercatoLightOnSecondaryContainer = Color(0xFF0A2A18)
val MercatoLightTertiary = Color(0xFFD96B27)
val MercatoLightTertiaryContainer = Color(0xFFFFE1CC)
val MercatoLightOnTertiaryContainer = Color(0xFF451900)
val MercatoLightBackground = Color(0xFFFAF6EE)
val MercatoLightOnBackground = Color(0xFF1C1B16)
val MercatoLightSurface = Color(0xFFFFFDF7)
val MercatoLightOnSurface = Color(0xFF1C1B16)
val MercatoLightSurfaceVariant = Color(0xFFEDE8DC)
val MercatoLightOnSurfaceVariant = Color(0xFF4A473F)
val MercatoLightSurfaceContainerLowest = Color(0xFFFFFFFF)
val MercatoLightSurfaceContainerLow = Color(0xFFFAF7F0)
val MercatoLightSurfaceContainer = Color(0xFFF4F1E8)
val MercatoLightSurfaceContainerHigh = Color(0xFFEEEAE0)
val MercatoLightSurfaceContainerHighest = Color(0xFFE8E4D9)
val MercatoLightOutline = Color(0xFF7C786C)
val MercatoLightOutlineVariant = Color(0xFFCEC9BA)
val MercatoLightError = Color(0xFFBA1A1A)

// Dark palette — Native Minimal Dark Mode with Mint Green (primary) & Discount Orange (tertiary)
val MercatoDarkPrimary = Color(0xFF4EE09E)
val MercatoDarkOnPrimary = Color(0xFF003821)
val MercatoDarkPrimaryContainer = Color(0xFF0E4D31)
val MercatoDarkOnPrimaryContainer = Color(0xFFB5F7D4)
val MercatoDarkSecondary = Color(0xFF9ACBB3)
val MercatoDarkSecondaryContainer = Color(0xFF283B31)
val MercatoDarkTertiary = Color(0xFFFFA24C)
val MercatoDarkTertiaryContainer = Color(0xFF4A2B0E)
val MercatoDarkOnTertiaryContainer = Color(0xFFFFDDBF)
val MercatoDarkBackground = Color(0xFF111311)
val MercatoDarkSurface = Color(0xFF181A18)
val MercatoDarkOnSurface = Color(0xFFECEEEB)
val MercatoDarkSurfaceVariant = Color(0xFF2B2F2B)
val MercatoDarkOnSurfaceVariant = Color(0xFFB8BEB6)
val MercatoDarkSurfaceContainerLowest = Color(0xFF0C0E0C)
val MercatoDarkSurfaceContainerLow = Color(0xFF1A1C1A)
val MercatoDarkSurfaceContainer = Color(0xFF202320)
val MercatoDarkSurfaceContainerHigh = Color(0xFF2A2E2A)
val MercatoDarkSurfaceContainerHighest = Color(0xFF343834)
val MercatoDarkOutline = Color(0xFF7E857D)
val MercatoDarkOutlineVariant = Color(0xFF383E37)

object GroceryColors {
    val CategoryBlue = Color(0xFF2196F3)
    val CategoryPink = Color(0xFFE91E63)
    val CategoryOrange = Color(0xFFFF9800)
    val CategorySkyBlue = Color(0xFF03A9F4)
    val CategoryCyan = Color(0xFF00BCD4)
    val CategoryBrown = Color(0xFF8D6E63)
    val CategoryTeal = Color(0xFF00BFA5)
    val CategoryPurple = Color(0xFFAB47BC)
    val CategorySlate = Color(0xFF78909C)
    val CategoryLime = Color(0xFF9CCC65)
    val CategoryGrey = Color(0xFF9E9E9E)
    val PaletteOrange = Color(0xFFFFA24C)
    val PaletteTealExtra = Color(0xFF4EE09E)
    val PaletteViolet = Color(0xFFAB47BC)

    val CardCorner = RoundedCornerShape(22.dp)
    val ButtonCorner = RoundedCornerShape(16.dp)
    val HeaderIconSize = 40.dp
    val PillCorner = RoundedCornerShape(50)

    fun chartPalette(): List<Color> = listOf(
        PaletteTealExtra,
        PaletteOrange,
        CategoryBlue,
        CategoryPink,
        CategorySkyBlue,
        CategoryCyan,
        CategoryPurple,
        CategoryLime,
        CategoryBrown,
        CategorySlate
    )
}
