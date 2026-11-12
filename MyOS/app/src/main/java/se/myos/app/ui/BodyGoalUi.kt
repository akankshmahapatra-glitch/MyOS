package se.myos.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.data.Aim
import se.myos.app.data.BodyGoal
import se.myos.app.data.BodyMode
import se.myos.app.data.Pace
import se.myos.app.data.Profile
import se.myos.app.logic.BodyPlan
import se.myos.app.logic.Fmt
import se.myos.app.logic.Nutrition
import java.time.LocalDate

/** Everything the body-goal planner needs, as entered. Shared by the page and the setup. */
class BodyDraft(
    mode: BodyMode, pace: Pace, aim: Aim,
    weight: String, bodyFat: String, muscle: String,
    targetBf: String, targetMuscle: String, targetWeight: String,
    profile: Profile, training: BodyPlan.Training, val measured: Double?,
) {
    var mode by mutableStateOf(mode)
    var pace by mutableStateOf(pace)
    var aim by mutableStateOf(aim)
    var weight by mutableStateOf(weight)
    var bodyFat by mutableStateOf(bodyFat)
    var muscle by mutableStateOf(muscle)
    var targetBf by mutableStateOf(targetBf)
    var targetMuscle by mutableStateOf(targetMuscle)
    var targetWeight by mutableStateOf(targetWeight)
    var profile by mutableStateOf(profile)
    var training by mutableStateOf(training)

    fun plan(p: Pace = pace): BodyPlan.Result? {
        val w = Fmt.num(weight) ?: return null
        val bf = Fmt.num(bodyFat); val m = Fmt.num(muscle)
        val start = LocalDate.now()
        return when (mode) {
            BodyMode.WEIGHT -> Fmt.num(targetWeight)?.let {
                BodyPlan.plan(start, w, null, null, mode, p, targetWeight = it, profile = profile, training = training, measuredTdee = measured)
            }
            BodyMode.COMPOSITION -> when (aim) {
                Aim.CUT -> Fmt.num(targetBf)?.let { BodyPlan.plan(start, w, bf, m, mode, p, targetBodyFat = it, aim0 = Aim.CUT, profile = profile, training = training, measuredTdee = measured) }
                Aim.BULK -> Fmt.num(targetMuscle)?.let { BodyPlan.plan(start, w, bf, m, mode, p, targetMuscle = it, targetBodyFat = Fmt.num(targetBf), aim0 = Aim.BULK, profile = profile, training = training, measuredTdee = measured) }
                Aim.RECOMP -> if (Fmt.num(targetBf) == null && Fmt.num(targetMuscle) == null) null else
                    BodyPlan.plan(start, w, bf, m, mode, p, targetBodyFat = Fmt.num(targetBf), targetMuscle = Fmt.num(targetMuscle), aim0 = Aim.RECOMP, profile = profile, training = training, measuredTdee = measured)
                Aim.MAINTAIN -> BodyPlan.plan(start, w, bf, m, mode, p, aim0 = Aim.MAINTAIN, profile = profile, training = training, measuredTdee = measured)
            }
        }
    }

    fun goal(): BodyGoal? {
        val r = plan() ?: return null
        val w = Fmt.num(weight) ?: return null
        val g = BodyPlan.toGoal(LocalDate.now(), w, Fmt.num(bodyFat), Fmt.num(muscle), mode, pace, r, training.days)
        // A recomp or bulk keeps its target body fat / muscle as set (the plan's end values are projections).
        return when (aim) {
            Aim.RECOMP -> g.copy(goalBodyFat = Fmt.num(targetBf) ?: g.goalBodyFat, goalMuscle = Fmt.num(targetMuscle) ?: g.goalMuscle)
            else -> g
        }
    }

    companion object {
        fun from(vm: AppViewModel): BodyDraft {
            val g = vm.data.bodyGoal
            val w = vm.data.weighIns.lastOrNull { it.weight != null }
            val bf = vm.data.weighIns.lastOrNull { it.bodyFat != null }?.bodyFat
            val m = vm.data.weighIns.lastOrNull { it.muscle != null }?.muscle
            fun f(v: Double?) = v?.let { Fmt.one(it) } ?: ""
            val aim = g?.aim ?: when {
                g == null -> Aim.CUT
                g.goalMuscle != null -> Aim.BULK
                else -> Aim.CUT
            }
            return BodyDraft(
                mode = g?.mode ?: BodyMode.COMPOSITION, pace = g?.pace ?: Pace.REALISTIC, aim = aim,
                weight = f(w?.weight), bodyFat = f(bf), muscle = f(m),
                targetBf = if (aim == Aim.BULK) "" else f(g?.takeIf { it.mode == BodyMode.COMPOSITION }?.goalBodyFat),
                targetMuscle = f(g?.goalMuscle), targetWeight = f(g?.takeIf { it.mode == BodyMode.WEIGHT }?.goalWeight),
                profile = vm.data.profile, training = vm.trainingWeek(), measured = vm.measuredTdee(),
            )
        }
    }
}

@Composable
fun BodyGoalScreen(vm: AppViewModel) {
    val draft = remember { BodyDraft.from(vm) }
    val h = LocalHaptics.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Body goal", onBack = { vm.pop() })
        ScreenList(bottom = 40.dp) {
            if (!vm.data.profile.set) item {
                LinkCard("About you", "Add sex, age, height and activity for accurate calories", C.Food) { vm.push(se.myos.app.Route.Profile) }
            }
            item {
                BodyPlanner(draft, onApplyDays = { n ->
                    h.confirm(); vm.applyTrainingDays(n); draft.training = vm.trainingWeek()
                    vm.message = "Schedule set to $n training days."
                })
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (vm.data.bodyGoal != null) SecondaryButton("Remove goal", Modifier.weight(1f)) { h.reject(); vm.saveBodyGoal(null); vm.pop() }
                    PrimaryButton("Save plan", Modifier.weight(1f), color = C.Weight, enabled = draft.plan() != null) {
                        val g = draft.goal()
                        if (g == null) { h.reject(); vm.message = "Fill in your current weight and a target." }
                        else {
                            h.heavy(); vm.saveBodyGoal(g); vm.pop()
                            vm.message = "Plan saved: ${g.checkpoints.size} checkpoints to ${Fmt.date(g.endDate)}" +
                                if (vm.data.settings.autoNutrition) ", food targets updated." else "."
                        }
                    }
                }
            }
        }
    }
}

/** Goal type, numbers, pace and a live preview of the plan: body, calories and training together. */
@Composable
fun BodyPlanner(draft: BodyDraft, onApplyDays: ((Int) -> Unit)? = null) {
    val h = LocalHaptics.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Segmented(BodyMode.values().toList(), draft.mode, { it.label }) { h.tick(); draft.mode = it }
        Text(
            if (draft.mode == BodyMode.COMPOSITION) "Set a body-fat or muscle target. Your goal weight, calories, deadline and checkpoints follow from it."
            else "Don't know your body fat or muscle? Just set a goal weight. Body fat and muscle are ignored.",
            style = MaterialTheme.typography.bodySmall, color = C.Text3,
        )
        VCard {
            FormLabel("Now")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Weight", draft.weight, { draft.weight = it }, Modifier.weight(1f), suffix = "kg", number = true)
                if (draft.mode == BodyMode.COMPOSITION) {
                    Field("Body fat", draft.bodyFat, { draft.bodyFat = it }, Modifier.weight(1f), suffix = "%", number = true)
                    Field("Muscle", draft.muscle, { draft.muscle = it }, Modifier.weight(1f), suffix = "kg", number = true)
                }
            }
            FormLabel("Goal")
            if (draft.mode == BodyMode.COMPOSITION) {
                ChoiceRow(listOf(Aim.CUT, Aim.BULK, Aim.RECOMP), draft.aim, { it.label }, {
                    when (it) { Aim.CUT -> C.Fat; Aim.BULK -> C.Muscle; else -> C.Lean }
                }) { h.tick(); draft.aim = it }
                Text(draft.aim.blurb, style = MaterialTheme.typography.bodySmall, color = C.Text3)
                when (draft.aim) {
                    Aim.CUT -> {
                        Field("Target body fat", draft.targetBf, { draft.targetBf = it }, suffix = "%", number = true, placeholder = "12")
                        ChoiceRow(listOf(10.0, 12.0, 15.0, 18.0), Fmt.num(draft.targetBf), { "${it.toInt()}%" }) { h.tick(); draft.targetBf = Fmt.one(it) }
                    }
                    Aim.BULK -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Field("Target muscle", draft.targetMuscle, { draft.targetMuscle = it }, Modifier.weight(1f), suffix = "kg", number = true)
                        Field("Body fat cap", draft.targetBf, { draft.targetBf = it }, Modifier.weight(1f), suffix = "%", number = true, placeholder = "optional")
                    }
                    else -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Field("Target body fat", draft.targetBf, { draft.targetBf = it }, Modifier.weight(1f), suffix = "%", number = true)
                            Field("Target muscle", draft.targetMuscle, { draft.targetMuscle = it }, Modifier.weight(1f), suffix = "kg", number = true, placeholder = "optional")
                        }
                        val suits = BodyPlan.recompSuits(draft.profile.experience, Fmt.num(draft.bodyFat), draft.profile.sex)
                        Pill(if (suits) "Recomp suits you" else "Recomp will be slow for you", if (suits) C.Good else C.Ok)
                        Text("Recomp works best if you're new to lifting, coming back after a break, or have more fat to lose. For trained, lean people a short cut then a lean bulk is usually faster.",
                            style = MaterialTheme.typography.bodySmall, color = C.Text3)
                    }
                }
            } else {
                Field("Goal weight", draft.targetWeight, { draft.targetWeight = it }, suffix = "kg", number = true)
            }
        }
        FormLabel("Pace")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pace.values().forEach { p -> PaceCard(p, draft.plan(p), p == draft.pace, Modifier.weight(1f)) { h.tick(); draft.pace = p } }
        }
        draft.plan()?.let { r ->
            EnergyCard(r)
            TrainingCard(r, draft.training, onApplyDays)
            PlanPreview(r, draft.mode)
        }
    }
}

@Composable
private fun PaceCard(p: Pace, r: BodyPlan.Result?, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color = if (p == Pace.OPTIMISTIC) C.Fat else C.Weight
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(if (on) grad(color) else SolidColor(C.Surface))
            .border(1.dp, if (on) Color.Transparent else C.Outline, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(14.dp),
    ) {
        val fg = if (on) C.OnAccent else C.Text
        val fg2 = if (on) C.OnAccent.copy(alpha = 0.85f) else C.Text3
        Text(p.label, style = MaterialTheme.typography.labelSmall, color = fg2)
        Text(r?.let { "${it.weeks} weeks" } ?: "—", style = MaterialTheme.typography.titleLarge, color = fg)
        Text(r?.let { "by ${Fmt.date(it.endDate)}" } ?: "Fill in a target", style = MaterialTheme.typography.bodySmall, color = fg2)
        if (r != null) {
            Text("${Nutrition.kcal(r.kcal.toDouble())} cal · ${r.recDays} days", style = MaterialTheme.typography.labelMedium, color = fg)
            if (r.weeklyKg != 0.0) Text("${Fmt.signed(r.weeklyKg, " kg")}/week", style = MaterialTheme.typography.bodySmall, color = fg2)
        }
        Spacer(Modifier.height(4.dp))
        Text(p.blurb, style = MaterialTheme.typography.labelSmall, color = fg2)
    }
}

/** Calories in vs out, and the macros. */
@Composable
fun EnergyCard(r: BodyPlan.Result) {
    VCard(accent = C.Food) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("Eat", style = MaterialTheme.typography.labelSmall, color = C.Text3)
                Text("${Nutrition.kcal(r.kcal.toDouble())} cal", style = MaterialTheme.typography.headlineSmall, color = C.Text)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("BURN ~${Nutrition.kcal(r.tdee.toDouble())}", style = MaterialTheme.typography.labelMedium, color = C.Text2)
                val b = r.balance
                Text(when { b < -25 -> "${Nutrition.kcal(-b.toDouble())} cal deficit a day"; b > 25 -> "${Nutrition.kcal(b.toDouble())} cal surplus a day"; else -> "about maintenance" },
                    style = MaterialTheme.typography.bodySmall, color = if (b < -25) C.Fat else if (b > 25) C.Muscle else C.Text3)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MacroChip("Protein", r.protein, C.Protein, Modifier.weight(1f))
            MacroChip("Carbs", r.carbs, C.Carbs, Modifier.weight(1f))
            MacroChip("Fat", r.fat, C.FatMacro, Modifier.weight(1f))
        }
        Text("Resting burn ${Nutrition.kcal(r.bmr.toDouble())} cal, plus daily movement, your scheduled workouts and runs.",
            style = MaterialTheme.typography.bodySmall, color = C.Text3)
    }
}

@Composable
private fun MacroChip(label: String, g: Int, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(C.Surface2).padding(10.dp)) {
        Box(Modifier.width(18.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(grad(color)))
        Spacer(Modifier.height(6.dp))
        Text("$g g", style = MaterialTheme.typography.titleSmall, color = C.Text)
        Text(label, style = MaterialTheme.typography.labelSmall, color = C.Text3)
    }
}

/** What the plan needs from training, compared with the schedule. */
@Composable
fun TrainingCard(r: BodyPlan.Result, t: BodyPlan.Training, onApplyDays: ((Int) -> Unit)?) {
    VCard(accent = C.Muscle) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Train", style = MaterialTheme.typography.labelSmall, color = C.Text3)
                Text("${r.recDays} days a week", style = MaterialTheme.typography.titleMedium, color = C.Text)
                Text("${r.recSets.first}-${r.recSets.last} hard sets per muscle a week" +
                    if (r.muscleKgMonth > 0) " · about +${Fmt.one(r.muscleKgMonth)} kg muscle a month" else "",
                    style = MaterialTheme.typography.bodySmall, color = C.Text2)
            }
            when {
                t.days == r.recDays -> Pill("Matches", C.Good)
                t.days > r.recDays -> Pill("${t.days} planned", C.Good)
                else -> Pill("${t.days} planned", C.Ok)
            }
        }
        val note = when (r.direction) {
            BodyPlan.Direction.CUT -> "In a deficit, lifting keeps the muscle. Calories stay fixed: an extra session burns more and gets you there sooner."
            BodyPlan.Direction.BULK -> "More training means more muscle. Calories go up with each extra session so the surplus stays the same."
            BodyPlan.Direction.RECOMP -> "Training drives the muscle side of a recomp. Extra sessions are eaten back."
            BodyPlan.Direction.MAINTAIN -> "Enough to keep strength and muscle."
        }
        Text(note, style = MaterialTheme.typography.bodySmall, color = C.Text3)
        if (onApplyDays != null && t.days != r.recDays) {
            SecondaryButton("Set my week to ${r.recDays} training days", Modifier.fillMaxWidth()) { onApplyDays(r.recDays) }
        }
    }
}

/** The goal the plan lands on and its checkpoints as a vertical timeline. */
@Composable
fun PlanPreview(r: BodyPlan.Result, mode: BodyMode) {
    VCard(accent = C.Weight) {
        Text(r.direction.label, style = MaterialTheme.typography.labelSmall, color = C.Text3)
        Row(verticalAlignment = Alignment.Bottom) {
            if (mode == BodyMode.COMPOSITION) {
                Text(
                    when (r.direction) {
                        BodyPlan.Direction.BULK -> "${Fmt.one(r.goalMuscle)} kg muscle"
                        BodyPlan.Direction.RECOMP -> "${Fmt.one(r.goalBodyFat)}% · ${Fmt.one(r.goalMuscle)} kg muscle"
                        else -> "${Fmt.one(r.goalBodyFat)}% body fat"
                    },
                    style = MaterialTheme.typography.headlineSmall, color = C.Text, modifier = Modifier.weight(1f),
                )
                Text("≈ ${Fmt.one(r.goalWeight)} kg", style = MaterialTheme.typography.titleMedium, color = C.Text2)
            } else {
                Text("${Fmt.one(r.goalWeight)} kg", style = MaterialTheme.typography.headlineSmall, color = C.Text, modifier = Modifier.weight(1f))
            }
        }
        if (mode == BodyMode.COMPOSITION) Text("Weight is a result of the target, not the goal itself.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
        FormLabel("Checkpoints")
        r.checkpoints.forEachIndexed { i, c ->
            val last = i == r.checkpoints.lastIndex
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(if (last) 12.dp else 8.dp).clip(CircleShape).background(if (last) grad(C.Good) else grad(C.Weight)))
                Spacer(Modifier.width(12.dp))
                Text(Fmt.date(c.date), style = MaterialTheme.typography.bodyMedium, color = C.Text, modifier = Modifier.width(90.dp))
                Text(
                    if (mode == BodyMode.WEIGHT) "${Fmt.one(c.weight)} kg"
                    else listOfNotNull(c.bodyFat?.let { "${Fmt.one(it)}%" }, c.muscle?.let { "${Fmt.one(it)} kg muscle" }, "${Fmt.one(c.weight)} kg").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = if (last) C.Good else C.Text2,
                )
            }
        }
        r.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = C.Ok) }
    }
}
