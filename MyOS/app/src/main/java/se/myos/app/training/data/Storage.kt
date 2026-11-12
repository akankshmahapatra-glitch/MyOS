package se.myos.app.training.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Saves everything as one JSON file in the app's private storage.
 * A broken file is never silently overwritten: it is renamed first so data can be recovered.
 */
class Storage(private val file: File) {

    @Synchronized
    fun load(): AppData? {
        if (!file.exists()) return null
        return try {
            fromJson(JSONObject(file.readText()))
        } catch (e: Exception) {
            file.renameTo(File(file.parentFile, file.name + ".broken-" + System.currentTimeMillis()))
            null
        }
    }

    @Synchronized
    fun save(data: AppData) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(toJson(data).toString())
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }

    // ---------- serialisation ----------

    private fun toJson(d: AppData): JSONObject = JSONObject().apply {
        put("version", 2)
        // Built-in exercises live in Library; only custom ones are stored.
        put("exercises", JSONArray().apply { d.exercises.filter { it.custom }.forEach { put(exToJson(it)) } })
        put("routines", JSONArray().apply { d.routines.forEach { put(routineToJson(it)) } })
        put("workouts", JSONArray().apply { d.workouts.forEach { put(workoutToJson(it)) } })
        if (d.active != null) put("active", workoutToJson(d.active))
        put("notes", JSONObject().apply { d.notes.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) } })
    }

    private fun fromJson(o: JSONObject): AppData {
        val exercises = o.getJSONArray("exercises").objects().map(::exFromJson)
        val routines = o.getJSONArray("routines").objects().map(::routineFromJson)
        val workouts = o.getJSONArray("workouts").objects().map(::workoutFromJson)
        val active = if (o.has("active") && !o.isNull("active")) workoutFromJson(o.getJSONObject("active")) else null
        val notes = o.optJSONObject("notes")?.let { n -> n.keys().asSequence().associateWith { n.optString(it, "") }.filterValues { it.isNotBlank() } } ?: emptyMap()
        return AppData(exercises, routines, workouts, active, notes)
    }

    private fun exToJson(e: Exercise) = JSONObject().apply {
        put("id", e.id)
        put("name", e.name)
        put("muscle", e.muscle.name)
        put("type", e.type.name)
        put("inc", e.increment)
        put("rest", e.restSec)
        put("custom", e.custom)
        put("equip", e.equipment.name)
        put("sec", JSONArray().apply { e.secondary.forEach { put(it.name) } })
        put("cue", e.cue)
    }

    private fun exFromJson(o: JSONObject) = Exercise(
        id = o.getString("id"),
        name = o.getString("name"),
        muscle = enumOr(o.optString("muscle"), Muscle.FULL_BODY),
        type = enumOr(o.optString("type"), TrackType.WEIGHT_REPS),
        increment = o.optDouble("inc", 2.5),
        restSec = o.optInt("rest", 90),
        custom = o.optBoolean("custom", false),
        equipment = enumOr(o.optString("equip"), Equipment.OTHER),
        secondary = o.optJSONArray("sec")?.let { arr ->
            (0 until arr.length()).mapNotNull { i -> Muscle.values().firstOrNull { it.name == arr.optString(i) } }
        } ?: emptyList(),
        cue = o.optString("cue", ""),
    )

    private fun routineToJson(r: Routine) = JSONObject().apply {
        put("id", r.id)
        put("name", r.name)
        put("subtitle", r.subtitle)
        put("exercises", JSONArray().apply {
            r.exercises.forEach { re ->
                put(JSONObject().apply {
                    put("ex", re.exerciseId)
                    put("sets", re.sets)
                    put("min", re.repMin)
                    put("max", re.repMax)
                    put("rest", re.restSec)
                    put("note", re.note)
                    put("goal", re.goal.name)
                })
            }
        })
    }

    private fun routineFromJson(o: JSONObject) = Routine(
        id = o.getString("id"),
        name = o.getString("name"),
        subtitle = o.optString("subtitle", ""),
        exercises = o.getJSONArray("exercises").objects().map { x ->
            val exId = x.getString("ex")
            val lo = x.optInt("min", 8)
            val hi = x.optInt("max", 12)
            RoutineExercise(
                exerciseId = exId,
                sets = x.optInt("sets", 3),
                repMin = lo,
                repMax = hi,
                restSec = x.optInt("rest", 90),
                note = x.optString("note", ""),
                goal = goalOf(x, exId, lo, hi),
            )
        },
    )

    private fun workoutToJson(w: Workout) = JSONObject().apply {
        put("id", w.id)
        if (w.routineId != null) put("routine", w.routineId)
        put("name", w.name)
        put("start", w.startedAt)
        if (w.endedAt != null) put("end", w.endedAt)
        put("exercises", JSONArray().apply {
            w.exercises.forEach { e ->
                put(JSONObject().apply {
                    put("uid", e.uid)
                    put("ex", e.exerciseId)
                    put("min", e.repMin)
                    put("max", e.repMax)
                    put("rest", e.restSec)
                    put("note", e.note)
                    put("goal", e.goal.name)
                    put("sets", JSONArray().apply {
                        e.sets.forEach { s ->
                            put(JSONObject().apply {
                                put("id", s.id)
                                put("wu", s.warmup)
                                if (s.weight != null) put("w", s.weight)
                                if (s.reps != null) put("r", s.reps)
                                put("done", s.done)
                            })
                        }
                    })
                })
            }
        })
    }

    private fun workoutFromJson(o: JSONObject) = Workout(
        id = o.getString("id"),
        routineId = if (o.has("routine") && !o.isNull("routine")) o.getString("routine") else null,
        name = o.optString("name", "Workout"),
        startedAt = o.getLong("start"),
        endedAt = if (o.has("end") && !o.isNull("end")) o.getLong("end") else null,
        exercises = o.getJSONArray("exercises").objects().map { e ->
            val exId = e.getString("ex")
            val lo = e.optInt("min", 8)
            val hi = e.optInt("max", 12)
            WExercise(
                uid = e.optLong("uid", Ids.next()),
                exerciseId = exId,
                goal = goalOf(e, exId, lo, hi),
                repMin = lo,
                repMax = hi,
                restSec = e.optInt("rest", 90),
                note = e.optString("note", ""),
                sets = e.getJSONArray("sets").objects().map { s ->
                    WSet(
                        id = s.optLong("id", Ids.next()),
                        warmup = s.optBoolean("wu", false),
                        weight = if (s.has("w") && !s.isNull("w")) s.getDouble("w") else null,
                        reps = if (s.has("r") && !s.isNull("r")) s.getInt("r") else null,
                        done = s.optBoolean("done", false),
                    )
                },
            )
        },
    )

    private fun goalOf(o: JSONObject, exId: String, lo: Int, hi: Int): Goal {
        val stored = o.optString("goal", "")
        return Goal.values().firstOrNull { it.name == stored } ?: Goal.infer(Library.byId[exId]?.type, lo, hi)
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback
}
