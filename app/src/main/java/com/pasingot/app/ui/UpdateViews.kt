package com.pasingot.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pasingot.app.AppViewModel
import com.pasingot.app.update.Release
import com.pasingot.app.update.UpdateState

/** Offers a new version. Only shown on the main tabs, never during a workout. */
@Composable
fun UpdateDialog(model: AppViewModel) {
    val state = model.update
    val context = LocalContext.current
    val release = when (state) {
        UpdateState.Idle -> return
        is UpdateState.Available -> state.release
        is UpdateState.Downloading -> state.release
        is UpdateState.Installing -> state.release
        is UpdateState.Failed -> state.release
    }
    val allow = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (model.updater.mayInstall()) model.installUpdate(release)
    }
    if (!model.showUpdate) return
    val busy = state is UpdateState.Downloading || state is UpdateState.Installing
    val allowed = model.updater.mayInstall()

    AlertDialog(
        onDismissRequest = { if (!busy) model.showUpdate = false },
        title = { Text("Pasingot ${release.versionName} is here") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (state) {
                    is UpdateState.Downloading -> {
                        Text("Downloading, ${(state.part * 100).toInt()}%")
                        LinearProgressIndicator(progress = { state.part }, Modifier.fillMaxWidth().padding(vertical = 8.dp), drawStopIndicator = {})
                    }
                    is UpdateState.Installing -> Text("Confirm the update when Android asks. Pasingot closes while it installs, so open it again afterwards.")
                    is UpdateState.Failed -> Text(state.why)
                    else -> {
                        for (n in release.notes) Text("•  $n")
                        Note("%.1f MB. Your history stays.".format(release.size / 1_048_576.0))
                        if (!allowed) Note("Android will first ask you to allow Pasingot to install updates.")
                    }
                }
            }
        },
        confirmButton = {
            if (!busy) TextButton({
                if (allowed) model.installUpdate(release)
                else runCatching { allow.launch(model.updater.permissionIntent()) }.onFailure {
                    Toast.makeText(context, "In your phone's settings, allow Pasingot to install apps.", Toast.LENGTH_LONG).show()
                }
            }) { Text(if (state is UpdateState.Failed) "Try again" else "Update now") }
        },
        dismissButton = {
            if (state is UpdateState.Installing) TextButton({ model.showUpdate = false }) { Text("Close") }
            else if (!busy) TextButton({ model.showUpdate = false }) { Text("Later") }
        },
    )
}

@Composable
fun VersionCard(model: AppViewModel) = Card {
    val context = LocalContext.current
    val waiting = model.update is UpdateState.Available || model.update is UpdateState.Failed
    Heading("App version")
    Note(
        "You have ${model.updater.versionName}. " + if (waiting) "A new version is ready." else "Pasingot looks for updates each time you open it.",
        Modifier.padding(vertical = 6.dp),
    )
    SideButton(if (waiting) "See update" else "Check for updates", {
        if (waiting) model.showUpdate = true
        else model.checkForUpdate { found ->
            if (found != true) Toast.makeText(
                context, if (found == null) "Couldn't reach GitHub. Check your connection." else "You have the newest version.", Toast.LENGTH_LONG,
            ).show()
        }
    })
    Note("Only download Pasingot from ${Release.HOME.removePrefix("https://")}", Modifier.padding(top = 10.dp))
}
