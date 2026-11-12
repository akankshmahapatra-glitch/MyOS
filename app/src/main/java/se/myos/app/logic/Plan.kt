package se.myos.app.logic

import se.myos.app.data.AppData
import se.myos.app.data.Area
import se.myos.app.data.Goal
import se.myos.app.data.GoalStatus
import se.myos.app.data.Habit
import se.myos.app.data.HabitAuto
import se.myos.app.data.HabitSchedule
import se.myos.app.data.HealthMetric
import se.myos.app.data.MeasureKind
import se.myos.app.data.Priority
import se.myos.app.data.Project
import se.myos.app.data.ProjectStatus
import se.myos.app.data.Repeat
import se.myos.app.data.Task
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

// =============================================================================================
// Tasks
// =============================================================================================

object Tasks {

    fun overdue(t: Task, today: LocalDate = LocalDate.now()): Boolean = !t.done && t.due != null && t.due.isBefore(today)

    /** The day to aim to be finished: the deadline minus your buffer days. */
    fun workingDeadline(due: LocalDate?, bufferDays: Int): LocalDate? = due?.minusDays(bufferDays.toLong())

    /** Tasks that belong on [day]'s list: planned for it, or due that day with no plan. */
    fun forDay(all: List<Task>, day: LocalDate): List<Task> =
        all.filter { !it.archived && (it.planned == day || (it.planned == null && it.due == day)) }
            .sortedWith(order)

    /** Unfinished tasks planned for an earlier day (they need a decision in daily planning). */
    fun leftover(all: List<Task>, today: LocalDate): List<Task> =
        all.filter { !it.done && !it.archived && it.planned != null && it.planned.isBefore(today) }.sortedWith(order)

    /** Not planned for any day and not done. */
    fun backlog(all: List<Task>): List<Task> =
        all.filter { !it.done && !it.archived && it.planned == null && it.due == null }.sortedWith(order)

    fun upcoming(all: List<Task>, today: LocalDate): List<Task> =
        all.filter { !it.done && !it.archived && (it.whenDate?.isAfter(today) == true) }.sortedWith(compareBy<Task> { it.whenDate }.then(order))

    /** Start time first, then priority, then deadline. Done tasks sink. */
    val order: Comparator<Task> = compareBy<Task> { it.done }
        .thenBy { it.startMin ?: Int.MAX_VALUE }
        .thenByDescending { it.priority.rank }
        .thenBy { it.due ?: LocalDate.MAX }
        .thenBy { it.createdAt }

    fun minutes(ts: List<Task>): Int = ts.sumOf { it.estimateMin ?: 0 }

    /** The next copy of a repeating task once this one is done. */
    fun nextRepeat(t: Task): Task? {
        if (t.repeat == Repeat.NONE) return null
        fun step(d: LocalDate): LocalDate = when (t.repeat) {
            Repeat.DAILY -> d.plusDays(1)
            Repeat.WEEKDAYS -> {
                var n = d.plusDays(1)
                while (n.dayOfWeek == DayOfWeek.SATURDAY || n.dayOfWeek == DayOfWeek.SUNDAY) n = n.plusDays(1)
                n
            }
            Repeat.WEEKLY -> d.plusWeeks(1)
            Repeat.BIWEEKLY -> d.plusWeeks(2)
            Repeat.MONTHLY -> d.plusMonths(1)
            Repeat.NONE -> d
        }
        val base = t.whenDate ?: LocalDate.now()
        var next = step(base)
        val today = LocalDate.now()
        while (next.isBefore(today)) next = step(next)
        val shift = ChronoUnit.DAYS.between(base, next)
        return t.copy(
            id = se.myos.app.data.newId(), done = false, doneAt = null, rollovers = 0, trackedSec = 0,
            createdAt = System.currentTimeMillis(),
            planned = t.planned?.plusDays(shift), due = t.due?.plusDays(shift),
            subtasks = t.subtasks.map { it.copy(id = se.myos.app.data.newId(), done = false) },
        )
    }

    // ---------- quick add ----------

    data class Parsed(
        val title: String,
        val areaId: String? = null,
        val projectId: String? = null,
        val priority: Priority? = null,
        val planned: LocalDate? = null,
        val estimateMin: Int? = null,
        val chips: List<String> = emptyList(),
    )

    private val dayWords: Map<String, DayOfWeek> = DayOfWeek.values().flatMap { d ->
        val full = d.name.lowercase(); listOf(full to d, full.take(3) to d)
    }.toMap()

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /**
     * Understands: #area, @project, !1-!4 or !high, ~30m / ~1h / ~1h30, and today / tomorrow / mon…sun.
     * Example: "Write lab report #uni @dtek ~1h30 tomorrow !high".
     */
    fun parse(input: String, areas: List<Area>, projects: List<Project>, today: LocalDate = LocalDate.now()): Parsed {
        var area: Area? = null; var project: Project? = null; var pr: Priority? = null; var date: LocalDate? = null; var est: Int? = null
        val keep = mutableListOf<String>()
        val chips = mutableListOf<String>()
        for (word in input.trim().split(Regex("\\s+"))) {
            val w = word.lowercase()
            when {
                w.length > 1 && w.startsWith("#") -> {
                    val q = norm(w.drop(1))
                    val a = areas.firstOrNull { !it.archived && norm(it.name).startsWith(q) }
                    if (a != null) { area = a; chips += "#${a.name}" } else keep += word
                }
                w.length > 1 && w.startsWith("@") -> {
                    val q = norm(w.drop(1))
                    val p = projects.firstOrNull { it.status != ProjectStatus.DONE && it.status != ProjectStatus.DROPPED && norm(it.name).contains(q) }
                    if (p != null) { project = p; chips += p.name } else keep += word
                }
                w.startsWith("!") && w.length > 1 -> {
                    val p = when (w.drop(1)) {
                        "1", "low", "l" -> Priority.LOW
                        "2", "med", "medium", "m" -> Priority.MEDIUM
                        "3", "high", "h" -> Priority.HIGH
                        "4", "urgent", "u", "!" -> Priority.URGENT
                        else -> null
                    }
                    if (p != null) { pr = p; chips += p.label } else keep += word
                }
                w.startsWith("~") && w.length > 1 -> {
                    val m = Regex("^~(?:(\\d+)h)?(\\d+)?m?$").find(w)
                    val h = m?.groupValues?.get(1)?.toIntOrNull() ?: 0
                    val mm = m?.groupValues?.get(2)?.toIntOrNull() ?: 0
                    if (m != null && (h > 0 || mm > 0)) { est = h * 60 + mm; chips += Fmt.mins(est) } else keep += word
                }
                w == "today" || w == "tod" -> { date = today; chips += "Today" }
                w == "tomorrow" || w == "tmr" || w == "tmrw" -> { date = today.plusDays(1); chips += "Tomorrow" }
                w in dayWords -> {
                    val d = today.with(TemporalAdjusters.next(dayWords.getValue(w)))
                    date = d; chips += Fmt.weekday(d)
                }
                else -> keep += word
            }
        }
        return Parsed(keep.joinToString(" "), area?.id, project?.id, pr, date, est, chips)
    }
}

// =============================================================================================
// Habits
// =============================================================================================

object Habits {

    /** True if the habit counts as done on [date]: logged, or auto-ticked by a workout, run, study or focus session. */
    fun doneOn(h: Habit, date: LocalDate, d: AppData, workoutDays: Set<LocalDate>): Boolean {
        if (d.habitLogs.any { it.habitId == h.id && it.date == date }) return true
        return when (h.auto) {
            HabitAuto.NONE -> false
            HabitAuto.WORKOUT -> date in workoutDays
            HabitAuto.RUN -> d.runs.any { it.date == date }
            HabitAuto.LEARNING -> d.learning.any { it.date == date }
            HabitAuto.FOCUS -> d.focus.any { it.completed && it.start.toLocalDate() == date }
            // Only finished days count, otherwise every morning would tick it.
            HabitAuto.SCREEN_UNDER_LIMIT -> date.isBefore(LocalDate.now()) &&
                d.screenDays.firstOrNull { it.date == date }?.let { it.minutes in 1..d.settings.screenLimitMin } == true
        }
    }

    fun minimumOn(h: Habit, date: LocalDate, d: AppData): Boolean = d.habitLogs.any { it.habitId == h.id && it.date == date && it.minimumOnly }

    /** How many times a week it should happen. */
    fun target(h: Habit): Int = when (h.schedule) {
        HabitSchedule.DAILY -> 7
        HabitSchedule.WEEKDAYS -> 5
        HabitSchedule.TIMES_PER_WEEK -> h.perWeek.coerceIn(1, 7)
    }

    fun doneInWeek(h: Habit, anyDay: LocalDate, d: AppData, workoutDays: Set<LocalDate>): Int {
        val start = Week.start(anyDay)
        return (0..6).count { doneOn(h, start.plusDays(it.toLong()), d, workoutDays) }
    }

    /** Should it show on [date]'s list? Daily: always. Weekdays: Mon–Fri. N per week: until this week's target is met. */
    fun scheduledOn(h: Habit, date: LocalDate, d: AppData, workoutDays: Set<LocalDate>): Boolean {
        if (!h.active) return false
        return when (h.schedule) {
            HabitSchedule.DAILY -> true
            HabitSchedule.WEEKDAYS -> date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
            HabitSchedule.TIMES_PER_WEEK -> doneOn(h, date, d, workoutDays) || doneInWeek(h, date, d, workoutDays) < target(h)
        }
    }

    /** Consecutive weeks (ending with last week, or this week if already met) that hit the target. */
    fun weekStreak(h: Habit, d: AppData, workoutDays: Set<LocalDate>, today: LocalDate = LocalDate.now()): Int {
        var n = 0
        var w = Week.start(today)
        if (doneInWeek(h, w, d, workoutDays) >= target(h)) n++
        w = w.minusWeeks(1)
        while (doneInWeek(h, w, d, workoutDays) >= target(h)) { n++; w = w.minusWeeks(1); if (n > 520) break }
        return n
    }

    /** Share of the target hit over the last [weeks] full-or-current weeks, 0..1. */
    fun consistency(h: Habit, d: AppData, workoutDays: Set<LocalDate>, weeks: Int = 4, today: LocalDate = LocalDate.now()): Double {
        var got = 0.0; var want = 0.0
        val created = h.createdAt.toLocalDate()
        for (i in 0 until weeks) {
            val ws = Week.start(today).minusWeeks(i.toLong())
            if (ws.plusDays(6).isBefore(Week.start(created))) continue
            val t = target(h).toDouble()
            got += minOf(doneInWeek(h, ws, d, workoutDays).toDouble(), t); want += t
        }
        return if (want == 0.0) 0.0 else got / want
    }
}

// =============================================================================================
// Projects & goals
// =============================================================================================

object Progress {

    fun projectTasks(p: Project, d: AppData) = d.tasks.filter { it.projectId == p.id && !it.archived }

    /** Done tasks and milestones over all of them. */
    fun project(p: Project, d: AppData): Double {
        if (p.status == ProjectStatus.DONE) return 1.0
        val ts = projectTasks(p, d)
        val total = ts.size + p.milestones.size
        if (total == 0) return 0.0
        return (ts.count { it.done } + p.milestones.count { it.done }).toDouble() / total
    }

    /** A project is stalled when it's active but has no open task to do next. */
    fun stalled(p: Project, d: AppData): Boolean =
        p.status == ProjectStatus.ACTIVE && projectTasks(p, d).none { !it.done }

    fun nextAction(p: Project, d: AppData): Task? {
        val open = projectTasks(p, d).filter { !it.done }
        return open.firstOrNull { it.id == p.nextTaskId } ?: open.sortedWith(Tasks.order).firstOrNull()
    }

    /** Current value of a health-linked goal, in the goal's unit. */
    fun healthValue(m: HealthMetric, d: AppData): Double? = when (m) {
        HealthMetric.WEIGHT -> d.weighIns.lastOrNull { it.weight != null }?.weight
        HealthMetric.BODY_FAT -> d.weighIns.lastOrNull { it.bodyFat != null }?.bodyFat
        HealthMetric.MUSCLE -> d.weighIns.lastOrNull { it.muscle != null }?.muscle
        HealthMetric.RUN_5K -> d.runs.filter { RunPlan.kind(it) == RunPlan.Kind.FIVE }.minOfOrNull { RunPlan.normalised(it) }?.let { it / 60.0 }
        HealthMetric.RUN_10K -> d.runs.filter { RunPlan.kind(it) == RunPlan.Kind.TEN }.minOfOrNull { RunPlan.normalised(it) }?.let { it / 60.0 }
        HealthMetric.SLEEP_SCORE -> Scores.averageScore(d.sleep.filter { !it.date.isBefore(LocalDate.now().minusDays(6)) }, d.sleepTarget, d.sleep)?.toDouble()
        HealthMetric.SCREEN_TIME -> Screen.avgHours(d, 7)
    }

    /** Where a tracked goal started, if no start was typed in: the earliest data the app has. */
    fun healthStart(m: HealthMetric, d: AppData): Double? = when (m) {
        HealthMetric.WEIGHT -> d.weighIns.firstOrNull { it.weight != null }?.weight
        HealthMetric.BODY_FAT -> d.weighIns.firstOrNull { it.bodyFat != null }?.bodyFat
        HealthMetric.MUSCLE -> d.weighIns.firstOrNull { it.muscle != null }?.muscle
        HealthMetric.SCREEN_TIME -> d.screenDays.filter { it.date.isBefore(LocalDate.now()) && it.minutes > 0 }.sortedBy { it.date }.take(7)
            .takeIf { it.isNotEmpty() }?.map { it.minutes }?.average()?.div(60.0)
        else -> null
    }

    fun currentValue(g: Goal, d: AppData): Double? = when (g.measure) {
        MeasureKind.NUMBER -> g.entries.maxByOrNull { it.date }?.value ?: g.startValue
        MeasureKind.HEALTH -> g.healthMetric?.let { healthValue(it, d) } ?: g.startValue
        else -> null
    }

    /** 0..1 */
    fun goal(g: Goal, d: AppData, workoutDays: Set<LocalDate>): Double {
        if (g.status == GoalStatus.ACHIEVED) return 1.0
        return when (g.measure) {
            MeasureKind.MILESTONES -> if (g.milestones.isEmpty()) 0.0 else g.milestones.count { it.done }.toDouble() / g.milestones.size
            MeasureKind.NUMBER, MeasureKind.HEALTH -> {
                val s = g.startValue ?: g.healthMetric?.let { healthStart(it, d) }; val t = g.targetValue; val c = currentValue(g, d)
                if (s == null || t == null || c == null || s == t) 0.0 else ((c - s) / (t - s)).coerceIn(0.0, 1.0)
            }
            MeasureKind.LINKED -> {
                val parts = d.projects.filter { it.goalId == g.id && it.status != ProjectStatus.DROPPED }.map { project(it, d) } +
                    d.habits.filter { it.goalId == g.id && it.active }.map { Habits.consistency(it, d, workoutDays) }
                if (parts.isEmpty()) 0.0 else parts.average()
            }
        }
    }

    /** How far through the time it is, 0..1 (null without a target date). */
    fun timeElapsed(start: LocalDate, end: LocalDate?, today: LocalDate = LocalDate.now()): Double? {
        if (end == null) return null
        val total = ChronoUnit.DAYS.between(start, end).toDouble()
        if (total <= 0) return 1.0
        return (ChronoUnit.DAYS.between(start, today) / total).coerceIn(0.0, 1.0)
    }

    fun daysLeft(end: LocalDate?, today: LocalDate = LocalDate.now()): Long? = end?.let { ChronoUnit.DAYS.between(today, it) }
}

// =============================================================================================
// Screen time
// =============================================================================================

object Screen {
    /** Average daily screen time over the last [days] finished days, in hours. */
    fun avgHours(d: AppData, days: Int, today: LocalDate = LocalDate.now()): Double? {
        val list = d.screenDays.filter { it.date.isBefore(today) && !it.date.isBefore(today.minusDays(days.toLong())) && it.minutes > 0 }
        return if (list.isEmpty()) null else list.map { it.minutes }.average() / 60.0
    }

    fun today(d: AppData, today: LocalDate = LocalDate.now()) = d.screenDays.firstOrNull { it.date == today }
}
