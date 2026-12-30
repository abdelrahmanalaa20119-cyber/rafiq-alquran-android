package com.example.rafiqalquran.data.prayer

import java.time.LocalDate

/** The calculation methods offered in the compact Home prayer settings sheet. */
enum class PrayerCalculationMethod {
    /** Egyptian General Authority of Survey: the default for the Egyptian experience. */
    EGYPTIAN,

    /** Muslim World League. */
    MUSLIM_WORLD_LEAGUE,

    /** Umm al-Qura University, Makkah. */
    UMM_AL_QURA,

    /** University of Islamic Sciences, Karachi. */
    KARACHI,
    ;

    companion object {
        fun fromStorage(raw: String?): PrayerCalculationMethod =
            entries.firstOrNull { it.name == raw } ?: EGYPTIAN
    }
}

/** The two Asr shadow-length choices published by Adhan. */
enum class AsrMadhab {
    /** Shafi, Maliki and Hanbali: the earlier Asr time. */
    SHAFI,

    /** Hanafi: the later Asr time. */
    HANAFI,
    ;

    companion object {
        fun fromStorage(raw: String?): AsrMadhab =
            entries.firstOrNull { it.name == raw } ?: SHAFI
    }
}

/** The six daily solar events displayed by the Home card. */
enum class PrayerTime(val obligatory: Boolean) {
    FAJR(true),
    SUNRISE(false),
    DHUHR(true),
    ASR(true),
    MAGHRIB(true),
    ISHA(true),
}

/** A verified local location used for a local calculation. Coordinates never leave the device. */
data class PrayerLocation(
    val latitude: Double,
    val longitude: Double,
    val label: String,
    val timeZoneId: String,
    val kind: PrayerLocationKind,
) {
    init {
        require(latitude in -90.0..90.0) { "Latitude must be between -90 and 90 degrees" }
        require(longitude in -180.0..180.0) { "Longitude must be between -180 and 180 degrees" }
        require(timeZoneId.isNotBlank()) { "A time zone is required for prayer calculation" }
    }
}

enum class PrayerLocationKind {
    /** Coordinates obtained by an explicit one-shot foreground location request. */
    DEVICE,

    /** A city explicitly chosen from the bundled Egyptian list. */
    MANUAL,

    /** The bundled Cairo default used before the user chooses another location. */
    DEFAULT,
}

/** A day of calculated prayer instants in UTC milliseconds, plus tomorrow's Fajr. */
data class PrayerSchedule(
    val date: LocalDate,
    val timeZoneId: String,
    val method: PrayerCalculationMethod,
    val madhab: AsrMadhab,
    val times: Map<PrayerTime, Long>,
    val tomorrowFajrEpochMillis: Long,
) {
    init {
        require(times.keys.containsAll(PrayerTime.entries)) {
            "Every prayer event must have a calculated instant"
        }
    }

    fun timeOf(prayer: PrayerTime): Long = requireNotNull(times[prayer])
}

/** The next obligatory prayer, never Sunrise. */
data class NextPrayer(val prayer: PrayerTime, val epochMillis: Long) {
    init {
        require(prayer.obligatory) { "Sunrise is not an obligatory prayer" }
    }
}

/** The lifecycle-independent status of the Home prayer card. */
enum class PrayerUiStatus {
    LOADING,
    READY,
    REQUESTING,
    PERMISSION_DENIED,
    SERVICES_DISABLED,
    NO_RESULT,
    ERROR,
}

/**
 * All values rendered by the Home prayer card.
 *
 * A fallback schedule can coexist with an error/permission status so the user still sees the last
 * valid local city schedule while being told why the device location was not used.
 */
data class PrayerUiState(
    val status: PrayerUiStatus = PrayerUiStatus.LOADING,
    val schedule: PrayerSchedule? = null,
    val locationLabel: String = "",
    val locationKind: PrayerLocationKind = PrayerLocationKind.DEFAULT,
    val nextPrayer: NextPrayer? = null,
)

/** A device fix kept only in memory for the current foreground session. */
data class DeviceLocation(val latitude: Double, val longitude: Double)

sealed interface DeviceLocationResult {
    data class Success(val location: DeviceLocation) : DeviceLocationResult

    data object PermissionDenied : DeviceLocationResult

    data object ServicesDisabled : DeviceLocationResult

    data object Unavailable : DeviceLocationResult
}
