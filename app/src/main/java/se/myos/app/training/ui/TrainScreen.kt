package se.myos.app.training.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import se.myos.app.ui.ctaGlow
import se.myos.app.ui.scrollEdge
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import se.myos.app.training.TrainingViewModel
import se.myos.app.training.Screen
import se.myos.app.training.data.Goal
import se.myos.app.training.data.Routine
import se.myos.app.training.logic.Stats
import se.myos.app.training.logic.WEEKLY_TARGET
import se.myos.app.training.logic.fmtDay
import java.time.LocalDate

private class StartRequest(val routine: Routine?)

@Composable
fun TrainScreen(vm: TrainingViewModel, padding: PaddingValues) {
    var pending by remember { mutableStateOf<StartRequest?>(null) }
    val start: (Routine?) -> Unit = { r ->
        if (vm.active != null) pending = StartRequest(r) else vm.startWorkout(r)
    }
    val next = vm.nextRoutine()
    val nextIndex = if (next == null) 0 else vm.routines.indexOfFirst { it.id == next.id }.coerceAtLeast(0)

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
                Caption(fmtDay(System.currentTimeMillis()))
                Text("Let's train", style = MaterialTheme.typography.headlineLarge, color = C.Text)
            }
        }
        item { WeekCard(vm) }
        if (next != null) item { UpNextCard(vm, next, G.routineColors(nextIndex)) { start(next) } }
        item {
            SecondaryButton("Start empty workout", onClick = { start(null) }, modifier = Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
        }
        item {
            SectionTitle("My routines") {
                TextButton(onClick = { vm.push(Screen.RoutineEdit(null)) }) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = C.Accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", color = C.Accent)
                }
            }
        }
        if (vm.routines.isEmpty()) {
            item { EmptyState("No routines yet", "Create a routine to start workouts with one tap.") }
        }
        itemsIndexed(vm.routines, key = { _, r -> r.id }) { i, r ->
            RoutineCard(vm, r, G.routineColors(i), onStart = { start(r) }, onEdit = { vm.push(Screen.RoutineEdit(r.id)) })
        }
    }

    val p = pending
    if (p != null) {
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = C.Surface,
            title = { Text("Workout in progress", color = C.Text) },
            text = { Text("You already have a workout running. Resume it, or discard it and start a new one?", color = C.Text2) },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    vm.discardWorkout()
                    vm.startWorkout(p.routine)
                }) { Text("Discard & start", color = C.Danger) }
            },
            dismissButton = {
                TextButton(onClick = {
                    pending = null
                    vm.push(Screen.Active)
                }) { Text("Resume", color = C.Accent) }
            },
        )
    }
}

@Composable
private fun WeekCard(vm: TrainingViewModel) {
    val monday = Stats.mondayOf(LocalDate.now())
    val days = Stats.trainedDays(vm.workouts, monday)
    val count = Stats.workoutsInWeek(vm.workouts, monday).size
    val streak = Stats.weekStreak(vm.workouts)
    val today = LocalDate.now().dayOfWeek.value - 1
    val labels = listOf("M", "T", "W", "T", "F", "S", "S")
    val frac = (count.toFloat() / WEEKLY_TARGET).coerceIn(0f, 1f)

    Panel(brush = G.card) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(78.dp)) {
                    val stroke = 9.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(C.Surface3, 0f, 360f, false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
                    if (frac > 0f) {
                        drawArc(
                            Brush.sweepGradient(se.myos.app.ui.gradColors(C.Accent).let { listOf(it[1], it[0], it[1]) }),
                            -90f, 360f * frac, false,
                            topLeft = Offset(inset, inset), size = arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$count", style = MaterialTheme.typography.headlineSmall, color = C.Text)
                    Text("of $WEEKLY_TARGET", style = MaterialTheme.typography.labelMedium, color = C.Text3)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Caption("This week")
                Text(
                    if (count >= WEEKLY_TARGET) "Week complete!" else "${WEEKLY_TARGET - count} to go",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (count >= WEEKLY_TARGET) C.Success else C.Text,
                )
                Spacer(Modifier.height(6.dp))
                if (streak > 0) Pill("$streak-week streak", color = C.Gold, background = C.Gold.copy(alpha = 0.14f))
                else Pill("Start a streak today", color = C.Text2)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEachIndexed { i, l ->
                val trained = i in days
                val isToday = i == today
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (trained) G.brand else Brush.linearGradient(listOf(C.Surface2, C.Surface2)))
                        .border(2.dp, if (isToday && !trained) C.Accent else Color.Transparent, RoundedCornerShape(50)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (trained) Icon(se.myos.app.ui.Ic.Check, contentDescription = "Trained", tint = se.myos.app.ui.C.OnAccent, modifier = Modifier.size(18.dp))
                    else Text(l, style = MaterialTheme.typography.labelLarge, color = if (isToday) C.Text else C.Text3)
                }
            }
        }
    }
}

/** Planned working sets per goal for a routine. */
private fun goalMix(r: Routine): List<Pair<Float, Brush>> = Goal.values().map { g ->
    r.exercises.filter { it.goal == g }.sumOf { it.sets }.toFloat() to goalBrush(g)
}

@Composable
private fun GoalMixLegend(r: Routine, textColor: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Goal.values().forEach { g ->
            val n = r.exercises.filter { it.goal == g }.sumOf { it.sets }
            if (n > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(goalColor(g)))
                    Spacer(Modifier.width(5.dp))
                    Text("${g.label} $n", style = MaterialTheme.typography.labelMedium, color = textColor)
                }
            }
        }
    }
}

@Composable
private fun UpNextCard(vm: TrainingViewModel, r: Routine, colors: List<Color>, onStart: () -> Unit) {
    val hs = se.myos.app.ui.LocalHaptics.current
    val sets = r.exercises.sumOf { it.sets }
    val estMin = r.exercises.sumOf { it.sets * (it.restSec + 40) } / 60
    val intensity = remember(r, vm.exercises) { normalized(routineMuscleSets(r, vm.exById)) }
    val shape = RoundedCornerShape(26.dp)

    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(C.Surface),
    ) {
        Column(Modifier.padding(18.dp)) {
        Row {
            Column(Modifier.weight(1f)) {
                Caption("Up next", color = colors.first())
                Spacer(Modifier.height(4.dp))
                Text(r.name, style = MaterialTheme.typography.headlineSmall, color = C.Text)
                if (r.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(r.subtitle, style = MaterialTheme.typography.bodyMedium, color = C.Text2)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("${r.exercises.size} ex")
                    Pill("$sets sets")
                    Pill("~$estMin min")
                }
            }
            Spacer(Modifier.width(8.dp))
            BodyMap(intensity, modifier = Modifier.width(104.dp), showLabels = false)
        }
        Spacer(Modifier.height(14.dp))
        GoalMixLegend(r, C.Text2)
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                // linear-gradient(135deg, #6366f1, #7c3aed), indigo glow, 18% white edge. The routine's own colour stays on the card's top line.
                .ctaGlow(RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(G.brand)
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                .clickable { hs.heavy(); onStart() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = se.myos.app.ui.C.OnAccent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(6.dp))
            Text("Start workout", style = MaterialTheme.typography.labelLarge, color = se.myos.app.ui.C.OnAccent)
        }
        }
    }
}

@Composable
private fun RoutineCard(vm: TrainingViewModel, r: Routine, colors: List<Color>, onStart: () -> Unit, onEdit: () -> Unit) {
    val names = r.exercises.mapNotNull { vm.exById[it.exerciseId]?.name }
    val preview = names.take(4).joinToString(" · ") + if (names.size > 4) "  +${names.size - 4}" else ""
    val sets = r.exercises.sumOf { it.sets }
    Panel(onClick = onStart, padding = PaddingValues(0.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.name, style = MaterialTheme.typography.titleMedium, color = C.Text)
                    Text("${r.exercises.size} exercises · $sets sets", style = MaterialTheme.typography.labelMedium, color = C.Text3)
                }
                IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit routine", tint = C.Text2) }
            }
            Spacer(Modifier.height(6.dp))
            Text(preview, style = MaterialTheme.typography.bodySmall, color = C.Text2, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 10.dp))
            Spacer(Modifier.height(12.dp))
            Box(Modifier.padding(end = 10.dp)) { SegmentBar(goalMix(r), h = 8) }
            Spacer(Modifier.height(8.dp))
            GoalMixLegend(r, C.Text2)
        }
    }
}
