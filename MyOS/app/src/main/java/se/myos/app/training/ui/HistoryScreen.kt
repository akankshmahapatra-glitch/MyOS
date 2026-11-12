package se.myos.app.training.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import se.myos.app.ui.scrollEdge
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import se.myos.app.training.TrainingViewModel
import se.myos.app.training.Screen
import se.myos.app.training.data.Workout
import se.myos.app.training.logic.PR
import se.myos.app.training.logic.Progression
import se.myos.app.training.logic.Stats
import se.myos.app.training.logic.fmtDayTime
import se.myos.app.training.logic.fmtDuration
import se.myos.app.training.logic.fmtMonth
import se.myos.app.training.logic.fmtNum
import se.myos.app.training.logic.fmtSet
import se.myos.app.training.logic.fmtVolume
import se.myos.app.training.data.TrackType

@Composable
fun HistoryScreen(vm: TrainingViewModel, padding: PaddingValues) {
    val prCounts = remember(vm.workouts) {
        vm.workouts.associate { it.id to Stats.prs(it, vm.workouts, vm.exById).size }
    }
    val grouped = remember(vm.workouts) { vm.workouts.groupBy { fmtMonth(it.startedAt) } }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyColumn(
        modifier = Modifier.scrollEdge { listState.canScrollBackward },
        state = listState,
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp,
            top = padding.calculateTopPadding() + 12.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("${vm.workouts.size} WORKOUTS LOGGED", style = MaterialTheme.typography.labelSmall, color = C.Text3)
                Text("History", style = MaterialTheme.typography.headlineLarge, color = C.Text)
            }
        }
        if (vm.workouts.isEmpty()) {
            item { EmptyState("No workouts yet", "Finish your first workout and it will show up here with stats and PRs.") }
        }
        grouped.forEach { (month, list) ->
            item(key = "m_$month") {
                Text(month, style = MaterialTheme.typography.labelSmall, color = C.Text3, modifier = Modifier.padding(top = 8.dp))
            }
            items(list, key = { it.id }) { w ->
                WorkoutCard(vm, w, prCounts[w.id] ?: 0) { vm.push(Screen.WorkoutDetail(w.id)) }
            }
        }
    }
}

@Composable
private fun WorkoutCard(vm: TrainingViewModel, w: Workout, prCount: Int, onClick: () -> Unit) {
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(G.brand))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(w.name, style = MaterialTheme.typography.titleMedium, color = C.Text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(fmtDayTime(w.startedAt), style = MaterialTheme.typography.bodySmall, color = C.Text2)
            }
            if (prCount > 0) Pill("$prCount PR${if (prCount > 1) "s" else ""}", color = C.Gold, background = C.Gold.copy(alpha = 0.12f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            MiniStat("Time", fmtDuration(Stats.duration(w)))
            MiniStat("Volume", fmtVolume(Stats.volume(w, vm.exById)))
            MiniStat("Sets", Stats.workingSets(w).toString())
        }
        Spacer(Modifier.height(10.dp))
        w.exercises.take(5).forEach { e ->
            val ex = vm.exById[e.exerciseId]
            val n = e.sets.count { !it.warmup }
            Text(
                "$n × ${ex?.name ?: "Exercise"}",
                style = MaterialTheme.typography.bodySmall,
                color = C.Text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (w.exercises.size > 5) Text("+${w.exercises.size - 5} more", style = MaterialTheme.typography.bodySmall, color = C.Text3)
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = C.Text3)
        Text(value, style = MaterialTheme.typography.titleMedium, color = C.Text)
    }
}

@Composable
fun WorkoutDetailScreen(vm: TrainingViewModel, id: String, justFinished: Boolean) {
    val w = vm.workouts.firstOrNull { it.id == id }
    if (w == null) {
        LaunchedEffect(Unit) { vm.pop() }
        return
    }
    val prs: List<PR> = remember(w, vm.workouts) { Stats.prs(w, vm.workouts, vm.exById) }
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopBar(if (justFinished) "Workout saved" else w.name, onBack = { vm.pop() }) {
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = C.Text2) }
            }
        },
    ) { pad ->
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (justFinished) {
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(C.Accent)
                            .padding(20.dp),
                    ) {
                        Text("Nice work", style = MaterialTheme.typography.labelMedium, color = se.myos.app.ui.C.OnAccent.copy(alpha = 0.7f))
                        Spacer(Modifier.height(4.dp))
                        Text(w.name, style = MaterialTheme.typography.headlineSmall, color = se.myos.app.ui.C.OnAccent)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (prs.isEmpty()) "Logged. Next time you get exact targets to beat."
                            else "You set ${prs.size} personal record${if (prs.size > 1) "s" else ""} today.",
                            style = MaterialTheme.typography.bodyMedium, color = se.myos.app.ui.C.OnAccent.copy(alpha = 0.85f),
                        )
                    }
                }
            } else {
                item { Text(fmtDayTime(w.startedAt), style = MaterialTheme.typography.bodyMedium, color = C.Text2) }
            }
            item {
                StatRow {
                    StatTile("Duration", fmtDuration(Stats.duration(w)), Modifier.weight(1f))
                    StatTile("Volume", fmtVolume(Stats.volume(w, vm.exById)), Modifier.weight(1f))
                    StatTile("Sets", Stats.workingSets(w).toString(), Modifier.weight(1f))
                }
            }
            item {
                Panel(brush = G.card) {
                    Text("Muscles worked", style = MaterialTheme.typography.titleMedium, color = C.Text)
                    Spacer(Modifier.height(12.dp))
                    BodyMap(normalized(Stats.muscleSets(listOf(w), vm.exById)), Modifier.padding(horizontal = 30.dp))
                }
            }
            if (prs.isNotEmpty()) {
                item {
                    Panel(color = C.Gold.copy(alpha = 0.10f), border = C.Gold.copy(alpha = 0.35f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = C.Gold, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Personal records", style = MaterialTheme.typography.titleMedium, color = C.Gold)
                        }
                        Spacer(Modifier.height(8.dp))
                        prs.forEach { pr ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                Text(pr.exerciseName, style = MaterialTheme.typography.bodyMedium, color = C.Text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${pr.label}: ${pr.value}", style = MaterialTheme.typography.bodySmall, color = C.Gold)
                            }
                        }
                    }
                }
            }
            items(w.exercises, key = { it.uid }) { e ->
                val ex = vm.exById[e.exerciseId]
                Panel(onClick = { if (ex != null) vm.push(Screen.ExerciseDetail(ex.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ex?.name ?: "Exercise", style = MaterialTheme.typography.titleMedium, color = C.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        GoalBadge(e.goal)
                    }
                    Spacer(Modifier.height(8.dp))
                    var n = 0
                    e.sets.forEach { s ->
                        val label = if (s.warmup) "W" else { n++; n.toString() }
                        val type = ex?.type ?: TrackType.WEIGHT_REPS
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (s.warmup) C.Warn.copy(alpha = 0.16f) else C.Surface2),
                                contentAlignment = Alignment.Center,
                            ) { Text(label, style = MaterialTheme.typography.labelMedium, color = if (s.warmup) C.Warn else C.Text2) }
                            Spacer(Modifier.width(12.dp))
                            Text(fmtSet(type, s.weight, s.reps), style = MaterialTheme.typography.bodyMedium, color = C.Text, modifier = Modifier.weight(1f))
                            if (type == TrackType.WEIGHT_REPS && !s.warmup) {
                                val e1 = Progression.e1rm(s.weight ?: 0.0, s.reps ?: 0)
                                if (e1 > 0) Text("e1RM ${fmtNum(e1)}", style = MaterialTheme.typography.bodySmall, color = C.Text3)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = C.Surface,
            title = { Text("Delete workout?", color = C.Text) },
            text = { Text("This removes it from history, stats and progression.", color = C.Text2) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.pop()
                    vm.deleteWorkout(id)
                }) { Text("Delete", color = C.Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = C.Text2) } },
        )
    }
}

