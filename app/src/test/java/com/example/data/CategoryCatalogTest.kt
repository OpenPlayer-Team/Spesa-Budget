package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryCatalogTest {

    @Test
    fun `normalize maps italian keywords to canonical categories`() {
        assertEquals(CategoryCatalog.LATTICINI, CategoryCatalog.normalize("latte"))
        assertEquals(CategoryCatalog.FRUTTA_E_VERDURA, CategoryCatalog.normalize("ortofrutta"))
        assertEquals(CategoryCatalog.FRUTTA_E_VERDURA, CategoryCatalog.smartNormalize("pomodori", null))
        assertEquals(CategoryCatalog.CARNE_E_PESCE, CategoryCatalog.normalize("petto di pollo"))
        assertEquals(CategoryCatalog.PANE_E_FORNO, CategoryCatalog.normalize("pane caldo"))
        assertEquals(CategoryCatalog.PANE_E_FORNO, CategoryCatalog.smartNormalize("focaccia", null))
        assertEquals(CategoryCatalog.BEVANDE, CategoryCatalog.normalize("acqua minerale"))
        assertEquals(CategoryCatalog.PULIZIA_CASA, CategoryCatalog.normalize("detersivo piatti"))
    }

    @Test
    fun `normalize is case insensitive and tolerant`() {
        assertEquals(CategoryCatalog.DISPENSA, CategoryCatalog.normalize("  PASTA  "))
    }

    @Test
    fun `unknown input falls back to ALTRO`() {
        assertEquals(CategoryCatalog.ALTRO, CategoryCatalog.normalize(null))
        assertEquals(CategoryCatalog.ALTRO, CategoryCatalog.normalize(""))
        assertEquals(CategoryCatalog.ALTRO, CategoryCatalog.normalize("objets mystérieux"))
    }

    @Test
    fun `exact category names round-trip`() {
        CategoryCatalog.ALL.forEach { category ->
            assertEquals(category, CategoryCatalog.normalize(category))
        }
    }

    @Test
    fun `smartNormalize infers category from product name when raw is unknown`() {
        assertEquals(CategoryCatalog.LATTICINI, CategoryCatalog.smartNormalize("Parmigiano Reggiano", null))
        assertEquals(CategoryCatalog.PANE_E_FORNO, CategoryCatalog.smartNormalize("Pane integrale", "altro"))
    }

    @Test
    fun `smartNormalize trusts an already valid raw category`() {
        assertEquals(CategoryCatalog.BEVANDE, CategoryCatalog.smartNormalize("qualcosa di strano", "Bevande"))
    }
}
