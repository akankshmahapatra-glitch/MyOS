package se.myos.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material.icons.outlined.SentimentNeutral
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.SentimentVeryDissatisfied
import androidx.compose.material.icons.outlined.SentimentVerySatisfied
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// =============================================================================================
// Obsidian glass surfaces. Compose has no backdrop blur, so the "glass" is a deep two-stop gradient
// (Was "obsidian glass"; now deliberately flat.)
// =============================================================================================

/**
 * The standard card: a solid charcoal surface, radius 24, no border, no shadow, no gradient, no tint.
 * Hierarchy comes from tone (canvas → surface → raised surface) and spacing, not from decoration.
 * [accent] and [strength] are accepted so old call sites compile, and ignored.
 */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(24.dp),
    @Suppress("UNUSED_PARAMETER") accent: Color? = null,
    @Suppress("UNUSED_PARAMETER") strength: Float = 1f,
    @Suppress("UNUSED_PARAMETER") elevation: Dp = 0.dp,
): Modifier = this.clip(shape).background(C.Surface)

/** The app canvas: plain near-black. */
fun Modifier.canvasBg(): Modifier = this.background(C.Bg)

/** A dashed outline, for empty states that invite you to add something. */
fun Modifier.dashed(color: Color = Color.White.copy(alpha = 0.16f), radius: Dp = 14.dp): Modifier = this.drawBehind {
    drawRoundRect(
        color, cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
    )
}

/** No glow under buttons (kept as a no-op for old call sites). */
fun Modifier.ctaGlow(@Suppress("UNUSED_PARAMETER") shape: Shape = RoundedCornerShape(16.dp)): Modifier = this

/** A neutral dark circle with the icon drawn in its section colour (the badge itself is never coloured). */
@Composable
fun IconBadge(icon: ImageVector, color: Color, size: Dp = 32.dp, contentDescription: String? = null) {
    Box(Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape).background(C.Surface2), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription, tint = color, modifier = Modifier.size(size * 0.52f))
    }
}

/**
 * The app's monoline icon set (Material Symbols outlined, 24-grid, round caps), in one place so screens
 * don't each import a dozen icons. Emoji are never used in the interface.
 */
object Ic {
    val Check = Icons.Outlined.Check
    val Close = Icons.Outlined.Close
    val Up = Icons.AutoMirrored.Outlined.TrendingUp
    val Down = Icons.AutoMirrored.Outlined.TrendingDown
    val Forward = Icons.AutoMirrored.Outlined.ArrowForward
    val Hold = Icons.Outlined.DragHandle
    val Flag = Icons.Outlined.Flag
    val Trophy = Icons.Outlined.EmojiEvents
    val Flame = Icons.Outlined.LocalFireDepartment
    val Warning = Icons.Outlined.WarningAmber
    val Prev = Icons.AutoMirrored.Outlined.KeyboardArrowLeft
    val Next = Icons.AutoMirrored.Outlined.KeyboardArrowRight
    val Dumbbell = Icons.Outlined.FitnessCenter
    val Run = Icons.AutoMirrored.Outlined.DirectionsRun
    val Ok = Icons.Outlined.CheckCircle
    val NotOk = Icons.Outlined.Cancel
    val Face1 = Icons.Outlined.SentimentVeryDissatisfied
    val Face2 = Icons.Outlined.SentimentDissatisfied
    val Face3 = Icons.Outlined.SentimentNeutral
    val Face4 = Icons.Outlined.SentimentSatisfied
    val Face5 = Icons.Outlined.SentimentVerySatisfied
}

/** The header area (page title and any sub-tabs) on the plain canvas. No divider line; content fades as it scrolls under. */
@Composable
fun HeaderBar(@Suppress("UNUSED_PARAMETER") divider: Boolean = true, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().background(C.Bg), content = content)
}
