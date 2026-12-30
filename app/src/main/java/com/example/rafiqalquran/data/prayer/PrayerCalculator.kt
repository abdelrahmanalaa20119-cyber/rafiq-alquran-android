package com.example.rafiqalquran.data.prayer

import com.batoulapps.adhan2.CalculationMethod
import com.batoulapps.adhan2.Coordinates
import com.batoulapps.adhan2.Madhab
import com.batoulapps.adhan2.PrayerTimes
import com.batoulapps.adhan2.data.DateComponents
import java.time.LocalDate
import java.time.ZoneId

/** A validated local calculation failure. */
class PrayerCalculationException(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)

/**
 * The only prayer-time calculation path in the app.
 *
 * Adhan performs the astronomy locally; this wrapper validates the location, chooses the user's
 * method and Asr madhab, and exposes UTC instants in a form the UI can format in the location's
 * time zone. It never performs I/O.
 */
object PrayerCalculator {

    fun calculate(
        location: PrayerLocation,
        date: LocalDate,
        method: PrayerCalculationMethod,
        madhab: AsrMadhab,
    ): PrayerSchedule {
        validate(location)
        return try {
            val zone = ZoneId.of(location.timeZoneId)
            val today = calculateTimes(location, date, method, madhab)
            val tomorrow = calculateTimes(location, date.plusDays(1), method, madhab)
            PrayerSchedule(
                date = date,
                timeZoneId = zone.id,
                method = method,
                madhab = madhab,
                times = today,
                tomorrowFajrEpochMillis = tomorrow.getValue(PrayerTime.FAJR),
            )
        } catch (error: PrayerCalculationException) {
            throw error
        } catch (error: Exception) {
            throw PrayerCalculationException(
                "Unable to calculate prayer times for ${location.label} on $date",
                error,
            )
        }
    }

    /**
     * The next obligatory prayer for [nowMillis].
     *
     * Sunrise is intentionally excluded. After Isha the next event is tomorrow's Fajr.
     */
    fun nextPrayer(schedule: PrayerSchedule, nowMillis: Long): NextPrayer {
        val obligatory = listOf(
            PrayerTime.FAJR,
            PrayerTime.DHUHR,
            PrayerTime.ASR,
            PrayerTime.MAGHRIB,
            PrayerTime.ISHA,
        )
        obligatory.firstOrNull { schedule.timeOf(it) >= nowMillis }?.let { prayer ->
            return NextPrayer(prayer, schedule.timeOf(prayer))
        }
        return NextPrayer(PrayerTime.FAJR, schedule.tomorrowFajrEpochMillis)
    }

    private fun calculateTimes(
        location: PrayerLocation,
        date: LocalDate,
        method: PrayerCalculationMethod,
        madhab: AsrMadhab,
    ): Map<PrayerTime, Long> {
        val parameters = method.toAdhanMethod().parameters.copy(
            madhab = madhab.toAdhanMadhab(),
        )
        val times = PrayerTimes(
            coordinates = Coordinates(location.latitude, location.longitude),
            dateComponents = DateComponents(date.year, date.monthValue, date.dayOfMonth),
            calculationParameters = parameters,
        )
        return mapOf(
            PrayerTime.FAJR to times.fajr.toEpochMilliseconds(),
            PrayerTime.SUNRISE to times.sunrise.toEpochMilliseconds(),
            PrayerTime.DHUHR to times.dhuhr.toEpochMilliseconds(),
            PrayerTime.ASR to times.asr.toEpochMilliseconds(),
            PrayerTime.MAGHRIB to times.maghrib.toEpochMilliseconds(),
            PrayerTime.ISHA to times.isha.toEpochMilliseconds(),
        )
    }

    private fun validate(location: PrayerLocation) {
        if (location.latitude !in -90.0..90.0) {
            throw PrayerCalculationException("Latitude must be between -90 and 90 degrees")
        }
        if (location.longitude !in -180.0..180.0) {
            throw PrayerCalculationException("Longitude must be between -180 and 180 degrees")
        }
        try {
            ZoneId.of(location.timeZoneId)
        } catch (error: Exception) {
            throw PrayerCalculationException("Unknown time zone: ${location.timeZoneId}", error)
        }
    }

    private fun PrayerCalculationMethod.toAdhanMethod(): CalculationMethod = when (this) {
        PrayerCalculationMethod.EGYPTIAN -> CalculationMethod.EGYPTIAN
        PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE -> CalculationMethod.MUSLIM_WORLD_LEAGUE
        PrayerCalculationMethod.UMM_AL_QURA -> CalculationMethod.UMM_AL_QURA
        PrayerCalculationMethod.KARACHI -> CalculationMethod.KARACHI
    }

    private fun AsrMadhab.toAdhanMadhab(): Madhab = when (this) {
        AsrMadhab.SHAFI -> Madhab.SHAFI
        AsrMadhab.HANAFI -> Madhab.HANAFI
    }
}
