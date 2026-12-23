package com.pasingot.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.pasingot.app.ui.FullPage
import com.pasingot.app.ui.Heading
import com.pasingot.app.ui.Page
import com.pasingot.app.ui.PasingotTheme
import com.pasingot.app.ui.TopBar

/** Explains how Pasingot uses health data. Health Connect opens this from its permission screens. */
class PrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PasingotTheme {
                FullPage(top = { TopBar("Your data in Pasingot", ::finish) }) {
                    Page {
                        for ((title, text) in sections) {
                            Heading(title)
                            Text(text, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }

    private val sections = listOf(
        "It stays on your phone" to "Pasingot has no accounts and never uploads what you record. Your profile, workouts, food, weight and steps are kept in the app on this phone. They leave the app only if you save a backup file or connect Health Connect.",
        "Updates" to "Pasingot uses the internet only to look for new versions on GitHub when you open it, and to download one if you say yes. Nothing about you is sent, though GitHub sees your internet address, as any website does.",
        "Watches and rings" to "If you connect Health Connect, Pasingot reads workouts, steps, distance, heart rate and calories that your other apps saved there. It uses them to fill in your history, streak and step count. It also saves the workouts you do in Pasingot to Health Connect, where other apps you've allowed can read them.",
        "Location" to "GPS is used only while an outdoor session is running, to work out distance and pace. Pasingot keeps the distance, not the places you went.",
        "Steps" to "Google Play services on your phone counts your steps and gives Pasingot the daily totals.",
        "Your choice" to "Each of these is optional and can be turned off on the Me tab or in your phone's settings. Uninstalling Pasingot deletes everything it kept.",
    )
}
