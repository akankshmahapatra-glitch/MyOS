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
                Tile("Last night", lastNight?.let { Scores.sleepScore(it, t) }?.let { "$it" } ?: "—",
                    lastNight?.let { Fmt.date(it.date) } ?: "", C.Sleep)
                Tile("7-night avg", Scores.averageScore(last7, t)?.toString() ?: "—", "${last7.size} of 7 logged", C.Sleep)
                Tile("Avg asleep", if (hours7.isEmpty()) "—" else Fmt.hours(hours7.average()), "last 7 nights", C.Sleep)
            }
        }
        lastNight?.let { n ->
            item {
                VCard(accent = C.Sleep) {
                    Text("Last night", style = MaterialTheme.typography.titleSmall, color = C.Text)
                    val len = Scores.lengthPct(n, t)
                    val late = Scores.bedLate(n, t)
                    GoalBar("Length: ${Fmt.hours(Scores.sleepHours(n))} of ${Fmt.one(t.hours).removeSuffix(".0")} h", len?.coerceAtMost(1.0), C.Sleep,
                        if (len != null && len >= 1.0) "Target met" else "")
                    GoalBar("Bedtime: asleep ${Fmt.clock(n.bedMin)} (target ${Fmt.clock(t.bedMin)})", Scores.bedtimePct(n, t), C.Sleep,
                        when { late == null -> "No bedtime recorded"; late < -15 -> "${Fmt.mins(-late)} early"; late <= 15 -> "On time"; else -> "${Fmt.mins(late)} late" })
                    Text("The score: 60% length, 40% going to bed and getting up on time.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                }
            }
        }
        item {
            VCard {
                Text("Sleep score, last 4 weeks", style = MaterialTheme.typography.titleMedium, color = C.Text)
                ScoreBars(
                    last28.mapNotNull { n -> Scores.sleepScore(n, t)?.let { n.date to it } },
                    detail = { day ->
                        last28.firstOrNull { it.date == day }?.let {
                            "${Fmt.clock(it.bedMin)} → ${Fmt.clock(it.wakeMin)} · ${Fmt.hours(Scores.sleepHours(it))}"
                        } ?: ""
                    },
                )
                Text("Dashed line: 80, a good night. 60% of the score is hours, 40% is going to bed and getting up on time.",
                    style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
        }
        item { SectionTitle("Nights") }
        if (nights.isEmpty()) item { Empty("No nights yet. Tap + to log last night, or connect Health Connect to import from your watch.") }
        items(nights.reversed(), key = { it.id }) { n ->
            val score = Scores.sleepScore(n, t)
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
