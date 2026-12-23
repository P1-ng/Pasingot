package com.pasingot.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pasingot.app.AppViewModel
import com.pasingot.app.domain.daysOn
import com.pasingot.app.domain.toShownWeight
import com.pasingot.app.model.AppData
import com.pasingot.app.model.Place
import com.pasingot.app.model.Setup
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class Edit(val title: String) {
    NAME("Your name"), GOAL("Goal"), LEVEL("Fitness level"), PLACE("Home or outside"), SETUP("What you have at home"),
    DAYS("Days and time"), CARE("Things to work around"), BODY("Body details")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeScreen(model: AppViewModel, data: AppData) {
    val p = data.profile ?: return
    val days = data.schedules.daysOn(model.today.toEpochDay())
    val context = LocalContext.current
    var editing by remember { mutableStateOf<Edit?>(null) }
    var restoring by remember { mutableStateOf(false) }
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) model.export(uri) { ok -> toast(if (ok) "Backup saved" else "Couldn't save the backup. Try another folder.") }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.import(uri) { ok -> toast(if (ok) "Backup restored" else "That file isn't a Pasingot backup. Nothing was changed.") }
    }

    Page(gap = 10.dp) {
        Text("Me", style = MaterialTheme.typography.headlineLarge)
        for (e in Edit.entries) Surface({ editing = e }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Row(Modifier.fillMaxWidth().padding(16.dp, 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(e.title, style = MaterialTheme.typography.titleMedium)
                    Note(
                        when (e) {
                            Edit.NAME -> p.name.ifBlank { "Not set" }
                            Edit.GOAL -> p.goal.title
                            Edit.LEVEL -> p.level.title
                            Edit.PLACE -> p.place.title + if (p.place == Place.HOME) "" else ": " + p.outdoors.sorted().joinToString { it.title.lowercase() }
                            Edit.SETUP -> if (p.items.isEmpty()) Setup.BODYWEIGHT.title else p.items.joinToString { it.title }
                            Edit.DAYS -> "${days.size} ${if (days.size == 1) "day" else "days"} a week, ${p.minutes} minutes"
                            Edit.CARE -> (p.care.map { it.title } + listOfNotNull("No jumping".takeIf { p.quiet })).joinToString().ifEmpty { "Nothing" }
                            Edit.BODY -> p.weightKg.toShownWeight(p.metric)
                        },
                    )
                }
                Icon(Icons.Right, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card {
            ReminderForm(data.reminder, model::saveReminder)
            SwitchRow("Voice coach", "Speaks moves, countdowns and rests", data.voice, model::setVoice)
        }
        ConnectionsCard(model, data)
        Card {
            Heading("Backup")
            Note("Your history is kept only on this phone. Save a backup file before you change phones.", Modifier.padding(vertical = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SideButton("Save backup", { save.launch("pasingot-${LocalDate.now()}.json") })
                SideButton("Restore", { restoring = true })
            }
        }
        VersionCard(model)
        Note("Pasingot gives general fitness guidance, not medical advice. Calories are estimates. Stop if you feel pain, dizziness or chest tightness, and get help if it doesn't pass.")
    }

    if (restoring) AlertDialog(
        onDismissRequest = { restoring = false },
        title = { Text("Restore a backup?") },
        text = { Text("The backup replaces everything in the app now, including your history.") },
        confirmButton = { TextButton({ restoring = false; load.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) { Text("Choose file") } },
        dismissButton = { TextButton({ restoring = false }) { Text("Cancel") } },
    )

    editing?.let { e ->
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        var draft by remember(e) { mutableStateOf(p) }
        var draftDays by remember(e) { mutableStateOf(days) }
        val body = remember(e) { BodyDraft(p) }
        ModalBottomSheet({ editing = null }, sheetState = sheet) {
            Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Heading(e.title)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    when (e) {
                        Edit.NAME -> OutlinedTextField(draft.name, { draft = draft.copy(name = it.take(24)) }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)
                        Edit.GOAL -> GoalForm(draft) { draft = it }
                        Edit.LEVEL -> LevelForm(draft) { draft = it }
                        Edit.PLACE -> PlaceForm(draft) { draft = it }
                        Edit.SETUP -> SetupForm(draft) { draft = it }
                        Edit.DAYS -> DaysForm(draftDays, { draftDays = it }, draft.minutes) { draft = draft.copy(minutes = it) }
                        Edit.CARE -> CareForm(draft) { draft = it }
                        Edit.BODY -> BodyForm(body, draft)
                    }
                }
                MainButton(
                    "Save changes",
                    {
                        if (e == Edit.DAYS && draftDays != days) model.saveDays(draftDays)
                        model.saveProfile(if (e == Edit.BODY) body.applyTo(draft) else draft.copy(name = draft.name.trim()))
                        scope.launch { sheet.hide() }.invokeOnCompletion { editing = null }
                    },
                    Modifier.fillMaxWidth(),
                    enabled = when (e) { Edit.DAYS -> draftDays.isNotEmpty(); Edit.BODY -> body.valid(draft); else -> true },
                )
            }
        }
    }
}
