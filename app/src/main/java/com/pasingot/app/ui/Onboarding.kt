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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.pasingot.app.AppViewModel
import com.pasingot.app.figure.Moves
import com.pasingot.app.model.Profile
import com.pasingot.app.model.Reminder

private const val STEPS = 8

@Composable
fun Onboarding(model: AppViewModel) {
    var step by remember { mutableIntStateOf(0) }
    var p by remember { mutableStateOf(Profile()) }
    var days by remember { mutableStateOf(setOf(1, 3, 5)) }
    var reminder by remember { mutableStateOf(Reminder()) }
    val body = remember { BodyDraft(p, blank = true) }
    val scroll = rememberScrollState()
    LaunchedEffect(step) { scroll.scrollTo(0) }
    BackHandler(step > 0) { step-- }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(20.dp, 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(STEPS) {
                val c = MaterialTheme.colorScheme
                Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (it <= step) c.primary else c.surfaceVariant))
            }
        }
        Column(
            Modifier.widthIn(max = 560.dp).weight(1f).verticalScroll(scroll).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (step) {
                0 -> {
                    FigureView(Moves.jack, Modifier.fillMaxWidth(0.8f).align(Alignment.CenterHorizontally))
                    Text("Pasingot ta!", style = MaterialTheme.typography.displayMedium)
                    Text("Let's sweat! Answer a few questions and you'll get workouts that fit your goal, your time and where you are.", style = MaterialTheme.typography.bodyLarge)
                    OutlinedTextField(
                        p.name, { p = p.copy(name = it.take(24)) }, Modifier.fillMaxWidth(), label = { Text("Your name (optional)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), shape = MaterialTheme.shapes.medium,
                    )
                    Note("Check with a doctor first if you're pregnant, injured, or have a heart or other health condition. Stop if you feel pain, dizziness or chest tightness.")
                }
                1 -> { Title("What's your main goal?"); GoalForm(p) { p = it } }
                2 -> { Title("How fit do you feel now?"); LevelForm(p) { p = it } }
                3 -> { Title("Where do you want to exercise?"); PlaceForm(p) { p = it } }
                4 -> { Title("What can you use at home?"); SetupForm(p) { p = it } }
                5 -> {
                    Title("When will you work out?")
                    DaysForm(days, { days = it }, p.minutes) { p = p.copy(minutes = it) }
                    ReminderForm(reminder) { reminder = it }
                }
                6 -> { Title("Anything to work around?"); CareForm(p) { p = it } }
                7 -> { Title("About your body"); BodyForm(body, p) }
            }
            Box(Modifier.height(12.dp))
        }
        Row(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(20.dp, 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (step > 0) SideButton("Back", { step-- }, Modifier.height(54.dp))
            val last = step == STEPS - 1
            MainButton(
                if (last) "Build my plan" else "Continue",
                {
                    if (!last) step++
                    else {
                        // The home screen appears once a profile exists, so the training days go in first.
                        model.saveDays(days)
                        model.saveProfile(body.applyTo(p.copy(name = p.name.trim())))
                        model.saveReminder(reminder)
                    }
                },
                Modifier.weight(1f),
                enabled = when (step) { 5 -> days.isNotEmpty(); 7 -> body.valid(p); else -> true },
            )
        }
    }
}

@Composable
private fun Title(text: String) = Text(text, style = MaterialTheme.typography.headlineLarge)
