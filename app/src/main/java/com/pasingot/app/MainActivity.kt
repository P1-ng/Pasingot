package com.pasingot.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.pasingot.app.reminder.Reminders
import com.pasingot.app.ui.App
import com.pasingot.app.ui.PasingotTheme

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { PasingotTheme { App(model) } }
    }

    override fun onStart() {
        super.onStart()
        model.refreshToday()
        Reminders.schedule(this, model.data.value)
        // Anything a watch or ring handed over while Pasingot was closed is picked up here.
        model.sync()
        model.checkOnOpen()
    }

    override fun onStop() {
        super.onStop()
        // Leaving the app pauses a home workout. Turning the phone doesn't, and outdoor sessions carry on.
        if (!isChangingConfigurations && model.player != null && model.playing?.outside != true) model.playerPause(true)
    }
}
