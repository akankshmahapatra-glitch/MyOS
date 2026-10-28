package se.myos.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import se.myos.app.notify.Reminders
import se.myos.app.training.TrainingViewModel
import se.myos.app.ui.MyOSApp
import se.myos.app.ui.MyOSTheme
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()
    private val tvm: TrainingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        vm.training = tvm
        handle(intent)
        setContent {
            MyOSTheme(hapticsOn = { vm.data.settings.haptics }) {
                MyOSApp(vm, tvm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        // Pick up what the background sync wrote, then pull anything new from Health Connect.
        vm.reloadFromDisk()
        vm.refreshHealth(syncAfter = true)
        vm.refreshScreenTime()
        vm.startScreenTicker()
        vm.resumeTick++
        if (vm.day != LocalDate.now() && vm.stack.isEmpty()) vm.day = LocalDate.now()
    }

    override fun onPause() {
        vm.stopScreenTicker()
        super.onPause()
    }

    override fun onStop() {
        tvm.flush()
        super.onStop()
    }

    /** Notifications open straight into the right place. */
    private fun handle(intent: Intent?) {
        val open = intent?.getStringExtra(Reminders.EXTRA_OPEN) ?: return
        val today = LocalDate.now()
        vm.stack.clear()
        vm.tab = Tab.TODAY
        when (open) {
            Reminders.OPEN_REVIEW -> vm.push(Route.DailyReview(today))
            else -> vm.day = today
        }
        intent.removeExtra(Reminders.EXTRA_OPEN)
    }
}
