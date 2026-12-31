package com.example.rafiqalquran.data.prayer

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerLocationRequestControllerTest {

    @Test
    fun rapidActivationStartsAtMostOneLocationRequest() {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val provider = ControlledProvider()
        val controller = PrayerLocationRequestController(scope, provider)

        assertTrue(controller.request { })
        assertFalse(controller.request { })
        assertFalse(controller.request { })
        assertTrue(controller.isRequesting)
        provider.result.complete(DeviceLocationResult.Success(DeviceLocation(30.0, 31.0)))
        scope.cancel()
    }

    @Test
    fun manualSelectionInvalidatesADelayedDeviceResult() {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val provider = ControlledProvider()
        val controller = PrayerLocationRequestController(scope, provider)
        var delivered: DeviceLocationResult? = null

        assertTrue(controller.request { delivered = it })
        val permissionToken = controller.currentGeneration
        controller.cancel()
        provider.result.complete(DeviceLocationResult.Success(DeviceLocation(30.0, 31.0)))

        assertFalse(controller.isRequesting)
        assertNull(delivered)
        assertFalse(controller.requestIfCurrent(permissionToken) { delivered = it })
        scope.cancel()
    }

    @Test
    fun cancelActiveDoesNotInvalidateAPendingPermissionPrompt() {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val provider = ControlledProvider()
        val controller = PrayerLocationRequestController(scope, provider)
        val permissionToken = controller.currentGeneration

        assertFalse(controller.cancelActive())
        assertTrue(controller.requestIfCurrent(permissionToken) { })
        provider.result.complete(DeviceLocationResult.Success(DeviceLocation(30.0, 31.0)))
        scope.cancel()
    }

    @Test
    fun cancelActiveCancelsARunningRequest() {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val provider = ControlledProvider()
        val controller = PrayerLocationRequestController(scope, provider)

        assertTrue(controller.request { })
        assertTrue(controller.cancelActive())
        assertFalse(controller.isRequesting)
        provider.result.complete(DeviceLocationResult.Unavailable)
        scope.cancel()
    }

    private class ControlledProvider : DeviceLocationProvider {
        val result = CompletableDeferred<DeviceLocationResult>()

        override suspend fun currentLocation(): DeviceLocationResult = result.await()
    }
}
