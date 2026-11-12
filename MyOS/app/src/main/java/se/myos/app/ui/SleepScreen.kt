package se.myos.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.data.SleepNight
import se.myos.app.logic.Fmt
import se.myos.app.logic.Scores
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import se.myos.app.data.SleepTarget
import java.time.LocalDate

@Composable
fun SleepSection(vm: AppViewModel) {
    val d = vm.data
    val t = d.sleepTarget
    var editing by remember { mutableStateOf<SleepNight?>(null) }
    var adding by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val nights = d.sleep.sortedBy { it.date }
    val last7 = nights.filter { !it.date.isBefore(today.minusDays(6)) }
    val last28 = nights.filter { !it.date.isBefore(today.minusDays(27)) }
    val lastNight = nights.lastOrNull()
    val hours7 = last7.mapNotNull { Scores.sleepHours(it) }

    ScreenList {
        item {
            PageMeta("Target ${Fmt.one(t.hours)} h · ${Fmt.clock(t.bedMin)} → ${Fmt.clock(t.wakeMin)}") {
                IconButton(onClick = { adding = true }) { Icon(Icons.Outlined.Add, "Log sleep", tint = C.Text) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile("Last night", lastNight?.let { Scores.sleepScore(it, t, nights) }?.let { "$it" } ?: "—",
                    lastNight?.let { Fmt.date(it.date) } ?: "", C.Sleep)
                Tile("7-night avg", Scores.averageScore(last7, t, nights)?.toString() ?: "—", "${last7.size} of 7 logged", C.Sleep)
                Tile("Avg asleep", if (hours7.isEmpty()) "—" else Fmt.hours(hours7.average()), "last 7 nights", C.Sleep)
            }
        }
        lastNight?.let { n ->
            Scores.sleepBreakdown(n, t, nights)?.let { b -> item { SleepScoreCard(b, n, t) } }
        }
        if (last28.any { it.bedMin != null && it.wakeMin != null }) item { SleepTimingChart(last28.takeLast(14), t) }
        item {
            VCard {
                Text("Sleep score, last 4 weeks", style = MaterialTheme.typography.titleMedium, color = C.Text)
                ScoreBars(
                    last28.mapNotNull { n -> Scores.sleepScore(n, t, nights)?.let { n.date to it } },
                    detail = { day ->
                        last28.firstOrNull { it.date == day }?.let {
                            "${Fmt.clock(it.bedMin)} → ${Fmt.clock(it.wakeMin)} · ${Fmt.hours(Scores.sleepHours(it))}"
                        } ?: ""
                    },
                )
                Text("Dashed line: 80, a good night.", style = MaterialTheme.typography.bodySmall, color = C.Text2)
            }
        }
        item { SectionTitle("Nights") }
        if (nights.isEmpty()) item { Empty("No nights yet. Tap + to log last night, or connect Health Connect to import from your watch.") }
        items(nights.reversed(), key = { it.id }) { n ->
            val score = Scores.sleepScore(n, t, nights)
            VCard(accent = scoreColor(score?.div(100.0)), onClick = { editing = n }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(Fmt.weekday(n.date), style = MaterialTheme.typography.titleMedium, color = C.Text)
                        Text("${Fmt.clock(n.bedMin)} → ${Fmt.clock(n.wakeMin)} · ${Fmt.hours(Scores.sleepHours(n))} asleep",
                            style = MaterialTheme.typography.bodySmall, color = C.Text2)
                    }
                    Text("${score ?: "—"}", style = MaterialTheme.typography.headlineSmall, color = C.Text)
                    Text("/100", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                }
                GoalBar("Sleep score", score?.div(100.0), C.Sleep, if (n.fromHealth) "From Health Connect" else "Logged by hand")
            }
        }
    }

    if (adding) SleepDialog(null, t, { vm.saveSleep(it); adding = false }, null) { adding = false }
    editing?.let { n ->
        SleepDialog(n, t, { vm.saveSleep(it); editing = null }, { vm.deleteSleep(n.id); editing = null }) { editing = null }
    }
}

/** Last night's score as a ring, plus the three parts it's made of and what each one was. */
@Composable
private fun SleepScoreCard(b: Scores.SleepBreakdown, n: SleepNight, t: SleepTarget) {
    VCard(accent = C.Sleep) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                ScoreRing(b.total / 100f, C.Sleep, 96.dp)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${b.total}", style = MaterialTheme.typography.headlineMedium.num(), color = C.Text)
                    Text(b.label, style = MaterialTheme.typography.labelSmall, color = C.Text2)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Last night", style = MaterialTheme.typography.titleSmall, color = C.Text)
                Text("${Fmt.clock(n.bedMin)} → ${Fmt.clock(n.wakeMin)} · ${Fmt.hours(b.hours)} asleep", style = MaterialTheme.typography.bodySmall, color = C.Text2)
            }
        }
        Spacer(Modifier.height(4.dp))
        Part("Duration", b.duration, 50.0,
            if (b.hours >= t.hours) "${Fmt.hours(b.hours)}, target met" else "${Fmt.hours(b.hours)} of ${Fmt.one(t.hours).removeSuffix(".0")} h")
        b.timing?.let { pts ->
            val late = b.lateMin ?: 0
            Part("Timing", pts, 25.0, when {
                late < -15 -> "asleep ${Fmt.mins(-late)} before ${Fmt.clock(t.bedMin)}"
                late <= 15 -> "asleep on time (${Fmt.clock(t.bedMin)})"
                else -> "asleep ${Fmt.mins(late)} after ${Fmt.clock(t.bedMin)}"
            })
        }
        b.consistency?.let { pts ->
            Part("Consistency", pts, 25.0,
                (if ((b.offMin ?: 0) <= 20) "close to " else "${Fmt.mins(b.offMin ?: 0)} off ") +
                    if (b.vsOwnAverage) "your usual times" else "your target times")
        }
        Text(
            "Duration 50 points, timing 25 (falling asleep after your target bedtime costs points), consistency 25 " +
                "(how close you stayed to your usual bedtime and wake-up).",
            style = MaterialTheme.typography.bodySmall, color = C.Text2,
        )
    }
}

@Composable
private fun Part(label: String, pts: Double, of: Double, sub: String) {
    GoalBar("$label · ${pts.toInt()}/${of.toInt()}", pts / of, C.Sleep, sub)
}

@Composable
private fun ScoreRing(f: Float, color: androidx.compose.ui.graphics.Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val sw = 9.dp.toPx()
        val inset = sw / 2
        val arc = Size(this.size.width - sw, this.size.height - sw)
        drawArc(color.copy(alpha = 0.16f), -90f, 360f, false, Offset(inset, inset), arc, style = Stroke(sw))
        if (f > 0f) drawArc(androidx.compose.ui.graphics.Brush.sweepGradient(gradColors(color).let { listOf(it[1], it[0], it[1]) }),
            -90f, 360f * f.coerceIn(0f, 1f), false, Offset(inset, inset), arc, style = Stroke(sw, cap = StrokeCap.Round))
    }
}

/**
 * When you slept, night by night: each bar runs from falling asleep to waking up, on a clock from 20:00 to 12:00.
 * The shaded band is your target window, so late nights stand out at a glance.
 */
@Composable
private fun SleepTimingChart(nights: List<SleepNight>, t: SleepTarget) {
    val start = 20 * 60 // 20:00
    val span = 16 * 60  // to 12:00
    fun pos(clock: Int): Float = (((clock - start + 1440) % 1440).coerceIn(0, span)).toFloat() / span
    VCard {
        Text("When you slept", style = MaterialTheme.typography.titleMedium, color = C.Text)
        Text("Each bar is one night, from falling asleep to waking up. The band is your target ${Fmt.clock(t.bedMin)} → ${Fmt.clock(t.wakeMin)}.",
            style = MaterialTheme.typography.bodySmall, color = C.Text2)
        Spacer(Modifier.height(10.dp))
        val bandColor = C.Sleep.copy(alpha = 0.10f)
        val lineColor = C.Text3.copy(alpha = 0.5f)
        Canvas(Modifier.fillMaxWidth().height(170.dp)) {
            val w = size.width
            val h = size.height
            val n = nights.size.coerceAtLeast(1)
            val slot = w / n
            val y0 = pos(t.bedMin) * h
            val y1 = pos(t.wakeMin) * h
            drawRect(bandColor, Offset(0f, y0), Size(w, (y1 - y0).coerceAtLeast(2f)))
            listOf(0, 4 * 60, 8 * 60).forEach { hh ->
                val y = pos(hh) * h
                drawLine(lineColor, Offset(0f, y), Offset(w, y), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            }
            nights.forEachIndexed { i, night ->
                val b = night.bedMin ?: return@forEachIndexed
                val e = night.wakeMin ?: return@forEachIndexed
                val top = pos(b) * h
                val bottom = pos(e) * h
                val late = Scores.bedLate(night, t) ?: 0
                val c = if (late > 15) C.Sleep.copy(alpha = 0.55f) else C.Sleep
                val bw = (slot * 0.5f).coerceAtMost(14.dp.toPx())
                drawRoundRect(c, Offset(i * slot + (slot - bw) / 2, top), Size(bw, (bottom - top).coerceAtLeast(4f)), CornerRadius(bw / 2))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text("Dashed lines: midnight, 04:00, 08:00", style = MaterialTheme.typography.labelSmall, color = C.Text3, modifier = Modifier.weight(1f))
            Text("Faded = late night", style = MaterialTheme.typography.labelSmall, color = C.Text3)
        }
    }
}
