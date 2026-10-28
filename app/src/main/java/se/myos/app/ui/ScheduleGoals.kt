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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.data.DailyGoal
import se.myos.app.data.DailyKind
import se.myos.app.data.DayPlan
import se.myos.app.logic.Fmt
import se.myos.app.training.TrainingViewModel
import se.myos.app.training.data.Routine
import java.time.DayOfWeek

// =============================================================================================
// Weekly schedule: which days you train (and which routine) and which days you run
// =============================================================================================

@Composable
fun ScheduleScreen(vm: AppViewModel, tvm: TrainingViewModel) {
    val s = vm.data.settings
    val trainDays = s.schedule.values.count { it.train }
    val runDays = s.schedule.values.count { it.run }
    Column(Modifier.fillMaxSize()) {
        TopBar("Weekly schedule", onBack = { vm.pop() }, subtitle = "$trainDays training · $runDays running")
        ScreenList(bottom = 40.dp) {
            item {
                Text("Tap to plan a day. Today, the morning reminder and the week plan follow this schedule.",
                    style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
            items(DayOfWeek.values().toList(), key = { it.name }) { day ->
                DayPlanCard(day, s.schedule[day] ?: DayPlan(), tvm.routines) { vm.setDayPlan(day, it) }
            }
            item {
                SecondaryButton("Fill training days in routine order", Modifier.fillMaxWidth()) {
                    val rs = tvm.routines
                    if (rs.isNotEmpty()) DayOfWeek.values().filter { s.schedule[it]?.train == true }
                        .forEachIndexed { i, day -> vm.setDayPlan(day, (s.schedule[day] ?: DayPlan()).copy(routineId = rs[i % rs.size].id)) }
                }
            }
        }
    }
}

@Composable
fun DayPlanCard(day: DayOfWeek, p: DayPlan, routines: List<Routine>, onChange: (DayPlan) -> Unit) {
    val h = LocalHaptics.current
    VCard(accent = when { p.train -> C.Muscle; p.run -> C.Run; else -> null }, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Fmt.dayName(day), style = MaterialTheme.typography.titleMedium, color = C.Text, modifier = Modifier.weight(1f))
            ToggleChip("Train", Icons.Outlined.FitnessCenter, p.train, C.Muscle) {
                h.tick(); onChange(p.copy(train = !p.train, routineId = if (!p.train) (p.routineId ?: routines.firstOrNull()?.id) else p.routineId))
            }
            Spacer(Modifier.width(8.dp))
            ToggleChip("Run", Icons.AutoMirrored.Outlined.DirectionsRun, p.run, C.Run) { h.tick(); onChange(p.copy(run = !p.run)) }
        }
        if (p.train && routines.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                routines.forEach { r ->
                    val on = r.id == p.routineId
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .background(if (on) grad(C.Muscle) else SolidColor(C.Surface2))
                            .clickable { h.tick(); onChange(p.copy(routineId = r.id)) }.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(r.name.substringBefore(" ·"), style = MaterialTheme.typography.labelMedium, color = if (on) C.OnAccent else C.Text2) }
                }
            }
            routines.firstOrNull { it.id == p.routineId }?.let {
                Text(it.name.substringAfter("· ", it.name), style = MaterialTheme.typography.bodySmall, color = C.Text3)
            }
        }
    }
}

@Composable
private fun ToggleChip(label: String, icon: ImageVector, on: Boolean, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (on) grad(color) else SolidColor(C.Surface2))
            .border(1.dp, if (on) Color.Transparent else C.Outline, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (on) C.OnAccent else C.Text3, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) C.OnAccent else C.Text2)
    }
}

// =============================================================================================
// Daily goals
// =============================================================================================

fun dailyKindBlurb(k: DailyKind): String = when (k) {
    DailyKind.WEIGH -> "Ticks when a weigh-in is logged or synced"
    DailyKind.TRAIN -> "Only on training days; ticks when the workout is logged"
    DailyKind.RUN -> "Only on run days; ticks when a run is logged"
    DailyKind.SCREEN -> "Stays on track while you're under your screen-time limit"
    DailyKind.BEDTIME -> "Checked against the next night's sleep"
    DailyKind.KCAL -> "From your food log: between 85% and 105% of your calorie target"
    DailyKind.PROTEIN -> "From your food log: protein target reached"
    DailyKind.CUSTOM -> "You tick it yourself"
}

@Composable
fun DailyGoalsScreen(vm: AppViewModel) {
    val h = LocalHaptics.current
    val goals = vm.data.dailyGoals
    var newTitle by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        TopBar("Daily habits", onBack = { vm.pop() })
        ScreenList(bottom = 40.dp) {
            item { Text("For small things you want to do every day. Weigh-ins, workouts, runs, food and sleep have their own sections.",
                style = MaterialTheme.typography.bodySmall, color = C.Text3) }
            val mine = goals.filter { it.kind == DailyKind.CUSTOM }
            items(mine, key = { it.id }) { g ->
                VCard(padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(g.title, style = MaterialTheme.typography.titleSmall, color = if (g.active) C.Text else C.Text3, modifier = Modifier.weight(1f))
                        Switch(g.active, { h.tick(); vm.saveDailyGoal(g.copy(active = it)) }, colors = SwitchDefaults.colors(checkedTrackColor = C.Accent))
                        IconButton(onClick = { h.reject(); vm.deleteDailyGoal(g.id) }) { Icon(Icons.Outlined.Close, "Delete", tint = C.Text3) }
                    }
                }
            }
            val ideas = se.myos.app.data.Seed.dailyIdeas.filter { i -> mine.none { it.title.equals(i, true) } }
            if (ideas.isNotEmpty()) item {
                Column {
                    FormLabel("Ideas")
                    ChoiceRow(ideas, null, { "+ $it" }) { t -> h.confirm(); vm.saveDailyGoal(DailyGoal(title = t)) }
                }
            }
            item {
                VCard {
                    Text("Your own goal", style = MaterialTheme.typography.titleSmall, color = C.Text)
                    Field("Goal", newTitle, { newTitle = it }, placeholder = "Floss")
                    PrimaryButton("Add", Modifier.fillMaxWidth(), enabled = newTitle.isNotBlank()) {
                        h.confirm(); vm.saveDailyGoal(DailyGoal(title = newTitle.trim())); newTitle = ""
                    }
                }
            }
        }
    }
}
