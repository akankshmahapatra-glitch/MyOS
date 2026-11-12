package se.myos.app.training.logic

import se.myos.app.training.data.Exercise
import se.myos.app.training.data.Goal
import se.myos.app.training.data.Muscle
import se.myos.app.training.data.TrackType
import se.myos.app.training.data.WExercise
import se.myos.app.training.data.Workout
import se.myos.app.training.data.isRepBased
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

const val WEEKLY_TARGET = 4

data class PR(val exerciseName: String, val label: String, val value: String)

object Stats {

    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun dateOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    fun mondayOf(date: LocalDate): LocalDate = date.with(DayOfWeek.MONDAY)

    fun startMs(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()

    /** Volume = kg × reps over completed working sets of weight & reps exercises. */
    fun volume(w: Workout, exById: Map<String, Exercise>): Double =
        w.exercises.sumOf { e -> exerciseVolume(e, exById[e.exerciseId]?.type) }

    fun exerciseVolume(e: WExercise, type: TrackType?): Double {
        if (type != TrackType.WEIGHT_REPS) return 0.0
        return e.sets.filter { it.done && !it.warmup }.sumOf { (it.weight ?: 0.0) * (it.reps ?: 0) }
    }

    fun workingSets(w: Workout): Int = w.exercises.sumOf { e -> e.sets.count { it.done && !it.warmup } }

    fun duration(w: Workout): Long = (w.endedAt ?: System.currentTimeMillis()) - w.startedAt

    fun workoutsInWeek(workouts: List<Workout>, monday: LocalDate): List<Workout> {
        val from = startMs(monday)
        val to = startMs(monday.plusWeeks(1))
        return workouts.filter { it.startedAt in from until to }
    }

    /** Days (0 = Monday) of the given week that had a workout. */
    fun trainedDays(workouts: List<Workout>, monday: LocalDate): Set<Int> =
        workoutsInWeek(workouts, monday).map { dateOf(it.startedAt).dayOfWeek.value - 1 }.toSet()

    /** Consecutive weeks with at least one workout, counting back from this week (or last week if this one is empty so far). */
    fun weekStreak(workouts: List<Workout>): Int {
        if (workouts.isEmpty()) return 0
        var monday = mondayOf(LocalDate.now(zone))
        if (workoutsInWeek(workouts, monday).isEmpty()) monday = monday.minusWeeks(1)
        var streak = 0
        while (workoutsInWeek(workouts, monday).isNotEmpty()) {
            streak++
            monday = monday.minusWeeks(1)
        }
        return streak
    }

    private val weekLabelFmt = DateTimeFormatter.ofPattern("d/M", Locale.ENGLISH)

    /** Last [weeks] weeks of volume, oldest first: (label, kg). */
    fun weeklyVolume(workouts: List<Workout>, exById: Map<String, Exercise>, weeks: Int = 8): List<Pair<String, Double>> {
        val thisMonday = mondayOf(LocalDate.now(zone))
        return (weeks - 1 downTo 0).map { back ->
            val monday = thisMonday.minusWeeks(back.toLong())
            val vol = workoutsInWeek(workouts, monday).sumOf { volume(it, exById) }
            monday.format(weekLabelFmt) to vol
        }
    }

    /**
     * Hard sets per muscle: a set counts 1 for the primary muscle and 0.5 for each secondary one.
     * FULL_BODY as primary spreads to the secondary muscles only.
     */
    fun muscleSets(workouts: List<Workout>, exById: Map<String, Exercise>): Map<Muscle, Double> {
        val result = mutableMapOf<Muscle, Double>()
        workouts.forEach { w ->
            w.exercises.forEach { e ->
                val ex = exById[e.exerciseId] ?: return@forEach
                val n = e.sets.count { it.done && !it.warmup }.toDouble()
                if (n <= 0.0) return@forEach
                if (ex.muscle != Muscle.FULL_BODY) result[ex.muscle] = (result[ex.muscle] ?: 0.0) + n
                ex.secondary.forEach { m -> if (m != ex.muscle) result[m] = (result[m] ?: 0.0) + n * 0.5 }
            }
        }
        return result
    }

    fun muscleSetsThisWeek(workouts: List<Workout>, exById: Map<String, Exercise>): Map<Muscle, Double> =
        muscleSets(workoutsInWeek(workouts, mondayOf(LocalDate.now(zone))), exById)

    /** 0..1 intensity per muscle, for the body map. */
    fun intensity(sets: Map<Muscle, Double>, full: Double): Map<Muscle, Float> =
        sets.mapValues { (_, v) -> (v / full).coerceIn(0.0, 1.0).toFloat() }

    /** Working sets per rep zone over the last [days] days (rep-based exercises only). */
    fun zoneSets(workouts: List<Workout>, exById: Map<String, Exercise>, days: Long = 28): Map<Goal, Int> {
        val from = startMs(LocalDate.now(zone).minusDays(days - 1))
        val out = mutableMapOf(Goal.STRENGTH to 0, Goal.HYPERTROPHY to 0, Goal.ENDURANCE to 0)
        workouts.filter { it.startedAt >= from }.forEach { w ->
            w.exercises.forEach { e ->
                val type = exById[e.exerciseId]?.type ?: return@forEach
                if (!type.isRepBased()) return@forEach
                e.sets.filter { it.done && !it.warmup && (it.reps ?: 0) > 0 }.forEach { s ->
                    val z = Goal.zoneOf(s.reps ?: 0)
                    out[z] = (out[z] ?: 0) + 1
                }
            }
        }
        return out
    }

    /** Best estimated 1RM ever logged for a weight & reps exercise. */
    fun bestE1rm(sessions: List<WExercise>): Double =
        sessions.flatMap { e -> e.sets.filter { it.done && !it.warmup } }
            .maxOfOrNull { Progression.e1rm(it.weight ?: 0.0, it.reps ?: 0) } ?: 0.0

    /** Personal records set in [w], compared with every earlier workout. A first-ever session is not a PR. */
    fun prs(w: Workout, all: List<Workout>, exById: Map<String, Exercise>): List<PR> {
        val out = mutableListOf<PR>()
        val earlier = all.filter { it.startedAt < w.startedAt }
        for (e in w.exercises) {
            val ex = exById[e.exerciseId] ?: continue
            val now = e.sets.filter { it.done && !it.warmup }
            if (now.isEmpty()) continue
            val before = earlier.flatMap { pw -> pw.exercises.filter { it.exerciseId == e.exerciseId } }
                .flatMap { it.sets }
                .filter { it.done && !it.warmup }
            if (before.isEmpty()) continue

            when (ex.type) {
                TrackType.WEIGHT_REPS -> {
                    val maxW = now.maxOf { it.weight ?: 0.0 }
                    if (maxW > before.maxOf { it.weight ?: 0.0 }) out += PR(ex.name, "Heaviest weight", "${fmtNum(maxW)} kg")
                    val best = now.maxOf { Progression.e1rm(it.weight ?: 0.0, it.reps ?: 0) }
                    val prevBest = before.maxOf { Progression.e1rm(it.weight ?: 0.0, it.reps ?: 0) }
                    if (best > prevBest + 0.01) out += PR(ex.name, "Best est. 1RM", "${fmtNum(best)} kg")
                }
                TrackType.WEIGHT_DISTANCE -> {
                    val maxW = now.maxOf { it.weight ?: 0.0 }
                    if (maxW > before.maxOf { it.weight ?: 0.0 }) out += PR(ex.name, "Heaviest load", "${fmtNum(maxW)} kg")
                }
                TrackType.REPS_ONLY -> {
                    val maxR = now.maxOf { it.reps ?: 0 }
                    if (maxR > before.maxOf { it.reps ?: 0 }) out += PR(ex.name, "Most reps", "$maxR reps")
                }
                TrackType.TIME -> {
                    val maxR = now.maxOf { it.reps ?: 0 }
                    if (maxR > before.maxOf { it.reps ?: 0 }) out += PR(ex.name, "Longest hold", "$maxR s")
                }
                TrackType.ASSISTED -> {
                    val qualifying = now.filter { (it.reps ?: 0) >= e.repMin }
                    val prevQualifying = before.filter { (it.reps ?: 0) >= e.repMin }
                    if (qualifying.isNotEmpty() && prevQualifying.isNotEmpty()) {
                        val least = qualifying.minOf { it.weight ?: 0.0 }
                        if (least < prevQualifying.minOf { it.weight ?: 0.0 }) {
                            out += PR(ex.name, "Least assistance", "-${fmtNum(least)} kg × ${e.repMin}+")
                        }
                    }
                }
            }
        }
        return out
    }
}
