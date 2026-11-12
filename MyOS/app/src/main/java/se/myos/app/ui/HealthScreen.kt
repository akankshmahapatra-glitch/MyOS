package se.myos.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.HealthTab
import se.myos.app.health.HealthSync
import se.myos.app.training.TrainingViewModel
import se.myos.app.training.ui.TrainingSection

/** Everything body-related in one place: body composition, sleep, training and running. */
@Composable
fun HealthScreen(vm: AppViewModel, tvm: TrainingViewModel) {
    val s = vm.data.settings
    val tabs = HealthTab.values().filter {
        when (it) {
            HealthTab.BODY -> s.showBody
            HealthTab.SLEEP -> s.showSleep
            HealthTab.FOOD -> s.showFood
            HealthTab.TRAINING -> false
            HealthTab.RUNNING -> s.showRunning
            HealthTab.SCREEN -> s.showScreen
            HealthTab.HABITS -> s.showHabits
        }
    }
    val connect = LocalConnect.current
    Column(Modifier.fillMaxSize()) {
        HeaderBar(divider = false) { TabHeader(vm, "Track") {
            val connected = vm.healthGranted.intersect(HealthSync.PERMISSIONS).isNotEmpty()
            run {
                IconButton(onClick = {
                    when {
                        vm.healthStatus == HealthSync.Status.NEEDS_UPDATE -> vm.message = "Health Connect needs an update from the Play Store first."
                        vm.healthStatus != HealthSync.Status.AVAILABLE -> { vm.refreshHealth(false); vm.message = "Health Connect isn't available on this phone." }
                        connected -> vm.sync(quiet = false)
                        else -> connect()
                    }
                }) {
                    if (vm.syncing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = C.Text2)
                    else Icon(Icons.Outlined.Sync, if (connected) "Sync Health Connect" else "Connect Health Connect", tint = if (connected) C.Text2 else C.Accent)
                }
            }
        } }
        if (tabs.isEmpty()) {
            Box(Modifier.padding(16.dp)) { Empty("Body, sleep, running and screen time are all turned off. Turn them on in Settings.", "Open settings") { vm.push(se.myos.app.Route.Settings) } }
            return@Column
        }
        val current = if (vm.healthTab in tabs) vm.healthTab else tabs.first()
        HeaderBar {
            if (tabs.size > 1) Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 10.dp)) {
                Segmented(tabs, current, { it.label }, color = { trackColor(it) }) { vm.healthTab = it }
            }
        }
        Box(Modifier.weight(1f)) {
            when (current) {
                HealthTab.BODY -> BodySection(vm)
                HealthTab.FOOD -> FoodSection(vm)
                HealthTab.SLEEP -> SleepSection(vm)
                HealthTab.TRAINING -> TrainingSection(tvm)
                HealthTab.RUNNING -> RunSection(vm)
                HealthTab.SCREEN -> ScreenSection(vm)
                HealthTab.HABITS -> HabitsSection(vm)
            }
        }
    }
}

/** The colour of each Track section, used for its selected tab. */
fun trackColor(t: HealthTab): androidx.compose.ui.graphics.Color = when (t) {
    HealthTab.BODY -> C.Weight; HealthTab.FOOD -> C.Food; HealthTab.SLEEP -> C.Sleep; HealthTab.TRAINING -> C.Train
    HealthTab.RUNNING -> C.Run; HealthTab.SCREEN -> C.Screen; HealthTab.HABITS -> C.Goal
}
