package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Line-total pricing must scale g/ml quantities to kg/L (see UnitCatalog.quantityFactor)
 * and respect the price priority: confirmed price > store price > estimate.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GroceryItemPricingTest {

    @Test
    fun `confirmed price wins over estimate`() {
        val item = GroceryItem(name = "Pane", price = 2.19, estimatedPrice = 9.99, unit = "kg", quantity = 1.0)
        assertEquals(2.19, item.effectiveUnitPrice(), 1e-9)
        assertEquals(2.19, item.effectiveLineTotal(), 1e-9)
    }

    @Test
    fun `regression - 100 g item totals 0_3 not 300`() {
        val item = GroceryItem(name = "Pecorino", estimatedPrice = 3.0, unit = "g", quantity = 100.0)
        assertEquals(3.0, item.effectiveUnitPrice(), 1e-9)
        assertEquals(0.30, item.effectiveLineTotal(), 1e-9)
    }

    @Test
    fun `500 ml at 1_50 per litre totals 0_75`() {
        val item = GroceryItem(name = "Panna", estimatedPrice = 1.5, unit = "ml", quantity = 500.0)
        assertEquals(0.75, item.effectiveLineTotal(), 1e-9)
    }

    @Test
    fun `kilogram quantity has factor one`() {
        val item = GroceryItem(name = "Pane", estimatedPrice = 2.19, unit = "kg", quantity = 2.0)
        assertEquals(4.38, item.effectiveLineTotal(), 1e-9)
    }

    @Test
    fun `line price for chain uses legacy per-chain fields`() {
        val item = GroceryItem(name = "Latte", iperalPrice = 1.76, bennetPrice = 1.89, unit = "L", quantity = 2.0)
        assertEquals(3.52, item.linePriceForChain("Iperal"), 1e-9)
        assertEquals(3.78, item.linePriceForChain("Bennet"), 1e-9)
        // estimatedPrice is the Esselunga fallback
        assertEquals(0.0, item.linePriceForChain("Lidl"), 1e-9)
    }

    @Test
    fun `line price for chain is scaled for grams`() {
        val item = GroceryItem(name = "Pecorino", bennetPrice = 3.0, unit = "g", quantity = 100.0)
        assertEquals(0.30, item.linePriceForChain("Bennet"), 1e-9)
    }

    @Test
    fun `discount line total scales like the price`() {
        val item = GroceryItem(name = "Pane", discountAmount = 0.60, unit = "g", quantity = 100.0)
        assertEquals(0.06, item.discountLineTotal(), 1e-9)
    }

    @Test
    fun `store prices json is parsed and used per chain`() {
        val item = GroceryItem(
            name = "Pane",
            storePricesJson = """{"Esselunga":2.0,"Iperal":2.2}""",
            unit = "kg",
            quantity = 1.0
        )
        assertEquals(2.0, item.priceForChain("Esselunga"), 1e-9)
        assertEquals(2.2, item.priceForChain("Iperal"), 1e-9)
        assertEquals(2.2, item.priceForChain("iperal"), 1e-9) // case-insensitive
        assertEquals(2.0, item.effectiveLineTotal(), 1e-9) // storeLocation default = Esselunga
    }

    @Test
    fun `invalid store prices are ignored`() {
        val item = GroceryItem(
            name = "Pane",
            storePricesJson = """{"Esselunga":-1.0,"Iperal":0.0,"Bennet":2.5}""",
            unit = "kg",
            quantity = 1.0
        )
        assertEquals(0.0, item.priceForChain("Esselunga"), 1e-9)
        assertEquals(0.0, item.priceForChain("Iperal"), 1e-9)
        assertEquals(2.5, item.priceForChain("Bennet"), 1e-9)
    }

    @Test
    fun `malformed store prices json falls back without crashing`() {
        val item = GroceryItem(
            name = "Pane",
            storePricesJson = "non-json",
            estimatedPrice = 2.19,
            unit = "kg",
            quantity = 1.0
        )
        assertEquals(2.19, item.effectiveLineTotal(), 1e-9)
    }
}
