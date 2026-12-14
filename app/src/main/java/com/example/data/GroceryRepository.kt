package com.example.data

class GroceryRepository(private val groceryDao: GroceryDao) {
    suspend fun replaceLocalItemsMirror(items: List<GroceryItem>) {
        groceryDao.replaceAllItems(items)
    }

    suspend fun replaceLocalCouponsMirror(coupons: List<Coupon>) {
        val uniqueByCode = coupons.distinctBy { it.code.trim().uppercase() }
        groceryDao.replaceAllCoupons(uniqueByCode)
    }
}
