package com.example.rafiqalquran.data.prayer

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EgyptianCitiesTest {

    @Test
    fun bundledFallbackContainsTheRequiredEgyptianCities() {
        val ids = EgyptianCities.all.map { it.id }.toSet()

        assertTrue(
            ids.containsAll(
                setOf(
                    "cairo",
                    "giza",
                    "alexandria",
                    "mansoura",
                    "tanta",
                    "port_said",
                    "suez",
                    "ismailia",
                    "damietta",
                    "luxor",
                    "aswan",
                ),
            ),
        )
        assertEquals(11, EgyptianCities.all.size)
    }

    @Test
    fun everyCityHasAUniqueIdAndValidatedCoordinatesAndTimeZone() {
        assertEquals(EgyptianCities.all.size, EgyptianCities.all.map { it.id }.toSet().size)
        EgyptianCities.all.forEach { city ->
            assertTrue(city.latitude in -90.0..90.0)
            assertTrue(city.longitude in -180.0..180.0)
            assertEquals("Africa/Cairo", ZoneId.of(city.timeZoneId).id)
            assertTrue(city.nameArabic.isNotBlank())
        }
    }

    @Test
    fun cairoIsTheVerifiedDefault() {
        assertEquals("cairo", EgyptianCities.default.id)
        assertEquals("القاهرة", EgyptianCities.default.nameArabic)
        assertNotNull(EgyptianCities.find("cairo"))
    }
}
