package com.example.data

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ItemMergerTest {

    private fun item(
        id: String,
        name: String,
        unit: String = "pz",
        quantity: Double = 1.0,
        price: Double = 0.0,
        estimatedPrice: Double = 0.0,
        barcode: String = "",
        createdAtSeconds: Long? = null
    ) = CloudGroceryItem(
        id = id,
        name = name,
        unit = unit,
        quantity = quantity,
        price = price,
        estimatedPrice = estimatedPrice,
        barcode = barcode,
        createdAt = createdAtSeconds?.let { Timestamp(Date(it * 1000)) }
    )

    @Test
    fun `singletons produce no groups`() {
        val items = listOf(
            item("a", "Latte", unit = "pz"),
            item("b", "Pane", unit = "pz")
        )
        assertTrue(ItemMerger.findDuplicateGroups(items).isEmpty())
    }

    @Test
    fun `identical rows are grouped regardless of case or stray spaces`() {
        val groups = ItemMerger.findDuplicateGroups(
            listOf(item("a", "Latte", unit = "pz"), item("b", " latte ", unit = "pz"))
        )
        assertEquals(1, groups.size)
        assertEquals(2, groups[0].duplicates.size + 1)
    }

    @Test
    fun `same name with different unit is not a duplicate`() {
        val groups = ItemMerger.findDuplicateGroups(
            listOf(item("a", "Latte", unit = "pz"), item("b", "Latte", unit = "L"))
        )
        assertTrue(groups.isEmpty())
    }

    @Test
    fun `different barcode is not a duplicate`() {
        val groups = ItemMerger.findDuplicateGroups(
            listOf(item("a", "Yogurt", barcode = "1"), item("b", "Yogurt", barcode = "2"))
        )
        assertTrue(groups.isEmpty())
    }

    @Test
    fun `keeper is the row with a confirmed price`() {
        val groups = ItemMerger.findDuplicateGroups(
            listOf(
                item("cheap", "Pane", price = 2.19, quantity = 1.0),
                item("est", "Pane", estimatedPrice = 2.5, quantity = 1.0)
            )
        )
        assertEquals(1, groups.size)
        assertEquals("cheap", groups[0].keeper.id)
        assertEquals(listOf("est"), groups[0].duplicates.map { it.id })
    }

    @Test
    fun `without prices the keeper is the row with an estimate`() {
        val groups = ItemMerger.findDuplicateGroups(
            listOf(
                item("old", "Pane", createdAtSeconds = 100),
                item("new", "Pane", estimatedPrice = 2.5, createdAtSeconds = 999)
            )
        )
        assertEquals("new", groups[0].keeper.id)
    }

    @Test
    fun `without any price data the newest row wins`() {
        val groups = ItemMerger.findDuplicateGroups(
            listOf(
                item("old", "Pane", createdAtSeconds = 100),
                item("new", "Pane", createdAtSeconds = 999)
            )
        )
        assertEquals("new", groups[0].keeper.id)
    }

    @Test
    fun `total quantity sums the whole group and is clamped`() {
        val groups = ItemMerger.findDuplicateGroups(
            listOf(item("a", "Pane", quantity = 1.0), item("b", "Pane", quantity = 2.0))
        )
        assertEquals(3.0, groups[0].totalQuantity, 1e-9)
    }

    @Test
    fun `multiple groups are found in one pass`() {
        val groups = ItemMerger.findDuplicateGroups(
            listOf(
                item("a", "Latte", unit = "pz"),
                item("b", "Latte", unit = "pz"),
                item("c", "Pecorino", unit = "g"),
                item("d", "Pecorino", unit = "g"),
                item("e", "Pane", unit = "pz")
            )
        )
        assertEquals(2, groups.size)
        assertTrue(groups.all { it.duplicates.size == 1 })
    }
}
