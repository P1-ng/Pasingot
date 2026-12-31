package com.pasingot.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pasingot.app.AppViewModel
import com.pasingot.app.Screen
import com.pasingot.app.Tab
import com.pasingot.app.data.Phrases
import com.pasingot.app.domain.Part
import com.pasingot.app.domain.Stats
import com.pasingot.app.domain.daysOn
import com.pasingot.app.domain.isTrainingDay
import com.pasingot.app.domain.minutes
import com.pasingot.app.model.AppData
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TodayScreen(model: AppViewModel, data: AppData) {
    val profile = data.profile ?: return
    val today = model.today
    val day = today.toEpochDay()
    val preview = Screen.Preview(null, profile.minutes, day)
    val workout = remember(profile, data.effort, data.schedules, data.swaps, data.swapDay, data.placeDay, data.goOutside, day) { model.workout(data, preview) }
    val done = data.workouts.filter { it.day == day && it.counts }
    val start = rememberStarter(model, data)
    val training = data.schedules.isTrainingDay(day)

    Page {
        val hello = Phrases.greeting(LocalTime.now().hour)
        Column {
            Text(hello.bisaya + if (profile.name.isBlank()) "!" else ", ${profile.name}!", style = MaterialTheme.typography.headlineLarge)
            Note(hello.english)
        }
        WeekStrip(data, today)

        if (done.isNotEmpty()) Card(color = MaterialTheme.colorScheme.secondaryContainer) {
            val on = MaterialTheme.colorScheme.onSecondaryContainer
            PhraseText(Phrases.done, color = on)
            Text(
                "${done.minutes()} ${if (done.minutes() == 1) "minute" else "minutes"} and about ${done.sumOf { it.kcal }} kcal today. Rest, eat well and drink water.",
                Modifier.padding(top = 8.dp), color = on,
            )
            SideButton("Do an extra workout", { model.tab = Tab.TRAIN }, Modifier.padding(top = 12.dp), on)
        } else {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(18.dp)) {
                    Text(if (training) "Today's workout" else "Rest day", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!training) Note("Nothing planned today. If you have energy to spare, here's one you can do.", Modifier.padding(top = 4.dp))
                    workout.sets.firstOrNull { it.part == Part.MAIN }?.let {
                        FigureView(it.exercise.anim, Modifier.fillMaxWidth(0.82f).align(Alignment.CenterHorizontally))
                    }
                    Text(workout.title, style = MaterialTheme.typography.displaySmall)
                    Note(
                        if (workout.outside) "Outside  ·  about ${workout.minutes} min  ·  ${workout.rounds} ${if (workout.rounds == 1) "round" else "rounds"}"
                        else "About ${workout.minutes} min  ·  ${workout.overview.count { it.part == Part.MAIN }} moves  ·  ${workout.rounds} ${if (workout.rounds == 1) "round" else "rounds"}",
                    )
                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MainButton("Start", { start(workout) }, Modifier.weight(1f), Icons.Play)
                        SideButton("See moves", { model.open(preview) }, Modifier.height(54.dp))
                    }
                    TextButton({ model.chooseOutside(!workout.outside) }, Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp)) {
                        Text(if (workout.outside) "Stay home today instead" else "Go outside today instead")
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val streak = Stats.streak(data, day)
            val monday = day - (today.dayOfWeek.value - 1)
            val thisWeek = data.workouts.filter { it.day >= monday && it.counts }.map { it.day }.distinct().size
            val goal = data.schedules.daysOn(day).size
            Figure(Modifier.weight(1f), "$streak", if (streak == 1) "workout in a row" else "workouts in a row")
            Figure(Modifier.weight(1f), "$thisWeek of $goal", "days this week")
        }
        if (data.phoneSteps || data.linked) StepsCard(model, data, day)
        WaterCard(model, data, day)
    }
}

@Composable
fun Figure(modifier: Modifier, value: String, label: String) = Card(modifier) {
    Text(value, style = MaterialTheme.typography.headlineLarge)
    Note(label)
}

@Composable
private fun WeekStrip(data: AppData, today: LocalDate) {
    val monday = today.minusDays(today.dayOfWeek.value - 1L)
    val trained = data.workouts.filter { it.counts }.mapTo(HashSet()) { it.day }
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (i in 0L..6L) {
            val date = monday.plusDays(i)
            val day = date.toEpochDay()
            val did = day in trained
            val planned = data.schedules.isTrainingDay(day)
            val status = if (did) "worked out" else if (planned) "workout day" else "rest day"
            val name = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            Column(
                Modifier.clearAndSetSemantics { contentDescription = "$name, $status" + if (date == today) ", today" else "" },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(name.take(1), style = MaterialTheme.typography.labelMedium, color = if (date == today) c.onBackground else c.onSurfaceVariant)
                Box(
                    Modifier.size(38.dp).clip(CircleShape)
                        .background(if (did) c.primary else if (planned) c.surfaceContainerLow else Color.Transparent)
                        .then(if (date == today) Modifier.border(2.dp, if (did) c.onBackground else c.primary, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (did) Icon(Icons.Check, null, Modifier.size(20.dp), tint = c.onPrimary)
                    else Text("${date.dayOfMonth}", style = MaterialTheme.typography.labelLarge, color = if (planned) c.onSurface else c.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun WaterCard(model: AppViewModel, data: AppData, day: Long) = Card {
    val ml = data.water[day] ?: 0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Drop, null, tint = MaterialTheme.colorScheme.secondary)
        Text("Water", Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
        Text("%.2f of %.1f L".format(ml / 1000.0, data.waterGoalMl / 1000.0), style = MaterialTheme.typography.titleMedium)
    }
    LinearProgressIndicator(
        progress = { (ml.toFloat() / data.waterGoalMl).coerceIn(0f, 1f) },
        Modifier.fillMaxWidth().padding(vertical = 12.dp).height(8.dp).semantics { contentDescription = "Water today" },
        color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.secondaryContainer,
        drawStopIndicator = {},
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SideButton("+250 ml", { model.addWater(day, 250) }, Modifier.weight(1f))
        SideButton("+500 ml", { model.addWater(day, 500) }, Modifier.weight(1f))
        if (ml > 0) SideButton("−250", { model.addWater(day, -250) }, Modifier.semantics { contentDescription = "Remove 250 ml" })
    }
}
