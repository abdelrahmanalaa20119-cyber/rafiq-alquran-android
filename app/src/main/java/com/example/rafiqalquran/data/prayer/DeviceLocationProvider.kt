package com.example.rafiqalquran.data.prayer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Supplies a single foreground coarse fix. Implementations must not persist coordinates. */
interface DeviceLocationProvider {
    suspend fun currentLocation(): DeviceLocationResult
}

/**
 * The narrow platform surface used by [AndroidDeviceLocationProvider].
 *
 * The production implementation only asks the network provider, which is the supported coarse
 * provider on Android. Tests use the same contract to verify provider selection, errors and
 * listener cleanup without requesting permissions or using a device.
 */
internal interface CoarseLocationService {
    val isLocationEnabled: Boolean

    fun isNetworkProviderEnabled(): Boolean

    fun requestCoarseLocationUpdates(listener: LocationListener)

    fun removeUpdates(listener: LocationListener)
}

/**
 * One-shot foreground coarse location provider.
 *
 * Only ACCESS_COARSE_LOCATION is checked. The provider never asks for GPS or passive updates; if
 * the network/coarse provider is unavailable it returns [DeviceLocationResult.Unavailable] and the
 * UI keeps the manual city fallback. The listener is removed on the first fix, timeout,
 * cancellation and every error path.
 */
class AndroidDeviceLocationProvider internal constructor(
    context: Context,
    private val timeoutMillis: Long,
    private val serviceProvider: (Context) -> CoarseLocationService?,
) : DeviceLocationProvider {

    constructor(
        context: Context,
        timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
    ) : this(
        context = context,
        timeoutMillis = timeoutMillis,
        serviceProvider = { applicationContext ->
            applicationContext.getSystemService(LocationManager::class.java)?.let { manager ->
                AndroidCoarseLocationService(applicationContext, manager)
            }
        },
    )

    private val context: Context = context.applicationContext

    override suspend fun currentLocation(): DeviceLocationResult {
        if (!hasCoarsePermission()) return DeviceLocationResult.PermissionDenied

        val service = serviceProvider(context) ?: return DeviceLocationResult.Unavailable
        if (!service.isLocationEnabled) return DeviceLocationResult.ServicesDisabled
        if (!service.isNetworkProviderEnabled()) return DeviceLocationResult.Unavailable

        return withTimeoutOrNull(timeoutMillis) {
            awaitSingleLocation(service)
        } ?: DeviceLocationResult.Unavailable
    }

    private fun hasCoarsePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    private suspend fun awaitSingleLocation(
        service: CoarseLocationService,
    ): DeviceLocationResult = suspendCancellableCoroutine { continuation ->
        var delivered = false
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (delivered || !continuation.isActive) return
                delivered = true
                service.removeUpdates(this)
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
                if (delivered || !continuation.isActive) return
                delivered = true
                service.removeUpdates(this)
                continuation.resume(
                    if (service.isLocationEnabled) {
                        DeviceLocationResult.Unavailable
                    } else {
                        DeviceLocationResult.ServicesDisabled
                    },
                )
            }
        }

        continuation.invokeOnCancellation {
            service.removeUpdates(listener)
        }

        try {
            service.requestCoarseLocationUpdates(listener)
        } catch (error: SecurityException) {
            service.removeUpdates(listener)
            if (continuation.isActive) {
                continuation.resume(
                    if (hasCoarsePermission()) {
                        DeviceLocationResult.Unavailable
                    } else {
                        DeviceLocationResult.PermissionDenied
                    },
                )
            }
        } catch (error: Exception) {
            service.removeUpdates(listener)
            if (continuation.isActive) continuation.resume(DeviceLocationResult.Unavailable)
        }
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 12_000L
    }
}

private class AndroidCoarseLocationService(
    private val context: Context,
    private val manager: LocationManager,
) : CoarseLocationService {

    override val isLocationEnabled: Boolean
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { manager.isLocationEnabled }.getOrDefault(false)
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                Settings.Secure.getInt(
                    context.contentResolver,
                    Settings.Secure.LOCATION_MODE,
                    Settings.Secure.LOCATION_MODE_OFF,
                ) != Settings.Secure.LOCATION_MODE_OFF
            }.getOrDefault(false)
        }

    override fun isNetworkProviderEnabled(): Boolean =
        runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }
            .getOrDefault(false)

    // The provider checks coarse permission before calling this and handles SecurityException
    // if the permission is revoked between the check and the platform call.
    @SuppressLint("MissingPermission")
    override fun requestCoarseLocationUpdates(listener: LocationListener) {
        manager.requestLocationUpdates(
            LocationManager.NETWORK_PROVIDER,
            0L,
            0f,
            listener,
            Looper.getMainLooper(),
        )
    }

    override fun removeUpdates(listener: LocationListener) {
        manager.removeUpdates(listener)
    }
}
