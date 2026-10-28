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
     * 0..100. 60% how close to the target hours (3 h off = 0), 40% how close to the target bedtime and wake-up
     * (4 h off in total = 0). With no times logged it is the duration part only.
     */
    fun sleepScore(n: SleepNight, t: SleepTarget): Int? {
        val h = sleepHours(n) ?: return null
        val ds = max(1 - abs(h - t.hours) / 3.0, 0.0)
        val s = if (n.bedMin != null && n.wakeMin != null) {
            val off = abs(clockDiff(n.bedMin, t.bedMin)) + abs(clockDiff(n.wakeMin, t.wakeMin))
            0.6 * ds + 0.4 * max(1 - off / 4.0, 0.0)
        } else ds
        return (s * 100).toInt().coerceIn(0, 100)
    }

    fun averageScore(nights: List<SleepNight>, t: SleepTarget): Int? {
        val s = nights.mapNotNull { sleepScore(it, t) }
        return if (s.isEmpty()) null else s.average().toInt()
    }
}
