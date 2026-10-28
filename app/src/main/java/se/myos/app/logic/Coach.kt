package se.myos.app.logic

import se.myos.app.data.AppData
import se.myos.app.data.BodyGoal
import se.myos.app.data.BodyMode
import se.myos.app.data.NutritionTarget
import se.myos.app.training.data.Routine
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** Keeps the body plan, the training week and the calorie targets in step. */
object Coach {

    /** The training week from the schedule: days, average session length of the planned routines, running km. */
    fun training(d: AppData, routines: List<Routine>): BodyPlan.Training {
        val plans = DayOfWeek.values().mapNotNull { d.settings.schedule[it] }
        val trainDays = plans.filter { it.train }
        val mins = trainDays.mapNotNull { p -> routines.firstOrNull { it.id == p.routineId } }
            .map { r -> r.exercises.sumOf { it.sets * (it.restSec + 40) } / 60 }
        val runs = plans.count { it.run }
        val recent = d.runs.sortedByDescending { it.date }.take(6).map { it.km }
        val kmPerRun = if (recent.isNotEmpty()) recent.average() else 6.0
        return BodyPlan.Training(
            days = if (d.settings.showTraining) trainDays.size else 0,
            sessionMin = if (mins.isEmpty()) 60 else mins.average().roundToInt().coerceIn(20, 150),
            runKmWeek = if (d.settings.showRunning) runs * kmPerRun else 0.0,
        )
    }

    /**
     * Calories you actually burn, measured from the last 3 weeks: average intake minus the energy in the weight change.
     * Needs at least 10 days of food logs and 5 weigh-ins spread over 10+ days; null until then.
     */
    fun measuredTdee(d: AppData, today: LocalDate = LocalDate.now()): Double? {
        val from = today.minusDays(21)
        val days = (0 until 21).map { from.plusDays(it.toLong()) }.filter { it.isBefore(today) }
        val logged = days.map { Nutrition.day(d, it).kcal }.filter { it > 800 }
        if (logged.size < 10) return null
        val w = d.weighIns.filter { it.weight != null && !it.date.isBefore(from) && it.date.isBefore(today) }
        if (w.size < 5) return null
        val span = ChronoUnit.DAYS.between(w.first().date, w.last().date)
        if (span < 10) return null
        // least-squares slope in kg per day
        val xs = w.map { ChronoUnit.DAYS.between(from, it.date).toDouble() }
        val ys = w.map { it.weight!! }
        val mx = xs.average(); val my = ys.average()
        val slope = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / xs.indices.sumOf { (xs[it] - mx) * (xs[it] - mx) }.coerceAtLeast(1e-6)
        val t = logged.average() - slope * 7700
        return t.takeIf { it in 1200.0..5500.0 }
    }

    /** The plan as it stands today, from the latest numbers, the current training week and the goal's settings. */
    fun current(d: AppData, routines: List<Routine>, g: BodyGoal? = d.bodyGoal): BodyPlan.Result? {
        g ?: return null
        val w = d.weighIns.lastOrNull { it.weight != null }?.weight ?: g.startWeight
        val bf = d.weighIns.lastOrNull { it.bodyFat != null }?.bodyFat ?: g.startBodyFat
        val m = d.weighIns.lastOrNull { it.muscle != null }?.muscle ?: g.startMuscle
        return BodyPlan.plan(
            LocalDate.now(), w, if (g.mode == BodyMode.WEIGHT) null else bf, m, g.mode, g.pace,
            targetBodyFat = when {
                g.mode == BodyMode.WEIGHT -> null
                g.aim == se.myos.app.data.Aim.CUT || g.aim == se.myos.app.data.Aim.RECOMP -> g.goalBodyFat
                g.aim == null && g.goalMuscle == null -> g.goalBodyFat
                else -> null
            },
            targetMuscle = g.goalMuscle,
            targetWeight = if (g.mode == BodyMode.WEIGHT) g.goalWeight else null,
            aim0 = g.aim, profile = d.profile, training = training(d, routines),
            fixedKcal = g.kcal, measuredTdee = measuredTdee(d),
        )
    }

    /** Food targets that follow the plan. Null when there's no body goal. */
    fun targets(d: AppData, routines: List<Routine>): NutritionTarget? =
        current(d, routines)?.let { NutritionTarget(it.kcal, it.protein, it.carbs, it.fat) }

    /** Suggested training days for the plan, spread over the week. */
    fun spread(days: Int): List<DayOfWeek> = when (days.coerceIn(1, 7)) {
        1 -> listOf(DayOfWeek.WEDNESDAY)
        2 -> listOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)
        3 -> listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
        4 -> listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        5 -> listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)
        6 -> listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)
        else -> DayOfWeek.values().toList()
    }
}
