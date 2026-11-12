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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.em
import se.myos.app.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Pure black canvas, neutral grey surfaces, a mint-teal accent for the app itself, and one colour per part of the
 * app so you can tell at a glance what a number belongs to. All section colours sit at about the same brightness.
 * Inside its own page a section uses its colour for links, buttons and charts; food also colours its macros and meals.
 */
object C {
    val Bg = Color(0xFF000000)
    val GlassTop = Color(0xFF121212)
    val GlassBottom = Color(0xFF121212)
    val Surface = Color(0xFF121212)
    val Surface2 = Color(0xFF1C1C1E)
    val Surface3 = Color(0xFF2A2A2D)
    val Outline = Color(0x00000000)

    val Text = Color(0xFFF5F5F7)
    val Text2 = Color(0xFFC7C7CC)
    val Text3 = Color(0xFF8E8E93)

    /** The app's own colour (a light mint-teal): main button, selected day, anything "on". */
    val Accent = Color(0xFF4DE2C3)
    val Accent2 = Accent
    /** Text and icons drawn on any section colour or the accent. */
    val OnAccent = Color(0xFF0A0A0A)
    val AccentSoft = Accent.copy(alpha = 0.14f)

    // Neutral steps for second and third series in charts and split bars.
    val N1 = Color(0xFFE5E5EA)   // near-white
    val N2 = Color(0xFF8E8E93)   // mid grey
    val N3 = Color(0xFF48484A)   // dark grey

    // One colour per section.
    val Train = Color(0xFFFF9F45)   // workouts: orange
    val Sleep = Color(0xFFA48BFF)   // sleep: purple
    val Goal = Color(0xFF5AAEFF)    // daily habits: blue
    val Food = Color(0xFF8BD95A)    // food: green
    val Weight = Color(0xFFFF8FB8)  // body: pink
    val Run = Color(0xFFFF6F61)     // running: coral
    val Screen = Color(0xFFFFD25A)  // screen time: yellow

    val Muscle = Train
    val Fat = N2
    val Lean = N1
    val Focus = Goal

    // Food's own palette for its charts: macros and meals each get a colour.
    val Protein = Color(0xFFFF7A8C)  // rose
    val Carbs = Color(0xFFFFC94D)    // amber
    val FatMacro = Color(0xFF7FB2FF) // soft blue
    val Breakfast = Color(0xFFFFC94D)
    val Lunch = Food
    val Dinner = Color(0xFFA48BFF)
    val Snack = Color(0xFFFF8FB8)

    val Good = Accent
    val Ok = N1
    /** "Over" or "missed": bright neutral, not another hue. */
    val Bad = Color(0xFFFFFFFF)
}

/** Flat fill (kept for old call sites). */
fun tint(c: Color, strength: Float = 1f): Brush = SolidColor(C.Surface)

fun lerpColor(a: Color, b: Color, t: Float) = Color(
    red = a.red + (b.red - a.red) * t, green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t, alpha = 1f,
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
    /** The primary call to action: solid lime. */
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
    onPrimary = Color.White,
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
    scrim = Color(0xCC000000),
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
 *  2. Card micro-header: [T.micro], 10 / 700 / +0.08em, uppercase.
 *  3. Primary metric: [TextStyle.num] on headlineSmall/Medium (20-26, tabular, -0.03em).
 *  4. Sub-label: [T.sub], 11 / 500, slate, never wraps.
 */
private val type = Typography(
    displayMedium = TextStyle(fontFamily = F, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = tight),
    displaySmall = TextStyle(fontFamily = F, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = tight),
    headlineLarge = TextStyle(fontFamily = F, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = tight, lineHeight = 28.sp),
    headlineMedium = TextStyle(fontFamily = F, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = tight, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontFamily = F, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = tight, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = F, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = tight, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = F, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.01).em),
    titleSmall = TextStyle(fontFamily = F, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.01).em),
    bodyLarge = TextStyle(fontFamily = F, fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = F, fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = F, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = F, fontSize = 14.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontFamily = F, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontFamily = F, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.01.em),
)

/** Extra text styles outside Material's slots. */
object T {
    /** Small label above a value, sentence case, no tracking. */
    val micro = TextStyle(fontFamily = F, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
    /** Sub-label / target context: "left of 2 100". Keep it on one line. */
    val sub = TextStyle(fontFamily = F, fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp)
    /** Narrow sub-label for the 3-column grids. */
    val subTight = TextStyle(fontFamily = F, fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 15.sp)
}

/** A metric number: same typeface, tabular figures so digits don't jump. */
fun TextStyle.num(): TextStyle = copy(fontFeatureSettings = "tnum", letterSpacing = (-0.02).em)

/** Thousands with a non-breaking space ("2\u00A0100"), so a number never splits across lines. */
fun nb(s: String): String = s.replace(' ', '\u00A0')

// =============================================================================================
// Haptics: short, quiet and only where something actually happened.
// =============================================================================================

class Haptics(private val view: View, private val enabled: () -> Boolean) {
    private fun fire(c: Int) { if (enabled()) view.performHapticFeedback(c) }

    /** Selection changed: a chip, tab or day. */
    fun tick() = fire(HapticFeedbackConstants.CLOCK_TICK)

    /** Something got done: task ticked, habit logged, saved. */
    fun confirm() = fire(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)

    /** Undo, delete or a blocked action. */
    fun reject() = fire(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)

    /** Long press / bigger moment (finishing a ritual). */
    fun heavy() = fire(HapticFeedbackConstants.LONG_PRESS)
}

val LocalHaptics = staticCompositionLocalOf<Haptics> { error("Haptics not provided") }

@Composable
fun MyOSTheme(hapticsOn: () -> Boolean = { true }, content: @Composable () -> Unit) {
    val view = LocalView.current
    val h = remember(view) { Haptics(view, hapticsOn) }
    CompositionLocalProvider(LocalHaptics provides h) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}
