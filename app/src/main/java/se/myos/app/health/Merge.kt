package se.myos.app.health

import se.myos.app.data.AppData
import se.myos.app.data.Run
import se.myos.app.data.SleepNight
import se.myos.app.data.WeighIn
import kotlin.math.abs

/** Folds a Health Connect read into the app's data. Used by the app and the background sync. */
object Merge {

    data class Outcome(val data: AppData, val weighIns: Int, val nights: Int, val runs: Int, val report: String = "") {
        val changed: Boolean get() = weighIns + nights + runs > 0

        fun summary(): String {
            val parts = listOfNotNull(
                "$weighIns weigh-in${if (weighIns == 1) "" else "s"}".takeIf { weighIns > 0 },
                "$nights night${if (nights == 1) "" else "s"}".takeIf { nights > 0 },
                "$runs run${if (runs == 1) "" else "s"}".takeIf { runs > 0 },
            )
            return if (parts.isEmpty()) "Up to date" else "Synced " + parts.joinToString(", ")
        }
    }

    /**
     * Samsung shares weight and body fat with Health Connect but not skeletal muscle. So when a reading has body fat,
     * muscle is worked out from the lean mass, scaled by your own last typed-in watch reading (muscle ÷ lean mass),
     * or by a typical 0.55 (0.50 for women) until you've typed one. Marked as estimated; a value you type wins.
     */
    private fun muscleRatio(list: List<WeighIn>, female: Boolean): Double =
        list.filter { !it.muscleEstimated && it.muscle != null && it.weight != null && it.bodyFat != null }
            .maxByOrNull { it.date }
            ?.let { it.muscle!! / (it.weight!! * (1 - it.bodyFat!! / 100.0)) }
            ?.takeIf { it in 0.35..0.75 }
            ?: if (female) 0.50 else 0.55

    private fun withMuscle(w: WeighIn, ratio: Double): WeighIn {
        if ((w.muscle != null && !w.muscleEstimated) || w.weight == null || w.bodyFat == null) return w
        val m = Math.round(w.weight * (1 - w.bodyFat / 100.0) * ratio * 10) / 10.0
        return w.copy(muscle = m, muscleEstimated = true)
    }

    private val dayFmt = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.ENGLISH)

    fun apply(d: AppData, r: HealthSync.Result, now: Long = System.currentTimeMillis()): Outcome {
        var newWeigh = 0; var newSleep = 0; var newRuns = 0
        val news = mutableListOf<String>()
        val recent = java.time.LocalDate.now().minusDays(3)
        fun day(x: java.time.LocalDate) = when (x) { java.time.LocalDate.now() -> "today"; java.time.LocalDate.now().minusDays(1) -> "yesterday"; else -> dayFmt.format(x) }
        val ratio = muscleRatio(d.weighIns, d.profile.sex == se.myos.app.data.Sex.FEMALE)

        // Weight and body fat, per day. Values you typed always win.
        val list = d.weighIns.toMutableList()
        for (date in (r.weight.keys + r.bodyFat.keys)) {
            val hw = r.weight[date]?.let { Math.round(it * 10) / 10.0 }
            val hf = r.bodyFat[date]?.let { Math.round(it * 10) / 10.0 }
            val i = list.indexOfFirst { it.date == date }
            var changed: WeighIn? = null
            if (i < 0) {
                changed = withMuscle(WeighIn(date = date, weight = hw, bodyFat = hf, fromHealth = true), ratio)
                list += changed; newWeigh++
            } else {
                val e = list[i]
                val upd = withMuscle(if (e.fromHealth) e.copy(weight = hw ?: e.weight, bodyFat = hf ?: e.bodyFat)
                    else e.copy(weight = e.weight ?: hw, bodyFat = e.bodyFat ?: hf), ratio)
                if (upd != e) { list[i] = upd; newWeigh++; changed = upd }
            }
            val c = changed
            if (c != null && !date.isBefore(recent)) news += "Weigh-in ${day(date)}: " + listOfNotNull(
                c.weight?.let { "$it kg" }, c.bodyFat?.let { "$it% fat" },
                c.muscle?.let { "muscle ${if (c.muscleEstimated) "about " else ""}$it kg" },
            ).joinToString(" · ")
        }

        // Sleep, one night per morning. Nights you logged by hand are kept.
        val nights = d.sleep.toMutableList()
        for (s in r.sleep) {
            val i = nights.indexOfFirst { it.date == s.date }
            val n = SleepNight(date = s.date, bedMin = s.bedMin, wakeMin = s.wakeMin,
                hours = Math.round(s.hours * 100) / 100.0, fromHealth = true)
            var added = false
            if (i < 0) { nights += n; newSleep++; added = true }
            else if (nights[i].fromHealth && nights[i].copy(id = n.id) != n) { nights[i] = n.copy(id = nights[i].id); newSleep++; added = true }
            if (added && !s.date.isBefore(recent)) news += "Sleep ${day(s.date)}: ${(n.hours ?: 0.0).toInt()} h ${(((n.hours ?: 0.0) % 1) * 60).toInt()} min"
        }

        // Runs, skipping ones already imported or typed in on the same day.
        val runs = d.runs.toMutableList()
        for (s in r.runs) {
            val dup = runs.any { it.healthId == s.id || (it.date == s.date && abs(it.km - s.km) < 0.6) }
            if (!dup) {
                runs += Run(date = s.date, km = Math.round(s.km * 100) / 100.0, seconds = s.seconds, healthId = s.id); newRuns++
                if (!s.date.isBefore(recent)) news += "Run ${day(s.date)}: ${Math.round(s.km * 10) / 10.0} km in ${s.seconds / 60} min"
            }
        }

        val report = buildString {
            append("Read from Health Connect (last ${if (r.fullHistory) "5 years" else "${r.days} days"}): ")
            append("${r.rawWeight} weight, ${r.rawBodyFat} body fat, ${r.rawSleep} sleep, ${r.rawRuns} runs. ")
            append(if (newWeigh + newSleep + newRuns == 0) "Nothing new to add." else "Added or updated $newWeigh weigh-ins, $newSleep nights, $newRuns runs.")
            if (r.rawWeight + r.rawBodyFat + r.rawSleep + r.rawRuns == 0)
                append(" Health Connect has no data for MyOS yet: in Samsung Health open ⋮ → Settings → Health Connect and allow it to share, then sync again.")
            if (r.missing.isNotEmpty()) append(" No permission for: ${r.missing.joinToString(", ")}.")
        }
        val out = d.copy(
            weighIns = list.sortedBy { it.date }, sleep = nights.sortedBy { it.date },
            runs = runs.sortedBy { it.date }, lastSync = now,
            historyImported = d.historyImported || r.fullHistory,
            // What's new, for the "From Health Connect" card on Today (a history import is one line, not hundreds).
            healthNews = (d.healthNews + if (r.fullHistory && newWeigh + newSleep + newRuns > 10)
                listOf("Imported your history: $newWeigh weigh-ins, $newSleep nights, $newRuns runs") else news).distinct().takeLast(8),
            syncReport = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(now)) + " · " + report,
        )
        return Outcome(out, newWeigh, newSleep, newRuns, report)
    }
}
