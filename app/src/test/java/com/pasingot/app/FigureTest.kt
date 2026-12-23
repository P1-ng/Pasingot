package com.pasingot.app

import com.pasingot.app.data.Exercises
import com.pasingot.app.figure.*
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

class FigureTest {
    private fun len(a: Pt, b: Pt) = hypot(a.x - b.x, a.y - b.y)

    @Test fun `figures stay in frame and above the floor`() {
        val problems = mutableListOf<String>()
        for (e in Exercises.all) for (i in 0 until 60) {
            val j = e.anim.jointsAt(i / 60f)
            for ((name, p) in listOf(
                "head" to j.headCenter, "handR" to j.armR[2], "handL" to j.armL[2], "footR" to j.legR[2], "footL" to j.legL[2],
                "kneeR" to j.legR[1], "kneeL" to j.legL[1], "elbowR" to j.armR[1], "elbowL" to j.armL[1], "hip" to j.hip,
            )) {
                if (p.x !in 3f..127f || p.y !in 1f..107f) problems += "${e.id}@$i $name ${p.x.toInt()},${p.y}"
            }
        }
        assertTrue(problems.groupBy { it.substringBefore(',') .replace(Regex("@\\d+"), "") }.map { it.value.first() }.joinToString("\n"), problems.isEmpty())
    }

    @Test fun `pinned hands and feet can be reached`() {
        val problems = mutableListOf<String>()
        for (e in Exercises.all) for ((k, key) in e.anim.keys.withIndex()) {
            val j = e.anim.jointsBetween(key.pose, key.pose, 0f)
            fun check(name: String, limb: Limb, end: Pt) {
                if (limb is At && len(Pt(limb.x, limb.y), end) > 2.5f) problems += "${e.id} key $k $name off by ${len(Pt(limb.x, limb.y), end)}"
            }
            check("armR", key.pose.armR, j.armR[2]); check("armL", key.pose.armL, j.armL[2])
            check("legR", key.pose.legR, j.legR[2]); check("legL", key.pose.legL, j.legL[2])
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    /** Writes every movement to build/figures.html, to look over by eye. */
    @Test fun `draw contact sheet`() {
        val colors = mapOf(Ink.FAR to "#7d8a93", Ink.BODY to "#10222f", Ink.SHIRT to "#cf3812", Ink.PROP to "#72848f", Ink.PROP_SOFT to "#c6d2da", Ink.GEAR to "#11629e")
        fun svg(a: Anim, phase: Float) = buildString {
            fun p(q: Pt) = "${q.x},${105 - q.y}"
            append("<svg viewBox='0 0 130 112' width='150'>")
            for (s in a.shapesAt(phase)) when (s) {
                is Dot -> append("<circle cx='${s.at.x}' cy='${105 - s.at.y}' r='${s.r}' fill='${colors[s.ink]}'/>")
                is Ring -> append("<circle cx='${s.at.x}' cy='${105 - s.at.y}' r='${s.r}' fill='none' stroke='${colors[s.ink]}' stroke-width='${s.width}'/>")
                is Box -> append("<rect x='${s.x}' y='${105 - s.y - s.h}' width='${s.w}' height='${s.h}' rx='${s.round}' fill='${colors[s.ink]}'/>")
                is Stroke -> append("<polyline points='${s.points.joinToString(" ") { p(it) }}' fill='none' stroke='${colors[s.ink]}' stroke-width='${s.width}' stroke-linecap='round' stroke-linejoin='round'/>")
                is Curve -> append("<path d='M${p(s.from)} Q${p(s.control)} ${p(s.to)}' fill='none' stroke='${colors[s.ink]}' stroke-width='${s.width}' stroke-linecap='round'/>")
            }
            append("</svg>")
        }
        val rows = Exercises.all.distinctBy { it.anim }.joinToString("") { e ->
            var ms = 0
            val phases = e.anim.keys.map { (ms.toFloat() / e.anim.totalMs).also { _ -> ms += it.ms } }.distinct().take(4)
            val mid = phases.zipWithNext { a, b -> (a + b) / 2 }.take(1)
            "<div><b>${e.name}</b><br>" + (phases + mid).joinToString("") { svg(e.anim, it) } + "</div>"
        }
        File(System.getProperty("figures.out") ?: return).writeText("<meta charset=utf8><style>body{font:12px sans-serif;display:grid;grid-template-columns:1fr 1fr;gap:6px;margin:8px}svg{background:#fff;border:1px solid #ddd}</style>$rows")
    }
}
