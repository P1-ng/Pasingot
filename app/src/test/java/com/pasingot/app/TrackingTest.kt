package com.pasingot.app

import com.pasingot.app.data.Store
import com.pasingot.app.domain.*
import com.pasingot.app.model.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

class TrackingTest {
    private val zone = ZoneId.of("Asia/Manila")
    private val lat = 10.3
    private val lon = 123.9
    private val perMeter = 1 / 111_194.93

    /** Walks north at [speed] m/s with one fix a second, wobbling by [noise] metres. */
    private fun RouteTracker.go(seconds: Int, speed: Double, noise: Double = 0.0, from: Double = 0.0, t0: Long = 0, accuracy: Float = 5f): Double {
        val random = Random(4)
        for (s in 0..seconds) {
            val north = from + s * speed + (random.nextDouble() - 0.5) * 2 * noise
            add(Fix(lat + north * perMeter, lon + (random.nextDouble() - 0.5) * 2 * noise * perMeter, accuracy, t0 + s * 1000L))
        }
        return from + seconds * speed
    }

    @Test fun `distance is right for a walk, run and ride`() {
        for (speed in listOf(1.2, 3.0, 7.0)) {
            val t = RouteTracker(25.0)
            t.go(600, speed, noise = 2.0)
            assertEquals(600 * speed, t.meters, 600 * speed * 0.06)
            assertEquals(speed, t.speed(600_000)!!, speed * 0.25)
        }
    }

    @Test fun `standing still adds nothing and has no pace`() {
        val t = RouteTracker(9.0)
        t.go(600, 0.0, noise = 3.0, accuracy = 9f)
        assertEquals(0.0, t.meters, 0.1)
        assertNull(t.speed(600_000))
    }

    @Test fun `a GPS jump, a weak fix and a pause are left out`() {
        val t = RouteTracker(9.0)
        var at = t.go(100, 3.0)
        t.add(Fix(lat + 0.02, lon, 5f, 101_000))
        t.add(Fix(lat, lon + 0.001, 80f, 102_000))
        at = t.go(100, 3.0, from = at, t0 = 103_000)
        assertEquals(600.0, t.meters, 12.0)
        t.breakLine()
        t.go(100, 3.0, from = at + 5000, t0 = 900_000)
        assertEquals(900.0, t.meters, 18.0)
    }

    @Test fun `a wrong first fix does not block the rest`() {
        val t = RouteTracker(9.0)
        t.add(Fix(lat + 0.5, lon, 5f, 0))
        t.go(300, 3.0, t0 = 1000)
        assertEquals(900.0, t.meters, 40.0)
    }

    @Test fun `pace and distance read naturally`() {
        assertEquals("5:33 /km", shownSpeed(3.0, false, true))
        assertEquals("8:56 /mi", shownSpeed(3.0, false, false))
        assertEquals("21.6 km/h", shownSpeed(6.0, true, true))
        assertEquals("– /km", shownSpeed(null, false, true))
        assertEquals("3.42 km", 3420.0.shownDistance(true))
    }

    private val day = LocalDate.of(2026, 12, 21)
    private fun ms(hour: Int, minute: Int = 0, on: LocalDate = day) = on.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
    private val since = ms(0, on = day.minusDays(20))
    private val profile = Profile(minutes = 20)
    private fun found(id: String, start: Long, end: Long, meters: Double? = null, bpm: Int? = null, source: String = "Watch") =
        Found(id, 1, source, "Running", start, end, meters, 200, bpm)
    private fun merge(history: List<WorkoutLog>, vararg f: Found) = Import.merge(history, f.toList(), since, profile, zone)

    @Test fun `a run with only the watch is added and ticks off the day`() {
        val h = merge(emptyList(), found("a", ms(6), ms(6, 30), 5000.0, 150))
        val w = h.single()
        assertEquals(day.toEpochDay(), w.day)
        assertTrue(w.counts && w.planned && w.source == "Watch" && w.seconds == 1800)
        assertEquals(1, Stats.streak(AppData(workouts = h), day.toEpochDay()))
        assertEquals("reading it again changes nothing", h, merge(h, found("a", ms(6), ms(6, 30), 5000.0, 150)))
    }

    @Test fun `short outings show up without ticking off the day, and tiny ones are ignored`() {
        val h = merge(emptyList(), found("walk", ms(9), ms(9, 7)), found("blip", ms(11), ms(11, 3)))
        assertEquals(listOf("walk"), h.map { it.externalId })
        assertFalse(h.single().counts)
        assertEquals(0, Stats.streak(AppData(workouts = h), day.toEpochDay()))
    }

    @Test fun `stopping after a minute does not tick off the day`() {
        fun own(seconds: Int, planned: Boolean) = WorkoutLog(day.toEpochDay(), "Walking", seconds, 0, 4, planned)
        assertFalse(own(70, false).counts)
        assertTrue(own(420, false).counts && own(200, true).counts)
    }

    @Test fun `phone and watch together make one workout`() {
        val own = WorkoutLog(day.toEpochDay(), "Jogging", 1700, 9, 210, true, ms(6), ms(6, 29))
        val h = merge(listOf(own), found("a", ms(5, 59), ms(6, 31), 4000.0, 145))
        assertEquals(listOf(own.copy(meters = 4000.0, bpm = 145)), h)
    }

    @Test fun `the same run from two apps is kept once, with the fuller details`() {
        val h = merge(emptyList(), found("a", ms(6), ms(6, 30), source = "Other"), found("b", ms(6), ms(6, 29), 5000.0, 150))
        assertEquals(listOf("b"), h.map { it.externalId })
    }

    @Test fun `edits and deletions at the source carry over, older imports stay`() {
        val old = WorkoutLog(day.minusDays(40).toEpochDay(), "Running", 1800, 1, 200, true, ms(6, on = day.minusDays(40)), ms(7, on = day.minusDays(40)), source = "Watch", externalId = "old")
        val h = merge(listOf(old), found("a", ms(6), ms(6, 30)), found("b", ms(18), ms(18, 30)))
        assertEquals(listOf("old", "a", "b"), h.map { it.externalId })
        assertEquals(listOf("old", "b"), merge(h, found("b", ms(18), ms(18, 30))).map { it.externalId })
    }

    @Test fun `steps from phone and watch are never added together`() {
        assertEquals(mapOf(1L to 5000, 2L to 900, 3L to 70), Import.steps(mapOf(1L to 100, 3L to 70), mapOf(1L to 4000, 2L to 900), mapOf(1L to 5000, 3L to 20)))
    }

    @Test fun `resting calories are not mistaken for a workout`() {
        assertNull(Import.kcal(null, 43.0, 70.0, 2400.0))
        assertNull(Import.kcal(null, null, 70.0, 2400.0))
        assertEquals(420, Import.kcal(null, 420.0, 70.0, 2400.0))
        assertEquals(447, Import.kcal(400.0, null, 70.0, 2400.0))
    }

    @Test fun `history saved by version 1_0 still opens`() {
        val text = """{"version":1,"profile":{"name":"A"},"workouts":[{"day":5,"title":"Full body","seconds":600,"moves":9,"kcal":50,"planned":true}]}"""
        val w = Store.decode(text).workouts.single()
        assertTrue(w.counts && w.startedAt == null && w.meters == null)
        assertEquals(listOf(w), merge(listOf(w)))
    }
}
