package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Spesa & Budget", appName)
    }

    @Test
    fun `migrate legacy v2 database to v4 without error`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("test-migration-db-v4")
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val legacyDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        legacyDb.execSQL(
            "CREATE TABLE IF NOT EXISTS `grocery_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `price` REAL NOT NULL, `quantity` REAL NOT NULL, `category` TEXT NOT NULL, `isChecked` INTEGER NOT NULL, `storeLocation` TEXT NOT NULL, `estimatedPrice` REAL NOT NULL, `iperalPrice` REAL NOT NULL, `bennetPrice` REAL NOT NULL, `discountAmount` REAL NOT NULL, `comparisonNotes` TEXT NOT NULL)"
        )
        legacyDb.execSQL(
            "CREATE TABLE IF NOT EXISTS `coupons` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `code` TEXT NOT NULL, `description` TEXT NOT NULL, `discountValue` REAL NOT NULL)"
        )
        legacyDb.execSQL("INSERT INTO `coupons` (`code`, `description`, `discountValue`) VALUES ('PROMO10', 'Sconto 1', 1.0)")
        legacyDb.execSQL("INSERT INTO `coupons` (`code`, `description`, `discountValue`) VALUES ('PROMO10', 'Sconto 2', 2.0)")
        legacyDb.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
        legacyDb.execSQL("INSERT OR REPLACE INTO room_master_table (id, identity_hash) VALUES(42, 'ee4128927e878a14e32fd1f1ce9e4358')")
        legacyDb.version = 2
        legacyDb.close()

        val db = Room.databaseBuilder(context, AppDatabase::class.java, "test-migration-db-v4")
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4
            )
            .allowMainThreadQueries()
            .build()

        val items = db.groceryDao().getAllItemsOnce()
        assertEquals(0, items.size)
        db.close()
        dbFile.delete()
        Unit
    }
}
