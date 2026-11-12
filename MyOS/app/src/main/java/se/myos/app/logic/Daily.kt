package se.myos.app.logic

import se.myos.app.data.AppData
import se.myos.app.data.DailyGoal
import se.myos.app.data.DailyKind
import se.myos.app.data.DayPlan
import java.time.LocalDate
import java.time.YearMonth

/** Today's goals, worked out from the schedule and what you've logged. */
object Daily {

    enum class State { DONE, OPEN, ON_TRACK, MISSED }

    data class Item(val goal: DailyGoal, val state: State, val detail: String, val auto: Boolean) {
        val done get() = state == State.DONE
    }

    fun plan(d: AppData, date: LocalDate): DayPlan = d.settings.schedule[date.dayOfWeek] ?: DayPlan()

    /** The goals that apply on [date], with their status. */
    fun items(
        d: AppData, date: LocalDate, workoutDays: Set<LocalDate>,
        log: List<WeekPlan.Done> = workoutDays.map { WeekPlan.Done(it, null) },
        routineName: (String?) -> String?,
    ): List<Item> {
        val today = LocalDate.now()
        val past = date.isBefore(today)
        val dayLog = d.days.firstOrNull { it.date == date }
        val p = plan(d, date)
        // Daily goals are your own habits (water, steps, stretching…). Weigh-ins, workouts, runs, food and sleep
        // have their own sections, so the old built-in kinds are skipped here.
        return d.dailyGoals.filter { it.active && it.kind == DailyKind.CUSTOM }.mapNotNull { g ->
            when (g.kind) {
                DailyKind.WEIGH -> {
                    val w = d.weighIns.firstOrNull { it.date == date }
                    Item(g, if (w != null) State.DONE else if (past) State.MISSED else State.OPEN,
                        w?.weight?.let { "${Fmt.one(it)} kg" } ?: "Morning, after the toilet", true)
                }
                DailyKind.TRAIN -> if (!d.settings.showTraining) null else {
                    val wk = WeekPlan.of(d, date, log, today)
                    val slot = wk.slot(date)
                    val todays = log.filter { it.date == date }
                    fun day(x: LocalDate) = x.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
                    when {
                        todays.isNotEmpty() -> {
                            val filled = wk.filled[date]?.firstOrNull()
                            Item(g.copy(title = routineName(todays.first().routineId) ?: "Workout"), State.DONE,
                                when { filled == null -> "Extra session"; filled == date -> "Logged"; else -> "Counts for ${day(filled)}'s session" }, true)
                        }
                        slot != null && slot.state == WeekPlan.State.MOVED ->
                            Item(g.copy(title = routineName(slot.routineId) ?: g.title), State.DONE, "Done on ${day(slot.doneOn!!)}", true)
                        slot != null -> Item(g.copy(title = routineName(slot.routineId) ?: g.title), if (past) State.MISSED else State.OPEN,
                            if (past) "Not done yet: shows as a catch-up" else "Training day", true)
                        date == today -> WeekPlan.suggestion(wk, date)?.let { s ->
                            Item(g.copy(title = "Catch up: " + (routineName(s.routineId) ?: "workout")), State.OPEN, "Planned for ${day(s.date)}", true)
                        }
                        else -> null
                    }
                }
                DailyKind.RUN -> if (!p.run) null else {
                    val r = d.runs.firstOrNull { it.date == date }
                    val target = d.runGoal?.let { RunPlan.forMonth(it, YearMonth.from(date)) }
                    Item(g, if (r != null) State.DONE else if (past) State.MISSED else State.OPEN,
                        r?.let { "${Fmt.one(it.km)} km in ${Fmt.duration(it.seconds)}" }
                            ?: target?.let { "5k ${Fmt.duration(it.fiveK)} or 10k ${Fmt.duration(it.tenK)}" } ?: "Run day", true)
                }
                DailyKind.SCREEN -> {
                    val sd = d.screenDays.firstOrNull { it.date == date }
                    val lim = d.settings.screenLimitMin
                    val used = sd?.minutes ?: 0
                    val st = when {
                        used > lim -> State.MISSED
                        past && sd != null -> State.DONE
                        past -> State.OPEN
                        else -> State.ON_TRACK
                    }
                    Item(g.copy(title = "Under ${Fmt.mins(lim)} screen time"), st, "${Fmt.mins(used)} so far", true)
                }
                DailyKind.BEDTIME -> {
                    val t = d.sleepTarget
                    // Tonight's bedtime shows up in tomorrow morning's sleep entry.
                    val bm = d.sleep.firstOrNull { it.date == date.plusDays(1) }?.bedMin
                    val st = when {
                        bm == null -> if (date.plusDays(1).isAfter(today)) State.OPEN else State.MISSED
                        lateBy(bm, t.bedMin) <= 15 -> State.DONE
                        else -> State.MISSED
                    }
                    Item(g.copy(title = "In bed by ${Fmt.clock(t.bedMin)}"), st, "${Fmt.one(t.hours)} h before ${Fmt.clock(t.wakeMin)}", true)
                }
                DailyKind.KCAL -> if (!d.settings.showFood) null else {
                    val t = d.nutrition.kcal.toDouble()
                    val had = Nutrition.day(d, date)
                    val st = when {
                        had.kcal <= 0 -> if (past) State.MISSED else State.OPEN
                        had.kcal > t * 1.05 -> State.MISSED
                        past -> if (had.kcal >= t * 0.85) State.DONE else State.MISSED
                        else -> State.ON_TRACK
                    }
                    Item(g.copy(title = "${Nutrition.kcal(t)} cal"), st,
                        if (had.kcal <= 0) "Nothing logged yet" else "${Nutrition.kcal(had.kcal)} eaten · ${Nutrition.kcal(maxOf(t - had.kcal, 0.0))} left", true)
                }
                DailyKind.PROTEIN -> if (!d.settings.showFood) null else {
                    val t = d.nutrition.protein.toDouble()
                    val p0 = Nutrition.day(d, date).protein
                    Item(g.copy(title = "${d.nutrition.protein} g protein"), if (p0 >= t) State.DONE else if (past) State.MISSED else State.OPEN,
                        "${p0.toInt()} of ${d.nutrition.protein} g", true)
                }
                DailyKind.CUSTOM -> {
                    val done = dayLog?.checked?.contains(g.id) == true
                    Item(g, if (done) State.DONE else if (past) State.MISSED else State.OPEN, "", false)
                }
            }
        }
    }

    /** Minutes later than the target bedtime (negative = earlier), across midnight. */
    fun lateBy(bed: Int, target: Int): Int {
        var d = (bed - target) % 1440
        if (d > 720) d -= 1440
        if (d < -720) d += 1440
        return d
    }

    /** Share done of what could be done by now (on-track counts as done for today). */
    fun score(items: List<Item>): Double? {
        val countable = items.filter { it.state != State.OPEN || !it.auto || it.goal.kind != DailyKind.BEDTIME }
        if (countable.isEmpty()) return null
        return countable.count { it.state == State.DONE || it.state == State.ON_TRACK }.toDouble() / countable.size
    }
}
