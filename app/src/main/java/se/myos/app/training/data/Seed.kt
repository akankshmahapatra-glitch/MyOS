package se.myos.app.training.data

import se.myos.app.training.data.Goal.ENDURANCE
import se.myos.app.training.data.Goal.HYPERTROPHY
import se.myos.app.training.data.Goal.STRENGTH

/** The 4-day program. Only used on first launch. */
object Seed {

    private fun re(id: String, goal: Goal, sets: Int, min: Int, max: Int, rest: Int, note: String = "") =
        RoutineExercise(exerciseId = id, sets = sets, repMin = min, repMax = max, restSec = rest, note = note, goal = goal)

    val routines: List<Routine> = listOf(
        Routine(
            id = "day1",
            name = "Day 1 · Chest & Biceps",
            subtitle = "Chest, biceps and shoulders. Muscle first, strength second.",
            exercises = listOf(
                re("bench", STRENGTH, 3, 4, 6, 180, "Strength anchor. Leave 1-2 reps in reserve."),
                re("incline_db_press", HYPERTROPHY, 3, 6, 10, 150),
                re("chest_press", HYPERTROPHY, 3, 8, 12, 120),
                re("chest_fly", HYPERTROPHY, 2, 12, 15, 90, "Pause in the squeeze."),
                re("cable_lateral_raise", HYPERTROPHY, 3, 12, 20, 60),
                re("ez_preacher_curl", HYPERTROPHY, 3, 8, 12, 90),
                re("incline_curl", HYPERTROPHY, 2, 10, 15, 75),
                re("hammer_curl", HYPERTROPHY, 2, 10, 12, 75),
                re("crunch_machine", HYPERTROPHY, 3, 10, 15, 60),
            ),
        ),
        Routine(
            id = "day2",
            name = "Day 2 · Lower Strength",
            subtitle = "Heavy squats and hinges, plus core.",
            exercises = listOf(
                re("squat", STRENGTH, 4, 3, 5, 180, "Heavy. Take the full 3 minutes."),
                re("rdl", STRENGTH, 3, 5, 8, 150),
                re("bss", STRENGTH, 3, 6, 8, 120, "Per leg. Weight is per dumbbell."),
                re("calf_raise", HYPERTROPHY, 3, 8, 12, 90),
                re("ab_wheel", HYPERTROPHY, 3, 6, 12, 60, "Start from your knees."),
                re("pallof", ENDURANCE, 3, 12, 15, 45, "Per side."),
            ),
        ),
        Routine(
            id = "day3",
            name = "Day 3 · Back & Triceps",
            subtitle = "Back width, rear delts and triceps.",
            exercises = listOf(
                re("assisted_pullup", STRENGTH, 3, 5, 8, 120, "Log the assistance. Lower it every 1-2 weeks."),
                re("pullup_negative", STRENGTH, 2, 2, 3, 90, "Jump up, take 5 seconds to lower."),
                re("seated_row", HYPERTROPHY, 4, 6, 10, 150),
                re("lat_pulldown", HYPERTROPHY, 3, 8, 12, 120),
                re("single_arm_pulldown", HYPERTROPHY, 2, 10, 12, 75, "Per arm."),
                re("rear_delt_fly", HYPERTROPHY, 3, 12, 20, 60),
                re("oh_tri_ext", HYPERTROPHY, 3, 10, 12, 90),
                re("tri_pushdown", HYPERTROPHY, 2, 12, 15, 75),
                re("hanging_leg_raise", HYPERTROPHY, 3, 8, 15, 60),
            ),
        ),
        Routine(
            id = "day4",
            name = "Day 4 · Athletic Lower",
            subtitle = "Power, speed and agility. Jumps first, while fresh.",
            exercises = listOf(
                re("box_jump", STRENGTH, 4, 3, 3, 120, "Explosive. Step down, full rest."),
                re("deadlift", STRENGTH, 4, 3, 5, 180, "Heavy and fast off the floor."),
                re("walking_lunge", STRENGTH, 3, 8, 10, 90, "Per leg."),
                re("lateral_bound", STRENGTH, 3, 5, 5, 90, "Per side. Stick the landing."),
                re("step_up", STRENGTH, 3, 6, 8, 90, "Per leg."),
                re("side_plank", ENDURANCE, 3, 30, 45, 45, "Per side."),
            ),
        ),
    )

    fun data(): AppData = AppData(
        exercises = emptyList(), // built-ins come from Library
        routines = routines,
        workouts = emptyList(),
        active = null,
    )
}
