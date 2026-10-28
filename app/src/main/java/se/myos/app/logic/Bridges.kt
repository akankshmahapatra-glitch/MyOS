package se.myos.app.logic

import se.myos.app.data.AppData
import se.myos.app.training.data.Muscle
import java.time.LocalDate

/**
 * "Soft bridges": one quiet card that invites you to switch on a second module, triggered by what you've
 * actually logged (never shown on day one, never more than one at a time, and gone for good once dismissed).
 */
object Bridges {

    data class Bridge(
        val id: String,
        val module: Modules.M,
        val kicker: String,
        val title: String,
        val body: String,
        val action: String,
    )

    /**
     * @param muscleSets hard sets per muscle this week, from the training log
     * @param workouts14 workouts in the last 14 days
     */
    fun find(d: AppData, muscleSets: Map<Muscle, Double>, workouts14: Int, today: LocalDate = LocalDate.now()): Bridge? {
        val s = d.settings
        val out = mutableListOf<Bridge>()

        // 1. Training → Food: real volume, but no idea if protein supports it.
        if (s.showTraining && !s.showFood) {
            val top = muscleSets.maxByOrNull { it.value }
            if ((top != null && top.value >= 12.0) || workouts14 >= 6) {
                val lead = if (top != null && top.value >= 12.0) "${Fmt.one(top.value).removeSuffix(".0")} ${top.key.label.lowercase()} sets this week"
                    else "$workouts14 workouts in two weeks"
                out += Bridge(
                    "train-food", Modules.M.FOOD, "BASED ON YOUR TRAINING", lead.replaceFirstChar { it.uppercase() },
                    "Muscle is built from what you eat. Track food for a week to see if you get enough protein (about 1.6-2 g per kg) to grow from these sessions.",
                    "Track food",
                )
            }
        }

        // 2. Sleep → Screen time: a run of short or late nights.
        if (s.showSleep && !s.showScreen) {
            val t = d.sleepTarget
            val nights = d.sleep.filter { !it.date.isBefore(today.minusDays(6)) }
            val bad = nights.count { n ->
                val len = Scores.lengthPct(n, t) ?: 1.0
                val late = Scores.bedLate(n, t) ?: 0
                len < 0.85 || late > 30
            }
            if (bad >= 4) out += Bridge(
                "sleep-screen", Modules.M.SCREEN, "BASED ON YOUR SLEEP", "$bad short or late nights this week",
                "Late nights often start on the phone. Screen time shows how long you're on it each day and which apps, so you can see the evenings that run late.",
                "Turn on screen time",
            )
        }

        // 3. Food → Body: enough food logs that weigh-ins would unlock a measured burn.
        if (s.showFood && !s.showBody) {
            val logged = (1..21).count { Nutrition.day(d, today.minusDays(it.toLong())).kcal > 800 }
            if (logged >= 10) out += Bridge(
                "food-body", Modules.M.BODY, "BASED ON YOUR FOOD LOG", "$logged days of food logged",
                "Add a weigh-in a few mornings a week and MyOS can measure what you really burn from your own data, instead of estimating it, and set your calories from that.",
                "Add weigh-ins",
            )
        }

        return out.firstOrNull { it.id !in s.dismissedBridges }
    }
}
