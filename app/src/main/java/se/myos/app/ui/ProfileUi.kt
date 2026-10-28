package se.myos.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.data.Activity
import se.myos.app.data.Experience
import se.myos.app.data.Profile
import se.myos.app.data.Sex
import se.myos.app.logic.BodyPlan
import se.myos.app.logic.Fmt
import se.myos.app.logic.Nutrition
import java.time.LocalDate

/** Editable copy of the profile, shared by the settings page and the setup. */
class ProfileDraft(p: Profile) {
    var sex by mutableStateOf(p.sex)
    var born by mutableStateOf(p.birthYear.toString())
    var height by mutableStateOf(Fmt.one(p.heightCm).removeSuffix(".0"))
    var activity by mutableStateOf(p.activity)
    var experience by mutableStateOf(p.experience)
    fun value(): Profile? {
        val y = born.trim().toIntOrNull()?.takeIf { it in 1930..LocalDate.now().year - 12 } ?: return null
        val h = Fmt.num(height)?.takeIf { it in 120.0..230.0 } ?: return null
        return Profile(sex, y, h, activity, experience, set = true)
    }
}

@Composable
fun ProfileEditor(draft: ProfileDraft, weight: Double?, bodyFat: Double?) {
    val h = LocalHaptics.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        VCard {
            FormLabel("Sex (for the calorie formula)")
            Segmented(Sex.values().toList(), draft.sex, { it.label }) { h.tick(); draft.sex = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field("Born", draft.born, { draft.born = it }, Modifier.weight(1f), number = true, placeholder = "2004")
                Field("Height", draft.height, { draft.height = it }, Modifier.weight(1f), suffix = "cm", number = true)
            }
        }
        VCard {
            FormLabel("Daily movement (not counting workouts)")
            Activity.values().forEach { a ->
                ChoiceLine(a.label, a.blurb, a == draft.activity) { h.tick(); draft.activity = a }
            }
            Text("Workouts and runs are added from your weekly schedule, so don't count them here.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
        }
        VCard {
            FormLabel("Lifting experience")
            Experience.values().forEach { e ->
                ChoiceLine(e.label, e.blurb, e == draft.experience) { h.tick(); draft.experience = e }
            }
            Text("Decides how fast muscle can be built, and whether a recomp makes sense.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
        }
        val p = draft.value()
        if (p != null && weight != null) {
            val bmr = BodyPlan.bmr(p, weight, bodyFat)
            VCard(accent = C.Food) {
                Text("Resting burn ${Nutrition.kcal(bmr)} cal · with daily movement ${Nutrition.kcal(bmr * p.activity.factor)} cal",
                    style = MaterialTheme.typography.titleSmall, color = C.Text)
                Text(if (bodyFat != null) "From your lean mass (Katch-McArdle), which is the more accurate formula when body fat is known."
                    else "Mifflin-St Jeor formula. Add a body-fat reading for a more accurate number.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
        }
    }
}

/** A selectable row with a title and a short description. */
@Composable
fun ChoiceLine(title: String, sub: String, on: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (on) C.Text else C.Text2)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = C.Text3)
        }
        CheckCircle(on, color = C.Accent) { onClick() }
    }
}

@Composable
fun ProfileScreen(vm: AppViewModel) {
    val draft = remember { ProfileDraft(vm.data.profile) }
    val h = LocalHaptics.current
    val w = vm.data.weighIns.lastOrNull { it.weight != null }?.weight
    val bf = vm.data.weighIns.lastOrNull { it.bodyFat != null }?.bodyFat
    Column(Modifier.fillMaxSize()) {
        TopBar("About you", onBack = { vm.pop() })
        ScreenList(bottom = 40.dp) {
            item { ProfileEditor(draft, w, bf) }
            item {
                PrimaryButton("Save", Modifier.fillMaxWidth(), color = C.Food, enabled = draft.value() != null) {
                    h.confirm(); vm.saveProfile(draft.value()!!); vm.pop()
                    vm.message = "Saved." + (vm.data.nutrition.kcal.let { " Calories now ${Nutrition.kcal(it.toDouble())} a day." })
                }
            }
        }
    }
}
