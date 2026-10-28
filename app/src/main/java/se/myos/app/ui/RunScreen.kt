package se.myos.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.data.Run
import se.myos.app.logic.Fmt
import se.myos.app.logic.RunPlan
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthName = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)

@Composable
fun RunSection(vm: AppViewModel) {
    val d = vm.data
    var editing by remember { mutableStateOf<Run?>(null) }
    var adding by remember { mutableStateOf(false) }
    var chartTen by remember { mutableStateOf(false) }
    val now = YearMonth.now()
    val goal = d.runGoal ?: run { NoRunGoal(vm); return }
    val plan = RunPlan.months(goal)
    val month = RunPlan.forMonth(goal, now)
    val runs = d.runs.sortedBy { it.date }

    fun best(k: RunPlan.Kind) = runs.filter { RunPlan.kind(it) == k }.minOfOrNull { RunPlan.normalised(it) }

    ScreenList {
        item {
            val runDays = java.time.DayOfWeek.values().filter { d.settings.schedule[it]?.run == true }
            PageMeta((if (runDays.isEmpty()) "No run days scheduled" else runDays.joinToString(", ") { Fmt.dayName(it).take(3) }) + " · goal by ${Fmt.dateLong(goal.targetDate)}") {
                IconButton(onClick = { vm.push(se.myos.app.Route.RunGoalEdit) }) { Icon(Icons.Outlined.Flag, "Edit running goal", tint = C.Text2) }
                IconButton(onClick = { adding = true }) { Icon(Icons.Outlined.Add, "Log run", tint = C.Text) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile("5k best", Fmt.duration(best(RunPlan.Kind.FIVE)), "goal ${Fmt.duration(goal.goal5k)}", C.Run)
                Tile("10k best", Fmt.duration(best(RunPlan.Kind.TEN)), "goal ${Fmt.duration(goal.goal10k)}", C.Run)
                Tile("Half best", Fmt.duration(best(RunPlan.Kind.HALF)), "21.1 km", C.Run)
            }
        }
        item {
            VCard(accent = C.Run) {
                Text("${monthName.format(now)}: ${month.mix}", style = MaterialTheme.typography.titleMedium, color = C.Text)
                Text(
                    "5k ${Fmt.duration(month.fiveK)} (${Fmt.one(RunPlan.kmh(5.0, month.fiveK))} km/h) · " +
                        "10k ${Fmt.duration(month.tenK)} (${Fmt.one(RunPlan.kmh(10.0, month.tenK))} km/h)",
                    style = MaterialTheme.typography.bodyMedium, color = C.Text2,
                )
                Text(
                    "One 5k a month is the all-out test. Other runs are steady, 20-30 s/km slower than test pace. 10ks at even pace.",
                    style = MaterialTheme.typography.bodySmall, color = C.Text3,
                )
            }
        }
        item {
            val kind = if (chartTen) RunPlan.Kind.TEN else RunPlan.Kind.FIVE
            val pts = runs.filter { RunPlan.kind(it) == kind }.map { it.date to RunPlan.normalised(it) / 60.0 }
            val target = plan.flatMap { m ->
                val v = (if (chartTen) m.tenK else m.fiveK) / 60.0
                listOf(m.month.atDay(1) to v, m.month.atEndOfMonth() to v)
            }
            VCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Times vs plan", style = MaterialTheme.typography.titleMedium, color = C.Text, modifier = Modifier.weight(1f))
                    listOf(false to "5k", true to "10k").forEach { (ten, label) ->
                        FilterChip(
                            selected = chartTen == ten, onClick = { chartTen = ten }, label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Run.copy(alpha = 0.2f), selectedLabelColor = C.Run),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
                LineChart(
                    listOf(ChartSeries("Target", C.Run, target, dashed = true), ChartSeries(kind.label, C.Run, pts)),
                    from = plan.first().month.atDay(1),
                    to = goal.targetDate,
                    refs = listOf(RefLine((if (chartTen) goal.goal10k else goal.goal5k) / 60.0, "Goal", C.Run.copy(alpha = 0.8f))),
                    height = 220.dp,
                    yLabel = { "${it.toInt()}:00" },
                    valueLabel = { Fmt.duration((it * 60).toInt()) },
                )
                Text("Lower is faster. Times are scaled to exactly 5 or 10 km.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
        }
        item { SectionTitle("Runs") }
        if (runs.isEmpty()) item { Empty("No runs yet. Start with a 5k test so the plan has a baseline.") }
        items(runs.reversed(), key = { it.id }) { r ->
            val tgt = RunPlan.target(r, goal)
            val norm = RunPlan.normalised(r)
            val delta = tgt?.let { norm - it }
            VCard(accent = if (delta == null) C.Run else if (delta <= 0) C.Good else C.Ok, onClick = { editing = r }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${RunPlan.kind(r).let { if (it == RunPlan.Kind.OTHER) Fmt.one(r.km) + " km" else it.label }} · ${Fmt.weekday(r.date)}",
                            style = MaterialTheme.typography.titleMedium, color = C.Text)
                        Text("${Fmt.pace(r.km, r.seconds)} · ${Fmt.one(RunPlan.kmh(r.km, r.seconds))} km/h" + (if (r.test) " · test" else ""),
                            style = MaterialTheme.typography.bodySmall, color = C.Text2)
                    }
                    Text(Fmt.duration(r.seconds), style = MaterialTheme.typography.headlineSmall, color = C.Text)
                }
                if (delta != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Target ${Fmt.duration(tgt)}", style = MaterialTheme.typography.bodySmall, color = C.Text3, modifier = Modifier.weight(1f))
                        if (delta <= 0) Pill("${Fmt.duration(-delta)} ahead", C.Good) else Pill("${Fmt.duration(delta)} behind", C.Ok)
                    }
                }
            }
        }
        item { SectionTitle("The plan") }
        item {
            VCard {
                plan.forEach { m ->
                    val current = m.month == now
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(if (current) C.Run.copy(alpha = 0.12f) else C.Surface)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(monthName.format(m.month).take(3), color = if (current) C.Run else C.Text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(44.dp))
                        Text(m.mix, color = C.Text2, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(Fmt.duration(m.fiveK), color = C.Text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(52.dp))
                        Text(Fmt.duration(m.tenK), color = C.Text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(52.dp))
                    }
                }
            }
        }
    }

    if (adding) RunDialog(null, goal, { vm.saveRun(it); adding = false }, null) { adding = false }
    editing?.let { r -> RunDialog(r, goal, { vm.saveRun(it); editing = null }, { vm.deleteRun(r.id); editing = null }) { editing = null } }
}


@Composable
private fun NoRunGoal(vm: AppViewModel) {
    var adding by remember { mutableStateOf(false) }
    ScreenList {
        item { PageMeta("") { IconButton(onClick = { adding = true }) { Icon(Icons.Outlined.Add, "Log run", tint = C.Text) } } }
        item { Empty("Set a running goal (your current and target 5k and 10k times, and a date) and you'll get a month-by-month plan.", "Set a running goal") { vm.push(se.myos.app.Route.RunGoalEdit) } }
        items(vm.data.runs.sortedByDescending { it.date }, key = { it.id }) { r ->
            VCard {
                Text("${Fmt.one(r.km)} km · ${Fmt.weekday(r.date)}", style = MaterialTheme.typography.titleSmall, color = C.Text)
                Text("${Fmt.duration(r.seconds)} · ${Fmt.pace(r.km, r.seconds)}", style = MaterialTheme.typography.bodySmall, color = C.Text2)
            }
        }
    }
    if (adding) RunDialog(null, null, { vm.saveRun(it); adding = false }, null) { adding = false }
}
