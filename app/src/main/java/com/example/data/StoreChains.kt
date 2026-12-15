package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.GroceryColors

data class ChainInfo(
    val name: String,
    val typeLabel: String,
    val accent: Color,
    val openingHours: String = "08:00 – 21:00",
    val isDiscount: Boolean = false
)

object ChainCatalog {
    val ALL: List<ChainInfo> = listOf(
        ChainInfo("Esselunga", "Superstore", GroceryColors.CategoryOrange, "07:30 – 21:00", isDiscount = false),
        ChainInfo("Iperal", "Supermercato", GroceryColors.CategoryCyan, "08:00 – 20:30", isDiscount = false),
        ChainInfo("Bennet", "Ipermercato", GroceryColors.CategoryTeal, "08:30 – 21:00", isDiscount = false),
        ChainInfo("Lidl", "Discount", GroceryColors.CategoryBlue, "08:00 – 21:30", isDiscount = true),
        ChainInfo("Eurospin", "Discount", GroceryColors.CategoryPurple, "08:30 – 20:30", isDiscount = true),
        ChainInfo("MD", "Discount", GroceryColors.CategorySlate, "08:30 – 20:30", isDiscount = true),
        ChainInfo("In's", "Discount", GroceryColors.CategoryLime, "08:30 – 20:00", isDiscount = true),
        ChainInfo("Conad", "Supermercato", GroceryColors.CategoryPink, "08:00 – 20:30", isDiscount = false),
        ChainInfo("Coop", "Supermercato", GroceryColors.CategoryBrown, "08:00 – 21:00", isDiscount = false),
        ChainInfo("Carrefour", "Ipermercato", GroceryColors.CategorySkyBlue, "08:00 – 22:00", isDiscount = false)
    )

    val DEFAULT_SELECTED: List<String> = listOf("Esselunga", "Iperal", "Bennet", "Lidl", "Eurospin")

    fun accentFor(chainName: String): Color {
        return ALL.find { it.name.equals(chainName.trim(), ignoreCase = true) }?.accent
            ?: GroceryColors.CategoryTeal
    }

    fun infoFor(chainName: String): ChainInfo? {
        return ALL.find { it.name.equals(chainName.trim(), ignoreCase = true) }
    }

    fun normalizeSelection(chains: List<String>): List<String> {
        val validNames = ALL.map { it.name }.toSet()
        val cleaned = chains.mapNotNull { candidate ->
            validNames.find { it.equals(candidate.trim(), ignoreCase = true) }
        }.distinct()
        return if (cleaned.isEmpty()) DEFAULT_SELECTED else cleaned
    }
}

object UnitCatalog {
    val ALL: List<String> = listOf("pz", "kg", "g", "L", "ml", "conf")

    fun normalize(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return ALL.find { it.equals(trimmed, ignoreCase = true) } ?: "pz"
    }

    /**
     * Prices are estimated per base unit (piece, kg or L). Quantities expressed
     * in g or ml must be scaled to kg/L before being multiplied by a unit price,
     * otherwise a "100 g" item would count as 100 units (e.g. €3 x 100 = €300).
     */
    fun quantityFactor(unit: String): Double =
        if (unit.equals("g", ignoreCase = true) || unit.equals("ml", ignoreCase = true)) 0.001 else 1.0
}
