package com.example.rafiqalquran.data.prayer

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Owns the single in-flight Home location request.
 *
 * [generation] invalidates late results after cancellation or a manual city choice, while the lazy
 * job is registered before it starts so rapid taps cannot create a second request.
 */
internal class PrayerLocationRequestController(
    private val scope: CoroutineScope,
    private val provider: DeviceLocationProvider,
) {

    private var activeJob: Job? = null
    private var generation = 0L

    val isRequesting: Boolean
        get() = activeJob?.isActive == true

    val currentGeneration: Long
        get() = generation

    fun request(onResult: (DeviceLocationResult) -> Unit): Boolean {
        if (isRequesting) return false
        val requestGeneration = ++generation
        val job = scope.launch(start = CoroutineStart.LAZY) {
            val result = try {
                provider.currentLocation()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                DeviceLocationResult.Unavailable
            }
            if (requestGeneration == generation && isActive) {
                onResult(result)
            }
        }
        activeJob = job
        job.invokeOnCompletion {
            if (activeJob === job) activeJob = null
        }
        job.start()
        return true
    }

    /** Starts only if [token] is still the current session and no request is running. */
    fun requestIfCurrent(token: Long, onResult: (DeviceLocationResult) -> Unit): Boolean {
        if (token != generation || isRequesting) return false
        return request(onResult)
    }

    /** Invalidates pending results and cancels any running request. */
    fun cancel() {
        generation++
        activeJob?.cancel()
        activeJob = null
    }

    /**
     * Cancels a running request without invalidating a pending permission prompt.
     *
     * @return true when an active location request was cancelled.
     */
    fun cancelActive(): Boolean {
        if (!isRequesting) return false
        generation++
        activeJob?.cancel()
        activeJob = null
        return true
    }
}
