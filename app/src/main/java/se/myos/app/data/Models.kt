package se.myos.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

// =============================================================================================
// Areas: the colour-coded parts of life everything else is tagged with (#university, #fitness…)
// =============================================================================================

data class Area(
    val id: String = newId(),
    val name: String,
    /** ARGB colour. */
    val color: Long,
    val archived: Boolean = false,
)

// =============================================================================================
// Tasks
// =============================================================================================

enum class Priority(val label: String, val rank: Int) { NONE("None", 0), LOW("Low", 1), MEDIUM("Medium", 2), HIGH("High", 3), URGENT("Urgent", 4) }

enum class Repeat(val label: String) { NONE("Doesn't repeat"), DAILY("Every day"), WEEKDAYS("Weekdays"), WEEKLY("Every week"), BIWEEKLY("Every 2 weeks"), MONTHLY("Every month") }

data class Subtask(val id: String = newId(), val title: String, val done: Boolean = false)

data class Task(
    val id: String = newId(),
    val title: String,
    val notes: String = "",
    val areaId: String? = null,
    val projectId: String? = null,
    val priority: Priority = Priority.NONE,
    /** The real deadline. */
    val due: LocalDate? = null,
    /** Optional time of the deadline, minutes after midnight. */
    val dueMin: Int? = null,
    /** The day you plan to work on it (Sunsama-style "planned for"). */
    val planned: LocalDate? = null,
    /** Optional start time on the planned day, minutes after midnight (time-blocking). */
    val startMin: Int? = null,
    val estimateMin: Int? = null,
    val subtasks: List<Subtask> = emptyList(),
    val repeat: Repeat = Repeat.NONE,
    /** Minutes before the start (or 09:00 on the day) to remind; null = no reminder. */
    val remindMin: Int? = null,
    val done: Boolean = false,
    val doneAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** How many times it was planned for a day and pushed to a later one. The accountability counter. */
    val rollovers: Int = 0,
    /** Seconds spent in focus sessions on it. */
    val trackedSec: Int = 0,
    val archived: Boolean = false,
    /** Put this task in the calendar as a time block (needs a planned day and a start time). */
    val blockInCalendar: Boolean = false,
    /** The calendar event written for the block. */
    val calendarEventId: Long? = null,
) {
    /** The date that drives "when" for this task: the planned day, else the deadline. */
    val whenDate: LocalDate? get() = planned ?: due
}

// =============================================================================================
// Projects
// =============================================================================================

enum class ProjectStatus(val label: String) { PLANNING("Planning"), ACTIVE("Active"), PAUSED("Paused"), DONE("Done"), DROPPED("Dropped") }

data class Milestone(val id: String = newId(), val title: String, val date: LocalDate? = null, val done: Boolean = false)

data class Project(
    val id: String = newId(),
    val name: String,
    val areaId: String? = null,
    val goalId: String? = null,
    /** Free label: Assignment, Game, Build, Admin… */
    val type: String = "",
    val status: ProjectStatus = ProjectStatus.ACTIVE,
    val priority: Priority = Priority.MEDIUM,
    val start: LocalDate? = null,
    val deadline: LocalDate? = null,
    val deadlineMin: Int? = null,
    /** What "finished" looks like. */
    val doneWhen: String = "",
    val notes: String = "",
    val milestones: List<Milestone> = emptyList(),
    /** Task id of the one next physical action. */
    val nextTaskId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

// =============================================================================================
// Goals
// =============================================================================================

enum class Horizon(val label: String) { MONTH("This month"), QUARTER("This quarter"), SEMESTER("This semester"), YEAR("This year"), LONG("Long term") }

enum class GoalStatus(val label: String) { NOT_STARTED("Not started"), IN_PROGRESS("In progress"), ON_TRACK("On track"), AT_RISK("At risk"), ACHIEVED("Achieved"), DROPPED("Dropped") }

/** How a goal's progress is measured. */
enum class MeasureKind(val label: String) {
    MILESTONES("Milestones"),
    NUMBER("A number"),
    /** Progress comes from linked projects and habits. */
    LINKED("Projects & habits"),
    /** Progress comes from data the app tracks itself: weigh-ins, runs, sleep, screen time. */
    HEALTH("Tracked automatically"),
}

enum class HealthMetric(val label: String, val unit: String, val lowerIsBetter: Boolean) {
    WEIGHT("Body weight", "kg", true),
    BODY_FAT("Body fat", "%", true),
    MUSCLE("Muscle mass", "kg", false),
    RUN_5K("5k time", "min", true),
    RUN_10K("10k time", "min", true),
    SLEEP_SCORE("Sleep score (7-night)", "", false),
    SCREEN_TIME("Screen time (7-day average)", "h", true),
}

data class MetricEntry(val date: LocalDate, val value: Double)

data class Goal(
    val id: String = newId(),
    val title: String,
    val areaId: String? = null,
    val why: String = "",
    /** Plain-words definition of success. */
    val success: String = "",
    val horizon: Horizon = Horizon.YEAR,
    val target: LocalDate? = null,
    val status: GoalStatus = GoalStatus.IN_PROGRESS,
    val measure: MeasureKind = MeasureKind.MILESTONES,
    val milestones: List<Milestone> = emptyList(),
    /** For NUMBER and HEALTH. */
    val startValue: Double? = null,
    val targetValue: Double? = null,
    val unit: String = "",
    val entries: List<MetricEntry> = emptyList(),
    val healthMetric: HealthMetric? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

// =============================================================================================
// Habits
// =============================================================================================

enum class HabitSchedule(val label: String) { DAILY("Every day"), WEEKDAYS("Weekdays"), TIMES_PER_WEEK("Times per week") }

/** Where a habit can tick itself off automatically. */
enum class HabitAuto(val label: String) { NONE("Manual"), WORKOUT("Any workout logged"), RUN("Any run logged"), LEARNING("Learning session logged"), FOCUS("Focus session done"), SCREEN_UNDER_LIMIT("Screen time under limit") }

data class Habit(
    val id: String = newId(),
    val name: String,
    val areaId: String? = null,
    val goalId: String? = null,
    val schedule: HabitSchedule = HabitSchedule.DAILY,
    val perWeek: Int = 7,
    /** The small version for busy days. Doing it still counts. */
    val minimum: String = "",
    val notes: String = "",
    val auto: HabitAuto = HabitAuto.NONE,
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

data class HabitLog(val habitId: String, val date: LocalDate, val minimumOnly: Boolean = false)

// =============================================================================================
// Daily rituals, journal, notes, learning, focus
// =============================================================================================

/** One record per day: the plan you committed to and how the day went. */
data class DayLog(
    val date: LocalDate,
    val planned: Boolean = false,
    /** Task ids committed to in daily planning. */
    val committed: List<String> = emptyList(),
    val shutdown: Boolean = false,
    /** 1-5, 0 = not set. */
    val energy: Int = 0,
    val mood: Int = 0,
    val highlight: String = "",
    val note: String = "",
    /** Custom daily goals ticked off that day. */
    val checked: List<String> = emptyList(),
    /** Daily review done (the night reminder stops). */
    val reviewed: Boolean = false,
)

enum class NoteKind(val label: String) { IDEA("Idea"), REFERENCE("Reference"), DECISION("Decision"), RESOURCE("Resource"), REFLECTION("Reflection") }

data class Note(
    val id: String = newId(),
    val title: String,
    val body: String = "",
    val kind: NoteKind = NoteKind.IDEA,
    val areaId: String? = null,
    val url: String = "",
    val inbox: Boolean = true,
    val archived: Boolean = false,
    val taskId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

data class LearningSession(
    val id: String = newId(),
    val date: LocalDate,
    val topic: String,
    val subject: String = "",
    val minutes: Int = 0,
    /** 1-5. */
    val focus: Int = 0,
    val method: String = "",
    val learned: String = "",
    val next: String = "",
)

data class FocusSession(
    val id: String = newId(),
    val taskId: String?,
    val start: Long,
    val seconds: Int,
    /** Finished the planned length instead of giving up early. */
    val completed: Boolean,
)

// =============================================================================================
// Health
// =============================================================================================

data class WeighIn(
    val id: String = newId(),
    val date: LocalDate,
    val weight: Double? = null,
    val bodyFat: Double? = null,
    val muscle: Double? = null,
    val waist: Double? = null,
    val note: String = "",
    val fromHealth: Boolean = false,
    /** Muscle wasn't measured: worked out from weight and body fat, calibrated to your own watch readings. */
    val muscleEstimated: Boolean = false,
) {
    val fatMass: Double? get() = if (weight != null && bodyFat != null) weight * bodyFat / 100.0 else null
    val leanMass: Double? get() = fatMass?.let { weight!! - it }
}

data class SleepNight(
    val id: String = newId(),
    val date: LocalDate,
    val bedMin: Int? = null,
    val wakeMin: Int? = null,
    val hours: Double? = null,
    val fromHealth: Boolean = false,
)

data class Run(
    val id: String = newId(),
    val date: LocalDate,
    val km: Double,
    val seconds: Int,
    val test: Boolean = false,
    val note: String = "",
    val healthId: String? = null,
)

data class Checkpoint(val date: LocalDate, val weight: Double, val bodyFat: Double? = null, val muscle: Double? = null)

/** How a body goal is set: from body-fat and muscle targets (weight follows), or weight alone. */
enum class BodyMode(val label: String) { COMPOSITION("Body fat & muscle"), WEIGHT("Weight only") }

/** How hard the plan pushes. Decides the weekly rate and so the deadline. */
enum class Pace(val label: String, val blurb: String) {
    REALISTIC("Realistic", "Steady and easy to keep up"),
    OPTIMISTIC("Optimistic", "Faster, needs everything to go right"),
}

/** What the phase is for. Recomp = lose fat and build muscle at once, at about maintenance calories. */
enum class Aim(val label: String, val blurb: String) {
    CUT("Lose fat", "Calorie deficit, keep the muscle"),
    BULK("Build muscle", "Small surplus, add muscle"),
    RECOMP("Recomp", "Both at once, near maintenance"),
    MAINTAIN("Maintain", "Hold your weight"),
}

enum class Sex(val label: String) { MALE("Male"), FEMALE("Female") }

/** Daily movement outside workouts (multiplier on resting burn). Workouts and runs are added separately. */
enum class Activity(val label: String, val blurb: String, val factor: Double) {
    SEDENTARY("Mostly sitting", "Desk, under ~5,000 steps", 1.2),
    LIGHT("Light", "~5,000-8,000 steps", 1.35),
    ACTIVE("Active", "~8,000-12,000 steps", 1.5),
    VERY_ACTIVE("Very active", "12,000+ steps or a physical job", 1.65),
}

/** Training age. Decides how fast muscle can realistically be built, and whether a recomp makes sense. */
enum class Experience(val label: String, val blurb: String) {
    BEGINNER("Beginner", "Under a year of steady lifting, or coming back after a long break"),
    INTERMEDIATE("Intermediate", "1-3 years of steady lifting"),
    ADVANCED("Advanced", "3+ years, progress is slow"),
}

/** The numbers the calorie calculator needs. */
data class Profile(
    val sex: Sex = Sex.MALE,
    val birthYear: Int = 2004,
    val heightCm: Double = 178.0,
    val activity: Activity = Activity.LIGHT,
    val experience: Experience = Experience.INTERMEDIATE,
    /** False until the user has filled it in. */
    val set: Boolean = false,
) {
    val age: Int get() = (LocalDate.now().year - birthYear).coerceIn(14, 90)
}

/** The current body phase: a cut, a bulk or maintenance. Goal weight, deadline and checkpoints are planned by the app. */
data class BodyGoal(
    val name: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val startWeight: Double,
    val goalWeight: Double,
    val startBodyFat: Double,
    val goalBodyFat: Double,
    /** Cut: watch muscle to hold on to. */
    val muscleFloor: Double,
    val checkpoints: List<Checkpoint> = emptyList(),
    val mode: BodyMode = BodyMode.COMPOSITION,
    val pace: Pace = Pace.REALISTIC,
    val startMuscle: Double? = null,
    /** Bulk: watch muscle to reach. */
    val goalMuscle: Double? = null,
    val aim: Aim? = null,
    /** Fixed daily calories for a cut (training more then speeds it up). Null = follows the plan (bulk, recomp). */
    val kcal: Int? = null,
    /** Training days a week the plan was made with. */
    val trainingDays: Int = 0,
)

data class SleepTarget(val hours: Double = 8.0, val bedMin: Int = 0, val wakeMin: Int = 8 * 60)

/** Running goal. The month-by-month plan is generated from it. */
data class RunGoal(
    val start5k: Int = 30 * 60,
    val start10k: Int = 65 * 60,
    val goal5k: Int = 25 * 60,
    val goal10k: Int = 55 * 60,
    val startDate: LocalDate = LocalDate.now(),
    val targetDate: LocalDate = LocalDate.now().plusMonths(6),
    val perWeek: Int = 1,
    val day: DayOfWeek = DayOfWeek.SATURDAY,
)

// =============================================================================================
// Screen time
// =============================================================================================

data class AppUse(val pkg: String, val label: String, val minutes: Int)

/** One day of phone use, from Android's usage stats. */
data class ScreenDay(val date: LocalDate, val minutes: Int, val opens: Int, val apps: List<AppUse>)

// =============================================================================================
// Settings & reviews
// =============================================================================================

data class Ritual(val enabled: Boolean, val minuteOfDay: Int)

/** What a weekday holds: a workout (which routine) and/or a run. */
data class DayPlan(val train: Boolean = false, val routineId: String? = null, val run: Boolean = false)

/** The things to do each day. Most tick themselves off from what you log. */
enum class DailyKind(val label: String) {
    WEIGH("Weigh in"), TRAIN("Train"), RUN("Run"), SCREEN("Stay under screen limit"), BEDTIME("In bed on time"),
    KCAL("Calories on target"), PROTEIN("Protein target"), CUSTOM("Custom"),
}

data class DailyGoal(val id: String = newId(), val title: String, val kind: DailyKind = DailyKind.CUSTOM, val active: Boolean = true)

data class Settings(
    val name: String = "",
    val onboarded: Boolean = false,
    val planning: Ritual = Ritual(true, 8 * 60 + 30),
    val shutdown: Ritual = Ritual(true, 21 * 60),
    val reviewDay: DayOfWeek = DayOfWeek.SUNDAY,
    val review: Ritual = Ritual(true, 18 * 60),
    /** Planning days: no planning reminder on the others. */
    val planningWeekdaysOnly: Boolean = true,
    /** Days before a deadline to aim to finish ("working deadline"). */
    val bufferDays: Int = 0,
    /** Hours you want to plan per day; daily planning warns above it. */
    val workHours: Double = 6.0,
    val focusMinutes: Int = 25,
    val haptics: Boolean = true,
    // Which health parts are shown.
    val showBody: Boolean = true,
    val showSleep: Boolean = true,
    val showTraining: Boolean = true,
    val showRunning: Boolean = true,
    val showScreen: Boolean = true,
    val showFood: Boolean = true,
    /** Daily habits (your own small goals to tick). */
    val showHabits: Boolean = true,
    /** "Soft bridge" suggestions you've dismissed, by id, so they don't come back. */
    val dismissedBridges: Set<String> = emptySet(),
    /** Calorie and macro targets are set by the body plan (and update when the training week changes). */
    val autoNutrition: Boolean = true,
    /** Weekly schedule: which days you train and run. */
    val schedule: Map<DayOfWeek, DayPlan> = emptyMap(),
    /** Hard reminders: daily goals in the morning, daily review at night. */
    val morning: Ritual = Ritual(true, 7 * 60 + 30),
    val night: Ritual = Ritual(true, 21 * 60 + 30),
    /** Keep nagging (every 30 min, up to twice) until the review is done. */
    val nag: Boolean = true,
    /** Daily screen-time limit in minutes. */
    val screenLimitMin: Int = 180,
    // calendar
    val calendarOn: Boolean = false,
    /** Calendars shown in MyOS; empty = all. */
    val calendarIds: Set<Long> = emptySet(),
    /** Where time-blocked tasks are written. */
    val blockCalendarId: Long? = null,
    /** New tasks with a start time get a calendar block by default. */
    val blockByDefault: Boolean = true,
)

data class Review(
    val weekStart: LocalDate,
    val wins: String = "",
    val hard: String = "",
    val focus: String = "",
    val rating: Int = 0,
)

data class AppData(
    val settings: Settings = Settings(),
    val areas: List<Area> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val projects: List<Project> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val habitLogs: List<HabitLog> = emptyList(),
    val days: List<DayLog> = emptyList(),
    val notes: List<Note> = emptyList(),
    val learning: List<LearningSession> = emptyList(),
    val focus: List<FocusSession> = emptyList(),
    val reviews: List<Review> = emptyList(),
    // health
    val weighIns: List<WeighIn> = emptyList(),
    val sleep: List<SleepNight> = emptyList(),
    val runs: List<Run> = emptyList(),
    val bodyGoal: BodyGoal? = null,
    val sleepTarget: SleepTarget = SleepTarget(),
    val runGoal: RunGoal? = null,
    val lastSync: Long = 0L,
    val historyImported: Boolean = false,
    /** What the last Health Connect sync read and changed, in plain words. */
    val syncReport: String = "",
    /** New automatic measurements since you last looked ("Weigh-in today: 82.4 kg · 18.2% fat"). Cleared when dismissed. */
    val healthNews: List<String> = emptyList(),
    // screen time
    val screenDays: List<ScreenDay> = emptyList(),
    val dailyGoals: List<DailyGoal> = emptyList(),
    // food
    val foods: List<Food> = emptyList(),
    val foodLog: List<FoodEntry> = emptyList(),
    val recipes: List<Recipe> = emptyList(),
    val nutrition: NutritionTarget = NutritionTarget(),
    val profile: Profile = Profile(),
)

/** Everything the guided setup creates, applied in one go. */
data class SetupPlan(
    val settings: Settings,
    val areas: List<Area> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val projects: List<Project> = emptyList(),
    val weighIns: List<WeighIn> = emptyList(),
    val bodyGoal: BodyGoal? = null,
    val sleepTarget: SleepTarget? = null,
    val runGoal: RunGoal? = null,
    val dailyGoals: List<DailyGoal> = emptyList(),
    val nutrition: NutritionTarget? = null,
    val profile: Profile? = null,
)


// =============================================================================================
// Food
// =============================================================================================

enum class Meal(val label: String) { BREAKFAST("Breakfast"), LUNCH("Lunch"), DINNER("Dinner"), SNACK("Snacks") }

enum class FoodSource(val label: String) { OFF("Open Food Facts"), LIVS("Livsmedelsverket"), USDA("USDA FoodData Central"), CUSTOM("Your food") }

/** A food you've used or saved. Nutrition is per 100 g (or 100 ml). */
data class Food(
    val id: String = newId(),
    val name: String,
    val brand: String = "",
    val barcode: String? = null,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double? = null,
    /** One portion in grams, e.g. a 330 ml can or one bar. */
    val servingG: Double? = null,
    val servingName: String? = null,
    val source: FoodSource = FoodSource.CUSTOM,
    /** Livsmedelsverket number or Open Food Facts code. */
    val sourceId: String? = null,
    val favorite: Boolean = false,
    val uses: Int = 0,
    val lastUsed: Long = 0L,
)

/** One logged portion. Totals are stored, so editing a food later doesn't change the past. */
data class FoodEntry(
    val id: String = newId(),
    val date: LocalDate,
    val meal: Meal,
    val foodId: String?,
    val name: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val at: Long = System.currentTimeMillis(),
)

/** A saved meal you eat often (e.g. "Overnight oats"): its foods and amounts, added in one tap. */
data class Recipe(
    val id: String = newId(),
    val name: String,
    val items: List<RecipeItem>,
) {
    val kcal: Double get() = items.sumOf { it.kcal }
    val protein: Double get() = items.sumOf { it.protein }
}

/** One food in a recipe, with its totals for the amount used. */
data class RecipeItem(
    val foodId: String?,
    val name: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
)

data class NutritionTarget(val kcal: Int = 2100, val protein: Int = 155, val carbs: Int? = null, val fat: Int? = null)
