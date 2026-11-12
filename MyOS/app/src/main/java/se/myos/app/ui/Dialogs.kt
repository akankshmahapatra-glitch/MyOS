package se.myos.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import se.myos.app.data.BodyGoal
import se.myos.app.data.Run
import se.myos.app.data.SleepNight
import se.myos.app.data.SleepTarget
import se.myos.app.data.WeighIn
import se.myos.app.logic.Fmt
import se.myos.app.logic.RunPlan
import se.myos.app.logic.Scores
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private fun Double?.str(): String = this?.let { if (it == Math.floor(it) && it < 1000) it.toInt().toString() else it.toString() } ?: ""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate, onChange: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable { open = true }) {
        OutlinedTextField(
            value = Fmt.weekday(date) + " " + date.year,
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Outlined.CalendarMonth, null) },
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = C.Text, disabledBorderColor = C.Outline, disabledLabelColor = C.Text3,
                disabledTrailingIconColor = C.Text2,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun DialogShell(
    title: String,
    onDismiss: () -> Unit,
    onSave: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Surface,
        title = { Text(title, color = C.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
        },
        confirmButton = {
            val h = LocalHaptics.current
            TextButton(onClick = { h.confirm(); onSave?.invoke() }, enabled = onSave != null) { Text("Save", color = if (onSave != null) C.Accent else C.Text3) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    val hd = LocalHaptics.current
                    TextButton(onClick = { hd.reject(); if (confirmDelete) onDelete() else confirmDelete = true }) {
                        Text(if (confirmDelete) "Tap again to delete" else "Delete", color = C.Bad)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel", color = C.Text2) }
            }
        },
    )
}

@Composable
fun WeighInDialog(initial: WeighIn?, goal: BodyGoal?, onSave: (WeighIn) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var date by remember { mutableStateOf(initial?.date ?: LocalDate.now()) }
    var weight by remember { mutableStateOf(initial?.weight.str()) }
    var bf by remember { mutableStateOf(initial?.bodyFat.str()) }
    var muscle by remember { mutableStateOf(initial?.muscle.str()) }
    var waist by remember { mutableStateOf(initial?.waist.str()) }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    val draft = WeighIn(
        id = initial?.id ?: se.myos.app.data.newId(), date = date,
        weight = Fmt.num(weight), bodyFat = Fmt.num(bf), muscle = Fmt.num(muscle), waist = Fmt.num(waist),
        note = note.trim(),
        fromHealth = false,
        // An estimated muscle value stays marked as estimated unless you change it.
        muscleEstimated = initial?.muscleEstimated == true && Fmt.num(muscle) == initial.muscle,
    )
    val valid = draft.weight != null || draft.bodyFat != null || draft.muscle != null || draft.waist != null
    DialogShell(
        title = if (initial == null) "New weigh-in" else "Edit weigh-in",
        onDismiss = onDismiss,
        onSave = if (valid) ({ onSave(draft) }) else null,
        onDelete = onDelete,
    ) {
        DateField("Date", date) { date = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Weight", weight, { weight = it }, Modifier.weight(1f), suffix = "kg", number = true)
            Field("Body fat", bf, { bf = it }, Modifier.weight(1f), suffix = "%", number = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Muscle (watch)", muscle, { muscle = it }, Modifier.weight(1f), suffix = "kg", number = true)
            Field("Waist", waist, { waist = it }, Modifier.weight(1f), suffix = "cm", number = true)
        }
        Field("Note", note, { note = it }, singleLine = false)
        if (valid && goal != null) {
            val b = Scores.bars(draft, goal)
            Text("Preview", style = MaterialTheme.typography.labelSmall, color = C.Text3)
            GoalBar("Weight", b.weight, C.Weight, "${Fmt.one(draft.weight)} → ${Fmt.one(goal.goalWeight)} kg")
            GoalBar("Body fat", b.bodyFat, C.Fat, "${Fmt.one(draft.bodyFat)} → ${Fmt.one(goal.goalBodyFat)}%")
            MonitorRow("Muscle", draft.muscle?.let { "${Fmt.one(it)} kg" } ?: "—", if (goal.muscleFloor > 0) "watch it stays above ${Fmt.one(goal.muscleFloor)} kg" else "", C.Muscle)
        }
        if (initial?.fromHealth == true) {
            Text("From Health Connect. Once you save here, syncs won't overwrite these values.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
        }
    }
}

@Composable
fun SleepDialog(initial: SleepNight?, target: SleepTarget, onSave: (SleepNight) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var date by remember { mutableStateOf(initial?.date ?: LocalDate.now()) }
    var bed by remember { mutableStateOf(initial?.bedMin?.let { Fmt.clock(it) } ?: "") }
    var wake by remember { mutableStateOf(initial?.wakeMin?.let { Fmt.clock(it) } ?: "") }
    // Only show hours as typed if they differ from what the times give (e.g. Health Connect minus awake time).
    var hours by remember { mutableStateOf(initial?.hours?.let { Math.round(it * 100) / 100.0 }.str()) }

    val draft = SleepNight(
        id = initial?.id ?: se.myos.app.data.newId(), date = date,
        bedMin = Fmt.parseClock(bed), wakeMin = Fmt.parseClock(wake), hours = Fmt.num(hours), fromHealth = false,
    )
    val score = Scores.sleepScore(draft, target)
    val badTime = (bed.isNotBlank() && draft.bedMin == null) || (wake.isNotBlank() && draft.wakeMin == null)
    DialogShell(
        title = if (initial == null) "Log sleep" else "Edit sleep",
        onDismiss = onDismiss,
        onSave = if (score != null && !badTime) ({ onSave(draft) }) else null,
        onDelete = onDelete,
    ) {
        DateField("Morning of", date) { date = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Fell asleep", bed, { bed = it }, Modifier.weight(1f), placeholder = "00:30")
            Field("Woke up", wake, { wake = it }, Modifier.weight(1f), placeholder = "08:00")
        }
        Field("Hours asleep (optional)", hours, { hours = it }, suffix = "h", number = true,
            placeholder = Scores.sleepHours(draft.copy(hours = null))?.let { Fmt.one(it) } ?: "7.5")
        if (badTime) Text("Use 24-hour time, like 23:45 or 07:30.", style = MaterialTheme.typography.bodySmall, color = C.Bad)
        GoalBar(
            "Sleep score", score?.div(100.0), C.Sleep,
            if (score == null) "Add times or hours" else "$score/100 · ${Fmt.hours(Scores.sleepHours(draft))}",
        )
        Text(
            "100 = ${Fmt.one(target.hours)} h, asleep at ${Fmt.clock(target.bedMin)}, up at ${Fmt.clock(target.wakeMin)}. " +
                "60% is duration, 40% is timing.",
            style = MaterialTheme.typography.bodySmall, color = C.Text3,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunDialog(initial: Run?, runGoal: se.myos.app.data.RunGoal?, onSave: (Run) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var date by remember { mutableStateOf(initial?.date ?: LocalDate.now()) }
    var km by remember { mutableStateOf(initial?.km?.toString() ?: "5") }
    var time by remember { mutableStateOf(initial?.seconds?.let { Fmt.duration(it) } ?: "") }
    var test by remember { mutableStateOf(initial?.test ?: false) }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    val kmV = Fmt.num(km)
    val sec = Fmt.parseDuration(time)
    val draft = if (kmV != null && sec != null && kmV > 0 && sec > 0)
        Run(id = initial?.id ?: se.myos.app.data.newId(), date = date, km = kmV, seconds = sec, test = test,
            note = note.trim(), healthId = initial?.healthId) else null

    DialogShell(
        title = if (initial == null) "Log run" else "Edit run",
        onDismiss = onDismiss,
        onSave = draft?.let { { onSave(it) } },
        onDelete = onDelete,
    ) {
        DateField("Date", date) { date = it }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("5k" to "5", "10k" to "10", "Half" to "21.1").forEach { (label, v) ->
                FilterChip(
                    selected = km == v, onClick = { km = v }, label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Run.copy(alpha = 0.2f), selectedLabelColor = C.Run),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Distance", km, { km = it }, Modifier.weight(1f), suffix = "km", number = true)
            Field("Time", time, { time = it }, Modifier.weight(1f), placeholder = "26:30")
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { test = !test }) {
            Checkbox(test, { test = it }, colors = CheckboxDefaults.colors(checkedColor = C.Run))
            Text("All-out test run", color = C.Text)
        }
        Field("Note", note, { note = it }, singleLine = false)
        if (draft != null) {
            val tgt = RunPlan.target(draft, runGoal)
            Text(
                "${Fmt.pace(draft.km, draft.seconds)} · ${Fmt.one(RunPlan.kmh(draft.km, draft.seconds))} km/h" +
                    (tgt?.let { " · target ${Fmt.duration(it)}" } ?: ""),
                style = MaterialTheme.typography.bodyMedium, color = C.Text2,
            )
        } else if (time.isNotBlank()) {
            Text("Time as mm:ss, or h:mm:ss for a half.", style = MaterialTheme.typography.bodySmall, color = C.Bad)
        }
    }
}
