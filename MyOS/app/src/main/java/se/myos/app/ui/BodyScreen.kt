package se.myos.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.data.WeighIn
import se.myos.app.logic.Fmt
import se.myos.app.logic.Scores
import java.time.LocalDate

private enum class Range(val label: String) { WEEKS4("4 weeks"), GOAL("Whole goal"), ALL("All") }

private enum class Line(val label: String, val color: Color) {
    // One colour plus neutrals: weight in lime, the others in white and greys.
    WEIGHT("Weight", C.Weight), LEAN("Lean mass", C.N1), MUSCLE("Muscle", C.Muscle), FAT("Fat mass", C.N2), PLAN("Plan", C.Weight)
}

@Composable
fun BodySection(vm: AppViewModel) {
    val d = vm.data
    val g = d.bodyGoal ?: run { NoBodyGoal(vm); return }
    var range by remember { mutableStateOf(Range.GOAL) }
    var shown by remember { mutableStateOf(Line.values().toSet()) }
    var editing by remember { mutableStateOf<WeighIn?>(null) }
    var adding by remember { mutableStateOf(false) }

    val list = d.weighIns.sortedBy { it.date }
    val first = list.firstOrNull { it.weight != null }
    val last = list.lastOrNull { it.weight != null }
    val today = LocalDate.now()
    val (from, to) = when (range) {
        Range.WEEKS4 -> today.minusDays(28) to today
        Range.GOAL -> g.startDate to maxOf(g.endDate, today)
        Range.ALL -> (list.firstOrNull()?.date ?: g.startDate).let { minOf(it, g.startDate) } to maxOf(g.endDate, today)
    }

    val series = buildList {
        fun pts(f: (WeighIn) -> Double?) = list.mapNotNull { w -> f(w)?.let { w.date to it } }
        if (Line.WEIGHT in shown) add(ChartSeries("Weight", Line.WEIGHT.color, pts { it.weight }))
        if (Line.LEAN in shown) add(ChartSeries("Lean", Line.LEAN.color, pts { it.leanMass }))
        if (Line.MUSCLE in shown) add(ChartSeries("Muscle", Line.MUSCLE.color, pts { it.muscle }))
        if (Line.FAT in shown) add(ChartSeries("Fat mass", Line.FAT.color, pts { it.fatMass }))
        if (Line.PLAN in shown) {
            val plan = (listOf(g.startDate to g.startWeight) + g.checkpoints.map { it.date to it.weight } + listOf(g.endDate to g.goalWeight))
                .sortedBy { it.first }.distinctBy { it.first }
            add(ChartSeries("Plan", C.Weight, plan, dashed = true))
        }
    }
    val refs = buildList {
        if (Line.WEIGHT in shown) add(RefLine(g.goalWeight, "Goal ${Fmt.one(g.goalWeight)} kg", C.Weight.copy(alpha = 0.8f)))
        if (Line.FAT in shown && g.mode == se.myos.app.data.BodyMode.COMPOSITION) add(RefLine(g.goalWeight * g.goalBodyFat / 100.0, "Fat goal ${Fmt.one(g.goalWeight * g.goalBodyFat / 100.0)} kg", Line.FAT.color.copy(alpha = 0.8f)))
        if (Line.MUSCLE in shown && g.mode == se.myos.app.data.BodyMode.COMPOSITION) {
            if (g.goalMuscle != null) add(RefLine(g.goalMuscle, "Muscle goal ${Fmt.one(g.goalMuscle)} kg", Line.MUSCLE.color.copy(alpha = 0.7f)))
            else if (g.muscleFloor > 0) add(RefLine(g.muscleFloor, "Keep ≥ ${Fmt.one(g.muscleFloor)} kg", Line.MUSCLE.color.copy(alpha = 0.7f)))
        }
    }

    ScreenList {
        item {
            PageMeta(g.name) {
                IconButton(onClick = { vm.push(se.myos.app.Route.BodyGoalEdit) }) { Icon(Icons.Outlined.Flag, "Edit body goal", tint = C.Text2) }
                IconButton(onClick = { adding = true }) { Icon(Icons.Outlined.Add, "Add weigh-in", tint = C.Text) }
            }
        }
        item {
            val lastBf = list.lastOrNull { it.bodyFat != null }
            val firstBf = list.firstOrNull { it.bodyFat != null }
            val lastM = list.lastOrNull { it.muscle != null }
            val firstM = list.firstOrNull { it.muscle != null }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile("Weight", "${Fmt.one(last?.weight)} kg", Fmt.signed(diff(last?.weight, first?.weight), " kg"), C.Weight)
                Tile("Body fat", "${Fmt.one(lastBf?.bodyFat)}%", Fmt.signed(diff(lastBf?.bodyFat, firstBf?.bodyFat), " pts"), C.Fat)
                Tile("Muscle", "${Fmt.one(lastM?.muscle)} kg", Fmt.signed(diff(lastM?.muscle, firstM?.muscle), " kg"), C.Muscle)
            }
        }
        item { PlanCard(vm, g) }
        // The plan engine, shown: finish date at this week's training, moved or extra sessions, and the burn behind the calories.
        val routines = vm.training?.routines ?: emptyList()
        val notes = se.myos.app.logic.Insights.notes(d, routines, vm.workoutLog).filter { it.id != "burn" }
        if (notes.isNotEmpty()) item { CoachNotes(notes, max = 3, title = "What the plan sees") }
        se.myos.app.logic.Insights.burn(d, routines)?.let { b -> item { BurnCard(b) } }
        item {
            VCard {
                // Title with the plan line as its own toggle, so the metric filters fit as a 4-column grid.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Everything on one graph", style = MaterialTheme.typography.titleMedium, color = C.Text, modifier = Modifier.weight(1f))
                    val planOn = Line.PLAN in shown
                    GridPill("Plan line", planOn, C.Weight, Modifier) { shown = if (planOn) shown - Line.PLAN else shown + Line.PLAN }
                }
                PillGrid(Range.values().toList(), { it.label }, { range == it }, { C.Weight }) { range = it }
                LineChart(series, from, to, refs = refs, valueLabel = { "${Fmt.one(it)} kg" })
                PillGrid(Line.values().filter { it != Line.PLAN }, { it.label }, { it in shown }, { it.color }) { l ->
                    shown = if (l in shown) shown - l else shown + l
                }
                Text("Tap or slide along the graph to read a day. Dashed: the plan to ${Fmt.date(g.endDate)} and the goal lines.",
                    style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
        }
        item { SectionTitle("Weigh-ins") }
        if (list.isEmpty()) item { Empty("No weigh-ins yet. Tap + or connect Health Connect.") }
        items(list.reversed(), key = { it.id }) { w -> WeighInCard(w, vm) { editing = w } }
    }

    if (adding) WeighInDialog(null, g, { vm.saveWeighIn(it); adding = false }, null) { adding = false }
    editing?.let { w ->
        WeighInDialog(w, g, { vm.saveWeighIn(it); editing = null }, { vm.deleteWeighIn(w.id); editing = null }) { editing = null }
    }
}

/** The generated plan: pace, deadline and each checkpoint, with how the nearest weigh-in compares. */
@Composable
private fun PlanCard(vm: AppViewModel, g: se.myos.app.data.BodyGoal) {
    val today = LocalDate.now()
    val trend = Scores.trendWeight(vm.data.weighIns)
    val behind = se.myos.app.logic.BodyPlan.behind(g, trend)
    VCard(accent = C.Weight, onClick = { vm.push(se.myos.app.Route.BodyGoalEdit) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${g.name} · ${g.pace.label} pace", style = MaterialTheme.typography.titleMedium, color = C.Text)
                Text("${countdown(g.endDate) ?: ""} · ${Fmt.signed(Scores.weeklyTarget(g), " kg")}/week", style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
            when {
                behind == null -> {}
                behind <= 0.3 -> Pill("On track", C.Good)
                behind <= 1.0 -> Pill("${Fmt.one(behind)} kg behind", C.Ok)
                else -> Pill("${Fmt.one(behind)} kg behind", C.Bad)
            }
        }
        vm.currentPlan()?.let { r ->
            val diff = java.time.temporal.ChronoUnit.WEEKS.between(g.endDate, r.endDate)
            val t = vm.trainingWeek()
            Text(
                "With ${t.days} training days and ${se.myos.app.logic.Nutrition.kcal(r.kcal.toDouble())} calories a day, you finish about ${Fmt.date(r.endDate)}" + when {
                    diff <= -1 -> " (${-diff} weeks early)"
                    diff >= 1 -> " ($diff weeks later than planned)"
                    else -> ", on schedule"
                } + ".",
                style = MaterialTheme.typography.bodySmall, color = if (diff >= 2) C.Ok else C.Text2,
            )
        }
        g.checkpoints.forEach { c ->
            val past = !c.date.isAfter(today)
            val near = vm.data.weighIns.filter { it.weight != null && !it.date.isAfter(c.date) && !it.date.isBefore(c.date.minusDays(3)) }.maxByOrNull { it.date }
            val hit = near?.weight?.let { w -> if (c.weight <= g.startWeight) w <= c.weight + 0.3 else w >= c.weight - 0.3 }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(
                    when { !past -> SolidColor(C.Surface3); hit == true -> grad(C.Good); else -> grad(C.Bad) }))
                Spacer(Modifier.width(10.dp))
                Text(Fmt.date(c.date), style = MaterialTheme.typography.bodyMedium, color = if (past) C.Text else C.Text2, modifier = Modifier.width(84.dp))
                Text(
                    if (g.mode == se.myos.app.data.BodyMode.WEIGHT) "${Fmt.one(c.weight)} kg"
                    else listOfNotNull(c.bodyFat?.let { "${Fmt.one(it)}%" }, c.muscle?.let { "${Fmt.one(it)} kg muscle" }, "≈${Fmt.one(c.weight)} kg").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = C.Text2, modifier = Modifier.weight(1f),
                )
                if (past && near != null) Text("${Fmt.one(near.weight)}", style = MaterialTheme.typography.labelMedium, color = if (hit == true) C.Good else C.Bad)
            }
        }
        Text("Checkpoints are planned from your target and pace. Tap to re-plan.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
    }
}

private fun diff(a: Double?, b: Double?): Double? = if (a != null && b != null) a - b else null

@Composable
private fun WeighInCard(w: WeighIn, vm: AppViewModel, onClick: () -> Unit) {
    val g = vm.data.bodyGoal ?: return
    val b = Scores.bars(w, g)
    VCard(accent = scoreColor(b.overall), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Fmt.weekday(w.date), style = MaterialTheme.typography.titleMedium, color = C.Text)
                Text(
                    listOfNotNull(
                        w.weight?.let { "${Fmt.one(it)} kg" },
                        w.bodyFat?.let { "${Fmt.one(it)}%" },
                        w.muscle?.let { "${Fmt.one(it)} kg muscle" },
                        w.waist?.let { "${Fmt.one(it)} cm waist" },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = C.Text2,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Fmt.pct(b.overall), style = MaterialTheme.typography.titleLarge, color = C.Text)
                Text("to goal", style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
        }
        if (g.mode == se.myos.app.data.BodyMode.WEIGHT) {
            GoalBar("Weight", b.weight, C.Weight, "${Fmt.one(w.weight)} → ${Fmt.one(g.goalWeight)} kg")
        } else {
            val bulk = g.goalMuscle != null

            GoalBar(if (bulk && g.aim != se.myos.app.data.Aim.RECOMP) "Body fat cap" else "Body fat", b.bodyFat, C.Fat, "${Fmt.one(w.bodyFat)} → ${Fmt.one(g.goalBodyFat)}%" +
                (w.fatMass?.let { " · fat ${Fmt.one(it)} kg, lean ${Fmt.one(w.leanMass)} kg" } ?: ""))
            val mm = muscleMonitor(w, g)
            MonitorRow("Muscle · monitoring", mm.first, mm.second, C.Muscle)
            Text("Weight ${Fmt.one(w.weight)} kg, heading to about ${Fmt.one(g.goalWeight)} kg as a result", style = MaterialTheme.typography.bodySmall, color = C.Text3)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            if (w.fromHealth) Pill("Health Connect", C.Text2)
            if (w.note.isNotBlank()) Text(w.note, style = MaterialTheme.typography.bodySmall, color = C.Text3)
        }
    }
}


/** Body section before a body goal exists: weigh-ins only, and a prompt to set a goal. */
@Composable
private fun NoBodyGoal(vm: AppViewModel) {
    var adding by remember { mutableStateOf(false) }
    val list = vm.data.weighIns.sortedByDescending { it.date }
    ScreenList {
        item {
            PageMeta("Weigh-ins") {
                IconButton(onClick = { adding = true }) { Icon(Icons.Outlined.Add, "Add weigh-in", tint = C.Text) }
            }
        }
        item {
            Empty("Set a body goal (a cut, a bulk or maintenance) to get goal bars, a planned path and checkpoints.", "Set a body goal") {
                vm.push(se.myos.app.Route.BodyGoalEdit)
            }
        }
        if (list.size >= 2) item {
            VCard {
                LineChart(
                    listOf(ChartSeries("Weight", Line.WEIGHT.color, list.mapNotNull { w -> w.weight?.let { w.date to it } })),
                    list.last().date, LocalDate.now(), valueLabel = { "${Fmt.one(it)} kg" },
                )
            }
        }
        items(list, key = { it.id }) { w ->
            VCard {
                Text(Fmt.weekday(w.date), style = MaterialTheme.typography.titleSmall, color = C.Text)
                Text(listOfNotNull(w.weight?.let { "${Fmt.one(it)} kg" }, w.bodyFat?.let { "${Fmt.one(it)}%" }, w.muscle?.let { "${Fmt.one(it)} kg muscle" }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = C.Text2)
            }
        }
    }
    if (adding) WeighInDialog(null, null, { vm.saveWeighIn(it); adding = false }, null) { adding = false }
}
