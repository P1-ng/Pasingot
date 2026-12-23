package com.pasingot.app.domain

import com.pasingot.app.model.Outdoor
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

const val M_PER_MILE = 1609.344

data class Fix(val lat: Double, val lon: Double, val accuracy: Float, val timeMs: Long)

/** Metres between two points on the earth. */
fun metersBetween(a: Fix, b: Fix): Double {
    fun rad(deg: Double) = deg * PI / 180
    val h = sin(rad(b.lat - a.lat) / 2).pow(2) + cos(rad(a.lat)) * cos(rad(b.lat)) * sin(rad(b.lon - a.lon) / 2).pow(2)
    return 2 * 6_371_000 * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

/**
 * Adds up distance from GPS fixes. GPS wobbles by several metres even when you stand still, so
 * movement only counts once it's larger than the fix's own error. Only the total is kept, never
 * the places.
 */
class RouteTracker(private val topSpeed: Double) {
    var meters = 0.0
        private set
    private var anchor: Fix? = null
    private var rejected = 0
    private val recent = ArrayDeque<Pair<Long, Double>>()

    fun add(fix: Fix) {
        if (fix.accuracy > WORST_ACCURACY) return
        val from = anchor
        if (from == null) {
            anchor = fix
            recent.addLast(fix.timeMs to meters)
            return
        }
        val seconds = (fix.timeMs - from.timeMs) / 1000.0
        if (seconds <= 0) return
        val moved = metersBetween(from, fix)
        if (moved < max(5f, fix.accuracy)) return
        if (moved / seconds > topSpeed) {
            // A jump nobody could run. If it keeps up, the earlier point was the wrong one.
            if (++rejected >= 5) breakLine()
            return
        }
        rejected = 0
        meters += moved
        anchor = fix
        recent.addLast(fix.timeMs to meters)
        while (recent.size > 2 && fix.timeMs - recent.first().first > WINDOW_MS) recent.removeFirst()
    }

    /** Call when pausing, so the way to the water fountain isn't measured. */
    fun breakLine() {
        anchor = null
        rejected = 0
        recent.clear()
    }

    /** Speed over the last half minute or so, or null when standing still or not sure yet. */
    fun speed(nowMs: Long): Double? {
        val (firstMs, firstM) = recent.firstOrNull() ?: return null
        val (lastMs, lastM) = recent.last()
        if (lastMs - firstMs < 8_000 || nowMs - lastMs > 20_000) return null
        return (lastM - firstM) / ((lastMs - firstMs) / 1000.0)
    }

    companion object {
        private const val WORST_ACCURACY = 30f
        private const val WINDOW_MS = 35_000L

        fun topSpeed(kind: Outdoor?) = if (kind == Outdoor.CYCLE) 25.0 else 9.0
    }
}

fun Double.shownDistance(metric: Boolean): String =
    if (metric) "%.2f km".format(this / 1000) else "%.2f mi".format(this / M_PER_MILE)

/** Pace for people on foot, speed for cyclists. */
fun shownSpeed(metersPerSecond: Double?, cycling: Boolean, metric: Boolean): String {
    val unit = if (metric) 1000.0 else M_PER_MILE
    val name = if (metric) "km" else "mi"
    if (cycling) return if (metersPerSecond == null) "– $name/h" else "%.1f $name/h".format(metersPerSecond * 3600 / unit)
    if (metersPerSecond == null || metersPerSecond < 0.4) return "– /$name"
    val seconds = (unit / metersPerSecond).roundToInt()
    return "%d:%02d /$name".format(seconds / 60, seconds % 60)
}
