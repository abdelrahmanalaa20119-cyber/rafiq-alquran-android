package com.example.rafiqalquran.ui.quran

import androidx.compose.runtime.saveable.listSaver
import com.example.rafiqalquran.data.quran.QuranNavigator
import com.example.rafiqalquran.data.quran.QuranReference

/**
 * Selections of the Go To interface: one per way of addressing a position.
 *
 * Kept free of Compose so the clamping and resolution rules are unit-tested directly. Every
 * position is resolved through [QuranNavigator], so a selection can only ever produce a verse the
 * bundled edition actually has, and no boundary is written down here.
 */
data class GoToState(
    val surah: Int = 1,
    val ayah: Int = 1,
    val juz: Int = 1,
    val hizb: Int = 1,
    val quarter: Int = 1,
) {

    /**
     * Selects [index], folding the chosen ayah into the new surah.
     *
     * Switching from a long surah to a short one must not leave an ayah that does not exist.
     */
    fun withSurah(navigator: QuranNavigator, index: Int): GoToState {
        val surah = index.coerceIn(1, navigator.surahCount)
        val ayah = navigator.clampedAyah(surah, this.ayah) ?: 1
        return copy(surah = surah, ayah = ayah)
    }

    fun withAyah(navigator: QuranNavigator, value: Int): GoToState {
        val ayah = navigator.clampedAyah(surah, value) ?: return this
        return copy(ayah = ayah)
    }

    fun withJuz(navigator: QuranNavigator, value: Int): GoToState =
        copy(juz = value.coerceIn(1, navigator.juzCount.coerceAtLeast(1)))

    fun withHizb(navigator: QuranNavigator, value: Int): GoToState =
        copy(hizb = value.coerceIn(1, navigator.hizbCount.coerceAtLeast(1)))

    fun withQuarter(navigator: QuranNavigator, value: Int): GoToState =
        copy(quarter = value.coerceIn(1, navigator.quarterCount.coerceAtLeast(1)))

    fun surahReference(navigator: QuranNavigator): QuranReference? =
        navigator.reference(surah, ayah)

    fun juzReference(navigator: QuranNavigator): QuranReference? =
        navigator.firstReferenceOfJuz(juz)

    fun hizbReference(navigator: QuranNavigator): QuranReference? =
        navigator.firstReferenceOfHizb(hizb)

    fun quarterReference(navigator: QuranNavigator): QuranReference? =
        navigator.firstReferenceOfQuarter(quarter)

    companion object {

        /** Survives a configuration change while the dialog is open. */
        val Saver = listSaver<GoToState, Int>(
            save = { listOf(it.surah, it.ayah, it.juz, it.hizb, it.quarter) },
            restore = { saved -> GoToState(saved[0], saved[1], saved[2], saved[3], saved[4]) },
        )
    }
}
