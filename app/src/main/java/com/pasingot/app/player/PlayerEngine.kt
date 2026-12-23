package com.pasingot.app.player

import com.pasingot.app.domain.Part
import com.pasingot.app.domain.PlannedSet
import com.pasingot.app.domain.REST_MET
import com.pasingot.app.domain.Workout
import com.pasingot.app.domain.kcalFor

enum class Stage { READY, WORK, FINISHED }

/** Moments the voice coach or phone may react to. */
sealed interface Cue {
    data class Ready(val set: PlannedSet, val seconds: Int, val first: Boolean) : Cue
    /** [announce] is set when no rest introduced this set. */
    data class Go(val set: PlannedSet, val announce: Boolean) : Cue
    data class Count(val number: Int) : Cue
    data object SwitchSides : Cue
    data object Halfway : Cue
    data object Finished : Cue
}

data class PlayerState(
    val index: Int = 0,
    val stage: Stage = Stage.READY,
    /** Time left when counting down, or time spent when working through reps. */
    val clockMs: Long = 0,
    val stageMs: Long = 0,
    val paused: Boolean = false,
    val activeMs: Long = 0,
    val setsDone: Int = 0,
    val mainSetsDone: Int = 0,
    val kcalPerKg: Double = 0.0,
)

/** Runs a workout. Has no Android dependencies: time only moves through [tick]. */
class PlayerEngine(val workout: Workout) {
    var state = ready(PlayerState(), 0)
        private set

    val set: PlannedSet get() = workout.sets[state.index.coerceAtMost(workout.sets.lastIndex)]
    private val counting get() = state.stage == Stage.READY || set.seconds != null

    fun begin(): List<Cue> = listOf(readyCue())

    private fun ready(s: PlayerState, index: Int): PlayerState {
        val ms = workout.sets[index].restBefore * 1000L
        return s.copy(index = index, stage = Stage.READY, clockMs = ms, stageMs = ms)
    }
    private fun readyCue() = Cue.Ready(set, set.restBefore, state.index == 0)

    private fun enter(index: Int): List<Cue> {
        state = ready(state, index)
        return if (set.restBefore > 0) listOf(readyCue()) else work(announce = true)
    }

    private fun work(announce: Boolean = false): List<Cue> {
        val ms = (set.seconds ?: 0) * 1000L
        state = state.copy(stage = Stage.WORK, clockMs = ms, stageMs = ms)
        return listOf(Cue.Go(set, announce))
    }

    fun tick(dt: Long): List<Cue> {
        if (state.paused || state.stage == Stage.FINISHED || dt <= 0) return emptyList()
        val working = state.stage == Stage.WORK
        // A rep set left running while the phone sits idle shouldn't keep adding calories.
        val credited = working && (set.seconds != null || state.clockMs < set.workSeconds * 2000L)
        val met = if (credited) set.exercise.met else if (working) 0.0 else REST_MET
        state = state.copy(activeMs = state.activeMs + dt, kcalPerKg = state.kcalPerKg + kcalFor(met, 1.0, dt / 1000.0))

        if (!counting) {
            state = state.copy(clockMs = state.clockMs + dt)
            return emptyList()
        }
        val before = state.clockMs
        val after = before - dt
        if (after <= 0) return if (working) finishSet() else work()
        state = state.copy(clockMs = after)

        fun crossed(ms: Long) = before > ms && after <= ms
        for (n in 3 downTo 1) if (crossed(n * 1000L)) return listOf(Cue.Count(n))
        if (working && crossed(state.stageMs / 2)) {
            if (set.exercise.perSide) return listOf(Cue.SwitchSides)
            if (state.stageMs >= 30_000) return listOf(Cue.Halfway)
        }
        return emptyList()
    }

    /** Marks the current set as done and moves on. */
    fun finishSet(): List<Cue> {
        if (state.stage != Stage.WORK) return emptyList()
        state = state.copy(
            setsDone = state.setsDone + 1,
            mainSetsDone = state.mainSetsDone + if (set.part == Part.MAIN) 1 else 0,
        )
        return advance()
    }

    /** Ends a rest early, or skips a set without counting it. */
    fun skip(): List<Cue> = when (state.stage) {
        Stage.READY -> work()
        Stage.WORK -> advance()
        Stage.FINISHED -> emptyList()
    }

    fun back(): List<Cue> {
        if (state.stage == Stage.FINISHED) return emptyList()
        return enter((state.index - 1).coerceAtLeast(0))
    }

    private fun advance(): List<Cue> {
        if (state.index == workout.sets.lastIndex) {
            state = state.copy(stage = Stage.FINISHED)
            return listOf(Cue.Finished)
        }
        return enter(state.index + 1)
    }

    fun addRest(seconds: Int) {
        if (state.stage == Stage.READY) {
            state = state.copy(clockMs = state.clockMs + seconds * 1000L, stageMs = maxOf(state.stageMs, state.clockMs + seconds * 1000L))
        }
    }

    fun setPaused(paused: Boolean) {
        state = state.copy(paused = paused)
    }
}
