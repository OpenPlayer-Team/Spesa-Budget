package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.data.AppDatabase
import com.example.data.CloudGroceryRepository
import com.example.data.GroceryRepository
import com.example.data.SettingsRepository
import com.example.ui.AppNavigation
import com.example.util.NotificationHelper
import com.example.util.configureAppCheck
import com.example.worker.OffersCheckScheduler

class MainActivity : ComponentActivity() {

    private var openStoresFromIntent by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        // App Check MUST be initialized synchronously with the launch intent before any UI or Firebase calls.
        configureAppCheck(this, intent)

        openStoresFromIntent =
            intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_STORES, false) == true

        val db = AppDatabase.getDatabase(applicationContext)
        val localRepository = GroceryRepository(db.groceryDao())
        val cloudRepository = CloudGroceryRepository(applicationContext)
        val settingsRepository = SettingsRepository(applicationContext)

        OffersCheckScheduler.schedule(applicationContext)

        enableEdgeToEdge()
        setContent {
            AppNavigation(
                cloudRepository = cloudRepository,
                localRepository = localRepository,
                settingsRepository = settingsRepository,
                openStores = openStoresFromIntent
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_STORES, false)) {
            openStoresFromIntent = true
        }
    }
}
