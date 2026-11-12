package se.myos.app.logic

import se.myos.app.data.Settings

/**
 * The parts of MyOS you can switch on, and the "level" that follows from them.
 *
 *  - Level 1: one module. The app is only that (a workout logger, a food tracker...). No empty cards for the rest.
 *  - Level 2: a few modules. They share context (the night review shows what you track, the + button logs it).
 *  - Level 3: the Plan Engine is on: a body goal plus food and/or training. Calories, training week and
 *    deadline are linked, and the coach notes appear.
 *
 * Every screen asks these functions instead of checking settings one by one, so turning a module off
 * removes it everywhere (Today, Track, Review, the + menu, reminders).
 */
object Modules {

    enum class M(val label: String) { BODY("Body"), FOOD("Food"), SLEEP("Sleep"), TRAINING("Training"), RUNNING("Running"), SCREEN("Screen time"), HABITS("Daily habits") }

    fun on(s: Settings): Set<M> = buildSet {
        if (s.showBody) add(M.BODY); if (s.showFood) add(M.FOOD); if (s.showSleep) add(M.SLEEP)
        if (s.showTraining) add(M.TRAINING); if (s.showRunning) add(M.RUNNING); if (s.showScreen) add(M.SCREEN)
        if (s.showHabits) add(M.HABITS)
    }

    /** The Plan Engine needs a body goal to aim at, and food or training to steer with. */
    fun engine(s: Settings): Boolean = s.showBody && (s.showFood || s.showTraining)

    fun level(s: Settings): Int = when {
        engine(s) -> 3
        on(s).size <= 1 -> 1
        else -> 2
    }

    /** Anything in the Track tab (Body, Food, Sleep, Run, Screen)? A training-only user doesn't need it. */
    fun hasTrack(s: Settings) = s.showBody || s.showFood || s.showSleep || s.showRunning || s.showScreen || s.showHabits

    /** Planned days (the week strip, today's session) only matter with training or running. */
    fun hasSchedule(s: Settings) = s.showTraining || s.showRunning

    /** The night review is worth it when there's something to look back on besides a workout. */
    fun hasNightReview(s: Settings) = s.showHabits || s.showFood || s.showBody || s.showSleep

    /** The morning reminder is for weighing in and today's goals. */
    fun hasMorning(s: Settings) = s.showBody || s.showHabits || s.showFood

    fun with(s: Settings, m: M, value: Boolean): Settings = when (m) {
        M.BODY -> s.copy(showBody = value); M.FOOD -> s.copy(showFood = value); M.SLEEP -> s.copy(showSleep = value)
        M.TRAINING -> s.copy(showTraining = value); M.RUNNING -> s.copy(showRunning = value); M.SCREEN -> s.copy(showScreen = value)
        M.HABITS -> s.copy(showHabits = value)
    }
}
