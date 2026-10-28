package se.myos.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import se.myos.app.ui.C
import se.myos.app.ui.MyOSTheme

/** Shown by Health Connect when you tap "privacy policy" on the permission screen. */
class PrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MyOSTheme {
                Column(
                    Modifier.fillMaxSize().background(C.Bg).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("How MyOS uses your health data", style = MaterialTheme.typography.headlineSmall, color = C.Text)
                    Text(
                        "MyOS only reads from Health Connect: weight, body fat, sleep sessions, and running sessions with their distance. " +
                            "It never writes to Health Connect.\n\n" +
                            "The data is used to draw your charts, goal bars, sleep scores and weekly review. It is stored only on this phone, " +
                            "in the app's private storage, and is never sent anywhere. Uninstalling the app deletes it.\n\n" +
                            "You can remove access at any time in Health Connect → App permissions → MyOS.",
                        style = MaterialTheme.typography.bodyLarge, color = C.Text2,
                    )
                    Button(onClick = { finish() }) { Text("Close") }
                }
            }
        }
    }
}
