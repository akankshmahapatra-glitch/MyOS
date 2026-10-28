package se.myos.app.training.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import se.myos.app.training.TrainingViewModel
import se.myos.app.training.data.Goal
import se.myos.app.training.data.Ids
import se.myos.app.training.data.Routine
import se.myos.app.training.data.RoutineExercise
import se.myos.app.training.data.TrackType
import se.myos.app.training.data.unit2
import se.myos.app.training.logic.fmtClock

@Composable
fun RoutineEditScreen(vm: TrainingViewModel, id: String?) {
    val original = remember(id) { id?.let { rid -> vm.routines.firstOrNull { it.id == rid } } }
    var name by remember { mutableStateOf(original?.name ?: "") }
    var subtitle by remember { mutableStateOf(original?.subtitle ?: "") }
    val rows = remember { mutableStateListOf<RoutineExercise>().apply { addAll(original?.exercises ?: emptyList()) } }
    var showPicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun save() {
        vm.saveRoutine(
            Routine(
                id = original?.id ?: Ids.uuid(),
                name = name.trim(),
                subtitle = subtitle.trim(),
                exercises = rows.toList(),
            ),
        )
        vm.pop()
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopBar(if (original == null) "New routine" else "Edit routine", onBack = { vm.pop() }) {
                TextButton(onClick = { save() }, enabled = name.isNotBlank()) {
                    Text("Save", color = if (name.isNotBlank()) C.Accent else C.Text3, fontWeight = FontWeight.Bold)
                }
            }
        },
    ) { pad ->
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine name") },
                    singleLine = true,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Description (optional)") },
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (original != null) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip("Move routine up", false) { vm.moveRoutine(original.id, -1) }
                        SelectChip("Move down", false) { vm.moveRoutine(original.id, 1) }
                    }
                }
            }
            item { SectionTitle("${rows.size} exercises") }
            itemsIndexed(rows) { i, re ->
                val ex = vm.exById[re.exerciseId]
                val isTime = ex?.type == TrackType.TIME
                val unit = ex?.type?.unit2() ?: ""
                Panel(padding = PaddingValues(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            ex?.name ?: "Unknown exercise",
                            style = MaterialTheme.typography.titleMedium,
                            color = C.Text,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { if (i > 0) { val t = rows[i - 1]; rows[i - 1] = rows[i]; rows[i] = t } }, enabled = i > 0) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move up", tint = if (i > 0) C.Text2 else C.Text3)
                        }
                        IconButton(onClick = { if (i < rows.lastIndex) { val t = rows[i + 1]; rows[i + 1] = rows[i]; rows[i] = t } }, enabled = i < rows.lastIndex) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move down", tint = if (i < rows.lastIndex) C.Text2 else C.Text3)
                        }
                        IconButton(onClick = { rows.removeAt(i) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove", tint = C.Danger)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.padding(end = 10.dp)) {
                        GoalSelector(re.goal) { g ->
                            val range = g.range(ex?.type ?: TrackType.WEIGHT_REPS)
                            rows[i] = re.copy(
                                goal = g,
                                repMin = range.first,
                                repMax = range.second,
                                restSec = if (ex != null) vm.restFor(ex, g) else g.restSec,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.padding(end = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Stepper("Sets", "${re.sets}", Modifier.weight(1f),
                            onMinus = { rows[i] = re.copy(sets = (re.sets - 1).coerceAtLeast(1)) },
                            onPlus = { rows[i] = re.copy(sets = (re.sets + 1).coerceAtMost(10)) })
                        Stepper("Min$unit", "${re.repMin}", Modifier.weight(1f),
                            onMinus = { rows[i] = re.copy(repMin = (re.repMin - if (isTime) 5 else 1).coerceAtLeast(1)) },
                            onPlus = {
                                val v = re.repMin + if (isTime) 5 else 1
                                rows[i] = re.copy(repMin = v, repMax = maxOf(re.repMax, v))
                            })
                        Stepper("Max$unit", "${re.repMax}", Modifier.weight(1f),
                            onMinus = {
                                val v = (re.repMax - if (isTime) 5 else 1).coerceAtLeast(1)
                                rows[i] = re.copy(repMax = v, repMin = minOf(re.repMin, v))
                            },
                            onPlus = { rows[i] = re.copy(repMax = re.repMax + if (isTime) 5 else 1) })
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.padding(end = 10.dp)) {
                        Stepper("Rest", if (re.restSec == 0) "Off" else fmtClock(re.restSec.toLong()), Modifier.fillMaxWidth(),
                            onMinus = { rows[i] = re.copy(restSec = (re.restSec - 15).coerceAtLeast(0)) },
                            onPlus = { rows[i] = re.copy(restSec = (re.restSec + 15).coerceAtMost(600)) })
                    }
                }
            }
            item {
                PrimaryButton("Add exercise", onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
            }
            if (original != null) {
                item {
                    TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Delete routine", color = C.Danger)
                    }
                }
            }
        }
    }

    if (showPicker) {
        ExercisePickerDialog(vm, onDismiss = { showPicker = false }) { exId ->
            val ex = vm.exById[exId]
            val goal = Goal.HYPERTROPHY
            val (lo, hi) = goal.range(ex?.type ?: TrackType.WEIGHT_REPS)
            rows.add(
                RoutineExercise(
                    exerciseId = exId,
                    sets = 3,
                    repMin = lo,
                    repMax = hi,
                    restSec = if (ex != null) vm.restFor(ex, goal) else goal.restSec,
                    goal = goal,
                ),
            )
            showPicker = false
        }
    }

    if (confirmDelete && original != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = C.Surface,
            title = { Text("Delete routine?", color = C.Text) },
            text = { Text("Your past workouts stay in history.", color = C.Text2) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteRoutine(original.id)
                    vm.pop()
                }) { Text("Delete", color = C.Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = C.Text2) } },
        )
    }
}

@Composable
private fun Stepper(label: String, value: String, modifier: Modifier, onMinus: () -> Unit, onPlus: () -> Unit) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = C.Text3)
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.Surface2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepBtn("−", onMinus)
            Text(value, style = MaterialTheme.typography.titleMedium, color = C.Text, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            StepBtn("+", onPlus)
        }
    }
}

@Composable
private fun StepBtn(text: String, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = C.Accent)
    }
}

