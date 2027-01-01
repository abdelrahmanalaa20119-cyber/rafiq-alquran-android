package com.example.rafiqalquran.data.dhikr

import com.example.rafiqalquran.data.reading.ReadingActivity

/**
 * A small, factual Home summary. It contains only values already recorded by the reading-activity
 * and Dhikr repositories; there are deliberately no points, Hasanat, prayer, listening,
 * memorization or Khatma fields to fabricate.
 *
 * Khatma implementation note: a page visit is not a completed-page record. A trustworthy Khatma
 * tracker needs an explicit per-page completion event (or an equivalent persisted completion
 * model) before any Khatma percentage or completion state can be shown. This phase does not infer
 * one from the last saved page, a reader visit, or the daily reading goal.
 */
data class DailyJourney(
    val pagesVisited: Int,
    val goalPages: Int,
    val goalMet: Boolean,
    val currentStreak: Int,
    val dhikrCount: Int?,
    val dhikrTarget: Int?,
    val dhikrReadable: Boolean,
) {
    companion object {
        fun from(
            reading: ReadingActivity,
            dhikr: DhikrActivity?,
        ): DailyJourney = DailyJourney(
            pagesVisited = reading.todayPageCount,
            goalPages = reading.goalPages,
            goalMet = reading.isGoalMet,
            currentStreak = reading.currentStreak,
            dhikrCount = dhikr?.takeIf { it.isReadable }?.count,
            dhikrTarget = dhikr?.takeIf { it.isReadable }?.targetCount,
            dhikrReadable = dhikr?.isReadable ?: false,
        )
    }
}
