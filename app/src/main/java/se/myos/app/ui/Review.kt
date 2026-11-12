package se.myos.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.Route
import se.myos.app.logic.Daily
import se.myos.app.logic.Fmt
import se.myos.app.logic.Week
import se.myos.app.logic.WeekSummary
import java.time.LocalDate

// =============================================================================================
// Review tab: this week at a glance, and past daily reviews
// =============================================================================================

@Composable
fun ReviewTab(vm: AppViewModel) {
    val d = vm.data
    val today = LocalDate.now()
    var weekOf by remember { mutableStateOf(today) }
    val start = Week.start(weekOf)
    val w = WeekSummary.of(d, weekOf, vm.workoutDays)
    val routineName: (String?) -> String? = { id -> vm.training?.routines?.firstOrNull { it.id == id }?.name }
    val h = LocalHaptics.current

    // Planned sessions vs done, from the schedule.
    val days = (0..6).map { start.plusDays(it.toLong()) }
    val wk = se.myos.app.logic.WeekPlan.of(d, weekOf, vm.workoutLog, today)
    val runDays = days.filter { Daily.plan(d, it).run }
    // Moved sessions count: a chest day done on Tuesday fills Monday's chest day.
    val planned = wk.planned + runDays.size
    val done = wk.done + runDays.count { dd -> d.runs.any { it.date == dd } }
    val goalRates = days.filter { !it.isAfter(today) }.mapNotNull { Daily.score(Daily.items(d, it, vm.workoutDays, vm.workoutLog, routineName)) }
    val screen = days.mapNotNull { dd -> d.screenDays.firstOrNull { it.date == dd }?.minutes?.takeIf { it > 0 } }

    val s = d.settings
    val coach = remember(d, vm.workoutLog, weekOf) {
        if (se.myos.app.logic.Modules.level(s) == 3 && Week.start(weekOf) == Week.start(today)) se.myos.app.logic.Insights.notes(d, vm.training?.routines ?: emptyList(), vm.workoutLog) else emptyList()
    }

    Column(Modifier.fillMaxSize()) {
        HeaderBar { TabHeader(vm, "Review", Week.label(start)) }
        ScreenList {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.clip(RoundedCornerShape(10.dp)).clickable { h.tick(); weekOf = weekOf.minusWeeks(1) }.padding(end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(Ic.Prev, null, tint = C.Accent, modifier = Modifier.size(18.dp))
                        Text("Previous", style = MaterialTheme.typography.labelLarge, color = C.Accent)
                    }
                    Spacer(Modifier.weight(1f))
                    if (Week.start(weekOf) != Week.start(today))
                        Row(Modifier.clip(RoundedCornerShape(10.dp)).clickable { h.tick(); weekOf = weekOf.plusWeeks(1) }.padding(start = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Next", style = MaterialTheme.typography.labelLarge, color = C.Accent)
                            androidx.compose.material3.Icon(Ic.Next, null, tint = C.Accent, modifier = Modifier.size(18.dp))
                        }
                }
            }
            // Banner: only the halves you use (sessions need training/running, the goal rate needs habits).
            val sched = se.myos.app.logic.Modules.hasSchedule(s)
            if (sched || s.showHabits) item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(grad(C.Accent)).padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (sched) Column(Modifier.weight(1f)) {
                        Text("Sessions", style = MaterialTheme.typography.labelSmall, color = C.OnAccent.copy(alpha = 0.8f))
                        Text("$done of $planned", style = MaterialTheme.typography.headlineMedium, color = C.OnAccent)
                        Text("planned sessions done", style = MaterialTheme.typography.bodySmall, color = C.OnAccent.copy(alpha = 0.85f))
                    }
                    if (s.showHabits) Column(if (sched) Modifier else Modifier.weight(1f), horizontalAlignment = if (sched) Alignment.End else Alignment.Start) {
                        Text("Daily habits", style = MaterialTheme.typography.labelSmall, color = C.OnAccent.copy(alpha = 0.8f))
                        Text(Fmt.pct(goalRates.takeIf { it.isNotEmpty() }?.average()), style = MaterialTheme.typography.headlineMedium, color = C.OnAccent)
                        Text("hit on average", style = MaterialTheme.typography.bodySmall, color = C.OnAccent.copy(alpha = 0.85f))
                    }
                }
            }
            // Metric tiles for the modules you use, three to a row, all the same height.
            val tiles = buildList<Triple<String, Pair<String, String>, Color>> {
                if (s.showBody) add(Triple("Weight", Fmt.signed(w.weightChange, " kg") to (w.avgWeight?.let { "avg ${Fmt.one(it)} kg" } ?: "no weigh-ins"), C.Weight))
                if (s.showSleep) add(Triple("Sleep", (w.avgSleepScore?.toString() ?: "—") to (w.avgSleepHours?.let { "${Fmt.one(it)} h avg" } ?: "no nights"), C.Sleep))
                if (s.showScreen) add(Triple("Screen", (screen.takeIf { it.isNotEmpty() }?.let { Fmt.mins(it.average().toInt()) } ?: "—") to "a day", C.Screen))
                if (s.showTraining) add(Triple("Workouts", "${w.workouts}" to "this week", C.Muscle))
                if (s.showRunning) add(Triple("Runs", "${w.runs.size}" to (w.runs.sumOf { it.km }.takeIf { it > 0 }?.let { "${Fmt.one(it)} km" } ?: "none"), C.Run))
                if (se.myos.app.logic.Modules.hasNightReview(s)) add(Triple("Reviews", "${days.count { dd -> vm.dayLog(dd).reviewed }}" to "of ${days.count { !it.isAfter(today) }} days", C.Accent))
                if (s.showFood) {
                    val avg = se.myos.app.logic.Nutrition.average(d, days)
                    val t = d.nutrition
                    val onTarget = days.count { dd -> val k = se.myos.app.logic.Nutrition.day(d, dd).kcal; k > 0 && k <= t.kcal * 1.05 && k >= t.kcal * 0.85 }
                    val logged = days.count { dd -> !dd.isAfter(today) && se.myos.app.logic.Nutrition.day(d, dd).kcal > 0 }
                    // Short labels: the label says it's an average, the sub-line is only the target, so nothing gets cut off.
                    add(Triple("Avg cal", (avg?.let { se.myos.app.logic.Nutrition.kcal(it.kcal) } ?: "—") to "of ${se.myos.app.logic.Nutrition.kcal(t.kcal.toDouble())}", C.Food))
                    add(Triple("Avg protein", (avg?.let { "${it.protein.toInt()} g" } ?: "—") to "of ${t.protein} g", C.Protein))
                    add(Triple("On target", "$onTarget" to "of $logged logged days", C.Food))
                }
            }
            tiles.chunked(3).forEachIndexed { i, row ->
                item(key = "tiles-$i") {
                    TileRow {
                        row.forEach { (label, v, c) -> Tile(label, v.first, v.second, c) }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            if (s.showHabits) item { WeekDots(vm, days, routineName) }
            if (s.showBody && w.behindBy != null) item {
                val b = w.behindBy!!
                VCard(accent = if (b <= 0.3) C.Good else if (b <= 1.0) C.Ok else C.Bad) {
                    Text(if (b <= 0.3) "Body goal on track" else "${Fmt.one(b)} kg behind the plan", style = MaterialTheme.typography.titleSmall, color = C.Text)
                    Text("Trend ${Fmt.one(w.trendWeight)} kg vs planned ${Fmt.one(w.plannedWeight)} kg this week.", style = MaterialTheme.typography.bodySmall, color = C.Text2)
                }
            }
            if (coach.isNotEmpty()) item { CoachNotes(coach, max = 4, title = "Coach notes this week") }

            if (se.myos.app.logic.Modules.hasNightReview(s)) item { SectionTitle("Daily reviews") }
            val logs = d.days.filter { it.reviewed }.sortedByDescending { it.date }.take(30)
            if (logs.isEmpty() && se.myos.app.logic.Modules.hasNightReview(s)) item { Empty("No daily reviews yet. The night reminder opens one.", "Review today") { vm.push(Route.DailyReview(today)) } }
            items(logs, key = { it.date.toString() }) { x ->
                VCard(onClick = { vm.push(Route.DailyReview(x.date)) }, padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(relDay(x.date, today), style = MaterialTheme.typography.titleSmall, color = C.Text)
                            if (x.note.isNotBlank()) Text(x.note, style = MaterialTheme.typography.bodySmall, color = C.Text2, maxLines = 2)
                        }
                        if (x.energy > 0) Pill("Energy ${x.energy}/5", C.Ok)
                        Spacer(Modifier.width(6.dp))
                        if (x.mood > 0) Pill("Mood ${x.mood}/5", C.Accent)
                    }
                }
            }
        }
    }
}

/** One row per day of the week: goal share as a dot, reviewed or not. */
@Composable
private fun WeekDots(vm: AppViewModel, days: List<LocalDate>, routineName: (String?) -> String?) {
    val today = LocalDate.now()
    VCard {
        Text("Daily habits, day by day", style = MaterialTheme.typography.titleSmall, color = C.Text)
        Text("Each circle is the % of that day's habits you ticked. A green tick under it means you did the night review. Tap a day to open it.",
            style = MaterialTheme.typography.bodySmall, color = C.Text3)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEach { dd ->
                val sc = if (dd.isAfter(today)) null else Daily.score(Daily.items(vm.data, dd, vm.workoutDays, vm.workoutLog, routineName))
                val col = when {
                    sc == null -> C.Surface3
                    sc >= 0.8 -> C.Good
                    sc >= 0.5 -> C.Ok
                    else -> C.Bad
                }
                Column(Modifier.weight(1f).clickable(enabled = !dd.isAfter(today)) { vm.push(Route.DailyReview(dd)) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(if (sc == null) SolidColor(col) else grad(col)), contentAlignment = Alignment.Center) {
                        if (sc != null) Text("${(sc * 100).toInt()}", style = MaterialTheme.typography.labelSmall, color = C.OnAccent)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(Fmt.weekday(dd).take(2), style = MaterialTheme.typography.labelSmall, color = C.Text3)
                    if (vm.dayLog(dd).reviewed) androidx.compose.material3.Icon(Ic.Check, "Reviewed", tint = C.Good, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

// =============================================================================================
// Daily review (the night reminder opens this)
// =============================================================================================

@Composable
fun DailyReviewScreen(vm: AppViewModel, date: LocalDate) {
    // Built to be done in ~20 seconds: one tap for how the day went, tick any habits, read the auto summary, Done.
    // Energy, a note and the trend charts are there under "More" for the nights you want them.
    val d = vm.data
    val s = d.settings
    val log = vm.dayLog(date)
    val h = LocalHaptics.current
    val routineName: (String?) -> String? = { id -> vm.training?.routines?.firstOrNull { it.id == id }?.name }
    val goals = if (s.showHabits) Daily.items(d, date, vm.workoutDays, vm.workoutLog, routineName) else emptyList()
    var energy by remember(date) { mutableIntStateOf(log.energy) }
    var mood by remember(date) { mutableIntStateOf(log.mood) }
    var note by remember(date) { mutableStateOf(log.note) }
    var more by remember(date) { mutableStateOf(log.note.isNotBlank() || log.energy > 0) }
    val tomorrow = date.plusDays(1)
    val tp = Daily.plan(d, tomorrow)

    Column(Modifier.fillMaxSize()) {
        TopBar("Daily review", onBack = { vm.pop() }, subtitle = relDay(date))
        ScreenList(Modifier.weight(1f), bottom = 16.dp) {
            item {
                VCard(accent = C.Sleep) {
                    Text("How did today go?", style = MaterialTheme.typography.titleMedium, color = C.Text)
                    Faces(mood) { h.tick(); mood = if (mood == it) 0 else it }
                }
            }
            if (goals.isNotEmpty()) {
                item { SectionTitle("Habits · ${goals.count { it.done }} of ${goals.size}") }
                items(goals, key = { it.goal.id }) { DailyRow(vm, it, date) }
            }
            item { DaySummary(vm, date) }
            item {
                VCard {
                    Text("Tomorrow", style = MaterialTheme.typography.titleSmall, color = C.Text)
                    val parts = listOfNotNull(
                        if (tp.train && s.showTraining) (routineName(tp.routineId) ?: "Workout") else null,
                        if (tp.run && s.showRunning) "Run" else null,
                    )
                    if (se.myos.app.logic.Modules.hasSchedule(s)) Text(if (parts.isEmpty()) "Rest day." else parts.joinToString(" + "), style = MaterialTheme.typography.bodyMedium, color = C.Text2)
                    if (s.showFood) Text("Eat ${se.myos.app.logic.Nutrition.kcal(d.nutrition.kcal.toDouble())} cal · ${d.nutrition.protein} g protein.",
                        style = MaterialTheme.typography.bodyMedium, color = C.Text2)
                    if (s.showSleep) Text("In bed by ${Fmt.clock(d.sleepTarget.bedMin)} for ${Fmt.one(d.sleepTarget.hours)} h before ${Fmt.clock(d.sleepTarget.wakeMin)}.",
                        style = MaterialTheme.typography.bodySmall, color = C.Text3)
                }
            }
            item {
                Text(if (more) "Less" else "More: energy, a note and the trend", style = MaterialTheme.typography.labelLarge, color = C.Accent,
                    modifier = Modifier.clickable { h.tick(); more = !more }.padding(vertical = 6.dp))
            }
            if (more) {
                item {
                    VCard {
                        FormLabel("Energy")
                        Scale(energy, C.Ok) { h.tick(); energy = it }
                        Field("Note", note, { note = it }, singleLine = false, minLines = 2, placeholder = "What went well, what got in the way")
                    }
                }
                if ((d.bodyGoal != null && s.showBody) || s.showFood) item { Trajectory(vm, date) }
            }
        }
        // Always on screen, so finishing never needs a scroll.
        Box(Modifier.fillMaxWidth().background(C.Bg).padding(horizontal = 16.dp, vertical = 10.dp).navigationBarsPadding()) {
            PrimaryButton(if (log.reviewed) "Update review" else "Done for today", Modifier.fillMaxWidth(), color = C.Sleep) {
                h.heavy(); vm.saveReview(date, energy, mood, note.trim()); vm.pop(); vm.message = "Day reviewed. Sleep well."
            }
        }
    }
}

/** Five faces, one tap. Stored as mood 1-5. */
@Composable
private fun Faces(value: Int, onPick: (Int) -> Unit) {
    val faces = listOf(Ic.Face1 to "Rough", Ic.Face2 to "Meh", Ic.Face3 to "OK", Ic.Face4 to "Good", Ic.Face5 to "Great")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        faces.forEachIndexed { i, (f, l) ->
            val n = i + 1
            val on = value == n
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(if (on) C.Sleep.copy(alpha = 0.28f) else C.Surface2)
                    .border(1.dp, if (on) C.Sleep else C.Outline, RoundedCornerShape(14.dp))
                    .clickable { onPick(n) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                androidx.compose.material3.Icon(f, l, tint = if (on) lerpColor(C.Sleep, Color.White, 0.3f) else C.Text2, modifier = Modifier.size(26.dp))
                Text(l, style = MaterialTheme.typography.labelSmall, color = if (on) C.Text else C.Text3, maxLines = 1)
            }
        }
    }
}

/** Today in numbers, filled in from what you logged. Nothing to type. Only the modules you use. */
@Composable
private fun DaySummary(vm: AppViewModel, date: LocalDate) {
    val d = vm.data
    val s = d.settings
    val rows = buildList<Triple<String, String, Color>> {
        if (s.showFood) {
            val t = se.myos.app.logic.Nutrition.day(d, date)
            val k = d.nutrition.kcal
            add(Triple("Calories", if (t.kcal <= 0) "nothing logged" else "${se.myos.app.logic.Nutrition.kcal(t.kcal)} of ${se.myos.app.logic.Nutrition.kcal(k.toDouble())}" +
                when { t.kcal > k * 1.05 -> " · over"; t.kcal >= k * 0.85 -> " · on target"; else -> "" }, C.Food))
            add(Triple("Protein", "${t.protein.toInt()} of ${d.nutrition.protein} g", C.Protein))
        }
        if (s.showTraining) {
            val wk = se.myos.app.logic.WeekPlan.of(d, date, vm.workoutLog)
            val did = vm.workoutLog.any { it.date == date }
            val slot = wk.slot(date)
            add(Triple("Workout", when {
                did -> "done"
                slot != null && slot.state == se.myos.app.logic.WeekPlan.State.MOVED -> "done on ${Fmt.weekday(slot.doneOn!!)}"
                slot != null -> "not done"
                else -> "rest day"
            }, C.Muscle))
        }
        if (s.showRunning && Daily.plan(d, date).run) add(Triple("Run", d.runs.firstOrNull { it.date == date }?.let { "${Fmt.one(it.km)} km" } ?: "not logged", C.Run))
        if (s.showSleep) d.sleep.firstOrNull { it.date == date }?.let { n ->
            add(Triple("Last night", "${Fmt.hours(se.myos.app.logic.Scores.sleepHours(n))} · score ${se.myos.app.logic.Scores.sleepScore(n, d.sleepTarget, d.sleep) ?: "—"}", C.Sleep))
        }
        if (s.showScreen) d.screenDays.firstOrNull { it.date == date }?.let { sd ->
            add(Triple("Screen time", "${Fmt.mins(sd.minutes)} of ${Fmt.mins(s.screenLimitMin)}", C.Screen))
        }
        if (s.showBody) add(Triple("Weight", d.weighIns.firstOrNull { it.date == date && it.weight != null }?.let { "${Fmt.one(it.weight)} kg" } ?: "no weigh-in", C.Weight))
    }
    if (rows.isEmpty()) return
    VCard {
        Text("Today in numbers", style = MaterialTheme.typography.titleSmall, color = C.Text)
        rows.forEach { (l, v, c) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(grad(c)))
                Spacer(Modifier.width(8.dp))
                Text(l, style = MaterialTheme.typography.bodyMedium, color = C.Text2, modifier = Modifier.weight(1f))
                Text(v, style = MaterialTheme.typography.labelLarge, color = C.Text, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Scale(value: Int, color: Color, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..5).forEach { i ->
            val on = i <= value
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) grad(color) else SolidColor(C.Surface2))
                    .border(1.dp, if (i == value) color else C.Outline, RoundedCornerShape(12.dp))
                    .clickable { onPick(i) },
                contentAlignment = Alignment.Center,
            ) { Text("$i", style = MaterialTheme.typography.titleSmall, color = if (on) C.OnAccent else C.Text2, textAlign = TextAlign.Center) }
        }
    }
}


/** Weight trend against the planned line, and calories against the target, for the last weeks. */
@Composable
private fun Trajectory(vm: AppViewModel, date: LocalDate) {
    val d = vm.data
    val g = d.bodyGoal
    val from = date.minusDays(27)
    val to = date.plusDays(14)
    VCard(accent = C.Weight) {
        if (g != null) {
            val actual = d.weighIns.filter { it.weight != null && !it.date.isBefore(from) && !it.date.isAfter(date) }.map { it.date to it.weight!! }
            val plan = (listOf(g.startDate to g.startWeight) + g.checkpoints.map { it.date to it.weight } + listOf(g.endDate to g.goalWeight))
                .sortedBy { it.first }.distinctBy { it.first }
            val trend = se.myos.app.logic.Scores.trendWeight(d.weighIns, date)
            val planned = se.myos.app.logic.Scores.plannedWeight(date, g)
            val b = se.myos.app.logic.BodyPlan.behind(g, trend, date)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Weight", style = MaterialTheme.typography.titleSmall, color = C.Text)
                    Text("Trend ${Fmt.one(trend)} kg · plan ${Fmt.one(planned)} kg", style = MaterialTheme.typography.bodySmall, color = C.Text2)
                }
                when {
                    b == null -> {}
                    b <= 0.3 -> Pill("On track", C.Good)
                    b <= 1.0 -> Pill("${Fmt.one(b)} kg behind", C.Ok)
                    else -> Pill("${Fmt.one(b)} kg behind", C.Bad)
                }
            }
            if (actual.isNotEmpty()) LineChart(
                listOf(ChartSeries("Weight", C.Weight, actual), ChartSeries("Plan", C.Weight, plan, dashed = true)),
                from, to, height = 170.dp, valueLabel = { "${Fmt.one(it)} kg" },
            ) else Text("No weigh-ins in the last four weeks yet.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
            if (b != null && b > 0.3) Text(
                when (se.myos.app.logic.BodyPlan.direction(g)) {
                    se.myos.app.logic.BodyPlan.Direction.CUT -> "Behind on the cut: tighten the logging first (oils, sauces, drinks), then add a training day or a daily walk before cutting more calories."
                    se.myos.app.logic.BodyPlan.Direction.BULK -> "Gaining slower than planned: add about 150 calories a day, mostly carbs."
                    else -> "Off the line: check a full week of food logs before changing anything."
                }, style = MaterialTheme.typography.bodySmall, color = C.Text3)
        }
        if (d.settings.showFood) {
            val days = (6 downTo 0).map { date.minusDays(it.toLong()) }
            val vals = days.map { se.myos.app.logic.Nutrition.day(d, it).kcal }
            val target = d.nutrition.kcal.toDouble()
            val avg = vals.filter { it > 0 }.takeIf { it.isNotEmpty() }?.average()
            Text("Calories, last 7 days" + (avg?.let { " · avg ${se.myos.app.logic.Nutrition.kcal(it)}" } ?: ""), style = MaterialTheme.typography.titleSmall, color = C.Text)
            Row(Modifier.fillMaxWidth().height(70.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                val max = maxOf(vals.maxOrNull() ?: 0.0, target * 1.15)
                vals.forEachIndexed { i, v ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        val f = animateIn((v / max).toFloat().coerceIn(0f, 1f), 1000, i * 60)
                        Box(Modifier.fillMaxWidth().height((56 * f).coerceAtLeast(2f).dp).clip(RoundedCornerShape(4.dp))
                            .background(if (v <= 0) SolidColor(C.Surface3) else grad(if (v > target * 1.05) C.Bad else C.Food)))
                        Text(Fmt.weekday(days[i]).take(2), style = MaterialTheme.typography.labelSmall, color = C.Text3)
                    }
                }
            }
            Text("Target ${se.myos.app.logic.Nutrition.kcal(target)} cal" + if (d.settings.autoNutrition && g != null) " (from your plan)" else "",
                style = MaterialTheme.typography.bodySmall, color = C.Text3)
        }
    }
}
