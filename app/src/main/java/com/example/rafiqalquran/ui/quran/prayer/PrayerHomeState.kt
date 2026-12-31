package com.example.rafiqalquran.ui.quran.prayer

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.rafiqalquran.data.prayer.AsrMadhab
import com.example.rafiqalquran.data.prayer.DeviceLocation
import com.example.rafiqalquran.data.prayer.DeviceLocationProvider
import com.example.rafiqalquran.data.prayer.DeviceLocationResult
import com.example.rafiqalquran.data.prayer.EgyptianCities
import com.example.rafiqalquran.data.prayer.EgyptianCity
import com.example.rafiqalquran.data.prayer.PrayerCalculationMethod
import com.example.rafiqalquran.data.prayer.PrayerCalculator
import com.example.rafiqalquran.data.prayer.PrayerLocation
import com.example.rafiqalquran.data.prayer.PrayerLocationKind
import com.example.rafiqalquran.data.prayer.PrayerLocationRequestController
import com.example.rafiqalquran.data.prayer.PrayerPreferences
import com.example.rafiqalquran.data.prayer.PrayerPreferencesRepository
import com.example.rafiqalquran.data.prayer.PrayerSchedule
import com.example.rafiqalquran.data.prayer.PrayerUiState
import com.example.rafiqalquran.data.prayer.PrayerUiStatus
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the Home prayer card and its compact settings sheet need. */
data class PrayerHomeState(
    val ui: PrayerUiState,
    val preferences: PrayerPreferences,
    val cities: List<EgyptianCity>,
    val nowMillis: Long,
    val onActivateLocation: () -> Unit,
    val onRefresh: () -> Unit,
    val onSelectCity: (String) -> Unit,
    val onSelectMethod: (PrayerCalculationMethod) -> Unit,
    val onSelectMadhab: (AsrMadhab) -> Unit,
)

private sealed interface ScheduleState {
    data object Loading : ScheduleState

    data class Ready(val schedule: PrayerSchedule) : ScheduleState

    data object Failed : ScheduleState
}

private enum class RequestState {
    Idle,
    Requesting,
    Denied,
    ServicesDisabled,
    NoResult,
}

/**
 * Home-scoped prayer state.
 *
 * No permission or location request runs at construction/launch. A device fix is requested only
 * from [PrayerHomeState.onActivateLocation], and the coordinates remain in this composition's
 * memory. The calculation itself runs on [Dispatchers.Default]; the countdown updates at most once
 * per minute and stops when the lifecycle leaves RESUMED.
 */
@Composable
fun rememberPrayerHomeState(
    preferencesRepository: PrayerPreferencesRepository,
    locationProvider: DeviceLocationProvider,
): PrayerHomeState {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val preferences by preferencesRepository.preferences.collectAsState(initial = PrayerPreferences())
    val city = remember(preferences.cityId) {
        EgyptianCities.find(preferences.cityId) ?: EgyptianCities.default
    }
    var deviceLocation by remember { mutableStateOf<DeviceLocation?>(null) }
    var requestState by remember { mutableStateOf(RequestState.Idle) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var today by remember {
        mutableStateOf(LocalDate.now(ZoneId.of(city.timeZoneId)))
    }
    var systemZoneId by remember { mutableStateOf(ZoneId.systemDefault().id) }
    var refreshToken by remember { mutableIntStateOf(0) }
    var permissionPromptPending by remember { mutableStateOf(false) }
    var permissionPromptGeneration by remember { mutableLongStateOf(0L) }
    val locationRequests = remember(locationProvider) {
        PrayerLocationRequestController(scope, locationProvider)
    }

    val location = remember(deviceLocation, city, preferences.cityChosen, systemZoneId) {
        deviceLocation?.let { fix ->
            PrayerLocation(
                latitude = fix.latitude,
                longitude = fix.longitude,
                label = "موقعك الحالي",
                timeZoneId = systemZoneId,
                kind = PrayerLocationKind.DEVICE,
            )
        } ?: PrayerLocation(
            latitude = city.latitude,
            longitude = city.longitude,
            label = city.nameArabic,
            timeZoneId = city.timeZoneId,
            kind = if (preferences.cityChosen) {
                PrayerLocationKind.MANUAL
            } else {
                PrayerLocationKind.DEFAULT
            },
        )
    }
    val zoneId = remember(location) { ZoneId.of(location.timeZoneId) }

    LaunchedEffect(zoneId) {
        nowMillis = System.currentTimeMillis()
        today = LocalDate.now(zoneId)
        refreshToken++
    }

    val scheduleState by produceState<ScheduleState>(
        initialValue = ScheduleState.Loading,
        location,
        preferences.method,
        preferences.madhab,
        today,
        refreshToken,
    ) {
        value = ScheduleState.Loading
        value = try {
            val schedule = withContext(Dispatchers.Default) {
                PrayerCalculator.calculate(
                    location = location,
                    date = today,
                    method = preferences.method,
                    madhab = preferences.madhab,
                )
            }
            ScheduleState.Ready(schedule)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            ScheduleState.Failed
        }
    }

    val updateClock = {
        nowMillis = System.currentTimeMillis()
        today = LocalDate.now(zoneId)
    }

    fun applyLocationResult(result: DeviceLocationResult) {
        when (result) {
            is DeviceLocationResult.Success -> {
                deviceLocation = result.location
                requestState = RequestState.Idle
                updateClock()
                refreshToken++
            }

            DeviceLocationResult.PermissionDenied -> {
                deviceLocation = null
                requestState = RequestState.Denied
            }

            DeviceLocationResult.ServicesDisabled -> {
                deviceLocation = null
                requestState = RequestState.ServicesDisabled
            }

            DeviceLocationResult.Unavailable -> {
                deviceLocation = null
                requestState = RequestState.NoResult
            }
        }
    }

    fun requestLocation() {
        if (locationRequests.isRequesting) return
        requestState = RequestState.Requesting
        locationRequests.request(::applyLocationResult)
    }

    fun requestLocationIfCurrent(generation: Long) {
        if (generation != locationRequests.currentGeneration) return
        if (locationRequests.isRequesting) return
        requestState = RequestState.Requesting
        locationRequests.requestIfCurrent(generation, ::applyLocationResult)
    }

    var ticker by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(lifecycleOwner, zoneId) {
        fun startTicker() {
            ticker?.cancel()
            ticker = scope.launch {
                while (isActive) {
                    delay(COUNTDOWN_INTERVAL_MILLIS)
                    updateClock()
                }
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    updateClock()
                    refreshToken++
                    startTicker()
                }

                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                -> {
                    ticker?.cancel()
                    ticker = null
                    if (locationRequests.cancelActive()) {
                        requestState = RequestState.Idle
                    }
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            updateClock()
            startTicker()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            ticker?.cancel()
            ticker = null
            locationRequests.cancel()
        }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                systemZoneId = ZoneId.systemDefault().id
                updateClock()
                refreshToken++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (ignored: IllegalArgumentException) {
                // The receiver was already removed; nothing else to clean up.
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionPromptPending = false
        val generation = permissionPromptGeneration
        if (granted) {
            requestLocationIfCurrent(generation)
        } else if (generation == locationRequests.currentGeneration) {
            deviceLocation = null
            requestState = RequestState.Denied
        }
    }

    val activateLocation = {
        if (locationRequests.isRequesting || permissionPromptPending) {
            Unit
        } else if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            requestLocation()
        } else {
            permissionPromptPending = true
            permissionPromptGeneration = locationRequests.currentGeneration
            permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    val refresh = {
        updateClock()
        refreshToken++
        if (location.kind == PrayerLocationKind.DEVICE) {
            activateLocation()
        }
    }

    val schedule = (scheduleState as? ScheduleState.Ready)?.schedule
    val status = when {
        scheduleState is ScheduleState.Failed -> PrayerUiStatus.ERROR
        requestState == RequestState.Requesting -> PrayerUiStatus.REQUESTING
        requestState == RequestState.Denied -> PrayerUiStatus.PERMISSION_DENIED
        requestState == RequestState.ServicesDisabled -> PrayerUiStatus.SERVICES_DISABLED
        requestState == RequestState.NoResult -> PrayerUiStatus.NO_RESULT
        schedule == null -> PrayerUiStatus.LOADING
        else -> PrayerUiStatus.READY
    }
    val ui = PrayerUiState(
        status = status,
        schedule = schedule,
        locationLabel = location.label,
        locationKind = location.kind,
        nextPrayer = schedule?.let { PrayerCalculator.nextPrayer(it, nowMillis) },
    )

    return PrayerHomeState(
        ui = ui,
        preferences = preferences,
        cities = EgyptianCities.all,
        nowMillis = nowMillis,
        onActivateLocation = activateLocation,
        onRefresh = refresh,
        onSelectCity = { cityId ->
            if (EgyptianCities.find(cityId) != null) {
                locationRequests.cancel()
                permissionPromptPending = false
                deviceLocation = null
                requestState = RequestState.Idle
                updateClock()
                refreshToken++
                scope.launch { preferencesRepository.setCity(cityId) }
            }
        },
        onSelectMethod = { method ->
            scope.launch { preferencesRepository.setMethod(method) }
        },
        onSelectMadhab = { madhab ->
            scope.launch { preferencesRepository.setMadhab(madhab) }
        },
    )
}

private const val COUNTDOWN_INTERVAL_MILLIS = 60_000L
