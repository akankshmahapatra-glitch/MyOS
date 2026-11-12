package se.myos.app.logic

import se.myos.app.data.AppData
import java.time.LocalDate

/**
 * Matches the workouts you actually did against the week's plan, so moving a session doesn't break it.
 *
 * Example: Monday is Day 1 (chest), Tuesday is Day 2 (legs). You do Day 1 on Tuesday.
 *  - Monday's Day 1 counts as done (moved to Tuesday).
 *  - Tuesday's Day 2 is still to do, and is offered as a catch-up on the next free day.
 */
object WeekPlan {

    data class Done(val date: LocalDate, val routineId: String?)

    enum class State { DONE, MOVED, MISSED, OPEN }

    /** A planned training day and what happened to it. [doneOn] is when it was actually done. */
    data class Slot(val date: LocalDate, val routineId: String?, val state: State, val doneOn: LocalDate? = null, val doneRoutine: String? = null)

    data class Result(
        val slots: List<Slot>,
        /** Workouts that didn't fill any planned slot (extra sessions). */
        val extras: List<Done>,
        /** For each workout day: the slot date it filled (or null if extra). */
        val filled: Map<LocalDate, List<LocalDate?>>,
    ) {
        val planned get() = slots.size
        val done get() = slots.count { it.state == State.DONE || it.state == State.MOVED }
        fun slot(date: LocalDate) = slots.firstOrNull { it.date == date }
        /** Planned sessions not done yet, oldest first. */
        fun pending(): List<Slot> = slots.filter { it.state == State.OPEN || it.state == State.MISSED }
    }

    fun of(d: AppData, anyDay: LocalDate, log: List<Done>, today: LocalDate = LocalDate.now()): Result {
        val start = Week.start(anyDay)
        val days = (0..6).map { start.plusDays(it.toLong()) }
        val planned = days.mapNotNull { day -> Daily.plan(d, day).takeIf { it.train }?.let { day to it.routineId } }
        val did = log.filter { !it.date.isBefore(start) && !it.date.isAfter(start.plusDays(6)) }.sortedBy { it.date }

        val match = HashMap<LocalDate, Done>()          // slot date -> workout
        val used = HashSet<Int>()                        // indices of workouts used
        fun free(slotDate: LocalDate) = slotDate !in match

        // 1. Same routine, nearest planned day.
        did.forEachIndexed { i, w ->
            if (w.routineId == null) return@forEachIndexed
            planned.filter { (day, rid) -> rid == w.routineId && free(day) }
                .minByOrNull { (day, _) -> kotlin.math.abs(day.toEpochDay() - w.date.toEpochDay()) }
                ?.let { (day, _) -> match[day] = w; used += i }
        }
        // 2. Anything else: that day's slot, else the oldest open slot before it (a catch-up), else the next one.
        did.forEachIndexed { i, w ->
            if (i in used) return@forEachIndexed
            val target = planned.firstOrNull { (day, _) -> day == w.date && free(day) }?.first
                ?: planned.filter { (day, _) -> day.isBefore(w.date) && free(day) }.minByOrNull { it.first }?.first
                ?: planned.filter { (day, _) -> day.isAfter(w.date) && free(day) }.minByOrNull { it.first }?.first
            if (target != null) { match[target] = w; used += i }
        }

        val slots = planned.map { (day, rid) ->
            val w = match[day]
            when {
                w != null -> Slot(day, rid, if (w.date == day) State.DONE else State.MOVED, w.date, w.routineId)
                day.isBefore(today) -> Slot(day, rid, State.MISSED)
                else -> Slot(day, rid, State.OPEN)
            }
        }
        val extras = did.filterIndexed { i, _ -> i !in used }
        val filled = did.groupBy { it.date }.mapValues { (_, ws) -> ws.map { w -> match.entries.firstOrNull { it.value === w }?.key } }
        return Result(slots, extras, filled)
    }

    /** What to train on [date]: that day's slot if still open, else the oldest missed one this week. */
    fun suggestion(w: Result, date: LocalDate): Slot? {
        val own = w.slot(date)
        if (own != null && own.state == State.OPEN) return own
        return w.slots.filter { it.state == State.MISSED && it.date.isBefore(date) }.minByOrNull { it.date }
    }
}
