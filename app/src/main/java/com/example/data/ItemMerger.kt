package com.example.data

import java.util.Locale

/**
 * Pure grouping logic for duplicate grocery items. Firestore can end up with
 * duplicate rows when two adds race each other before the first item syncs
 * back; this decides which row to keep and which to delete.
 */
object ItemMerger {

    data class DuplicateItemGroup(
        val keeper: CloudGroceryItem,
        val duplicates: List<CloudGroceryItem>,
        /** Sum of every quantity in the group (keeper included), clamped to safe bounds. */
        val totalQuantity: Double
    )

    fun groupKey(item: CloudGroceryItem): String =
        "${item.name.trim().lowercase(Locale.ROOT)}|${item.unit.lowercase(Locale.ROOT)}|${item.barcode}"

    /** Groups with 2+ items sharing [groupKey]; singletons are ignored. */
    fun findDuplicateGroups(items: List<CloudGroceryItem>): List<DuplicateItemGroup> =
        items
            .groupBy { groupKey(it) }
            .values
            .filter { it.size > 1 }
            .map { group ->
                // Keep the row with the richest price data, break ties on the oldest row.
                val keeper = group.maxWithOrNull(
                    compareBy(
                        { it.price > 0.0 },
                        { it.estimatedPrice > 0.0 },
                        { it.storePrices.isNotEmpty() },
                        { it.createdAt?.seconds ?: 0L }
                    )
                ) ?: group.first()
                DuplicateItemGroup(
                    keeper = keeper,
                    duplicates = group.filter { it.id != keeper.id },
                    totalQuantity = group.sumOf { it.quantity }.coerceIn(0.01, 1000.0)
                )
            }
}
