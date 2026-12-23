package com.pasingot.app.ui

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke as PathStroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.pasingot.app.figure.Anim
import com.pasingot.app.figure.Box
import com.pasingot.app.figure.Curve
import com.pasingot.app.figure.Dot
import com.pasingot.app.figure.Ink
import com.pasingot.app.figure.Pt
import com.pasingot.app.figure.Ring
import com.pasingot.app.figure.SCENE_H
import com.pasingot.app.figure.SCENE_W
import com.pasingot.app.figure.Stroke
import com.pasingot.app.figure.shapesAt
import com.pasingot.app.figure.stillPhase

private const val FLOOR = 7f

/** The demo figure. Loops while [playing]; otherwise shows one telling frame. */
@Composable
fun FigureView(anim: Anim, modifier: Modifier = Modifier, playing: Boolean = true, label: String? = null) {
    var phase by remember(anim) { mutableFloatStateOf(anim.stillPhase) }
    LaunchedEffect(anim, playing) {
        if (!playing) return@LaunchedEffect
        val offset = (phase * anim.totalMs).toLong()
        val start = withInfiniteAnimationFrameMillis { it }
        while (true) withInfiniteAnimationFrameMillis {
            phase = ((it - start + offset) % anim.totalMs).toFloat() / anim.totalMs
        }
    }
    val c = MaterialTheme.colorScheme
    val far = lerp(c.onSurface, c.surfaceContainerLow, 0.45f)
    val prop = c.outline
    val soft = c.outlineVariant
    fun color(ink: Ink): Color = when (ink) {
        Ink.FAR -> far
        Ink.BODY -> c.onSurface
        Ink.SHIRT -> c.primary
        Ink.PROP -> prop
        Ink.PROP_SOFT -> soft
        Ink.GEAR -> c.secondary
    }
    val described = if (label != null) modifier.semantics { contentDescription = label } else modifier
    Canvas(described.aspectRatio(SCENE_W / SCENE_H)) {
        val k = size.width / SCENE_W
        fun at(p: Pt) = Offset(p.x * k, (SCENE_H - FLOOR - p.y) * k)
        for (s in anim.shapesAt(phase)) when (s) {
            is Dot -> drawCircle(color(s.ink), s.r * k, at(s.at))
            is Ring -> drawCircle(color(s.ink), s.r * k, at(s.at), style = PathStroke(s.width * k))
            is Box -> drawRoundRect(
                color(s.ink), at(Pt(s.x, s.y + s.h)), Size(s.w * k, s.h * k), CornerRadius(s.round * k),
            )
            is Stroke -> {
                val path = Path().apply {
                    s.points.forEachIndexed { i, p -> at(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
                }
                drawPath(path, color(s.ink), style = PathStroke(s.width * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            is Curve -> {
                val (a, b, e) = listOf(at(s.from), at(s.control), at(s.to))
                val path = Path().apply { moveTo(a.x, a.y); quadraticTo(b.x, b.y, e.x, e.y) }
                drawPath(path, color(s.ink), style = PathStroke(s.width * k, cap = StrokeCap.Round))
            }
        }
    }
}
