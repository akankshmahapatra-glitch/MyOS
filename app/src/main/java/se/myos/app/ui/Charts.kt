package se.myos.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.sp
import se.myos.app.logic.Fmt
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

data class ChartSeries(
    val name: String,
    val color: Color,
    val points: List<Pair<LocalDate, Double>>,
    /** Dashed series are plans or targets: drawn without dots and read by interpolation. */
    val dashed: Boolean = false,
)

data class RefLine(val value: Double, val label: String, val color: Color = C.Text3)

private val monthFmt = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
private val dayFmt = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

private fun niceStep(range: Double, ticks: Int): Double {
    if (range <= 0) return 1.0
    val raw = range / ticks
    val mag = 10.0.pow(floor(kotlin.math.log10(raw)))
    val n = raw / mag
    val m = when {
        n <= 1 -> 1.0
        n <= 2 -> 2.0
        n <= 5 -> 5.0
        else -> 10.0
    }
    return m * mag
}

private fun valueAt(s: ChartSeries, d: LocalDate): Double? {
    val exact = s.points.firstOrNull { it.first == d }
    if (exact != null) return exact.second
    if (!s.dashed || s.points.size < 2) return null
    val sorted = s.points.sortedBy { it.first }
    if (d < sorted.first().first || d > sorted.last().first) return null
    for (i in 0 until sorted.size - 1) {
        val (d0, v0) = sorted[i]
        val (d1, v1) = sorted[i + 1]
        if (d >= d0 && d <= d1) {
            val span = ChronoUnit.DAYS.between(d0, d1).toDouble()
            return if (span == 0.0) v1 else v0 + (v1 - v0) * ChronoUnit.DAYS.between(d0, d).toDouble() / span
        }
    }
    return null
}

/**
 * Several series on one shared y axis over dates, with dashed goal lines.
 * Tap or drag to read every series on that day.
 */
@Composable
fun LineChart(
    series: List<ChartSeries>,
    from: LocalDate,
    to: LocalDate,
    modifier: Modifier = Modifier,
    refs: List<RefLine> = emptyList(),
    height: Dp = 260.dp,
    yLabel: (Double) -> String = { if (it == floor(it)) it.toInt().toString() else Fmt.one(it) },
    valueLabel: (Double) -> String = { Fmt.one(it) },
    minYRange: Double = 4.0,
) {
    val tm = rememberTextMeasurer()
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    val allDates = remember(series) { series.filter { !it.dashed }.flatMap { s -> s.points.map { it.first } }.distinct().sorted() }
    val days = max(1L, ChronoUnit.DAYS.between(from, to)).toFloat()

    fun nearestDate(x: Float, left: Float, w: Float): LocalDate? {
        if (allDates.isEmpty()) return null
        val day = ((x - left) / w * days).roundToInt().toLong()
        val target = from.plusDays(day)
        return allDates.minByOrNull { abs(ChronoUnit.DAYS.between(it, target)) }
    }

    val reveal = animateIn(1f, 1400)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .drawWithContent { clipRect(right = size.width * reveal) { this@drawWithContent.drawContent() } }
            .pointerInput(series, from, to) {
                detectTapGestures { o ->
                    val left = 40.dp.toPx(); val w = size.width - left - 12.dp.toPx()
                    val d = nearestDate(o.x, left, w)
                    selected = if (d == selected) null else d
                }
            }
            .pointerInput(series, from, to) {
                detectHorizontalDragGestures { change, _ ->
                    val left = 40.dp.toPx(); val w = size.width - left - 12.dp.toPx()
                    selected = nearestDate(change.position.x, left, w)
                }
            }
    ) {
        val left = 40.dp.toPx()
        val right = size.width - 12.dp.toPx()
        val top = 10.dp.toPx()
        val bottom = size.height - 22.dp.toPx()
        val w = right - left
        val h = bottom - top

        val values = series.flatMap { s -> s.points.filter { it.first in from..to }.map { it.second } } + refs.map { it.value }
        if (values.isEmpty()) {
            drawLabel(tm, "No data yet", Offset(left + w / 2 - 30.dp.toPx(), top + h / 2), C.Text3)
            return@Canvas
        }
        var lo = values.min(); var hi = values.max()
        if (hi - lo < minYRange) { val mid = (hi + lo) / 2; lo = mid - minYRange / 2; hi = mid + minYRange / 2 }
        val step = niceStep(hi - lo, 5)
        lo = floor(lo / step) * step; hi = ceil(hi / step) * step
        fun y(v: Double) = bottom - ((v - lo) / (hi - lo)).toFloat() * h
        fun x(d: LocalDate) = left + ChronoUnit.DAYS.between(from, d).toFloat() / days * w

        // grid + y labels
        var t = lo
        while (t <= hi + 1e-9) {
            val yy = y(t)
            drawLine(C.Outline, Offset(left, yy), Offset(right, yy), 1f)
            drawLabel(tm, yLabel(t), Offset(0f, yy - 7.dp.toPx()), C.Text3)
            t += step
        }
        // x labels: months
        var m = from.withDayOfMonth(1).plusMonths(if (from.dayOfMonth == 1) 0 else 1)
        val monthsSpan = ChronoUnit.MONTHS.between(from, to)
        val everyN = if (monthsSpan > 8) 2 else 1
        var idx = 0
        while (!m.isAfter(to)) {
            if (idx % everyN == 0) {
                val xx = x(m)
                drawLine(C.Outline.copy(alpha = 0.5f), Offset(xx, top), Offset(xx, bottom), 1f)
                drawLabel(tm, monthFmt.format(m), Offset(xx - 10.dp.toPx(), bottom + 5.dp.toPx()), C.Text3)
            }
            m = m.plusMonths(1); idx++
        }
        if (monthsSpan < 1) {
            drawLabel(tm, dayFmt.format(from), Offset(left, bottom + 5.dp.toPx()), C.Text3)
        }

        // reference lines
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
        refs.forEach { r ->
            val yy = y(r.value)
            drawLine(r.color, Offset(left, yy), Offset(right, yy), 2f, pathEffect = dash)
            drawLabel(tm, r.label, Offset(left + 4.dp.toPx(), yy - 16.dp.toPx()), r.color)
        }

        // series
        series.forEach { s ->
            val pts = s.points.filter { it.first in from..to }.sortedBy { it.first }
            if (pts.isEmpty()) return@forEach
            val path = Path()
            pts.forEachIndexed { i, (d, v) -> if (i == 0) path.moveTo(x(d), y(v)) else path.lineTo(x(d), y(v)) }
            drawPath(
                path, if (s.dashed) s.color.copy(alpha = 0.55f) else s.color,
                style = Stroke(
                    width = if (s.dashed) 2.dp.toPx() else 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round,
                    pathEffect = if (s.dashed) dash else null,
                ),
            )
            if (!s.dashed) pts.forEach { (d, v) -> drawCircle(s.color, 3.5.dp.toPx(), Offset(x(d), y(v))) }
        }

        // selection tooltip
        val sel = selected
        if (sel != null && sel in from..to) {
            val sx = x(sel)
            drawLine(C.Text2, Offset(sx, top), Offset(sx, bottom), 1.5f)
            val lines = mutableListOf(Fmt.weekday(sel) to C.Text)
            series.forEach { s ->
                valueAt(s, sel)?.let { v ->
                    lines += "${s.name}  ${valueLabel(v)}" to s.color
                    if (!s.dashed) drawCircle(C.Bg, 6.dp.toPx(), Offset(sx, y(v)))
                    if (!s.dashed) drawCircle(s.color, 4.5.dp.toPx(), Offset(sx, y(v)))
                }
            }
            drawTooltip(tm, lines, sx, top, left, right)
        }
    }
}

/** Vertical bars on a 0-100 scale, one per date, with a dashed target line. */
@Composable
fun ScoreBars(
    values: List<Pair<LocalDate, Int>>,
    modifier: Modifier = Modifier,
    target: Int = 80,
    height: Dp = 180.dp,
    detail: (LocalDate) -> String = { "" },
) {
    val tm = rememberTextMeasurer()
    var selected by remember { mutableStateOf<Int?>(null) }
    val reveal = animateIn(1f, 1200)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .drawWithContent { clipRect(top = size.height * (1f - reveal)) { this@drawWithContent.drawContent() } }
            .pointerInput(values) {
                detectTapGestures { o ->
                    if (values.isEmpty()) return@detectTapGestures
                    val left = 30.dp.toPx(); val w = size.width - left
                    val i = ((o.x - left) / (w / values.size)).toInt().coerceIn(0, values.size - 1)
                    selected = if (selected == i) null else i
                }
            }
    ) {
        val left = 30.dp.toPx()
        val top = 8.dp.toPx()
        val bottom = size.height - 20.dp.toPx()
        val w = size.width - left
        val h = bottom - top
        fun y(v: Int) = bottom - v / 100f * h
        listOf(0, 50, 100).forEach { t ->
            drawLine(C.Outline, Offset(left, y(t)), Offset(size.width, y(t)), 1f)
            drawLabel(tm, t.toString(), Offset(0f, y(t) - 7.dp.toPx()), C.Text3)
        }
        drawLine(C.Text3, Offset(left, y(target)), Offset(size.width, y(target)), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
        if (values.isEmpty()) return@Canvas
        val slot = w / values.size
        val bw = (slot * 0.62f).coerceAtMost(26.dp.toPx())
        val labelEvery = max(1, ceil(values.size / 7.0).toInt())
        values.forEachIndexed { i, (d, v) ->
            val cx = left + slot * i + slot / 2
            val color = if (v >= target) C.Sleep else if (v >= 50) C.Sleep.copy(alpha = 0.55f) else C.Bad.copy(alpha = 0.7f)
            drawRoundRect(
                if (selected == null || selected == i) color else color.copy(alpha = color.alpha * 0.4f),
                topLeft = Offset(cx - bw / 2, y(v)), size = Size(bw, bottom - y(v)),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
            if (i % labelEvery == 0 || i == values.size - 1) {
                drawLabel(tm, dayFmt.format(d), Offset(cx - 14.dp.toPx(), bottom + 4.dp.toPx()), C.Text3)
            }
        }
        val sel = selected
        if (sel != null && sel < values.size) {
            val (d, v) = values[sel]
            val cx = left + slot * sel + slot / 2
            val lines = mutableListOf(Fmt.weekday(d) to C.Text, "Score $v/100" to C.Sleep)
            detail(d).takeIf { it.isNotEmpty() }?.let { lines += it to C.Text2 }
            drawTooltip(tm, lines, cx, top, left, size.width)
        }
    }
}

private fun DrawScope.drawLabel(tm: TextMeasurer, text: String, at: Offset, color: Color) {
    drawText(tm, text, topLeft = at, style = TextStyle(color = color, fontSize = 10.sp))
}

private fun DrawScope.drawTooltip(tm: TextMeasurer, lines: List<Pair<String, Color>>, anchorX: Float, top: Float, minX: Float, maxX: Float) {
    val styles = lines.mapIndexed { i, (txt, col) ->
        tm.measure(txt, TextStyle(color = col, fontSize = 12.sp, fontWeight = if (i == 0) FontWeight.Bold else FontWeight.SemiBold))
    }
    val pad = 8.dp.toPx()
    val bw = styles.maxOf { it.size.width } + pad * 2
    val bh = styles.sumOf { it.size.height } + pad * 2
    var bx = anchorX + 10.dp.toPx()
    if (bx + bw > maxX) bx = anchorX - 10.dp.toPx() - bw
    if (bx < minX) bx = minX
    drawRoundRect(C.Surface3, Offset(bx, top), Size(bw, bh.toFloat()), CornerRadius(8.dp.toPx()))
    var yy = top + pad
    styles.forEach { l ->
        drawText(l, topLeft = Offset(bx + pad, yy))
        yy += l.size.height
    }
}
