package se.myos.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.Route
import se.myos.app.data.HealthMetric
import se.myos.app.health.ScreenTime
import se.myos.app.logic.Fmt
import se.myos.app.logic.Screen
import java.time.LocalDate

/** Daily screen time against your limit, the last two weeks, and today's top apps. */
@Composable
fun ScreenSection(vm: AppViewModel) {
    val context = LocalContext.current
    val d = vm.data
    val limit = d.settings.screenLimitMin
    val today = LocalDate.now()

    ScreenList {
        item { PageMeta("Limit ${Fmt.mins(limit)} a day") }
        if (!vm.screenAccess) {
            item {
                VCard(accent = C.Screen) {
                    Text("Allow usage access", style = MaterialTheme.typography.titleMedium, color = C.Text)
                    Text("MyOS reads the same screen-time data as Digital Wellbeing. It stays on your phone. In the list that opens, find MyOS and turn on \"Permit usage access\", then come back.",
                        style = MaterialTheme.typography.bodySmall, color = C.Text2)
                    PrimaryButton("Open usage access", Modifier.fillMaxWidth(), color = C.Screen) { ScreenTime.openSettings(context) }
                }
            }
            return@ScreenList
        }
        val t = Screen.today(d)
        val avg = Screen.avgHours(d, 7)
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile("Today", Fmt.mins(t?.minutes ?: 0), "so far", C.Screen)
                Tile("7-day avg", avg?.let { Fmt.mins((it * 60).toInt()) } ?: "—", "a day", C.Screen)
                Tile("Unlocks", "${t?.opens ?: 0}", "today", C.Screen)
            }
        }
        item {
            VCard {
                val used = t?.minutes ?: 0
                GoalBar("Today vs your limit", used.toDouble() / limit, if (used > limit) C.Bad else C.Screen,
                    if (used > limit) "${Fmt.mins(used - limit)} over" else "${Fmt.mins(limit - used)} left")
                FormLabel("Daily limit")
                ChoiceRow(listOf(60, 90, 120, 180, 240, 300), limit, { Fmt.mins(it) }) { vm.saveSettings(d.settings.copy(screenLimitMin = it)) }
            }
        }
        item {
            VCard {
                Text("Last 14 days", style = MaterialTheme.typography.titleSmall, color = C.Text)
                val days = (13 downTo 0).map { today.minusDays(it.toLong()) }
                val values = days.map { day -> d.screenDays.firstOrNull { it.date == day }?.minutes ?: 0 }
                val max = maxOf(values.maxOrNull() ?: 0, limit, 60).toFloat()
                val grow = animateIn(1f, 1100)
                Canvas(Modifier.fillMaxWidth().height(130.dp)) {
                    val slot = size.width / values.size
                    val bw = slot * 0.6f
                    values.forEachIndexed { i, v ->
                        val h = v / max * size.height * grow
                        val x = slot * i + (slot - bw) / 2
                        drawRoundRect(C.Surface3, Offset(x, 0f), Size(bw, size.height), CornerRadius(4.dp.toPx()))
                        if (h > 0) drawRoundRect(
                            Brush.verticalGradient(gradColors(if (v > limit) C.Bad else C.Screen), startY = size.height - h, endY = size.height),
                            Offset(x, size.height - h), Size(bw, h), CornerRadius(4.dp.toPx()),
                        )
                    }
                    val ly = size.height - limit / max * size.height
                    drawLine(C.Text3, Offset(0f, ly), Offset(size.width, ly), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
                }
                Text("Dashed line: your limit. ${values.count { it in 1..limit }} of the last 14 days were under it.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
        }
        val apps = t?.apps ?: emptyList()
        if (apps.isNotEmpty()) {
            item { SectionTitle("Top apps today") }
            // Bars are scaled to the top app so they're easy to compare; the numbers are real: time, and share of today's total.
            val total = maxOf(t?.minutes ?: 0, apps.sumOf { it.minutes }, 1)
            val top = maxOf(apps.maxOf { it.minutes }, 1)
            items(apps, key = { it.pkg }) { a ->
                VCard(padding = 12.dp) {
                    GoalBar(a.label, a.minutes.toDouble() / top, C.Screen, "${a.minutes * 100 / total}% of today's screen time", value = Fmt.mins(a.minutes))
                }
            }
        }
    }
}
