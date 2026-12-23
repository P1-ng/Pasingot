package com.pasingot.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pasingot.app.AppViewModel
import com.pasingot.app.Screen
import com.pasingot.app.Tab
import com.pasingot.app.model.AppData

@Composable
fun App(model: AppViewModel) {
    val data by model.data.collectAsStateWithLifecycle()
    if (data.profile == null) {
        Onboarding(model)
        return
    }
    // Keeps scroll positions and typed text for screens further down the stack.
    val saved = rememberSaveableStateHolder()
    val screen = model.stack.last()
    BackHandler(model.stack.size > 1 && screen != Screen.Player) { model.back() }
    BackHandler(screen == Screen.Tabs && model.tab != Tab.TODAY) { model.tab = Tab.TODAY }
    saved.SaveableStateProvider("${model.stack.size}:$screen") {
        when (screen) {
            Screen.Tabs -> {
                Tabs(model, data)
                UpdateDialog(model)
            }
            is Screen.Preview -> PreviewScreen(model, data, screen)
            is Screen.ExerciseInfo -> ExerciseScreen(model, screen.id)
            is Screen.AddFood -> AddFoodScreen(model, data, screen.day)
            Screen.Player -> PlayerScreen(model, data)
        }
    }
}

@Composable
private fun Tabs(model: AppViewModel, data: AppData) {
    val saved = rememberSaveableStateHolder()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                for ((tab, name, icon) in listOf(
                    Triple(Tab.TODAY, "Today", Icons.Home), Triple(Tab.TRAIN, "Workouts", Icons.Train),
                    Triple(Tab.FOOD, "Food", Icons.Food), Triple(Tab.PROGRESS, "Progress", Icons.Chart),
                    Triple(Tab.ME, "Me", Icons.Person),
                )) NavigationBarItem(
                    selected = model.tab == tab, onClick = { model.tab = tab },
                    icon = { Icon(icon, null) }, label = { Text(name, maxLines = 1) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            saved.SaveableStateProvider(model.tab) {
                when (model.tab) {
                    Tab.TODAY -> TodayScreen(model, data)
                    Tab.TRAIN -> TrainScreen(model, data)
                    Tab.FOOD -> FoodScreen(model, data)
                    Tab.PROGRESS -> ProgressScreen(model, data)
                    Tab.ME -> MeScreen(model, data)
                }
            }
        }
    }
}

/** A scrolling page inside a tab, kept to a comfortable width on tablets. */
@Composable
fun Page(gap: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(gap), content = content,
        )
    }
}

/** A full-screen page with its own top bar and an optional fixed bottom area. */
@Composable
fun FullPage(top: @Composable () -> Unit, bottom: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.widthIn(max = 640.dp)) { top() }
        Box(Modifier.weight(1f)) { content() }
        Box(Modifier.widthIn(max = 640.dp)) { bottom() }
    }
}
