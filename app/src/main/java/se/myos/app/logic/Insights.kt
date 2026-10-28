package se.myos.app.logic

import se.myos.app.data.AppData
import se.myos.app.training.data.Routine
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Puts the Plan Engine's working into words: where the burn number comes from, how this week's training
 * moves the finish date, and how moved or extra workouts were counted. Shown as "coach notes".
 */
object Insights {

    enum class Tone { INFO, GOOD, WARN }

    data class Note(val id: String, val title: String, val body: String, val tone: Tone = Tone.INFO)

    /** How the daily burn is worked out, step by step. */
    data class Burn(
        val formula: String,       // "Katch-McArdle (from lean mass)" or "Mifflin-St Jeor"
        val bmr: Int,
        val activity: String,
        val movement: Int,         // BMR × activity
        val training: Int,         // workouts + runs from the schedule, per day
        val estimated: Int,        // movement + training
        val measured: Int?,        // from your own logs, when there's enough data
        val used: Int,             // what the plan uses (blend of the two)
        val loggedDays: Int,       // food days in the last 3 weeks (10 needed)
        val weighIns: Int,         // weigh-ins in the last 3 weeks (5 needed)
        val target: Int?,          // calorie target when it follows the plan
    ) {
        val balance get() = target?.let { it - used }
    }

    fun burn(d: AppData, routines: List<Routine>, today: LocalDate = LocalDate.now()): Burn? {
        val w = d.weighIns.lastOrNull { it.weight != null }?.weight ?: d.bodyGoal?.startWeight ?: return null
        val bf = d.weighIns.lastOrNull { it.bodyFat != null }?.bodyFat ?: d.bodyGoal?.startBodyFat
        val p = d.profile
        val t = Coach.training(d, routines)
        val bmr = BodyPlan.bmr(p, w, bf)
        val movement = bmr * p.activity.factor
        val training = (t.days * BodyPlan.sessionKcal(w, t.sessionMin) + BodyPlan.runKcal(w, t.runKmWeek)) / 7.0
        val est = movement + training
        val measured = Coach.measuredTdee(d, today)
        val used = if (measured == null) est else 0.4 * est + 0.6 * measured
        val from = today.minusDays(21)
        val logged = (1..21).count { Nutrition.day(d, today.minusDays(it.toLong())).kcal > 800 }
        val weighs = d.weighIns.count { it.weight != null && !it.date.isBefore(from) && it.date.isBefore(today) }
        val plan = if (d.settings.autoNutrition) Coach.current(d, routines) else null
        return Burn(
            formula = if (bf != null && bf in 3.0..60.0) "Katch-McArdle, from your lean mass" else "Mifflin-St Jeor, from height, age and sex",
            bmr = bmr.roundToInt(), activity = p.activity.label.lowercase(), movement = movement.roundToInt(),
            training = training.roundToInt(), estimated = est.roundToInt(), measured = measured?.roundToInt(), used = used.roundToInt(),
            loggedDays = logged, weighIns = weighs, target = plan?.kcal ?: d.nutrition.kcal.takeIf { d.settings.showFood },
        )
    }

    /** Coach notes, most useful first. */
    fun notes(d: AppData, routines: List<Routine>, log: List<WeekPlan.Done>, today: LocalDate = LocalDate.now()): List<Note> {
        val s = d.settings
        val out = mutableListOf<Note>()
        fun day(x: LocalDate) = x.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        fun routine(id: String?) = routines.firstOrNull { it.id == id }?.name?.substringAfter("· ")

        // 1. Retroactive matching this week.
        if (s.showTraining) {
            val wk = WeekPlan.of(d, today, log, today)
            wk.slots.filter { it.state == WeekPlan.State.MOVED && it.doneOn != null }.forEach { sl ->
                out += Note("moved-${sl.date}", "${routine(sl.routineId) ?: "Workout"} counted for ${day(sl.date)}",
                    "You did it on ${day(sl.doneOn!!)}, so ${day(sl.date)}'s session is ticked off and the rest of the week stays as planned.", Tone.GOOD)
            }
            // 2. Extra sessions and what they do to the plan.
            val g = d.bodyGoal
            if (wk.extras.isNotEmpty()) {
                val w = d.weighIns.lastOrNull { it.weight != null }?.weight ?: g?.startWeight ?: 75.0
                val mins = Coach.training(d, routines).sessionMin
                val kcal = (BodyPlan.sessionKcal(w, mins) * wk.extras.size).roundToInt()
                val cut = g != null && BodyPlan.direction(g) == BodyPlan.Direction.CUT
                val body = if (cut && s.showBody) {
                    val p = Coach.current(d, routines)
                    val daysSooner = p?.weeklyKg?.takeIf { abs(it) > 0.01 }?.let { kgWeek -> (kcal / 7700.0) / abs(kgWeek) * 7 }
                    "About $kcal extra calories burned. Your calories stay the same on a cut, so this comes off your weight" +
                        (daysSooner?.takeIf { it >= 0.5 }?.let { " and brings the finish about ${it.roundToInt().coerceAtLeast(1)} day${if (it >= 1.5) "s" else ""} closer" } ?: "") + "."
                } else if (g != null && s.showBody && s.showFood) "About $kcal extra calories burned. On a bulk or recomp it's eaten back, so eat a little more today and the muscle side moves a bit faster."
                else "About $kcal extra calories burned."
                out += Note("extra-${today}", if (wk.extras.size == 1) "Extra session this week" else "${wk.extras.size} extra sessions this week", body, Tone.GOOD)
            }
        }

        // 3. Finish date at the current training week vs the plan.
        val g = d.bodyGoal
        if (s.showBody && g != null) {
            Coach.current(d, routines)?.let { p ->
                val diff = ChronoUnit.DAYS.between(g.endDate, p.endDate)
                val week = Coach.training(d, routines).days
                when {
                    abs(diff) < 4 -> out += Note("finish", "On course for ${Fmt.date(g.endDate)}", "With $week training day${if (week == 1) "" else "s"} a week and your current numbers, the plan still finishes on time.", Tone.GOOD)
                    diff < 0 -> out += Note("finish", "Finishing ${-diff} days early", "At your current numbers and $week training days a week you reach the goal around ${Fmt.date(p.endDate)} instead of ${Fmt.date(g.endDate)}.", Tone.GOOD)
                    else -> out += Note("finish", "Running $diff days behind", "At your current numbers the goal lands around ${Fmt.date(p.endDate)} (plan: ${Fmt.date(g.endDate)}). A training day more, or tighter logging, brings it back.", Tone.WARN)
                }
            }
        }

        // 4. Where the burn comes from: estimated, or measured from your logs.
        if (s.showBody || s.showFood) burn(d, routines, today)?.let { b ->
            out += if (b.measured != null) Note("burn", "Your burn is now measured: ${Nutrition.kcal(b.used.toDouble())} cal a day",
                "From ${b.loggedDays} days of food and ${b.weighIns} weigh-ins: you burn about ${Nutrition.kcal(b.measured.toDouble())}. " +
                    "The formula said ${Nutrition.kcal(b.estimated.toDouble())}; the plan blends the two (60% measured)." +
                    (b.target?.let { " Your target is ${Nutrition.kcal(it.toDouble())}." } ?: ""), Tone.GOOD)
            else Note("burn", "Burn estimated at ${Nutrition.kcal(b.used.toDouble())} cal a day",
                "Resting ${b.bmr} (${b.formula}) × ${b.activity} movement + ${b.training} for your workouts and runs. " +
                    "Log food on ${maxOf(0, 10 - b.loggedDays)} more days and weigh in ${maxOf(0, 5 - b.weighIns)} more times, and it's measured from your own data instead.")
        }
        return out
    }
}
