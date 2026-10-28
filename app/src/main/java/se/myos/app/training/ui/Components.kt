package se.myos.app.training.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import se.myos.app.ui.glass
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.SportsGymnastics
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Cable
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.SportsHandball
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Category
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import se.myos.app.training.data.Goal
import se.myos.app.training.data.Muscle

/** Rounded card surface used everywhere. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = C.Surface,
    brush: Brush? = null,
    border: Color = C.Outline.copy(alpha = 0.55f),
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    // The shared obsidian-glass card. A custom brush or colour (rare) is drawn on top of it.
    var m = modifier
        .fillMaxWidth()
        .glass(shape)
        .let { mm -> if (brush != null && brush != G.card) mm.background(brush, shape) else if (color != C.Surface) mm.background(color, shape) else mm }
        .let { mm -> if (border != C.Outline.copy(alpha = 0.55f)) mm.border(1.dp, border, shape) else mm }
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(padding), content = content)
}

/** Simple top bar that sits under the status bar. */
@Composable
fun TopBar(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(C.Bg.copy(alpha = 0.85f))
            .statusBarsPadding()
            .height(58.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = C.Text)
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = C.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = C.Text, modifier = Modifier.weight(1f))
        action()
    }
}

/** Small uppercase caption. */
@Composable
fun Caption(text: String, color: Color = C.Text3, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = color, modifier = modifier)
}

/** Gradient (or solid) button. Built from a Box so it can carry any brush. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    brush: Brush = G.brandH,
    color: Color? = null,
    enabled: Boolean = true,
    h: Dp = 52.dp,
) {
    val hx = se.myos.app.ui.LocalHaptics.current
    val shape = RoundedCornerShape(16.dp)
    val bg: Brush = if (!enabled) SolidColor(C.Surface3) else if (color != null) se.myos.app.ui.grad(color) else brush
    Row(
        modifier
            .height(h)
            .clip(shape)
            .background(bg, shape)
            .clickable(enabled = enabled) { hx.confirm(); onClick() }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (enabled) se.myos.app.ui.C.OnAccent else C.Text3, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (enabled) se.myos.app.ui.C.OnAccent else C.Text3, maxLines = 1)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = C.Text,
) {
    val hx = se.myos.app.ui.LocalHaptics.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .height(52.dp)
            .clip(shape)
            .background(C.Surface2, shape)
            .border(1.dp, C.Outline, shape)
            .clickable { hx.tick(); onClick() }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1)
    }
}

/** Small rounded label. */
@Composable
fun Pill(text: String, color: Color = C.Text2, background: Color = C.Surface2, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

/** Selectable chip (filters). Selected chips get the brand gradient, or [selectedBrush]. */
@Composable
fun SelectChip(text: String, selected: Boolean, selectedBrush: Brush = G.brandH, onClick: () -> Unit) {
    val hx = se.myos.app.ui.LocalHaptics.current
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) selectedBrush else SolidColor(C.Surface2), shape)
            .border(1.dp, if (selected) Color.Transparent else C.Outline, shape)
            .clickable { hx.tick(); onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) se.myos.app.ui.C.OnAccent else C.Text2, maxLines = 1)
    }
}

/** Coloured label for a training goal. */
@Composable
fun GoalBadge(goal: Goal, modifier: Modifier = Modifier, showZone: Boolean = false) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .clip(shape)
            .background(goalBrush(goal), shape)
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            if (showZone) "${goal.label} · ${goal.zone}" else goal.label,
            style = MaterialTheme.typography.labelMedium,
            color = se.myos.app.ui.C.OnAccent,
            maxLines = 1,
        )
    }
}

/** Three-way goal selector. */
@Composable
fun GoalSelector(selected: Goal, onSelect: (Goal) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Goal.values().forEach { g ->
            val sel = g == selected
            val shape = RoundedCornerShape(12.dp)
            Column(
                Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (sel) goalBrush(g) else SolidColor(C.Surface2), shape)
                    .border(1.dp, if (sel) Color.Transparent else C.Outline, shape)
                    .clickable { onSelect(g) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(g.label, style = MaterialTheme.typography.labelLarge, color = if (sel) se.myos.app.ui.C.OnAccent else C.Text2, maxLines = 1)
                Text(g.zone, style = MaterialTheme.typography.labelMedium, color = if (sel) se.myos.app.ui.C.OnAccent.copy(alpha = 0.8f) else C.Text3, maxLines = 1)
            }
        }
    }
}

/** Big number + caption tile with a coloured accent line. */
@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = C.Text,
    accent: Color = C.Violet,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .glass(shape, accent, 0.6f, elevation = 8.dp)
            .height(IntrinsicSize.Min),
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
        Column(Modifier.padding(horizontal = 12.dp, vertical = 11.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = C.Text3, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun StatRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

/** Thin rounded progress bar. */
@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, brush: Brush = G.brandH, h: Dp = 8.dp) {
    val f = fraction.coerceIn(0f, 1f)
    Box(
        modifier
            .fillMaxWidth()
            .height(h)
            .clip(RoundedCornerShape(50))
            .background(C.Surface3),
    ) {
        if (f > 0f) Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(50)).background(brush))
    }
}

/** Vivid colour per muscle group. */
/** Muscles are told apart by their names, not by colour. */
fun muscleColor(@Suppress("UNUSED_PARAMETER") m: Muscle): Color = C.Accent

@Composable
fun MuscleTag(m: Muscle) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(muscleColor(m)))
        Spacer(Modifier.width(6.dp))
        Text(m.label, style = MaterialTheme.typography.labelMedium, color = C.Text2, maxLines = 1)
    }
}

/** Rounded square with the first letter of a name on a muscle-coloured gradient. */
@Composable
fun ExerciseAvatar(name: String, m: Muscle, size: Dp = 42.dp, equipment: se.myos.app.training.data.Equipment? = null) {
    val c = muscleColor(m)
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(13.dp))
            .background(c.copy(alpha = 0.16f))
            .border(1.dp, c.copy(alpha = 0.35f), RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center,
    ) {
        // An equipment icon in the muscle's colour scans faster than a first letter.
        if (equipment != null) Icon(equipmentIcon(equipment), contentDescription = equipment.label, tint = c, modifier = Modifier.size(size * 0.5f))
        else Text(name.take(1).uppercase(), color = c, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
    }
}

fun equipmentIcon(e: se.myos.app.training.data.Equipment): androidx.compose.ui.graphics.vector.ImageVector = when (e) {
    se.myos.app.training.data.Equipment.BARBELL -> Icons.Outlined.FitnessCenter
    se.myos.app.training.data.Equipment.DUMBBELL -> Icons.Outlined.SportsGymnastics
    se.myos.app.training.data.Equipment.MACHINE -> Icons.Outlined.Settings
    se.myos.app.training.data.Equipment.CABLE -> Icons.Outlined.Cable
    se.myos.app.training.data.Equipment.BODYWEIGHT -> Icons.Outlined.AccessibilityNew
    se.myos.app.training.data.Equipment.KETTLEBELL -> Icons.Outlined.SportsHandball
    se.myos.app.training.data.Equipment.BAND -> Icons.Outlined.Gesture
    se.myos.app.training.data.Equipment.OTHER -> Icons.Outlined.Category
}

@Composable
fun EmptyState(title: String, body: String) {
    Panel {
        Text(title, style = MaterialTheme.typography.titleMedium, color = C.Text)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = C.Text2)
    }
}
