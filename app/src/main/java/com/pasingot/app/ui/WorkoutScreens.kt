package com.pasingot.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pasingot.app.AppViewModel
import com.pasingot.app.Screen
import com.pasingot.app.data.Exercises
import com.pasingot.app.domain.Focus
import com.pasingot.app.domain.Part
import com.pasingot.app.domain.PlanBuilder
import com.pasingot.app.domain.PlannedSet
import com.pasingot.app.domain.Workout
import com.pasingot.app.model.AppData
import com.pasingot.app.model.Exercise
import com.pasingot.app.model.Group
import com.pasingot.app.model.Outdoor
import kotlinx.coroutines.delay

@Composable
fun ExerciseRow(e: Exercise, detail: String, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Surface(onClick, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            FigureView(e.anim, Modifier.width(84.dp), playing = false)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(e.name, style = MaterialTheme.typography.titleMedium)
                Note(detail)
            }
            trailing()
        }
    }
}

// ---- Workouts tab ----

@Composable
fun TrainScreen(model: AppViewModel, data: AppData) {
    val profile = data.profile ?: return
    var focus by rememberSaveable { mutableStateOf(Focus.FULL) }
    var minutes by rememberSaveable { mutableIntStateOf(10) }
    var outdoor by rememberSaveable { mutableStateOf(profile.outdoors.minOrNull() ?: Outdoor.WALK) }
    var outdoorMinutes by rememberSaveable { mutableIntStateOf(30) }
    var group by rememberSaveable { mutableStateOf<Group?>(null) }
    var mine by rememberSaveable { mutableStateOf(true) }
    val shown = Exercises.all.filter { (group == null || it.group == group) && (!mine || PlanBuilder.allowed(it, profile)) }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Workouts", style = MaterialTheme.typography.headlineLarge)
                Card {
                    Heading("At home")
                    Note("Uses your level and the things you have at home.")
                    Chips(Focus.entries, { it == focus }, { it.title }, Modifier.padding(top = 10.dp)) { focus = it }
                    Text("Time", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
                    Chips(listOf(7, 10, 15, 20, 30), { it == minutes }, { "$it min" }) { minutes = it }
                    MainButton(
                        "Show workout", { model.open(Screen.Preview(focus, minutes, model.today.toEpochDay())) },
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                }
                Card {
                    Heading("Outside")
                    Note("The voice tells you when to change pace, even with the screen off.")
                    Chips(Outdoor.entries, { it == outdoor }, { it.title }, Modifier.padding(top = 10.dp)) { outdoor = it }
                    Text("Time", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
                    Chips(listOf(15, 20, 30, 45, 60), { it == outdoorMinutes }, { "$it min" }) { outdoorMinutes = it }
                    if (!PlanBuilder.suits(outdoor, profile)) Note("You asked to go easy on your knees. Walking or cycling is gentler.", Modifier.padding(top = 8.dp))
                    MainButton(
                        "Show session", { model.open(Screen.Preview(null, outdoorMinutes, model.today.toEpochDay(), outdoor)) },
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                }
                Heading("All moves", Modifier.padding(top = 10.dp))
                Chips(listOf<Group?>(null) + Group.entries, { it == group }, { it?.title ?: "All" }) { group = it }
                FilterChip(mine, { mine = !mine }, { Text("Only what suits my setup", Modifier.padding(vertical = 8.dp)) })
            }
        }
        items(shown, key = { it.id }) { e ->
            ExerciseRow(e, e.muscles + (e.needs?.let { "  ·  ${it.title}" } ?: ""), { model.open(Screen.ExerciseInfo(e.id)) })
        }
        item {
            if (shown.isEmpty()) Note("No moves here fit your setup. Turn off the filter to see them all.")
            Box(Modifier.height(16.dp))
        }
    }
}

// ---- One exercise ----

@Composable
fun ExerciseScreen(model: AppViewModel, id: String) {
    val e = Exercises[id] ?: return
    FullPage(top = { TopBar(e.name, model::back) }) { Page { ExerciseDetail(e) } }
}

@Composable
fun ExerciseDetail(e: Exercise) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        FigureView(e.anim, Modifier.fillMaxWidth().padding(14.dp), label = "Animated demo of ${e.name}")
    }
    Note(
        listOfNotNull(e.muscles, listOf("Easy", "Medium", "Hard")[e.difficulty - 1], e.needs?.title ?: "No equipment").joinToString("  ·  "),
    )
    Steps(e)
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(e.tip, Modifier.fillMaxWidth().padding(16.dp), color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun Steps(e: Exercise) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    e.steps.forEachIndexed { i, s ->
        Row {
            Text("${i + 1}", Modifier.width(26.dp), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(s, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

// ---- Workout preview ----

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviewScreen(model: AppViewModel, data: AppData, screen: Screen.Preview) {
    val profile = data.profile ?: return
    val workout = remember(data.profile, data.effort, data.schedules, data.swaps, data.swapDay, data.placeDay, data.goOutside, screen) { model.workout(data, screen) }
    var demo by rememberSaveable { mutableStateOf(false) }
    val start = rememberStarter(model, data)
    var swapping by remember { mutableStateOf<PlannedSet?>(null) }
    if (demo) {
        QuickDemo(workout, { demo = false }) { demo = false; start(workout) }
        return
    }

    FullPage(
        top = { TopBar(workout.title, model::back) },
        bottom = {
            Row(Modifier.fillMaxWidth().padding(18.dp, 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SideButton("Quick demo", { demo = true }, Modifier.height(54.dp))
                MainButton("Start", { start(workout) }, Modifier.weight(1f), Icons.Play)
            }
        },
    ) {
        Page(gap = 10.dp) {
            Note("About ${workout.minutes} min  ·  around ${workout.kcal(profile.weightKg)} kcal")
            if (workout.items.isNotEmpty()) Text("Get ready: " + workout.items.joinToString { it.title.lowercase() }, style = MaterialTheme.typography.bodyLarge)
            if (workout.outside) Text(
                "Bring water, watch for traffic, and keep the volume low enough to hear what's around you.",
                style = MaterialTheme.typography.bodyLarge,
            )
            if (workout.outside) SwitchRow("GPS distance and pace", "Your route isn't kept, only the distance.", data.gps, model::setGps)
            for (part in Part.entries) {
                val sets = workout.overview.filter { it.part == part }
                if (sets.isEmpty()) continue
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.Bottom) {
                    Heading(part.title, Modifier.weight(1f))
                    if (part == Part.MAIN && workout.rounds > 1) Note("${workout.rounds} rounds")
                }
                for (s in sets) ExerciseRow(s.exercise, s.target, { model.open(Screen.ExerciseInfo(s.exercise.id)) }) {
                    if (!workout.outside) IconButton({ swapping = s }) { Icon(Icons.Swap, "Swap ${s.exercise.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
    swapping?.let { s ->
        val used = workout.sets.map { it.exercise.id }
        val options = PlanBuilder.alternatives(s.exercise, profile, data.effort).filter { it.id !in used }
        ModalBottomSheet({ swapping = null }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Heading("Swap ${s.exercise.name.lowercase()} for")
                if (options.isEmpty()) Note("No other move fits here. Adding more household things or equipment on the Me tab gives you more choices.")
                for (o in options) ExerciseRow(o, o.muscles + (o.needs?.let { "  ·  ${it.title}" } ?: ""), {
                    model.swap(s.exercise.id, s.exercise.id, o.id)
                    swapping = null
                })
            }
        }
    }
}

/** Plays through every move in the workout for a few seconds each. */
@Composable
private fun QuickDemo(workout: Workout, onClose: () -> Unit, onStart: () -> Unit) {
    val moves = workout.overview
    var index by rememberSaveable { mutableIntStateOf(0) }
    val s = moves[index.coerceIn(0, moves.lastIndex)]
    LaunchedEffect(index) {
        // Long enough for at least one full repetition.
        delay(maxOf(4500L, s.exercise.anim.totalMs + 600L))
        if (index < moves.lastIndex) index++
    }
    BackHandler(onBack = onClose)
    FullPage(
        top = { TopBar("Quick demo", onClose, Icons.Close) { Note("${index + 1} of ${moves.size}", Modifier.padding(end = 16.dp)) } },
        bottom = {
            Row(Modifier.fillMaxWidth().padding(18.dp, 10.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                IconButton({ index-- }, enabled = index > 0) { Icon(Icons.Previous, "Previous move") }
                MainButton("Start workout", onStart, Modifier.weight(1f))
                IconButton({ index++ }, enabled = index < moves.lastIndex) { Icon(Icons.Next, "Next move") }
            }
        },
    ) {
        Page {
            Segments(moves.size, index)
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                FigureView(s.exercise.anim, Modifier.fillMaxWidth().padding(14.dp), label = "Animated demo of ${s.exercise.name}")
            }
            Text(s.exercise.name, style = MaterialTheme.typography.displaySmall)
            Note("${s.part.title}  ·  ${s.target}")
            Steps(s.exercise)
        }
    }
}

@Composable
fun Segments(count: Int, at: Int, on: Color = MaterialTheme.colorScheme.primary, off: Color = MaterialTheme.colorScheme.surfaceVariant) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (count > 20) 2.dp else 4.dp)) {
        repeat(count) { Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (it <= at) on else off)) }
    }
}
