package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface GroceryDao {
    @Query("SELECT * FROM grocery_items ORDER BY name COLLATE NOCASE")
    suspend fun getAllItemsOnce(): List<GroceryItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllItems(items: List<GroceryItem>)

    @Query("DELETE FROM grocery_items")
    suspend fun clearAllItems()

    @Transaction
    suspend fun replaceAllItems(items: List<GroceryItem>) {
        clearAllItems()
        if (items.isNotEmpty()) {
            insertAllItems(items)
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCoupons(coupons: List<Coupon>)

    @Query("DELETE FROM coupons")
    suspend fun clearAllCoupons()

    @Transaction
    suspend fun replaceAllCoupons(coupons: List<Coupon>) {
        clearAllCoupons()
        if (coupons.isNotEmpty()) {
            insertAllCoupons(coupons)
        }
    }
}
