package se.myos.app.training

import android.app.Application
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import se.myos.app.training.data.AppData
import se.myos.app.training.data.Equipment
import se.myos.app.training.data.Exercise
import se.myos.app.training.data.Goal
import se.myos.app.training.data.Ids
import se.myos.app.training.data.Library
import se.myos.app.training.data.Muscle
import se.myos.app.training.data.Routine
import se.myos.app.training.data.Seed
import se.myos.app.training.data.Storage
import se.myos.app.training.data.TrackType
import se.myos.app.training.data.WExercise
import se.myos.app.training.data.WSet
import se.myos.app.training.data.Workout
import se.myos.app.training.logic.Progression
import se.myos.app.training.logic.Suggestion
import se.myos.app.training.logic.fmtNum
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

enum class Tab { TRAIN, HISTORY, PROGRESS }

sealed interface Screen {
    data object Active : Screen
    data class WorkoutDetail(val id: String, val justFinished: Boolean = false) : Screen
    data class ExerciseDetail(val id: String) : Screen
    data class RoutineEdit(val id: String?) : Screen
}

class TrainingViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = Storage(File(app.filesDir, "forge.json"))

    var exercises by mutableStateOf(listOf<Exercise>()); private set
    var routines by mutableStateOf(listOf<Routine>()); private set
    /** Finished workouts, newest first. */
    var workouts by mutableStateOf(listOf<Workout>()); private set
    var active by mutableStateOf<Workout?>(null); private set

    val exById: Map<String, Exercise> by derivedStateOf { exercises.associateBy { it.id } }

    // ---------- navigation ----------
    val stack = mutableStateListOf<Screen>()
    var tab by mutableStateOf(Tab.TRAIN)

    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }

    // ---------- rest timer ----------
    var restEndAt by mutableStateOf<Long?>(null); private set
    var restTotalSec by mutableStateOf(0); private set
    private var restJob: Job? = null

    private var saveJob: Job? = null

    /** One sticky note per exercise, shown in every workout and on the exercise page until you change it. */
    var notes by mutableStateOf(mapOf<String, String>()); private set

    init {
        val loaded = storage.load()
        val d = loaded ?: Seed.data()
        // Built-in library always comes from code; saved data only adds custom exercises.
        exercises = Library.all + d.exercises.filter { it.custom && Library.byId[it.id] == null }
        routines = d.routines
        workouts = d.workouts.sortedByDescending { it.startedAt }
        active = d.active
        notes = d.notes
        if (loaded == null) persist(immediate = true)
    }

    private fun snapshot() = AppData(exercises, routines, workouts, active, notes)

    // ---------- exercise notes (like Hevy's pinned notes) ----------


    fun noteFor(exerciseId: String): String = notes[exerciseId].orEmpty()

    fun setNote(exerciseId: String, text: String) {
        val t = text.trim()
        notes = if (t.isEmpty()) notes - exerciseId else notes + (exerciseId to t)
        persist(immediate = true)
    }

    private fun persist(immediate: Boolean = false) {
        saveJob?.cancel()
        val snap = snapshot()
        saveJob = viewModelScope.launch(Dispatchers.IO) {
            if (!immediate) delay(400)
            storage.save(snap)
        }
    }

    /** Called when the app goes to the background so nothing typed is lost. */
    fun flush() {
        saveJob?.cancel()
        val snap = snapshot()
        viewModelScope.launch(Dispatchers.IO) { storage.save(snap) }
    }

    // ---------- history queries ----------

    /** Earlier sessions of an exercise, newest first. */
    fun sessionsFor(exerciseId: String): List<Pair<Workout, WExercise>> =
        workouts.mapNotNull { w ->
            w.exercises.firstOrNull { it.exerciseId == exerciseId }?.let { w to it }
        }

    fun suggestionFor(exerciseId: String, goal: Goal, repMin: Int, repMax: Int): Suggestion? {
        val ex = exById[exerciseId] ?: return null
        val history = sessionsFor(exerciseId).map { (_, e) -> e.sets.filter { it.done && !it.warmup } }
        return Progression.suggest(ex, goal, repMin, repMax, history)
    }

    /** Routine that comes after the last one you did. */
    fun nextRoutine(): Routine? {
        if (routines.isEmpty()) return null
        val last = workouts.firstOrNull { w -> w.routineId != null && routines.any { it.id == w.routineId } }
            ?: return routines.first()
        val idx = routines.indexOfFirst { it.id == last.routineId }
        return routines[(idx + 1) % routines.size]
    }

    // ---------- workout lifecycle ----------

    fun startWorkout(routine: Routine?) {
        val exs = routine?.exercises?.mapNotNull { re ->
            if (exById[re.exerciseId] == null) null
            else WExercise(
                exerciseId = re.exerciseId,
                repMin = re.repMin,
                repMax = re.repMax,
                restSec = re.restSec,
                note = re.note,
                goal = re.goal,
                sets = List(re.sets.coerceAtLeast(1)) { WSet() },
            )
        } ?: emptyList()
        active = Workout(
            routineId = routine?.id,
            name = routine?.name ?: "Workout",
            startedAt = System.currentTimeMillis(),
            exercises = exs,
        )
        persist(immediate = true)
        push(Screen.Active)
    }

    fun discardWorkout() {
        active = null
        skipRest()
        persist(immediate = true)
        stack.clear()
    }

    /** Saves completed sets only. Returns null when nothing was completed. */
    fun finishWorkout(startedAt: Long? = null, endedAt: Long? = null): Workout? {
        val a = active ?: return null
        val cleaned = a.exercises
            .map { e -> e.copy(sets = e.sets.filter { it.done }) }
            .filter { it.sets.isNotEmpty() }
        if (cleaned.isEmpty()) return null
        // Logged after the fact: use the real start and end instead of the minutes it took to type it in.
        val w = a.copy(startedAt = startedAt ?: a.startedAt, endedAt = endedAt ?: System.currentTimeMillis(), exercises = cleaned)
        workouts = (listOf(w) + workouts).sortedByDescending { it.startedAt }
        active = null
        skipRest()
        persist(immediate = true)
        stack.clear()
        stack.add(Screen.WorkoutDetail(w.id, justFinished = true))
        return w
    }

    /** How long a workout like this really takes: each working set plus its rest, about 40 s of work per set. */
    fun estimatedDurationMs(w: Workout): Long =
        w.exercises.sumOf { e -> e.sets.count { it.done && !it.warmup } * (e.restSec + 40L) + e.sets.count { it.done && it.warmup } * 60L } * 1000L

    fun renameActive(name: String) = updateActive { it.copy(name = name) }

    private fun updateActive(f: (Workout) -> Workout) {
        val a = active ?: return
        active = f(a)
        persist()
    }

    private fun updateExercise(uid: Long, f: (WExercise) -> WExercise) = updateActive { w ->
        w.copy(exercises = w.exercises.map { if (it.uid == uid) f(it) else it })
    }

    fun updateSet(uid: Long, setId: Long, f: (WSet) -> WSet) = updateExercise(uid) { e ->
        e.copy(sets = e.sets.map { if (it.id == setId) f(it) else it })
    }

    /** Adds an exercise. Uses last session's goal and range, or the given goal's defaults. */
    fun addExerciseToActive(exerciseId: String, goal: Goal? = null) {
        val ex = exById[exerciseId] ?: return
        val lastTime = sessionsFor(exerciseId).firstOrNull()?.second
        val g = goal ?: lastTime?.goal ?: Goal.HYPERTROPHY
        val sameAsLast = lastTime != null && lastTime.goal == g
        val range = if (sameAsLast && lastTime != null) lastTime.repMin to lastTime.repMax else g.range(ex.type)
        val rest = if (sameAsLast && lastTime != null) lastTime.restSec else restFor(ex, g)
        val setCount = lastTime?.sets?.count { !it.warmup }?.coerceIn(1, 6) ?: 3
        updateActive { w ->
            w.copy(
                exercises = w.exercises + WExercise(
                    exerciseId = exerciseId,
                    repMin = range.first,
                    repMax = range.second,
                    restSec = rest,
                    goal = g,
                    sets = List(setCount) { WSet() },
                ),
            )
        }
    }

    /** Rest for an exercise at a goal: the goal's rest, shortened for small isolation lifts. */
    fun restFor(ex: Exercise, goal: Goal): Int = when (goal) {
        Goal.STRENGTH -> if (ex.restSec >= 120) 180 else 150
        Goal.HYPERTROPHY -> ex.restSec.coerceIn(60, 150)
        Goal.ENDURANCE -> 45
    }

    /** Switches an exercise in the running workout to another goal and applies that goal's defaults. */
    fun setGoal(uid: Long, goal: Goal) {
        val e = active?.exercises?.firstOrNull { it.uid == uid } ?: return
        val ex = exById[e.exerciseId] ?: return
        val range = goal.range(ex.type)
        updateExercise(uid) { it.copy(goal = goal, repMin = range.first, repMax = range.second, restSec = restFor(ex, goal)) }
    }

    fun setRange(uid: Long, lo: Int, hi: Int) = updateExercise(uid) {
        it.copy(repMin = minOf(lo, hi).coerceAtLeast(1), repMax = maxOf(lo, hi).coerceAtLeast(1))
    }

    fun removeExercise(uid: Long) = updateActive { w -> w.copy(exercises = w.exercises.filterNot { it.uid == uid }) }

    fun moveExercise(uid: Long, delta: Int) = updateActive { w ->
        val list = w.exercises.toMutableList()
        val i = list.indexOfFirst { it.uid == uid }
        val j = i + delta
        if (i < 0 || j < 0 || j >= list.size) w
        else {
            val tmp = list[i]; list[i] = list[j]; list[j] = tmp
            w.copy(exercises = list)
        }
    }

    fun setRest(uid: Long, sec: Int) = updateExercise(uid) { it.copy(restSec = sec) }

    fun addSet(uid: Long) = updateExercise(uid) { e ->
        val last = e.sets.lastOrNull()
        e.copy(sets = e.sets + WSet(warmup = false, weight = last?.weight, reps = null))
    }

    fun addWarmup(uid: Long) = updateExercise(uid) { e ->
        val firstWorking = e.sets.indexOfFirst { !it.warmup }.let { if (it < 0) e.sets.size else it }
        val list = e.sets.toMutableList()
        list.add(firstWorking, WSet(warmup = true))
        e.copy(sets = list)
    }

    /** Moves a set up or down by [delta] places within its exercise (drag to reorder). */
    fun moveSet(uid: Long, setId: Long, delta: Int) = updateExercise(uid) { e ->
        val from = e.sets.indexOfFirst { it.id == setId }
        if (from < 0 || delta == 0) return@updateExercise e
        val to = (from + delta).coerceIn(0, e.sets.lastIndex)
        val list = e.sets.toMutableList()
        val s = list.removeAt(from)
        list.add(to, s)
        e.copy(sets = list)
    }

    fun removeSet(uid: Long, setId: Long) = updateExercise(uid) { e -> e.copy(sets = e.sets.filterNot { it.id == setId }) }

    fun toggleWarmup(uid: Long, setId: Long) = updateSet(uid, setId) { it.copy(warmup = !it.warmup) }

    /** Ticks a set. Empty fields are filled with the suggested / previous values so one tap logs the target. */
    fun toggleDone(uid: Long, setId: Long, hintWeight: Double?, hintReps: Int?) {
        val e = active?.exercises?.firstOrNull { it.uid == uid } ?: return
        val s = e.sets.firstOrNull { it.id == setId } ?: return
        if (s.done) {
            updateSet(uid, setId) { it.copy(done = false) }
            return
        }
        val reps = s.reps ?: hintReps ?: return
        val weight = s.weight ?: hintWeight
        completeSet(uid, setId, weight, reps)
    }

    /** Logs a set with the given values and starts the rest timer. */
    fun completeSet(uid: Long, setId: Long, weight: Double?, reps: Int) {
        val e = active?.exercises?.firstOrNull { it.uid == uid } ?: return
        val s = e.sets.firstOrNull { it.id == setId } ?: return
        updateSet(uid, setId) { it.copy(done = true, weight = weight, reps = reps.coerceAtLeast(0)) }
        val rest = if (s.warmup) minOf(60, e.restSec) else e.restSec
        if (rest > 0) startRest(rest)
    }

    // ---------- rest timer ----------

    fun startRest(sec: Int) {
        restTotalSec = sec
        restEndAt = System.currentTimeMillis() + sec * 1000L
        scheduleRestEnd()
    }

    /** "Bench press · set 3": the next set still to do, for the rest notification. */
    private fun nextUp(): String? {
        val w = active ?: return null
        for (e in w.exercises) {
            val i = e.sets.indexOfFirst { !it.done }
            if (i >= 0) {
                val name = exById[e.exerciseId]?.name ?: return null
                val working = e.sets.take(i + 1).count { !it.warmup }
                return if (e.sets[i].warmup) "$name · warm-up" else "$name · set $working"
            }
        }
        return null
    }

    fun adjustRest(deltaSec: Int) {
        val end = restEndAt ?: return
        val now = System.currentTimeMillis()
        val newEnd = max(now, end + deltaSec * 1000L)
        restTotalSec = max(1, restTotalSec + deltaSec)
        restEndAt = newEnd
        if (newEnd <= now) skipRest() else scheduleRestEnd()
    }

    fun skipRest() {
        restJob?.cancel()
        restJob = null
        restEndAt = null
        se.myos.app.notify.RestTimer.stop(getApplication<Application>())
    }

    private fun scheduleRestEnd() {
        restJob?.cancel()
        val end = restEndAt ?: return
        // Mirror it outside the app: a countdown notification now, an alarm-style alert when it ends,
        // even if the phone is locked or you've switched apps.
        se.myos.app.notify.RestTimer.start(getApplication<Application>(), end, nextUp())
        restJob = viewModelScope.launch {
            delay(max(0L, end - System.currentTimeMillis()))
            if (restEndAt == end) {
                // The alert notification already buzzes; only vibrate here if notifications are off.
                if (!se.myos.app.notify.Reminders.canNotify(getApplication<Application>())) vibrate()
                restEndAt = null
            }
        }
    }

    private fun vibrate() {
        try {
            val ctx = getApplication<Application>()
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
                ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Vibrator::class.java)
            }
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 350, 150, 350), -1))
        } catch (e: Exception) {
            // Vibration is a nice-to-have; never crash over it.
        }
    }

    // ---------- history editing ----------

    fun deleteWorkout(id: String) {
        workouts = workouts.filterNot { it.id == id }
        persist(immediate = true)
    }

    // ---------- routines ----------

    fun saveRoutine(r: Routine) {
        routines = if (routines.any { it.id == r.id }) routines.map { if (it.id == r.id) r else it } else routines + r
        persist(immediate = true)
    }

    fun deleteRoutine(id: String) {
        routines = routines.filterNot { it.id == id }
        persist(immediate = true)
    }

    fun moveRoutine(id: String, delta: Int) {
        val list = routines.toMutableList()
        val i = list.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j < 0 || j >= list.size) return
        val tmp = list[i]; list[i] = list[j]; list[j] = tmp
        routines = list
        persist(immediate = true)
    }

    // ---------- exercises ----------

    fun createExercise(name: String, muscle: Muscle, type: TrackType, equipment: Equipment): String {
        val inc = when (type) {
            TrackType.WEIGHT_REPS, TrackType.ASSISTED -> 2.5
            TrackType.WEIGHT_DISTANCE -> 10.0
            TrackType.TIME -> 5.0
            TrackType.REPS_ONLY -> 0.0
        }
        val ex = Exercise(
            id = "custom_" + Ids.uuid(),
            name = name.trim(),
            muscle = muscle,
            type = type,
            increment = inc,
            restSec = 90,
            custom = true,
            equipment = equipment,
        )
        exercises = exercises + ex
        persist(immediate = true)
        return ex.id
    }

    // ---------- export ----------

    fun exportCsv(): String {
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder("date,workout,exercise,set,warmup,weight_kg,value,unit\n")
        workouts.sortedBy { it.startedAt }.forEach { w ->
            val date = Instant.ofEpochMilli(w.startedAt).atZone(ZoneId.systemDefault()).format(fmt)
            w.exercises.forEach { e ->
                val ex = exById[e.exerciseId]
                val unit = when (ex?.type) {
                    TrackType.TIME -> "s"
                    TrackType.WEIGHT_DISTANCE -> "m"
                    else -> "reps"
                }
                e.sets.forEachIndexed { i, s ->
                    sb.append(date).append(',')
                        .append(csv(w.name)).append(',')
                        .append(csv(ex?.name ?: e.exerciseId)).append(',')
                        .append(i + 1).append(',')
                        .append(if (s.warmup) "yes" else "no").append(',')
                        .append(s.weight?.let { fmtNum(it) } ?: "").append(',')
                        .append(s.reps ?: "").append(',')
                        .append(unit).append('\n')
                }
            }
        }
        return sb.toString()
    }

    private fun csv(s: String) = if (s.contains(',') || s.contains('"')) "\"" + s.replace("\"", "\"\"") + "\"" else s

    override fun onCleared() {
        storage.save(snapshot())
        super.onCleared()
    }
}
