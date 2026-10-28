package se.myos.app.logic

import se.myos.app.data.Run
import se.myos.app.data.RunGoal
import java.time.YearMonth
import kotlin.math.roundToInt

/** Month-by-month running targets, generated from your running goal. */
object RunPlan {

    data class Month(val month: YearMonth, val mix: String, val fiveK: Int, val tenK: Int)

    private fun round15(sec: Double) = ((sec / 15.0).roundToInt() * 15)

    /** Straight line from today's times to the goal times, one step per month, with the run mix shifting to 10ks later on. */
    fun months(g: RunGoal): List<Month> {
        val first = YearMonth.from(g.startDate)
        val last = YearMonth.from(g.targetDate)
        val out = mutableListOf<Month>()
        var m = first
        val n = maxOf(1, (last.year * 12 + last.monthValue) - (first.year * 12 + first.monthValue))
        var i = 0
        while (!m.isAfter(last)) {
            val t = (i.toDouble() / n).coerceIn(0.0, 1.0)
            val runs = (g.perWeek * 4).coerceAtLeast(1)
            val tens = when {
                runs == 1 -> if (t < 0.5) 0 else 1
                t < 0.3 -> maxOf(1, runs / 4)
                else -> runs / 2
            }
            val fives = runs - tens
            val mix = listOfNotNull(
                "$fives × 5k".takeIf { fives > 0 },
                "$tens × 10k".takeIf { tens > 0 },
            ).joinToString(", ") + if (i == n) " · test month" else ""
            out += Month(
                m, mix,
                round15(g.start5k + (g.goal5k - g.start5k) * t),
                round15(g.start10k + (g.goal10k - g.start10k) * t),
            )
            m = m.plusMonths(1); i++
        }
        return out
    }

    fun forMonth(g: RunGoal, m: YearMonth): Month {
        val all = months(g)
        return all.firstOrNull { it.month == m } ?: if (m.isBefore(all.first().month)) all.first() else all.last()
    }

    enum class Kind(val label: String, val km: Double) { FIVE("5k", 5.0), TEN("10k", 10.0), HALF("Half", 21.1), OTHER("Run", 0.0) }

    fun kind(r: Run): Kind = when {
        r.km in 4.7..5.4 -> Kind.FIVE
        r.km in 9.5..10.6 -> Kind.TEN
        r.km in 20.5..21.6 -> Kind.HALF
        else -> Kind.OTHER
    }

    /** Time scaled to the exact distance (5.1 km counts as 5.0 km at the same pace). */
    fun normalised(r: Run): Int {
        val k = kind(r)
        return if (k == Kind.OTHER || r.km <= 0) r.seconds else (r.seconds * k.km / r.km).toInt()
    }

    fun target(r: Run, g: RunGoal?): Int? {
        if (g == null) return null
        val m = forMonth(g, YearMonth.from(r.date))
        return when (kind(r)) {
            Kind.FIVE -> m.fiveK
            Kind.TEN -> m.tenK
            Kind.HALF, Kind.OTHER -> null
        }
    }

    fun kmh(km: Double, seconds: Int): Double = if (seconds <= 0) 0.0 else km / (seconds / 3600.0)
}
