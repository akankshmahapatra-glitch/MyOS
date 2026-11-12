package se.myos.app.training.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import se.myos.app.training.TrainingViewModel
import se.myos.app.training.Screen
import se.myos.app.training.data.Exercise
import se.myos.app.training.data.TrackType
import se.myos.app.training.data.WExercise
import se.myos.app.training.data.WSet
import se.myos.app.training.data.countLabel
import se.myos.app.training.data.countStep
import se.myos.app.training.data.loadLabel
import se.myos.app.training.data.unit2
import se.myos.app.training.data.usesLoad
import se.myos.app.training.logic.Progression
import se.myos.app.training.logic.Stats
import se.myos.app.training.logic.SuggestKind
import se.myos.app.training.logic.Suggestion
import se.myos.app.training.logic.fmtClock
import se.myos.app.training.logic.fmtNum
import se.myos.app.training.logic.fmtSet
import se.myos.app.training.logic.fmtSetShort
import se.myos.app.training.logic.fmtVolume
import se.myos.app.training.logic.parseNum

private val REST_PRESETS = listOf(0, 30, 45, 60, 75, 90, 105, 120, 150, 180, 240, 300)

/** Which set is open in the editor. */
private data class Focus(val uid: Long, val setId: Long)

/** Values a set will be logged with if you don't change anything. */
private data class Hint(val weight: Double?, val reps: Int)

@Composable
fun WorkoutScreen(vm: TrainingViewModel) {
    val hw = se.myos.app.ui.LocalHaptics.current
    val w = vm.active
    if (w == null) {
        LaunchedEffect(Unit) { vm.pop() }
        return
    }

    // Keep the screen awake while training.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }

    var showPicker by remember { mutableStateOf(false) }
    var showFinish by remember { mutableStateOf(false) }
    var showDiscard by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var explicitFocus by remember { mutableStateOf<Focus?>(null) }

    // The open set: the one you tapped, otherwise the first unfinished set of the workout.
    val focus: Focus? = explicitFocus?.takeIf { f ->
        w.exercises.any { e -> e.uid == f.uid && e.sets.any { it.id == f.setId } }
    } ?: w.exercises.firstNotNullOfOrNull { e -> e.sets.firstOrNull { !it.done }?.let { Focus(e.uid, it.id) } }

    val doneSets = w.exercises.sumOf { e -> e.sets.count { it.done && !it.warmup } }
    val totalSets = w.exercises.sumOf { e -> e.sets.count { !it.warmup } }
    val volume = Stats.volume(w, vm.exById)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopBar(title = w.name, onBack = { vm.pop() }) {
                PrimaryButton(
                    "Finish",
                    onClick = { showFinish = true },
                    modifier = Modifier.padding(end = 10.dp),
                    brush = G.success,
                    h = 40.dp,
                )
            }
        },
        bottomBar = { RestBar(vm, now) },
    ) { pad ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 12.dp, end = 12.dp,
                top = pad.calculateTopPadding() + 4.dp,
                bottom = pad.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Panel(brush = G.card, padding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Caption("Duration")
                            Text(fmtClock((now - w.startedAt) / 1000), style = MaterialTheme.typography.headlineMedium, color = C.Text)
                        }
                        Column(Modifier.weight(1f)) {
                            Caption("Volume")
                            Text(fmtVolume(volume), style = MaterialTheme.typography.titleLarge, color = C.Text)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Caption("Sets")
                            Text("$doneSets/$totalSets", style = MaterialTheme.typography.titleLarge, color = C.Success)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    ProgressBar(if (totalSets == 0) 0f else doneSets.toFloat() / totalSets, brush = G.success)
                    Spacer(Modifier.height(8.dp))
                    Row {
                        Text(
                            "Rename",
                            style = MaterialTheme.typography.labelMedium,
                            color = C.Text3,
                            modifier = Modifier.clickable { showRename = true }.padding(vertical = 4.dp),
                        )
                    }
                }
            }
            if (w.exercises.isEmpty()) {
                item { EmptyState("Empty workout", "Add your first exercise to get going.") }
            }
            items(w.exercises, key = { it.uid }) { we ->
                ExerciseCard(
                    vm = vm,
                    we = we,
                    focusedSetId = focus?.takeIf { it.uid == we.uid }?.setId,
                    isFirst = we.uid == w.exercises.first().uid,
                    isLast = we.uid == w.exercises.last().uid,
                    onFocus = { setId -> explicitFocus = Focus(we.uid, setId) },
                    onLogged = { setId ->
                        val next = we.sets.firstOrNull { !it.done && it.id != setId }
                        explicitFocus = if (next != null) Focus(we.uid, next.id) else null
                    },
                    onClose = { explicitFocus = null },
                )
            }
            item {
                PrimaryButton("Add exercise", onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
            }
            item {
                TextButton(onClick = { showDiscard = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Discard workout", color = C.Danger)
                }
            }
        }
    }

    if (showPicker) {
        ExercisePickerDialog(vm, onDismiss = { showPicker = false }) { id ->
            vm.addExerciseToActive(id)
            showPicker = false
        }
    }

    if (showFinish) {
        FinishDialog(vm, w, now, doneSets, volume, onDismiss = { showFinish = false }, onSave = { start, end ->
            hw.heavy(); showFinish = false; vm.finishWorkout(start, end)
        }, onDiscard = { hw.reject(); showFinish = false; vm.discardWorkout() })
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            containerColor = C.Surface,
            title = { Text("Discard workout?", color = C.Text) },
            text = { Text("Everything logged in this session will be lost.", color = C.Text2) },
            confirmButton = { TextButton(onClick = { hw.reject(); showDiscard = false; vm.discardWorkout() }) { Text("Discard", color = C.Danger) } },
            dismissButton = { TextButton(onClick = { showDiscard = false }) { Text("Cancel", color = C.Text2) } },
        )
    }

    if (showRename) {
        var name by remember { mutableStateOf(w.name) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            containerColor = C.Surface,
            title = { Text("Workout name", color = C.Text) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, colors = fieldColors())
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) vm.renameActive(name.trim())
                    showRename = false
                }) { Text("Save", color = C.Accent) }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancel", color = C.Text2) } },
        )
    }
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = C.Text,
    unfocusedTextColor = C.Text,
    focusedBorderColor = C.Accent,
    unfocusedBorderColor = C.Outline,
    cursorColor = C.Accent,
    focusedLabelColor = C.Accent,
    unfocusedLabelColor = C.Text3,
    focusedContainerColor = C.Surface2,
    unfocusedContainerColor = C.Surface2,
)

// ---------------------------------------------------------------------------------------------
// Exercise card
// ---------------------------------------------------------------------------------------------

/** Pre-filled values for every set of an exercise, in order. */
private fun computeHints(ex: Exercise, we: WExercise, suggestion: Suggestion?, prev: List<WSet>): List<Hint> {
    val type = ex.type
    val prevWarm = prev.filter { it.warmup }
    val prevWork = prev.filter { !it.warmup }
    val inc = if (ex.increment > 0) ex.increment else 2.5
    val firstTarget = suggestion?.weight ?: prevWork.firstOrNull()?.weight
    var warmIdx = 0
    var workIdx = 0
    var carry: Double? = null // weight of the last logged working set this session
    val out = mutableListOf<Hint>()
    for (s in we.sets) {
        if (s.warmup) {
            val p = prevWarm.getOrNull(warmIdx)
            warmIdx++
            val w = p?.weight ?: when {
                firstTarget == null || firstTarget <= 0.0 -> null
                type == TrackType.ASSISTED -> firstTarget + inc * 2
                type.usesLoad() -> Progression.roundTo(firstTarget * 0.5, inc)
                else -> null
            }
            val r = p?.reps ?: if (type == TrackType.TIME || type == TrackType.WEIGHT_DISTANCE) we.repMin else 8
            out += Hint(w, r)
        } else {
            val p = prevWork.getOrNull(workIdx)
            workIdx++
            // Ramped sets get their own target; otherwise follow the weight you just used.
            val t = suggestion?.forSet(workIdx - 1)
            val w = t?.weight ?: carry ?: suggestion?.weight ?: p?.weight
            val r = t?.reps ?: suggestion?.reps ?: p?.reps ?: we.repMin
            out += Hint(w, r)
            if (s.done) carry = s.weight
        }
    }
    return out
}

@Composable
private fun ExerciseCard(
    vm: TrainingViewModel,
    we: WExercise,
    focusedSetId: Long?,
    isFirst: Boolean,
    isLast: Boolean,
    onFocus: (Long) -> Unit,
    onLogged: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val hw2 = se.myos.app.ui.LocalHaptics.current
    val ex = vm.exById[we.exerciseId] ?: return
    val type = ex.type
    val history = remember(we.exerciseId, vm.workouts) { vm.sessionsFor(we.exerciseId) }
    val prev = history.firstOrNull()?.second?.sets.orEmpty()
    val prevWarm = prev.filter { it.warmup }
    val prevWork = prev.filter { !it.warmup }
    val suggestion = remember(history, we.goal, we.repMin, we.repMax) {
        vm.suggestionFor(we.exerciseId, we.goal, we.repMin, we.repMax)
    }
    val hints = computeHints(ex, we, suggestion, prev)

    var menu by remember { mutableStateOf(false) }
    var targetDialog by remember { mutableStateOf(false) }
    var plateDialog by remember { mutableStateOf(false) }
    var noteDialog by remember { mutableStateOf(false) }
    var showWhy by remember { mutableStateOf(false) }

    val allDone = we.sets.isNotEmpty() && we.sets.all { it.done }
    val gc = goalColor(we.goal)

    Panel(
        padding = PaddingValues(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        border = when {
            allDone -> C.Success.copy(alpha = 0.55f)
            focusedSetId != null -> gc.copy(alpha = 0.6f)
            else -> C.Outline.copy(alpha = 0.55f)
        },
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            ExerciseAvatar(ex.name, ex.muscle, equipment = ex.equipment)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).clickable { vm.push(Screen.ExerciseDetail(ex.id)) }) {
                Text(
                    ex.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = C.Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GoalBadge(we.goal, modifier = Modifier.clickable { targetDialog = true })
                    Spacer(Modifier.width(8.dp))
                    val range = if (we.repMin == we.repMax) "${we.repMin}" else "${we.repMin}-${we.repMax}"
                    Text("$range${type.unit2()}${if (type.unit2().isEmpty()) " reps" else ""}", style = MaterialTheme.typography.labelMedium, color = C.Text2)
                }
            }
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(C.Surface2)
                    .clickable { targetDialog = true }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Timer, contentDescription = "Rest timer", tint = C.Cyan, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (we.restSec == 0) "Off" else fmtClock(we.restSec.toLong()), style = MaterialTheme.typography.labelMedium, color = C.Text)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Options", tint = C.Text2) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Exercise info & history") }, onClick = { menu = false; vm.push(Screen.ExerciseDetail(ex.id)) })
                    DropdownMenuItem(text = { Text(if (vm.noteFor(ex.id).isBlank()) "Add note" else "Edit note") }, onClick = { menu = false; noteDialog = true })
                    DropdownMenuItem(text = { Text("Goal, reps & rest") }, onClick = { menu = false; targetDialog = true })
                    if (type == TrackType.WEIGHT_REPS) {
                        DropdownMenuItem(text = { Text("Plate calculator") }, onClick = { menu = false; plateDialog = true })
                    }
                    DropdownMenuItem(text = { Text("Add warm-up set") }, onClick = { menu = false; vm.addWarmup(we.uid) })
                    if (!isFirst) DropdownMenuItem(text = { Text("Move up") }, onClick = { menu = false; vm.moveExercise(we.uid, -1) })
                    if (!isLast) DropdownMenuItem(text = { Text("Move down") }, onClick = { menu = false; vm.moveExercise(we.uid, 1) })
                    DropdownMenuItem(text = { Text("Remove exercise", color = C.Danger) }, onClick = { hw2.reject(); menu = false; vm.removeExercise(we.uid) })
                }
            }
        }

        if (we.note.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(we.note, style = MaterialTheme.typography.bodySmall, color = C.Text2, fontStyle = FontStyle.Italic, modifier = Modifier.padding(end = 8.dp))
        }

        // Your own sticky note for this exercise: written once, shown every time you do it (like Hevy).
        Spacer(Modifier.height(8.dp))
        ExerciseNote(vm.noteFor(ex.id), Modifier.padding(end = 6.dp)) { vm.setNote(ex.id, it) }

        if (suggestion != null) {
            Spacer(Modifier.height(10.dp))
            SuggestionBanner(
                suggestion,
                Modifier.padding(end = 6.dp).clickable { showWhy = !showWhy },
                expanded = showWhy,
            )
        }

        Spacer(Modifier.height(8.dp))
        if (we.sets.size > 1) Text("Hold a set and drag to reorder", style = MaterialTheme.typography.labelSmall, color = C.Text3)
        var dragId by remember { mutableStateOf<Long?>(null) }
        var dragY by remember { mutableStateOf(0f) }
        var rowH by remember { mutableStateOf(1f) }
        var workIdx = 0
        var warmIdx = 0
        we.sets.forEachIndexed { i, s ->
            val hint = hints.getOrNull(i) ?: Hint(null, we.repMin)
            val prevSet: WSet?
            val label: String
            if (s.warmup) {
                prevSet = prevWarm.getOrNull(warmIdx)
                warmIdx++
                label = "W"
            } else {
                prevSet = prevWork.getOrNull(workIdx)
                workIdx++
                label = workIdx.toString()
            }
            val shownW = s.weight ?: hint.weight
            val shownR = s.reps ?: hint.reps
            if (s.id == focusedSetId) {
                SetEditor(
                    ex = ex,
                    we = we,
                    set = s,
                    label = label,
                    weight = shownW,
                    reps = shownR,
                    prevSet = prevSet,
                    onWeight = { v -> vm.updateSet(we.uid, s.id) { it.copy(weight = v) } },
                    onReps = { v -> vm.updateSet(we.uid, s.id) { it.copy(reps = v) } },
                    onLog = {
                        vm.completeSet(we.uid, s.id, shownW, shownR)
                        onLogged(s.id)
                    },
                    onUndo = { vm.updateSet(we.uid, s.id) { it.copy(done = false) } },
                    onClose = onClose,
                    onToggleWarmup = { vm.toggleWarmup(we.uid, s.id) },
                    onDelete = { hw2.reject(); vm.removeSet(we.uid, s.id); onClose() },
                )
            } else Box(
                Modifier
                    .onSizeChanged { if (it.height > 0) rowH = it.height.toFloat() }
                    .zIndex(if (dragId == s.id) 1f else 0f)
                    .graphicsLayer {
                        if (dragId == s.id) { translationY = dragY; scaleX = 1.02f; scaleY = 1.02f; shadowElevation = 12f }
                    }
                    .pointerInput(s.id, we.sets.size) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { hw2.heavy(); dragId = s.id; dragY = 0f },
                            onDrag = { change, amount ->
                                change.consume()
                                val before = kotlin.math.round(dragY / rowH).toInt()
                                dragY += amount.y
                                if (kotlin.math.round(dragY / rowH).toInt() != before) hw2.tick()
                            },
                            onDragEnd = {
                                val steps = kotlin.math.round(dragY / rowH).toInt()
                                if (steps != 0) { vm.moveSet(we.uid, s.id, steps); hw2.confirm() }
                                dragId = null; dragY = 0f
                            },
                            onDragCancel = { dragId = null; dragY = 0f },
                        )
                    },
            ) {
                SetRowCompact(
                    type = type,
                    label = label,
                    set = s,
                    shownW = shownW,
                    shownR = shownR,
                    prevText = prevSet?.let { fmtSetShort(type, it.weight, it.reps) },
                    onClick = { onFocus(s.id) },
                    onCheck = {
                        if (s.done) vm.updateSet(we.uid, s.id) { it.copy(done = false) }
                        else {
                            vm.completeSet(we.uid, s.id, shownW, shownR)
                            onLogged(s.id)
                        }
                    },
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(Modifier.padding(end = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallAction("+ Set", Modifier.weight(1f)) { vm.addSet(we.uid) }
            SmallAction("+ Warm-up", Modifier.weight(1f)) { vm.addWarmup(we.uid) }
        }
    }

    if (targetDialog) {
        TargetDialog(vm, ex, we) { targetDialog = false }
    }

    if (noteDialog) {
        NoteDialog(vm.noteFor(ex.id), onDismiss = { noteDialog = false }) { vm.setNote(ex.id, it); noteDialog = false }
    }

    if (plateDialog) {
        val firstHint = suggestion?.weight ?: prevWork.firstOrNull()?.weight
        PlateCalculatorDialog(initial = we.sets.firstOrNull { !it.warmup }?.weight ?: firstHint) { plateDialog = false }
    }
}

@Composable
private fun SmallAction(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val hx = se.myos.app.ui.LocalHaptics.current
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(C.Surface2)
            .clickable { hx.tick(); onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = C.Text2)
    }
}

@Composable
fun SuggestionBanner(s: Suggestion, modifier: Modifier = Modifier, expanded: Boolean = true) {
    val (color, glyph) = when (s.kind) {
        SuggestKind.INCREASE -> C.Success to se.myos.app.ui.Ic.Up
        SuggestKind.REPS -> C.Cyan to se.myos.app.ui.Ic.Forward
        SuggestKind.HOLD -> C.Text2 to se.myos.app.ui.Ic.Hold
        SuggestKind.DELOAD -> C.Warn to se.myos.app.ui.Ic.Down
        SuggestKind.BASELINE -> C.Violet to se.myos.app.ui.Ic.Flag
        SuggestKind.MAXED -> C.Gold to se.myos.app.ui.Ic.Trophy
    }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.10f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(glyph, contentDescription = null, tint = color, modifier = Modifier.padding(end = 6.dp).size(18.dp))
        Column(Modifier.weight(1f)) {
            Text(s.title, style = MaterialTheme.typography.labelLarge, color = color)
            if (expanded) {
                Spacer(Modifier.height(2.dp))
                Text(s.detail, style = MaterialTheme.typography.bodySmall, color = C.Text2)
            }
        }
        if (!expanded) Text("why?", style = MaterialTheme.typography.labelMedium, color = C.Text3)
    }
}

// ---------------------------------------------------------------------------------------------
// Sets
// ---------------------------------------------------------------------------------------------

@Composable
private fun SetBadge(label: String, warmup: Boolean, done: Boolean) {
    val bg: Brush = when {
        done -> G.success
        warmup -> SolidColor(C.Warn.copy(alpha = 0.18f))
        else -> SolidColor(C.Surface3)
    }
    Box(
        Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (done) se.myos.app.ui.C.OnAccent else if (warmup) C.Warn else C.Text)
    }
}

/** One collapsed set: badge, value (or dim target), last time, quick-log check. */
@Composable
private fun SetRowCompact(
    type: TrackType,
    label: String,
    set: WSet,
    shownW: Double?,
    shownR: Int,
    prevText: String?,
    onClick: () -> Unit,
    onCheck: () -> Unit,
) {
    val hx = se.myos.app.ui.LocalHaptics.current
    Row(
        Modifier
            .padding(top = 6.dp, end = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (set.done) C.Success.copy(alpha = 0.08f) else Color.Transparent)
            .clickable { hx.tick(); onClick() }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SetBadge(label, set.warmup, set.done)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                fmtSet(type, shownW, shownR),
                style = MaterialTheme.typography.titleMedium,
                color = if (set.done) C.Text else C.Text2,
                maxLines = 1,
            )
            if (prevText != null) {
                Text("Last: $prevText", style = MaterialTheme.typography.labelMedium, color = C.Text3, maxLines = 1)
            }
        }
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(50))
                .background(if (set.done) G.success else SolidColor(C.Surface2))
                .border(1.5.dp, if (set.done) Color.Transparent else C.Text3, RoundedCornerShape(50))
                .clickable { if (set.done) hx.tick() else hx.confirm(); onCheck() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Check, contentDescription = "Log set", tint = if (set.done) se.myos.app.ui.C.OnAccent else C.Text2, modifier = Modifier.size(20.dp))
        }
    }
}

/** The open set: big steppers, tap a number to type it, one big log button. */
@Composable
private fun SetEditor(
    ex: Exercise,
    we: WExercise,
    set: WSet,
    label: String,
    weight: Double?,
    reps: Int,
    prevSet: WSet?,
    onWeight: (Double) -> Unit,
    onReps: (Int) -> Unit,
    onLog: () -> Unit,
    onUndo: () -> Unit,
    onClose: () -> Unit,
    onToggleWarmup: () -> Unit,
    onDelete: () -> Unit,
) {
    val type = ex.type
    val inc = if (ex.increment > 0) ex.increment else 2.5
    val step = type.countStep()
    var typing by remember { mutableStateOf<String?>(null) } // "w" or "r"
    val w = weight ?: 0.0

    val loadStepper: @Composable () -> Unit = {
        BigStepper(
            label = when (type) {
                TrackType.ASSISTED -> "Assistance (kg)"
                TrackType.REPS_ONLY, TrackType.TIME -> "Added weight (kg)"
                else -> "${type.loadLabel()} (kg)"
            },
            value = if (type == TrackType.ASSISTED) "-${fmtNum(w)}" else if (!type.usesLoad() && w <= 0.0) "BW" else fmtNum(w),
            onMinus = { onWeight((w - inc).coerceAtLeast(0.0)) },
            onPlus = { onWeight(w + inc) },
            onTap = { typing = "w" },
        )
    }
    val countStepper: @Composable () -> Unit = {
        BigStepper(
            label = type.countLabel(),
            value = "$reps",
            onMinus = { onReps((reps - step).coerceAtLeast(0)) },
            onPlus = { onReps(reps + step) },
            onTap = { typing = "r" },
        )
    }

    Column(
        Modifier
            .padding(top = 8.dp, end = 6.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(C.Surface2)
            .border(1.dp, goalColor(we.goal).copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SetBadge(label, set.warmup, set.done)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(if (set.warmup) "Warm-up set" else "Set $label", style = MaterialTheme.typography.titleSmall, color = C.Text)
                Text(
                    if (prevSet != null) "Last time: ${fmtSet(type, prevSet.weight, prevSet.reps)}" else "No previous set",
                    style = MaterialTheme.typography.labelMedium,
                    color = C.Text3,
                )
            }
            Text("Close", style = MaterialTheme.typography.labelMedium, color = C.Text3, modifier = Modifier.clickable(onClick = onClose).padding(6.dp))
        }
        Spacer(Modifier.height(10.dp))
        if (type.usesLoad()) {
            loadStepper()
            Spacer(Modifier.height(8.dp))
            countStepper()
        } else {
            countStepper()
            Spacer(Modifier.height(8.dp))
            loadStepper()
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (set.warmup) "Make working" else "Make warm-up",
                style = MaterialTheme.typography.labelMedium,
                color = C.Warn,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onToggleWarmup).padding(8.dp),
            )
            Text(
                "Delete",
                style = MaterialTheme.typography.labelMedium,
                color = C.Danger,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onDelete).padding(8.dp),
            )
            Spacer(Modifier.weight(1f))
            if (set.done) {
                SecondaryButton("Undo", onClick = onUndo, modifier = Modifier.padding(end = 8.dp))
                PrimaryButton("Done", onClick = onClose, brush = G.success)
            } else {
                PrimaryButton("Log set", onClick = onLog, icon = Icons.Filled.Check, brush = goalBrush(we.goal))
            }
        }
    }

    val t = typing
    if (t != null) {
        val isW = t == "w"
        NumberEntryDialog(
            title = if (isW) (if (type == TrackType.ASSISTED) "Assistance (kg)" else "Weight (kg)") else type.countLabel(),
            initial = if (isW) fmtNum(w) else "$reps",
            decimal = isW,
            onDismiss = { typing = null },
        ) { text ->
            if (isW) parseNum(text)?.let { onWeight(it.coerceAtLeast(0.0)) }
            else text.trim().toIntOrNull()?.let { onReps(it.coerceAtLeast(0)) }
            typing = null
        }
    }
}

@Composable
private fun BigStepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, onTap: () -> Unit) {
    Column {
        Caption(label)
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(C.Bg.copy(alpha = 0.55f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton("−", onMinus)
            Box(
                Modifier.weight(1f).height(58.dp).clickable(onClick = onTap),
                contentAlignment = Alignment.Center,
            ) {
                Text(value, style = MaterialTheme.typography.headlineMedium, color = C.Text, textAlign = TextAlign.Center, maxLines = 1)
            }
            StepButton("+", onPlus)
        }
    }
}

@Composable
private fun StepButton(text: String, onClick: () -> Unit) {
    val hx = se.myos.app.ui.LocalHaptics.current
    Box(
        Modifier
            .padding(5.dp)
            .size(48.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(C.Surface3)
            .clickable { hx.tick(); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.headlineSmall, color = C.Text)
    }
}

@Composable
private fun NumberEntryDialog(
    title: String,
    initial: String,
    decimal: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Surface,
        title = { Text(title, color = C.Text) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { v ->
                    text = if (decimal) v.filter { it.isDigit() || it == '.' || it == ',' }.take(7) else v.filter { it.isDigit() }.take(5)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
                colors = fieldColors(),
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text("OK", color = C.Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = C.Text2) } },
    )
}

// ---------------------------------------------------------------------------------------------
// Goal / range / rest dialog
// ---------------------------------------------------------------------------------------------

@Composable
private fun TargetDialog(vm: TrainingViewModel, ex: Exercise, we: WExercise, onDismiss: () -> Unit) {
    val type = ex.type
    val step = type.countStep()
    val u = type.unit2()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Surface,
        title = { Text(ex.name, color = C.Text, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Caption("Goal")
                Spacer(Modifier.height(6.dp))
                GoalSelector(we.goal) { g -> vm.setGoal(we.uid, g) }
                Spacer(Modifier.height(6.dp))
                Text(we.goal.blurb, style = MaterialTheme.typography.bodySmall, color = C.Text2)
                Spacer(Modifier.height(14.dp))
                Caption("Target range")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniStepper("Min$u", we.repMin, Modifier.weight(1f)) { d -> vm.setRange(we.uid, (we.repMin + d * step).coerceAtLeast(1), maxOf(we.repMax, we.repMin + d * step)) }
                    MiniStepper("Max$u", we.repMax, Modifier.weight(1f)) { d -> vm.setRange(we.uid, minOf(we.repMin, we.repMax + d * step).coerceAtLeast(1), (we.repMax + d * step).coerceAtLeast(1)) }
                }
                Spacer(Modifier.height(14.dp))
                Caption("Rest timer")
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(REST_PRESETS) { sec ->
                        SelectChip(if (sec == 0) "Off" else fmtClock(sec.toLong()), sec == we.restSec) { vm.setRest(we.uid, sec) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = C.Accent) } },
    )
}

@Composable
private fun MiniStepper(label: String, value: Int, modifier: Modifier, onDelta: (Int) -> Unit) {
    val hd = se.myos.app.ui.LocalHaptics.current
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = C.Text3)
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.Surface2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp).clickable { hd.tick(); onDelta(-1) }, contentAlignment = Alignment.Center) {
                Text("−", style = MaterialTheme.typography.titleLarge, color = C.Accent)
            }
            Text("$value", style = MaterialTheme.typography.titleMedium, color = C.Text, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Box(Modifier.size(40.dp).clickable { hd.tick(); onDelta(1) }, contentAlignment = Alignment.Center) {
                Text("+", style = MaterialTheme.typography.titleLarge, color = C.Accent)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Rest timer bar
// ---------------------------------------------------------------------------------------------

@Composable
private fun RestBar(vm: TrainingViewModel, now: Long) {
    val end = vm.restEndAt ?: return
    val remaining = ((end - now) / 1000L).coerceAtLeast(0L)
    val total = vm.restTotalSec.coerceAtLeast(1)
    val progress = (remaining.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    Column(
        Modifier
            .fillMaxWidth()
            .background(C.Surface)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        ProgressBar(progress, brush = G.cool, h = 6.dp)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RestButton("-15") { vm.adjustRest(-15) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Caption("Rest")
                Text(fmtClock(remaining), style = MaterialTheme.typography.headlineMedium, color = C.Text)
            }
            RestButton("+15") { vm.adjustRest(15) }
            Spacer(Modifier.width(8.dp))
            PrimaryButton("Skip", onClick = { vm.skipRest() }, brush = G.cool, h = 46.dp)
        }
    }
}

@Composable
private fun RestButton(text: String, onClick: () -> Unit) {
    val hx = se.myos.app.ui.LocalHaptics.current
    Box(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(C.Surface2)
            .clickable { hx.tick(); onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = C.Text)
    }
}

// ---------------------------------------------------------------------------------------------
// Plate calculator
// ---------------------------------------------------------------------------------------------

private val PLATES = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)

@Composable
private fun PlateCalculatorDialog(initial: Double?, onDismiss: () -> Unit) {
    var target by remember { mutableStateOf(initial?.let { fmtNum(it) } ?: "") }
    var bar by remember { mutableStateOf(20.0) }
    val t = parseNum(target)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Surface,
        title = { Text("Plate calculator", color = C.Text) },
        text = {
            Column {
                OutlinedTextField(
                    value = target,
                    onValueChange = { v -> target = v.filter { it.isDigit() || it == '.' || it == ',' }.take(6) },
                    label = { Text("Total weight (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(12.dp))
                Caption("Bar")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(20.0, 15.0, 10.0).forEach { b ->
                        SelectChip("${fmtNum(b)} kg", selected = bar == b) { bar = b }
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (t == null) {
                    Text("Enter a weight.", color = C.Text2)
                } else if (t < bar) {
                    Text("Less than the bar (${fmtNum(bar)} kg).", color = C.Warn)
                } else {
                    var perSide = (t - bar) / 2.0
                    val used = mutableListOf<Double>()
                    for (p in PLATES) {
                        while (perSide + 1e-9 >= p) {
                            used += p
                            perSide -= p
                        }
                    }
                    Caption("Each side")
                    Spacer(Modifier.height(6.dp))
                    if (used.isEmpty()) {
                        Text("Just the bar.", color = C.Text)
                    } else {
                        used.chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                                row.forEach { p -> Pill(fmtNum(p), color = se.myos.app.ui.C.OnAccent, background = plateColor(p)) }
                            }
                        }
                    }
                    if (perSide > 0.01) {
                        Spacer(Modifier.height(6.dp))
                        Text("Can't load exactly. ${fmtNum(perSide * 2)} kg short.", color = C.Warn, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = C.Accent) } },
    )
}

private fun plateColor(p: Double): Color = when (p) {
    25.0 -> se.myos.app.ui.C.Accent
    20.0 -> se.myos.app.ui.C.N1
    15.0 -> se.myos.app.ui.C.N2
    10.0 -> se.myos.app.ui.C.N3
    else -> se.myos.app.ui.C.Surface3
}


/**
 * Finish dialog. If the session was much shorter than the sets could take (you typed in a past workout),
 * it switches to "Logged afterwards": pick the day, start time and length, so History and the week plan get it right.
 */
@Composable
private fun FinishDialog(
    vm: TrainingViewModel, w: se.myos.app.training.data.Workout, now: Long, doneSets: Int, volume: Double,
    onDismiss: () -> Unit, onSave: (Long?, Long?) -> Unit, onDiscard: () -> Unit,
) {
    val canSave = w.exercises.any { e -> e.sets.any { it.done } }
    val skipped = w.exercises.sumOf { e -> e.sets.count { !it.done } }
    val elapsed = now - w.startedAt
    val estimate = vm.estimatedDurationMs(w).coerceAtLeast(10 * 60_000L)
    val looksRetro = canSave && elapsed < estimate * 0.4
    var after by remember { mutableStateOf(looksRetro) }
    val zone = java.time.ZoneId.systemDefault()
    val today = java.time.LocalDate.now()
    var daysBack by remember { mutableStateOf(0) }
    var mins by remember { mutableStateOf(((estimate / 60_000L + 4) / 5 * 5).toString()) }
    val defaultStart = java.time.Instant.ofEpochMilli(now - estimate).atZone(zone).toLocalTime()
    var startText by remember { mutableStateOf(String.format(java.util.Locale.US, "%02d:%02d", defaultStart.hour, (defaultStart.minute / 5) * 5)) }
    val startClock = Regex("^(\\d{1,2})[:.](\\d{2})$").find(startText.trim())?.let { m ->
        val hh = m.groupValues[1].toInt(); val mm = m.groupValues[2].toInt(); if (hh in 0..23 && mm in 0..59) java.time.LocalTime.of(hh, mm) else null
    }
    val durMin = mins.toIntOrNull()?.takeIf { it in 5..300 }
    val startMs = startClock?.let { today.minusDays(daysBack.toLong()).atTime(it).atZone(zone).toInstant().toEpochMilli() }
    val valid = !after || (startMs != null && durMin != null && startMs + durMin * 60_000L <= now + 60_000L)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Surface,
        title = { Text(if (canSave) "Finish workout?" else "Nothing logged yet", color = C.Text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!canSave) {
                    Text("You haven't logged any sets. Log sets as you finish them, or discard this workout.", color = C.Text2)
                    return@Column
                }
                Text("${if (after && durMin != null) "$durMin min" else fmtClock(elapsed / 1000)} · $doneSets working sets · ${fmtVolume(volume)}", color = C.Text)
                if (skipped > 0) Text("$skipped unlogged set(s) will be dropped.", color = C.Text2)
                Row(Modifier.fillMaxWidth().clickable { after = !after }, verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(checked = after, onCheckedChange = { after = it })
                    Text("Logged afterwards (set the real time)", color = C.Text, style = MaterialTheme.typography.bodyMedium)
                }
                if (looksRetro && after) Text("This took ${fmtClock(elapsed / 1000)} to log, but $doneSets sets usually take about ${estimate / 60_000L} min.",
                    style = MaterialTheme.typography.bodySmall, color = C.Text3)
                if (after) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Today", 1 to "Yesterday", 2 to today.minusDays(2).dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)).forEach { (n, l) ->
                            val on = daysBack == n
                            Text(l, style = MaterialTheme.typography.labelLarge, color = if (on) C.Text else C.Text2,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) C.Accent.copy(alpha = 0.25f) else C.Surface2)
                                    .clickable { daysBack = n }.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(startText, { startText = it }, label = { Text("Started") }, singleLine = true, isError = startClock == null,
                            colors = fieldColors(), modifier = Modifier.weight(1f))
                        OutlinedTextField(mins, { mins = it.filter(Char::isDigit).take(3) }, label = { Text("Minutes") }, singleLine = true, isError = durMin == null,
                            colors = fieldColors(), modifier = Modifier.weight(1f),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                    }
                    if (!valid) Text("Pick a start time in the past (HH:MM) and 5-300 minutes.", style = MaterialTheme.typography.bodySmall, color = C.Danger)
                }
            }
        },
        confirmButton = {
            if (canSave) TextButton(enabled = valid, onClick = {
                if (after && startMs != null && durMin != null) onSave(startMs, startMs + durMin * 60_000L) else onSave(null, null)
            }) { Text("Save workout", color = if (valid) C.Success else C.Text3) }
            else TextButton(onClick = onDiscard) { Text("Discard", color = C.Danger) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Keep going", color = C.Text2) } },
    )
}


// ---------------------------------------------------------------------------------------------
// Exercise notes
// ---------------------------------------------------------------------------------------------

/** The pinned note under an exercise's name, or a quiet "Add a note" link. Tap to edit. */
@Composable
fun ExerciseNote(note: String, modifier: Modifier = Modifier, onSave: (String) -> Unit) {
    var edit by remember { mutableStateOf(false) }
    if (note.isBlank()) {
        Text(
            "+ Add a note for next time",
            style = MaterialTheme.typography.labelMedium, color = C.Text3,
            modifier = modifier.clip(RoundedCornerShape(8.dp)).clickable { edit = true }.padding(vertical = 4.dp),
        )
    } else {
        Row(
            modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.Surface2).clickable { edit = true }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(Icons.Filled.PushPin, contentDescription = "Note", tint = C.Accent, modifier = Modifier.size(15.dp).padding(top = 2.dp))
            Spacer(Modifier.width(8.dp))
            Text(note, style = MaterialTheme.typography.bodySmall, color = C.Text, modifier = Modifier.weight(1f))
        }
    }
    if (edit) NoteDialog(note, onDismiss = { edit = false }) { onSave(it); edit = false }
}

@Composable
private fun NoteDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Surface,
        title = { Text("Note for this exercise", color = C.Text) },
        text = {
            Column {
                Text("Shown every time you do this exercise, until you change it. Seat height, grip, form cues, a niggle to watch.",
                    style = MaterialTheme.typography.bodySmall, color = C.Text2)
                Spacer(Modifier.height(10.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = text, onValueChange = { text = it }, minLines = 2, maxLines = 5,
                    placeholder = { Text("e.g. Seat on 4, pause at the bottom") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onSave(text) }) { Text("Save", color = C.Accent) } },
        dismissButton = {
            Row {
                if (initial.isNotBlank()) androidx.compose.material3.TextButton(onClick = { onSave("") }) { Text("Delete", color = C.Text2) }
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancel", color = C.Text2) }
            }
        },
    )
}
