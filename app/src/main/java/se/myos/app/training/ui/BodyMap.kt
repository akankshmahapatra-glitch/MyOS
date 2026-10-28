package se.myos.app.training.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import se.myos.app.training.data.Exercise
import se.myos.app.training.data.Muscle
import se.myos.app.training.data.Routine

private val IDLE = Color(0xFF2B2D31)

/** Heat colour for legends: the shared accent, fading out when low. */
fun heatColor(t: Float): Color = if (t <= 0f) IDLE else C.Accent.copy(alpha = 0.35f + 0.65f * t.coerceIn(0f, 1f))

/** Intensities for one exercise: primary 1.0, secondary 0.45. */
fun exerciseIntensity(ex: Exercise): Map<Muscle, Float> {
    val m = mutableMapOf<Muscle, Float>()
    ex.secondary.forEach { m[it] = 0.45f }
    if (ex.muscle != Muscle.FULL_BODY) m[ex.muscle] = 1f
    return m
}

/**
 * Muscles worked, as a ranked list of bars in each muscle's own colour.
 * (Replaces the old body figure. The signature is kept so existing screens didn't need to change.)
 */
@Composable
fun BodyMap(
    intensity: Map<Muscle, Float>,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") color: (Float) -> Color = ::heatColor,
    showLabels: Boolean = true,
    @Suppress("UNUSED_PARAMETER") skin: Color = IDLE,
) {
    val rows = intensity.filter { it.value > 0f }.entries.sortedByDescending { it.value }
    if (!showLabels) {
        // Compact version for cards: coloured dots for the main muscles.
        Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            rows.take(5).forEach { (m, v) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(muscleColor(m).copy(alpha = 0.4f + 0.6f * v)))
                    Spacer(Modifier.width(6.dp))
                    Text(m.label, style = MaterialTheme.typography.labelSmall, color = C.Text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        return
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (rows.isEmpty()) Text("Nothing logged yet.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
        rows.forEach { (m, v) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.label, style = MaterialTheme.typography.labelMedium, color = C.Text2, modifier = Modifier.width(110.dp), maxLines = 1)
                Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(IDLE)) {
                    Box(Modifier.fillMaxWidth(v.coerceIn(0.04f, 1f)).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(muscleColor(m)))
                }
            }
        }
    }
}

/** Legend for the heat scale. */
@Composable
fun HeatLegend(low: String, high: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(low, style = MaterialTheme.typography.labelMedium, color = C.Text3)
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(heatColor(0.05f), heatColor(1f)))),
        )
        Spacer(Modifier.width(8.dp))
        Text(high, style = MaterialTheme.typography.labelMedium, color = C.Text3)
    }
}

/** Little legend dot + label. */
@Composable
fun MapKey(label: String, c: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(c))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = C.Text2)
    }
}

/** Scales set counts so the busiest muscle is 1.0. */
fun normalized(sets: Map<Muscle, Double>): Map<Muscle, Float> {
    val mx = sets.values.maxOrNull() ?: 0.0
    if (mx <= 0.0) return emptyMap()
    return sets.mapValues { (_, v) -> (v / mx).toFloat() }
}

/** Planned sets per muscle in a routine (primary 1, secondary 0.5). */
fun routineMuscleSets(r: Routine, exById: Map<String, Exercise>): Map<Muscle, Double> {
    val out = mutableMapOf<Muscle, Double>()
    r.exercises.forEach { re ->
        val ex = exById[re.exerciseId] ?: return@forEach
        val n = re.sets.toDouble()
        if (ex.muscle != Muscle.FULL_BODY) out[ex.muscle] = (out[ex.muscle] ?: 0.0) + n
        ex.secondary.forEach { m -> if (m != ex.muscle) out[m] = (out[m] ?: 0.0) + n * 0.5 }
    }
    return out
}
