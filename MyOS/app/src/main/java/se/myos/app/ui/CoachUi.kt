package se.myos.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import se.myos.app.AppViewModel
import se.myos.app.Route
import se.myos.app.logic.Bridges
import se.myos.app.logic.Insights
import se.myos.app.logic.Modules
import se.myos.app.logic.Nutrition

// =============================================================================================
// Plan Engine, made visible: coach notes, the burn breakdown, and soft bridges between modules.
// =============================================================================================

private fun toneColor(t: Insights.Tone) = when (t) { Insights.Tone.GOOD -> C.Good; Insights.Tone.WARN -> C.Ok; Insights.Tone.INFO -> C.Accent }

/** "Coach" card: the top few notes, the first one open, the rest one tap away. */
@Composable
fun CoachNotes(notes: List<Insights.Note>, max: Int = 3, title: String = "Coach") {
    if (notes.isEmpty()) return
    var open by remember(notes.firstOrNull()?.id) { mutableStateOf(notes.first().id) }
    VCard(accent = C.Accent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, null, tint = lerpColor(C.Accent, Color.White, 0.3f), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = C.Text, modifier = Modifier.weight(1f))
        }
        notes.take(max).forEach { n ->
            val isOpen = n.id == open
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = if (isOpen) "" else n.id }.padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(toneColor(n.tone)))
                    Spacer(Modifier.width(8.dp))
                    Text(n.title, style = MaterialTheme.typography.labelLarge, color = C.Text, modifier = Modifier.weight(1f),
                        maxLines = if (isOpen) 3 else 1, overflow = TextOverflow.Ellipsis)
                }
                if (isOpen) Text(n.body, style = MaterialTheme.typography.bodySmall, color = C.Text2, modifier = Modifier.padding(start = 16.dp, top = 3.dp))
            }
        }
    }
}

/** How the calorie number is worked out, line by line, and how close you are to a measured burn. */
@Composable
fun BurnCard(b: Insights.Burn) {
    VCard(accent = C.Food) {
        Text("How your calories are worked out", style = MaterialTheme.typography.titleSmall, color = C.Text)
        MathLine("Resting burn", Nutrition.kcal(b.bmr.toDouble()), b.formula)
        MathLine("× daily movement", Nutrition.kcal(b.movement.toDouble()), b.activity)
        MathLine("+ workouts and runs", "+${b.training}", "from your weekly schedule, per day")
        MathLine("= estimated burn", Nutrition.kcal(b.estimated.toDouble()), null, strong = true)
        Hairline()
        if (b.measured != null) {
            MathLine("Measured burn", Nutrition.kcal(b.measured.toDouble()), "your food logs minus the energy in your weight change")
            MathLine("Used by the plan", Nutrition.kcal(b.used.toDouble()), "60% measured, 40% formula", strong = true)
        } else {
            Text("Measured burn unlocks with your own data:", style = MaterialTheme.typography.bodySmall, color = C.Text2)
            GoalBar("Food logged (last 3 weeks)", b.loggedDays / 10.0, C.Food, "", value = "${b.loggedDays.coerceAtMost(10)} of 10 days")
            GoalBar("Weigh-ins (last 3 weeks)", b.weighIns / 5.0, C.Weight, "", value = "${b.weighIns.coerceAtMost(5)} of 5")
        }
        b.target?.let { t ->
            Hairline()
            val bal = t - b.used
            MathLine("Your target", Nutrition.kcal(t.toDouble()),
                when { bal < -50 -> "a ${-bal} cal deficit"; bal > 50 -> "a $bal cal surplus"; else -> "about maintenance" }, strong = true)
        }
    }
}

@Composable
private fun MathLine(label: String, value: String, sub: String?, strong: Boolean = false) {
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(label, style = if (strong) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium, color = if (strong) C.Text else C.Text2)
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall, color = C.Text3)
        }
        Text(value, style = if (strong) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, color = C.Text)
    }
}

/** One quiet invitation to add a module, based on what you've logged. Dismissed for good with "Not now". */
@Composable
fun BridgeCard(vm: AppViewModel, b: Bridges.Bridge, onWeighIn: () -> Unit) {
    val h = LocalHaptics.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val color = when (b.module) { Modules.M.FOOD -> C.Food; Modules.M.SCREEN -> C.Screen; Modules.M.BODY -> C.Weight; else -> C.Accent }
    VCard(accent = color) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(b.kicker, style = MaterialTheme.typography.labelSmall, color = C.Text3)
                Text(b.title, style = MaterialTheme.typography.titleSmall, color = C.Text)
            }
            Icon(Icons.Outlined.Close, "Not now", tint = C.Text3, modifier = Modifier.size(20.dp).clickable { h.tick(); vm.dismissBridge(b.id) })
        }
        Text(b.body, style = MaterialTheme.typography.bodySmall, color = C.Text2)
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(b.action, style = MaterialTheme.typography.labelLarge, color = C.OnAccent,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(grad(color)).clickable {
                    h.confirm()
                    vm.enableModule(b.module)
                    vm.dismissBridge(b.id)
                    when (b.module) {
                        Modules.M.FOOD -> vm.push(Route.Nutrition)
                        Modules.M.SCREEN -> if (!se.myos.app.health.ScreenTime.hasAccess(context)) se.myos.app.health.ScreenTime.openSettings(context)
                        Modules.M.BODY -> onWeighIn()
                        else -> {}
                    }
                }.padding(horizontal = 14.dp, vertical = 9.dp))
            Text("Not now", style = MaterialTheme.typography.labelLarge, color = C.Text3,
                modifier = Modifier.clickable { h.tick(); vm.dismissBridge(b.id) }.padding(horizontal = 6.dp, vertical = 9.dp))
        }
    }
}
