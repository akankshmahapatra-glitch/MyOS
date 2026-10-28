package se.myos.app.training.logic

import se.myos.app.training.data.TrackType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

/** "80", "82.5", "1.25" – always with a dot, never a trailing zero. */
fun fmtNum(d: Double): String {
    val r = (d * 100.0).roundToLong() / 100.0
    if (abs(r - floor(r)) < 0.0001) return r.toLong().toString()
    return String.format(Locale.US, "%.2f", r).trimEnd('0').trimEnd('.')
}

/** Accepts both "82.5" and "82,5". */
fun parseNum(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()

/** "1:05" or "1:02:09". */
fun fmtClock(totalSec: Long): String {
    val s = if (totalSec < 0) 0 else totalSec
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
    else String.format(Locale.US, "%d:%02d", m, sec)
}

/** "1h 05m" / "48m". */
fun fmtDuration(ms: Long): String {
    val totalMin = ms / 60000
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) String.format(Locale.US, "%dh %02dm", h, m) else "${m}m"
}

fun fmtVolume(kg: Double): String = String.format(Locale.US, "%,d kg", kg.roundToLong())

/** Full description of one set, e.g. "80 kg × 6", "12 reps", "-20 kg × 6", "40 s", "120 kg × 20 m". */
fun fmtSet(type: TrackType, weight: Double?, reps: Int?): String {
    val w = weight ?: 0.0
    val r = reps ?: 0
    return when (type) {
        TrackType.WEIGHT_REPS -> "${fmtNum(w)} kg × $r"
        TrackType.REPS_ONLY -> if (w > 0) "+${fmtNum(w)} kg × $r" else "$r reps"
        TrackType.ASSISTED -> "-${fmtNum(w)} kg × $r"
        TrackType.TIME -> if (w > 0) "+${fmtNum(w)} kg × ${r}s" else "$r s"
        TrackType.WEIGHT_DISTANCE -> "${fmtNum(w)} kg × $r m"
    }
}

/** Compact version for the "Previous" column. */
fun fmtSetShort(type: TrackType, weight: Double?, reps: Int?): String {
    val w = weight ?: 0.0
    val r = reps ?: 0
    return when (type) {
        TrackType.WEIGHT_REPS -> "${fmtNum(w)} × $r"
        TrackType.REPS_ONLY -> if (w > 0) "+${fmtNum(w)} × $r" else "$r"
        TrackType.ASSISTED -> "-${fmtNum(w)} × $r"
        TrackType.TIME -> if (w > 0) "+${fmtNum(w)} × ${r}s" else "${r}s"
        TrackType.WEIGHT_DISTANCE -> "${fmtNum(w)} × ${r}m"
    }
}

private val zone: ZoneId get() = ZoneId.systemDefault()
private val dayTimeFmt = DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", Locale.ENGLISH)
private val dayFmt = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val shortDayFmt = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

fun fmtDayTime(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(dayTimeFmt)
fun fmtDay(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(dayFmt)
fun fmtShortDay(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(shortDayFmt)
fun fmtMonth(ms: Long): String = Instant.ofEpochMilli(ms).atZone(zone).format(monthFmt).uppercase(Locale.ENGLISH)
