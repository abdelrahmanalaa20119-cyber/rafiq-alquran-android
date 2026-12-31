package com.example.rafiqalquran.data.prayer

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AndroidDeviceLocationProviderTest {

    private val application: Application = ApplicationProvider.getApplicationContext()
    private lateinit var service: FakeCoarseLocationService
    private lateinit var provider: AndroidDeviceLocationProvider

    @Before
    fun setUp() {
        shadowOf(application).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        service = FakeCoarseLocationService()
        provider = AndroidDeviceLocationProvider(
            context = application,
            timeoutMillis = 1_000L,
            serviceProvider = { service },
        )
    }

    @Test
    fun coarsePermissionWithNetworkProviderReturnsTheDeviceFix() = runBlocking {
        val request = async { provider.currentLocation() }
        service.awaitRequested()
        service.deliver(latitude = 30.0444, longitude = 31.2357)

        val result = request.await()
        assertTrue(result is DeviceLocationResult.Success)
        assertEquals(30.0444, (result as DeviceLocationResult.Success).location.latitude, 0.000001)
        assertEquals(31.2357, result.location.longitude, 0.000001)
        assertEquals(1, service.requestCount)
        assertTrue(service.listeners.isEmpty())
    }

    @Test
    fun coarsePermissionWithoutNetworkProviderReturnsUnavailableWithoutRequestingGps() = runBlocking {
        service.networkEnabled = false

        val result = provider.currentLocation()

        assertEquals(DeviceLocationResult.Unavailable, result)
        assertEquals(0, service.requestCount)
        assertTrue(service.listeners.isEmpty())
    }

    @Test
    fun globallyDisabledLocationReturnsServicesDisabledWithoutARequest() = runBlocking {
        service.locationEnabled = false
        service.networkEnabled = true

        val result = provider.currentLocation()

        assertEquals(DeviceLocationResult.ServicesDisabled, result)
        assertEquals(0, service.requestCount)
    }

    @Test
    fun missingCoarsePermissionReturnsPermissionDeniedWithoutARequest() = runBlocking {
        shadowOf(application).denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)

        val result = provider.currentLocation()

        assertEquals(DeviceLocationResult.PermissionDenied, result)
        assertEquals(0, service.requestCount)
    }

    @Test
    fun securityExceptionWithRevokedPermissionIsReportedAsPermissionDenied() = runBlocking {
        service.beforeRequest = {
            shadowOf(application).denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
            throw SecurityException("Coarse permission was revoked")
        }

        val result = provider.currentLocation()

        assertEquals(DeviceLocationResult.PermissionDenied, result)
        assertTrue(service.removeCount > 0)
    }

    @Test
    fun securityExceptionWhilePermissionIsGrantedIsNotMisreportedAsDenial() = runBlocking {
        service.beforeRequest = {
            throw SecurityException("Provider rejected the update")
        }

        val result = provider.currentLocation()

        assertEquals(DeviceLocationResult.Unavailable, result)
        assertTrue(service.removeCount > 0)
    }

    @Test
    fun cancellationRemovesTheRegisteredListener() = runBlocking {
        val request = async { provider.currentLocation() }
        service.awaitRequested()
        assertTrue(service.listeners.isNotEmpty())

        request.cancelAndJoin()

        assertTrue(service.listeners.isEmpty())
        assertTrue(service.removeCount > 0)
    }

    @Test
    fun timeoutRemovesTheRegisteredListenerAndReturnsUnavailable() = runBlocking {
        val shortProvider = AndroidDeviceLocationProvider(
            context = application,
            timeoutMillis = 20L,
            serviceProvider = { service },
        )

        val result = shortProvider.currentLocation()

        assertEquals(DeviceLocationResult.Unavailable, result)
        assertTrue(service.listeners.isEmpty())
    }

    @Test
    fun productionServiceRequestsOnlyTheNetworkProvider() = runBlocking {
        val manager = application.getSystemService(LocationManager::class.java)
        val shadow = shadowOf(manager)
        shadow.setLocationEnabled(true)
        shadow.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        shadow.setProviderEnabled(LocationManager.GPS_PROVIDER, true)

        val realProvider = AndroidDeviceLocationProvider(application, timeoutMillis = 1_000L)
        val request = async { realProvider.currentLocation() }
        yield()
        assertTrue("locationEnabled=" + manager.isLocationEnabled, manager.isLocationEnabled)
        assertTrue("networkEnabled=" + manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER), manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
        assertTrue("listener not registered", shadow.getLocationUpdateListeners(LocationManager.NETWORK_PROVIDER).isNotEmpty())
        shadow.simulateLocation(
            LocationManager.NETWORK_PROVIDER,
            Location(LocationManager.NETWORK_PROVIDER).apply {
                latitude = 24.7136
                longitude = 46.6753
            },
        )
        shadowOf(Looper.getMainLooper()).idle()

        val result = request.await()
        assertTrue("Unexpected result: $result", result is DeviceLocationResult.Success)
        assertTrue(shadow.getLocationUpdateListeners(LocationManager.GPS_PROVIDER).isEmpty())
        assertTrue(shadow.getLocationUpdateListeners(LocationManager.NETWORK_PROVIDER).isEmpty())
    }

    @Test
    fun manifestDoesNotRequestFineOrBackgroundLocation() {
        val packageInfo = application.packageManager.getPackageInfo(
            application.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val requested = packageInfo.requestedPermissions?.toSet().orEmpty()

        assertTrue(requested.contains(Manifest.permission.ACCESS_COARSE_LOCATION))
        assertFalse(requested.contains(Manifest.permission.ACCESS_FINE_LOCATION))
        assertFalse(requested.contains(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
    }

    private class FakeCoarseLocationService : CoarseLocationService {

        var locationEnabled = true
        var networkEnabled = true
        var requestCount = 0
        var removeCount = 0
        var beforeRequest: (() -> Unit)? = null
        val listeners = mutableListOf<LocationListener>()
        private val requested = CompletableDeferred<Unit>()

        override val isLocationEnabled: Boolean
            get() = locationEnabled

        override fun isNetworkProviderEnabled(): Boolean = networkEnabled

        override fun requestCoarseLocationUpdates(listener: LocationListener) {
            requestCount++
            listeners += listener
            requested.complete(Unit)
            beforeRequest?.invoke()
        }

        override fun removeUpdates(listener: LocationListener) {
            removeCount++
            listeners.remove(listener)
        }

        suspend fun awaitRequested() = requested.await()

        fun deliver(latitude: Double, longitude: Double) {
            val location = Location(LocationManager.NETWORK_PROVIDER).apply {
                this.latitude = latitude
                this.longitude = longitude
            }
            listeners.toList().forEach { it.onLocationChanged(location) }
        }
    }
}
