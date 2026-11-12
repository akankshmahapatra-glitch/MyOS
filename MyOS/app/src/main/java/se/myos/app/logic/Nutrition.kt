package se.myos.app.logic

import se.myos.app.data.AppData
import se.myos.app.data.Food
import se.myos.app.data.FoodEntry
import se.myos.app.data.Meal
import se.myos.app.data.NutritionTarget
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

/** Food totals and targets. */
object Nutrition {

    data class Totals(val kcal: Double = 0.0, val protein: Double = 0.0, val carbs: Double = 0.0, val fat: Double = 0.0) {
        operator fun plus(o: Totals) = Totals(kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat)
    }

    fun of(entries: List<FoodEntry>): Totals = entries.fold(Totals()) { t, e -> t + Totals(e.kcal, e.protein, e.carbs, e.fat) }
    fun entries(d: AppData, date: LocalDate) = d.foodLog.filter { it.date == date }.sortedBy { it.at }
    fun day(d: AppData, date: LocalDate): Totals = of(entries(d, date))
    fun meal(d: AppData, date: LocalDate, meal: Meal) = entries(d, date).filter { it.meal == meal }

    /** A logged portion of [food]. */
    fun entry(food: Food, grams: Double, meal: Meal, date: LocalDate): FoodEntry {
        val k = grams / 100.0
        return FoodEntry(
            date = date, meal = meal, foodId = food.id, name = food.name + if (food.brand.isNotBlank()) " · ${food.brand}" else "",
            grams = grams, kcal = food.kcal * k, protein = food.protein * k, carbs = food.carbs * k, fat = food.fat * k,
        )
    }

    /** Re-scales an entry to a new amount. */
    fun rescale(e: FoodEntry, grams: Double): FoodEntry {
        if (e.grams <= 0) return e.copy(grams = grams)
        val k = grams / e.grams
        return e.copy(grams = grams, kcal = e.kcal * k, protein = e.protein * k, carbs = e.carbs * k, fat = e.fat * k)
    }

    /** Breakfast before 10:30, lunch before 15:00, dinner before 21:00, otherwise snacks. */
    fun mealNow(t: LocalTime = LocalTime.now()): Meal = when {
        t.isBefore(LocalTime.of(10, 30)) -> Meal.BREAKFAST
        t.isBefore(LocalTime.of(15, 0)) -> Meal.LUNCH
        t.isBefore(LocalTime.of(21, 0)) -> Meal.DINNER
        else -> Meal.SNACK
    }

    /**
     * A starting suggestion from the latest weight and the body plan's weekly change.
     * Maintenance is estimated at 33 kcal/kg for someone who trains; a deficit is capped at 25%, a surplus at 15%.
     */
    fun suggest(weight: Double?, weeklyKg: Double?): NutritionTarget {
        val w = weight ?: 75.0
        val maintenance = w * 33
        val change = (weeklyKg ?: 0.0) * 7700 / 7
        val kcal = (maintenance + change).coerceIn(maintenance * 0.75, maintenance * 1.15)
        val protein = w * if ((weeklyKg ?: 0.0) < 0) 2.0 else 1.8
        return NutritionTarget(((kcal / 50).roundToInt() * 50), ((protein / 5).roundToInt() * 5))
    }

    /** Maintenance from the profile and latest weigh-in, when there's no body plan to follow. */
    fun suggest(d: AppData): NutritionTarget {
        val w = d.weighIns.lastOrNull { it.weight != null } ?: return suggest(null, d.bodyGoal?.let { Scores.weeklyTarget(it) })
        val r = BodyPlan.plan(java.time.LocalDate.now(), w.weight!!, w.bodyFat, w.muscle, se.myos.app.data.BodyMode.COMPOSITION,
            se.myos.app.data.Pace.REALISTIC, aim0 = se.myos.app.data.Aim.MAINTAIN, profile = d.profile, measuredTdee = Coach.measuredTdee(d))
        return NutritionTarget(r.kcal, r.protein, r.carbs, r.fat)
    }

    /** Average daily totals over the days in [days] that have anything logged. */
    fun average(d: AppData, days: List<LocalDate>): Totals? {
        val logged = days.map { day(d, it) }.filter { it.kcal > 0 }
        if (logged.isEmpty()) return null
        val sum = logged.fold(Totals()) { a, b -> a + b }
        val n = logged.size
        return Totals(sum.kcal / n, sum.protein / n, sum.carbs / n, sum.fat / n)
    }

    fun kcal(v: Double): String = String.format(java.util.Locale.US, "%,d", v.roundToInt()).replace(',', '\u00A0')
    fun g(v: Double): String = "${v.roundToInt()} g"
}
