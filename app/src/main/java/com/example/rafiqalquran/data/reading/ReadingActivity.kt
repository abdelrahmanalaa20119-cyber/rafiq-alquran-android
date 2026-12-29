package com.example.rafiqalquran.data.reading

import com.example.rafiqalquran.data.quran.KfgqpcEdition
import org.json.JSONArray
import org.json.JSONObject

/** The default daily target: two verified printed Mushaf pages. */
const val DEFAULT_DAILY_GOAL_PAGES: Int = 2

/** The smallest accepted daily target. */
const val MIN_DAILY_GOAL_PAGES: Int = 1

/** The largest accepted daily target; the verified Mushaf has 604 printed pages. */
const val MAX_DAILY_GOAL_PAGES: Int = KfgqpcEdition.PAGE_COUNT

/**
 * How much local history is retained.
 *
 * Five years is enough to keep a meaningful best streak while keeping the encoded history small:
 * each day is a 604-bit page mask, so the file stays under roughly 400 KiB even at this bound.
 * Days older than this are removed when a new visit or goal change is written. A best streak is
 * therefore the best streak *within retained local history*, not an invented lifetime claim.
 */
const val MAX_RETAINED_READING_DAYS: Int = 5 * 366

/** One local calendar day of verified printed-page visits. */
internal data class DailyReadingRecord(
    val epochDay: Long,
    val pages: Set<Int>,
    val goalPages: Int,
) {
    val pageCount: Int get() = pages.size
}

/**
 * The dashboard's reading-activity snapshot.
 *
 * A page is counted only after a genuine reader visit or a settled reading position, and a page is
 * counted at most once in a local day. No points, Hasanat or religious claims are derived from it.
 */
data class ReadingActivity(
    val todayEpochDay: Long,
    val todayPages: Set<Int>,
    val goalPages: Int,
    /**
     * Completed consecutive days ending today. While today is still in progress, the streak ends
     * at yesterday so a day is not declared missed before it has ended.
     */
    val currentStreak: Int,
    /** Best completed run within [MAX_RETAINED_READING_DAYS] of local history. */
    val bestStreak: Int,
    val completedDays: Int,
) {
    init {
        require(goalPages in MIN_DAILY_GOAL_PAGES..MAX_DAILY_GOAL_PAGES)
        require(todayPages.all { it in 1..MAX_DAILY_GOAL_PAGES })
        require(currentStreak >= 0 && bestStreak >= 0 && completedDays >= 0)
    }

    val todayPageCount: Int get() = todayPages.size

    val remainingPages: Int get() = (goalPages - todayPageCount).coerceAtLeast(0)

    val isGoalMet: Boolean get() = todayPageCount >= goalPages

    companion object {
        fun empty(
            epochDay: Long = 0L,
            goalPages: Int = DEFAULT_DAILY_GOAL_PAGES,
        ): ReadingActivity = ReadingActivity(
            todayEpochDay = epochDay,
            todayPages = emptySet(),
            goalPages = goalPages.coerceIn(MIN_DAILY_GOAL_PAGES, MAX_DAILY_GOAL_PAGES),
            currentStreak = 0,
            bestStreak = 0,
            completedDays = 0,
        )
    }
}

/**
 * Derived activity from stored records. This is a pure calculation so boundary tests can exercise
 * midnight, missed days and goal changes without a database or Compose.
 */
internal fun ReadingHistory.snapshot(todayEpochDay: Long): ReadingActivity {
    val todayRecord = days[todayEpochDay]
    val todayPages = todayRecord?.pages.orEmpty()
    val completed = buildSet {
        days.forEach { (day, record) ->
            if (day > todayEpochDay) return@forEach
            val dayGoal = if (day == todayEpochDay) goalPages else record.goalPages
            if (record.pageCount >= dayGoal) add(day)
        }
    }

    var current = 0
    var cursor = if (completed.contains(todayEpochDay)) todayEpochDay else todayEpochDay - 1
    while (completed.contains(cursor)) {
        current++
        cursor--
    }

    var best = 0
    if (completed.isNotEmpty()) {
        val sorted = completed.sorted()
        var run = 1
        best = 1
        for (index in 1 until sorted.size) {
            if (sorted[index] == sorted[index - 1] + 1) {
                run++
            } else {
                run = 1
            }
            if (run > best) best = run
        }
    }

    return ReadingActivity(
        todayEpochDay = todayEpochDay,
        todayPages = todayPages,
        goalPages = goalPages,
        currentStreak = current,
        bestStreak = best,
        completedDays = completed.size,
    )
}

/**
 * The bounded local history. Records are immutable and keyed by local epoch day.
 *
 * Each historical record keeps the goal that applied when it was written. The current day always
 * uses the current goal, so changing the target adjusts today's progress without rewriting past
 * days. This is why a past day cannot be made complete retroactively by lowering today's goal.
 */
internal data class ReadingHistory(
    val goalPages: Int = DEFAULT_DAILY_GOAL_PAGES,
    val days: Map<Long, DailyReadingRecord> = emptyMap(),
) {

    fun withVisit(epochDay: Long, page: Int): ReadingHistory {
        require(page in 1..MAX_DAILY_GOAL_PAGES)
        val current = days[epochDay]
        val updated = DailyReadingRecord(
            epochDay = epochDay,
            pages = current?.pages.orEmpty() + page,
            goalPages = goalPages,
        )
        return copy(days = retain(days + (epochDay to updated), epochDay))
    }

    fun withGoal(goalPages: Int, todayEpochDay: Long): ReadingHistory {
        require(goalPages in MIN_DAILY_GOAL_PAGES..MAX_DAILY_GOAL_PAGES)
        val updatedToday = days[todayEpochDay]?.copy(goalPages = goalPages)
        val updatedDays = if (updatedToday == null) {
            days
        } else {
            days + (todayEpochDay to updatedToday)
        }
        return copy(goalPages = goalPages, days = retain(updatedDays, todayEpochDay))
    }

    private fun retain(
        records: Map<Long, DailyReadingRecord>,
        todayEpochDay: Long,
    ): Map<Long, DailyReadingRecord> {
        val oldest = todayEpochDay - MAX_RETAINED_READING_DAYS
        // Keep future-dated records: a timezone or clock change can move the local date backwards,
        // and discarding a real record would be worse than carrying it until its date arrives.
        return records.filterKeys { it >= oldest }
    }
}

/**
 * Encodes the history as one Preferences string.
 *
 * Pages are a 604-bit mask encoded as lowercase hex. A full day is therefore 152 hex characters,
 * not 604 numbers; this keeps five years of local history bounded. Parsing is strict: a malformed
 * record never silently becomes an empty history that could later be written over user data.
 */
internal object ReadingHistoryCodec {

    private const val VERSION = 1
    private const val PAGE_BYTES = (MAX_DAILY_GOAL_PAGES + 7) / 8
    private const val HEX = "0123456789abcdef"

    fun encode(history: ReadingHistory): String {
        val days = JSONArray()
        history.days.toSortedMap().forEach { (epochDay, record) ->
            days.put(
                JSONObject()
                    .put("day", epochDay)
                    .put("goal", record.goalPages)
                    .put("pages", encodePages(record.pages)),
            )
        }
        return JSONObject()
            .put("version", VERSION)
            .put("goalPages", history.goalPages)
            .put("days", days)
            .toString()
    }

    fun decode(raw: String?): ReadingHistory {
        if (raw.isNullOrBlank()) return ReadingHistory()
        val root = JSONObject(raw)
        if (root.optInt("version", -1) != VERSION) {
            throw IllegalArgumentException("unsupported reading activity version")
        }
        val goal = validGoal(root.optInt("goalPages", DEFAULT_DAILY_GOAL_PAGES))
        val array = root.optJSONArray("days") ?: throw IllegalArgumentException("missing days")
        val records = LinkedHashMap<Long, DailyReadingRecord>(array.length())
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            val day = item.getLong("day")
            val dayGoal = validGoal(item.optInt("goal", goal))
            val pages = decodePages(item.getString("pages"))
            if (pages.isEmpty()) throw IllegalArgumentException("empty day record")
            if (records.put(day, DailyReadingRecord(day, pages, dayGoal)) != null) {
                throw IllegalArgumentException("duplicate day record")
            }
        }
        return ReadingHistory(goalPages = goal, days = records)
    }

    private fun validGoal(value: Int): Int {
        if (value !in MIN_DAILY_GOAL_PAGES..MAX_DAILY_GOAL_PAGES) {
            throw IllegalArgumentException("invalid daily goal")
        }
        return value
    }

    private fun encodePages(pages: Set<Int>): String {
        val bytes = ByteArray(PAGE_BYTES)
        pages.forEach { page ->
            if (page !in 1..MAX_DAILY_GOAL_PAGES) {
                throw IllegalArgumentException("invalid page $page")
            }
            val bit = page - 1
            bytes[bit / 8] = (bytes[bit / 8].toInt() or (1 shl (7 - bit % 8))).toByte()
        }
        return buildString(PAGE_BYTES * 2) {
            bytes.forEach { byte ->
                append(HEX[(byte.toInt() ushr 4) and 0x0F])
                append(HEX[byte.toInt() and 0x0F])
            }
        }
    }

    private fun decodePages(encoded: String): Set<Int> {
        if (encoded.length != PAGE_BYTES * 2) {
            throw IllegalArgumentException("invalid page mask length")
        }
        val bytes = ByteArray(PAGE_BYTES)
        for (index in bytes.indices) {
            val high = encoded[index * 2].hexValue()
            val low = encoded[index * 2 + 1].hexValue()
            bytes[index] = ((high shl 4) or low).toByte()
        }
        return buildSet {
            for (page in 1..MAX_DAILY_GOAL_PAGES) {
                val bit = page - 1
                if ((bytes[bit / 8].toInt() and (1 shl (7 - bit % 8))) != 0) add(page)
            }
        }
    }

    private fun Char.hexValue(): Int = when (this) {
        in '0'..'9' -> this - '0'
        in 'a'..'f' -> this - 'a' + 10
        in 'A'..'F' -> this - 'A' + 10
        else -> throw IllegalArgumentException("invalid page mask")
    }
}
