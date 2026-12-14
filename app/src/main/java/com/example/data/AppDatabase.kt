package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [GroceryItem::class, Coupon::class], version = 4, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun groceryDao(): GroceryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE grocery_items ADD COLUMN iperalPrice REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE grocery_items ADD COLUMN bennetPrice REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE grocery_items ADD COLUMN discountAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE grocery_items ADD COLUMN comparisonNotes TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    DELETE FROM coupons
                    WHERE id NOT IN (
                        SELECT MIN(id) FROM coupons GROUP BY code
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_coupons_code ON coupons(code)")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE grocery_items ADD COLUMN unit TEXT NOT NULL DEFAULT 'pz'")
                db.execSQL("ALTER TABLE grocery_items ADD COLUMN barcode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE grocery_items ADD COLUMN discountDetails TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE grocery_items ADD COLUMN storePricesJson TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("ALTER TABLE grocery_items ADD COLUMN cloudId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE coupons ADD COLUMN chain TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE coupons ADD COLUMN cloudId TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "grocery-db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
