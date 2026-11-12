package se.myos.app.logic

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object Fmt {
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val weekday = DateTimeFormatter.ofPattern("EEEE d MMM", Locale.ENGLISH)

    fun date(d: LocalDate): String = if (d.year == LocalDate.now().year) dayMonth.format(d) else dayMonthYear.format(d)
    fun dateLong(d: LocalDate): String = dayMonthYear.format(d)
    fun weekday(d: LocalDate): String = weekday.format(d)

    fun one(v: Double?): String = if (v == null) "—" else String.format(Locale.US, "%.1f", v)

    fun signed(v: Double?, unit: String = ""): String {
        if (v == null) return "—"
        val s = String.format(Locale.US, "%.1f", kotlin.math.abs(v))
        return when {
            v > 0.05 -> "+$s$unit"
            v < -0.05 -> "−$s$unit"
            else -> "±0$unit"
        }
    }

    fun pct(v: Double?): String = if (v == null) "—" else "${(v * 100).toInt()}%"

    /** 125 -> "02:05". */
    fun clock(min: Int?): String = if (min == null) "—" else String.format(Locale.US, "%02d:%02d", (min / 60) % 24, min % 60)

    /** "HH:MM" or "H.MM" or "HMM" -> minutes after midnight. */
    fun parseClock(s: String): Int? {
        val t = s.trim().replace('.', ':')
        val parts = if (t.contains(':')) t.split(':') else if (t.length in 3..4) listOf(t.dropLast(2), t.takeLast(2)) else return null
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun hours(h: Double?): String {
        if (h == null) return "—"
        val total = Math.round(h * 60).toInt()
        return "${total / 60}h ${String.format(Locale.US, "%02d", total % 60)}m"
    }

    /** 1530 -> "25:30", 3700 -> "1:01:40". */
    fun duration(sec: Int?): String {
        if (sec == null) return "—"
        val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
    }

    /** "25:30" or "1:01:40" -> seconds. */
    fun parseDuration(s: String): Int? {
        val p = s.trim().split(':').map { it.toIntOrNull() ?: return null }
        return when (p.size) {
            2 -> p[0] * 60 + p[1]
            3 -> p[0] * 3600 + p[1] * 60 + p[2]
            1 -> p[0] * 60
            else -> null
        }
    }

    fun pace(km: Double, sec: Int): String = if (km <= 0) "—" else duration((sec / km).toInt()) + " /km"

    /** 90 -> "1h 30m", 45 -> "45m". */
    fun mins(m: Int?): String {
        if (m == null) return "—"
        val h = m / 60; val r = m % 60
        return when { h == 0 -> "${r}m"; r == 0 -> "${h}h"; else -> "${h}h ${r}m" }
    }

    /** 105 -> "1:45" (Sunsama-style estimate chip). */
    fun hm(m: Int): String = String.format(Locale.US, "%d:%02d", m / 60, m % 60)

    fun dayName(d: DayOfWeek): String = d.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

    fun num(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()
}

object Week {
    fun start(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    fun end(d: LocalDate): LocalDate = start(d).plusDays(6)
    fun label(weekStart: LocalDate): String = "${Fmt.date(weekStart)} – ${Fmt.date(weekStart.plusDays(6))}"
}
