package se.myos.app.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import se.myos.app.R

/**
 * Pure black canvas, neutral grey surfaces, and one colour per part of the app so you can tell at a glance
 * what a number belongs to. All section colours sit at about the same brightness so none shouts louder than
 * the others, and each is only used for its icon, its progress (rings, bars, chart lines) and its selected tab.
 * Cards, text and chrome stay neutral.
 */
object C {
    // Canvas & Surfaces (RGB 0..255, Alpha 0..255)
    val Bg = Color(0, 0, 0)
    val GlassTop = Color(18, 18, 18)
    val GlassBottom = Color(18, 18, 18)
    val Surface = Color(18, 18, 18)
    val Surface2 = Color(28, 28, 30)
    val Surface3 = Color(42, 42, 45)
    val Outline = Color(0, 0, 0, 0)

    // Typography Hierarchy
    val Text = Color(245, 245, 247)
    val Text2 = Color(199, 199, 204)
    val Text3 = Color(142, 142, 147)

    /**
     * The app's own colour: main button, selected day, anything "on".
     * Shifted from neon lime (198, 242, 78) to a clean neutral-emerald/mint or crisp ice-white/emerald
     * so it doesn't clash harshly with the section colours.
     * (Original lime was: Color(198, 242, 78))
     */
    val Accent = Color(52, 211, 153) // Crisp Emerald (less yellow/neon clash than 198, 242, 78)
    val Accent2 = Accent

    /** Text and icons drawn on any section colour or the accent. */
    val OnAccent = Color(10, 10, 10)
    val AccentSoft = Accent.copy(alpha = 0.14f)

    // Neutral steps for second and third series in charts and split bars.
    val N1 = Color(229, 229, 234)   // near-white
    val N2 = Color(142, 142, 147)   // mid grey
    val N3 = Color(72, 72, 74)      // dark grey

    // One colour per section (RGB 0..255)
    val Train = Color(255, 159, 69)   // workouts: orange
    val Sleep = Color(164, 139, 255)  // sleep: purple
    val Goal = Color(90, 174, 255)    // daily habits: blue
    val Food = Color(74, 222, 128)    // food: fresh green (separated from Accent so they don't bleed together)
    val Weight = Color(63, 212, 195)  // body: teal
    val Run = Color(255, 111, 97)     // running: coral
    val Screen = Color(245, 158, 11)  // screen time: warm amber (replaces washed-out yellow 255, 210, 90)

    // Specific domain mappings
    val Muscle = Train
    val Fat = N2
    val Lean = N1
    val Focus = Goal

    // Distinct Macro Colours (fixes grey/lime macro bars on Food card & Nutrition screen)
    val Protein = Color(96, 165, 250)  // Sky Blue
    val Carbs = Color(251, 191, 36)    // Warm Gold
    val FatMacro = Color(244, 114, 182)// Coral Pink

    // Traffic-light Semantic Status Colours (fixes On-Track badges, Sleep metrics, & Checkpoints)
    val Good = Color(52, 211, 153)     // Green: On track / Optimal
    val Ok = Color(251, 191, 36)       // Yellow/Amber: Close / Warning (was N1 grey)
    val Bad = Color(239, 68, 68)       // Red: Off track / Missed (was pure white 255, 255, 255)
}

/** Flat fill (kept for old call sites). */
fun tint(c: Color, strength: Float = 1f): Brush = SolidColor(C.Surface)

fun lerpColor(a: Color, b: Color, t: Float) = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f,
)

/**
 * A quiet same-hue gradient: the colour a little deeper at the start, full at the end. Never two hues, so
 * rings and bars look lit rather than "rainbow". Neutrals stay flat.
 */
fun gradColors(c: Color): List<Color> =
    if (c.red == c.green && c.green == c.blue) listOf(c, c) else listOf(lerpColor(c, Color.Black, 0.28f), c)

fun grad(c: Color): Brush = Brush.linearGradient(gradColors(c))
fun gradH(c: Color): Brush = Brush.horizontalGradient(gradColors(c))

object G {
    /** The primary call to action: solid accent. */
    val accent: Brush = SolidColor(C.Accent)
    val good = grad(C.Good)
    val bad = grad(C.Bad)
    val card: Brush = SolidColor(C.Surface)
    val nav: Brush = SolidColor(C.Bg)
}

fun areaColor(argb: Long?): Color = if (argb == null) C.Text3 else Color(argb.toInt())

/** Green when on target, amber when close, red when far off. */
fun scoreColor(pct: Double?): Color = when {
    pct == null -> C.Text3
    pct >= 0.8 -> C.Good
    pct >= 0.5 -> C.Ok
    else -> C.Bad
}

private val scheme = darkColorScheme(
    primary = C.Accent,
    onPrimary = Color(255, 255, 255),
    primaryContainer = C.AccentSoft,
    onPrimaryContainer = C.Accent,
    secondary = C.Accent,
    tertiary = C.Sleep,
    background = C.Bg,
    onBackground = C.Text,
    surface = C.Surface,
    onSurface = C.Text,
    surfaceVariant = C.Surface2,
    onSurfaceVariant = C.Text2,
    surfaceContainerLowest = C.Bg,
    scrim = Color(0, 0, 0, 204),
    surfaceContainerLow = C.Surface,
    surfaceContainer = C.Surface,
    surfaceContainerHigh = C.Surface2,
    surfaceContainerHighest = C.Surface3,
    outline = C.Outline,
    outlineVariant = C.Outline,
    error = C.Bad,
)

/** Plus Jakarta Sans for the interface (500-800). Static instances of the Google Fonts variable font, in res/font. */
val Jakarta = FontFamily(
    Font(R.font.jakarta_500, FontWeight.Normal),
    Font(R.font.jakarta_500, FontWeight.Medium),
    Font(R.font.jakarta_600, FontWeight.SemiBold),
    Font(R.font.jakarta_700, FontWeight.Bold),
    Font(R.font.jakarta_800, FontWeight.ExtraBold),
    Font(R.font.jakarta_800, FontWeight.Black),
)

private val F = Jakarta
private val tight = (-0.03).em

/**
 * The four-level scale:
 *  1. Page title: headlineLarge, 22 / 800 / -0.03em.
 *  2. Card micro-header: [T.micro],