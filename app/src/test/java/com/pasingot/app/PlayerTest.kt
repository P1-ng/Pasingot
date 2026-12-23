package com.pasingot.app

import com.pasingot.app.data.Exercises
import com.pasingot.app.domain.*
import com.pasingot.app.model.Profile
import com.pasingot.app.player.*
import org.junit.Assert.*
import org.junit.Test

class PlayerTest {
    private fun set(id: String, seconds: Int? = null, reps: Int? = null, rest: Int = 10) = PlannedSet(Exercises[id]!!, Part.MAIN, seconds, reps, rest)
    private fun PlayerEngine.run(seconds: Int) = (1..seconds * 20).flatMap { tick(50) }

    @Test fun `timed set counts down and moves on`() {
        val e = PlayerEngine(Workout("t", listOf(set("jack", 30), set("squat", reps = 10)), true))
        val ready = e.run(10)
        assertEquals(listOf(3, 2, 1), ready.filterIsInstance<Cue.Count>().map { it.number })
        assertTrue(ready.last() is Cue.Go)
        val work = e.run(30)
        assertTrue(Cue.Halfway in work)
        assertTrue(work.last() is Cue.Ready)
        assertEquals(1, e.state.setsDone)
    }

    @Test fun `rep set waits for the user`() {
        val e = PlayerEngine(Workout("t", listOf(set("squat", reps = 10)), true))
        e.skip()
        e.run(500)
        assertEquals(Stage.WORK, e.state.stage)
        assertEquals(listOf(Cue.Finished), e.finishSet())
        assertEquals(1, e.state.setsDone)
        // An idle phone doesn't keep earning calories: at most twice the expected time counts.
        assertTrue(e.state.kcalPerKg <= kcalFor(5.0, 1.0, 51.0))
    }

    @Test fun `two-sided timed set calls the switch once`() {
        val e = PlayerEngine(Workout("t", listOf(set("quad", 40)), true))
        e.skip()
        assertEquals(1, e.run(40).count { it == Cue.SwitchSides })
    }

    @Test fun `pause skip back and extra rest`() {
        val e = PlayerEngine(Workout("t", listOf(set("jack", 30), set("box", 30)), true))
        e.setPaused(true)
        assertTrue(e.run(60).isEmpty())
        e.setPaused(false)
        e.addRest(20)
        assertEquals(30_000, e.state.clockMs)
        e.skip(); e.skip()
        assertEquals(1, e.state.index)
        assertEquals("skipped sets don't count", 0, e.state.setsDone)
        e.back()
        assertEquals(0, e.state.index)
        assertEquals(Stage.READY, e.state.stage)
    }

    @Test fun `outdoor intervals follow on without a rest and are announced`() {
        val w = PlanBuilder.outdoor(com.pasingot.app.model.Outdoor.JOG, 15, Profile(), 0, true)
        val e = PlayerEngine(w)
        val cues = e.run(w.seconds + 1)
        assertEquals(Stage.FINISHED, e.state.stage)
        assertEquals(w.sets.size - 1, cues.count { it is Cue.Go && it.announce })
        assertEquals(1, cues.count { it is Cue.Go && !it.announce })
    }

    @Test fun `a whole plan runs to the end`() {
        val w = PlanBuilder.extra(Focus.FULL, 15, Profile(), 0, 7)
        val e = PlayerEngine(w)
        var guard = 0
        while (e.state.stage != Stage.FINISHED && guard++ < 100_000) {
            e.tick(50)
            if (e.state.stage == Stage.WORK && e.set.seconds == null) e.finishSet()
        }
        assertEquals(w.sets.size, e.state.setsDone)
    }
}
