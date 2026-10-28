package se.myos.app.training.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import se.myos.app.ui.canvasBg
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import se.myos.app.training.TrainingViewModel
import se.myos.app.training.data.Equipment
import se.myos.app.training.data.Exercise
import se.myos.app.training.data.Muscle
import se.myos.app.training.data.TrackType
import se.myos.app.training.data.label

/** Full-screen searchable exercise list with muscle + equipment filters and "create custom". */
@Composable
fun ExercisePickerDialog(vm: TrainingViewModel, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf<Muscle?>(null) }
    var equipment by remember { mutableStateOf<Equipment?>(null) }
    var creating by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<Exercise?>(null) }

    // Recently used exercises first, then alphabetical.
    val lastUsed = remember(vm.workouts) {
        val m = mutableMapOf<String, Long>()
        vm.workouts.forEach { w -> w.exercises.forEach { e -> if (!m.containsKey(e.exerciseId)) m[e.exerciseId] = w.startedAt } }
        m
    }
    val q = query.trim()
    val mf: Muscle? = muscle
    val ef: Equipment? = equipment
    val list = vm.exercises
        .filter { mf == null || it.muscle == mf || mf in it.secondary }
        .filter { ef == null || it.equipment == ef }
        .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) || it.muscle.label.contains(q, ignoreCase = true) }
        .sortedWith(
            compareByDescending<Exercise> { if (mf != null && it.muscle == mf) 1 else 0 }
                .thenByDescending { lastUsed[it.id] ?: 0L }
                .thenBy { it.name },
        )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().canvasBg().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close", tint = C.Text) }
                Column(Modifier.weight(1f)) {
                    Text("Add exercise", style = MaterialTheme.typography.titleLarge, color = C.Text)
                    Text("${list.size} of ${vm.exercises.size}", style = MaterialTheme.typography.labelMedium, color = C.Text3)
                }
                TextButton(onClick = { creating = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = C.Pink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Custom", color = C.Pink)
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search exercises or muscles", color = C.Text3) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = C.Text3) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { SelectChip("All muscles", muscle == null) { muscle = null } }
                items(Muscle.values().toList()) { m ->
                    SelectChip(m.label, muscle == m, selectedBrush = solidBrush(muscleColor(m))) { muscle = if (muscle == m) null else m }
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { SelectChip("Any equipment", equipment == null, selectedBrush = G.cool) { equipment = null } }
                items(Equipment.values().toList()) { eq ->
                    SelectChip(eq.label, equipment == eq, selectedBrush = G.cool) { equipment = if (equipment == eq) null else eq }
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.id }) { ex ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(C.Surface)
                            .clickable { onPick(ex.id) }
                            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExerciseAvatar(ex.name, ex.muscle, equipment = ex.equipment)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(ex.name, style = MaterialTheme.typography.titleSmall, color = C.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${ex.muscle.label} · ${ex.equipment.label}", style = MaterialTheme.typography.labelMedium, color = C.Text2, maxLines = 1)
                        }
                        if (lastUsed.containsKey(ex.id)) Pill("Used", color = C.Cyan, background = C.Cyan.copy(alpha = 0.12f))
                        IconButton(onClick = { info = ex }) {
                            Icon(Icons.Filled.Info, contentDescription = "About ${ex.name}", tint = C.Text3)
                        }
                    }
                }
                if (list.isEmpty()) {
                    item {
                        EmptyState("No match", if (q.isEmpty()) "Try another filter." else "Try another search, or create \"$q\" as a custom exercise.")
                    }
                }
            }
        }
    }

    if (creating) {
        CreateExerciseDialog(initialName = q, onDismiss = { creating = false }) { name, m, t, eq ->
            val id = vm.createExercise(name, m, t, eq)
            creating = false
            onPick(id)
        }
    }

    val i = info
    if (i != null) {
        ExerciseInfoDialog(i, onDismiss = { info = null }, actionLabel = "Add to workout") {
            info = null
            onPick(i.id)
        }
    }
}

private fun solidBrush(c: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.Brush =
    androidx.compose.ui.graphics.SolidColor(c)

/** Muscles + form cue for one exercise. */
@Composable
fun ExerciseInfoDialog(ex: Exercise, onDismiss: () -> Unit, actionLabel: String? = null, onAction: () -> Unit = {}) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Surface,
        title = { Text(ex.name, color = C.Text, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ExerciseVisual(ex)
            }
        },
        confirmButton = {
            if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel, color = C.Pink) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = C.Text2) } },
    )
}

/** Body map + muscles + equipment + cue. Shared by the info dialog and the exercise screen. */
@Composable
fun ExerciseVisual(ex: Exercise) {
    BodyMap(exerciseIntensity(ex), Modifier.padding(horizontal = 24.dp))
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        MapKey("Primary", heatColor(1f))
        if (ex.secondary.isNotEmpty()) MapKey("Secondary", heatColor(0.45f))
    }
    Spacer(Modifier.height(12.dp))
    Caption("Primary")
    Spacer(Modifier.height(4.dp))
    MuscleTag(ex.muscle)
    if (ex.secondary.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        Caption("Also works")
        Spacer(Modifier.height(4.dp))
        Text(ex.secondary.joinToString(" · ") { it.label }, style = MaterialTheme.typography.bodyMedium, color = C.Text2)
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill(ex.equipment.label, color = C.Cyan, background = C.Cyan.copy(alpha = 0.12f))
        Pill(ex.type.label(), color = C.Text2)
    }
    if (ex.cue.isNotBlank()) {
        Spacer(Modifier.height(12.dp))
        Caption("How to")
        Spacer(Modifier.height(4.dp))
        Text(ex.cue, style = MaterialTheme.typography.bodyMedium, color = C.Text)
    }
}

@Composable
private fun CreateExerciseDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onCreate: (String, Muscle, TrackType, Equipment) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var muscle by remember { mutableStateOf(Muscle.CHEST) }
    var type by remember { mutableStateOf(TrackType.WEIGHT_REPS) }
    var equipment by remember { mutableStateOf(Equipment.DUMBBELL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Surface,
        title = { Text("Custom exercise", color = C.Text) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(14.dp))
                Caption("Main muscle")
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Muscle.values().toList()) { m -> SelectChip(m.label, muscle == m) { muscle = m } }
                }
                Spacer(Modifier.height(14.dp))
                Caption("Equipment")
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Equipment.values().toList()) { eq -> SelectChip(eq.label, equipment == eq, selectedBrush = G.cool) { equipment = eq } }
                }
                Spacer(Modifier.height(14.dp))
                Caption("Tracking")
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TrackType.values().toList()) { t -> SelectChip(t.label(), type == t, selectedBrush = G.sunset) { type = t } }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onCreate(name, muscle, type, equipment) }, enabled = name.isNotBlank()) {
                Text("Create", color = if (name.isNotBlank()) C.Pink else C.Text3)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = C.Text2) } },
    )
}
