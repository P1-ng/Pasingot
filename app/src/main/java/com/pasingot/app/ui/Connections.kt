package com.pasingot.app.ui

import android.Manifest
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.pasingot.app.AppViewModel
import com.pasingot.app.PrivacyActivity
import com.pasingot.app.domain.Workout
import com.pasingot.app.health.HealthLink
import com.pasingot.app.model.AppData
import com.pasingot.app.player.GpsTracker
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Starts a workout, first asking for location when an outdoor session should be measured. */
@Composable
fun rememberStarter(model: AppViewModel, data: AppData): (Workout) -> Unit {
    val context = LocalContext.current
    var waiting by remember { mutableStateOf<Workout?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        // Start either way: the timer and voice work without distance.
        waiting?.let(model::start)
        waiting = null
    }
    return { w ->
        if (w.outside && data.gps && !GpsTracker.allowed(context)) {
            waiting = w
            ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        } else model.start(w)
    }
}

@Composable
private fun rememberStepsSwitch(model: AppViewModel): (Boolean) -> Unit {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) model.setPhoneSteps(true)
        else Toast.makeText(context, "To count steps, allow physical activity for Pasingot in your phone's settings.", Toast.LENGTH_LONG).show()
    }
    return { on ->
        val permission = model.phoneSteps.permission
        if (on && !model.phoneSteps.allowed() && permission != null) ask.launch(permission) else model.setPhoneSteps(on)
    }
}

@Composable
fun StepsCard(model: AppViewModel, data: AppData, day: Long) = Card {
    val steps = data.steps[day] ?: 0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Steps", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text("%,d of %,d".format(steps, data.stepGoal), style = MaterialTheme.typography.titleMedium)
    }
    LinearProgressIndicator(
        progress = { (steps.toFloat() / data.stepGoal).coerceIn(0f, 1f) },
        Modifier.fillMaxWidth().padding(top = 12.dp).height(8.dp).semantics { contentDescription = "Steps today" },
        trackColor = MaterialTheme.colorScheme.primaryContainer, drawStopIndicator = {},
    )
}

/** Shown on the Progress tab: a week of steps, or a way to start counting. */
@Composable
fun StepsWeek(model: AppViewModel, data: AppData) = Card {
    val today = model.today.toEpochDay()
    Heading("Steps each day")
    if (!data.phoneSteps && !data.linked) {
        val supported = remember { model.phoneSteps.supported() }
        val switch = rememberStepsSwitch(model)
        Note(
            if (supported) "Your phone can count your steps while you carry it, even when Pasingot is closed."
            else "This phone can't count steps for Pasingot. A watch or ring can: connect it on the Me tab.",
            Modifier.padding(top = 6.dp),
        )
        if (supported) SideButton("Count my steps", { switch(true) }, Modifier.padding(top = 10.dp))
    } else {
        val days = (6 downTo 0).map { today - it }
        if (days.all { (data.steps[it] ?: 0) == 0 }) Note("No steps yet. New counts can take a few minutes to arrive.", Modifier.padding(top = 6.dp))
        else Bars(days.map { Bar(shownDay(it, model.today), data.steps[it] ?: 0) }, "steps", "Steps each day")
    }
}

private fun shownTime(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionsCard(model: AppViewModel, data: AppData) {
    val context = LocalContext.current
    val canCount = remember { model.phoneSteps.supported() }
    val status = remember(data.linked, data.lastSync) { model.health.status() }
    val stepsSwitch = rememberStepsSwitch(model)
    var help by remember { mutableStateOf(false) }
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    fun open(intent: Intent, failed: String) {
        runCatching { context.startActivity(intent) }.onFailure { toast(failed) }
    }
    val connect = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        if (HealthLink.readWorkouts in granted || HealthLink.readSteps in granted) model.setLinked(true)
        else toast("Not connected. Allow workouts or steps in Health Connect to use your watch or ring.")
    }

    Card {
        Heading("Phone, watch and ring")
        if (canCount) SwitchRow("Count steps with this phone", "Works while the phone is with you", data.phoneSteps, stepsSwitch)
        else Note("This phone has no step counter Pasingot can use.", Modifier.padding(vertical = 8.dp))
        SwitchRow("GPS outdoors", "Measures distance and pace. Your route isn't kept.", data.gps, model::setGps)
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text("Watch or ring", style = MaterialTheme.typography.titleMedium)
        when {
            status == HealthLink.Status.UNAVAILABLE -> Note("This phone doesn't support Health Connect, which Pasingot needs to reach watches and rings.")
            status == HealthLink.Status.NEEDS_INSTALL -> {
                Note("First install or update Health Connect. It's free, from Google.")
                SideButton("Get Health Connect", { open(model.health.installIntent(), "Couldn't open Google Play. Search for Health Connect there.") }, Modifier.padding(top = 10.dp))
            }
            !data.linked -> {
                Note("Brings in workouts, steps and heart rate, including workouts you did without your phone.")
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SideButton("Connect", { connect.launch(HealthLink.permissions) })
                    TextButton({ help = true }) { Text("How it works") }
                }
            }
            else -> {
                Note(if (model.syncing) "Checking now" else if (data.lastSync == 0L) "Connected" else "Connected. Last checked ${shownTime(data.lastSync)}.")
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SideButton("Check now", {
                        model.sync { n ->
                            toast(
                                when (n) {
                                    null -> "Couldn't read everything. Try again in a moment."
                                    0 -> "Up to date. Nothing new found."
                                    1 -> "1 new workout added"
                                    else -> "$n new workouts added"
                                },
                            )
                        }
                    })
                    SideButton("Manage", { open(model.health.settingsIntent(), "Couldn't open Health Connect. Look for it in your phone's settings.") })
                }
                TextButton({ help = true }) { Text("Something missing?") }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text("Step goal", Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.titleMedium)
        Chips(listOf(4000, 6000, 7000, 8000, 10000), { it == data.stepGoal }, { "%,d".format(it) }, onPick = model::setStepGoal)
        TextButton({ context.startActivity(Intent(context, PrivacyActivity::class.java)) }) { Text("How your data is used") }
    }

    if (help) ModalBottomSheet({ help = false }) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Heading("Using a watch or ring")
            listOf(
                "Open the app that came with your watch or ring. In its settings, look for Health Connect and turn on sharing.",
                "Tap Connect here and allow the data you want Pasingot to use.",
                "Going out without your phone? Start the workout on the watch itself.",
                "Back home, open the watch's app so it can sync, then open Pasingot. The workout is added by itself.",
            ).forEachIndexed { i, s ->
                Row {
                    Text("${i + 1}", Modifier.padding(end = 14.dp), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Text(s, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Text("Where to turn it on", style = MaterialTheme.typography.titleMedium)
            Note("Samsung Health: Settings, Health Connect")
            Note("Fitbit and Pixel Watch: Connections, Partner apps")
            Note("Oura: Settings, Data Sharing, Health Connect")
            Note("Polar Flow: General settings, Health Connect")
            Note("RingConn: Me, Data Management. Shares steps and heart rate, not workouts.")
            Note("Garmin, Amazfit and Xiaomi watches can share too. Look for Health Connect in their app. An Apple Watch needs an iPhone.")
            Text("Good to know", style = MaterialTheme.typography.titleMedium)
            Note("Pasingot adds workouts of 5 minutes or more from the last 30 days. One that lasts at least half your usual time ticks off that day's plan.")
            Note("Wrong or missing steps? In Health Connect, open Manage data, then Data sources and priority, and add your watch's app under Activity.")
            Note("If you use Pasingot and the watch for the same workout, it's counted once.")
        }
    }
}
