package com.pasingot.app.domain

import com.pasingot.app.data.Exercises
import com.pasingot.app.model.AppData
import com.pasingot.app.model.Care
import com.pasingot.app.model.Exercise
import com.pasingot.app.model.Goal
import com.pasingot.app.model.Group
import com.pasingot.app.model.Group.CORE
import com.pasingot.app.model.Group.LEGS
import com.pasingot.app.model.Group.PULL
import com.pasingot.app.model.Group.PUSH
import com.pasingot.app.model.Group.STRETCH
import com.pasingot.app.model.Group.WARMUP
import com.pasingot.app.model.Item
import com.pasingot.app.model.Level
import com.pasingot.app.model.Outdoor
import com.pasingot.app.model.Place
import com.pasingot.app.model.Profile
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

enum class Focus(val title: String, val groups: List<Group>) {
    FULL("Full body", listOf(LEGS, PUSH, PULL, CORE, Group.CARDIO)),
    SWEAT("Sweat session", listOf(Group.CARDIO, LEGS, Group.CARDIO, PUSH, CORE, Group.CARDIO, PULL)),
    UPPER("Upper body", listOf(PUSH, PULL, PUSH, CORE, PULL)),
    LOWER("Legs and glutes", listOf(LEGS, LEGS, CORE, LEGS)),
    CARDIO("Cardio", listOf(Group.CARDIO)),
    CARDIO_CORE("Cardio and core", listOf(Group.CARDIO, CORE)),
    MOBILITY("Strength and stretch", listOf(STRETCH, LEGS, PULL, STRETCH, CORE)),
    FLEXIBILITY("Flexibility and mobility", listOf(Group.MOBILITY, STRETCH)),
    STRETCHING("Stretch and relax", listOf(STRETCH, STRETCH, WARMUP)),
}

enum class Part(val title: String) { WARMUP("Warm-up"), MAIN("Main workout"), COOLDOWN("Cool-down") }

data class PlannedSet(
    val exercise: Exercise,
    val part: Part,
    val seconds: Int?,
    val reps: Int?,
    val restBefore: Int,
    val round: Int = 1,
    val rounds: Int = 1,
) {
    val workSeconds: Int
        get() = seconds ?: ((reps ?: 0) * exercise.secondsPerRep * if (exercise.perSide) 2 else 1).roundToInt()

    val target: String
        get() = when {
            seconds != null && exercise.perSide -> "${seconds / 2} sec each side"
            seconds != null -> shownDuration(seconds)
            exercise.perSide -> "$reps each side"
            else -> "$reps reps"
        }
}

class Workout(val title: String, val sets: List<PlannedSet>, val planned: Boolean) {
    val seconds = sets.sumOf { it.workSeconds + it.restBefore }
    val minutes = max(1, (seconds / 60.0).roundToInt())
    val outside = sets.any { it.exercise.group == Group.OUTSIDE }
    val outdoor: Outdoor? = if (outside) Outdoor.entries.firstOrNull { it.title == title } else null
    val rounds = sets.maxOfOrNull { it.rounds } ?: 1
    val items: Set<Item> = sets.mapNotNull { it.exercise.needs }.toSet()

    /** One entry per exercise in each part, for lists and the quick demo. */
    val overview: List<PlannedSet> = sets.distinctBy { it.part to it.exercise.id }

    fun kcal(kg: Double): Int =
        sets.sumOf { kcalFor(it.exercise.met, kg, it.workSeconds.toDouble()) + kcalFor(REST_MET, kg, it.restBefore.toDouble()) }
            .roundToInt()
}

/** "45 sec", "2 min" or "1 min 30 sec". */
fun shownDuration(seconds: Int): String = when {
    seconds < 90 && seconds != 60 -> "$seconds sec"
    seconds % 60 == 0 -> "${seconds / 60} min"
    else -> "${seconds / 60} min ${seconds % 60} sec"
}

const val REST_MET = 1.8
fun kcalFor(met: Double, kg: Double, seconds: Double) = met * kg * seconds / 3600.0

object PlanBuilder {
    private val cycles = mapOf(
        Goal.LOSE_WEIGHT to listOf(Focus.SWEAT, Focus.FULL, Focus.CARDIO, Focus.LOWER, Focus.CARDIO_CORE, Focus.FLEXIBILITY),
        Goal.BUILD_MUSCLE to listOf(Focus.UPPER, Focus.LOWER, Focus.FULL, Focus.FLEXIBILITY),
        Goal.ENDURANCE to listOf(Focus.CARDIO, Focus.SWEAT, Focus.LOWER, Focus.CARDIO_CORE, Focus.FLEXIBILITY),
        Goal.STAY_ACTIVE to listOf(Focus.FULL, Focus.CARDIO_CORE, Focus.UPPER, Focus.LOWER, Focus.FLEXIBILITY),
        Goal.MOBILITY to listOf(Focus.FLEXIBILITY, Focus.MOBILITY, Focus.FULL, Focus.STRETCHING),
    )

    /** Counts training days over time, so plans can take turns without skipping anything. */
    private fun turn(date: LocalDate, days: Set<Int>): Long {
        val week = Math.floorDiv(date.toEpochDay() + 3, 7L) // Epoch day 0 was a Thursday; weeks start on Monday.
        return week * max(1, days.size) + days.count { it < date.dayOfWeek.value }
    }

    private fun <T> List<T>.at(turn: Long): T = this[Math.floorMod(turn, size.toLong()).toInt()]

    /** What a home workout focuses on. */
    fun focusOn(date: LocalDate, goal: Goal, days: Set<Int>): Focus = cycles.getValue(goal).at(turn(date, days))

    fun plannedOutside(date: LocalDate, profile: Profile, days: Set<Int>): Boolean = when (profile.place) {
        Place.HOME -> false
        Place.OUTSIDE -> true
        Place.BOTH -> Math.floorMod(turn(date, days), 2L) == 1L
    }

    /** The workout for [date]. Set [outside] to choose the place instead of following the plan. */
    fun planFor(
        date: LocalDate, profile: Profile, effort: Int, days: Set<Int>, swaps: Map<String, String> = emptyMap(), outside: Boolean? = null,
    ): Workout {
        // With a mix, home and outside each move through their own list every second training day.
        val turn = if (profile.place == Place.BOTH) Math.floorDiv(turn(date, days), 2L) else turn(date, days)
        if (outside ?: plannedOutside(date, profile, days)) {
            val kinds = profile.outdoors.sorted().ifEmpty { listOf(Outdoor.WALK) }
            val gentle = kinds.filter { suits(it, profile) }.ifEmpty { listOf(Outdoor.WALK) }
            return outdoor(gentle.at(turn), profile.minutes, profile, effort, true)
        }
        val focus = cycles.getValue(profile.goal).at(turn)
        return build(profile, effort, focus.forTime(profile.minutes), profile.minutes, date.toEpochDay(), true, swaps)
    }

    /** The plan for [date] with today's own swaps and choice of place applied. */
    fun forDay(data: AppData, profile: Profile, date: LocalDate): Workout {
        val day = date.toEpochDay()
        return planFor(
            date, profile, data.effort, data.schedules.daysOn(day),
            if (data.swapDay == day) data.swaps else emptyMap(),
            data.goOutside.takeIf { data.placeDay == day },
        )
    }

    /** Jogging and running are left out for anyone protecting their knees. */
    fun suits(kind: Outdoor, p: Profile) = Care.KNEES !in p.care || kind == Outdoor.WALK || kind == Outdoor.CYCLE

    /** An outdoor session: easy start, timed efforts with easier breaks, easy finish. No equipment lists, no stops. */
    fun outdoor(kind: Outdoor, minutes: Int, p: Profile, effort: Int, planned: Boolean): Workout {
        val easy = if (kind == Outdoor.CYCLE) "rideeasy" else "walkeasy"
        val step = when (p.level) { Level.BEGINNER -> 0; Level.INTERMEDIATE -> 1; Level.ADVANCED -> 2 }
        // Seconds of effort and of easier movement in each round.
        val (hard, hardSeconds, breakSeconds) = when (kind) {
            Outdoor.WALK -> Triple("walkbrisk", listOf(120, 240, 300)[step], 60)
            Outdoor.JOG -> Triple("jog", listOf(60, 180, 420)[step], listOf(90, 60, 60)[step])
            Outdoor.RUN -> Triple("run", listOf(30, 90, 180)[step], listOf(90, 90, 90)[step])
            Outdoor.CYCLE -> Triple("ridehard", listOf(30, 60, 90)[step], listOf(150, 150, 120)[step])
        }
        val between = when (kind) {
            Outdoor.WALK, Outdoor.JOG -> "walkeasy"
            Outdoor.RUN -> if (step == 0) "walkeasy" else "jog"
            Outdoor.CYCLE -> "ridesteady"
        }
        val edge = (minutes * 60 * 0.15 / 30).roundToInt().coerceIn(2, 10) * 30
        val budget = minutes * 60 - 2 * edge
        val push = max(20, (hardSeconds * (1 + 0.1 * effort) / 10).roundToInt() * 10)
        val rounds = max(1, (budget.toDouble() / (push + breakSeconds)).roundToInt())
        // Share out what's left over, so the session ends when it said it would.
        val stretch = budget.toDouble() / (rounds * (push + breakSeconds))
        fun fit(seconds: Int) = max(15, (seconds * stretch / 5).roundToInt() * 5)
        fun set(id: String, part: Part, seconds: Int, round: Int = 1, of: Int = 1, rest: Int = 0) =
            PlannedSet(Exercises[id]!!, part, seconds, null, rest, round, of)
        val sets = buildList {
            add(set(easy, Part.WARMUP, edge, rest = FIRST_READY))
            for (r in 1..rounds) {
                add(set(hard, Part.MAIN, fit(push), r, rounds))
                // The cool-down follows the last effort directly.
                if (r < rounds || rounds == 1) add(set(between, Part.MAIN, fit(breakSeconds), r, rounds))
            }
            add(set(easy, Part.COOLDOWN, edge + if (rounds > 1) fit(breakSeconds) else 0))
        }
        return Workout(kind.title, sets, planned)
    }

    /** Nobody needs half an hour of only stretching, so longer sessions mix in strength. */
    private fun Focus.forTime(minutes: Int) = if (this == Focus.STRETCHING && minutes > 20) Focus.MOBILITY else this

    fun extra(focus: Focus, minutes: Int, profile: Profile, effort: Int, seed: Long, swaps: Map<String, String> = emptyMap()): Workout =
        build(profile, effort, focus.forTime(minutes), minutes, seed * 31 + focus.ordinal, false, swaps)

    fun allowed(e: Exercise, p: Profile): Boolean =
        (e.needs == null || e.needs in p.items) && !(p.quiet && e.jumps) && e.strains.none { it in p.care }

    private fun hardest(p: Profile, effort: Int): Int {
        val base = when (p.level) { Level.BEGINNER -> 1; Level.INTERMEDIATE -> 2; Level.ADVANCED -> 3 }
        return (base + if (effort >= 4) 1 else 0).coerceAtMost(3)
    }

    fun alternatives(e: Exercise, p: Profile, effort: Int): List<Exercise> =
        Exercises.all.filter { it.id != e.id && it.group == e.group && allowed(it, p) && it.difficulty <= max(e.difficulty, hardest(p, effort)) }

    private fun build(
        p: Profile, effort: Int, focus: Focus, minutes: Int, seed: Long, planned: Boolean, swaps: Map<String, String>,
    ): Workout {
        val cap = hardest(p, effort)
        val pool = Exercises.all.filter { allowed(it, p) }
        val score = pool.associate { e ->
            // Shuffle by day, but lean toward the user's own equipment and level.
            var s = Random(seed * 7919 + e.id.hashCode()).nextDouble()
            if (e.needs != null) s += 0.35
            s -= 0.3 * abs(cap - e.difficulty)
            e.id to s
        }
        fun ranked(group: Group) = pool.filter { it.group == group && it.difficulty <= cap }.sortedByDescending { score[it.id] }

        fun swap(e: Exercise) = swaps[e.id]?.let { Exercises[it] }?.takeIf { allowed(it, p) } ?: e

        val flexible = focus == Focus.FLEXIBILITY
        val stretchOnly = focus == Focus.STRETCHING || flexible
        // Flexibility warms up too, but its stretches come last anyway, so it needs no cool-down.
        val edge = if (flexible) 2 else if (stretchOnly) 0 else if (minutes <= 10) 2 else if (minutes < 30) 3 else 4
        val volume = when (p.level) { Level.BEGINNER -> 0.85; Level.INTERMEDIATE -> 1.0; Level.ADVANCED -> 1.25 } * (1 + 0.06 * effort)
        val rest = when (p.goal) {
            Goal.LOSE_WEIGHT, Goal.ENDURANCE -> 20
            Goal.BUILD_MUSCLE -> 40
            Goal.STAY_ACTIVE -> 30
            Goal.MOBILITY -> 20
        } + if (p.level == Level.BEGINNER) 10 else 0
        val longer = if (p.goal == Goal.ENDURANCE) 1.2 else 1.0

        fun side(group: Group, part: Part) = ranked(group).take(edge).map { e ->
            swap(e).let { PlannedSet(it, part, it.seconds, null, EDGE_REST) }
        }
        val warmup = side(WARMUP, Part.WARMUP)
        val cooldown = if (flexible) emptyList() else side(STRETCH, Part.COOLDOWN)

        // Deal exercises in the order of the focus, never the same one twice.
        val queues = focus.groups.distinct().associateWith { ArrayDeque(ranked(it)) }
        val main = mutableListOf<Exercise>()
        var turn = 0
        while (main.size < (if (flexible) 24 else if (stretchOnly) 12 else 8) && queues.values.any { it.isNotEmpty() }) {
            queues.getValue(focus.groups[turn++ % focus.groups.size]).removeFirstOrNull()?.let { main += it }
        }

        // When few moves suit someone, borrow from other areas instead of repeating the same three.
        val enough = (minutes / 5).coerceIn(4, 7)
        if (!stretchOnly && main.size < enough) {
            val spare = listOf(LEGS, CORE, PUSH, PULL, Group.CARDIO).map { g -> ArrayDeque(ranked(g).filter { it !in main }) }
            while (main.size < enough && spare.any { it.isNotEmpty() }) {
                spare.forEach { q -> if (main.size < enough) q.removeFirstOrNull()?.let { main += it } }
            }
        }

        fun main(e: Exercise, round: Int, rounds: Int): PlannedSet {
            val stretch = e.group == STRETCH || e.group == WARMUP || e.group == Group.MOBILITY
            val seconds = e.seconds?.let { if (stretch) it else max(15, (it * volume * longer / 5).roundToInt() * 5) }
            // Timed two-sided moves split evenly, so keep them divisible by 10.
            val even = if (seconds != null && e.perSide) (seconds / 10.0).roundToInt() * 10 else seconds
            val reps = if (e.seconds == null) max(4, (e.reps * volume * longer).roundToInt()) else null
            return PlannedSet(e, Part.MAIN, even, reps, if (stretch) EDGE_REST else rest, round, rounds)
        }

        // Choose how many exercises and rounds land closest to the time asked for.
        val budget = minutes * 60 - (warmup + cooldown).sumOf { it.workSeconds + it.restBefore }
        var best: List<PlannedSet> = emptyList()
        var bestCost = Double.MAX_VALUE
        val fewest = minOf(3, main.size)
        for (count in fewest..main.size) {
            val chosen = main.take(count).map(::swap).distinctBy { it.id }
            for (rounds in 1..6) {
                val sets = (1..rounds).flatMap { r -> chosen.map { main(it, r, rounds) } }
                    // Moving first and holding still afterwards is kinder to cold muscles.
                    .let { all -> if (flexible) all.sortedBy { it.exercise.group == STRETCH } else all }
                val off = abs(sets.sumOf { it.workSeconds + it.restBefore } - budget) / 60.0
                val shape = if (flexible) (rounds - 1) * 3.0 else if (stretchOnly) (rounds - 1) * 0.6 else abs(rounds - 3) * 0.35
                if (off + shape < bestCost) {
                    bestCost = off + shape
                    best = sets
                }
            }
        }
        val all = warmup + best + cooldown
        return Workout(focus.title, all.mapIndexed { i, s -> if (i == 0) s.copy(restBefore = FIRST_READY) else s }, planned)
    }

    /** Short pause that shows the next move, used around warm-ups and stretches. */
    private const val EDGE_REST = 8
    private const val FIRST_READY = 10
}
