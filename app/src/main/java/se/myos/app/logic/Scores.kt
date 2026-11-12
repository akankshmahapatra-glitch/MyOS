package se.myos.app.logic

import se.myos.app.data.BodyGoal
import se.myos.app.data.SleepNight
import se.myos.app.data.SleepTarget
import se.myos.app.data.WeighIn
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private fun clamp01(v: Double) = min(max(v, 0.0), 1.0)

/** The three goal bars plus the combined score, all 0..1. */
data class GoalBars(
    val weight: Double?,
    val bodyFat: Double?,
    val muscle: Double?,
    val overall: Double?,
)

object Scores {

    /** 0 at the starting weight, 1 at the goal. Works for a cut and a bulk. */
    fun weight(w: Double?, g: BodyGoal): Double? {
        if (w == null) return null
        val span = g.goalWeight - g.startWeight
        if (span == 0.0) return 1.0
        return clamp01((w - g.startWeight) / span)
    }

    /** Cut: 0 at the starting body fat, 1 at the goal. Bulk (goal above start): 1 while under the cap, falling 1/3 per point above. */
    fun bodyFat(bf: Double?, g: BodyGoal): Double? {
        if (bf == null) return null
        return if (g.goalBodyFat < g.startBodyFat) {
            clamp01((g.startBodyFat - bf) / (g.startBodyFat - g.goalBodyFat))
        } else {
            if (bf <= g.goalBodyFat) 1.0 else clamp01(1 - (bf - g.goalBodyFat) / 3.0)
        }
    }

    /** Cut: 1 while watch muscle stays at or above the floor (each kg below takes off 10%). Bulk: share of the muscle gain reached. */
    fun muscle(m: Double?, g: BodyGoal): Double? {
        if (m == null) return null
        val gm = g.goalMuscle; val sm = g.startMuscle
        if (gm != null && sm != null && gm > sm) return clamp01((m - sm) / (gm - sm))
        if (g.muscleFloor <= 0.0) return null
        return clamp01(1 - max(g.muscleFloor - m, 0.0) * 0.1)
    }

    /**
     * Overall progress. Weight-only goals: the weight bar. Body-fat & muscle goals: body fat and muscle
     * lead (75/25 on a cut, 25/75 on a bulk) and weight just follows.
     */
    fun bars(w: WeighIn, g: BodyGoal): GoalBars {
        val wp = weight(w.weight, g)
        val fp = bodyFat(w.bodyFat, g)
        val mp = muscle(w.muscle, g)
        // Muscle is monitored, not scored: progress is body fat (or weight on a bulk / weight-only goal),
        // so a fresh goal starts at 0%, not 25% just because your muscle is above the floor.
        val overall = if (g.mode == se.myos.app.data.BodyMode.WEIGHT) wp else {
            val bulk = g.goalMuscle != null && g.startMuscle != null && g.goalMuscle > g.startMuscle
            if (bulk) wp ?: fp else fp ?: wp
        }
        return GoalBars(wp, fp, mp, overall)
    }

    /** Where the weight should be on [date] if you follow the checkpoints (straight lines between them). */
    fun plannedWeight(date: LocalDate, g: BodyGoal): Double {
        val pts = (listOf(g.startDate to g.startWeight) +
            g.checkpoints.map { it.date to it.weight } +
            listOf(g.endDate to g.goalWeight)).sortedBy { it.first }.distinctBy { it.first }
        if (date <= pts.first().first) return pts.first().second
        if (date >= pts.last().first) return pts.last().second
        for (i in 0 until pts.size - 1) {
            val (d0, w0) = pts[i]
            val (d1, w1) = pts[i + 1]
            if (date >= d0 && date <= d1) {
                val t = ChronoUnit.DAYS.between(d0, date).toDouble() / maxOf(1L, ChronoUnit.DAYS.between(d0, d1)).toDouble()
                return w0 + (w1 - w0) * t
            }
        }
        return g.goalWeight
    }

    /** Planned change per week, negative on a cut. */
    fun weeklyTarget(g: BodyGoal): Double {
        val weeks = ChronoUnit.DAYS.between(g.startDate, g.endDate) / 7.0
        return if (weeks <= 0) 0.0 else (g.goalWeight - g.startWeight) / weeks
    }

    /** Average of the last three weigh-ins up to [date], to smooth out water swings. */
    fun trendWeight(weighIns: List<WeighIn>, date: LocalDate = LocalDate.now()): Double? {
        val last = weighIns.filter { it.weight != null && it.date <= date }.sortedBy { it.date }.takeLast(3)
        return if (last.isEmpty()) null else last.map { it.weight!! }.average()
    }

    // ---------- sleep ----------

    /** Hours asleep: the logged number, or wake-up minus bedtime. */
    fun sleepHours(n: SleepNight): Double? {
        n.hours?.let { return it }
        if (n.bedMin == null || n.wakeMin == null) return null
        return ((n.wakeMin - n.bedMin + 1440) % 1440) / 60.0
    }

    /** Signed distance in hours between two clock times, in -12..12. */
    private fun clockDiff(a: Int, b: Int): Double {
        var d = (a - b) % 1440
        if (d > 720) d -= 1440
        if (d < -720) d += 1440
        return d / 60.0
    }

    /** Share of the target sleep length you got, 0..1+. */
    fun lengthPct(n: SleepNight, t: SleepTarget): Double? = sleepHours(n)?.let { it / t.hours }

    /** Minutes after the target bedtime you fell asleep (negative = earlier). */
    fun bedLate(n: SleepNight, t: SleepTarget): Int? = n.bedMin?.let { Daily.lateBy(it, t.bedMin) }

    /** Bedtime on target: 100% within 15 minutes of the target, falling to 0% at two hours late. Early counts as on time. */
    fun bedtimePct(n: SleepNight, t: SleepTarget): Double? = bedLate(n, t)?.let { late ->
        if (late <= 15) 1.0 else (1.0 - (late - 15) / 105.0).coerceIn(0.0, 1.0)
    }

    /**
     * The sleep score, out of 100, in three parts (modelled on how Oura, Fitbit and Garmin build theirs, using only
     * what we have: when you fell asleep and woke up):
     *  - Duration, 50 pts: full marks at your target hours; each hour short costs 12.5 pts (4 h short = 0).
     *    Sleeping more than 1.5 h past the target costs up to 10 pts.
     *  - Timing, 25 pts (lateness): full marks if you fell asleep no more than 15 min after your target bedtime,
     *    falling to 0 at 2.5 h late. Going to bed early doesn't cost anything.
     *  - Consistency, 25 pts: how close bedtime and wake-up were to your own average of the previous 7 nights
     *    (your targets until there are 3 nights to compare). Within 20 min = full marks, 2 h off = 0.
     *    Regular timing predicts health outcomes about as well as, or better than, duration (UK Biobank, Windred 2023).
     * With only hours logged (no times), duration alone is scaled to 100.
     */
    data class SleepBreakdown(
        val total: Int,
        val duration: Double, val timing: Double?, val consistency: Double?,
        val hours: Double, val lateMin: Int?, val offMin: Int?, val vsOwnAverage: Boolean,
    ) {
        val label: String get() = when { total >= 85 -> "Great"; total >= 70 -> "Good"; total >= 50 -> "Fair"; else -> "Poor" }
    }

    fun sleepBreakdown(n: SleepNight, t: SleepTarget, all: List<SleepNight> = emptyList()): SleepBreakdown? {
        val h = sleepHours(n) ?: return null
        val short = (t.hours - h).coerceAtLeast(0.0)
        val over = (h - t.hours - 1.5).coerceAtLeast(0.0)
        val duration = (50.0 * (1 - short / 4.0)).coerceIn(0.0, 50.0) - min(10.0, over * 10.0)
        if (n.bedMin == null || n.wakeMin == null) {
            return SleepBreakdown((duration * 2).toInt().coerceIn(0, 100), duration.coerceAtLeast(0.0), null, null, h, null, null, false)
        }
        val late = Daily.lateBy(n.bedMin, t.bedMin)
        val timing = if (late <= 15) 25.0 else (25.0 * (1 - (late - 15) / 135.0)).coerceIn(0.0, 25.0)

        // Your usual times: the average of up to 7 earlier nights in the last two weeks, else your targets.
        val prior = all.filter { it.date.isBefore(n.date) && !it.date.isBefore(n.date.minusDays(14)) && it.bedMin != null && it.wakeMin != null }
            .sortedByDescending { it.date }.take(7)
        val own = prior.size >= 3
        val refBed = if (own) avgClock(prior.map { it.bedMin!! }, t.bedMin) else t.bedMin
        val refWake = if (own) avgClock(prior.map { it.wakeMin!! }, t.wakeMin) else t.wakeMin
        val off = ((abs(clockDiff(n.bedMin, refBed)) + abs(clockDiff(n.wakeMin, refWake))) / 2 * 60).toInt()
        val consistency = if (off <= 20) 25.0 else (25.0 * (1 - (off - 20) / 100.0)).coerceIn(0.0, 25.0)

        val total = (duration.coerceAtLeast(0.0) + timing + consistency).toInt().coerceIn(0, 100)
        return SleepBreakdown(total, duration.coerceAtLeast(0.0), timing, consistency, h, late, off, own)
    }

    /** Average of clock times around midnight, measured as offsets from [ref] so 23:30 and 00:30 average to 00:00. */
    private fun avgClock(mins: List<Int>, ref: Int): Int {
        val avgOff = mins.map { clockDiff(it, ref) }.average()
        return ((ref + (avgOff * 60).toInt()) % 1440 + 1440) % 1440
    }

    fun sleepScore(n: SleepNight, t: SleepTarget, all: List<SleepNight> = emptyList()): Int? = sleepBreakdown(n, t, all)?.total

    fun averageScore(nights: List<SleepNight>, t: SleepTarget, all: List<SleepNight> = nights): Int? {
        val s = nights.mapNotNull { sleepScore(it, t, all) }
        return if (s.isEmpty()) null else s.average().toInt()
    }
}
