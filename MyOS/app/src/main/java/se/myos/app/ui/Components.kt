package se.myos.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// =============================================================================================
// Surfaces
// =============================================================================================

/** Card with an optional coloured strip down the left edge. */
@Composable
fun VCard(
    modifier: Modifier = Modifier,
    accent: Color? = null,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .fillMaxWidth()
            .glass(shape, accent, 0.8f)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/** Scrolling page with the standard side padding and gaps. */
@Composable
fun ScreenList(modifier: Modifier = Modifier, bottom: Dp = 96.dp, content: LazyListScope.() -> Unit) {
    val st = androidx.compose.foundation.lazy.rememberLazyListState()
    // 20 dp side gutter on every screen, 14 dp between sections.
    LazyColumn(
        modifier = modifier.fillMaxWidth().scrollEdge { st.canScrollBackward },
        state = st,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

/** Top bar for full-screen pages. */
@Composable
fun TopBar(title: String, onBack: () -> Unit, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().background(C.Bg.copy(alpha = 0.85f)).drawWithContent {
            drawContent()
            drawLine(Color.White.copy(alpha = 0.06f), androidx.compose.ui.geometry.Offset(0f, size.height - 0.5f), androidx.compose.ui.geometry.Offset(size.width, size.height - 0.5f), 1.dp.toPx())
        }.statusBarsPadding().padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = C.Text) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = C.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = T.sub, color = C.Text3, maxLines = 1)
        }
        actions()
    }
}

@Composable
fun PageHeader(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = C.Text)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = C.Text2)
        }
        actions()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = 10.dp, bottom = 0.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = C.Text3, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun Empty(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
    VCard {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = C.Text2)
        if (action != null && onAction != null) {
            Text(action, style = MaterialTheme.typography.labelLarge, color = C.Accent, modifier = Modifier.clickable(onClick = onAction))
        }
    }
}

// =============================================================================================
// Small pieces
// =============================================================================================

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = color,
        maxLines = 1,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

/** "#university" in the area's colour. */
@Composable
fun AreaTag(name: String?, color: Color) {
    if (name == null) return
    Text("#" + name.lowercase().replace(" ", ""), style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
}

/** Sunsama-style time chip: "1:45". Red with a warning when over. */
@Composable
fun TimeChip(min: Int, warn: Boolean = false) {
    Text(
        se.myos.app.logic.Fmt.hm(min),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = if (warn) C.Bad else C.Text2,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (warn) C.Bad.copy(alpha = 0.14f) else C.Surface3).padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/** Round tick box with a spring when it fills. */
@Composable
fun CheckCircle(checked: Boolean, color: Color = C.Good, size: Dp = 24.dp, partial: Boolean = false, onClick: () -> Unit) {
    val h = LocalHaptics.current
    val fill by animateFloatAsState(if (checked) 1f else 0f, label = "check")
    val s = 1f   // no bounce: the fill fading in is enough feedback
    Box(
        Modifier
            .size(size)
            .scale(s)
            .clip(CircleShape)
            .background(grad(color), alpha = fill)
            .border(1.5.dp, if (checked) color else C.Text3, CircleShape)
            .clickable { if (!checked) h.confirm() else h.tick(); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(Icons.Outlined.Check, null, tint = C.OnAccent, modifier = Modifier.size(size * 0.62f))
        else if (partial) Box(Modifier.size(size * 0.36f).clip(CircleShape).background(color.copy(alpha = 0.6f)))
    }
}

/** The goal bar: label, percentage, coloured bar and a detail line. */
@Composable
fun GoalBar(label: String, pct: Double?, color: Color, detail: String, modifier: Modifier = Modifier, value: String? = null) {
    val target = animateIn(((pct ?: 0.0).coerceIn(0.0, 1.0)).toFloat())
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = C.Text2, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value ?: if (pct == null) "—" else "${(pct * 100).toInt()}%", style = MaterialTheme.typography.titleSmall, color = if (pct == null && value == null) C.Text3 else C.Text, maxLines = 1)
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(C.Surface3)) {
            if (pct != null) Box(Modifier.fillMaxWidth(target).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(gradH(color)))
        }
        if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = C.Text3, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun MiniBar(pct: Double?, color: Color, modifier: Modifier = Modifier, height: Dp = 5.dp) {
    val t = animateIn(((pct ?: 0.0).coerceIn(0.0, 1.0)).toFloat())
    Box(modifier.height(height).clip(RoundedCornerShape(height / 2)).background(C.Surface3)) {
        if (pct != null) Box(Modifier.fillMaxWidth(t).fillMaxHeight().clip(RoundedCornerShape(height / 2)).background(gradH(color)))
    }
}

/** Progress ring with a centre label. */
@Composable
fun Ring(pct: Double, color: Color, size: Dp = 56.dp, stroke: Dp = 5.dp, content: @Composable () -> Unit = {}) {
    val t = animateIn(pct.coerceIn(0.0, 1.0).toFloat(), 1300)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val inset = sw / 2
            val arc = Size(this.size.width - sw, this.size.height - sw)
            drawArc(C.Surface3, -90f, 360f, false, Offset(inset, inset), arc, style = Stroke(sw))
            if (t > 0f) drawArc(Brush.sweepGradient(gradColors(color).let { listOf(it[1], it[0], it[1]) }), -90f, 360f * t, false, Offset(inset, inset), arc, style = Stroke(sw, cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable
fun RowScope.Tile(label: String, value: String, sub: String = "", color: Color = C.Text, onClick: (() -> Unit)? = null) {
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .glass(RoundedCornerShape(20.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = T.micro, color = C.Text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        AnimatedValue(value, MaterialTheme.typography.titleLarge)
        // One line, never cut off: the sub-label shrinks to fit instead ("of 2 100").
        if (sub.isNotEmpty()) FitText(nb(sub), T.subTight, C.Text3, minScale = 0.75f)
    }
}

/** A row of Tiles that all get the height of the tallest one. */
@Composable
fun TileRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** Chips that wrap onto the next line instead of running off the edge of the card. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PillFlow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

/** Pill-style segmented control (like the Focus / Habits switch in the screenshot). */
@Composable
fun <T> Segmented(options: List<T>, selected: T, label: (T) -> String, modifier: Modifier = Modifier, color: (T) -> Color = { C.Accent }, onSelect: (T) -> Unit) {
    val h = LocalHaptics.current
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(C.Surface).border(1.dp, C.Outline, RoundedCornerShape(50)).padding(3.dp),
    ) {
        options.forEach { o ->
            val on = o == selected
            val a by animateFloatAsState(if (on) 1f else 0f, label = "seg")
            // Labels shrink to fit rather than wrap, so six sub-tabs still fit on a narrow phone.
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(SolidColor(color(o)), alpha = a)
                    .clickable { if (!on) { h.tick(); onSelect(o) } }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) { FitText(label(o), MaterialTheme.typography.labelLarge, if (on) C.OnAccent else C.Text2, minScale = 0.75f) }
        }
    }
}

/** Horizontal choice chips. */
@Composable
fun <T> ChoiceRow(options: List<T>, selected: T?, label: (T) -> String, color: (T) -> Color = { C.Accent }, onSelect: (T) -> Unit) {
    val h = LocalHaptics.current
    PillFlow {
        options.forEach { o ->
            val on = o == selected
            val c = color(o)
            Text(
                label(o),
                style = MaterialTheme.typography.labelLarge,
                color = if (on) C.OnAccent else C.Text2,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (on) C.Accent else C.Surface2)
                    .clickable { h.tick(); onSelect(o) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, color: Color = C.Accent, enabled: Boolean = true, onClick: () -> Unit) {
    val h = LocalHaptics.current
    val shape = RoundedCornerShape(14.dp)
    // The indigo CTA uses the shared 135° indigo→violet gradient, a light edge and a soft indigo glow.
    val indigo = color == C.Accent
    Box(
        modifier
            .height(48.dp)
            .let { if (enabled && indigo) it.ctaGlow(shape) else it }
            .clip(shape)
            .background(if (!enabled) SolidColor(C.Surface3) else if (indigo) G.accent else grad(color))
            .clickable(enabled = enabled) { h.confirm(); onClick() }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (enabled) C.OnAccent else C.Text3)
    }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val h = LocalHaptics.current
    Box(
        modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, C.Outline, RoundedCornerShape(12.dp))
            .clickable { h.tick(); onClick() }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = C.Text)
    }
}

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    number: Boolean = false,
    singleLine: Boolean = true,
    placeholder: String? = null,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = if (placeholder != null) { { Text(placeholder, color = C.Text3) } } else null,
        suffix = if (suffix != null) { { Text(suffix, color = C.Text2) } } else null,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else minLines,
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal)
        else KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = C.Accent, unfocusedBorderColor = C.Outline,
            focusedLabelColor = C.Accent, unfocusedLabelColor = C.Text3, cursorColor = C.Accent,
            focusedContainerColor = C.Surface, unfocusedContainerColor = C.Surface,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Strike-through title for done items. */
@Composable
fun TaskTitle(text: String, done: Boolean, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium.copy(textDecoration = if (done) TextDecoration.LineThrough else null),
        color = if (done) C.Text3 else C.Text,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** Thin divider. */
@Composable
fun Hairline() { Box(Modifier.fillMaxWidth().height(1.dp).background(C.Surface2)) }

/**
 * The line under a Track sub-tab. The tab already names the section, so this shows only the useful context
 * ("Target 8 h · 23:30 → 07:30", "Today") and the section's actions, without repeating the title.
 */
@Composable
fun PageMeta(text: String, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(nb(text), style = MaterialTheme.typography.bodyMedium, color = C.Text2, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        actions()
    }
}

/** Smaller header used inside a tab section. */
@Composable
fun SubHeader(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = C.Text)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = C.Text2)
        }
        actions()
    }
}

// =============================================================================================
// Shared helpers
// =============================================================================================

fun relDay(d: java.time.LocalDate, today: java.time.LocalDate = java.time.LocalDate.now()): String =
    when (java.time.temporal.ChronoUnit.DAYS.between(today, d)) {
        0L -> "Today"
        1L -> "Tomorrow"
        -1L -> "Yesterday"
        in 2..6 -> d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
        else -> se.myos.app.logic.Fmt.weekday(d)
    }

/** "86 days left" / "Today" / "3 days late". */
fun countdown(end: java.time.LocalDate?): String? {
    end ?: return null
    val n = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), end)
    return when {
        n > 1 -> "$n days left"
        n == 1L -> "Tomorrow"
        n == 0L -> "Today"
        else -> "${-n} days late"
    }
}

@Composable
fun FormLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = C.Text3, modifier = Modifier.padding(top = 6.dp))
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DatePick(label: String, date: java.time.LocalDate?, onChange: (java.time.LocalDate?) -> Unit) {
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val h = LocalHaptics.current
    Text(
        if (date == null) label else se.myos.app.logic.Fmt.dateLong(date),
        style = MaterialTheme.typography.labelLarge, color = if (date == null) C.Text2 else C.Accent,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (date == null) C.Surface2 else C.AccentSoft)
            .clickable { h.tick(); open = true }.padding(horizontal = 12.dp, vertical = 7.dp),
    )
    if (open) {
        val st = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = (date ?: java.time.LocalDate.now()).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    st.selectedDateMillis?.let { onChange(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) { androidx.compose.material3.DatePicker(state = st) }
    }
}


/**
 * Shows a value, counting up the number inside it when shown ("2 100 cal", "78.4 kg", "7h 45m" stay as text).
 * Plain integers and one-decimal numbers count up; anything else is shown as is.
 */
@Composable
fun AnimatedValue(value: String, style: androidx.compose.ui.text.TextStyle, color: Color = C.Text) {
    val m = Regex("^([^0-9\\-+]*)([-+]?[0-9](?:[0-9]|[ \u00A0](?=[0-9]{3}))*(?:\\.[0-9])?)(.*)$").find(value)
    val num = m?.groupValues?.get(2)?.replace(" ", "")?.replace("\u00A0", "")?.toDoubleOrNull()
    if (m == null || num == null) { FitText(nb(value), style.num(), color); return }
    val decimals = m.groupValues[2].contains('.')
    val pre = m.groupValues[1]; val post = m.groupValues[3]
    val v = num.toFloat()
    val shown = if (decimals) String.format(java.util.Locale.US, "%.1f", v)
        else String.format(java.util.Locale.US, "%,d", v.roundToInt()).replace(',', ' ')
    val plus = m.groupValues[2].startsWith("+") && v >= 0f
    FitText(nb(pre + (if (plus) "+" else "") + shown + post), style.num(), color)
}


/** Equal-width filter pills in one row (a compact segmented grid): they always fit the card, never scroll or clip. */
@Composable
fun <T> PillGrid(options: List<T>, label: (T) -> String, selected: (T) -> Boolean, color: (T) -> Color, onClick: (T) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o -> GridPill(label(o), selected(o), color(o), Modifier.weight(1f)) { onClick(o) } }
    }
}

@Composable
fun GridPill(text: String, on: Boolean, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val h = LocalHaptics.current
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier.clip(RoundedCornerShape(50)).background(if (on) C.Accent else C.Surface2)
            .clickable { h.tick(); onClick() }.padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        FitText(text, MaterialTheme.typography.labelSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
            if (on) C.OnAccent else C.Text2, minScale = 0.8f)
    }
}


/** A value you keep an eye on but that isn't scored (muscle on a cut): dot, label, value, one line of context. No bar. */
@Composable
fun MonitorRow(label: String, value: String, sub: String, color: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(grad(color)))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = C.Text)
            if (sub.isNotEmpty()) Text(sub, style = T.sub, color = C.Text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(nb(value), style = MaterialTheme.typography.titleSmall.num(), color = C.Text, maxLines = 1)
    }
}

/** "Monitoring" text for muscle: the reading (estimated or measured), the change since the goal started, and the floor. */
fun muscleMonitor(w: se.myos.app.data.WeighIn?, g: se.myos.app.data.BodyGoal?): Pair<String, String> {
    val m = w?.muscle ?: return "—" to "Not measured yet"
    val value = (if (w.muscleEstimated) "~" else "") + se.myos.app.logic.Fmt.one(m) + " kg"
    val parts = mutableListOf<String>()
    if (w.muscleEstimated) parts += "estimated from body fat"
    g?.startMuscle?.let { s -> parts += se.myos.app.logic.Fmt.signed(m - s, " kg") + " since start" }
    if (g != null && g.muscleFloor > 0) parts += "floor ${se.myos.app.logic.Fmt.one(g.muscleFloor)}"
    return value to parts.joinToString(" · ")
}
