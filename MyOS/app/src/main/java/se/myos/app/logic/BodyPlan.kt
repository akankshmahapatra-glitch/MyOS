package se.myos.app.logic

import se.myos.app.data.Aim
import se.myos.app.data.BodyGoal
import se.myos.app.data.BodyMode
import se.myos.app.data.Checkpoint
import se.myos.app.data.Experience
import se.myos.app.data.Pace
import se.myos.app.data.Profile
import se.myos.app.data.Sex
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * One engine for the body goal, calories and training, so they always agree.
 *
 * 1. Calories burned (TDEE) = resting burn (Katch-McArdle from lean mass when body fat is known, else Mifflin-St Jeor)
 *    × daily movement (which includes digestion) + the workouts in your weekly schedule + runs.
 *    After two weeks of weigh-ins and food logs, the measured burn from your own data is blended in (Coach.measuredTdee).
 * 2. The goal and pace set the intake:
 *    - Lose fat: a deficit of 0.5% (realistic) or 0.85% (optimistic) of body weight a week, capped at 25-30% of TDEE
 *      and lower when already lean. Calories are then FIXED: training more burns more, so you get there sooner.
 *    - Build muscle: muscle-gain rate by experience (beginner > intermediate > advanced) and pace; a small surplus to match.
 *      Calories FOLLOW training: an extra session is eaten back so the surplus stays the same.
 *    - Recomp: about maintenance (5% or 10% under). Works well for beginners, people coming back and people with
 *      more body fat; slow for trained, lean people (the plan says so).
 * 3. The week-by-week simulation tracks fat and lean mass separately: energy balance moves the weight, training
 *    volume and experience decide how much of it is muscle. That gives the deadline and a checkpoint every 4 weeks.
 * 4. Training: a recommended number of days and weekly sets per muscle for the goal and pace. More training days
 *    than recommended speed up muscle gain (with diminishing returns); fewer slow it down.
 */
object BodyPlan {

    enum class Direction(val label: String) { CUT("Cut"), BULK("Lean bulk"), RECOMP("Recomp"), MAINTAIN("Maintain") }

    /** What the plan needs to know about your week. */
    data class Training(val days: Int = 4, val sessionMin: Int = 60, val runKmWeek: Double = 0.0)

    data class Result(
        val direction: Direction,
        val goalWeight: Double,
        val goalBodyFat: Double,
        val goalMuscle: Double?,
        val endDate: LocalDate,
        val weeks: Int,
        val weeklyKg: Double,
        val checkpoints: List<Checkpoint>,
        /** Plain-words notes: warnings and what comes next. */
        val notes: List<String>,
        // energy and food
        val bmr: Int,
        val tdee: Int,
        val kcal: Int,
        val protein: Int,
        val fat: Int,
        val carbs: Int,
        // training
        val recDays: Int,
        val recSets: IntRange,
        val muscleKgMonth: Double,
    ) {
        val balance get() = kcal - tdee
    }

    private fun r1(v: Double) = (v * 10).roundToInt() / 10.0
    private fun r50(v: Double) = (v / 50).roundToInt() * 50

    // ------------------------------------------------------------------------------------------
    // energy
    // ------------------------------------------------------------------------------------------

    fun bmr(p: Profile, weight: Double, bodyFat: Double?): Double =
        if (bodyFat != null && bodyFat in 3.0..60.0) 370 + 21.6 * weight * (1 - bodyFat / 100)
        else 10 * weight + 6.25 * p.heightCm - 5 * p.age + if (p.sex == Sex.MALE) 5 else -161

    /** Net calories of one lifting session (above resting), about 5 METs. */
    fun sessionKcal(weight: Double, minutes: Int) = (5.0 - 1) * weight * minutes / 60.0

    /** Net calories of running, about 0.9 kcal per kg per km. */
    fun runKcal(weight: Double, km: Double) = 0.9 * weight * km

    fun tdee(p: Profile, weight: Double, bodyFat: Double?, t: Training): Double {
        val base = bmr(p, weight, bodyFat) * p.activity.factor
        val exercise = (t.days * sessionKcal(weight, t.sessionMin) + runKcal(weight, t.runKmWeek)) / 7.0
        return base + exercise   // the movement factors already include digestion (thermic effect of food)
    }

    // ------------------------------------------------------------------------------------------
    // rates
    // ------------------------------------------------------------------------------------------

    /** Realistic monthly muscle gain (kg of watch "muscle") at the recommended training volume. */
    private fun muscleMonth(e: Experience, p: Pace, female: Boolean): Double {
        val m = when (e) {
            Experience.BEGINNER -> if (p == Pace.OPTIMISTIC) 0.9 else 0.6
            Experience.INTERMEDIATE -> if (p == Pace.OPTIMISTIC) 0.45 else 0.3
            Experience.ADVANCED -> if (p == Pace.OPTIMISTIC) 0.2 else 0.12
        }
        return if (female) m * 0.6 else m
    }

    fun recommendedDays(aim: Aim, pace: Pace) = when (aim) {
        Aim.CUT -> if (pace == Pace.OPTIMISTIC) 4 else 3
        Aim.BULK, Aim.RECOMP -> if (pace == Pace.OPTIMISTIC) 5 else 4
        Aim.MAINTAIN -> 3
    }

    fun recommendedSets(aim: Aim, pace: Pace): IntRange = when (aim) {
        Aim.CUT -> if (pace == Pace.OPTIMISTIC) 10..14 else 8..12
        Aim.BULK -> if (pace == Pace.OPTIMISTIC) 16..20 else 12..16
        Aim.RECOMP -> if (pace == Pace.OPTIMISTIC) 14..18 else 12..14
        Aim.MAINTAIN -> 6..10
    }

    /** How training days compare with the 4 days the rates assume: none = no muscle gain, more = a bit faster. */
    private fun volumeFactor(days: Int) = if (days <= 0) 0.0 else (days / 4.0).pow(0.45).coerceIn(0.45, 1.2)

    /** Recomp works best for beginners, people coming back and people with more fat to lose. */
    fun recompSuits(e: Experience, bodyFat: Double?, sex: Sex): Boolean {
        val high = if (sex == Sex.MALE) 18.0 else 28.0
        return e == Experience.BEGINNER || (bodyFat != null && bodyFat >= high)
    }

    // ------------------------------------------------------------------------------------------
    // the plan
    // ------------------------------------------------------------------------------------------

    fun plan(
        start: LocalDate,
        weight: Double,
        bodyFat: Double?,
        muscle: Double?,
        mode: BodyMode,
        pace: Pace,
        targetBodyFat: Double? = null,
        targetMuscle: Double? = null,
        targetWeight: Double? = null,
        aim0: Aim? = null,
        profile: Profile = Profile(),
        training: Training = Training(),
        /** Keep these calories instead of planning new ones (used when only the training week changed). */
        fixedKcal: Int? = null,
        /** Measured burn from your own logs, blended in when available. */
        measuredTdee: Double? = null,
    ): Result {
        val notes = mutableListOf<String>()
        val female = profile.sex == Sex.FEMALE
        val bf0 = bodyFat ?: if (female) 28.0 else 20.0
        var lean = weight * (1 - bf0 / 100)
        var fat = weight - lean
        val m0 = muscle

        // ---------- what are we doing? ----------
        val aim = aim0 ?: when {
            mode == BodyMode.WEIGHT -> when {
                targetWeight == null -> Aim.MAINTAIN
                targetWeight < weight - 0.3 -> Aim.CUT
                targetWeight > weight + 0.3 -> Aim.BULK
                else -> Aim.MAINTAIN
            }
            targetBodyFat != null && targetBodyFat < bf0 - 0.3 && targetMuscle != null && m0 != null && targetMuscle > m0 + 0.1 -> Aim.RECOMP
            targetBodyFat != null && targetBodyFat < bf0 - 0.3 -> Aim.CUT
            targetMuscle != null && m0 != null && targetMuscle > m0 + 0.1 -> Aim.BULK
            else -> Aim.MAINTAIN
        }

        // ---------- energy ----------
        fun tdeeAt(w: Double, bf: Double): Double {
            val formula = tdee(profile, w, bf, training)
            // the measured burn is from today's weight: scale it with the weight as the plan moves
            return if (measuredTdee == null) formula else 0.4 * formula + 0.6 * measuredTdee * (w / weight)
        }
        val bmr0 = bmr(profile, weight, bodyFat)
        val tdee0 = tdeeAt(weight, bf0)
        val floorKcal = max(if (female) 1300.0 else 1600.0, bmr0)

        val kcal: Double = fixedKcal?.toDouble() ?: when (aim) {
            Aim.CUT -> {
                var rate = if (pace == Pace.OPTIMISTIC) 0.0085 else 0.005
                val lean0 = if (female) 22.0 else 14.0
                if (bf0 < lean0) { rate *= 0.7; notes += "You're already fairly lean, so the plan slows the cut to protect muscle." }
                val deficit = min(rate * weight * 7700 / 7, tdee0 * if (pace == Pace.OPTIMISTIC) 0.30 else 0.25)
                max(tdee0 - deficit, floorKcal)
            }
            Aim.BULK -> {
                val kgWeek = muscleMonth(profile.experience, pace, female) * volumeFactor(training.days) / 4.345 / 0.55 // total weight incl. water/glycogen and some fat
                tdee0 + min(kgWeek * 6000 / 7, if (pace == Pace.OPTIMISTIC) 500.0 else 300.0)
            }
            Aim.RECOMP -> tdee0 * if (pace == Pace.OPTIMISTIC) 0.90 else 0.95
            Aim.MAINTAIN -> tdee0
        }
        if (fixedKcal == null && aim == Aim.CUT && kcal <= floorKcal + 1) notes += "Calories are at the safe floor (${floorKcal.roundToInt()} cal), so this is as fast as the plan goes."

        // ---------- simulate week by week ----------
        val muscleRate = muscleMonth(profile.experience, pace, female) * volumeFactor(training.days) / 4.345 // kg/week of watch muscle
        var musc = m0 ?: (lean * 0.5)
        val cps = mutableListOf<Checkpoint>()
        var week = 0
        val maxWeeks = 104
        fun bf() = fat / (fat + lean) * 100
        fun w() = fat + lean
        fun reached(): Boolean = when (mode) {
            BodyMode.WEIGHT -> when (aim) {
                Aim.CUT -> w() <= (targetWeight ?: 0.0) + 0.05
                Aim.BULK -> w() >= (targetWeight ?: Double.MAX_VALUE) - 0.05
                else -> week >= 12
            }
            BodyMode.COMPOSITION -> when (aim) {
                Aim.CUT -> bf() <= (targetBodyFat ?: 0.0) + 0.05
                Aim.BULK -> musc >= (targetMuscle ?: Double.MAX_VALUE) - 0.02 || (targetMuscle == null && week >= 16)
                Aim.RECOMP -> (targetBodyFat == null || bf() <= targetBodyFat + 0.05) && (targetMuscle == null || musc >= targetMuscle - 0.02)
                Aim.MAINTAIN -> week >= 12
            }
        }
        var stuck = 0
        while (!reached() && week < maxWeeks) {
            val burn = tdeeAt(w(), bf())
            val energy = (kcal - burn) * 7                      // kcal this week
            // muscle: gained in a surplus or recomp, protected (or slowly lost) in a deficit
            val dMuscle = when (aim) {
                Aim.BULK -> muscleRate
                Aim.RECOMP -> muscleRate * if (recompSuits(profile.experience, bf(), profile.sex)) 0.7 else 0.35
                Aim.CUT -> if (training.days >= 3) muscleRate * (if (profile.experience == Experience.BEGINNER && bf() > 15) 0.3 else 0.0) - (if (pace == Pace.OPTIMISTIC) 0.02 else 0.0)
                                 else -0.05
                Aim.MAINTAIN -> muscleRate * 0.15
            }
            val dLean = dMuscle / 0.55                          // watch muscle is about 55% of lean mass
            val dFat = (energy - dLean * 1800) / 7700
            val before = w()
            lean += dLean; fat = max(fat + dFat, w() * 0.03); musc += dMuscle
            week++
            if (abs(w() - before) < 0.01 && aim != Aim.RECOMP && aim != Aim.MAINTAIN) stuck++ else stuck = 0
            if (stuck > 3) { notes += "At these calories your weight levels off before the target. Pick the faster pace or a closer target."; break }
            if (week % 4 == 0 && !reached()) cps += Checkpoint(start.plusWeeks(week.toLong()), r1(w()), r1(bf()), r1(musc).takeIf { m0 != null })
        }
        week = max(week, 1)
        val end = start.plusWeeks(week.toLong())
        cps += Checkpoint(end, r1(w()), r1(bf()), r1(musc).takeIf { m0 != null })

        // ---------- notes ----------
        if (week >= maxWeeks) notes += "That's more than two years away at this pace. Consider a closer first target."
        if (aim == Aim.CUT && (targetBodyFat ?: 99.0) < if (female) 16.0 else 8.0) notes += "That's very lean and hard to hold. 10-12% (men) or 18-22% (women) is lean with visible abs."
        if (aim == Aim.CUT && week > 20) notes += "Cuts longer than ~20 weeks are hard to stick to. A week or two at maintenance halfway helps."
        if (aim == Aim.RECOMP && !recompSuits(profile.experience, bf0, profile.sex))
            notes += "Recomp is slow for trained, fairly lean people. A short cut followed by a lean bulk usually gets there sooner."
        if (aim == Aim.RECOMP && recompSuits(profile.experience, bf0, profile.sex))
            notes += "Good fit for a recomp: ${if (profile.experience == Experience.BEGINNER) "as a beginner" else "with your body fat"} you can lose fat and build muscle at the same time."
        if (aim == Aim.BULK && (targetBodyFat != null) && bf() > targetBodyFat) notes += "Body fat ends near ${r1(bf())}%, above your ${r1(targetBodyFat)}% cap. Pick Realistic, or plan a short cut afterwards."
        if (bodyFat == null && mode == BodyMode.COMPOSITION) notes += "No body-fat reading yet, so ${bf0.roundToInt()}% was assumed. Add one for a real plan."
        if (!profile.set) notes += "Calories use default height, age and activity. Fill in About you in Settings for an accurate number."
        if (measuredTdee != null) notes += "Your burn is partly measured from your own weigh-ins and food logs (${measuredTdee.roundToInt()} calories a day)."
        val recDays = recommendedDays(aim, pace)
        if (training.days in 1 until recDays) notes += "The plan recommends $recDays training days; with ${training.days} muscle gain is slower."
        if (training.days == 0) notes += "No training days in your schedule: in a deficit without lifting, a lot of the weight lost is muscle."

        // ---------- macros ----------
        val leanNow = weight * (1 - bf0 / 100)
        val protein = when (aim) {
            Aim.CUT, Aim.RECOMP -> min(2.2 * weight, 2.6 * leanNow)
            Aim.BULK -> 1.8 * weight
            Aim.MAINTAIN -> 1.8 * weight
        }
        val fatG = max(0.8 * weight, kcal * 0.22 / 9)
        val carbs = max(0.0, (kcal - protein * 4 - fatG * 9) / 4)

        return Result(
            direction = when (aim) { Aim.CUT -> Direction.CUT; Aim.BULK -> Direction.BULK; Aim.RECOMP -> Direction.RECOMP; Aim.MAINTAIN -> Direction.MAINTAIN },
            goalWeight = r1(w()), goalBodyFat = r1(bf()), goalMuscle = if (m0 != null && aim != Aim.CUT) r1(musc) else null,
            endDate = end, weeks = week, weeklyKg = ((w() - weight) / week * 100).roundToInt() / 100.0,
            checkpoints = cps, notes = notes.distinct(),
            bmr = bmr0.roundToInt(), tdee = r50(tdee0), kcal = r50(kcal),
            protein = ((protein / 5).roundToInt() * 5), fat = ((fatG / 5).roundToInt() * 5), carbs = ((carbs / 5).roundToInt() * 5),
            recDays = recDays, recSets = recommendedSets(aim, pace),
            muscleKgMonth = r1(muscleRate * 4.345 * when (aim) { Aim.BULK -> 1.0; Aim.RECOMP -> if (recompSuits(profile.experience, bf0, profile.sex)) 0.7 else 0.35; else -> 0.0 }),
        )
    }

    /** Turns a plan into a stored body goal. */
    fun toGoal(start: LocalDate, weight: Double, bodyFat: Double?, muscle: Double?, mode: BodyMode, pace: Pace, r: Result, trainingDays: Int = 0): BodyGoal {
        val aim = when (r.direction) { Direction.CUT -> Aim.CUT; Direction.BULK -> Aim.BULK; Direction.RECOMP -> Aim.RECOMP; Direction.MAINTAIN -> Aim.MAINTAIN }
        return BodyGoal(
            name = r.direction.label,
            startDate = start, endDate = r.endDate,
            startWeight = weight, goalWeight = r.goalWeight,
            startBodyFat = bodyFat ?: 20.0, goalBodyFat = r.goalBodyFat,
            muscleFloor = if (aim == Aim.CUT) (muscle ?: 0.0) else 0.0,
            checkpoints = r.checkpoints, mode = mode, pace = pace,
            startMuscle = muscle, goalMuscle = r.goalMuscle,
            aim = aim, kcal = if (aim == Aim.CUT || aim == Aim.MAINTAIN) r.kcal else null, trainingDays = trainingDays,
        )
    }

    fun direction(g: BodyGoal): Direction = when (g.aim) {
        Aim.CUT -> Direction.CUT; Aim.BULK -> Direction.BULK; Aim.RECOMP -> Direction.RECOMP; Aim.MAINTAIN -> Direction.MAINTAIN
        null -> when {
            g.goalWeight < g.startWeight - 0.3 -> Direction.CUT
            g.goalWeight > g.startWeight + 0.3 -> Direction.BULK
            else -> Direction.MAINTAIN
        }
    }

    /** "On track" if within 0.3 kg of the planned weight for today (in the right direction). */
    fun behind(g: BodyGoal, trend: Double?, today: LocalDate = LocalDate.now()): Double? {
        trend ?: return null
        val planned = Scores.plannedWeight(today, g)
        return when (direction(g)) {
            Direction.CUT -> trend - planned
            Direction.BULK -> planned - trend
            Direction.RECOMP, Direction.MAINTAIN -> abs(trend - planned)
        }
    }
}
