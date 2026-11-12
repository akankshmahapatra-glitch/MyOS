package se.myos.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Ease-out that settles softly: numbers and bars race in and slow down at the end. */
val EaseOutSoft = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * A value that animates from 0 the first time it's shown (when you open a page), then smoothly to every new value.
 * Use for bar fills, ring sweeps and counters.
 */
@Composable
fun animateIn(target: Float, durationMs: Int = 1100, @Suppress("UNUSED_PARAMETER") delayMs: Int = 0): Float {
    // Calm motion: bars and rings settle quickly (max ~450 ms) with no staggered delays.
    val a = remember { Animatable(0f) }
    LaunchedEffect(target) { a.animateTo(target, tween(minOf(durationMs, 450), 0, EaseOutSoft)) }
    return a.value
}

/** A number that counts up from 0 when shown, and rolls to new values. */
@Composable
fun CountUp(
    value: Double,
    style: TextStyle,
    color: Color = C.Text,
    modifier: Modifier = Modifier,
    durationMs: Int = 1200,
    format: (Double) -> String = { String.format(java.util.Locale.US, "%,d", it.roundToInt()).replace(',', '\u00A0') },
) {
    // Numbers just show their value (no counting up); tabular figures, and the thousands gap never breaks.
    FitText(nb(format(value)), style.num(), color, modifier)
}

/**
 * One line of text that never wraps or clips: if it doesn't fit, the font shrinks (down to 60%).
 * Used for big numbers in tiles, so "2 100" stays on one line on narrow phones.
 */
@Composable
fun FitText(text: String, style: TextStyle, color: Color = C.Text, modifier: Modifier = Modifier, minScale: Float = 0.6f) {
    var scale by remember(text.length, style) { mutableFloatStateOf(1f) }
    Text(
        text,
        style = if (scale < 1f && style.fontSize.isSpecified) style.copy(fontSize = style.fontSize * scale) else style,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = modifier,
        onTextLayout = { r -> if (r.hasVisualOverflow && scale > minScale) scale = (scale - 0.08f).coerceAtLeast(minScale) },
    )
}

/** Fades the top edge of a scrolling list and draws a hairline once it's scrolled, so cards tuck under the header instead of being sliced. */
fun Modifier.scrollEdge(scrolled: () -> Boolean): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        if (scrolled()) {
            val fade = 22.dp.toPx()
            drawRect(
                Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = fade),
                size = Size(size.width, fade), blendMode = BlendMode.DstIn,
            )
        }
    }

/** Card title row: tinted icon, title, optional chevron. Matches the tile headers on Today. */
@Composable
fun CardHeader(icon: ImageVector, title: String, color: Color, modifier: Modifier = Modifier, chevron: Boolean = false, trailing: @Composable () -> Unit = {}) {
    // Icon badge + micro-header (10 / 700 / +0.08em, uppercase).
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, color)
        Spacer(Modifier.width(9.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = C.Text, modifier = Modifier.weight(1f), maxLines = 1)
        trailing()
        if (chevron) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = C.Text3, modifier = Modifier.size(18.dp))
    }
}

/** A tinted glass tile for the Today grid. */
@Composable
fun GlassTile(color: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.glass(shape, color, 1f)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(16.dp),
        content = content,
    )
}

/** The "Streaks · 5 days" badge in the page header. */
@Composable
fun StreakChip(days: Int) {
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(C.Surface2).border(1.dp, C.Outline, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.LocalFireDepartment, null, tint = C.Muscle, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text("Streak", style = MaterialTheme.typography.labelSmall, color = C.Text3)
            Text(if (days == 1) "1 day" else "$days days", style = MaterialTheme.typography.labelLarge, color = C.Text)
        }
    }
}

/** Small rounded label inside a tile ("Good quality"). */
@Composable
fun SoftChip(text: String, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = lerpColor(color, Color.White, 0.35f))
    }
}
