package com.pasingot.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.pasingot.app.AppViewModel
import com.pasingot.app.data.Phrases
import com.pasingot.app.domain.shownDistance
import com.pasingot.app.domain.shownSpeed
import com.pasingot.app.model.AppData
import com.pasingot.app.model.Outdoor
import com.pasingot.app.player.PlayerState
import com.pasingot.app.player.Stage

private fun clock(ms: Long, up: Boolean): String {
    // Counting down shows 1 until the last second is over; counting up starts at 0.
    val s = if (up) ms / 1000 else (ms + 999) / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun PlayerScreen(model: AppViewModel, data: AppData) {
    val state = model.player ?: return
    val workout = model.playing ?: return
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = !workout.outside
        onDispose { view.keepScreenOn = false }
    }
    if (state.stage == Stage.FINISHED) {
        FinishedScreen(model, data.profile?.metric != false)
        return
    }
    var leaving by remember { mutableStateOf(false) }
    fun leave() { model.playerPause(true); leaving = true }
    BackHandler { leave() }

    val c = MaterialTheme.colorScheme
    val set = workout.sets[state.index]
    val working = state.stage == Stage.WORK
    val back by animateColorAsState(if (working) c.primary else c.secondary, label = "stage")
    val on = if (working) c.onPrimary else c.onSecondary
    val window = LocalActivity.current?.window
    val lightBars = c.background.luminance() > 0.5f
    DisposableEffect(on) {
        // Clock and battery icons follow the text colour on the coloured background.
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.isAppearanceLightStatusBars = on.luminance() < 0.5f
        onDispose { bars?.isAppearanceLightStatusBars = lightBars }
    }

    Column(Modifier.fillMaxSize().background(back).safeDrawingPadding().padding(horizontal = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ leave() }) { Icon(Icons.Close, "Leave workout", tint = on) }
            Text(
                if (set.rounds > 1) "${set.part.title}, round ${set.round} of ${set.rounds}" else set.part.title,
                Modifier.weight(1f), color = on, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium,
            )
            IconButton({ model.setVoice(!data.voice) }) {
                Icon(if (data.voice) Icons.Sound else Icons.Mute, if (data.voice) "Turn voice off" else "Turn voice on", tint = on)
            }
        }
        Segments(workout.sets.size, state.index, on, on.copy(alpha = 0.3f))
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val figureMax = maxHeight * 0.5f
            val figure: @Composable (Modifier) -> Unit = { m ->
                Surface(m, shape = MaterialTheme.shapes.extraLarge, color = c.surfaceContainerLow) {
                    Box(contentAlignment = Alignment.Center) {
                        FigureView(set.exercise.anim, Modifier.padding(10.dp), playing = !state.paused, label = "Animated demo of ${set.exercise.name}")
                    }
                }
            }
            val words: @Composable (Modifier) -> Unit = { m -> Words(m, model, state, on, data.profile?.metric != false) }
            if (maxWidth > maxHeight) Row(Modifier.fillMaxSize().padding(vertical = 12.dp), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
                figure(Modifier.weight(1f).fillMaxHeight())
                words(Modifier.weight(1f))
            } else Column(Modifier.fillMaxSize().padding(vertical = 14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                figure(Modifier.fillMaxWidth().heightIn(max = figureMax))
                words(Modifier.fillMaxWidth().weight(1f))
            }
        }
        Controls(model, state, on, back)
    }

    if (leaving) AlertDialog(
        onDismissRequest = { leaving = false; model.playerPause(false) },
        title = { Text("Stop here?") },
        text = {
            Text(
                when {
                    !model.canSave -> "You haven't finished a part yet, so there's nothing to save."
                    state.setsDone == 0 -> "Save what you've done so far to your progress?"
                    else -> "You've done ${state.setsDone} of ${workout.sets.size} parts. Save them to your progress?"
                },
            )
        },
        confirmButton = { TextButton({ leaving = false; model.playerPause(false) }) { Text("Keep going") } },
        dismissButton = {
            Row {
                TextButton({ model.quit(false) }) { Text(if (model.canSave) "Discard" else "Leave") }
                if (model.canSave) TextButton({ model.quit(true) }) { Text("Save and stop") }
            }
        },
    )
}

@Composable
private fun Words(modifier: Modifier, model: AppViewModel, state: PlayerState, on: Color, metric: Boolean) {
    val set = model.playing!!.sets[state.index]
    val working = state.stage == Stage.WORK
    val counted = working && set.seconds == null
    Column(
        modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        Text(
            if (state.paused) "Paused" else if (working) "Go" else if (state.index == 0) "Get ready" else "Rest. Up next",
            color = on, style = MaterialTheme.typography.titleMedium,
        )
        Text(set.exercise.name, color = on, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
        if (counted) {
            Text(set.target, color = on, style = MaterialTheme.typography.displayMedium, textAlign = TextAlign.Center)
            Text("Tap Done when you finish  ·  ${clock(state.clockMs, true)}", color = on, style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(clock(state.clockMs, false), color = on, style = MaterialTheme.typography.displayLarge)
            if (!working || set.exercise.perSide) Text(set.target, color = on, style = MaterialTheme.typography.titleMedium)
        }
        model.gps?.let { g ->
            Text(
                when {
                    !g.on -> "Turn on Location to measure distance"
                    !g.found -> "Finding GPS"
                    else -> g.meters.shownDistance(metric) + "  ·  " + shownSpeed(g.speed, model.playing?.outdoor == Outdoor.CYCLE, metric)
                },
                color = on, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
            )
        }
        if (working) {
            val nearEnd = state.index >= model.playing!!.sets.size - 2
            PhraseText(if (nearEnd) Phrases.almost else Phrases.work[state.index % Phrases.work.size], Modifier.padding(top = 10.dp), on, centered = true)
        } else if (set.restBefore >= 15) {
            PhraseText(Phrases.rest[state.index % Phrases.rest.size], Modifier.padding(top = 10.dp), on, centered = true)
        } else {
            Text(set.exercise.steps.joinToString(" "), Modifier.padding(top = 8.dp), color = on, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Controls(model: AppViewModel, state: PlayerState, on: Color, back: Color) {
    val set = model.playing!!.sets[state.index]
    val working = state.stage == Stage.WORK
    val colors = ButtonDefaults.buttonColors(containerColor = on, contentColor = back)
    val big = Modifier.heightIn(min = 60.dp)
    Column(Modifier.padding(bottom = 14.dp)) {
        if (!working) Row(Modifier.fillMaxWidth(), Arrangement.Center) {
            TextButton({ model.playerAddRest() }) { Text("Add 20 seconds", color = on) }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            IconButton({ model.playerBack() }, Modifier.size(52.dp)) { Icon(Icons.Previous, "Go back one move", tint = on) }
            when {
                state.paused -> Button({ model.playerPause(false) }, big.weight(1f), shape = MaterialTheme.shapes.medium, colors = colors) { Text("Resume") }
                !working -> Button({ model.playerSkip() }, big.weight(1f), shape = MaterialTheme.shapes.medium, colors = colors) { Text("Start now") }
                set.seconds == null -> Button({ model.playerDone() }, big.weight(1f), shape = MaterialTheme.shapes.medium, colors = colors) { Text("Done") }
                else -> Button({ model.playerPause(true) }, big.weight(1f), shape = MaterialTheme.shapes.medium, colors = colors) { Text("Pause") }
            }
            if (!state.paused && (!working || set.seconds == null)) {
                IconButton({ model.playerPause(true) }, Modifier.size(52.dp)) { Icon(Icons.Pause, "Pause", tint = on) }
            }
            if (working) IconButton({ model.playerSkip() }, Modifier.size(52.dp)) { Icon(Icons.Next, "Skip this move", tint = on) }
        }
    }
}

@Composable
private fun FinishedScreen(model: AppViewModel, metric: Boolean) {
    val c = MaterialTheme.colorScheme
    val r = model.result
    BackHandler { model.rate(0) }
    FullPage(top = {}) {
        Page {
            Text(Phrases.done.bisaya, Modifier.padding(top = 32.dp), style = MaterialTheme.typography.displayLarge, color = c.primary)
            Text(Phrases.done.english, style = MaterialTheme.typography.headlineSmall)
            if (r == null) Note("You skipped every part, so nothing was saved.")
            else Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Figure(Modifier.weight(1f), clock(r.seconds * 1000L, true), "minutes")
                Figure(Modifier.weight(1f), "${r.moves}", if (r.moves == 1) "part" else "parts")
                Figure(Modifier.weight(1f), "${r.kcal}", "kcal, about")
            }
            r?.meters?.let { m ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Figure(Modifier.weight(1f), m.shownDistance(metric), "distance")
                    Figure(Modifier.weight(1f), shownSpeed(m / r.seconds.coerceAtLeast(1), r.title == Outdoor.CYCLE.title, metric), "on average")
                }
            }
            Heading("How did that feel?")
            Note("Your next workouts adjust to your answer.")
            Choice("Too easy", "Do a little more next time", false, false, { model.rate(1) })
            Choice("Just right", "Keep it like this", false, false, { model.rate(0) })
            Choice("Too hard", "Do a little less next time", false, false, { model.rate(-1) })
        }
    }
}
