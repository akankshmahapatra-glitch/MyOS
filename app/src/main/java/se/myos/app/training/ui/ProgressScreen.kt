package se.myos.app.training.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import se.myos.app.ui.num
import androidx.compose.foundation.border
import se.myos.app.ui.scrollEdge
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import se.myos.app.training.TrainingViewModel
import se.myos.app.training.Screen
import se.myos.app.training.data.Goal
import se.myos.app.training.data.Muscle
import se.myos.app.training.data.TrackType
import se.myos.app.training.data.WExercise
import se.myos.app.training.data.WSet
import se.myos.app.training.data.usesLoad
import se.myos.app.training.logic.Progression
import se.myos.app.training.logic.Stats
import se.myos.app.training.logic.WEEKLY_TARGET
import se.myos.app.training.logic.fmtDayTime
import se.myos.app.training.logic.fmtNum
import se.myos.app.training.logic.fmtSet
import se.myos.app.training.logic.fmtShortDay
import se.myos.app.training.logic.fmtVolume
import java.time.LocalDate
import kotlin.math.roundToInt

/** Muscles shown in the weekly-sets panel, in a sensible order. */
private val MUSCLE_ORDER = listOf(
    Muscle.CHEST, Muscle.BACK, Muscle.TRAPS, Muscle.SHOULDERS, Muscle.BICEPS, Muscle.TRICEPS, Muscle.FOREARMS,
    Muscle.CORE, Muscle.OBLIQUES, Muscle.LOWER_BACK,
    Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.ADDUCTORS, Muscle.CALVES,
)

@Composable
fun ProgressScreen(vm: TrainingViewModel, padding: PaddingValues) {
    val context = LocalContext.current
    val monday = Stats.mondayOf(LocalDate.now())
    val thisWeek = Stats.workoutsInWeek(vm.workouts, monday).size
    val streak = Stats.weekStreak(vm.workouts)
    val weekly = remember(vm.workouts) { Stats.weeklyVolume(vm.workouts, vm.exById) }
    val muscleSets = remember(vm.workouts) { Stats.muscleSetsThisWeek(vm.workouts, vm.exById) }
    val zones = remember(vm.workouts) { Stats.zoneSets(vm.workouts, vm.exById) }
    var exFilter by remember { mutableStateOf<Muscle?>(null) }

    // Exercises you have logged, most recent first.
    val logged = remember(vm.workouts) {
        val seen = LinkedHashMap<String, Long>()
        vm.workouts.forEach { w -> w.exercises.forEach { e -> if (!seen.containsKey(e.exerciseId)) seen[e.exerciseId] = w.startedAt } }
        seen.mapNotNull { (id, t) -> vm.exById[id]?.let { it to t } }
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyColumn(
        modifier = Modifier.scrollEdge { listState.canScrollBackward },
        state = listState,
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp,
            top = padding.calculateTopPadding() + 14.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Caption("Your training")
                Text("Progress", style = MaterialTheme.typography.headlineLarge, color = C.Text)
            }
        }
        item {
            StatRow {
                StatTile("Week", "$thisWeek/$WEEKLY_TARGET", Modifier.weight(1f), valueColor = if (thisWeek >= WEEKLY_TARGET) C.Success else C.Text, accent = C.Violet)
                StatTile("Streak", "$streak wk", Modifier.weight(1f), valueColor = if (streak > 0) C.Gold else C.Text, accent = C.Gold)
                StatTile("Total", "${vm.workouts.size}", Modifier.weight(1f), accent = C.Cyan)
            }
        }
        item { MuscleVolumePanel(muscleSets) }
        item { RepZonePanel(zones) }
        item {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Weekly volume", style = MaterialTheme.typography.titleMedium, color = C.Text, modifier = Modifier.weight(1f))
                    Text(se.myos.app.ui.nb(fmtVolume(weekly.lastOrNull()?.second ?: 0.0)), style = MaterialTheme.typography.titleSmall.num(), color = C.Text)
                }
                Text("Last 8 weeks", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                Spacer(Modifier.height(14.dp))
                BarChart(weekly.map { it.second }, weekly.map { it.first })
            }
        }
        item {
            SectionTitle("Exercises") {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(C.Surface2)
                        .clickable {
                            val csv = vm.exportCsv()
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Workouts export")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(send, "Export workouts (CSV)"))
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, tint = C.Text2, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export CSV", style = MaterialTheme.typography.labelMedium, color = C.Text2)
                }
            }
        }
        if (logged.isEmpty()) {
            item { EmptyState("Nothing to chart yet", "After your first workout, every exercise gets its own progress chart here.") }
        } else {
            // Filter by muscle, then group under muscle headers so the list scans quickly.
            item {
                val muscles = logged.map { it.first.muscle }.distinct().sortedBy { MUSCLE_ORDER.indexOf(it).let { i -> if (i < 0) 99 else i } }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { FilterPill("All", exFilter == null, C.Accent) { exFilter = null } }
                    items(muscles) { m -> FilterPill(m.label, exFilter == m, muscleColor(m)) { exFilter = if (exFilter == m) null else m } }
                }
            }
            val groups = logged.filter { exFilter == null || it.first.muscle == exFilter }
                .groupBy { it.first.muscle }.toList().sortedBy { (m, _) -> MUSCLE_ORDER.indexOf(m).let { i -> if (i < 0) 99 else i } }
            groups.forEach { (m, list) ->
                item(key = "h-" + m.name) {
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(muscleColor(m)))
                        Spacer(Modifier.width(8.dp))
                        Text(m.label, style = MaterialTheme.typography.labelMedium, color = C.Text2, modifier = Modifier.weight(1f))
                        Text("${list.size}", style = MaterialTheme.typography.labelMedium, color = C.Text3)
                    }
                }
                items(list, key = { it.first.id }) { (ex, t) ->
                    val best = remember(vm.workouts, ex.id) { vm.sessionsFor(ex.id).let { ss -> if (ex.type == TrackType.WEIGHT_REPS) Stats.bestE1rm(ss.map { it.second }) else 0.0 } }
                    Panel(onClick = { vm.push(Screen.ExerciseDetail(ex.id)) }, padding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExerciseAvatar(ex.name, ex.muscle, size = 38.dp, equipment = ex.equipment)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ex.name, style = MaterialTheme.typography.titleSmall, color = C.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(ex.equipment.label + (if (best > 0) " · 1RM ${fmtNum(best)} kg" else "") + " · last ${fmtShortDay(t)}",
                                    style = MaterialTheme.typography.labelMedium, color = C.Text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.width(8.dp))
                            MuscleTag(ex.muscle)
                        }
                    }
                }
            }
        }
    }
}

/**
 * One panel for weekly muscle volume (replaces "Muscles this week" + "Sets per muscle this week").
 * Only trained muscles get a bar. Each bar shows the 10-20 hard-set growth zone as a green band, with the fill
 * coloured by where you are (building up / in the zone / above it). Untrained muscles are one line of text, and the
 * list collapses to the top 6.
 */
@Composable
private fun MuscleVolumePanel(sets: Map<Muscle, Double>) {
    var showAll by remember { mutableStateOf(false) }
    val trained = MUSCLE_ORDER.mapNotNull { m -> sets[m]?.takeIf { it > 0.0 }?.let { m to it } }.sortedByDescending { it.second }
    val everyone = trained + MUSCLE_ORDER.filter { (sets[it] ?: 0.0) <= 0.0 }.map { it to 0.0 }
    val inZone = trained.count { it.second in 10.0..20.0 }
    val scale = 24.0
    Panel(brush = G.card) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Muscles this week", style = MaterialTheme.typography.titleMedium, color = C.Text)
            }
            // Header toggle: active muscles only (default) or all of them.
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(C.Surface2).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(50)).padding(2.dp),
            ) {
                listOf(false to "Active", true to "All ${MUSCLE_ORDER.size}").forEach { (all, label) ->
                    val on = showAll == all
                    Text(label, style = MaterialTheme.typography.labelSmall, color = if (on) C.Text else C.Text3, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) C.Accent.copy(alpha = 0.28f) else Color.Transparent)
                            .clickable { showAll = all }.padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }
        }
        if (trained.isNotEmpty()) Text("$inZone of ${trained.size} trained muscles in the growth zone", style = MaterialTheme.typography.labelSmall, color = C.Success)
        Spacer(Modifier.height(12.dp))
        if (trained.isEmpty()) {
            Text("No sets yet this week. Finish a workout and every muscle you hit shows up here.", style = MaterialTheme.typography.bodyMedium, color = C.Text2)
        } else {
            // Legend
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 14.dp, height = 8.dp).clip(RoundedCornerShape(2.dp)).background(C.Success.copy(alpha = 0.22f)))
                Spacer(Modifier.width(6.dp))
                Text("10-20 hard sets a week: the growth zone (1 per set for the main muscle, ½ for helpers)", style = MaterialTheme.typography.labelSmall, color = C.Text3)
            }
            Spacer(Modifier.height(8.dp))
            (if (showAll) everyone else trained).forEach { (m, n) ->
                val fill = when { n > 20.0 -> C.Gold; n >= 10.0 -> C.Success; else -> C.Accent }
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(muscleColor(m)))
                    Spacer(Modifier.width(8.dp))
                    Text(m.label, style = MaterialTheme.typography.bodySmall, color = C.Text2, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(96.dp))
                    androidx.compose.foundation.Canvas(Modifier.weight(1f).height(12.dp)) {
                        val w = size.width; val hgt = size.height; val r = androidx.compose.ui.geometry.CornerRadius(hgt / 2)
                        drawRoundRect(C.Surface3, cornerRadius = r)
                        // the growth zone band
                        drawRect(C.Success.copy(alpha = 0.22f), topLeft = androidx.compose.ui.geometry.Offset((10 / scale * w).toFloat(), 0f),
                            size = androidx.compose.ui.geometry.Size((10 / scale * w).toFloat(), hgt))
                        if (n > 0) drawRoundRect(fill, size = androidx.compose.ui.geometry.Size((n / scale).coerceIn(0.04, 1.0).toFloat() * w, hgt), cornerRadius = r)
                        // tick mark at the 10-set threshold
                        val tx = (10 / scale * w).toFloat()
                        drawLine(Color.White.copy(alpha = 0.55f), androidx.compose.ui.geometry.Offset(tx, -2f), androidx.compose.ui.geometry.Offset(tx, hgt + 2f), 1.5f)
                    }
                    Text(fmtNum(n), style = MaterialTheme.typography.labelMedium.num(), color = if (n > 0) C.Text else C.Text3, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.width(34.dp))
                }
            }

        }
    }
}

@Composable
private fun RepZonePanel(zones: Map<Goal, Int>) {
    val total = zones.values.sum()
    Panel {
        Text("Rep zones · last 4 weeks", style = MaterialTheme.typography.titleMedium, color = C.Text)
        Spacer(Modifier.height(12.dp))
        SegmentBar(Goal.values().map { g -> (zones[g] ?: 0).toFloat() to goalBrush(g) })
        Spacer(Modifier.height(12.dp))
        Goal.values().forEach { g ->
            val n = zones[g] ?: 0
            val pct = if (total == 0) 0 else (n * 100f / total).roundToInt()
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(goalColor(g)))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("${g.label} · ${g.zone}", style = MaterialTheme.typography.labelLarge, color = C.Text)
                }
                Text("$n sets · $pct%", style = MaterialTheme.typography.labelMedium, color = C.Text2)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Exercise detail
// ---------------------------------------------------------------------------------------------

private class Metric(val name: String, val unit: String, val value: (WExercise) -> Double?)

private fun metricsFor(type: TrackType): List<Metric> {
    fun working(e: WExercise) = e.sets.filter { it.done && !it.warmup }
    return when (type) {
        TrackType.WEIGHT_REPS -> listOf(
            Metric("Est. 1RM", " kg") { e -> working(e).maxOfOrNull { Progression.e1rm(it.weight ?: 0.0, it.reps ?: 0) } },
            Metric("Top weight", " kg") { e -> working(e).maxOfOrNull { it.weight ?: 0.0 } },
            Metric("Volume", " kg") { e -> working(e).sumOf { (it.weight ?: 0.0) * (it.reps ?: 0) } },
            // Every set counts, not just the heaviest: rises when back-off or ramp-up sets get stronger too.
            Metric("Avg set 1RM", " kg") { e -> working(e).map { Progression.e1rm(it.weight ?: 0.0, it.reps ?: 0) }.takeIf { it.isNotEmpty() }?.average() },
        )
        TrackType.WEIGHT_DISTANCE -> listOf(
            Metric("Top load", " kg") { e -> working(e).maxOfOrNull { it.weight ?: 0.0 } },
            Metric("Total distance", " m") { e -> working(e).sumOf { (it.reps ?: 0).toDouble() } },
        )
        TrackType.REPS_ONLY -> listOf(
            Metric("Best set", "") { e -> working(e).maxOfOrNull { (it.reps ?: 0).toDouble() } },
            Metric("Total reps", "") { e -> working(e).sumOf { (it.reps ?: 0).toDouble() } },
        )
        TrackType.TIME -> listOf(
            Metric("Longest hold", " s") { e -> working(e).maxOfOrNull { (it.reps ?: 0).toDouble() } },
            Metric("Total time", " s") { e -> working(e).sumOf { (it.reps ?: 0).toDouble() } },
        )
        TrackType.ASSISTED -> listOf(
            Metric("Assistance", " kg") { e -> working(e).minOfOrNull { it.weight ?: 0.0 } },
            Metric("Best set", " reps") { e -> working(e).maxOfOrNull { (it.reps ?: 0).toDouble() } },
        )
    }
}

@Composable
fun ExerciseDetailScreen(vm: TrainingViewModel, id: String) {
    val ex = vm.exById[id]
    if (ex == null) {
        LaunchedEffect(Unit) { vm.pop() }
        return
    }
    val sessions = remember(vm.workouts, id) { vm.sessionsFor(id) } // newest first
    val metrics = remember(ex.type) { metricsFor(ex.type) }
    var metricIdx by remember { mutableStateOf(0) }
    val metric = metrics[metricIdx.coerceIn(0, metrics.lastIndex)]
    val chronological = sessions.reversed()
    val points = chronological.mapNotNull { (w, e) -> metric.value(e)?.let { w.startedAt to it } }
    val lastSession = sessions.firstOrNull()?.second
    val suggestion = if (lastSession != null) vm.suggestionFor(id, lastSession.goal, lastSession.repMin, lastSession.repMax) else null
    val bestE1rm = remember(sessions) { Stats.bestE1rm(sessions.map { it.second }) }
    val assistedMain = ex.type == TrackType.ASSISTED && metricIdx == 0

    Scaffold(containerColor = Color.Transparent, topBar = { TopBar(ex.name, onBack = { vm.pop() }) }) { pad ->
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Panel(brush = G.card) { ExerciseVisual(ex) }
            }
            item { ExerciseNote(vm.noteFor(ex.id)) { vm.setNote(ex.id, it) } }
            if (ex.type == TrackType.WEIGHT_REPS && bestE1rm > 0.0) {
                item { GoalWeightsPanel(bestE1rm, if (ex.increment > 0) ex.increment else 2.5) }
            } else {
                item { GoalGuidePanel() }
            }
            if (sessions.isEmpty()) {
                item { EmptyState("No sessions yet", "Log this exercise in a workout and its progress shows up here.") }
            } else {
                item {
                    StatRow {
                        metrics.take(3).forEachIndexed { i, m ->
                            val vals = sessions.mapNotNull { m.value(it.second) }
                            val isAssist = ex.type == TrackType.ASSISTED && m.name == "Assistance"
                            val best = if (isAssist) vals.minOrNull() else vals.maxOrNull()
                            StatTile(
                                if (isAssist) "Least help" else "Best ${m.name.lowercase()}",
                                (best?.let { fmtNum(it) } ?: "–") + m.unit,
                                Modifier.weight(1f),
                                accent = listOf(C.Violet, C.Pink, C.Cyan)[i % 3],
                            )
                        }
                    }
                }
                if (suggestion != null) {
                    item {
                        Column {
                            Caption("Next session")
                            Spacer(Modifier.height(6.dp))
                            SuggestionBanner(suggestion)
                        }
                    }
                }
                item {
                    Panel {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(metrics.size) { i -> SelectChip(metrics[i].name, i == metricIdx) { metricIdx = i } }
                        }
                        Spacer(Modifier.height(14.dp))
                        LineChart(
                            values = points.map { it.second },
                            firstLabel = points.firstOrNull()?.let { fmtShortDay(it.first) } ?: "",
                            lastLabel = points.lastOrNull()?.let { fmtShortDay(it.first) } ?: "",
                            colors = if (assistedMain) listOf(C.Orange, C.Pink) else listOf(C.Violet, C.Pink),
                        )
                        if (assistedMain) {
                            Spacer(Modifier.height(6.dp))
                            Text("Lower is better: less help from the machine.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                        }
                    }
                }
                if (ex.type.usesLoad()) item { SetBySetPanel(ex.type, sessions.take(6).map { it.second }) }
                item { SectionTitle("History") }
                items(sessions.size, key = { sessions[it].first.id }) { idx ->
                    val (w, e) = sessions[idx]
                    val older = sessions.getOrNull(idx + 1)?.second?.sets?.filter { it.done && !it.warmup }.orEmpty()
                    Panel(padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(fmtDayTime(w.startedAt), style = MaterialTheme.typography.labelLarge, color = C.Text)
                                Text(w.name, style = MaterialTheme.typography.labelMedium, color = C.Text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            GoalBadge(e.goal)
                        }
                        Spacer(Modifier.height(8.dp))
                        var n = 0
                        e.sets.forEach { s ->
                            val label = if (s.warmup) "W" else { n++; n.toString() }
                            // Compared with the same set last session, so ramping sets each show their own progress.
                            val before = if (s.warmup || !s.done) null else older.getOrNull(n - 1)
                            val change = before?.let { setChange(ex.type, it, s) }
                            Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(26.dp)) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (s.warmup) C.Warn else C.Text3)
                                }
                                Text(fmtSet(ex.type, s.weight, s.reps), style = MaterialTheme.typography.bodyMedium, color = C.Text, fontWeight = if (s.warmup) FontWeight.Normal else FontWeight.Medium, modifier = Modifier.weight(1f))
                                if (change != null) Text(change.first, style = MaterialTheme.typography.labelMedium, color = if (change.second) C.Accent else C.Text3)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What you should be able to lift in each rep zone, from your best estimated 1RM. */
@Composable
private fun GoalWeightsPanel(e1rm: Double, inc: Double) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Working weights by goal", style = MaterialTheme.typography.titleMedium, color = C.Text)
                Text("From your best estimated 1RM", style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
            Column(horizontalAlignment = Alignment.End) {
                Caption("Est. 1RM")
                Text("${fmtNum(Progression.roundTo(e1rm, 0.5))} kg", style = MaterialTheme.typography.titleLarge, color = C.Pink)
            }
        }
        Spacer(Modifier.height(12.dp))
        listOf(Goal.STRENGTH to 5, Goal.HYPERTROPHY to 10, Goal.ENDURANCE to 15).forEach { (g, reps) ->
            val w = Progression.roundTo(Progression.weightFor(e1rm, reps), inc)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GoalBadge(g)
                Spacer(Modifier.width(10.dp))
                Text("$reps reps", style = MaterialTheme.typography.labelLarge, color = C.Text2, modifier = Modifier.weight(1f))
                Text("≈ ${fmtNum(w)} kg", style = MaterialTheme.typography.titleMedium, color = C.Text)
            }
        }
    }
}

/** Plain explanation of the three rep zones. */
@Composable
private fun GoalGuidePanel() {
    Panel {
        Text("Rep zones", style = MaterialTheme.typography.titleMedium, color = C.Text)
        Spacer(Modifier.height(8.dp))
        Goal.values().forEach { g ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                GoalBadge(g)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(g.zone, style = MaterialTheme.typography.labelLarge, color = C.Text)
                    Text(g.blurb, style = MaterialTheme.typography.bodySmall, color = C.Text2)
                }
            }
        }
    }
}


@Composable
private fun FilterPill(text: String, on: Boolean, color: Color, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = if (on) se.myos.app.ui.C.OnAccent else C.Text2,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (on) C.Accent else C.Surface2)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

/** "+2.5 kg" / "+1 rep" / "−1 rep" against the same set last time, and whether it's an improvement. */
private fun setChange(type: TrackType, before: WSet, now: WSet): Pair<String, Boolean>? {
    val dw = (now.weight ?: 0.0) - (before.weight ?: 0.0)
    val dr = (now.reps ?: 0) - (before.reps ?: 0)
    val assisted = type == TrackType.ASSISTED
    return when {
        kotlin.math.abs(dw) >= 0.01 -> {
            val better = if (assisted) dw < 0 else dw > 0
            (if (dw > 0) "+" else "−") + fmtNum(kotlin.math.abs(dw)) + " kg" to better
        }
        dr != 0 -> (if (dr > 0) "+$dr" else "−${-dr}") + (if (kotlin.math.abs(dr) == 1) " rep" else " reps") to (dr > 0)
        else -> "same" to false
    }
}

/**
 * The last few sessions side by side, one bar per working set (height = weight, label = reps), so you can see
 * every set move, not just the top one.
 */
@Composable
private fun SetBySetPanel(type: TrackType, sessions: List<WExercise>) {
    val rows = sessions.map { e -> e.sets.filter { it.done && !it.warmup } }.filter { it.isNotEmpty() }.reversed() // oldest first
    if (rows.isEmpty()) return
    val maxW = rows.flatten().maxOf { it.weight ?: 0.0 }.coerceAtLeast(1.0)
    Panel {
        Text("Set by set", style = MaterialTheme.typography.titleMedium, color = C.Text)
        Text("Each bar is one working set. Taller means heavier; the number is reps.", style = MaterialTheme.typography.bodySmall, color = C.Text2)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            rows.forEachIndexed { i, sets ->
                val latest = i == rows.lastIndex
                Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                    sets.forEach { s ->
                        val f = (((s.weight ?: 0.0) / maxW).toFloat()).coerceIn(0.08f, 1f)
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${s.reps ?: 0}", style = MaterialTheme.typography.labelSmall, color = if (latest) C.Text else C.Text3, maxLines = 1)
                            Box(
                                Modifier.fillMaxWidth().fillMaxHeight(f * 0.82f).clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                    .background(if (latest) C.Accent else C.Accent.copy(alpha = 0.35f)),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("${rows.size} sessions ago", style = MaterialTheme.typography.labelSmall, color = C.Text3, modifier = Modifier.weight(1f))
            Text("Last time · top ${fmtNum(rows.last().maxOf { it.weight ?: 0.0 })} kg", style = MaterialTheme.typography.labelSmall, color = C.Text2)
        }
    }
}
