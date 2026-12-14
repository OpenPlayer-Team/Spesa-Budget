package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.CloudGroceryRepository
import com.example.data.GroceryRepository
import com.example.data.SettingsRepository

class GroceryViewModelFactory(
    private val cloudRepository: CloudGroceryRepository,
    private val localRepository: GroceryRepository,
    private val settingsRepository: SettingsRepository? = null,
    private val currentUserId: String,
    private val displayName: String = ""
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GroceryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return GroceryViewModel(
                cloudRepo = cloudRepository,
                localRepository = localRepository,
                settingsRepository = settingsRepository,
                currentUserId = currentUserId,
                displayName = displayName
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
