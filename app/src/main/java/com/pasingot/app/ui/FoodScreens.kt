package com.pasingot.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pasingot.app.AppViewModel
import com.pasingot.app.Screen
import com.pasingot.app.data.Foods
import com.pasingot.app.domain.Stats
import com.pasingot.app.domain.daysOn
import com.pasingot.app.model.AppData
import com.pasingot.app.model.CustomFood
import com.pasingot.app.model.Food
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

fun shownDay(day: Long, today: LocalDate): String = when (day) {
    today.toEpochDay() -> "Today"
    today.toEpochDay() - 1 -> "Yesterday"
    else -> LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH))
}

private fun portions(n: Double) = if (n == 0.5) "½" else if (n == 1.5) "1½" else "%.0f".format(n)

@Composable
fun FoodScreen(model: AppViewModel, data: AppData) {
    val profile = data.profile ?: return
    val today = model.today.toEpochDay()
    var day by rememberSaveable(today) { mutableLongStateOf(today) }
    val entries = data.food.filter { it.day == day }
    val eaten = entries.sumOf { it.kcal }
    val guide = Stats.calorieGuide(profile, data.schedules.daysOn(today).size, model.today)

    Page {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ day-- }) { Icon(Icons.Left, "Day before") }
            Text(shownDay(day, model.today), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            IconButton({ day++ }, enabled = day < today) { Icon(Icons.Right, "Day after") }
        }
        Card {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("%,d".format(eaten), style = MaterialTheme.typography.displayMedium)
                Text(if (guide != null) " of about %,d kcal".format(guide) else " kcal", Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
            }
            if (guide != null) LinearProgressIndicator(
                progress = { (eaten.toFloat() / guide).coerceIn(0f, 1f) },
                Modifier.fillMaxWidth().padding(vertical = 10.dp).height(8.dp).semantics { contentDescription = "Calories eaten" },
                trackColor = MaterialTheme.colorScheme.primaryContainer, drawStopIndicator = {},
            )
            Note(
                if (guide != null) "An estimate from your body details and goal, not medical advice."
                else "There's no calorie target for anyone under 18. Eat enough to grow and train.",
            )
            MainButton("Add food", { model.open(Screen.AddFood(day)) }, Modifier.fillMaxWidth().padding(top = 12.dp), Icons.Add)
        }
        if (entries.isEmpty()) Note("Nothing logged for this day yet.")
        for (e in entries) Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Row(Modifier.padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text((if (e.portions == 1.0) "" else portions(e.portions) + " × ") + e.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text("${e.kcal} kcal", style = MaterialTheme.typography.titleMedium)
                IconButton({ model.removeFood(e.id) }) { Icon(Icons.Close, "Remove ${e.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        WaterCard(model, data, day)
    }
}

@Composable
fun AddFoodScreen(model: AppViewModel, data: AppData, day: Long) {
    var query by rememberSaveable { mutableStateOf("") }
    var picked by remember { mutableStateOf<Food?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    val all = remember(data.customFoods) { data.customFoods.map { Food(it.name, it.portion, it.kcal) }.reversed() + Foods.all }
    val words = query.trim().split(" ").filter { it.isNotBlank() }
    val found = all.filter { f -> words.all { f.name.contains(it, ignoreCase = true) } }

    FullPage(top = { TopBar("Add food", model::back) }) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                OutlinedTextField(query, { query = it.take(40) }, Modifier.fillMaxWidth(), label = { Text("Search foods") }, singleLine = true, shape = MaterialTheme.shapes.medium)
                SideButton("Add my own food", { creating = true }, Modifier.padding(top = 10.dp))
                Note("Calories are rough estimates for typical portions.", Modifier.padding(vertical = 8.dp))
                if (found.isEmpty()) Text("No match for “${query.trim()}”. Add it as your own food instead.")
            }
            items(found) { f ->
                Surface({ picked = f }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(f.name, style = MaterialTheme.typography.titleMedium)
                            Note(f.portion)
                        }
                        Text("${f.kcal} kcal", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            item { Box(Modifier.height(12.dp)) }
        }
    }

    picked?.let { f ->
        var amount by remember(f) { mutableDoubleStateOf(1.0) }
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text(f.name) },
            text = {
                Column {
                    Note("How many portions of ${f.portion}?")
                    Chips(listOf(0.5, 1.0, 1.5, 2.0, 3.0), { it == amount }, ::portions, Modifier.padding(top = 8.dp)) { amount = it }
                    Text("${(f.kcal * amount).roundToInt()} kcal", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.headlineSmall)
                }
            },
            confirmButton = { TextButton({ model.addFood(day, f.name, f.kcal, amount); picked = null; model.back() }) { Text("Add food") } },
            dismissButton = { TextButton({ picked = null }) { Text("Cancel") } },
        )
    }
    if (creating) {
        var name by rememberSaveable { mutableStateOf(query.trim()) }
        var portion by rememberSaveable { mutableStateOf("1 serving") }
        var kcal by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("My own food") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(portion, { portion = it.take(24) }, label = { Text("Portion") }, singleLine = true)
                    NumberField(kcal, { kcal = it.take(4) }, "Calories", suffix = "kcal")
                }
            },
            confirmButton = {
                TextButton(
                    {
                        val food = CustomFood(name.trim(), portion.trim().ifEmpty { "1 serving" }, kcal.toInt())
                        model.saveCustomFood(food)
                        creating = false
                        picked = Food(food.name, food.portion, food.kcal)
                    },
                    enabled = name.isNotBlank() && kcal.toIntOrNull() != null,
                ) { Text("Save food") }
            },
            dismissButton = { TextButton({ creating = false }) { Text("Cancel") } },
        )
    }
}
