package com.pasingot.app.figure

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The demo figure is a small skeleton posed in a 130 x 112 space: x runs right, y runs up, and the
 * floor is y = 0. Side views face right. Angles are degrees: 0 right, 90 up, 180 left, -90 down.
 *
 * Everything here is plain Kotlin with no Android types, so poses can be checked in unit tests.
 */
const val SCENE_W = 130f
const val SCENE_H = 112f

private const val TORSO = 26f
private const val ARM_ROOT = 24f
private const val HEAD_AT = 9.5f
const val HEAD_R = 5.6f
const val UPPER_ARM = 13f
const val FOREARM = 13f
const val THIGH = 20f
const val SHIN = 20f
private const val FOOT = 7f
private const val SHOULDER_HALF = 7f
private const val HIP_HALF = 4f

data class Pt(val x: Float, val y: Float)

private operator fun Pt.plus(o: Pt) = Pt(x + o.x, y + o.y)
private fun dir(deg: Float, len: Float): Pt {
    val r = deg * PI.toFloat() / 180f
    return Pt(cos(r) * len, sin(r) * len)
}
private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun mix(a: Pt, b: Pt, t: Float) = Pt(mix(a.x, b.x, t), mix(a.y, b.y, t))

/** How an arm or leg is placed: pinned to a point, or posed by its two segment angles. */
sealed interface Limb
data class At(val x: Float, val y: Float) : Limb
data class Ang(val upper: Float, val lower: Float = upper) : Limb

data class Pose(
    val hip: Pt,
    val torso: Float = 90f,
    val head: Float = torso,
    /** Positive bows the spine toward the figure's back. */
    val curve: Float = 0f,
    val armR: Limb,
    val armL: Limb = armR,
    val legR: Limb,
    val legL: Limb = legR,
    val toeR: Float = 0f,
    val toeL: Float = toeR,
)

data class Key(val pose: Pose, val ms: Int)

enum class Held { NONE, DUMBBELL, BOTTLE, BACKPACK, KETTLEBELL, TOWEL, BAND }

sealed interface Prop
data class Chair(val x1: Float, val x2: Float, val backOnLeft: Boolean) : Prop
data class Step(val x1: Float, val x2: Float) : Prop
data class Wall(val x: Float, val onLeft: Boolean) : Prop
data class Bar(val y: Float) : Prop
data class Anchor(val x: Float, val y: Float) : Prop
data object Bike : Prop

const val SEAT_Y = 22f
const val STEP_Y = 14f
val CRANK = Pt(60f, 19f)

class Anim(
    val keys: List<Key>,
    val front: Boolean = false,
    val held: Held = Held.NONE,
    val prop: Prop? = null,
) {
    val totalMs = keys.sumOf { it.ms }
}

class Joints(
    val hip: Pt,
    val shoulder: Pt,
    val spineControl: Pt,
    val headCenter: Pt,
    val armR: List<Pt>,
    val armL: List<Pt>,
    val legR: List<Pt>,
    val legL: List<Pt>,
    val toeR: Pt,
    val toeL: Pt,
)

/** Two-bone reach: returns the middle joint and the end, never stretching the limb. */
private fun reach(root: Pt, target: Pt, a: Float, b: Float, bend: Float): Pair<Pt, Pt> {
    val dx = target.x - root.x
    val dy = target.y - root.y
    val dist = hypot(dx, dy).coerceAtLeast(0.01f)
    val d = min(dist, a + b - 0.01f)
    val ux = dx / dist
    val uy = dy / dist
    val along = (a * a - b * b + d * d) / (2 * d)
    val off = sqrt(max(0f, a * a - along * along)) * bend
    val mid = Pt(root.x + ux * along - uy * off, root.y + uy * along + ux * off)
    return mid to Pt(root.x + ux * d, root.y + uy * d)
}

private fun solve(root: Pt, limb: Limb, a: Float, b: Float, bend: Float): List<Pt> = when (limb) {
    is Ang -> {
        val mid = root + dir(limb.upper, a)
        listOf(root, mid, mid + dir(limb.lower, b))
    }
    is At -> reach(root, Pt(limb.x, limb.y), a, b, bend).let { listOf(root, it.first, it.second) }
}

private fun solveMix(root: Pt, from: Limb, to: Limb, t: Float, a: Float, b: Float, bend: Float): List<Pt> =
    when {
        from is Ang && to is Ang ->
            solve(root, Ang(mix(from.upper, to.upper, t), mix(from.lower, to.lower, t)), a, b, bend)
        from is At && to is At ->
            solve(root, At(mix(from.x, to.x, t), mix(from.y, to.y, t)), a, b, bend)
        else -> {
            // One end is pinned and the other is posed: aim for the point between the two.
            val end = mix(solve(root, from, a, b, bend)[2], solve(root, to, a, b, bend)[2], t)
            solve(root, At(end.x, end.y), a, b, bend)
        }
    }

fun Anim.jointsBetween(p: Pose, q: Pose, t: Float): Joints {
    val hip = mix(p.hip, q.hip, t)
    val torso = mix(p.torso, q.torso, t)
    val shoulder = hip + dir(torso, TORSO)
    val armRoot = hip + dir(torso, ARM_ROOT)
    val side = dir(torso - 90f, 1f)
    val shoulderHalf = if (front) SHOULDER_HALF else 0f
    val hipHalf = if (front) HIP_HALF else 0f
    fun off(at: Pt, by: Float) = Pt(at.x + side.x * by, at.y + side.y * by)

    // Side views flex elbows one way and knees the other; front views flex outward on each side.
    val elbowR = if (front) 1f else -1f
    val kneeL = if (front) -1f else 1f
    val armR = solveMix(off(armRoot, shoulderHalf), p.armR, q.armR, t, UPPER_ARM, FOREARM, elbowR)
    val armL = solveMix(off(armRoot, -shoulderHalf), p.armL, q.armL, t, UPPER_ARM, FOREARM, -1f)
    val legR = solveMix(Pt(hip.x + hipHalf, hip.y), p.legR, q.legR, t, THIGH, SHIN, 1f)
    val legL = solveMix(Pt(hip.x - hipHalf, hip.y), p.legL, q.legL, t, THIGH, SHIN, kneeL)
    val curve = mix(p.curve, q.curve, t)
    val middle = mix(hip, shoulder, 0.5f)
    return Joints(
        hip = hip,
        shoulder = shoulder,
        spineControl = Pt(middle.x - side.x * curve * 2, middle.y - side.y * curve * 2),
        headCenter = shoulder + dir(mix(p.head, q.head, t), HEAD_AT),
        armR = armR,
        armL = armL,
        legR = legR,
        legL = legL,
        toeR = legR[2] + dir(mix(p.toeR, q.toeR, t), FOOT),
        toeL = legL[2] + dir(mix(p.toeL, q.toeL, t), FOOT),
    )
}

/** Joints at [phase] (0..1) through one loop of the movement. */
fun Anim.jointsAt(phase: Float): Joints {
    var ms = phase.mod(1f) * totalMs
    for (i in keys.indices) {
        val key = keys[i]
        if (ms < key.ms) {
            val t = ms / key.ms
            val eased = t * t * (3 - 2 * t)
            return jointsBetween(key.pose, keys[(i + 1) % keys.size].pose, eased)
        }
        ms -= key.ms
    }
    return jointsBetween(keys[0].pose, keys[0].pose, 0f)
}

/** Phase of the most telling frame, used for still pictures. */
val Anim.stillPhase: Float
    get() = if (keys.size < 2) 0f else keys[0].ms.toFloat() / totalMs

// ---- Turning joints into simple shapes that any canvas can draw ----

enum class Ink { FAR, BODY, SHIRT, PROP, PROP_SOFT, GEAR }

sealed interface Shape { val ink: Ink }
data class Stroke(val points: List<Pt>, val width: Float, override val ink: Ink) : Shape
data class Curve(val from: Pt, val control: Pt, val to: Pt, val width: Float, override val ink: Ink) : Shape
data class Dot(val at: Pt, val r: Float, override val ink: Ink) : Shape
data class Ring(val at: Pt, val r: Float, val width: Float, override val ink: Ink) : Shape
data class Box(val x: Float, val y: Float, val w: Float, val h: Float, val round: Float, override val ink: Ink) : Shape

fun Anim.shapesAt(phase: Float): List<Shape> = shapes(jointsAt(phase))

private fun Anim.shapes(j: Joints): List<Shape> = buildList {
    add(Stroke(listOf(Pt(4f, -1f), Pt(SCENE_W - 4f, -1f)), 1.2f, Ink.PROP_SOFT))
    when (val p = prop) {
        is Chair -> {
            add(Stroke(listOf(Pt(p.x1 + 1, SEAT_Y - 1), Pt(p.x1 + 1, 0f)), 2f, Ink.PROP))
            add(Stroke(listOf(Pt(p.x2 - 1, SEAT_Y - 1), Pt(p.x2 - 1, 0f)), 2f, Ink.PROP))
            add(Box(p.x1, SEAT_Y - 3, p.x2 - p.x1, 3f, 1f, Ink.PROP))
            val bx = if (p.backOnLeft) p.x1 + 1 else p.x2 - 1
            add(Stroke(listOf(Pt(bx, SEAT_Y - 1), Pt(bx, SEAT_Y + 22)), 2f, Ink.PROP))
        }
        is Step -> add(Box(p.x1, 0f, p.x2 - p.x1, STEP_Y, 1.5f, Ink.PROP))
        is Wall -> add(Box(if (p.onLeft) p.x - 5 else p.x, 0f, 5f, 98f, 1f, Ink.PROP))
        is Bar -> Unit
        Bike -> {
            val back = Pt(32f, 13f); val front = Pt(94f, 13f); val seat = Pt(49f, 44f); val bars = Pt(83f, 48f)
            add(Ring(back, 12f, 2f, Ink.PROP))
            add(Ring(front, 12f, 2f, Ink.PROP))
            add(Stroke(listOf(back, CRANK, bars, front), 2f, Ink.PROP))
            add(Stroke(listOf(back, seat, CRANK), 2f, Ink.PROP))
            add(Stroke(listOf(Pt(44f, 45f), Pt(54f, 45f)), 3f, Ink.PROP))
            add(Stroke(listOf(CRANK, j.legL[2]), 1.8f, Ink.PROP))
            add(Stroke(listOf(CRANK, j.legR[2]), 1.8f, Ink.PROP))
        }
        is Anchor -> add(Box(p.x, p.y - 6, 4f, 12f, 1f, Ink.PROP))
        null -> Unit
    }

    fun leg(l: List<Pt>, toe: Pt, ink: Ink) {
        add(Stroke(l, 6f, ink))
        add(Stroke(listOf(l[2], if (front) Pt(l[2].x + (l[2].x - j.hip.x).coerceIn(-3f, 3f), l[2].y - 1.5f) else toe), 4.4f, ink))
    }

    val far = if (front) Ink.BODY else Ink.FAR
    leg(j.legL, j.toeL, far)
    if (!front) {
        add(Stroke(j.armL, 5f, Ink.FAR))
        if (held == Held.DUMBBELL || held == Held.BOTTLE) gear(j.armL, held)
    }
    leg(j.legR, j.toeR, Ink.BODY)
    add(Stroke(listOf(j.shoulder, j.headCenter), 4f, Ink.BODY))
    if (front) {
        add(Stroke(listOf(j.armL[0], j.armR[0]), 7f, Ink.SHIRT))
        add(Curve(j.hip, j.spineControl, j.shoulder, 14f, Ink.SHIRT))
    } else {
        add(Curve(j.hip, j.spineControl, j.shoulder, 10f, Ink.SHIRT))
    }
    add(Dot(j.headCenter, HEAD_R, Ink.BODY))

    val handR = j.armR[2]
    val handL = j.armL[2]
    val p = prop
    if (held == Held.BAND) {
        if (p is Anchor) add(Stroke(listOf(Pt(p.x, p.y), handR), 1.6f, Ink.GEAR))
        else add(Stroke(listOf(handL, handR), 1.6f, Ink.GEAR))
    }
    if (held == Held.TOWEL) add(Stroke(listOf(handL, handR), 3f, Ink.GEAR))
    if (held == Held.BACKPACK) {
        add(Box(handR.x - 7, handR.y - 12, 14f, 14f, 4f, Ink.GEAR))
        add(Stroke(listOf(Pt(handR.x - 4, handR.y - 5), Pt(handR.x + 4, handR.y - 5)), 1.4f, Ink.PROP_SOFT))
    }
    if (front) add(Stroke(j.armL, 5f, Ink.BODY))
    add(Stroke(j.armR, 5f, Ink.BODY))
    if (held == Held.DUMBBELL || held == Held.BOTTLE) {
        if (front) gear(j.armL, held)
        gear(j.armR, held)
    }
    if (held == Held.KETTLEBELL) {
        val away = awayFrom(j.armR)
        val at = Pt(handR.x + away.x * 6.5f, handR.y + away.y * 6.5f)
        add(Stroke(listOf(handR, at), 3.4f, Ink.GEAR))
        add(Dot(at, 5f, Ink.GEAR))
    }
    if (p is Bar) add(Stroke(listOf(Pt(34f, p.y), Pt(90f, p.y)), 2.4f, Ink.PROP))
}

private fun awayFrom(arm: List<Pt>): Pt {
    val dx = arm[2].x - arm[1].x
    val dy = arm[2].y - arm[1].y
    val len = hypot(dx, dy).coerceAtLeast(0.01f)
    return Pt(dx / len, dy / len)
}

/** A dumbbell or bottle, held across the forearm. */
private fun MutableList<Shape>.gear(arm: List<Pt>, held: Held) {
    val along = awayFrom(arm)
    val across = Pt(-along.y, along.x)
    val c = Pt(arm[2].x + along.x * 1.5f, arm[2].y + along.y * 1.5f)
    fun at(d: Float) = Pt(c.x + across.x * d, c.y + across.y * d)
    if (held == Held.BOTTLE) {
        add(Stroke(listOf(at(-4f), at(3f)), 5.6f, Ink.GEAR))
        add(Stroke(listOf(at(3f), at(7f)), 2.6f, Ink.GEAR))
        return
    }
    add(Stroke(listOf(at(-5f), at(5f)), 2f, Ink.GEAR))
    add(Dot(at(-5f), 2.9f, Ink.GEAR))
    add(Dot(at(5f), 2.9f, Ink.GEAR))
}
