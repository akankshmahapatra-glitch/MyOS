package se.myos.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import se.myos.app.data.Food
import se.myos.app.data.FoodEntry
import se.myos.app.data.Meal
import se.myos.app.data.NutritionTarget
import se.myos.app.food.FoodApi
import se.myos.app.logic.Nutrition
import se.myos.app.calendar.Cal
import se.myos.app.calendar.CalEvent
import se.myos.app.calendar.CalendarRepo
import se.myos.app.data.AppData
import se.myos.app.data.Area
import se.myos.app.data.BodyGoal
import se.myos.app.data.DayLog
import se.myos.app.data.FocusSession
import se.myos.app.data.Goal
import se.myos.app.data.Habit
import se.myos.app.data.HabitLog
import se.myos.app.data.LearningSession
import se.myos.app.data.MetricEntry
import se.myos.app.data.Note
import se.myos.app.data.Project
import se.myos.app.data.Review
import se.myos.app.data.Run
import se.myos.app.data.RunGoal
import se.myos.app.data.Seed
import se.myos.app.data.Settings
import se.myos.app.data.SetupPlan
import se.myos.app.data.SleepNight
import se.myos.app.data.SleepTarget
import se.myos.app.data.Storage
import se.myos.app.data.Task
import se.myos.app.data.WeighIn
import se.myos.app.health.HealthSync
import se.myos.app.health.Merge
import se.myos.app.health.SyncWorker
import se.myos.app.logic.Scores
import se.myos.app.logic.Tasks
import se.myos.app.logic.toLocalDate
import se.myos.app.notify.Reminders
import se.myos.app.training.TrainingViewModel
import java.time.LocalDate
import java.util.concurrent.Executors

enum class Tab(val label: String) { TODAY("Today"), TRACK("Track"), TRAIN("Train"), REVIEW("Review") }
enum class HealthTab(val label: String) { BODY("Body"), FOOD("Food"), SLEEP("Sleep"), TRAINING("Train"), RUNNING("Run"), SCREEN("Screen"), HABITS("Habits") }

/** Full-screen pages on top of the tabs. */
sealed interface Route {
    data class DailyReview(val date: LocalDate) : Route
    data object Settings : Route
    data object Schedule : Route
    data object DailyGoals : Route
    data object BodyGoalEdit : Route
    data object RunGoalEdit : Route
    data class FoodAdd(val meal: se.myos.app.data.Meal, val date: LocalDate) : Route
    data class FoodCreate(val barcode: String?, val meal: se.myos.app.data.Meal, val date: LocalDate) : Route
    data object Nutrition : Route
    data object Profile : Route
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = Storage.of(app.filesDir)
    private val io = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    var data by mutableStateOf(storage.load() ?: Seed.fresh())
        private set

    // ---------- navigation ----------
    var tab by mutableStateOf(Tab.TODAY)
    var healthTab by mutableStateOf(HealthTab.BODY)
    var day by mutableStateOf(LocalDate.now())
    val stack = mutableStateListOf<Route>()
    fun push(r: Route) { stack.add(r) }
    fun pop() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
    fun replaceTop(r: Route) { pop(); push(r) }

    // ---------- training link (for habits that tick off with a workout) ----------
    var training: TrainingViewModel? = null
    val workoutDays: Set<LocalDate>
        get() = training?.workouts?.map { it.startedAt.toLocalDate() }?.toSet() ?: emptySet()
    /** Each finished workout's day and routine, for matching against the weekly plan. */
    val workoutLog: List<se.myos.app.logic.WeekPlan.Done>
        get() = training?.workouts?.map { se.myos.app.logic.WeekPlan.Done(it.startedAt.toLocalDate(), it.routineId) } ?: emptyList()

    // ---------- Health Connect ----------
    val health = HealthSync(app)
    var healthStatus by mutableStateOf(HealthSync.Status.UNAVAILABLE); private set
    var healthGranted by mutableStateOf<Set<String>>(emptySet()); private set
    var syncing by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null)

    // ---------- focus timer ----------
    var focusTaskId by mutableStateOf<String?>(null); private set
    var focusStart by mutableStateOf<Long?>(null); private set
    var focusLengthSec by mutableStateOf(25 * 60); private set

    init {
        Reminders.ensureChannels(app)
        Reminders.scheduleAll(app, data)
        SyncWorker.schedule(app)
    }

    private fun update(f: (AppData) -> AppData) {
        data = f(data)
        val snapshot = data
        viewModelScope.launch(io) { storage.save(snapshot) }
        Reminders.scheduleAll(getApplication(), snapshot)
    }

    /** Pick up anything the background sync wrote while the app was closed. */
    fun reloadFromDisk() {
        storage.load()?.let {
            if (it != data) {
                val fresh = it.healthNews - data.healthNews.toSet()
                data = it
                if (fresh.isNotEmpty()) message = "New from Health Connect: " + fresh.last()
            }
        }
    }

    // =========================================================================================
    // setup
    // =========================================================================================

    fun finishOnboarding(name: String, importMyOs: Boolean, areas: List<Area>) = finishOnboardingOnly(name, importMyOs, areas).also { replanNutrition() }
    private fun finishOnboardingOnly(name: String, importMyOs: Boolean, areas: List<Area>) = update { d ->
        if (importMyOs) Seed.myos().let { s ->
            // Keeps everything already logged on this phone; only adds the plan and the starting weigh-ins.
            d.copy(
                settings = s.settings.copy(name = name.ifBlank { s.settings.name }, onboarded = true, haptics = d.settings.haptics),
                dailyGoals = s.dailyGoals, bodyGoal = s.bodyGoal, runGoal = s.runGoal, nutrition = s.nutrition,
                profile = if (d.profile.set) d.profile else s.profile,
                weighIns = (d.weighIns + s.weighIns.filter { w -> d.weighIns.none { it.date == w.date } }).sortedBy { it.date },
            )
        }
        else d.copy(settings = d.settings.copy(name = name, onboarded = true), areas = areas.ifEmpty { d.areas })
    }

    /** Applies the guided setup. Adds to what's there (so setup can be run again) and never deletes anything. */
    fun applySetup(p: SetupPlan) {
        update { d ->
            // First setup on a fresh install: the placeholder areas are replaced by the user's own themes.
            val fresh = d.tasks.isEmpty() && d.projects.isEmpty() && d.goals.isEmpty() && d.habits.isEmpty()
            val base = if (fresh && p.areas.isNotEmpty()) emptyList() else d.areas
            val names = base.filter { !it.archived }.map { it.name.lowercase() }.toSet()
            val newAreas = p.areas.filter { it.name.lowercase() !in names }
            // Areas the plan refers to by id may already exist under the same name: point to the existing one.
            val byName = (base + newAreas).associateBy { it.name.lowercase() }
            fun fix(id: String?): String? = id?.let { i -> p.areas.firstOrNull { it.id == i }?.let { byName[it.name.lowercase()]?.id } ?: i }
            d.copy(
                settings = p.settings.copy(onboarded = true),
                areas = base + newAreas,
                goals = d.goals + p.goals.map { it.copy(areaId = fix(it.areaId)) },
                habits = d.habits + p.habits.map { it.copy(areaId = fix(it.areaId)) },
                projects = d.projects + p.projects.map { it.copy(areaId = fix(it.areaId)) },
                weighIns = (d.weighIns.filter { w -> p.weighIns.none { it.date == w.date } } + p.weighIns).sortedBy { it.date },
                bodyGoal = p.bodyGoal ?: d.bodyGoal,
                sleepTarget = p.sleepTarget ?: d.sleepTarget,
                runGoal = p.runGoal ?: d.runGoal,
                dailyGoals = p.dailyGoals.ifEmpty { d.dailyGoals },
                nutrition = p.nutrition ?: d.nutrition,
                profile = p.profile ?: d.profile,
            )
        }
        refreshScreenTime()
        replanNutrition()
    }

    /** Switch a module on (from a soft bridge or Settings). Screen time is read straight away. */
    fun enableModule(m: se.myos.app.logic.Modules.M) {
        saveSettings(se.myos.app.logic.Modules.with(data.settings, m, true))
        if (m == se.myos.app.logic.Modules.M.SCREEN) refreshScreenTime()
        if (m == se.myos.app.logic.Modules.M.FOOD) replanNutrition()
    }

    /** Clear the "From Health Connect" card. */
    fun dismissHealthNews() = update { it.copy(healthNews = emptyList()) }

    fun dismissBridge(id: String) = saveSettings(data.settings.copy(dismissedBridges = data.settings.dismissedBridges + id))

    fun saveSettings(s: Settings) { val was = data.settings.autoNutrition; update { it.copy(settings = s) }; if (s.autoNutrition && !was) replanNutrition() }

    // =========================================================================================
    // schedule, daily goals and the daily review
    // =========================================================================================

    /** Sets one weekday's plan. The running plan's runs per week follow the number of run days. */
    fun setDayPlan(day: java.time.DayOfWeek, p: se.myos.app.data.DayPlan) = update { d ->
        val sched = d.settings.schedule + (day to p)
        val runDays = java.time.DayOfWeek.values().filter { sched[it]?.run == true }
        d.copy(
            settings = d.settings.copy(schedule = sched),
            runGoal = d.runGoal?.let { g -> if (runDays.isEmpty()) g else g.copy(perWeek = runDays.size, day = runDays.first()) },
        )
    }.also { replanNutrition() }

    fun saveDailyGoal(g: se.myos.app.data.DailyGoal) = update { d ->
        d.copy(dailyGoals = if (d.dailyGoals.any { it.id == g.id }) d.dailyGoals.map { if (it.id == g.id) g else it } else d.dailyGoals + g)
    }

    fun deleteDailyGoal(id: String) = update { d -> d.copy(dailyGoals = d.dailyGoals.filter { it.id != id }) }

    /** Ticks a custom daily goal on or off for a day. */
    fun toggleDaily(goalId: String, date: LocalDate) = update { d ->
        val x = d.days.firstOrNull { it.date == date } ?: DayLog(date)
        val checked = if (goalId in x.checked) x.checked - goalId else x.checked + goalId
        d.copy(days = d.days.filter { it.date != date } + x.copy(checked = checked))
    }

    /** Saves the night review and clears the reminder. */
    fun saveReview(date: LocalDate, energy: Int, mood: Int, note: String) {
        update { d ->
            val x = d.days.firstOrNull { it.date == date } ?: DayLog(date)
            d.copy(days = d.days.filter { it.date != date } + x.copy(reviewed = true, energy = energy, mood = mood, note = note))
        }
        if (date == LocalDate.now()) Reminders.cancel(getApplication(), Reminders.ID_NIGHT)
    }

    /** Opening Today clears the morning reminder. */
    fun seenMorning() = Reminders.cancel(getApplication(), Reminders.ID_MORNING)

    fun saveArea(a: Area) = update { d -> d.copy(areas = d.areas.filter { it.id != a.id } + a) }
    fun archiveArea(id: String) = update { d -> d.copy(areas = d.areas.map { if (it.id == id) it.copy(archived = true) else it }) }

    fun area(id: String?): Area? = id?.let { i -> data.areas.firstOrNull { it.id == i } }

    // =========================================================================================
    // tasks
    // =========================================================================================

    fun task(id: String?) = id?.let { i -> data.tasks.firstOrNull { it.id == i } }

    fun saveTask(t: Task) {
        update { d ->
            val exists = d.tasks.any { it.id == t.id }
            d.copy(tasks = if (exists) d.tasks.map { if (it.id == t.id) t else it } else d.tasks + t)
        }
        syncBlock(t.id)
    }

    fun deleteTask(id: String) {
        task(id)?.calendarEventId?.let { eid -> viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { CalendarRepo.delete(getApplication(), eid); refreshCalendarNow() } }
        deleteTaskOnly(id)
    }

    private fun deleteTaskOnly(id: String) = update { d ->
        d.copy(
            tasks = d.tasks.filter { it.id != id },
            projects = d.projects.map { if (it.nextTaskId == id) it.copy(nextTaskId = null) else it },
        )
    }

    /** Tick a task off (or back on). Repeating tasks get their next copy. */
    fun toggleTask(id: String) = update { d ->
        val t = d.tasks.firstOrNull { it.id == id } ?: return@update d
        val nowDone = !t.done
        val changed = t.copy(done = nowDone, doneAt = if (nowDone) System.currentTimeMillis() else null)
        var tasks = d.tasks.map { if (it.id == id) changed else it }
        if (nowDone) Tasks.nextRepeat(t)?.let { n -> if (tasks.none { it.title == n.title && !it.done && it.whenDate == n.whenDate }) tasks = tasks + n }
        val projects = if (nowDone) d.projects.map { if (it.nextTaskId == id) it.copy(nextTaskId = null) else it } else d.projects
        d.copy(tasks = tasks, projects = projects)
    }

    fun toggleSubtask(taskId: String, subId: String) = update { d ->
        d.copy(tasks = d.tasks.map { t ->
            if (t.id != taskId) t else t.copy(subtasks = t.subtasks.map { if (it.id == subId) it.copy(done = !it.done) else it })
        })
    }

    /** Move a task to another day (null = back to the backlog). Moving it later than it was planned counts as a rollover. */
    fun planTask(id: String, date: LocalDate?) { planTaskOnly(id, date); syncBlock(id) }

    private fun planTaskOnly(id: String, date: LocalDate?) = update { d ->
        d.copy(tasks = d.tasks.map { t ->
            if (t.id != id) t else {
                val rolled = t.planned != null && !t.done && (date == null || date.isAfter(t.planned))
                t.copy(planned = date, rollovers = t.rollovers + if (rolled) 1 else 0)
            }
        })
    }

    // =========================================================================================
    // projects & goals
    // =========================================================================================

    fun project(id: String?) = id?.let { i -> data.projects.firstOrNull { it.id == i } }
    fun goal(id: String?) = id?.let { i -> data.goals.firstOrNull { it.id == i } }

    fun saveProject(p: Project, newTasks: List<Task> = emptyList()) = update { d ->
        val exists = d.projects.any { it.id == p.id }
        d.copy(
            projects = if (exists) d.projects.map { if (it.id == p.id) p else it } else d.projects + p,
            tasks = d.tasks + newTasks,
        )
    }

    fun deleteProject(id: String, deleteTasks: Boolean) = update { d ->
        d.copy(
            projects = d.projects.filter { it.id != id },
            tasks = if (deleteTasks) d.tasks.filter { it.projectId != id } else d.tasks.map { if (it.projectId == id) it.copy(projectId = null) else it },
        )
    }

    fun saveGoal(g: Goal, newHabits: List<Habit> = emptyList(), linkProjects: Set<String> = emptySet(), linkHabits: Set<String> = emptySet()) = update { d ->
        val exists = d.goals.any { it.id == g.id }
        d.copy(
            goals = if (exists) d.goals.map { if (it.id == g.id) g else it } else d.goals + g,
            habits = d.habits.map { if (it.id in linkHabits) it.copy(goalId = g.id) else it } + newHabits.map { it.copy(goalId = g.id) },
            projects = d.projects.map { if (it.id in linkProjects) it.copy(goalId = g.id) else it },
        )
    }

    fun deleteGoal(id: String) = update { d ->
        d.copy(
            goals = d.goals.filter { it.id != id },
            projects = d.projects.map { if (it.goalId == id) it.copy(goalId = null) else it },
            habits = d.habits.map { if (it.goalId == id) it.copy(goalId = null) else it },
        )
    }

    fun addGoalEntry(goalId: String, value: Double, date: LocalDate = LocalDate.now()) = update { d ->
        d.copy(goals = d.goals.map { g ->
            if (g.id != goalId) g else g.copy(entries = (g.entries.filter { it.date != date } + MetricEntry(date, value)).sortedBy { it.date })
        })
    }

    // =========================================================================================
    // habits
    // =========================================================================================

    fun saveHabit(h: Habit) = update { d ->
        val exists = d.habits.any { it.id == h.id }
        d.copy(habits = if (exists) d.habits.map { if (it.id == h.id) h else it } else d.habits + h)
    }

    fun deleteHabit(id: String) = update { d -> d.copy(habits = d.habits.filter { it.id != id }, habitLogs = d.habitLogs.filter { it.habitId != id }) }

    /** Cycles: not done → done → done (minimum version) → not done. */
    fun cycleHabit(id: String, date: LocalDate) = update { d ->
        val log = d.habitLogs.firstOrNull { it.habitId == id && it.date == date }
        val others = d.habitLogs.filter { !(it.habitId == id && it.date == date) }
        d.copy(habitLogs = when {
            log == null -> others + HabitLog(id, date)
            !log.minimumOnly -> others + HabitLog(id, date, minimumOnly = true)
            else -> others
        })
    }

    // =========================================================================================
    // rituals
    // =========================================================================================

    fun dayLog(date: LocalDate): DayLog = data.days.firstOrNull { it.date == date } ?: DayLog(date)

    private fun saveDay(x: DayLog, d: AppData) = d.copy(days = d.days.filter { it.date != x.date } + x)

    /** Daily planning: commit to today's list. [moves] sends leftover tasks to a day or the backlog (null). */
    fun commitPlan(date: LocalDate, committed: List<String>, moves: Map<String, LocalDate?>) = update { d ->
        val tasks = d.tasks.map { t ->
            when {
                t.id in moves -> {
                    val to = moves[t.id]
                    t.copy(planned = to, rollovers = t.rollovers + if (to != t.planned && !t.done) 1 else 0)
                }
                t.id in committed && t.planned != date -> t.copy(planned = date)
                else -> t
            }
        }
        saveDay(dayLog(date).copy(planned = true, committed = committed), d.copy(tasks = tasks))
    }

    /** Daily shutdown: reflect, and move what didn't get done. */
    fun shutdown(date: LocalDate, energy: Int, mood: Int, highlight: String, note: String, moves: Map<String, LocalDate?>) = update { d ->
        val tasks = d.tasks.map { t ->
            if (t.id !in moves) t else {
                val to = moves[t.id]
                t.copy(planned = to, rollovers = t.rollovers + if (!t.done) 1 else 0)
            }
        }
        saveDay(dayLog(date).copy(shutdown = true, energy = energy, mood = mood, highlight = highlight, note = note), d.copy(tasks = tasks))
    }

    fun saveDayNote(x: DayLog) = update { saveDay(x, it) }

    fun saveReview(r: Review) = update { d -> d.copy(reviews = (d.reviews.filter { it.weekStart != r.weekStart } + r).sortedByDescending { it.weekStart }) }

    // =========================================================================================
    // notes & learning
    // =========================================================================================

    fun saveNote(n: Note) = update { d -> d.copy(notes = (d.notes.filter { it.id != n.id } + n).sortedByDescending { it.createdAt }) }
    fun deleteNote(id: String) = update { d -> d.copy(notes = d.notes.filter { it.id != id }) }

    /** Turn a note into a task and link them. */
    fun noteToTask(n: Note): Task {
        val t = Task(title = n.title, notes = listOf(n.body, n.url).filter { it.isNotBlank() }.joinToString("\n"), areaId = n.areaId)
        update { d -> d.copy(tasks = d.tasks + t, notes = d.notes.map { if (it.id == n.id) it.copy(taskId = t.id, inbox = false) else it }) }
        return t
    }

    fun saveLearning(l: LearningSession) = update { d -> d.copy(learning = (d.learning.filter { it.id != l.id } + l).sortedByDescending { it.date }) }
    fun deleteLearning(id: String) = update { d -> d.copy(learning = d.learning.filter { it.id != id }) }

    // =========================================================================================
    // focus
    // =========================================================================================

    fun startFocus(taskId: String?, minutes: Int) {
        focusTaskId = taskId
        focusLengthSec = minutes * 60
        focusStart = System.currentTimeMillis()
    }

    /** Ends the running focus session and logs it. Returns the seconds focused. */
    fun endFocus(completed: Boolean): Int {
        val start = focusStart ?: return 0
        val sec = ((System.currentTimeMillis() - start) / 1000).toInt().coerceAtMost(focusLengthSec)
        val tid = focusTaskId
        focusStart = null
        if (sec >= 60) update { d ->
            d.copy(
                focus = d.focus + FocusSession(taskId = tid, start = start, seconds = sec, completed = completed),
                tasks = d.tasks.map { if (it.id == tid) it.copy(trackedSec = it.trackedSec + sec) else it },
            )
        }
        return sec
    }

    // =========================================================================================
    // health
    // =========================================================================================

    fun saveWeighIn(w: WeighIn) = saveWeighInOnly(w).also { replanNutrition() }
    private fun saveWeighInOnly(w: WeighIn) = update { d ->
        val other = d.weighIns.firstOrNull { it.date == w.date && it.id != w.id }
        val merged = if (other == null) w else w.copy(
            weight = w.weight ?: other.weight, bodyFat = w.bodyFat ?: other.bodyFat,
            muscle = w.muscle ?: other.muscle, waist = w.waist ?: other.waist, note = w.note.ifBlank { other.note },
            muscleEstimated = if (w.muscle != null) w.muscleEstimated else other.muscleEstimated,
        )
        d.copy(weighIns = (d.weighIns.filter { it.id != w.id && it.id != other?.id } + merged).sortedBy { it.date })
    }

    fun deleteWeighIn(id: String) = update { d -> d.copy(weighIns = d.weighIns.filter { it.id != id }) }
    fun saveSleep(n: SleepNight) = update { d -> d.copy(sleep = (d.sleep.filter { it.id != n.id && it.date != n.date } + n).sortedBy { it.date }) }
    fun deleteSleep(id: String) = update { d -> d.copy(sleep = d.sleep.filter { it.id != id }) }
    fun saveRun(r: Run) = update { d -> d.copy(runs = (d.runs.filter { it.id != r.id } + r).sortedBy { it.date }) }
    fun deleteRun(id: String) = update { d -> d.copy(runs = d.runs.filter { it.id != id }) }
    fun saveBodyGoal(g: BodyGoal?) { update { it.copy(bodyGoal = g) }; replanNutrition() }

    private val routinesNow get() = training?.routines ?: emptyList()

    /** The plan with today's numbers and training week (for live previews). */
    fun currentPlan() = se.myos.app.logic.Coach.current(data, routinesNow)
    fun trainingWeek() = se.myos.app.logic.Coach.training(data, routinesNow)
    fun measuredTdee() = se.myos.app.logic.Coach.measuredTdee(data)

    /**
     * Keeps the food targets in step with the body plan: called when the goal, the training week, the profile or the weight changes.
     * A cut keeps its calories (training more then speeds it up); a bulk or recomp eats back extra training.
     */
    fun replanNutrition() {
        if (!data.settings.autoNutrition) return
        val t = se.myos.app.logic.Coach.targets(data, routinesNow) ?: return
        if (t != data.nutrition) update { it.copy(nutrition = t) }
    }

    fun saveProfile(p: se.myos.app.data.Profile) { update { it.copy(profile = p.copy(set = true)) }; replanNutrition() }

    /** Puts the plan's recommended number of training days on the schedule, spread out, routines in order. Run days are kept. */
    fun applyTrainingDays(n: Int) {
        val rs = routinesNow
        val days = se.myos.app.logic.Coach.spread(n)
        update { d ->
            val old = d.settings.schedule
            var i = 0
            val sched = java.time.DayOfWeek.values().associateWith { day ->
                val run = old[day]?.run == true
                if (day in days) se.myos.app.data.DayPlan(train = true, routineId = rs.getOrNull(i++ % maxOf(rs.size, 1))?.id, run = run)
                else se.myos.app.data.DayPlan(train = false, run = run)
            }.filterValues { it.train || it.run }
            d.copy(settings = d.settings.copy(schedule = sched))
        }
        replanNutrition()
    }
    fun saveSleepTarget(t: SleepTarget) = update { it.copy(sleepTarget = t) }
    fun saveRunGoal(g: RunGoal?) = update { it.copy(runGoal = g) }

    // =========================================================================================
    // food
    // =========================================================================================

    /** A generic food from USDA (ready to log) or Livsmedelsverket (nutrition fetched on tap). */
    data class BasicHit(val title: String, val sub: String?, val score: Double, val food: Food? = null, val livs: FoodApi.LivsItem? = null, val english: Boolean = false)

    var foodQuery by mutableStateOf(""); private set
    var myHits by mutableStateOf<List<Food>>(emptyList()); private set
    var basicHits by mutableStateOf<List<BasicHit>>(emptyList()); private set
    var offResults by mutableStateOf<List<Food>>(emptyList()); private set
    var searchingOff by mutableStateOf(false); private set
    var offFailed by mutableStateOf(false); private set
    var offCorrected by mutableStateOf<String?>(null); private set
    var lookingUp by mutableStateOf(false); private set
    /** Download / preparation status of the on-phone databases, empty when ready. */
    var foodDbStatus by mutableStateOf(""); private set
    var foodDbReady by mutableStateOf(false); private set
    private var searchJob: Job? = null
    private var indexJob: Job? = null
    @Volatile private var livsEntries: List<se.myos.app.logic.Fuzzy.Entry<Pair<FoodApi.LivsItem, Boolean>>> = emptyList()
    @Volatile private var usdaEntries: List<se.myos.app.logic.Fuzzy.Entry<Food>> = emptyList()
    @Volatile private var vocab: Set<String> = emptySet()

    /** Loads (and the first time downloads) the on-phone food databases, then refreshes the current search. */
    fun prepareFoodDatabases() {
        if (indexJob?.isActive == true || (livsEntries.isNotEmpty() && usdaEntries.isNotEmpty())) return
        indexJob = viewModelScope.launch {
            val ctx = getApplication<Application>()
            val problems = mutableListOf<String>()
            if (livsEntries.isEmpty()) try {
                if (foodDbStatus.isEmpty()) foodDbStatus = "Preparing Swedish foods…"
                val items = FoodApi.livsIndex(ctx)
                livsEntries = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    se.myos.app.logic.Fuzzy.index(items.map { it to false }) { it.first.namn } +
                        se.myos.app.logic.Fuzzy.index(items.filter { it.en != null }.map { it to true }) { it.first.en!! }
                }
            } catch (e: Exception) { problems += "Livsmedelsverket" }
            if (usdaEntries.isEmpty()) try {
                val foods = FoodApi.usdaIndex(ctx) { msg -> viewModelScope.launch { foodDbStatus = msg } }
                usdaEntries = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { se.myos.app.logic.Fuzzy.index(foods) { it.name } }
            } catch (e: Exception) { problems += "USDA" }
            vocab = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                (livsEntries.flatMap { it.tokens } + usdaEntries.flatMap { it.tokens } + data.foods.flatMap { se.myos.app.logic.Fuzzy.tokens(it.name) })
                    .filter { it.length >= 3 }.toHashSet()
            }
            foodDbReady = livsEntries.isNotEmpty() || usdaEntries.isNotEmpty()
            foodDbStatus = if (problems.isEmpty()) "" else "Couldn't download ${problems.joinToString(" and ")} yet. It retries next time you search."
            if (foodQuery.isNotBlank()) searchFood(foodQuery)
        }
    }

    /**
     * Searches as you type: your foods and the on-phone databases instantly (typo-tolerant),
     * Open Food Facts after a short pause. A misspelled query is also sent corrected ("chiken" → "chicken").
     */
    fun searchFood(q: String) {
        foodQuery = q
        searchJob?.cancel()
        val t = q.trim()
        if (t.length < 2) { myHits = emptyList(); basicHits = emptyList(); offResults = emptyList(); searchingOff = false; offFailed = false; offCorrected = null; return }
        searchJob = viewModelScope.launch {
            delay(120)
            val foods = data.foods
            val (mine, basic) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val m = se.myos.app.logic.Fuzzy.search(se.myos.app.logic.Fuzzy.index(foods) { it.name + " " + it.brand }, t, 8).map { it.first }
                val l = se.myos.app.logic.Fuzzy.search(livsEntries, t, 30).distinctBy { it.first.first.nummer }.map { (p, sc) ->
                    val (item, en) = p
                    BasicHit(if (en) item.en!! else item.namn, if (en) item.namn else item.en, sc, livs = item, english = en)
                }
                val u = se.myos.app.logic.Fuzzy.search(usdaEntries, t, 30).map { (f, sc) -> BasicHit(f.name, null, sc, food = f, english = true) }
                m to (l + u).sortedByDescending { it.score }.take(25)
            }
            myHits = mine
            basicHits = basic
            if (t.length < 3) return@launch
            delay(550)
            searchingOff = true; offFailed = false; offCorrected = null
            try {
                var off = FoodApi.searchOff(t)
                val fixed = se.myos.app.logic.Fuzzy.correct(t, vocab)
                if (off.size < 6 && fixed != se.myos.app.logic.Fuzzy.norm(t)) {
                    val more = runCatching { FoodApi.searchOff(fixed) }.getOrDefault(emptyList())
                    if (more.isNotEmpty()) offCorrected = fixed
                    off = (off + more).distinctBy { it.barcode ?: it.name }
                }
                // Most relevant first, by the same loose matching.
                val qt = se.myos.app.logic.Fuzzy.tokens(offCorrected ?: t)
                offResults = off.map { it to se.myos.app.logic.Fuzzy.score(se.myos.app.logic.Fuzzy.Entry(it, se.myos.app.logic.Fuzzy.tokens(it.name + " " + it.brand)), qt) }
                    .sortedByDescending { it.second }.map { it.first }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { offResults = emptyList(); offFailed = true }
            finally { searchingOff = false }
        }
    }

    fun clearFoodSearch() { searchFood("") }

    fun recentFoods(): List<Food> = data.foods.filter { it.lastUsed > 0 }.sortedByDescending { it.lastUsed }.take(25)
    fun favoriteFoods(): List<Food> = data.foods.filter { it.favorite }.sortedBy { it.name.lowercase() }

    /** Fetches a Livsmedelsverket food's nutrition. */
    fun openLivs(item: FoodApi.LivsItem, english: Boolean, onFood: (Food) -> Unit) {
        data.foods.firstOrNull { it.source == se.myos.app.data.FoodSource.LIVS && it.sourceId == item.nummer.toString() }?.let { onFood(it); return }
        lookingUp = true
        viewModelScope.launch {
            try { onFood(FoodApi.livsFood(item, english)) }
            catch (e: Exception) { message = "Couldn't load ${item.namn}. Check your connection." }
            finally { lookingUp = false }
        }
    }

    /** Your foods first (works offline), then Open Food Facts. */
    fun lookupBarcode(code: String, onFound: (Food) -> Unit, onMissing: (String) -> Unit) {
        val clean = code.filter { it.isDigit() }
        data.foods.firstOrNull { it.barcode == clean }?.let { onFound(it); return }
        lookingUp = true
        viewModelScope.launch {
            try {
                val f = FoodApi.barcode(clean)
                if (f != null) onFound(f) else onMissing(clean)
            } catch (e: Exception) {
                message = "No connection, so the barcode couldn't be looked up. You can add the food by hand."
                onMissing(clean)
            } finally { lookingUp = false }
        }
    }

    /** Keeps one copy of each food: matched by id, barcode or database number. */
    private fun upsertFood(foods: List<Food>, f: Food): Pair<List<Food>, Food> {
        val existing = foods.firstOrNull { it.id == f.id }
            ?: f.barcode?.let { b -> foods.firstOrNull { it.barcode == b } }
            ?: f.sourceId?.let { sid -> foods.firstOrNull { it.source == f.source && it.sourceId == sid } }
        val merged = if (existing == null) f else f.copy(id = existing.id, favorite = existing.favorite || f.favorite, uses = maxOf(existing.uses, f.uses), lastUsed = maxOf(existing.lastUsed, f.lastUsed))
        return (foods.filter { it.id != merged.id } + merged) to merged
    }

    fun logFood(food: Food, grams: Double, meal: Meal, date: LocalDate) = update { d ->
        val (foods, saved) = upsertFood(d.foods, food)
        val used = saved.copy(uses = saved.uses + 1, lastUsed = System.currentTimeMillis())
        d.copy(foods = foods.map { if (it.id == used.id) used else it }, foodLog = d.foodLog + Nutrition.entry(used, grams, meal, date))
    }

    fun saveFood(f: Food) = update { d -> d.copy(foods = upsertFood(d.foods, f).first) }
    fun deleteFood(id: String) = update { d -> d.copy(foods = d.foods.filter { it.id != id }) }
    fun toggleFavorite(f: Food) = update { d ->
        val (foods, saved) = upsertFood(d.foods, f)
        d.copy(foods = foods.map { if (it.id == saved.id) it.copy(favorite = !it.favorite) else it })
    }
    fun isFavorite(f: Food): Boolean = data.foods.any { (it.id == f.id || (f.barcode != null && it.barcode == f.barcode) || (f.sourceId != null && it.source == f.source && it.sourceId == f.sourceId)) && it.favorite }

    /** How much you had of this food last time, so the amount is pre-filled. */
    fun lastGrams(f: Food): Double? {
        val saved = data.foods.firstOrNull { it.id == f.id }
            ?: f.barcode?.let { b -> data.foods.firstOrNull { it.barcode == b } }
            ?: f.sourceId?.let { sid -> data.foods.firstOrNull { it.source == f.source && it.sourceId == sid } }
            ?: return null
        return data.foodLog.lastOrNull { it.foodId == saved.id }?.grams
    }

    // ---------- recipes ----------

    /** Saves the foods in one meal as a recipe you can add again in one tap. */
    fun saveRecipe(name: String, meal: Meal, date: LocalDate) = update { d ->
        val items = d.foodLog.filter { it.date == date && it.meal == meal }
            .map { se.myos.app.data.RecipeItem(it.foodId, it.name, it.grams, it.kcal, it.protein, it.carbs, it.fat) }
        if (items.isEmpty()) d else d.copy(recipes = d.recipes + se.myos.app.data.Recipe(name = name.trim().ifBlank { meal.label }, items = items))
    }

    /** Adds every food in a recipe to a meal; [portion] scales the amounts (0.5 = half). */
    fun logRecipe(r: se.myos.app.data.Recipe, portion: Double, meal: Meal, date: LocalDate) = update { d ->
        val now = System.currentTimeMillis()
        val entries = r.items.map { i ->
            FoodEntry(date = date, meal = meal, foodId = i.foodId, name = i.name, grams = i.grams * portion,
                kcal = i.kcal * portion, protein = i.protein * portion, carbs = i.carbs * portion, fat = i.fat * portion, at = now)
        }
        val used = r.items.mapNotNull { it.foodId }.toSet()
        d.copy(foodLog = d.foodLog + entries, foods = d.foods.map { if (it.id in used) it.copy(lastUsed = now, uses = it.uses + 1) else it })
    }

    fun deleteRecipe(id: String) = update { d -> d.copy(recipes = d.recipes.filter { it.id != id }) }

    fun saveEntry(e: FoodEntry) = update { d -> d.copy(foodLog = d.foodLog.map { if (it.id == e.id) e else it }) }
    fun deleteEntry(id: String) = update { d -> d.copy(foodLog = d.foodLog.filter { it.id != id }) }

    /** Copies one meal from the day before. */
    fun copyMeal(meal: Meal, from: LocalDate, to: LocalDate) = update { d ->
        val src = d.foodLog.filter { it.date == from && it.meal == meal }
        d.copy(foodLog = d.foodLog + src.map { it.copy(id = se.myos.app.data.newId(), date = to, at = System.currentTimeMillis()) })
    }

    fun saveNutrition(t: NutritionTarget) = update { it.copy(nutrition = t) }

    fun refreshHealth(syncAfter: Boolean = true) {
        healthStatus = health.status()
        if (healthStatus != HealthSync.Status.AVAILABLE) return
        viewModelScope.launch {
            healthGranted = try { health.granted() } catch (e: Exception) { emptySet() }
            if (syncAfter && healthGranted.intersect(HealthSync.PERMISSIONS).isNotEmpty()) sync(quiet = true)
        }
    }

    /** Returns false when nothing was granted (the dialog may not have shown), so the caller can open Health Connect. */
    fun onPermissionsResult(granted: Set<String>): Boolean {
        viewModelScope.launch {
            healthGranted = try { health.granted() } catch (e: Exception) { granted }
            if (healthGranted.intersect(HealthSync.PERMISSIONS).isNotEmpty()) sync(quiet = false)
        }
        val ok = granted.isNotEmpty()
        if (!ok) message = "Health Connect didn't grant access. Opening it so you can allow MyOS there."
        return ok
    }

    fun sync(quiet: Boolean = false) {
        if (syncing || healthStatus != HealthSync.Status.AVAILABLE) return
        syncing = true
        viewModelScope.launch {
            try {
                val r = health.read(wantHistory = !data.historyImported, granted = healthGranted)
                val out = Merge.apply(data, r)
                // A quiet background sync still tells you when something new came in from your watch or scale.
                val fresh = out.data.healthNews - data.healthNews.toSet()
                update { out.data }
                if (!quiet) message = out.report else if (fresh.isNotEmpty()) message = "New from Health Connect: " + fresh.last()
            } catch (e: Exception) {
                message = "Health Connect sync failed: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                syncing = false
            }
        }
    }

    // =========================================================================================
    // calendar
    // =========================================================================================

    var calendars by mutableStateOf<List<Cal>>(emptyList()); private set
    /** Events for the week around the selected day. */
    var events by mutableStateOf<List<CalEvent>>(emptyList()); private set

    fun calendarAllowed(): Boolean = CalendarRepo.canRead(getApplication())

    fun eventsOn(day: LocalDate): List<CalEvent> {
        val zone = java.time.ZoneId.systemDefault()
        val s = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val e = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val blockIds = data.tasks.mapNotNull { it.calendarEventId }.toSet()
        return events.filter { it.begin < e && it.end > s && it.eventId !in blockIds }.sortedWith(compareBy({ !it.allDay }, { it.begin }))
    }

    /** Minutes of timed (not all-day) events on a day: time you can't spend on tasks. */
    fun busyMinutes(day: LocalDate): Int = eventsOn(day).filter { !it.allDay }.sumOf { it.minutes }

    fun refreshCalendar() {
        if (!data.settings.calendarOn || !calendarAllowed()) { events = emptyList(); return }
        viewModelScope.launch { refreshCalendarNow() }
    }

    private suspend fun refreshCalendarNow() {
        val ctx = getApplication<Application>()
        val s = data.settings
        if (!s.calendarOn || !CalendarRepo.canRead(ctx)) return
        val from = se.myos.app.logic.Week.start(day).minusDays(7)
        val (cals, evs) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            CalendarRepo.calendars(ctx) to CalendarRepo.events(ctx, from, from.plusDays(20), s.calendarIds)
        }
        calendars = cals
        events = evs
        if (s.blockCalendarId == null) cals.firstOrNull { it.writable && it.account.contains("@") }?.let { saveSettings(s.copy(blockCalendarId = it.id)) }
    }

    /** Keeps a task's calendar block in step with the task. */
    private fun syncBlock(taskId: String) {
        val s = data.settings
        val ctx = getApplication<Application>()
        if (!s.calendarOn || !CalendarRepo.canWrite(ctx)) return
        val t = task(taskId) ?: return
        val want = t.blockInCalendar && t.planned != null && t.startMin != null && s.blockCalendarId != null
        if (!want && t.calendarEventId == null) return
        viewModelScope.launch {
            val newId = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                if (want) {
                    val zone = java.time.ZoneId.systemDefault()
                    val sm = t.startMin!!
                    val begin = t.planned!!.atTime(sm / 60, sm % 60).atZone(zone).toInstant().toEpochMilli()
                    val end = begin + (t.estimateMin ?: 30) * 60_000L
                    CalendarRepo.upsertBlock(ctx, s.blockCalendarId!!, t.calendarEventId, t.title, begin, end, "Planned in MyOS" + if (t.notes.isNotBlank()) "\n\n" + t.notes else "")
                } else { t.calendarEventId?.let { CalendarRepo.delete(ctx, it) }; null }
            }
            if (newId != t.calendarEventId) update { d -> d.copy(tasks = d.tasks.map { if (it.id == taskId) it.copy(calendarEventId = newId) else it }) }
            refreshCalendarNow()
        }
    }

    // =========================================================================================
    // screen time
    // =========================================================================================

    var screenAccess by mutableStateOf(false); private set

    /** Bumped every time the app comes back to the front, so status cards re-check permissions. */
    var resumeTick by mutableStateOf(0)

    /** Reads the last week of usage stats and saves it, keeping older days. */
    /** Reads screen time. On open it reads the last week; the once-a-minute refresh while the app is open reads today and yesterday. */
    fun refreshScreenTime(days: Int = 7) {
        val ctx = getApplication<Application>()
        screenAccess = se.myos.app.health.ScreenTime.hasAccess(ctx)
        if (!screenAccess || !data.settings.showScreen) return
        viewModelScope.launch {
            val fresh = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try { se.myos.app.health.ScreenTime.read(ctx, days) } catch (e: Exception) { emptyList() }
            }
            if (fresh.isEmpty()) return@launch
            val dates = fresh.map { it.date }.toSet()
            val old = data.screenDays.filter { it.date in dates }.sortedBy { it.date }
            if (old == fresh.sortedBy { it.date }) return@launch   // nothing changed: don't redraw or save
            update { d -> d.copy(screenDays = (d.screenDays.filter { it.date !in dates } + fresh).sortedBy { it.date }.takeLast(400)) }
        }
    }

    private var screenTicker: kotlinx.coroutines.Job? = null

    /** While the app is on screen, refresh screen time every minute. */
    fun startScreenTicker() {
        screenTicker?.cancel()
        screenTicker = viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(60_000)
                refreshScreenTime(2)
            }
        }
    }

    fun stopScreenTicker() { screenTicker?.cancel(); screenTicker = null }

    // =========================================================================================
    // export
    // =========================================================================================

    fun csv(): String = buildString {
        val d = data
        fun q(s: String) = "\"" + s.replace("\"", "'") + "\""
        appendLine("TASKS")
        appendLine("title,area,project,priority,planned,due,estimate_min,done,rollovers,tracked_min")
        d.tasks.forEach { t ->
            appendLine(listOf(q(t.title), q(area(t.areaId)?.name ?: ""), q(project(t.projectId)?.name ?: ""), t.priority.label,
                t.planned ?: "", t.due ?: "", t.estimateMin ?: "", t.done, t.rollovers, t.trackedSec / 60).joinToString(","))
        }
        appendLine(); appendLine("PROJECTS")
        d.projects.forEach { appendLine(listOf(q(it.name), it.status.label, it.deadline ?: "", q(it.doneWhen)).joinToString(",")) }
        appendLine(); appendLine("GOALS")
        d.goals.forEach { appendLine(listOf(q(it.title), it.status.label, it.target ?: "", q(it.success)).joinToString(",")) }
        appendLine(); appendLine("HABIT LOG")
        d.habitLogs.forEach { l -> appendLine(listOf(q(d.habits.firstOrNull { it.id == l.habitId }?.name ?: ""), l.date, l.minimumOnly).joinToString(",")) }
        appendLine(); appendLine("WEIGH-INS")
        appendLine("date,weight_kg,body_fat_pct,muscle_kg,waist_cm")
        d.weighIns.forEach { appendLine(listOf(it.date, it.weight ?: "", it.bodyFat ?: "", it.muscle ?: "", it.waist ?: "").joinToString(",")) }
        appendLine(); appendLine("SLEEP")
        d.sleep.forEach { n -> appendLine(listOf(n.date, Scores.sleepHours(n) ?: "", Scores.sleepScore(n, d.sleepTarget, d.sleep) ?: "").joinToString(",")) }
        appendLine(); appendLine("RUNS")
        d.runs.forEach { appendLine(listOf(it.date, it.km, it.seconds).joinToString(",")) }
        appendLine(); appendLine("FOOD")
        appendLine("date,meal,food,grams,kcal,protein_g,carbs_g,fat_g")
        d.foodLog.sortedBy { it.date }.forEach { e -> appendLine(listOf(e.date, e.meal.label, q(e.name), e.grams.toInt(), e.kcal.toInt(), e.protein.toInt(), e.carbs.toInt(), e.fat.toInt()).joinToString(",")) }
        appendLine(); appendLine("LEARNING")
        d.learning.forEach { appendLine(listOf(it.date, q(it.topic), q(it.subject), it.minutes, it.focus, q(it.learned), q(it.next)).joinToString(",")) }
        appendLine(); appendLine("NOTES")
        d.notes.forEach { appendLine(listOf(q(it.title), it.kind.label, q(it.body), it.url).joinToString(",")) }
    }

    override fun onCleared() {
        io.close()
        super.onCleared()
    }
}
