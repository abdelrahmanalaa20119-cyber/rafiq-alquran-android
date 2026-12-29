package com.example.rafiqalquran.data.preferences

/** User-selected appearance. [SYSTEM] follows the device setting. */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,

    /** True-black surfaces for OLED panels. */
    AMOLED,
    ;

    companion object {
        /** Unknown or missing stored values fall back to [SYSTEM] rather than failing the read. */
        fun fromStorage(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val mushafReadingMode: MushafReadingMode = MushafReadingMode.HORIZONTAL,
    val mushafLastPage: Int = 1,
)
