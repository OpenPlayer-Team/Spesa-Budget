package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

object LocationHelper {
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocationStr(context: Context): String? {
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCoarse) return null

        return withTimeoutOrNull(3_000L) {
            try {
                val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
                val location = suspendCancellableCoroutine<Location?> { continuation ->
                    fusedLocationClient.lastLocation
                        .addOnSuccessListener { loc: Location? ->
                            if (continuation.isActive) continuation.resume(loc)
                        }
                        .addOnFailureListener {
                            if (continuation.isActive) continuation.resume(null)
                        }
                        .addOnCanceledListener {
                            if (continuation.isActive) continuation.resume(null)
                        }
                } ?: return@withTimeoutOrNull null

                withContext(Dispatchers.IO) {
                    val addressList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        suspendCancellableCoroutine { cont ->
                            val geocoder = Geocoder(context, Locale.ITALY)
                            geocoder.getFromLocation(location.latitude, location.longitude, 1) { addresses ->
                                if (cont.isActive) cont.resume(addresses)
                            }
                        }
                    } else {
                        val geocoder = Geocoder(context, Locale.ITALY)
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(location.latitude, location.longitude, 1)
                    }

                    addressList?.firstOrNull()?.let { address ->
                        address.locality ?: address.subAdminArea ?: address.adminArea
                    }
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
