package se.myos.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Saves everything (except training, which has its own file) as one JSON file in private storage.
 * A broken file is never silently overwritten: it is renamed first so data can be recovered.
 */
class Storage(private val file: File) {

    fun load(): AppData? = synchronized(LOCK) {
        if (!file.exists()) return null
        return try {
            fromJson(JSONObject(file.readText()))
        } catch (e: Exception) {
            file.renameTo(File(file.parentFile, file.name + ".broken-" + System.currentTimeMillis()))
            null
        }
    }

    fun save(data: AppData): Unit = synchronized(LOCK) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(toJson(data).toString())
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }

    companion object {
        /** The app and the background sync share one file, so they share one lock. */
        private val LOCK = Any()
        fun of(dir: File) = Storage(File(dir, "myos.json"))
    }
}

// ---------------------------------------------------------------------------------------------
// helpers
// ---------------------------------------------------------------------------------------------

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

private fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it, null) }

private fun JSONObject.num(k: String): Double? = if (has(k) && !isNull(k)) optDouble(k).takeUnless { it.isNaN() } else null
private fun JSONObject.int(k: String): Int? = if (has(k) && !isNull(k)) optInt(k) else null
private fun JSONObject.str(k: String): String? = if (has(k) && !isNull(k)) optString(k) else null
private fun JSONObject.date(k: String): LocalDate? = str(k)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
private fun JSONObject.text(k: String): String = optString(k, "")
private inline fun <reified E : Enum<E>> JSONObject.enum(k: String, def: E): E =
    enumValues<E>().firstOrNull { it.name == optString(k) } ?: def

private fun <T> list(items: List<T>, f: (T) -> JSONObject) = JSONArray().apply { items.forEach { put(f(it)) } }

private fun JSONObject.p(k: String, v: Any?): JSONObject {
    when (v) {
        null -> {}
        is LocalDate -> put(k, v.toString())
        is Enum<*> -> put(k, v.name)
        else -> put(k, v)
    }
    return this
}

// ---------------------------------------------------------------------------------------------
// to JSON
// ---------------------------------------------------------------------------------------------

private fun ritualJ(r: Ritual) = JSONObject().p("on", r.enabled).p("min", r.minuteOfDay)
private fun milestoneJ(m: Milestone) = JSONObject().p("id", m.id).p("t", m.title).p("d", m.date).p("done", m.done)

internal fun toJson(d: AppData): JSONObject = JSONObject().apply {
    p("version", 2)
    val s = d.settings
    put("settings", JSONObject()
        .p("name", s.name).p("onboarded", s.onboarded)
        .p("planning", ritualJ(s.planning)).p("shutdown", ritualJ(s.shutdown))
        .p("reviewDay", s.reviewDay).p("review", ritualJ(s.review))
        .p("planWeekdays", s.planningWeekdaysOnly).p("buffer", s.bufferDays).p("workHours", s.workHours)
        .p("focusMin", s.focusMinutes).p("haptics", s.haptics)
        .p("showBody", s.showBody).p("showSleep", s.showSleep).p("showTraining", s.showTraining).p("showRunning", s.showRunning)
        .p("showScreen", s.showScreen).p("showFood", s.showFood).p("showHabits", s.showHabits).p("habitsV2", true).p("bridgesOff", JSONArray(s.dismissedBridges.toList())).p("autoNut", s.autoNutrition)
        .p("morning", ritualJ(s.morning)).p("night", ritualJ(s.night)).p("nag", s.nag)
        .p("schedule", JSONObject().also { o -> s.schedule.forEach { (k, v) -> o.put(k.name, JSONObject().p("train", v.train).p("routine", v.routineId).p("run", v.run)) } }).p("screenLimit", s.screenLimitMin).p("calOn", s.calendarOn)
        .p("calIds", JSONArray(s.calendarIds.toList())).p("blockCal", s.blockCalendarId).p("blockDefault", s.blockByDefault))
    put("areas", list(d.areas) { JSONObject().p("id", it.id).p("name", it.name).p("color", it.color).p("archived", it.archived) })
    put("tasks", list(d.tasks) { t ->
        JSONObject().p("id", t.id).p("title", t.title).p("notes", t.notes).p("area", t.areaId).p("project", t.projectId)
            .p("priority", t.priority).p("due", t.due).p("dueMin", t.dueMin).p("planned", t.planned).p("startMin", t.startMin)
            .p("est", t.estimateMin).p("repeat", t.repeat).p("remind", t.remindMin).p("done", t.done).p("doneAt", t.doneAt)
            .p("created", t.createdAt).p("roll", t.rollovers).p("tracked", t.trackedSec).p("archived", t.archived)
            .p("block", t.blockInCalendar).p("calEvent", t.calendarEventId)
            .p("subs", list(t.subtasks) { JSONObject().p("id", it.id).p("t", it.title).p("done", it.done) })
    })
    put("projects", list(d.projects) { pr ->
        JSONObject().p("id", pr.id).p("name", pr.name).p("area", pr.areaId).p("goal", pr.goalId).p("type", pr.type)
            .p("status", pr.status).p("priority", pr.priority).p("start", pr.start).p("deadline", pr.deadline)
            .p("deadlineMin", pr.deadlineMin).p("doneWhen", pr.doneWhen).p("notes", pr.notes).p("next", pr.nextTaskId)
            .p("created", pr.createdAt).p("milestones", list(pr.milestones, ::milestoneJ))
    })
    put("goals", list(d.goals) { g ->
        JSONObject().p("id", g.id).p("title", g.title).p("area", g.areaId).p("why", g.why).p("success", g.success)
            .p("horizon", g.horizon).p("target", g.target).p("status", g.status).p("measure", g.measure)
            .p("startV", g.startValue).p("targetV", g.targetValue).p("unit", g.unit).p("health", g.healthMetric)
            .p("created", g.createdAt).p("milestones", list(g.milestones, ::milestoneJ))
            .p("entries", list(g.entries) { JSONObject().p("d", it.date).p("v", it.value) })
    })
    put("habits", list(d.habits) { h ->
        JSONObject().p("id", h.id).p("name", h.name).p("area", h.areaId).p("goal", h.goalId).p("schedule", h.schedule)
            .p("perWeek", h.perWeek).p("minimum", h.minimum).p("notes", h.notes).p("auto", h.auto).p("active", h.active)
            .p("created", h.createdAt)
    })
    put("habitLogs", list(d.habitLogs) { JSONObject().p("h", it.habitId).p("d", it.date).p("min", it.minimumOnly) })
    put("days", list(d.days) { x ->
        JSONObject().p("d", x.date).p("planned", x.planned).p("committed", JSONArray(x.committed)).p("shutdown", x.shutdown)
            .p("energy", x.energy).p("mood", x.mood).p("highlight", x.highlight).p("note", x.note)
            .p("checked", JSONArray(x.checked)).p("reviewed", x.reviewed)
    })
    put("notes", list(d.notes) { n ->
        JSONObject().p("id", n.id).p("title", n.title).p("body", n.body).p("kind", n.kind).p("area", n.areaId).p("url", n.url)
            .p("inbox", n.inbox).p("archived", n.archived).p("task", n.taskId).p("created", n.createdAt)
    })
    put("learning", list(d.learning) { l ->
        JSONObject().p("id", l.id).p("d", l.date).p("topic", l.topic).p("subject", l.subject).p("min", l.minutes)
            .p("focus", l.focus).p("method", l.method).p("learned", l.learned).p("next", l.next)
    })
    put("focus", list(d.focus) { f -> JSONObject().p("id", f.id).p("task", f.taskId).p("start", f.start).p("sec", f.seconds).p("done", f.completed) })
    put("reviews", list(d.reviews) { r -> JSONObject().p("week", r.weekStart).p("wins", r.wins).p("hard", r.hard).p("focus", r.focus).p("rating", r.rating) })
    put("weighIns", list(d.weighIns) { w ->
        JSONObject().p("id", w.id).p("date", w.date).p("weight", w.weight).p("bf", w.bodyFat).p("muscle", w.muscle)
            .p("waist", w.waist).p("note", w.note).p("health", w.fromHealth).p("muscleEst", w.muscleEstimated)
    })
    put("sleep", list(d.sleep) { s2 ->
        JSONObject().p("id", s2.id).p("date", s2.date).p("bed", s2.bedMin).p("wake", s2.wakeMin).p("hours", s2.hours).p("health", s2.fromHealth)
    })
    put("runs", list(d.runs) { r ->
        JSONObject().p("id", r.id).p("date", r.date).p("km", r.km).p("sec", r.seconds).p("test", r.test).p("note", r.note).p("healthId", r.healthId)
    })
    d.bodyGoal?.let { g ->
        put("bodyGoal", JSONObject().p("name", g.name).p("start", g.startDate).p("end", g.endDate)
            .p("startW", g.startWeight).p("goalW", g.goalWeight).p("startBf", g.startBodyFat).p("goalBf", g.goalBodyFat)
            .p("muscleFloor", g.muscleFloor).p("mode", g.mode).p("pace", g.pace).p("startM", g.startMuscle).p("goalM", g.goalMuscle).p("aim", g.aim).p("kcal", g.kcal).p("tdays", g.trainingDays)
            .p("checkpoints", list(g.checkpoints) { JSONObject().p("date", it.date).p("w", it.weight).p("bf", it.bodyFat).p("m", it.muscle) }))
    }
    put("sleepTarget", JSONObject().p("hours", d.sleepTarget.hours).p("bed", d.sleepTarget.bedMin).p("wake", d.sleepTarget.wakeMin))
    d.runGoal?.let { r ->
        put("runGoal", JSONObject().p("s5", r.start5k).p("s10", r.start10k).p("g5", r.goal5k).p("g10", r.goal10k)
            .p("start", r.startDate).p("target", r.targetDate).p("perWeek", r.perWeek).p("day", r.day))
    }
    p("lastSync", d.lastSync)
    p("historyImported", d.historyImported)
    p("syncReport", d.syncReport)
    p("healthNews", JSONArray(d.healthNews))
    put("dailyGoals", list(d.dailyGoals) { g -> JSONObject().p("id", g.id).p("t", g.title).p("kind", g.kind).p("on", g.active) })
    put("foods", list(d.foods) { f ->
        JSONObject().p("id", f.id).p("name", f.name).p("brand", f.brand).p("bc", f.barcode)
            .p("kcal", f.kcal).p("p", f.protein).p("c", f.carbs).p("f", f.fat).p("fib", f.fiber)
            .p("sg", f.servingG).p("sn", f.servingName).p("src", f.source).p("sid", f.sourceId)
            .p("fav", f.favorite).p("uses", f.uses).p("last", f.lastUsed)
    })
    put("foodLog", list(d.foodLog) { e ->
        JSONObject().p("id", e.id).p("d", e.date).p("meal", e.meal).p("food", e.foodId).p("name", e.name).p("g", e.grams)
            .p("kcal", e.kcal).p("p", e.protein).p("c", e.carbs).p("f", e.fat).p("at", e.at)
    })
    put("recipes", list(d.recipes) { r ->
        JSONObject().p("id", r.id).p("name", r.name).apply {
            put("items", list(r.items) { i ->
                JSONObject().p("food", i.foodId).p("name", i.name).p("g", i.grams).p("kcal", i.kcal).p("p", i.protein).p("c", i.carbs).p("f", i.fat)
            })
        }
    })
    put("profile", d.profile.let { pr -> JSONObject().p("sex", pr.sex).p("born", pr.birthYear).p("h", pr.heightCm).p("act", pr.activity).p("exp", pr.experience).p("set", pr.set) })
    put("nutrition", JSONObject().p("kcal", d.nutrition.kcal).p("p", d.nutrition.protein).p("c", d.nutrition.carbs).p("f", d.nutrition.fat))
    put("screenDays", list(d.screenDays) { sd ->
        JSONObject().p("d", sd.date).p("min", sd.minutes).p("unlocks", sd.opens)
            .p("apps", list(sd.apps) { JSONObject().p("pkg", it.pkg).p("label", it.label).p("min", it.minutes) })
    })
}

// ---------------------------------------------------------------------------------------------
// from JSON
// ---------------------------------------------------------------------------------------------

private fun ritualF(o: JSONObject?, def: Ritual) = if (o == null) def else Ritual(o.optBoolean("on", def.enabled), o.optInt("min", def.minuteOfDay))
private fun milestoneF(o: JSONObject) = Milestone(o.optString("id", newId()), o.text("t"), o.date("d"), o.optBoolean("done"))

internal fun fromJson(o: JSONObject): AppData {
    val so = o.optJSONObject("settings")
    val def = Settings()
    val settings = if (so == null) def else Settings(
        name = so.text("name"),
        onboarded = so.optBoolean("onboarded", false),
        planning = ritualF(so.optJSONObject("planning"), def.planning),
        shutdown = ritualF(so.optJSONObject("shutdown"), def.shutdown),
        reviewDay = so.enum("reviewDay", DayOfWeek.SUNDAY),
        review = ritualF(so.optJSONObject("review"), def.review),
        planningWeekdaysOnly = so.optBoolean("planWeekdays", true),
        bufferDays = so.optInt("buffer", 0),
        workHours = so.optDouble("workHours", 6.0),
        focusMinutes = so.optInt("focusMin", 25),
        haptics = so.optBoolean("haptics", true),
        showBody = so.optBoolean("showBody", true),
        showSleep = so.optBoolean("showSleep", true),
        showTraining = so.optBoolean("showTraining", true),
        showRunning = so.optBoolean("showRunning", true),
        showScreen = so.optBoolean("showScreen", true),
        showFood = so.optBoolean("showFood", true),
        showHabits = if (so.has("habitsV2")) so.optBoolean("showHabits", true) else true,
        dismissedBridges = so.optJSONArray("bridgesOff")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet(),
        autoNutrition = so.optBoolean("autoNut", true),
        morning = ritualF(so.optJSONObject("morning"), def.morning),
        night = ritualF(so.optJSONObject("night"), def.night),
        nag = so.optBoolean("nag", true),
        schedule = so.optJSONObject("schedule")?.let { o ->
            DayOfWeek.values().mapNotNull { dw -> o.optJSONObject(dw.name)?.let { x -> dw to DayPlan(x.optBoolean("train"), x.str("routine"), x.optBoolean("run")) } }.toMap()
        } ?: emptyMap(),
        screenLimitMin = so.optInt("screenLimit", 180),
        calendarOn = so.optBoolean("calOn", false),
        calendarIds = so.optJSONArray("calIds")?.let { a -> (0 until a.length()).map { a.optLong(it) }.toSet() } ?: emptySet(),
        blockCalendarId = if (so.has("blockCal")) so.optLong("blockCal") else null,
        blockByDefault = so.optBoolean("blockDefault", true),
    )
    return AppData(
        settings = settings,
        areas = o.optJSONArray("areas").objects().map { Area(it.optString("id", newId()), it.text("name"), it.optLong("color"), it.optBoolean("archived")) },
        tasks = o.optJSONArray("tasks").objects().map { t ->
            Task(
                id = t.optString("id", newId()), title = t.text("title"), notes = t.text("notes"),
                areaId = t.str("area"), projectId = t.str("project"), priority = t.enum("priority", Priority.NONE),
                due = t.date("due"), dueMin = t.int("dueMin"), planned = t.date("planned"), startMin = t.int("startMin"),
                estimateMin = t.int("est"), repeat = t.enum("repeat", Repeat.NONE), remindMin = t.int("remind"),
                done = t.optBoolean("done"), doneAt = if (t.has("doneAt")) t.optLong("doneAt") else null,
                createdAt = t.optLong("created", System.currentTimeMillis()), rollovers = t.optInt("roll"),
                trackedSec = t.optInt("tracked"), archived = t.optBoolean("archived"),
                blockInCalendar = t.optBoolean("block"), calendarEventId = if (t.has("calEvent")) t.optLong("calEvent") else null,
                subtasks = t.optJSONArray("subs").objects().map { Subtask(it.optString("id", newId()), it.text("t"), it.optBoolean("done")) },
            )
        },
        projects = o.optJSONArray("projects").objects().map { p ->
            Project(
                id = p.optString("id", newId()), name = p.text("name"), areaId = p.str("area"), goalId = p.str("goal"),
                type = p.text("type"), status = p.enum("status", ProjectStatus.ACTIVE), priority = p.enum("priority", Priority.MEDIUM),
                start = p.date("start"), deadline = p.date("deadline"), deadlineMin = p.int("deadlineMin"),
                doneWhen = p.text("doneWhen"), notes = p.text("notes"), nextTaskId = p.str("next"),
                createdAt = p.optLong("created", System.currentTimeMillis()),
                milestones = p.optJSONArray("milestones").objects().map(::milestoneF),
            )
        },
        goals = o.optJSONArray("goals").objects().map { g ->
            Goal(
                id = g.optString("id", newId()), title = g.text("title"), areaId = g.str("area"), why = g.text("why"),
                success = g.text("success"), horizon = g.enum("horizon", Horizon.YEAR), target = g.date("target"),
                status = g.enum("status", GoalStatus.IN_PROGRESS), measure = g.enum("measure", MeasureKind.MILESTONES),
                startValue = g.num("startV"), targetValue = g.num("targetV"), unit = g.text("unit"),
                healthMetric = g.str("health")?.let { n -> HealthMetric.values().firstOrNull { it.name == n } },
                createdAt = g.optLong("created", System.currentTimeMillis()),
                milestones = g.optJSONArray("milestones").objects().map(::milestoneF),
                entries = g.optJSONArray("entries").objects().mapNotNull { e -> e.date("d")?.let { MetricEntry(it, e.optDouble("v")) } },
            )
        },
        habits = o.optJSONArray("habits").objects().map { h ->
            Habit(
                id = h.optString("id", newId()), name = h.text("name"), areaId = h.str("area"), goalId = h.str("goal"),
                schedule = h.enum("schedule", HabitSchedule.DAILY), perWeek = h.optInt("perWeek", 7),
                minimum = h.text("minimum"), notes = h.text("notes"), auto = h.enum("auto", HabitAuto.NONE),
                active = h.optBoolean("active", true), createdAt = h.optLong("created", System.currentTimeMillis()),
            )
        },
        habitLogs = o.optJSONArray("habitLogs").objects().mapNotNull { l -> l.date("d")?.let { HabitLog(l.text("h"), it, l.optBoolean("min")) } },
        days = o.optJSONArray("days").objects().mapNotNull { x ->
            x.date("d")?.let {
                DayLog(it, x.optBoolean("planned"), x.optJSONArray("committed").strings(), x.optBoolean("shutdown"),
                    x.optInt("energy"), x.optInt("mood"), x.text("highlight"), x.text("note"),
                    x.optJSONArray("checked").strings(), x.optBoolean("reviewed"))
            }
        },
        notes = o.optJSONArray("notes").objects().map { n ->
            Note(n.optString("id", newId()), n.text("title"), n.text("body"), n.enum("kind", NoteKind.IDEA), n.str("area"),
                n.text("url"), n.optBoolean("inbox", true), n.optBoolean("archived"), n.str("task"), n.optLong("created", System.currentTimeMillis()))
        },
        learning = o.optJSONArray("learning").objects().mapNotNull { l ->
            l.date("d")?.let {
                LearningSession(l.optString("id", newId()), it, l.text("topic"), l.text("subject"), l.optInt("min"),
                    l.optInt("focus"), l.text("method"), l.text("learned"), l.text("next"))
            }
        },
        focus = o.optJSONArray("focus").objects().map { f ->
            FocusSession(f.optString("id", newId()), f.str("task"), f.optLong("start"), f.optInt("sec"), f.optBoolean("done"))
        },
        reviews = o.optJSONArray("reviews").objects().mapNotNull { r ->
            r.date("week")?.let { Review(it, r.text("wins"), r.text("hard"), r.text("focus"), r.optInt("rating")) }
        },
        weighIns = o.optJSONArray("weighIns").objects().mapNotNull { w ->
            w.date("date")?.let {
                WeighIn(w.optString("id", newId()), it, w.num("weight"), w.num("bf"), w.num("muscle"), w.num("waist"),
                    w.text("note"), w.optBoolean("health"), w.optBoolean("muscleEst"))
            }
        },
        sleep = o.optJSONArray("sleep").objects().mapNotNull { s ->
            s.date("date")?.let { SleepNight(s.optString("id", newId()), it, s.int("bed"), s.int("wake"), s.num("hours"), s.optBoolean("health")) }
        },
        runs = o.optJSONArray("runs").objects().mapNotNull { r ->
            r.date("date")?.let { Run(r.optString("id", newId()), it, r.optDouble("km"), r.optInt("sec"), r.optBoolean("test"), r.text("note"), r.str("healthId")) }
        },
        bodyGoal = o.optJSONObject("bodyGoal")?.let { g ->
            runCatching {
                BodyGoal(g.text("name"), LocalDate.parse(g.getString("start")), LocalDate.parse(g.getString("end")),
                    g.getDouble("startW"), g.getDouble("goalW"), g.getDouble("startBf"), g.getDouble("goalBf"),
                    g.optDouble("muscleFloor", 0.0),
                    g.optJSONArray("checkpoints").objects().mapNotNull { c -> c.date("date")?.let { Checkpoint(it, c.getDouble("w"), c.num("bf"), c.num("m")) } },
                    g.enum("mode", BodyMode.COMPOSITION), g.enum("pace", Pace.REALISTIC), g.num("startM"), g.num("goalM"),
                    g.str("aim")?.let { a -> Aim.values().firstOrNull { it.name == a } }, g.int("kcal"), g.optInt("tdays", 0))
            }.getOrNull()
        },
        sleepTarget = o.optJSONObject("sleepTarget")?.let { SleepTarget(it.optDouble("hours", 8.0), it.optInt("bed", 0), it.optInt("wake", 480)) } ?: SleepTarget(),
        runGoal = o.optJSONObject("runGoal")?.let { r ->
            RunGoal(r.optInt("s5"), r.optInt("s10"), r.optInt("g5"), r.optInt("g10"),
                r.date("start") ?: LocalDate.now(), r.date("target") ?: LocalDate.now().plusMonths(6),
                r.optInt("perWeek", 1), r.enum("day", DayOfWeek.SATURDAY))
        },
        lastSync = o.optLong("lastSync", 0L),
        historyImported = o.optBoolean("historyImported", false),
        syncReport = o.text("syncReport"),
        healthNews = o.optJSONArray("healthNews")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
        dailyGoals = o.optJSONArray("dailyGoals").objects().map { g -> DailyGoal(g.optString("id", newId()), g.text("t"), g.enum("kind", DailyKind.CUSTOM), g.optBoolean("on", true)) },
        foods = o.optJSONArray("foods").objects().map { f ->
            Food(f.optString("id", newId()), f.text("name"), f.text("brand"), f.str("bc"),
                f.optDouble("kcal", 0.0), f.optDouble("p", 0.0), f.optDouble("c", 0.0), f.optDouble("f", 0.0), f.num("fib"),
                f.num("sg"), f.str("sn"), f.enum("src", FoodSource.CUSTOM), f.str("sid"),
                f.optBoolean("fav"), f.optInt("uses"), f.optLong("last"))
        },
        foodLog = o.optJSONArray("foodLog").objects().mapNotNull { e ->
            e.date("d")?.let { FoodEntry(e.optString("id", newId()), it, e.enum("meal", Meal.SNACK), e.str("food"), e.text("name"),
                e.optDouble("g", 0.0), e.optDouble("kcal", 0.0), e.optDouble("p", 0.0), e.optDouble("c", 0.0), e.optDouble("f", 0.0), e.optLong("at")) }
        },
        recipes = o.optJSONArray("recipes").objects().map { r ->
            Recipe(r.optString("id", newId()), r.text("name"), r.optJSONArray("items").objects().map { i ->
                RecipeItem(i.str("food"), i.text("name"), i.optDouble("g", 0.0), i.optDouble("kcal", 0.0), i.optDouble("p", 0.0), i.optDouble("c", 0.0), i.optDouble("f", 0.0))
            })
        },
        profile = o.optJSONObject("profile")?.let { pr ->
            Profile(pr.enum("sex", Sex.MALE), pr.optInt("born", 2004), pr.optDouble("h", 178.0), pr.enum("act", Activity.LIGHT), pr.enum("exp", Experience.INTERMEDIATE), pr.optBoolean("set"))
        } ?: Profile(),
        nutrition = o.optJSONObject("nutrition")?.let { n -> NutritionTarget(n.optInt("kcal", 2100), n.optInt("p", 155), n.int("c"), n.int("f")) } ?: NutritionTarget(),
        screenDays = o.optJSONArray("screenDays").objects().mapNotNull { x ->
            x.date("d")?.let { ScreenDay(it, x.optInt("min"), x.optInt("unlocks"),
                x.optJSONArray("apps").objects().map { a -> AppUse(a.text("pkg"), a.text("label"), a.optInt("min")) }) }
        },
    )
}
