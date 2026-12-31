package com.pasingot.app

import com.pasingot.app.data.Exercises
import com.pasingot.app.data.Store
import com.pasingot.app.domain.*
import com.pasingot.app.model.*
import com.pasingot.app.reminder.Reminders
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs

class PlanTest {
    private val monday = LocalDate.of(2026, 12, 21)
    private val setups = listOf(emptySet(), Item.entries.filter { it.setup == Setup.HOUSEHOLD }.toSet(), Item.entries.toSet(), setOf(Item.PULLUP_BAR))

    @Test fun `exercise ids are unique and steps are present`() {
        assertEquals(Exercises.all.size, Exercises.all.map { it.id }.toSet().size)
        assertTrue(Exercises.all.all { it.steps.size == 3 && it.difficulty in 1..3 })
    }

    @Test fun `every plan respects limits and lands near the time asked for`() {
        val off = mutableListOf<String>()
        for (goal in Goal.entries) for (level in Level.entries) for (items in setups) for (minutes in listOf(10, 15, 20, 30, 45))
            for (care in listOf(emptySet(), setOf(Care.KNEES), Care.entries.toSet())) for (quiet in listOf(false, true)) for (d in 0L..3L) {
                val p = Profile(goal = goal, level = level, items = items, minutes = minutes, care = care, quiet = quiet)
                val w = PlanBuilder.planFor(monday.plusDays(d * 2), p, 0, setOf(1, 3, 5, 7))
                val what = "$goal $level ${items.size} items $minutes min $care quiet=$quiet: ${w.title} ${w.minutes}"
                assertTrue(what, w.sets.any { it.part == Part.MAIN })
                for (s in w.sets) assertTrue("$what ${s.exercise.id}", PlanBuilder.allowed(s.exercise, p))
                val main = w.overview.filter { it.part == Part.MAIN }
                assertEquals(what, main.size, main.map { it.exercise.id }.toSet().size)
                if (abs(w.minutes - minutes) > maxOf(2, minutes / 7)) off += what
            }
        assertTrue("${off.size} off target\n" + off.take(12).joinToString("\n"), off.isEmpty())
    }

    @Test fun `flexibility session warms up, moves, then stretches`() {
        for (level in Level.entries) for (m in listOf(10, 20, 30, 45)) for (care in listOf(emptySet(), setOf(Care.KNEES), Care.entries.toSet())) {
            val w = PlanBuilder.extra(Focus.FLEXIBILITY, m, Profile(level = level, care = care), 0, 5)
            assertEquals(Part.WARMUP, w.sets.first().part)
            val first = w.sets.filter { it.part == Part.MAIN }.map { it.exercise.group }
            if (care.isEmpty() && m <= 20) assertEquals("$level $m", 1, w.rounds)
            assertTrue("$level $m $care", first.toSet() == setOf(Group.MOBILITY, Group.STRETCH) && first == first.sortedBy { it == Group.STRETCH })
        }
    }

    @Test fun `flexibility takes its turn for every goal`() {
        for (goal in Goal.entries) {
            val titles = (0L..69L).map { PlanBuilder.planFor(monday.plusDays(it), Profile(goal = goal), 0, setOf(1, 3, 5)).title }
            assertTrue("$goal", "Flexibility and mobility" in titles)
        }
    }

    @Test fun `extra workouts fit their time`() {
        for (f in Focus.entries) for (m in listOf(7, 10, 15, 20, 30)) {
            val w = PlanBuilder.extra(f, m, Profile(level = Level.INTERMEDIATE), 0, 100)
            assertTrue("$f $m -> ${w.minutes}", w.sets.isNotEmpty() && abs(w.minutes - m) <= 3)
        }
    }

    @Test fun `outdoor sessions fit their time and level`() {
        for (kind in Outdoor.entries) for (level in Level.entries) for (m in listOf(10, 15, 20, 30, 45, 60)) for (effort in listOf(-4, 0, 8)) {
            val w = PlanBuilder.outdoor(kind, m, Profile(level = level), effort, true)
            assertTrue("$kind $level $m effort $effort -> ${w.seconds / 60.0}", abs(w.seconds / 60.0 - m) <= 1.5)
            assertTrue(w.outside && w.sets.first().part == Part.WARMUP && w.sets.last().part == Part.COOLDOWN)
            assertTrue(w.sets.drop(1).all { it.restBefore == 0 && it.seconds!! >= 15 })
        }
    }

    @Test fun `a mix alternates home and outside and still covers every focus`() {
        val days = setOf(1, 3, 5)
        val p = Profile(place = Place.BOTH, outdoors = setOf(Outdoor.WALK, Outdoor.CYCLE))
        val plans = (0L..69L).map { monday.plusDays(it) }.filter { it.dayOfWeek.value in days }.map { PlanBuilder.planFor(it, p, 0, days) }
        for ((a, b) in plans.zipWithNext()) assertNotEquals(a.outside, b.outside)
        assertEquals(setOf("Walking", "Cycling"), plans.filter { it.outside }.map { it.title }.toSet())
        assertEquals(5, plans.filter { !it.outside }.map { it.title }.toSet().size)
    }

    @Test fun `sore knees never get a planned run, and a day can be switched`() {
        val p = Profile(place = Place.OUTSIDE, outdoors = setOf(Outdoor.RUN, Outdoor.JOG), care = setOf(Care.KNEES))
        assertEquals("Walking", PlanBuilder.planFor(monday, p, 0, setOf(1)).title)
        val data = AppData(profile = p, schedules = listOf(Schedule(0, setOf(1))), placeDay = monday.toEpochDay(), goOutside = false)
        assertFalse(PlanBuilder.forDay(data, p, monday).outside)
        assertTrue("only for that day", PlanBuilder.forDay(data, p, monday.plusDays(7)).outside)
    }

    @Test fun `plans are stable within a day and change between days`() {
        val p = Profile(items = setups[1])
        fun ids(d: Long) = PlanBuilder.planFor(monday.plusDays(d), p, 0, setOf(1, 3, 5)).sets.map { it.exercise.id }
        assertEquals(ids(0), ids(0))
        assertNotEquals(ids(0), ids(2))
    }

    @Test fun `focus cycle covers the whole list in order`() {
        val days = setOf(1, 3, 5)
        val seen = (0L..34L).map { monday.plusDays(it) }.filter { it.dayOfWeek.value in days }.map { PlanBuilder.focusOn(it, Goal.STAY_ACTIVE, days) }
        for ((a, b) in seen.zipWithNext()) assertNotEquals(a, b)
        assertEquals(5, seen.toSet().size)
    }

    @Test fun `harder effort means more work`() {
        val p = Profile(minutes = 20)
        fun reps(effort: Int) = PlanBuilder.planFor(monday, p, effort, setOf(1)).sets.first { it.reps != null }.let { it.reps!!.toDouble() / it.exercise.reps }
        assertTrue(reps(3) > reps(-3))
    }

    @Test fun `swap replaces the exercise`() {
        val p = Profile()
        val first = PlanBuilder.planFor(monday, p, 0, setOf(1)).sets.first { it.part == Part.MAIN }.exercise
        val other = PlanBuilder.alternatives(first, p, 0).first()
        val swapped = PlanBuilder.planFor(monday, p, 0, setOf(1), mapOf(first.id to other.id))
        assertTrue(swapped.sets.none { it.exercise.id == first.id } && swapped.sets.any { it.exercise.id == other.id })
    }

    private fun log(day: Long) = WorkoutLog(day, "x", 600, 5, 50, true)

    @Test fun `streak skips rest days and breaks on a missed day`() {
        val m = monday.toEpochDay()
        val plan = listOf(Schedule(m - 100, setOf(1, 3, 5)))
        assertEquals(0, Stats.streak(AppData(schedules = plan), m))
        assertEquals(3, Stats.streak(AppData(schedules = plan, workouts = listOf(log(m - 5), log(m - 3), log(m))), m))
        assertEquals("today not done yet", 2, Stats.streak(AppData(schedules = plan, workouts = listOf(log(m - 5), log(m - 3))), m))
        assertEquals("missed Friday", 1, Stats.streak(AppData(schedules = plan, workouts = listOf(log(m - 5), log(m))), m))
    }

    @Test fun `changing days does not rewrite the past`() {
        val m = monday.toEpochDay()
        val s = listOf(Schedule(m - 100, setOf(1))).changedTo(setOf(1, 2, 3, 4, 5, 6, 7), m)
        assertFalse(s.isTrainingDay(m - 1))
        assertTrue(s.isTrainingDay(m + 1))
        assertEquals(2, Stats.streak(AppData(schedules = s, workouts = listOf(log(m - 7), log(m))), m))
    }

    @Test fun `calorie guide is careful`() {
        val p = Profile(goal = Goal.LOSE_WEIGHT, sex = Sex.FEMALE, birthYear = 1990, heightCm = 160.0, weightKg = 70.0)
        val stay = Stats.calorieGuide(p.copy(goal = Goal.STAY_ACTIVE), 3, monday)!!
        assertTrue(Stats.calorieGuide(p, 3, monday)!! in 1200 until stay)
        assertNull("under 18", Stats.calorieGuide(p.copy(birthYear = 2012), 3, monday))
        val light = p.copy(weightKg = 46.0)
        assertEquals("no deficit at a low weight", Stats.calorieGuide(light.copy(goal = Goal.STAY_ACTIVE), 3, monday), Stats.calorieGuide(light, 3, monday))
        assertTrue(Stats.calorieGuide(p.copy(weightKg = 40.0, birthYear = 1930), 0, monday)!! >= 1200)
    }

    @Test fun `next reminder lands on a training day`() {
        val d = AppData(profile = Profile(), schedules = listOf(Schedule(0, setOf(1, 4))), reminder = Reminder(true, 18, 30))
        assertEquals(monday.atTime(18, 30), Reminders.nextTime(d, monday.atTime(9, 0)))
        assertEquals(monday.plusDays(3).atTime(18, 30), Reminders.nextTime(d, monday.atTime(18, 30)))
        assertEquals(monday.plusDays(7).atTime(18, 30), Reminders.nextTime(d.copy(schedules = listOf(Schedule(0, setOf(1)))), monday.atTime(20, 0)))
        assertNull(Reminders.nextTime(d.copy(reminder = Reminder(false)), LocalDateTime.now()))
    }

    @Test fun `data survives saving and loading`() {
        val d = AppData(profile = Profile(items = setOf(Item.CHAIR), care = setOf(Care.KNEES)), workouts = listOf(log(5)), water = mapOf(5L to 250), swaps = mapOf("a" to "b"))
        assertEquals(d, Store.decode(Store.encode(d)))
    }
}
