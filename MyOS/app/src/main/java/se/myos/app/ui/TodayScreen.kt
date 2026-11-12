package se.myos.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.HealthTab
import se.myos.app.Route
import se.myos.app.Tab
import se.myos.app.data.BodyMode
import se.myos.app.data.DailyKind
import se.myos.app.logic.BodyPlan
import se.myos.app.logic.Daily
import se.myos.app.logic.Fmt
import se.myos.app.logic.Bridges
import se.myos.app.logic.Insights
import se.myos.app.logic.Modules
import se.myos.app.logic.RunPlan
import se.myos.app.logic.Scores
import se.myos.app.logic.Screen
import se.myos.app.logic.Week
import se.myos.app.training.TrainingViewModel
import java.time.LocalDate
import kotlin.math.roundToInt
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val longDate = DateTimeFormatter.ofPattern("EEEE d MMM", Locale.ENGLISH)

@Composable
fun TodayScreen(vm: AppViewModel, tvm: TrainingViewModel) {
    val d = vm.data
    val s = d.settings
    val today = LocalDate.now()
    val day = vm.day
    val now = LocalTime.now()
    val name = s.name.trim().substringBefore(" ")
    val routineName: (String?) -> String? = { id -> tvm.routines.firstOrNull { it.id == id }?.name }
    val goals = Daily.items(d, day, vm.workoutDays, vm.workoutLog, routineName)
    val plan = Daily.plan(d, day)
    LaunchedEffect(Unit) { vm.seenMorning() }
    var weighing by remember { mutableStateOf(false) }
    // A soft bridge (invite to add a module) if your logs call for one; otherwise, at Level 3, coach notes.
    val muscleSets = remember(tvm.workouts) { se.myos.app.training.logic.Stats.muscleSetsThisWeek(tvm.workouts, tvm.exById) }
    val bridge = remember(d, muscleSets) {
        Bridges.find(d, muscleSets, tvm.workouts.count { it.startedAt >= System.currentTimeMillis() - 14L * 86_400_000L })
    }
    val coach = remember(d, tvm.routines, vm.workoutLog) { if (Modules.level(s) == 3) Insights.notes(d, tvm.routines, vm.workoutLog) else emptyList() }
    if (weighing) WeighInDialog(null, d.bodyGoal, { vm.saveWeighIn(it); weighing = false; vm.message = "Weigh-in saved." }, null) { weighing = false }

    Column(Modifier.fillMaxSize()) {
        HeaderBar { TabHeader(
            vm,
            // Small greeting above, the date as the headline with the weekday in lime italics.
            title = longDate.format(day),
            highlight = day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH),
            subtitle = when {
                day != today -> relDay(day, today)
                now.hour < 12 -> if (name.isNotEmpty()) "Good morning, $name" else "Good morning"
                now.hour < 18 -> if (name.isNotEmpty()) "Good afternoon, $name" else "Good afternoon"
                else -> if (name.isNotEmpty()) "Good evening, $name" else "Good evening"
            },
        ) {
            // Streak chip removed for now (the streak() helper below is kept for later).
        } }
        ScreenList {
            // New automatic measurements (watch, scale, sleep, runs) since you last looked.
            if (day == today && d.healthNews.isNotEmpty()) item(key = "health-news") {
                VCard(accent = C.Lean) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Outlined.Sync, C.Lean)
                        Spacer(Modifier.width(9.dp))
                        Text("New from Health Connect", style = T.micro, color = C.Text2, modifier = Modifier.weight(1f))
                        Text("Got it", style = MaterialTheme.typography.labelLarge, color = C.Accent,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { vm.dismissHealthNews() }.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                    d.healthNews.takeLast(4).reversed().forEach { line ->
                        Text(nb(line), style = MaterialTheme.typography.bodyMedium, color = C.Text)
                    }
                    if (d.healthNews.any { "about" in it && "muscle" in it }) Text("Muscle is estimated from body fat (Samsung doesn't share it). Type your watch's number in once to calibrate it.",
                        style = T.sub, color = C.Text2)
                }
            }
            if (day == today && s.showBody && now.hour < 14 && d.weighIns.none { it.date == today && it.weight != null }) item {
                QuickWeighCard(vm) { weighing = true }
            }
            item { Bento(vm, tvm, goals, day) }

            // ---------- one card from the coach, or one invitation to add a module ----------
            if (day == today) {
                if (bridge != null) item(key = "bridge-" + bridge.id) { BridgeCard(vm, bridge) { weighing = true } }
                else if (coach.isNotEmpty()) item(key = "coach") { CoachNotes(coach, max = 2) }
            }

            if (Modules.hasSchedule(s)) {
                item { WeekStrip(vm, tvm) }
                item { SessionCard(vm, tvm, day) }
            }

            // Daily habits are on the tile above (tap it to tick them off in Track → Habits); no second list here.

            // ---------- review ----------
            if (day == today && Modules.hasNightReview(s)) item {
                val log = vm.dayLog(today)
                if (log.reviewed) {
                    VCard(accent = C.Good) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Today is reviewed", style = MaterialTheme.typography.titleSmall, color = C.Text, modifier = Modifier.weight(1f))
                            Text("Open", style = MaterialTheme.typography.labelMedium, color = C.Accent, modifier = Modifier.clickable { vm.push(Route.DailyReview(today)) })
                        }
                    }
                } else if (now.hour >= 17) {
                    GradientCard(C.Sleep, onClick = { vm.push(Route.DailyReview(today)) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.NightsStay, null, tint = Color.White, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Daily review", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text("Close the day in 20 seconds", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                            }
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Color.White)
                        }
                    }
                }
            }

            // ---------- body ----------
            if (s.showBody) item { BodySnapshot(vm) }
        }
    }
}

/** Card filled with a colour's gradient. */
@Composable
fun GradientCard(color: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Column(
        // A soft wash of the section colour fading into the card from the top-left corner. One hue only.
        modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(color.copy(alpha = 0.26f), color.copy(alpha = 0.03f))))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(16.dp),
    ) { content() }
}

// =============================================================================================
// Hero: stacked rings
// =============================================================================================

private data class RingVal(val label: String, val value: String, val pct: Double, val color: Color)

@Composable
private fun Hero(vm: AppViewModel, tvm: TrainingViewModel, items: List<Daily.Item>, day: LocalDate) {
    val d = vm.data
    val s = d.settings
    val rings = buildList {
        val done = items.count { it.done || it.state == Daily.State.ON_TRACK }
        add(RingVal("Goals", "$done/${items.size}", if (items.isEmpty()) 0.0 else done.toDouble() / items.size, C.Goal))
        if (s.showTraining || s.showRunning) {
            val ws = Week.start(day)
            val wk = se.myos.app.logic.WeekPlan.of(d, day, vm.workoutLog)
            val runDays = (0..6).map { ws.plusDays(it.toLong()) }.filter { Daily.plan(d, it).run }
            val planned = (if (s.showTraining) wk.planned else 0) + (if (s.showRunning) runDays.size else 0)
            val did = (if (s.showTraining) wk.done else 0) + (if (s.showRunning) runDays.count { dd -> d.runs.any { it.date == dd } } else 0)
            add(RingVal("Week", "$did/$planned", if (planned == 0) 0.0 else did.toDouble() / planned, C.Muscle))
        }
        if (s.showSleep) {
            val n = d.sleep.firstOrNull { it.date == day } ?: d.sleep.maxByOrNull { it.date }
            val sc = n?.let { Scores.sleepScore(it, d.sleepTarget, d.sleep) }
            add(RingVal("Sleep", sc?.toString() ?: "—", (sc ?: 0) / 100.0, C.Sleep))
        }
        if (s.showScreen) {
            val used = d.screenDays.firstOrNull { it.date == day }?.minutes ?: 0
            add(RingVal("Screen", Fmt.mins(used), (1 - used.toDouble() / s.screenLimitMin).coerceIn(0.0, 1.0), C.Screen))
        }
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(C.Surface)
            .border(1.dp, C.Outline, RoundedCornerShape(24.dp)).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Rings(rings.map { it.pct to it.color }, 140.dp)
        Spacer(Modifier.width(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rings.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(grad(r.color)))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(r.label, style = MaterialTheme.typography.labelSmall, color = C.Text3)
                        Text(r.value, style = MaterialTheme.typography.titleMedium, color = C.Text)
                    }
                }
            }
        }
    }
}

/** Concentric progress rings, outermost first, each in its own gradient. */
@Composable
fun Rings(values: List<Pair<Double, Color>>, size: Dp) {
    val anim = values.mapIndexed { i, (p, _) -> animateIn(p.coerceIn(0.0, 1.0).toFloat(), 1300, i * 90) }
    Canvas(Modifier.size(size)) {
        val stroke = this.size.minDimension / (values.size * 2.6f + 1.5f)
        values.forEachIndexed { i, (_, c) ->
            val inset = stroke / 2 + i * stroke * 1.3f
            val arc = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val tl = Offset(inset, inset)
            drawArc(c.copy(alpha = 0.16f), -90f, 360f, false, tl, arc, style = Stroke(stroke))
            val sweep = 360f * anim[i]
            if (sweep > 0.5f) {
                val g = gradColors(c)
                drawArc(Brush.sweepGradient(listOf(g[1], g[0], g[1])), -90f, sweep, false, tl, arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
    }
}

// =============================================================================================
// Week plan and today's session
// =============================================================================================

@Composable
private fun WeekStrip(vm: AppViewModel, tvm: TrainingViewModel) {
    val h = LocalHaptics.current
    val today = LocalDate.now()
    val start = Week.start(vm.day)
    val d = vm.data
    val wk = se.myos.app.logic.WeekPlan.of(d, vm.day, vm.workoutLog, today)
    val log = vm.workoutLog
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("This week", style = MaterialTheme.typography.labelSmall, color = C.Text3, modifier = Modifier.weight(1f))
            Text("Edit schedule", style = MaterialTheme.typography.labelMedium, color = C.Accent, modifier = Modifier.clickable { vm.push(Route.Schedule) })
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (0..6).forEach { i ->
                val dd = start.plusDays(i.toLong())
                val p = Daily.plan(d, dd)
                val on = dd == vm.day
                val slot = wk.slot(dd)
                val trainedHere = log.any { it.date == dd }
                val ran = d.runs.any { it.date == dd }
                val slotOk = slot == null || slot.state == se.myos.app.logic.WeekPlan.State.DONE || slot.state == se.myos.app.logic.WeekPlan.State.MOVED
                val doneAll = (p.train || p.run) && slotOk && (!p.run || ran)
                val swapped = false
                val missed = slot?.state == se.myos.app.logic.WeekPlan.State.MISSED
                Column(
                    // Selected day is a lime pill; others sit on the canvas. Today (when not selected) gets a lime number.
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .background(if (on) C.Accent else Color.Transparent)
                        .clickable { if (!on) h.tick(); vm.day = dd }.padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(dd.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), style = MaterialTheme.typography.labelSmall, color = if (on) C.OnAccent.copy(alpha = 0.85f) else C.Text3)
                    Text("${dd.dayOfMonth}", style = MaterialTheme.typography.titleMedium, color = if (on) C.OnAccent else if (dd == today) C.Accent else C.Text)
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.height(16.dp), contentAlignment = Alignment.Center) {
                        when {
                            doneAll -> Icon(Icons.Outlined.Check, null, tint = if (on) C.OnAccent else C.Good, modifier = Modifier.size(15.dp))
                            missed -> Icon(Icons.Outlined.FitnessCenter, "Missed", tint = if (on) C.OnAccent else C.Bad, modifier = Modifier.size(14.dp))
                            p.train && p.run -> Row {
                                Icon(Ic.Dumbbell, null, tint = if (on) C.OnAccent else C.Muscle, modifier = Modifier.size(12.dp))
                                Icon(Ic.Run, null, tint = if (on) C.OnAccent else C.Run, modifier = Modifier.size(12.dp))
                            }
                            p.train -> Icon(Icons.Outlined.FitnessCenter, null, tint = if (on) C.OnAccent else C.Muscle, modifier = Modifier.size(14.dp))
                            p.run -> Icon(Icons.AutoMirrored.Outlined.DirectionsRun, null, tint = if (on) C.OnAccent else C.Run, modifier = Modifier.size(14.dp))
                            else -> Box(Modifier.size(4.dp).clip(CircleShape).background(if (on) C.OnAccent.copy(alpha = 0.6f) else C.Text3))
                        }
                    }
                }
            }
        }
        if (vm.day != today) Text("Back to today", style = MaterialTheme.typography.labelMedium, color = C.Accent,
            modifier = Modifier.padding(top = 8.dp).clickable { h.tick(); vm.day = today })
    }
}

@Composable
private fun SessionCard(vm: AppViewModel, tvm: TrainingViewModel, day: LocalDate) {
    val d = vm.data
    val p = Daily.plan(d, day)
    val today = LocalDate.now()
    val s = d.settings
    var shown = false
    val log = vm.workoutLog
    val wk = se.myos.app.logic.WeekPlan.of(d, day, log, today)
    val slot = wk.slot(day)
    val todays = log.filter { it.date == day }
    fun routine(id: String?) = tvm.routines.firstOrNull { it.id == id }
    fun dayName(x: LocalDate) = x.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val h = LocalHaptics.current
    if (s.showTraining && slot != null) {
        // The week stays as planned. A workout done on another day fills the planned day it matches.
        shown = true
        val r = routine(slot.routineId) ?: tvm.nextRoutine()
        val done = slot.state == se.myos.app.logic.WeekPlan.State.DONE || slot.state == se.myos.app.logic.WeekPlan.State.MOVED
        GradientCard(C.Train) {
            Text(when {
                done -> "Workout done"
                slot.state == se.myos.app.logic.WeekPlan.State.MISSED -> "Not done"
                else -> "Training day"
            }, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
            Text(r?.name ?: "Workout", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            if (done && slot.doneOn != null && slot.doneOn != day)
                Text("Done on ${dayName(slot.doneOn)}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            else if (!done && r != null)
                Text("${r.exercises.size} exercises · ${r.exercises.sumOf { it.sets }} sets · about ${r.exercises.sumOf { it.sets * (it.restSec + 40) } / 60} min",
                    style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            if (!done && day == today) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).background(C.Train).clickable { h.heavy(); startToday(vm, tvm, r?.id) }.padding(horizontal = 18.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null, tint = C.OnAccent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (tvm.active != null) "Resume workout" else "Start", style = MaterialTheme.typography.labelLarge, color = C.OnAccent)
                    }
                    Text("Other routine", style = MaterialTheme.typography.labelLarge, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.18f))
                            .clickable { h.tick(); vm.tab = Tab.TRAIN }.padding(horizontal = 14.dp, vertical = 10.dp))
                }
            }
        }
    } else if (s.showTraining && todays.isNotEmpty()) {
        shown = true
        GradientCard(C.Train) {
            Text("Workout done", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
            Text(routine(todays.first().routineId)?.name ?: "Workout", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            val filled = wk.filled[day]?.firstOrNull()
            Text(if (filled != null) "Ticks off ${dayName(filled)}'s session" else "An extra session", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
        }
    }
    if (p.run && s.showRunning) {
        if (shown) Spacer(Modifier.height(10.dp))
        shown = true
        val m = d.runGoal?.let { RunPlan.forMonth(it, YearMonth.from(day)) }
        val run = d.runs.firstOrNull { it.date == day }
        GradientCard(C.Run, onClick = { vm.tab = Tab.TRACK; vm.healthTab = HealthTab.RUNNING }) {
            Text(if (run != null) "Run done" else "Run day", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
            if (run != null) Text("${Fmt.one(run.km)} km in ${Fmt.duration(run.seconds)}", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            else if (m != null) {
                Text("5k in ${Fmt.duration(m.fiveK)}  ·  10k in ${Fmt.duration(m.tenK)}", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text("Treadmill ${Fmt.one(RunPlan.kmh(5.0, m.fiveK))} km/h for the 5k, ${Fmt.one(RunPlan.kmh(10.0, m.tenK))} km/h for the 10k · ${m.mix}",
                    style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            } else Text("Run", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        }
    }
    if (!shown) {
        VCard {
            Text(if (s.schedule.isEmpty()) "No training schedule yet" else "Rest day", style = MaterialTheme.typography.titleMedium, color = C.Text)
            Text(if (s.schedule.isEmpty()) "Pick the days you train and run." else "Recovery is part of the plan. Walk, stretch, sleep well.",
                style = MaterialTheme.typography.bodySmall, color = C.Text2)
            if (s.schedule.isEmpty()) Text("Set schedule", style = MaterialTheme.typography.labelLarge, color = C.Accent, modifier = Modifier.clickable { vm.push(Route.Schedule) })
        }
    }
}

// =============================================================================================
// Daily goals and body
// =============================================================================================

@Composable
fun DailyRow(vm: AppViewModel, it: Daily.Item, day: LocalDate) {
    val h = LocalHaptics.current
    val color = when (it.goal.kind) {
        DailyKind.WEIGH -> C.Weight; DailyKind.TRAIN -> C.Muscle; DailyKind.RUN -> C.Run
        DailyKind.SCREEN -> C.Screen; DailyKind.BEDTIME -> C.Sleep; DailyKind.CUSTOM -> C.Goal
        DailyKind.KCAL -> C.Food; DailyKind.PROTEIN -> C.Protein
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Surface).border(1.dp, C.Outline, RoundedCornerShape(14.dp))
            .let { m -> if (!it.auto) m.clickable { if (!it.done) h.confirm() else h.tick(); vm.toggleDaily(it.goal.id, day) } else m }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            TaskTitle(it.goal.title, it.done)
            val sub = listOfNotNull(it.detail.takeIf { d -> d.isNotBlank() }, if (it.auto) "ticks itself" else null).joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = C.Text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        when (it.state) {
            Daily.State.MISSED -> Pill("Missed", C.Bad)
            Daily.State.ON_TRACK -> Pill("On track", C.Good)
            else -> CheckCircle(it.done, color = color) { if (!it.auto) vm.toggleDaily(it.goal.id, day) }
        }
    }
}

@Composable
private fun BodySnapshot(vm: AppViewModel) {
    val d = vm.data
    val g = d.bodyGoal
    val latest = d.weighIns.lastOrNull { it.weight != null }
    if (g == null || latest == null) {
        Empty(if (g == null) "Set a body goal to see your progress here." else "Log a weigh-in to start tracking.", if (g == null) "Set a body goal" else null) { vm.push(Route.BodyGoalEdit) }
        return
    }
    val b = Scores.bars(latest, g)
    val trend = Scores.trendWeight(d.weighIns)
    val behind = BodyPlan.behind(g, trend)
    val next = g.checkpoints.firstOrNull { !it.date.isBefore(LocalDate.now()) }
    VCard(accent = C.Weight, onClick = { vm.tab = Tab.TRACK; vm.healthTab = HealthTab.BODY }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(g.name, style = MaterialTheme.typography.titleMedium, color = C.Text)
                Text("${countdown(g.endDate) ?: ""} · ${g.pace.label.lowercase()} pace", style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
            Text(Fmt.pct(b.overall), style = MaterialTheme.typography.headlineSmall, color = C.Text)
        }
        if (g.mode == BodyMode.COMPOSITION) {
            GoalBar("Body fat", b.bodyFat, C.Fat, "${Fmt.one(latest.bodyFat)} → ${Fmt.one(g.goalBodyFat)}%")
            // Muscle is watched, not scored.
            val mm = muscleMonitor(d.weighIns.lastOrNull { it.muscle != null }, g)
            MonitorRow("Muscle · monitoring", mm.first, mm.second, C.Muscle)
            Text("Weight follows: ${Fmt.one(latest.weight)} → about ${Fmt.one(g.goalWeight)} kg", style = MaterialTheme.typography.bodySmall, color = C.Text3)
        } else {
            GoalBar("Weight", b.weight, C.Weight, "${Fmt.one(latest.weight)} → ${Fmt.one(g.goalWeight)} kg")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(next?.let { "Next checkpoint ${Fmt.date(it.date)}: ${Fmt.one(it.weight)} kg" + (it.bodyFat?.let { bf -> " · ${Fmt.one(bf)}%" } ?: "") } ?: "",
                style = MaterialTheme.typography.bodySmall, color = C.Text2, modifier = Modifier.weight(1f))
            when {
                behind == null -> {}
                behind <= 0.3 -> Pill("On track", C.Good)
                behind <= 1.0 -> Pill("${Fmt.one(behind)} kg behind", C.Ok)
                else -> Pill("${Fmt.one(behind)} kg behind", C.Bad)
            }
        }
    }
}

@Suppress("unused")
private fun screenToday(vm: AppViewModel) = Screen.today(vm.data)


// =============================================================================================
// Bento grid: sleep, training, screen time, food, goals
// =============================================================================================

/** Days in a row (ending today or yesterday) where at least 60% of the daily goals were met. */
fun streak(vm: AppViewModel, routineName: (String?) -> String?): Int {
    val d = vm.data
    val today = LocalDate.now()
    fun good(x: LocalDate) = (Daily.score(Daily.items(d, x, vm.workoutDays, vm.workoutLog, routineName)) ?: 0.0) >= 0.6
    var n = if (good(today)) 1 else 0
    var x = today.minusDays(1)
    val first = d.days.minOfOrNull { it.date } ?: return n
    while (n < 365 && !x.isBefore(first) && good(x)) { n++; x = x.minusDays(1) }
    return n
}

@Composable
private fun Bento(vm: AppViewModel, tvm: TrainingViewModel, goals: List<Daily.Item>, day: LocalDate) {
    val s = vm.data.settings
    val gap = 12.dp
    val open: (HealthTab) -> Unit = { t -> vm.tab = Tab.TRACK; vm.healthTab = t }
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        val nRight = (if (s.showTraining) 1 else 0) + (if (s.showScreen) 1 else 0)
        val rh = if (nRight >= 2) 119.dp else 196.dp
        if (s.showSleep) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                SleepTile(vm, day, Modifier.weight(1f).height(if (nRight >= 2) 250.dp else 196.dp)) { open(HealthTab.SLEEP) }
                if (nRight > 0) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap)) {
                    if (s.showTraining) TrainTile(vm, tvm, day, Modifier.fillMaxWidth().height(rh))
                    if (s.showScreen) ScreenTile(vm, day, Modifier.fillMaxWidth().height(rh)) { open(HealthTab.SCREEN) }
                }
            }
        } else if (nRight > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                if (s.showTraining) TrainTile(vm, tvm, day, Modifier.weight(1f).height(140.dp))
                if (s.showScreen) ScreenTile(vm, day, Modifier.weight(1f).height(140.dp)) { open(HealthTab.SCREEN) }
            }
        }
        if (s.showFood || s.showHabits) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            if (s.showFood) FoodTile(vm, day, Modifier.weight(1f).height(196.dp)) { open(HealthTab.FOOD) }
            if (s.showHabits) GoalsTile(vm, goals, Modifier.weight(1f).height(196.dp)) { vm.tab = Tab.TRACK; vm.healthTab = HealthTab.HABITS }
        }
    }
}

@Composable
private fun SleepTile(vm: AppViewModel, day: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val d = vm.data
    val t = d.sleepTarget
    val n = d.sleep.firstOrNull { it.date == day } ?: d.sleep.filter { !it.date.isAfter(day) }.maxByOrNull { it.date }
    val hours = n?.let { Scores.sleepHours(it) }
    val len = n?.let { Scores.lengthPct(it, t) }
    val bed = n?.let { Scores.bedtimePct(it, t) }
    val late = n?.let { Scores.bedLate(it, t) }
    GlassTile(C.Sleep, modifier, onClick) {
        CardHeader(Icons.Outlined.NightsStay, "Sleep", C.Sleep, chevron = true)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Ring((len ?: 0.0).coerceAtMost(1.0), C.Sleep, 92.dp, 9.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val v = animateIn((hours ?: 0.0).toFloat(), 1200)
                    Text(if (hours == null) "—" else "${v.toInt()}h ${((v - v.toInt()) * 60).toInt()}m", style = MaterialTheme.typography.titleMedium, color = C.Text)
                    Text("of ${Fmt.one(t.hours).removeSuffix(".0")} h", style = MaterialTheme.typography.labelSmall, color = C.Text2)
                }
            }
        }
        if (n == null) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SoftChip("Log your sleep", C.Sleep) }
        else {
            SleepLine("Length", len, "${((len ?: 0.0) * 100).toInt()}%")
            Spacer(Modifier.height(6.dp))
            SleepLine("Bedtime", bed, when {
                late == null -> "—"
                late <= 15 -> "on time"
                else -> "+${Fmt.mins(late)}"
            })
        }
    }
}

@Composable
private fun SleepLine(label: String, pct: Double?, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = C.Text2, modifier = Modifier.width(52.dp))
        MiniBar(pct?.coerceAtMost(1.0), C.Sleep, Modifier.weight(1f), 4.dp)
        Spacer(Modifier.width(6.dp))
        Text(value, style = MaterialTheme.typography.labelSmall, color = C.Text, maxLines = 1)
    }
}

@Composable
private fun TrainTile(vm: AppViewModel, tvm: TrainingViewModel, day: LocalDate, modifier: Modifier) {
    val d = vm.data
    val wk = se.myos.app.logic.WeekPlan.of(d, day, vm.workoutLog)
    val slot = wk.slot(day)
    val today = slot != null && (slot.state == se.myos.app.logic.WeekPlan.State.DONE || slot.state == se.myos.app.logic.WeekPlan.State.MOVED)
    val r = tvm.routines.firstOrNull { it.id == (slot?.routineId ?: Daily.plan(d, day).routineId) }
    GlassTile(C.Muscle, modifier, onClick = { vm.tab = Tab.TRAIN }) {
        CardHeader(Icons.Outlined.FitnessCenter, "Workouts", C.Muscle)
        Spacer(Modifier.weight(1f))
        Text(when { today -> "Done · " + (r?.name?.substringAfter("· ") ?: "workout"); slot != null -> r?.name?.substringAfter("· ") ?: "Training day"; else -> "Rest day" },
            style = MaterialTheme.typography.titleSmall, color = C.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        MiniBar(if (wk.planned == 0) 0.0 else wk.done.toDouble() / wk.planned, C.Muscle, Modifier.fillMaxWidth(), 6.dp)
        Spacer(Modifier.height(4.dp))
        Text("${wk.done} of ${wk.planned} this week", style = MaterialTheme.typography.labelSmall, color = if (today) C.Good else C.Text2)
    }
}

@Composable
private fun ScreenTile(vm: AppViewModel, day: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val d = vm.data
    val days = (6 downTo 0).map { day.minusDays(it.toLong()) }
    val mins = days.map { x -> d.screenDays.firstOrNull { it.date == x }?.minutes ?: 0 }
    val now = mins.last(); val before = mins[mins.size - 2]
    GlassTile(C.Screen, modifier, onClick) {
        CardHeader(Icons.Outlined.PhoneAndroid, "Screen time", C.Screen)
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                CountUp(now.toDouble(), MaterialTheme.typography.titleLarge, format = { Fmt.mins(it.toInt()) })
                if (before > 0) {
                    val pct = ((now - before) * 100 / before)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (pct <= 0) Ic.Down else Ic.Up, null, tint = if (pct <= 0) C.Good else C.Ok, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("${kotlin.math.abs(pct)}% vs yesterday", style = T.sub, color = if (pct <= 0) C.Good else C.Ok, maxLines = 1)
                    }
                }
            }
            val max = maxOf(mins.maxOrNull() ?: 1, 1)
            Row(Modifier.height(34.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                mins.forEachIndexed { i, m ->
                    val f = animateIn(m.toFloat() / max, 900, i * 50)
                    Box(Modifier.width(5.dp).height((34 * f).coerceAtLeast(2f).dp).clip(RoundedCornerShape(3.dp))
                        .background(if (i == mins.lastIndex) grad(C.Screen) else SolidColor(C.Screen.copy(alpha = 0.45f))))
                }
            }
        }
    }
}

@Composable
private fun FoodTile(vm: AppViewModel, day: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val d = vm.data
    val n = d.nutrition
    val t = se.myos.app.logic.Nutrition.day(d, day)
    val target = n.kcal.toDouble()
    val over = t.kcal > target
    GlassTile(C.Food, modifier, onClick) {
        CardHeader(Icons.Outlined.Restaurant, "Food", C.Food)
        Spacer(Modifier.height(8.dp))
        // Left: the big number (calories left, or over) on one line that shrinks instead of wrapping.
        // Right: a small ring for the share eaten. Eaten vs target is spelled out underneath.
        // Ring on the left; beside it exactly two lines: "478 cal" (bold, white) and "left of 2 100" (slate, never wraps).
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(t.kcal / target, if (t.kcal > target * 1.05) C.Bad else C.Food, 52.dp, 6.dp) {
                Text("${(t.kcal / target * 100).toInt()}%", style = T.micro.num(), color = C.Text, maxLines = 1)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUp(kotlin.math.abs(target - t.kcal), MaterialTheme.typography.headlineSmall, if (over) C.Bad else C.Text, Modifier.weight(1f, fill = false))
                    Text(" cal", style = T.sub, color = C.Text2, maxLines = 1, modifier = Modifier.padding(bottom = 3.dp))
                }
                FitText(nb((if (over) "over " else "left of ") + se.myos.app.logic.Nutrition.kcal(target)), T.sub, C.Text3, minScale = 0.8f)
            }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple("Carbs", t.carbs to n.carbs, C.Carbs), Triple("Protein", t.protein to n.protein, C.Protein), Triple("Fat", t.fat to n.fat, C.FatMacro)).forEach { (l, v, c) ->
                val (g, goal) = v
                Column(Modifier.weight(1f)) {
                    CountUp(g, MaterialTheme.typography.titleSmall, format = { "${it.toInt()}g" })
                    MiniBar(if (goal != null && goal > 0) g / goal else if (g > 0) 1.0 else 0.0, c, Modifier.fillMaxWidth().padding(vertical = 3.dp), 4.dp)
                    Text(l, style = MaterialTheme.typography.labelSmall, color = C.Text3, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun GoalsTile(vm: AppViewModel, goals: List<Daily.Item>, modifier: Modifier, onClick: () -> Unit) {
    val done = goals.count { it.done || it.state == Daily.State.ON_TRACK }
    val h = LocalHaptics.current
    GlassTile(C.Goal, modifier, onClick) {
        CardHeader(Icons.Outlined.TaskAlt, "Daily habits", lerpColor(C.Goal, Color.White, 0.3f))
        Spacer(Modifier.height(8.dp))
        if (goals.isEmpty()) {
            // Empty state: a dashed tray of one-tap habits instead of a blank "0 of 0".
            Text("Pick a habit to start", style = T.sub, color = C.Text2, maxLines = 1)
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth().weight(1f).dashed(lerpColor(C.Goal, Color.White, 0.2f).copy(alpha = 0.35f), 14.dp).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("Drink 2 L of water" to "+ 2 L water", "10,000 steps" to "+ 10k steps").forEach { (title, label) ->
                    HabitPill(label) { h.confirm(); vm.saveDailyGoal(se.myos.app.data.DailyGoal(title = title)) }
                }
                HabitPill("+ Custom habit", dim = true) { h.tick(); vm.push(Route.DailyGoals) }
            }
            return@GlassTile
        }
        // One text with two sizes, so "0" and "of 2" sit on the same baseline (two Texts aligned to the bottom
        // left the big number floating above the small one).
        val big = MaterialTheme.typography.headlineMedium
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                pushStyle(androidx.compose.ui.text.SpanStyle(fontSize = big.fontSize, fontWeight = big.fontWeight)); append("$done"); pop()
                append(" of ${goals.size}")
            },
            style = MaterialTheme.typography.titleMedium.num(), color = C.Text, maxLines = 1,
        )
        Text("done today", style = MaterialTheme.typography.labelSmall, color = C.Text2)
        Spacer(Modifier.height(8.dp))
        goals.take(3).forEach { g ->
            val ok = g.done || g.state == Daily.State.ON_TRACK
            Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).clip(CircleShape).background(if (ok) grad(C.Goal) else SolidColor(Color.Transparent))
                    .border(1.5.dp, if (ok) Color.Transparent else C.Text3, CircleShape), contentAlignment = Alignment.Center) {
                    if (ok) Icon(Icons.Outlined.Check, null, tint = C.OnAccent, modifier = Modifier.size(10.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(g.goal.title, style = MaterialTheme.typography.labelMedium, color = if (ok) C.Text else C.Text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}


/** The morning weigh-in in two taps: yesterday's weight is pre-filled, nudge it, save. */
@Composable
private fun QuickWeighCard(vm: AppViewModel, onMore: () -> Unit) {
    val h = LocalHaptics.current
    val last = vm.data.weighIns.lastOrNull { it.weight != null }?.weight
    var w by remember(last) { mutableStateOf(((last ?: 75.0) * 10).roundToInt()) }
    GradientCard(C.Weight) {
        Text("Morning weigh-in", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
        Text("Before eating, after the toilet", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepBtn("−") { h.tick(); w -= 1 }
            Column(Modifier.weight(1f).clickable { onMore() }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${w / 10}.${w % 10} kg", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(if (last == null) "tap to type" else "yesterday ${Fmt.one(last)} · tap to type", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
            }
            StepBtn("+") { h.tick(); w += 1 }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Save", style = MaterialTheme.typography.labelLarge, color = C.OnAccent,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(C.Weight).clickable {
                    h.heavy(); vm.saveWeighIn(se.myos.app.data.WeighIn(date = LocalDate.now(), weight = w / 10.0)); vm.message = "Weigh-in saved."
                }.padding(horizontal = 22.dp, vertical = 10.dp))
            Text("Add body fat or muscle", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.clickable { onMore() }.padding(8.dp))
        }
    }
}

@Composable
private fun StepBtn(label: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.headlineSmall, color = Color.White)
    }
}


@Composable
private fun HabitPill(text: String, dim: Boolean = false, onClick: () -> Unit) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = if (dim) C.Text2 else C.Text, maxLines = 1,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (dim) Color.Transparent else C.Goal.copy(alpha = 0.14f))
            .border(1.dp, C.Goal.copy(alpha = if (dim) 0.18f else 0.3f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp))
}
