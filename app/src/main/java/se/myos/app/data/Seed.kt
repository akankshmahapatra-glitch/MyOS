package se.myos.app.data

import java.time.DayOfWeek
import java.time.LocalDate

/** Starting data: a clean default for anyone, or the one-time import of the Notion MyOS setup. */
object Seed {

    /** Muted, tasteful colours for areas. */
    val palette: List<Long> = listOf(
        0xFF5B8DEF, 0xFF9B87F5, 0xFFF59E4B, 0xFF3FCF8E, 0xFFF5C451,
        0xFFF06A8A, 0xFF2DD4BF, 0xFFF2706B, 0xFF9CA3AF, 0xFF60A5FA,
    )

    /** What a new user starts with. */
    fun fresh(): AppData = AppData()

    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    /** Daily goals everyone starts with. They tick themselves from what you log. */
    fun defaultDailyGoals(): List<DailyGoal> = listOf(
        DailyGoal(title = "Drink 2 L of water"),
        DailyGoal(title = "10,000 steps"),
    )

    /** Ideas shown when adding daily goals. */
    val dailyIdeas = listOf("Drink 2 L of water", "10,000 steps", "Stretch 10 min", "Read 15 min", "No phone in bed", "30 min incline walk", "Take creatine", "Meditate 5 min")

    /** One-time import of the health side of Notion MyOS (27 Oct 2026). Tasks and projects stay in Notion. */
    fun myos(): AppData {
        val start = d(2026, 10, 26)
        val profile = Profile(sex = Sex.MALE, heightCm = 180.0, activity = Activity.ACTIVE, experience = Experience.INTERMEDIATE, set = false)
        // The cut as planned in Notion: 2,100 kcal a day, 4 lifting days and one run a week (+ the daily incline walk, so "active").
        val plan = se.myos.app.logic.BodyPlan.plan(start, 77.8, 23.0, 32.0, BodyMode.COMPOSITION, Pace.OPTIMISTIC, targetBodyFat = 12.0,
            aim0 = Aim.CUT, profile = profile, training = se.myos.app.logic.BodyPlan.Training(4, 60, 6.0), fixedKcal = 2100)
        val goal = se.myos.app.logic.BodyPlan.toGoal(start, 77.8, 23.0, 32.0, BodyMode.COMPOSITION, Pace.OPTIMISTIC, plan, 4).copy(name = "Cut to 12%")
        return AppData(
            settings = Settings(
                name = "Akanksh", onboarded = true,
                schedule = mapOf(
                    DayOfWeek.MONDAY to DayPlan(train = true, routineId = "day1"),
                    DayOfWeek.TUESDAY to DayPlan(train = true, routineId = "day2"),
                    DayOfWeek.THURSDAY to DayPlan(train = true, routineId = "day3"),
                    DayOfWeek.FRIDAY to DayPlan(train = true, routineId = "day4"),
                    DayOfWeek.SATURDAY to DayPlan(run = true),
                ),
                morning = Ritual(true, 7 * 60 + 30),
                night = Ritual(true, 21 * 60 + 30),
                screenLimitMin = 180,
            ),
            dailyGoals = listOf(
                DailyGoal(title = "30 min incline walk"),
                DailyGoal(title = "Drink 2 L of water"),
            ),
            nutrition = NutritionTarget(kcal = 2100, protein = 155),
            profile = profile,
            weighIns = listOf(
                WeighIn(date = d(2026, 10, 26), weight = 77.8, bodyFat = 23.0, muscle = 32.0, note = "Starting point. Galaxy Watch 7."),
                WeighIn(date = d(2026, 10, 27), weight = 77.5, bodyFat = 22.6, muscle = 32.6),
            ),
            bodyGoal = goal,
            runGoal = RunGoal(
                start5k = 27 * 60, start10k = 59 * 60, goal5k = 20 * 60, goal10k = 48 * 60,
                startDate = d(2026, 10, 26), targetDate = d(2027, 6, 1), perWeek = 1, day = DayOfWeek.SATURDAY,
            ),
        )
    }
}
