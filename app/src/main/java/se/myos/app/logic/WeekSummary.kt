package se.myos.app.logic

import se.myos.app.data.AppData
import se.myos.app.data.Run
import java.time.LocalDate

/** Everything the weekly review shows for one Monday–Sunday week. */
data class WeekSummary(
    val weekStart: LocalDate,
    // productivity
    val tasksDone: Int,
    val committed: Int,
    val committedDone: Int,
    val overdue: Int,
    val rolledOver: Int,
    val focusMin: Int,
    val daysPlanned: Int,
    val daysShutdown: Int,
    /** Habits: share of this week's targets met, 0..1. */
    val habitRate: Double?,
    val workouts: Int,
    val learningMin: Int,
    // body
    val weighIns: Int,
    val avgWeight: Double?,
    val weightChange: Double?,
    val weeklyTarget: Double?,
    val plannedWeight: Double?,
    val trendWeight: Double?,
    val overall: Double?,
    // sleep & runs
    val nights: Int,
    val avgSleepScore: Int?,
    val avgSleepHours: Double?,
    val runs: List<Run>,
) {
    val behindBy: Double? get() = if (trendWeight != null && plannedWeight != null) trendWeight - plannedWeight else null
    val followThrough: Double? get() = if (committed == 0) null else committedDone.toDouble() / committed

    companion object {
        fun of(d: AppData, anyDayInWeek: LocalDate, workoutDays: Set<LocalDate>): WeekSummary {
            val start = Week.start(anyDayInWeek)
            val end = start.plusDays(6)
            val prevStart = start.minusDays(7)
            fun inR(x: LocalDate, a: LocalDate = start, b: LocalDate = end) = !x.isBefore(a) && !x.isAfter(b)
            val today = LocalDate.now()

            val days = d.days.filter { inR(it.date) }
            val committedIds = days.flatMap { it.committed }.toSet()
            val byId = d.tasks.associateBy { it.id }

            val habitsActive = d.habits.filter { it.active }
            val habitRate = if (habitsActive.isEmpty()) null else habitsActive.map { h ->
                minOf(Habits.doneInWeek(h, start, d, workoutDays), Habits.target(h)).toDouble() / Habits.target(h)
            }.average()

            val thisW = d.weighIns.filter { inR(it.date) && it.weight != null }
            val prevW = d.weighIns.filter { inR(it.date, prevStart, start.minusDays(1)) && it.weight != null }
            val avg = thisW.takeIf { it.isNotEmpty() }?.map { it.weight!! }?.average()
            val prev = prevW.takeIf { it.isNotEmpty() }?.map { it.weight!! }?.average()
            val nights = d.sleep.filter { inR(it.date) }
            val hours = nights.mapNotNull { Scores.sleepHours(it) }
            val g = d.bodyGoal
            val latest = d.weighIns.filter { !it.date.isAfter(end) && it.weight != null }.maxByOrNull { it.date }

            return WeekSummary(
                weekStart = start,
                tasksDone = d.tasks.count { it.done && it.doneAt != null && inR(it.doneAt.toLocalDate()) },
                committed = committedIds.size,
                committedDone = committedIds.count { byId[it]?.done == true },
                overdue = d.tasks.count { Tasks.overdue(it, minOf(end.plusDays(1), today)) },
                rolledOver = d.tasks.count { !it.done && it.planned != null && it.rollovers > 0 && inR(it.planned) },
                focusMin = d.focus.filter { inR(it.start.toLocalDate()) }.sumOf { it.seconds } / 60,
                daysPlanned = days.count { it.planned },
                daysShutdown = days.count { it.shutdown },
                habitRate = habitRate,
                workouts = workoutDays.count { inR(it) },
                learningMin = d.learning.filter { inR(it.date) }.sumOf { it.minutes },
                weighIns = thisW.size,
                avgWeight = avg,
                weightChange = if (avg != null && prev != null) avg - prev else null,
                weeklyTarget = g?.let { Scores.weeklyTarget(it) },
                plannedWeight = g?.let { Scores.plannedWeight(minOf(end, today), it) },
                trendWeight = Scores.trendWeight(d.weighIns, end),
                overall = if (g != null && latest != null) Scores.bars(latest, g).overall else null,
                nights = nights.size,
                avgSleepScore = Scores.averageScore(nights, d.sleepTarget, d.sleep),
                avgSleepHours = if (hours.isEmpty()) null else hours.average(),
                runs = d.runs.filter { inR(it.date) }.sortedBy { it.date },
            )
        }
    }
}
