package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.CloudGroceryRepository
import com.example.data.GroceryRepository
import com.example.data.SettingsRepository
import com.example.ui.screens.AddEditItemScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CouponScreen
import com.example.ui.screens.GroceryListScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.StoresScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private fun orderOfRoute(route: String?): Int {
    return when {
        route == "list" -> 0
        route == "coupons" -> 1
        route == "stores" -> 2
        route == "reports" -> 3
        route == "chat" -> 4
        route == "add" || route?.startsWith("edit") == true -> 5
        else -> 0
    }
}

@Composable
fun AppNavigation(
    cloudRepository: CloudGroceryRepository,
    localRepository: GroceryRepository,
    settingsRepository: SettingsRepository,
    openStores: Boolean = false
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val isDarkOverride by settingsRepository.isDarkThemeOverride.collectAsStateWithLifecycle(initialValue = null)

    if (currentUser == null) {
        MyApplicationTheme(darkTheme = isDarkOverride ?: true) {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
        return
    }

    val signedInUser = currentUser!!
    val uid = signedInUser.uid
    val displayName = signedInUser.displayName ?: signedInUser.email ?: "Utente Mercato"

    key(uid) {
        val navController = rememberNavController()
        val viewModel: GroceryViewModel = viewModel(
            key = uid,
            factory = GroceryViewModelFactory(
                cloudRepository = cloudRepository,
                localRepository = localRepository,
                settingsRepository = settingsRepository,
                currentUserId = uid,
                displayName = displayName
            )
        )

        val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
        val useDarkTheme = isDarkTheme ?: true

        val context = LocalContext.current
        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { _ -> }

        LaunchedEffect(Unit) {
            val needed = buildList {
                if (ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            if (needed.isNotEmpty()) {
                permissionLauncher.launch(needed.toTypedArray())
            }
        }

        fun navigateToTab(route: String) {
            navController.navigate(route) {
                popUpTo("list") {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        LaunchedEffect(openStores) {
            if (openStores) {
                navigateToTab("stores")
            }
        }

        MyApplicationTheme(darkTheme = useDarkTheme) {
            NavHost(
                navController = navController,
                startDestination = "list",
                enterTransition = {
                    val forward = orderOfRoute(targetState.destination.route) >= orderOfRoute(initialState.destination.route)
                    slideInHorizontally(
                        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
                    ) { fullWidth ->
                        if (forward) fullWidth / 4 else -fullWidth / 4
                    } + fadeIn(animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing))
                },
                exitTransition = {
                    val forward = orderOfRoute(targetState.destination.route) >= orderOfRoute(initialState.destination.route)
                    slideOutHorizontally(
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                    ) { fullWidth ->
                        if (forward) -fullWidth / 4 else fullWidth / 4
                    } + fadeOut(animationSpec = tween(durationMillis = 220))
                }
            ) {
                composable("list") {
                    GroceryListScreen(
                        viewModel = viewModel,
                        onAddItem = { navController.navigate("add") },
                        onEditItem = { item ->
                            val itemKey = item.cloudId.ifBlank { item.id.toString() }
                            navController.navigate("edit/$itemKey")
                        },
                        onNavigateToCoupons = { navigateToTab("coupons") },
                        onNavigateToStores = { navigateToTab("stores") },
                        onNavigateToReports = { navigateToTab("reports") },
                        onNavigateToChat = { navigateToTab("chat") }
                    )
                }
                composable("add") {
                    AddEditItemScreen(
                        viewModel = viewModel,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
                composable("edit/{itemKey}") { backStackEntry ->
                    val itemKey = backStackEntry.arguments?.getString("itemKey").orEmpty()
                    val items by viewModel.items.collectAsStateWithLifecycle()
                    val itemToEdit = items.find {
                        it.cloudId == itemKey || it.id.toString() == itemKey
                    }
                    AddEditItemScreen(
                        viewModel = viewModel,
                        itemToEdit = itemToEdit,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
                composable("coupons") {
                    CouponScreen(
                        viewModel = viewModel,
                        onNavigateToList = { navigateToTab("list") },
                        onNavigateToStores = { navigateToTab("stores") },
                        onNavigateToReports = { navigateToTab("reports") },
                        onNavigateToChat = { navigateToTab("chat") }
                    )
                }
                composable("stores") {
                    StoresScreen(
                        viewModel = viewModel,
                        onNavigateToList = { navigateToTab("list") },
                        onNavigateToCoupons = { navigateToTab("coupons") },
                        onNavigateToReports = { navigateToTab("reports") },
                        onNavigateToChat = { navigateToTab("chat") }
                    )
                }
                composable("reports") {
                    ReportsScreen(
                        viewModel = viewModel,
                        onNavigateToList = { navigateToTab("list") },
                        onNavigateToCoupons = { navigateToTab("coupons") },
                        onNavigateToStores = { navigateToTab("stores") },
                        onNavigateToChat = { navigateToTab("chat") }
                    )
                }
                composable("chat") {
                    ChatScreen(
                        viewModel = viewModel,
                        onNavigateToList = { navigateToTab("list") },
                        onNavigateToCoupons = { navigateToTab("coupons") },
                        onNavigateToStores = { navigateToTab("stores") },
                        onNavigateToReports = { navigateToTab("reports") }
                    )
                }
            }
        }
    }
}
