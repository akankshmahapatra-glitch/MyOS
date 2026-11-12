package se.myos.app.training.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import se.myos.app.training.data.Goal

/**
 * Training colours, matched to the main app: neutral dark surfaces, one blue accent,
 * and colour only where it means something (muscles, goals, routines).
 * Names are kept from Forge so the training screens didn't need rewriting.
 */
object C {
    val Bg = se.myos.app.ui.C.Bg
    val Surface = se.myos.app.ui.C.Surface
    val Surface2 = se.myos.app.ui.C.Surface2
    val Surface3 = se.myos.app.ui.C.Surface3
    val Outline = se.myos.app.ui.C.Outline

    /** Training's section colour (orange), so the whole workout logger reads as "training". */
    val Accent = se.myos.app.ui.C.Train
    val AccentDeep = se.myos.app.ui.C.Train
    val Violet = Accent            // was the brand violet; now the shared accent
    val Pink = Accent
    val Orange = Accent
    val Cyan = Accent
    val Lime = Accent
    val Blue = Accent

    val Text = se.myos.app.ui.C.Text
    val Text2 = se.myos.app.ui.C.Text2
    val Text3 = se.myos.app.ui.C.Text3
    val Success = se.myos.app.ui.C.Good
    val Gold = Accent
    val Warn = se.myos.app.ui.C.N1
    val Danger = se.myos.app.ui.C.Bad
}

private fun flat(c: Color) = se.myos.app.ui.grad(c)

/** Gradients, built from each colour so they stay tasteful. */
object G {
    val brand = se.myos.app.ui.grad(C.Accent)      // training orange, same-hue gradient
    val brandH = se.myos.app.ui.gradH(C.Accent)
    val success = flat(C.Success)
    val gold = flat(C.Gold)
    val cool = brand
    val sunset = flat(C.Orange)
    val card = Brush.verticalGradient(listOf(se.myos.app.ui.C.GlassTop, se.myos.app.ui.C.GlassBottom))

    /** Routine colours, handed out by position. Shown as the coloured line on each routine card. */
    val routine: List<List<Color>> = listOf(se.myos.app.ui.gradColors(C.Accent))

    fun routineColors(index: Int): List<Color> = routine[((index % routine.size) + routine.size) % routine.size]
}

/** The three rep zones: training orange, near-white and grey. */
fun goalColor(goal: Goal): Color = when (goal) {
    Goal.STRENGTH -> C.Accent
    Goal.HYPERTROPHY -> se.myos.app.ui.C.N1
    Goal.ENDURANCE -> se.myos.app.ui.C.N2
}

fun goalBrush(goal: Goal): Brush = flat(goalColor(goal))
