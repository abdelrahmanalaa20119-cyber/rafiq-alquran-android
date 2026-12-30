package com.example.rafiqalquran.data.prayer

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Supplies a single foreground coarse fix. Implementations must not persist coordinates. */
interface DeviceLocationProvider {
    suspend fun currentLocation(): DeviceLocationResult
}

/**
 * One-shot platform location provider.
 *
 * Only ACCESS_COARSE_LOCATION is checked and requested by the UI. The manager is asked for a
 * single update, the listener is removed on the first fix, cancellation or timeout, and the result
 * lives only in the caller's in-memory state.
 */
class AndroidDeviceLocationProvider(
    private val context: Context,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
) : DeviceLocationProvider {

    override suspend fun currentLocation(): DeviceLocationResult {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return DeviceLocationResult.PermissionDenied
        }

        val manager = context.getSystemService(LocationManager::class.java)
            ?: return DeviceLocationResult.Unavailable

        val enabledProviders = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
        ).filter { provider ->
            runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        }
        if (enabledProviders.isEmpty()) {
            return DeviceLocationResult.ServicesDisabled
        }

        return withTimeoutOrNull(timeoutMillis) {
            awaitSingleLocation(manager, enabledProviders.first())
        } ?: DeviceLocationResult.Unavailable
    }

    private suspend fun awaitSingleLocation(
        manager: LocationManager,
        provider: String,
    ): DeviceLocationResult = suspendCancellableCoroutine { continuation ->
        var delivered = false
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (delivered || !continuation.isActive) return
                delivered = true
                manager.removeUpdates(this)
                if (location.latitude !in -90.0..90.0 || location.longitude !in -180.0..180.0) {
                    continuation.resume(DeviceLocationResult.Unavailable)
                } else {
                    continuation.resume(
                        DeviceLocationResult.Success(
                            DeviceLocation(location.latitude, location.longitude),
                        ),
                    )
                }
            }

            @Deprecated("Required by the API 26 LocationListener interface")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

            override fun onProviderEnabled(provider: String) = Unit

            override fun onProviderDisabled(provider: String) {
                if (!delivered && continuation.isActive) {
                    delivered = true
                    manager.removeUpdates(this)
                    continuation.resume(DeviceLocationResult.ServicesDisabled)
                }
            }
        }

        continuation.invokeOnCancellation {
            manager.removeUpdates(listener)
        }

        try {
            manager.requestLocationUpdates(
                provider,
                0L,
                0f,
                listener,
                Looper.getMainLooper(),
            )
        } catch (error: SecurityException) {
            manager.removeUpdates(listener)
            if (continuation.isActive) continuation.resume(DeviceLocationResult.PermissionDenied)
        } catch (error: IllegalArgumentException) {
            manager.removeUpdates(listener)
            if (continuation.isActive) continuation.resume(DeviceLocationResult.Unavailable)
        }
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 12_000L
    }
}
