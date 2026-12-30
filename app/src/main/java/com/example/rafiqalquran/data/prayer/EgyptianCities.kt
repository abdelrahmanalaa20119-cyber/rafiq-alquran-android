package com.example.rafiqalquran.data.prayer

/**
 * Offline Egyptian city fallback for prayer times.
 *
 * Coordinates were checked against the GeoNames Egypt dump (EG.zip, feature class P/PPLA or PPLC,
 * downloaded 2026-12-30): https://download.geonames.org/export/dump/EG.zip. All listed cities use
 * the IANA zone Africa/Cairo. The app bundles only these verified rows; it never geocodes a manual
 * city or sends its coordinates to a service.
 */
data class EgyptianCity(
    val id: String,
    val nameArabic: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String = "Africa/Cairo",
)

object EgyptianCities {

    const val DEFAULT_CITY_ID = "cairo"

    val all: List<EgyptianCity> = listOf(
        EgyptianCity("cairo", "القاهرة", 30.06263, 31.24967),
        EgyptianCity("giza", "الجيزة", 30.00944, 31.20861),
        EgyptianCity("alexandria", "الإسكندرية", 31.20176, 29.91582),
        EgyptianCity("mansoura", "المنصورة", 31.03637, 31.38069),
        EgyptianCity("tanta", "طنطا", 30.78847, 31.00192),
        EgyptianCity("port_said", "بورسعيد", 31.26531, 32.30190),
        EgyptianCity("suez", "السويس", 29.97371, 32.52627),
        EgyptianCity("ismailia", "الإسماعيلية", 30.60427, 32.27225),
        EgyptianCity("damietta", "دمياط", 31.41648, 31.81332),
        EgyptianCity("luxor", "الأقصر", 25.69893, 32.64210),
        EgyptianCity("aswan", "أسوان", 24.09082, 32.89942),
    )

    val default: EgyptianCity = requireNotNull(all.firstOrNull { it.id == DEFAULT_CITY_ID })

    fun find(id: String?): EgyptianCity? = all.firstOrNull { it.id == id }
}
