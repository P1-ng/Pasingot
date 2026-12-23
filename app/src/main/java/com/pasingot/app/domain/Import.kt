package com.pasingot.app.domain

import com.pasingot.app.model.Profile
import com.pasingot.app.model.WorkoutLog
import java.time.Instant
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A workout another app recorded, usually from a watch or ring. */
data class Found(
    val id: String,
    val revision: Long,
    val source: String,
    val title: String,
    val start: Long,
    val end: Long,
    val meters: Double?,
    val kcal: Int,
    val bpm: Int?,
)

object Import {
    private const val SHORTEST_MS = 5 * 60 * 1000L

    /** True when the two time spans cover at least half of the shorter one. */
    private fun same(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Boolean {
        val shared = min(aEnd, bEnd) - max(aStart, bStart)
        return shared * 2 >= min(aEnd - aStart, bEnd - bStart).coerceAtLeast(1)
    }

    /**
     * Brings workouts from other apps into the history. [found] is everything recorded since
     * [since], so imports that were edited or deleted at the source are updated here too.
     */
    fun merge(history: List<WorkoutLog>, found: List<Found>, since: Long, profile: Profile, zone: ZoneId): List<WorkoutLog> {
        val before = history.filter { it.externalId != null }.associateBy { it.externalId }
        val kept = history.filter { it.source == null || (it.startedAt ?: 0) < since }.toMutableList()
        val added = mutableListOf<Found>()

        // The same outing often arrives twice, from the watch's app and another one. Keep the fuller one.
        val ranked = found.filter { it.end - it.start >= SHORTEST_MS }
            .sortedWith(compareByDescending<Found> { listOfNotNull(it.meters, it.bpm, it.kcal.takeIf { k -> k > 0 }).size }.thenByDescending { it.end - it.start })
        for (f in ranked) {
            val twin = kept.indexOfFirst { it.startedAt != null && it.endedAt != null && same(it.startedAt, it.endedAt, f.start, f.end) }
            if (twin >= 0) {
                // Done in Pasingot while wearing the watch: one workout, with the watch filling the gaps.
                val own = kept[twin]
                kept[twin] = own.copy(bpm = own.bpm ?: f.bpm, meters = own.meters ?: f.meters)
            } else if (added.none { same(it.start, it.end, f.start, f.end) }) {
                added += f
            }
        }
        val imported = added.map { f ->
            val seconds = ((f.end - f.start) / 1000).toInt()
            WorkoutLog(
                day = Instant.ofEpochMilli(f.start).atZone(zone).toLocalDate().toEpochDay(),
                title = f.title, seconds = seconds, moves = 1, kcal = f.kcal,
                planned = before[f.id]?.planned ?: (seconds >= profile.minutes * 60 / 2),
                startedAt = f.start, endedAt = f.end, meters = f.meters, bpm = f.bpm,
                source = f.source, externalId = f.id, externalRevision = f.revision,
            )
        }
        return (kept + imported).sortedWith(compareBy({ it.day }, { it.startedAt ?: 0 }))
    }

    /**
     * Calories for a workout, resting burn included, as Pasingot counts its own. Null when the
     * source gave nothing useful, such as a total that is only resting calories.
     */
    fun kcal(active: Double?, total: Double?, kg: Double, seconds: Double): Int? {
        val resting = kcalFor(1.0, kg, seconds)
        if (active != null && active > 0) return (active + resting).roundToInt()
        return total?.takeIf { it > resting * 1.5 }?.roundToInt()
    }

    /** Phone and watch count the same steps, so take the higher count for a day, never the sum. */
    fun steps(known: Map<Long, Int>, vararg sources: Map<Long, Int>): Map<Long, Int> {
        val all = known.toMutableMap()
        for (s in sources) for ((day, n) in s) if (n > (all[day] ?: 0)) all[day] = n
        return all
    }
}
