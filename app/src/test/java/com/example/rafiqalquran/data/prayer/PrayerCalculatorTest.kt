package com.example.rafiqalquran.data.prayer

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerCalculatorTest {

    private val cairo = PrayerLocation(
        latitude = 30.06263,
        longitude = 31.24967,
        label = "القاهرة",
        timeZoneId = "Africa/Cairo",
        kind = PrayerLocationKind.MANUAL,
    )
    private val date = LocalDate.of(2026, 6, 15)

    @Test
    fun egyptianCalculationProducesAllEventsInLocalCalendarOrder() {
        val schedule = PrayerCalculator.calculate(
            location = cairo,
            date = date,
            method = PrayerCalculationMethod.EGYPTIAN,
            madhab = AsrMadhab.SHAFI,
        )

        assertEquals(PrayerCalculationMethod.EGYPTIAN, schedule.method)
        assertEquals(AsrMadhab.SHAFI, schedule.madhab)
        assertEquals("Africa/Cairo", schedule.timeZoneId)
        assertEquals(6, schedule.times.size)
        assertTrue(schedule.timeOf(PrayerTime.FAJR) < schedule.timeOf(PrayerTime.SUNRISE))
        assertTrue(schedule.timeOf(PrayerTime.SUNRISE) < schedule.timeOf(PrayerTime.DHUHR))
        assertTrue(schedule.timeOf(PrayerTime.DHUHR) < schedule.timeOf(PrayerTime.ASR))
        assertTrue(schedule.timeOf(PrayerTime.ASR) < schedule.timeOf(PrayerTime.MAGHRIB))
        assertTrue(schedule.timeOf(PrayerTime.MAGHRIB) < schedule.timeOf(PrayerTime.ISHA))
    }

    @Test
    fun calculationMethodIsConfigurable() {
        val egyptian = PrayerCalculator.calculate(cairo, date, PrayerCalculationMethod.EGYPTIAN, AsrMadhab.SHAFI)
        val muslimWorldLeague = PrayerCalculator.calculate(
            cairo,
            date,
            PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE,
            AsrMadhab.SHAFI,
        )

        assertEquals(PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE, muslimWorldLeague.method)
        assertNotEquals(egyptian.timeOf(PrayerTime.FAJR), muslimWorldLeague.timeOf(PrayerTime.FAJR))
    }

    @Test
    fun hanafiAsrIsLaterThanShafiAsr() {
        val shafi = PrayerCalculator.calculate(cairo, date, PrayerCalculationMethod.EGYPTIAN, AsrMadhab.SHAFI)
        val hanafi = PrayerCalculator.calculate(cairo, date, PrayerCalculationMethod.EGYPTIAN, AsrMadhab.HANAFI)

        assertTrue(hanafi.timeOf(PrayerTime.ASR) > shafi.timeOf(PrayerTime.ASR))
    }

    @Test
    fun nextPrayerSkipsSunriseAndRollsOverAfterIsha() {
        val schedule = PrayerCalculator.calculate(cairo, date, PrayerCalculationMethod.EGYPTIAN, AsrMadhab.SHAFI)

        assertEquals(
            PrayerTime.FAJR,
            PrayerCalculator.nextPrayer(schedule, schedule.timeOf(PrayerTime.FAJR) - 1).prayer,
        )
        assertEquals(
            PrayerTime.DHUHR,
            PrayerCalculator.nextPrayer(schedule, schedule.timeOf(PrayerTime.FAJR) + 1).prayer,
        )
        assertEquals(
            PrayerTime.DHUHR,
            PrayerCalculator.nextPrayer(schedule, schedule.timeOf(PrayerTime.SUNRISE) + 1).prayer,
        )

        val afterIsha = PrayerCalculator.nextPrayer(
            schedule,
            schedule.timeOf(PrayerTime.ISHA) + 1,
        )
        assertEquals(PrayerTime.FAJR, afterIsha.prayer)
        assertEquals(schedule.tomorrowFajrEpochMillis, afterIsha.epochMillis)
        assertNotEquals(PrayerTime.SUNRISE, afterIsha.prayer)
    }

    @Test
    fun sunriseIsNeverAnObligatoryPrayer() {
        assertFalse(PrayerTime.SUNRISE.obligatory)
        assertTrue(PrayerTime.FAJR.obligatory)
        assertTrue(PrayerTime.ISHA.obligatory)
    }

    @Test
    fun calculatedInstantsConvertToTheRequestedLocationDate() {
        val zone = ZoneId.of("Africa/Cairo")
        val schedule = PrayerCalculator.calculate(cairo, date, PrayerCalculationMethod.EGYPTIAN, AsrMadhab.SHAFI)

        schedule.times.values.forEach { instant ->
            assertEquals(date, Instant.ofEpochMilli(instant).atZone(zone).toLocalDate())
        }
    }

    @Test
    fun winterAndSummerDatesUseTheLocationTimeZone() {
        val winter = PrayerCalculator.calculate(
            cairo,
            LocalDate.of(2026, 1, 15),
            PrayerCalculationMethod.EGYPTIAN,
            AsrMadhab.SHAFI,
        )
        val summer = PrayerCalculator.calculate(
            cairo,
            LocalDate.of(2026, 7, 15),
            PrayerCalculationMethod.EGYPTIAN,
            AsrMadhab.SHAFI,
        )

        assertEquals(LocalDate.of(2026, 1, 15), winter.date)
        assertEquals(LocalDate.of(2026, 7, 15), summer.date)
        assertEquals("Africa/Cairo", winter.timeZoneId)
        assertEquals("Africa/Cairo", summer.timeZoneId)
        assertNotEquals(winter.timeOf(PrayerTime.FAJR), summer.timeOf(PrayerTime.FAJR))
    }

    @Test
    fun invalidCoordinatesAreRejectedBeforeCalculation() {
        expectThrows<IllegalArgumentException> {
            PrayerLocation(91.0, 31.0, "خارج النطاق", "Africa/Cairo", PrayerLocationKind.MANUAL)
        }
        expectThrows<IllegalArgumentException> {
            PrayerLocation(30.0, 181.0, "خارج النطاق", "Africa/Cairo", PrayerLocationKind.MANUAL)
        }
    }

    @Test
    fun invalidTimeZoneProducesAValidatedCalculationFailure() {
        val broken = PrayerLocation(
            latitude = 30.06263,
            longitude = 31.24967,
            label = "منطقة غير معروفة",
            timeZoneId = "Not/AZone",
            kind = PrayerLocationKind.MANUAL,
        )

        expectThrows<PrayerCalculationException> {
            PrayerCalculator.calculate(
                broken,
                date,
                PrayerCalculationMethod.EGYPTIAN,
                AsrMadhab.SHAFI,
            )
        }
    }
}

private inline fun <reified T : Throwable> expectThrows(block: () -> Unit): T {
    try {
        block()
    } catch (error: Throwable) {
        if (error is T) return error
        throw error
    }
    throw AssertionError("Expected ${T::class.java.name} to be thrown")
}
