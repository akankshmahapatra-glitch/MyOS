package se.myos.app.training.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import se.myos.app.ui.num
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.myos.app.training.logic.fmtNum

/** Line chart with a gradient stroke and fill. [values] oldest first. */
@Composable
fun LineChart(
    values: List<Double>,
    firstLabel: String,
    lastLabel: String,
    colors: List<Color> = listOf(C.Violet, C.Pink),
    unit: String = "",
    height: Int = 180,
) {
    if (values.isEmpty()) {
        Text("No data yet.", style = MaterialTheme.typography.bodySmall, color = C.Text3)
        return
    }
    val maxV = values.maxOrNull() ?: 0.0
    val minV = values.minOrNull() ?: 0.0
    val pad = if (maxV - minV < 0.001) (if (maxV == 0.0) 1.0 else maxV * 0.1) else (maxV - minV) * 0.12
    val top = maxV + pad
    val bottom = (minV - pad).coerceAtLeast(0.0)
    val range = (top - bottom).takeIf { it > 0.0 } ?: 1.0
    val endColor = colors.last()

    Column {
        Row {
            Column(
                Modifier.width(46.dp).height(height.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(fmtNum(top) + unit, fontSize = 10.sp, color = C.Text3)
                Text(fmtNum((top + bottom) / 2) + unit, fontSize = 10.sp, color = C.Text3)
                Text(fmtNum(bottom) + unit, fontSize = 10.sp, color = C.Text3)
            }
            Canvas(Modifier.weight(1f).height(height.dp)) {
                val w = size.width
                val h = size.height
                for (i in 0..2) {
                    val y = h * i / 2f
                    drawLine(C.Outline, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }
                val pts = values.mapIndexed { i, v ->
                    val x = if (values.size == 1) w / 2f else w * i / (values.size - 1).toFloat()
                    val y = (h - ((v - bottom) / range * h)).toFloat()
                    Offset(x, y)
                }
                if (pts.size > 1) {
                    val line = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                    }
                    val fill = Path().apply {
                        moveTo(pts[0].x, h)
                        pts.forEach { lineTo(it.x, it.y) }
                        lineTo(pts.last().x, h)
                        close()
                    }
                    drawPath(fill, SolidColor(endColor.copy(alpha = 0.10f)))
                    drawPath(line, SolidColor(endColor), style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                pts.forEachIndexed { i, p ->
                    val last = i == pts.lastIndex
                    drawCircle(C.Surface, radius = if (last) 11f else 6f, center = p)
                    drawCircle(if (last) endColor else colors.first(), radius = if (last) 8f else 4f, center = p)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 46.dp, top = 4.dp)) {
            Text(firstLabel, fontSize = 10.sp, color = C.Text3, modifier = Modifier.weight(1f))
            Text(lastLabel, fontSize = 10.sp, color = C.Text3, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
    }
}

/** Vertical gradient bars, last bar highlighted. */
@Composable
fun BarChart(values: List<Double>, labels: List<String>, height: Int = 140) {
    // Two rows: the bars (fixed height; a bar is at most 80% of it, so the value above the tallest bar always fits),
    // then the dates in their own row, so nothing gets clipped at any font size. Bars are max 28 dp wide;
    // empty weeks are a faint 4 dp baseline.
    val maxV = (values.maxOrNull() ?: 0.0).takeIf { it > 0.0 } ?: 1.0
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(height.dp), verticalAlignment = Alignment.Bottom) {
            values.forEachIndexed { i, v ->
                val frac = (v / maxV).toFloat().coerceIn(0f, 1f)
                val isLast = i == values.lastIndex
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    if (v > 0.0 && (isLast || frac == 1f)) {
                        Text(if (v >= 1000) String.format(java.util.Locale.US, "%.1fk", v / 1000) else v.toInt().toString(),
                            style = MaterialTheme.typography.labelSmall.num(), color = if (isLast) C.Text else C.Text2, maxLines = 1, softWrap = false)
                        Spacer(Modifier.height(3.dp))
                    }
                    Box(
                        Modifier
                            .fillMaxWidth(0.62f)
                            .widthIn(max = 28.dp)
                            .then(if (v > 0.0) Modifier.fillMaxHeight((0.8f * frac).coerceAtLeast(0.04f)) else Modifier.height(4.dp))
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                            .background(
                                when {
                                    v <= 0.0 -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.06f)))
                                    isLast -> SolidColor(C.Accent)
                                    else -> SolidColor(C.Surface3)
                                },
                            ),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, l ->
                Text(l, style = MaterialTheme.typography.labelSmall, color = if (i == labels.lastIndex) C.Text else C.Text3,
                    maxLines = 1, softWrap = false, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Horizontal progress bar with a value at the end. */
@Composable
fun HBar(label: String, valueText: String, fraction: Float, brush: Brush, dot: Color? = null) {
    val frac = fraction.coerceIn(0f, 1f)
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        if (dot != null) {
            Box(Modifier.width(8.dp).height(8.dp).clip(RoundedCornerShape(50)).background(dot))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = C.Text2, maxLines = 1, modifier = Modifier.width(104.dp))
        Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(50)).background(C.Surface3)) {
            if (frac > 0f) Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(50)).background(brush))
        }
        Text(valueText, style = MaterialTheme.typography.labelMedium, color = C.Text, textAlign = TextAlign.End, modifier = Modifier.width(38.dp))
    }
}

/** One bar split into coloured segments (e.g. strength / hypertrophy / endurance share). */
@Composable
fun SegmentBar(parts: List<Pair<Float, Brush>>, h: Int = 14) {
    val total = parts.sumOf { it.first.toDouble() }.toFloat()
    Row(
        Modifier
            .fillMaxWidth()
            .height(h.dp)
            .clip(RoundedCornerShape(50))
            .background(C.Surface3),
    ) {
        if (total > 0f) {
            parts.filter { it.first > 0f }.forEach { (v, b) ->
                Box(Modifier.weight(v / total).fillMaxHeight().background(b))
            }
        }
    }
}

/** Unused helper kept tiny: a solid brush. */
internal fun solid(c: Color): Brush = SolidColor(c)
