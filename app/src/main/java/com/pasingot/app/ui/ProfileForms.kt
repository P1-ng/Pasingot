package com.pasingot.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pasingot.app.domain.LB_PER_KG
import com.pasingot.app.domain.Stats
import com.pasingot.app.domain.toShownWeight
import com.pasingot.app.model.Care
import com.pasingot.app.model.Goal
import com.pasingot.app.model.Item
import com.pasingot.app.model.Level
import com.pasingot.app.model.Outdoor
import com.pasingot.app.model.Place
import com.pasingot.app.model.Profile
import com.pasingot.app.model.Reminder
import com.pasingot.app.model.Setup
import com.pasingot.app.model.Sex
import com.pasingot.app.reminder.Reminders
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

/* The same forms are used when setting up and when editing the profile later. */

@Composable
fun GoalForm(p: Profile, onChange: (Profile) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    for (g in Goal.entries) Choice(g.title, g.blurb, p.goal == g, false, { onChange(p.copy(goal = g)) })
}

@Composable
fun LevelForm(p: Profile, onChange: (Profile) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    for (l in Level.entries) Choice(l.title, l.blurb, p.level == l, false, { onChange(p.copy(level = l)) })
}

@Composable
fun PlaceForm(p: Profile, onChange: (Profile) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    for (place in Place.entries) Choice(place.title, place.blurb, p.place == place, false, { onChange(p.copy(place = place)) })
    if (p.place != Place.HOME) {
        Text("What do you like to do?", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
        for (kind in Outdoor.entries) {
            val on = kind in p.outdoors
            Choice(kind.title, kind.blurb, on, true, {
                // At least one stays picked, so there's always something to plan.
                val next = if (on) p.outdoors - kind else p.outdoors + kind
                if (next.isNotEmpty()) onChange(p.copy(outdoors = next))
            })
        }
        Note("Raining? You can switch any day to a home workout.")
    }
}

@Composable
fun SetupForm(p: Profile, onChange: (Profile) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    var open by rememberSaveable { mutableStateOf(p.items.map { it.setup }.toSet().map { it.name }) }
    Choice(Setup.BODYWEIGHT.title, Setup.BODYWEIGHT.blurb, open.isEmpty(), true, {
        open = emptyList()
        onChange(p.copy(items = emptySet()))
    })
    for (setup in listOf(Setup.HOUSEHOLD, Setup.EQUIPMENT)) {
        val on = setup.name in open
        Choice(setup.title, setup.blurb, on, true, {
            open = if (on) open - setup.name else open + setup.name
            if (on) onChange(p.copy(items = p.items.filterTo(mutableSetOf()) { it.setup != setup }))
        })
        if (on) Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Note("Tick what you have.")
            for (item in Item.entries.filter { it.setup == setup }) {
                val has = item in p.items
                Choice(item.title, item.note, has, true, { onChange(p.copy(items = if (has) p.items - item else p.items + item)) })
            }
        }
    }
    Note("Moves that need no equipment are always part of the mix.")
}

private val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@Composable
fun DaysForm(days: Set<Int>, onDays: (Set<Int>) -> Unit, minutes: Int, onMinutes: (Int) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text("Which days?", style = MaterialTheme.typography.titleMedium)
    Chips((1..7).toList(), { it in days }, { dayNames[it - 1] }) { onDays(if (it in days) days - it else days + it) }
    Note(
        when (days.size) {
            0 -> "Pick at least one day."
            7 -> "Every day is a lot. Rest days help your body get stronger."
            else -> "${days.size} ${if (days.size == 1) "day" else "days"} a week"
        },
    )
    Text("How long each time?", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium)
    Chips(listOf(10, 15, 20, 30, 45), { it == minutes }, { "$it min" }, onPick = onMinutes)
}

fun Reminder.shownTime(): String =
    LocalTime.of(hour, minute).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderForm(reminder: Reminder, onChange: (Reminder) -> Unit) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    var blocked by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        blocked = !ok
        onChange(reminder.copy(on = ok))
    }
    Column {
        SwitchRow("Remind me on workout days", if (reminder.on) "At ${reminder.shownTime()}" else null, reminder.on) { on ->
            when {
                !on -> onChange(reminder.copy(on = false))
                Reminders.allowed(context) -> onChange(reminder.copy(on = true))
                Build.VERSION.SDK_INT >= 33 -> ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> blocked = true
            }
        }
        if (blocked || (reminder.on && !Reminders.allowed(context))) {
            Note("Notifications are off for Pasingot. Turn them on in your phone's settings to get reminders.")
        }
        if (reminder.on) SideButton("Change time", { picking = true }, Modifier.padding(top = 4.dp))
    }
    if (picking) {
        val state = rememberTimePickerState(reminder.hour, reminder.minute)
        AlertDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    onChange(reminder.copy(hour = state.hour, minute = state.minute))
                    picking = false
                }) { Text("Set time") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel") } },
            text = { TimePicker(state) },
        )
    }
}

@Composable
fun CareForm(p: Profile, onChange: (Profile) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text("Go easy on any of these?", style = MaterialTheme.typography.titleMedium)
    Chips(Care.entries, { it in p.care }, { it.title }) {
        onChange(p.copy(care = if (it in p.care) p.care - it else p.care + it))
    }
    Note("Your plan will leave out moves that load these areas the most.")
    SwitchRow("No jumping", "Quieter for neighbours and softer on your joints", p.quiet) { onChange(p.copy(quiet = it)) }
}

/** Text the user is typing for their body details, and the checks on it. */
class BodyDraft(p: Profile, blank: Boolean = false) {
    var metric by mutableStateOf(p.metric)
    var year by mutableStateOf(if (blank) "" else p.birthYear.toString())
    var sex by mutableStateOf(p.sex)
    var weight by mutableStateOf(if (blank) "" else shownWeight(p.weightKg))
    var target by mutableStateOf(p.targetKg?.let(::shownWeight).orEmpty())
    var cm by mutableStateOf(if (blank) "" else p.heightCm.roundToInt().toString())
    var feet by mutableStateOf(if (blank) "" else ((p.heightCm / 2.54).roundToInt() / 12).toString())
    var inches by mutableStateOf(if (blank) "" else ((p.heightCm / 2.54).roundToInt() % 12).toString())

    private fun shownWeight(kg: Double) = String.format(Locale.US, "%.1f", if (metric) kg else kg * LB_PER_KG).removeSuffix(".0")
    private fun kg(text: String) = text.toDoubleOrNull()?.let { if (metric) it else it / LB_PER_KG }

    private val weightKg get() = kg(weight)
    private val targetKg get() = kg(target)
    private val heightCm: Double?
        get() = if (metric) cm.toDoubleOrNull()
        else feet.toIntOrNull()?.let { f -> (inches.ifBlank { "0" }.toIntOrNull())?.takeIf { it < 12 }?.let { (f * 12 + it) * 2.54 } }

    fun useMetric(on: Boolean) {
        if (on == metric) return
        val w = weightKg; val t = targetKg; val h = heightCm
        metric = on
        w?.let { weight = shownWeight(it) }
        t?.let { target = shownWeight(it) }
        h?.let {
            cm = it.roundToInt().toString()
            feet = ((it / 2.54).roundToInt() / 12).toString()
            inches = ((it / 2.54).roundToInt() % 12).toString()
        }
    }

    val yearError get() = if (year.toIntOrNull() in LocalDate.now().year.let { (it - 100)..(it - 10) }) null else "Enter a year, like 1995"
    val weightError get() = if ((weightKg ?: 0.0) in 25.0..350.0) null else "Check this weight"
    val heightError get() = if ((heightCm ?: 0.0) in 100.0..240.0) null else "Check this height"
    fun targetError(p: Profile): String? {
        if (target.isBlank()) return null
        val kg = targetKg ?: return "Check this weight"
        val lowest = Stats.lowestHealthyKg(p.copy(heightCm = heightCm ?: return null))
        return when {
            kg < lowest -> "Below a healthy weight for your height. Try ${lowest.toShownWeight(metric)} or more."
            kg > 350 -> "Check this weight"
            else -> null
        }
    }
    fun valid(p: Profile) = yearError == null && weightError == null && heightError == null && targetError(p) == null

    /** Only call when [valid]. */
    fun applyTo(p: Profile) = p.copy(
        metric = metric, birthYear = year.toInt(), sex = sex, heightCm = heightCm!!, weightKg = weightKg!!, targetKg = targetKg,
    )
}

@Composable
fun BodyForm(d: BodyDraft, p: Profile) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Note("Used only on this phone, to estimate calories.")
    Chips(listOf(true, false), { it == d.metric }, { if (it) "kg and cm" else "lb and feet" }) { d.useMetric(it) }
    NumberField(d.year, { d.year = it }, "Birth year", Modifier.fillMaxWidth(), error = d.yearError.takeIf { d.year.isNotEmpty() })
    if (d.metric) NumberField(d.cm, { d.cm = it }, "Height", Modifier.fillMaxWidth(), decimal = true, error = d.heightError.takeIf { d.cm.isNotEmpty() }, suffix = "cm")
    else Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        NumberField(d.feet, { d.feet = it }, "Height", Modifier.weight(1f), error = d.heightError.takeIf { d.feet.isNotEmpty() }, suffix = "ft")
        NumberField(d.inches, { d.inches = it }, "Inches", Modifier.weight(1f), suffix = "in")
    }
    val unit = if (d.metric) "kg" else "lb"
    NumberField(d.weight, { d.weight = it }, "Weight now", Modifier.fillMaxWidth(), decimal = true, error = d.weightError.takeIf { d.weight.isNotEmpty() }, suffix = unit)
    NumberField(d.target, { d.target = it }, "Target weight (optional)", Modifier.fillMaxWidth(), decimal = true, error = d.targetError(p), suffix = unit)
    Text("Sex, for the calorie formula", style = MaterialTheme.typography.titleMedium)
    Chips(Sex.entries, { it == d.sex }, { it.title }) { d.sex = it }
}
