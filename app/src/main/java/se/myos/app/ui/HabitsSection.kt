package se.myos.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.Route
import se.myos.app.data.DailyGoal
import se.myos.app.data.DailyKind
import se.myos.app.logic.Daily
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Track → Habits: today's checklist, the last 7 days for each habit (tap a square to tick or untick that day),
 * a streak per habit, and quick-add ideas. Editing lives on the Daily habits page.
 */
@Composable
fun HabitsSection(vm: AppViewModel) {
    val d = vm.data
    val h = LocalHaptics.current
    val today = LocalDate.now()
    val routineName: (String?) -> String? = { id -> vm.training?.routines?.firstOrNull { it.id == id }?.name }
    val items = Daily.items(d, today, vm.workoutDays, vm.workoutLog, routineName)
    val habits = d.dailyGoals.filter { it.active && it.kind == DailyKind.CUSTOM }
    val week = (6 downTo 0).map { today.minusDays(it.toLong()) }
    fun done(g: DailyGoal, day: LocalDate) = g.id in vm.dayLog(day).checked
    fun streak(g: DailyGoal): Int {
        var n = 0; var x = if (done(g, today)) today else today.minusDays(1)
        while (n < 365 && done(g, x)) { n++; x = x.minusDays(1) }
        return n
    }

    ScreenList {
        item {
            PageMeta("${items.count { it.done }} of ${items.size} done today") {
                Text("Edit", style = MaterialTheme.typography.labelLarge, color = C.Accent,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { vm.push(Route.DailyGoals) }.padding(8.dp))
            }
        }
        if (habits.isEmpty()) item {
            VCard(accent = C.Goal) {
                CardHeader(Icons.Outlined.TaskAlt, "Start a habit", C.Goal)
                Text("Small things you want to do every day. Tick them here, on Today, or from the + button.", style = T.sub, color = C.Text2)
                PillFlow {
                    se.myos.app.data.Seed.dailyIdeas.forEach { idea ->
                        Text("+ $idea", style = MaterialTheme.typography.labelMedium, color = C.Text,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(C.Goal.copy(alpha = 0.14f)).border(1.dp, C.Goal.copy(alpha = 0.3f), RoundedCornerShape(50))
                                .clickable { h.confirm(); vm.saveDailyGoal(DailyGoal(title = idea)) }.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
            }
        } else {
            item { SectionTitle("Today") }
            items(items, key = { "t-" + it.goal.id }) { DailyRow(vm, it, today) }
            item { SectionTitle("Last 7 days") }
            item {
                VCard {
                    // Weekday header
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.weight(1f))
                        week.forEach { day ->
                            Text(day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.ENGLISH), style = T.micro, color = if (day == today) C.Text else C.Text3,
                                modifier = Modifier.width(26.dp).padding(horizontal = 2.dp), maxLines = 1)
                        }
                        Spacer(Modifier.width(36.dp))
                    }
                    habits.forEach { g ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(g.title, style = MaterialTheme.typography.labelMedium, color = C.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            week.forEach { day ->
                                val on = done(g, day)
                                Box(
                                    Modifier.padding(horizontal = 2.dp).size(22.dp).clip(RoundedCornerShape(6.dp))
                                        .background(if (on) C.Goal.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.05f))
                                        .border(1.dp, if (day == today) C.Goal.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(6.dp))
                                        .clickable { if (on) h.tick() else h.confirm(); vm.toggleDaily(g.id, day) },
                                    contentAlignment = Alignment.Center,
                                ) { if (on) Icon(Ic.Check, null, tint = C.OnAccent, modifier = Modifier.size(14.dp)) }
                            }
                            Text("${streak(g)}d", style = MaterialTheme.typography.labelMedium.num(), color = C.Text2, maxLines = 1,
                                modifier = Modifier.width(36.dp).padding(start = 8.dp))
                        }
                    }
                    Text("Tap a square to change that day.", style = T.sub, color = C.Text2)
                }
            }
        }
    }
}
