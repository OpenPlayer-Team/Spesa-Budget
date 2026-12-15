package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Conversion factor for g/ml quantities: the root cause of the "100 g = 100x price" bug. */
class UnitCatalogTest {

    @Test
    fun `grams scale down to kilograms`() {
        assertEquals(0.001, UnitCatalog.quantityFactor("g"), 1e-12)
    }

    @Test
    fun `millilitres scale down to litres`() {
        assertEquals(0.001, UnitCatalog.quantityFactor("ml"), 1e-12)
    }

    @Test
    fun `unit comparison is case insensitive`() {
        assertEquals(0.001, UnitCatalog.quantityFactor("G"), 1e-12)
        assertEquals(0.001, UnitCatalog.quantityFactor("ML"), 1e-12)
    }

    @Test
    fun `pieces packs kg and litres have no scaling`() {
        listOf("pz", "conf", "kg", "L", "").forEach { unit ->
            assertEquals("unit=$unit", 1.0, UnitCatalog.quantityFactor(unit), 1e-12)
        }
    }

    @Test
    fun `unknown unit does not scale`() {
        assertEquals(1.0, UnitCatalog.quantityFactor("bottiglia"), 1e-12)
    }

    @Test
    fun `regression - 100 g of bread at 3 euro per kg costs 0_30 not 300`() {
        val qty = 100.0
        val pricePerKg = 3.0
        assertEquals(0.30, pricePerKg * qty * UnitCatalog.quantityFactor("g"), 1e-9)
    }

    @Test
    fun `normalize maps known units`() {
        assertEquals("pz", UnitCatalog.normalize("pezzo"))
        assertEquals("kg", UnitCatalog.normalize("KG"))
        assertEquals("pz", UnitCatalog.normalize("nessuna-idea"))
    }
}
