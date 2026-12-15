package com.example.data

import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey
import org.json.JSONObject

@Entity(tableName = "grocery_items")
data class GroceryItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val price: Double = 0.0,
    val quantity: Double = 1.0,
    val category: String = CategoryCatalog.ALTRO,
    val isChecked: Boolean = false,
    val storeLocation: String = "Esselunga",
    val estimatedPrice: Double = 0.0,
    val iperalPrice: Double = 0.0,
    val bennetPrice: Double = 0.0,
    val discountAmount: Double = 0.0,
    val comparisonNotes: String = "",
    val unit: String = "pz",
    val barcode: String = "",
    val discountDetails: String = "",
    val storePricesJson: String = "{}",
    val cloudId: String = ""
) {
    @Ignore
    fun parsedStorePrices(): Map<String, Double> {
        val result = linkedMapOf<String, Double>()
        if (storePricesJson.isNotBlank() && storePricesJson != "{}") {
            try {
                val obj = JSONObject(storePricesJson)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = obj.optDouble(key, 0.0)
                    if (!value.isNaN() && value > 0.0) {
                        result[key] = value
                    }
                }
            } catch (_: Exception) {
                // fallback below
            }
        }
        if (result.isEmpty()) {
            if (estimatedPrice > 0.0) result["Esselunga"] = estimatedPrice
            if (iperalPrice > 0.0) result["Iperal"] = iperalPrice
            if (bennetPrice > 0.0) result["Bennet"] = bennetPrice
        }
        return result
    }

    @Ignore
    fun priceForChain(chain: String): Double {
        val map = parsedStorePrices()
        val mapped = map.entries.find { it.key.equals(chain, ignoreCase = true) }?.value ?: 0.0
        if (mapped > 0.0) return mapped
        return when {
            chain.equals("Esselunga", ignoreCase = true) -> estimatedPrice
            chain.equals("Iperal", ignoreCase = true) -> iperalPrice
            chain.equals("Bennet", ignoreCase = true) -> bennetPrice
            else -> 0.0
        }
    }

    @Ignore
    fun effectiveUnitPrice(): Double {
        if (price > 0.0) return price
        val storeSpecific = priceForChain(storeLocation)
        if (storeSpecific > 0.0) return storeSpecific
        if (estimatedPrice > 0.0) return estimatedPrice
        return parsedStorePrices().values.filter { it > 0.0 }.minOrNull() ?: 0.0
    }

    @Ignore
    fun quantityFactor(): Double = UnitCatalog.quantityFactor(unit)

    /** Line total = unit price x quantity, scaled to kg/L for g/ml quantities. */
    @Ignore
    fun effectiveLineTotal(): Double = effectiveUnitPrice() * quantity * quantityFactor()

    /** Line price for a chain, scaled like [effectiveLineTotal]. */
    @Ignore
    fun linePriceForChain(chain: String): Double = priceForChain(chain) * quantity * quantityFactor()

    /** Line discount, scaled like [effectiveLineTotal]. */
    @Ignore
    fun discountLineTotal(): Double = discountAmount * quantity * quantityFactor()

    companion object {
        fun encodeStorePrices(prices: Map<String, Double>): String {
            val obj = JSONObject()
            prices.forEach { (k, v) ->
                if (v > 0.0) obj.put(k, v)
            }
            return obj.toString()
        }
    }
}

@Entity(
    tableName = "coupons",
    indices = [Index(value = ["code"], unique = true)]
)
data class Coupon(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val code: String,
    val description: String,
    val discountValue: Double,
    val chain: String = "",
    val cloudId: String = ""
)
