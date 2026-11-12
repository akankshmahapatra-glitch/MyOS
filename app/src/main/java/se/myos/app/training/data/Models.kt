package se.myos.app.training.data

import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/** How an exercise is measured. Decides the two inputs and how progression works. */
enum class TrackType {
    WEIGHT_REPS,      // kg x reps
    REPS_ONLY,        // bodyweight reps, optional added kg
    ASSISTED,         // assistance kg (lower is better) x reps
    TIME,             // seconds, optional added kg
    WEIGHT_DISTANCE,  // kg x metres (sled, carries)
}

enum class Muscle(val label: String) {
    CHEST("Chest"),
    BACK("Lats & mid back"),
    TRAPS("Traps"),
    SHOULDERS("Shoulders"),
    BICEPS("Biceps"),
    TRICEPS("Triceps"),
    FOREARMS("Forearms"),
    CORE("Abs"),
    OBLIQUES("Obliques"),
    LOWER_BACK("Lower back"),
    QUADS("Quads"),
    HAMSTRINGS("Hamstrings"),
    GLUTES("Glutes"),
    ADDUCTORS("Adductors"),
    CALVES("Calves"),
    FULL_BODY("Full body"),
}

enum class Equipment(val label: String) {
    BARBELL("Barbell"),
    DUMBBELL("Dumbbell"),
    MACHINE("Machine"),
    CABLE("Cable"),
    BODYWEIGHT("Bodyweight"),
    KETTLEBELL("Kettlebell"),
    BAND("Band"),
    OTHER("Other"),
}

/**
 * Training goal of an exercise slot. Decides the default rep range and rest, and how
 * progression is worded and paced.
 *
 * Rep zones (per working set): 1-5 strength, 6-12 hypertrophy, 13+ endurance.
 */
enum class Goal(val label: String, val zone: String, val restSec: Int, val blurb: String) {
    STRENGTH("Strength", "1-5 reps", 180, "Heavy, crisp reps with 1-2 left in the tank. Long rests. Builds maximal force."),
    HYPERTROPHY("Hypertrophy", "6-12 reps", 90, "Moderate load taken close to failure (0-2 reps left). Builds muscle size."),
    ENDURANCE("Endurance", "13+ reps", 45, "Lighter load, high reps, short rests. Builds work capacity and muscular endurance."),
    ;

    /** Default rep (or seconds / metres) range for this goal and tracking type. */
    fun range(type: TrackType): Pair<Int, Int> = when (type) {
        TrackType.TIME -> when (this) {
            STRENGTH -> 15 to 30
            HYPERTROPHY -> 30 to 45
            ENDURANCE -> 45 to 90
        }
        TrackType.WEIGHT_DISTANCE -> when (this) {
            STRENGTH -> 10 to 15
            HYPERTROPHY -> 15 to 25
            ENDURANCE -> 30 to 50
        }
        else -> when (this) {
            STRENGTH -> 3 to 5
            HYPERTROPHY -> 8 to 12
            ENDURANCE -> 15 to 20
        }
    }

    companion object {
        /** Which zone a rep-based working set falls in. */
        fun zoneOf(reps: Int): Goal = when {
            reps <= 5 -> Goal.STRENGTH
            reps <= 12 -> Goal.HYPERTROPHY
            else -> Goal.ENDURANCE
        }

        /** Best guess for older data that has no goal stored, from the middle of the range. */
        fun infer(type: TrackType?, repMin: Int, repMax: Int): Goal {
            val mid = (repMin + repMax) / 2
            return when (type) {
                TrackType.TIME -> if (mid <= 30) Goal.STRENGTH else if (mid <= 45) Goal.HYPERTROPHY else Goal.ENDURANCE
                TrackType.WEIGHT_DISTANCE -> if (mid <= 20) Goal.STRENGTH else if (mid <= 30) Goal.HYPERTROPHY else Goal.ENDURANCE
                else -> zoneOf(mid)
            }
        }
    }
}

data class Exercise(
    val id: String,
    val name: String,
    val muscle: Muscle,
    val type: TrackType,
    /** Weight (or seconds for TIME) to add when the top of the rep range is reached. */
    val increment: Double,
    val restSec: Int,
    val custom: Boolean = false,
    val secondary: List<Muscle> = emptyList(),
    val equipment: Equipment = Equipment.OTHER,
    /** One or two form cues. */
    val cue: String = "",
)

data class RoutineExercise(
    val exerciseId: String,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val restSec: Int,
    val note: String = "",
    val goal: Goal = Goal.HYPERTROPHY,
)

data class Routine(
    val id: String,
    val name: String,
    val subtitle: String,
    val exercises: List<RoutineExercise>,
)

data class WSet(
    val id: Long = Ids.next(),
    val warmup: Boolean = false,
    val weight: Double? = null,
    val reps: Int? = null,
    val done: Boolean = false,
)

data class WExercise(
    val uid: Long = Ids.next(),
    val exerciseId: String,
    val repMin: Int,
    val repMax: Int,
    val restSec: Int,
    val note: String = "",
    val sets: List<WSet>,
    val goal: Goal = Goal.HYPERTROPHY,
)

data class Workout(
    val id: String = Ids.uuid(),
    val routineId: String?,
    val name: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val exercises: List<WExercise>,
)

data class AppData(
    val exercises: List<Exercise>,
    val routines: List<Routine>,
    val workouts: List<Workout>,
    val active: Workout?,
    /** Sticky notes per exercise id (seat height, grip, "left knee: go lighter"), shown every time you do it. */
    val notes: Map<String, String> = emptyMap(),
)

object Ids {
    private val counter = AtomicLong(System.currentTimeMillis() * 1000L)
    fun next(): Long = counter.incrementAndGet()
    fun uuid(): String = UUID.randomUUID().toString()
}

/** Name of the load value. */
fun TrackType.loadLabel(): String = when (this) {
    TrackType.WEIGHT_REPS -> "Weight"
    TrackType.REPS_ONLY -> "Added weight"
    TrackType.ASSISTED -> "Assistance"
    TrackType.TIME -> "Added weight"
    TrackType.WEIGHT_DISTANCE -> "Load"
}

/** Name of the second value. */
fun TrackType.countLabel(): String = when (this) {
    TrackType.TIME -> "Seconds"
    TrackType.WEIGHT_DISTANCE -> "Metres"
    else -> "Reps"
}

/** Suffix used after the second value ("30s", "20m", "8"). */
fun TrackType.unit2(): String = when (this) {
    TrackType.TIME -> "s"
    TrackType.WEIGHT_DISTANCE -> "m"
    else -> ""
}

/** True when the load is the main input you'd normally fill in. */
fun TrackType.usesLoad(): Boolean =
    this == TrackType.WEIGHT_REPS || this == TrackType.WEIGHT_DISTANCE || this == TrackType.ASSISTED

/** Step for the second value's +/- buttons. */
fun TrackType.countStep(): Int = when (this) {
    TrackType.TIME -> 5
    TrackType.WEIGHT_DISTANCE -> 5
    else -> 1
}

/** True when sets of this type count towards rep zones (strength/hypertrophy/endurance). */
fun TrackType.isRepBased(): Boolean =
    this == TrackType.WEIGHT_REPS || this == TrackType.REPS_ONLY || this == TrackType.ASSISTED

fun TrackType.label(): String = when (this) {
    TrackType.WEIGHT_REPS -> "Weight & reps"
    TrackType.REPS_ONLY -> "Bodyweight reps"
    TrackType.ASSISTED -> "Assisted"
    TrackType.TIME -> "Duration"
    TrackType.WEIGHT_DISTANCE -> "Weight & distance"
}
