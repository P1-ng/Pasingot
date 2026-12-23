package com.pasingot.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pasingot.app.AppViewModel
import com.pasingot.app.domain.LB_PER_KG
import com.pasingot.app.domain.Stats
import com.pasingot.app.domain.minutes
import com.pasingot.app.domain.shownDistance
import com.pasingot.app.domain.toShownWeight
import com.pasingot.app.model.AppData
import com.pasingot.app.model.WeighIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val shortDay = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private fun shortDate(day: Long) = LocalDate.ofEpochDay(day).format(shortDay)

@Composable
fun ProgressScreen(model: AppViewModel, data: AppData) {
    val profile = data.profile ?: return
    val today = model.today.toEpochDay()
    var weighing by rememberSaveable { mutableStateOf(false) }

    Page {
        Text("Progress", style = MaterialTheme.typography.headlineLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Figure(Modifier.weight(1f), "${Stats.streak(data, today)}", "in a row")
            Figure(Modifier.weight(1f), "${data.workouts.size}", if (data.workouts.size == 1) "workout" else "workouts")
            Figure(Modifier.weight(1f), "%,d".format(data.workouts.minutes()), "minutes")
        }
        Card {
            Heading("Minutes each week")
            val monday = today - (model.today.dayOfWeek.value - 1)
            val weeks = (7 downTo 0).map { back ->
                val start = monday - back * 7L
                start to data.workouts.filter { it.day in start..start + 6 }.minutes()
            }
            if (weeks.all { it.second == 0 }) Note("Your first workout will show up here.", Modifier.padding(top = 6.dp))
            else Bars(
                weeks.mapIndexed { i, (start, minutes) -> Bar(if (i == weeks.lastIndex) "This week" else "${shortDate(start)} to ${shortDate(start + 6)}", minutes) },
                "min", "Minutes each week",
            )
        }
        StepsWeek(model, data)
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading("Weight", Modifier.weight(1f))
                SideButton("Add weight", { weighing = true })
            }
            Text(profile.weightKg.toShownWeight(profile.metric), style = MaterialTheme.typography.displaySmall)
            profile.targetKg?.let {
                val gap = abs(profile.weightKg - it)
                Note(if (gap < 0.05) "You're at your target." else "${gap.toShownWeight(profile.metric)} from your target of ${it.toShownWeight(profile.metric)}")
            }
            if (data.weighIns.size < 2) Note("Add your weight again in a week or so to see a trend. Day-to-day changes are mostly water.", Modifier.padding(top = 6.dp))
            else WeightLine(data.weighIns.takeLast(60), profile.metric, profile.targetKg)
        }
        Card {
            Heading("History")
            if (data.workouts.isEmpty()) Note("Finished workouts are listed here.", Modifier.padding(top = 6.dp))
            val recent = data.workouts.asReversed().take(30)
            recent.forEachIndexed { i, w ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(w.title, style = MaterialTheme.typography.titleMedium)
                        Note(listOfNotNull(shownDay(w.day, model.today), w.source, w.bpm?.let { "$it bpm" }).joinToString("  ·  "))
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${listOf(w).minutes()} min  ·  ${w.kcal} kcal", style = MaterialTheme.typography.bodyMedium)
                        w.meters?.let { Text(it.shownDistance(profile.metric), style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
    }

    if (weighing) {
        var text by rememberSaveable { mutableStateOf("") }
        val kg = text.toDoubleOrNull()?.let { if (profile.metric) it else it / LB_PER_KG }
        val ok = kg != null && kg in 25.0..350.0
        AlertDialog(
            onDismissRequest = { weighing = false },
            title = { Text("Weight today") },
            text = { NumberField(text, { text = it }, "Weight", decimal = true, suffix = if (profile.metric) "kg" else "lb", error = if (text.isEmpty() || ok) null else "Check this weight") },
            confirmButton = { TextButton({ model.weighIn(kg!!); weighing = false }, enabled = ok) { Text("Save weight") } },
            dismissButton = { TextButton({ weighing = false }) { Text("Cancel") } },
        )
    }
}

class Bar(val label: String, val value: Int)

/** One bar per period, newest last. Tapping a bar shows its value above the chart. */
@Composable
fun Bars(bars: List<Bar>, unit: String, name: String) {
    var picked by remember(bars.size, bars.last().value) { mutableIntStateOf(bars.lastIndex) }
    val c = MaterialTheme.colorScheme
    Text("%,d %s".format(bars[picked].value, unit), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.headlineSmall)
    Note(bars[picked].label)
    Canvas(
        Modifier.fillMaxWidth().height(130.dp).padding(top = 10.dp)
            .semantics { contentDescription = "$name. " + bars.joinToString { "${it.label}: ${it.value}" } }
            .pointerInput(bars.size) { detectTapGestures { picked = (it.x / size.width * bars.size).toInt().coerceIn(bars.indices) } },
    ) {
        val slot = size.width / bars.size
        val top = bars.maxOf { it.value }.coerceAtLeast(1)
        val wide = minOf(24.dp.toPx(), slot * 0.6f)
        val r = CornerRadius(4.dp.toPx())
        bars.forEachIndexed { i, b ->
            if (b.value == 0) return@forEachIndexed
            val h = (size.height * b.value / top).coerceAtLeast(4.dp.toPx())
            val x = slot * i + (slot - wide) / 2
            val bar = Path().apply { addRoundRect(RoundRect(x, size.height - h, x + wide, size.height, r, r, CornerRadius.Zero, CornerRadius.Zero)) }
            drawPath(bar, if (i == picked) c.primary else c.primary.copy(alpha = 0.45f))
        }
        drawLine(c.outlineVariant, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    }
    Row(Modifier.padding(top = 4.dp)) {
        Note(bars.first().label, Modifier.weight(1f))
        Note(bars.last().label)
    }
}

@Composable
private fun WeightLine(points: List<WeighIn>, metric: Boolean, target: Double?) {
    var picked by remember(points) { mutableIntStateOf(points.lastIndex) }
    val c = MaterialTheme.colorScheme
    val p = points[picked]
    Note("${shortDate(p.day)}: ${p.kg.toShownWeight(metric)}", Modifier.padding(top = 6.dp))
    val all = points.map { it.kg } + listOfNotNull(target)
    val low = all.min() - 1
    val high = all.max() + 1
    val from = points.first().day
    val span = (points.last().day - from).coerceAtLeast(1)
    Canvas(
        Modifier.fillMaxWidth().height(150.dp).padding(vertical = 10.dp)
            .semantics { contentDescription = "Weight from ${shortDate(from)} to ${shortDate(points.last().day)}: ${points.first().kg.toShownWeight(metric)} to ${points.last().kg.toShownWeight(metric)}" }
            .pointerInput(points) {
                detectTapGestures { tap ->
                    val day = from + tap.x / size.width * span
                    picked = points.indices.minBy { abs(points[it].day - day) }
                }
            },
    ) {
        val inset = 6.dp.toPx()
        fun at(w: WeighIn) = Offset(
            inset + (size.width - 2 * inset) * (w.day - from) / span,
            (size.height * (high - w.kg) / (high - low)).toFloat(),
        )
        if (target != null) {
            val y = (size.height * (high - target) / (high - low)).toFloat()
            drawLine(c.outline, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
        }
        val line = Path().apply { points.forEachIndexed { i, w -> at(w).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        drawPath(line, c.secondary, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(c.surfaceContainerLow, 7.dp.toPx(), at(p))
        drawCircle(c.secondary, 5.dp.toPx(), at(p))
    }
    Row {
        Note(shortDate(from), Modifier.weight(1f))
        if (target != null) Note("Dashed line: target", Modifier.weight(1.4f))
        Note(shortDate(points.last().day))
    }
}
