package se.myos.app.training.logic

import se.myos.app.training.data.Exercise
import se.myos.app.training.data.Goal
import se.myos.app.training.data.TrackType
import se.myos.app.training.data.WSet
import se.myos.app.training.data.unit2
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

enum class SuggestKind { INCREASE, REPS, HOLD, DELOAD, BASELINE, MAXED }

/**
 * What to do this session. [weight] / [reps] pre-fill the empty sets, so logging a set
 * without touching anything logs exactly the target.
 */
data class Suggestion(
    val kind: SuggestKind,
    val title: String,
    val detail: String,
    val weight: Double?,
    val reps: Int?,
    /** One target per working set, in order, when the sets differ (ramping or pyramid sets). Empty = use [weight]/[reps] for all. */
    val sets: List<SetTarget> = emptyList(),
) {
    /** Target for working set [i] (0-based). Extra sets beyond last time copy the last target. */
    fun forSet(i: Int): SetTarget? = if (sets.isEmpty()) null else sets[i.coerceAtMost(sets.lastIndex)]
}

data class SetTarget(val weight: Double?, val reps: Int?, val up: Boolean = false)

/**
 * Goal-aware double progression.
 *  - sets at different weights (ramping, pyramids, back-offs) are progressed one by one, see [perSet]
 *  - every working set reached the top of the range -> add load (or reduce assistance)
 *  - every set inside the range -> same load, beat the weakest set
 *    (strength +1 rep, hypertrophy +1 rep, endurance +2 reps; +5/+5/+10 s for holds)
 *  - a set fell below the range -> hold the load
 *  - below the range two sessions running at the same load -> deload and build back up
 *    (strength -10 %, hypertrophy -10 %, endurance -15 %)
 */
object Progression {

    private fun repStep(goal: Goal, type: TrackType): Int = when (type) {
        TrackType.TIME -> if (goal == Goal.ENDURANCE) 10 else 5
        TrackType.WEIGHT_DISTANCE -> 5
        else -> if (goal == Goal.ENDURANCE) 2 else 1
    }

    private fun deloadFactor(goal: Goal): Double = if (goal == Goal.ENDURANCE) 0.85 else 0.9

    private fun effort(goal: Goal): String = when (goal) {
        Goal.STRENGTH -> "Keep 1-2 reps in reserve, bar speed matters."
        Goal.HYPERTROPHY -> "Take sets to 0-2 reps from failure."
        Goal.ENDURANCE -> "Keep rests short and the pace steady."
    }

    fun suggest(ex: Exercise, goal: Goal, repMinIn: Int, repMaxIn: Int, history: List<List<WSet>>): Suggestion {
        val repMin = min(repMinIn, repMaxIn)
        val repMax = max(repMinIn, repMaxIn)
        val sessions = history.filter { it.isNotEmpty() }
        val u = ex.type.unit2()
        if (sessions.isEmpty()) {
            return Suggestion(SuggestKind.BASELINE, "First session: set a baseline", baselineText(ex.type, goal, repMin, repMax), null, null)
        }

        val last = sessions[0]
        val reps = last.map { it.reps ?: 0 }
        val allMax = reps.all { it >= repMax }
        val anyBelow = reps.any { it < repMin }
        val minReps = reps.minOrNull() ?: 0
        val step = repStep(goal, ex.type)
        val nextReps = (minReps + step).coerceIn(repMin, repMax)
        val inc = if (ex.increment > 0) ex.increment else 2.5

        return when (ex.type) {
            TrackType.WEIGHT_REPS, TrackType.WEIGHT_DISTANCE -> {
                val top = last.maxOf { it.weight ?: 0.0 }
                // Sets at different weights (ramping up, pyramids, back-off sets): progress each set on its own,
                // instead of judging everything by the heaviest set.
                val ramped = last.map { it.weight ?: 0.0 }.distinct().size > 1
                if (ramped) return perSet(ex, goal, repMin, repMax, last, sessions.getOrNull(1), inc, step, u)
                if (allMax) {
                    val w = top + inc
                    Suggestion(
                        SuggestKind.INCREASE,
                        "Go up: ${fmtNum(w)} kg × $repMin$u",
                        "You hit $repMax$u on every set. Add ${fmtNum(inc)} kg and build back up through the range. ${effort(goal)}",
                        w, repMin,
                    )
                } else if (anyBelow) {
                    val prev = sessions.getOrNull(1)
                    val stalled = prev != null &&
                        prev.any { (it.reps ?: 0) < repMin } &&
                        abs(prev.maxOf { it.weight ?: 0.0 } - top) < 0.01
                    if (stalled && top > 0) {
                        val factor = deloadFactor(goal)
                        val w = roundTo(top * factor, inc)
                        val pct = ((1 - factor) * 100).roundToLong()
                        Suggestion(
                            SuggestKind.DELOAD,
                            "Reset: ${fmtNum(w)} kg × $repMax$u",
                            "Below $repMin$u two sessions in a row at ${fmtNum(top)} kg. Drop about $pct % and climb back. You'll pass it within a few weeks.",
                            w, repMax,
                        )
                    } else {
                        Suggestion(
                            SuggestKind.HOLD,
                            "Stay at ${fmtNum(top)} kg",
                            "Some sets fell below $repMin$u last time. Keep the weight and get every set to $repMin$u or more.",
                            top, repMin,
                        )
                    }
                } else {
                    Suggestion(
                        SuggestKind.REPS,
                        "${fmtNum(top)} kg × $nextReps$u",
                        "Same weight, beat last time: $nextReps$u on every set. At $repMax$u on all sets, the weight goes up. ${effort(goal)}",
                        top, nextReps,
                    )
                }
            }

            TrackType.ASSISTED -> {
                val top = last.minOf { it.weight ?: 0.0 } // least assistance used
                if (allMax) {
                    val w = max(0.0, top - inc)
                    if (w <= 0.0) {
                        Suggestion(
                            SuggestKind.INCREASE,
                            "Try it unassisted!",
                            "You hit $repMax reps with only ${fmtNum(top)} kg of help. Go for real reps, then finish with assisted sets.",
                            0.0, 1,
                        )
                    } else {
                        Suggestion(
                            SuggestKind.INCREASE,
                            "Less help: -${fmtNum(w)} kg × $repMin",
                            "You hit $repMax reps on every set. Lower the assistance by ${fmtNum(inc)} kg.",
                            w, repMin,
                        )
                    }
                } else if (anyBelow) {
                    Suggestion(
                        SuggestKind.HOLD,
                        "Stay at -${fmtNum(top)} kg",
                        "Some sets fell below $repMin reps. Keep the assistance and aim for $repMin+ on every set.",
                        top, repMin,
                    )
                } else {
                    Suggestion(
                        SuggestKind.REPS,
                        "-${fmtNum(top)} kg × $nextReps",
                        "Same assistance, aim for $nextReps reps on every set.",
                        top, nextReps,
                    )
                }
            }

            TrackType.REPS_ONLY, TrackType.TIME -> {
                val added = last.maxOf { it.weight ?: 0.0 }
                val w: Double? = if (added > 0) added else null
                if (allMax) {
                    Suggestion(
                        SuggestKind.MAXED,
                        if (repMin == repMax) "Make it harder" else "Top of the range",
                        maxedText(ex, goal, repMin, repMax),
                        w, repMax,
                    )
                } else if (anyBelow) {
                    Suggestion(
                        SuggestKind.HOLD,
                        "Aim for $repMin$u+ per set",
                        "Your weakest set was $minReps$u. Get every set into the $repMin-$repMax$u range first.",
                        w, repMin,
                    )
                } else {
                    Suggestion(
                        SuggestKind.REPS,
                        "Aim for $nextReps$u per set",
                        "Last time your weakest set was $minReps$u. Beat it by $step$u.",
                        w, nextReps,
                    )
                }
            }
        }
    }

    /**
     * Double progression set by set. Each working set is compared with the same set last time:
     *  - reached the top of the range -> that set goes up by one increment (back to the bottom of the range)
     *  - inside the range -> same weight, +1 rep (+2 for endurance)
     *  - below the range -> same weight, aim for the bottom of the range
     * If the heaviest set has missed the range two sessions running at the same weight, every set drops about 10 %.
     */
    private fun perSet(ex: Exercise, goal: Goal, repMin: Int, repMax: Int, last: List<WSet>, prev: List<WSet>?, inc: Double, step: Int, u: String): Suggestion {
        val top = last.maxOf { it.weight ?: 0.0 }
        val topSet = last.maxByOrNull { it.weight ?: 0.0 }!!
        val prevTop = prev?.maxOfOrNull { it.weight ?: 0.0 }
        val stalled = prev != null && (topSet.reps ?: 0) < repMin &&
            prev.filter { abs((it.weight ?: 0.0) - top) < 0.01 }.any { (it.reps ?: 0) < repMin } &&
            prevTop != null && abs(prevTop - top) < 0.01
        if (stalled && top > 0) {
            val factor = deloadFactor(goal)
            val targets = last.map { SetTarget(roundTo((it.weight ?: 0.0) * factor, inc), repMax) }
            return Suggestion(
                SuggestKind.DELOAD,
                "Reset: ${ramp(targets)} kg",
                "Your top set missed $repMin$u two sessions running at ${fmtNum(top)} kg. Every set drops about ${((1 - factor) * 100).roundToLong()} % and climbs back.",
                targets.first().weight, repMax, targets,
            )
        }
        val targets = last.map { s ->
            val w = s.weight ?: 0.0
            val r = s.reps ?: 0
            when {
                r >= repMax -> SetTarget(w + inc, repMin, up = true)
                r < repMin -> SetTarget(w, repMin)
                else -> SetTarget(w, (r + step).coerceAtMost(repMax))
            }
        }
        val ups = targets.count { it.up }
        val kind = when {
            ups > 0 -> SuggestKind.INCREASE
            last.any { (it.reps ?: 0) < repMin } -> SuggestKind.HOLD
            else -> SuggestKind.REPS
        }
        val lines = targets.mapIndexed { i, t -> "Set ${i + 1}: ${fmtNum(t.weight ?: 0.0)} × ${t.reps}$u" + if (t.up) " (+${fmtNum(inc)} kg)" else "" }
        val title = when (kind) {
            SuggestKind.INCREASE -> if (ups == targets.size) "All sets up: ${ramp(targets)} kg" else "$ups of ${targets.size} sets go heavier"
            SuggestKind.HOLD -> "Same weights, reach $repMin$u on every set"
            else -> "Same weights, one more rep per set"
        }
        val detail = "Each set is compared with the same set last time, so ramping up counts. " +
            "A set that hit $repMax$u goes up ${fmtNum(inc)} kg. " + lines.joinToString(" · ") + ". " + effort(goal)
        return Suggestion(kind, title, detail, targets.first().weight, targets.first().reps, targets)
    }

    /** "60 → 70 → 80" (repeated weights shown once in a row). */
    private fun ramp(t: List<SetTarget>): String {
        val ws = mutableListOf<Double>()
        t.forEach { val w = it.weight ?: 0.0; if (ws.lastOrNull()?.let { l -> abs(l - w) < 0.01 } != true) ws += w }
        return ws.joinToString(" → ") { fmtNum(it) }
    }

    private fun baselineText(type: TrackType, goal: Goal, repMin: Int, repMax: Int): String {
        val pick = when (type) {
            TrackType.TIME -> "Hold each set with clean form, up to $repMax s."
            TrackType.REPS_ONLY -> "Do as many clean reps as you can, up to $repMax."
            TrackType.ASSISTED -> "Pick an assistance that lets you do $repMin-$repMax reps."
            TrackType.WEIGHT_DISTANCE -> "Pick a load you can drive hard for $repMin-$repMax m."
            TrackType.WEIGHT_REPS -> when (goal) {
                Goal.STRENGTH -> "Work up to a heavy weight you can lift for $repMin-$repMax crisp reps."
                Goal.HYPERTROPHY -> "Pick a weight that brings you close to failure within $repMin-$repMax reps."
                Goal.ENDURANCE -> "Pick a light weight you can move for $repMin-$repMax steady reps."
            }
        }
        return "$pick Next time you get exact targets to beat."
    }

    private fun maxedText(ex: Exercise, goal: Goal, repMin: Int, repMax: Int): String = when {
        ex.id == "box_jump" || ex.id == "depth_jump" -> "Every set was crisp. Raise the box a step, keeping the landings soft."
        ex.id == "lateral_bound" || ex.id == "broad_jump" -> "Every set was solid. Jump a bit further each rep and stick every landing."
        ex.type == TrackType.TIME -> "You held $repMax s on every set. Hold a plate or use a harder variation, then start again at $repMin s."
        repMin == repMax -> "Every set was done. Make the movement harder or more explosive."
        goal == Goal.ENDURANCE -> "You hit $repMax reps on every set. Shorten the rest by 15 s, or add load and start again at $repMin."
        else -> "You hit $repMax reps on every set. Add load (belt or dumbbell) or slow the tempo, then start again at $repMin reps."
    }

    fun roundTo(x: Double, inc: Double): Double =
        if (inc <= 0) x else ((x / inc).roundToLong() * inc)

    /** Epley estimated one-rep max. */
    fun e1rm(weight: Double, reps: Int): Double = when {
        reps <= 0 || weight <= 0 -> 0.0
        reps == 1 -> weight
        else -> weight * (1 + reps / 30.0)
    }

    /** Weight you should manage for [reps] reps given an estimated 1RM (inverse Epley). */
    fun weightFor(e1rm: Double, reps: Int): Double =
        if (reps <= 1) e1rm else e1rm / (1 + reps / 30.0)
}
