package com.rovian.forma.design

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Raw Rovian brand colours. Build UI with the theme roles, not these. */
object RovianColors {
    val Blue = Color(0xFF1769FF)
    val Obsidian = Color(0xFF080B12)
    val ArcticWhite = Color(0xFFF5F7FA)
    val IceBlue = Color(0xFFA8C7FF)
    val AuroraViolet = Color(0xFF935ABC)
    val AuroraPink = Color(0xFFCA7ED8)
    val AuroraCyan = Color(0xFF25A6D3)
    /** Ink on light swatches and the darkest clock colour: a soft near-black, never pure black. */
    val Graphite = Color(0xFF111113)
}

/** 4px spacing scale. */
object Space {
    val s1 = 4.dp
    val s2 = 8.dp
    val s3 = 12.dp
    val s4 = 16.dp
    val s5 = 20.dp
    val s6 = 24.dp
    val s8 = 32.dp
    val s10 = 40.dp
    val s12 = 48.dp
}

/** Corner radii. Multiplied by the theme's corner scale at use. */
object Radii {
    const val sm = 10f
    const val md = 16f
    const val lg = 28f
    const val xl = 36f
}

/** iOS-like type scale on Inter / system UI. */
object TypeScale {
    val display = TextStyle(fontSize = 56.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em, lineHeight = 60.sp)
    val title1 = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em, lineHeight = 40.sp)
    val title2 = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.005).em, lineHeight = 28.sp)
    val headline = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
    val body = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp)
    val callout = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp)
    val caption = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.02.em, lineHeight = 16.sp)
    val label = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Normal, lineHeight = 13.sp)
    /** Section labels: sentence case, never tracked capitals. */
    val section = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
}

/**
 * Rovian motion. "Moves like light through glass": things come into focus, springs are
 * physical (F = -kx - cv), nothing is keyframed. Values come from the reference studies:
 *  - Settle   "A little past, then home"            stiffness 300, damping 20  (ratio ~0.58)
 *  - Rise     "Rises a touch past its place"        dialogs, scale 0.92 -> 1
 *  - Land     "Lands past its size, then settles"   popovers
 *  - Round    "Small, it pulls itself round"        menus
 *  - Snap     "A neck thins, then snaps"            selects, toggles
 *  - Thread   "A thread breaks into beads"          search, speed 10.8 damping 0.75
 */
object Motion {
    const val QUICK = 150
    const val STANDARD = 250
    const val EXPAND = 450
    val Ease = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EaseOut = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Global intensity: 0 = reduced motion (snap), 1 = full. Set by the store. */
    var intensity: Float = 1f
    var reduced: Boolean = false
    /** HyperOH's motion profile (set by the store): shorter tweens and firmer springs on weaker phones. */
    var durationScale: Float = 1f
    var stiffnessScale: Float = 1f
    private fun k(stiffness: Float) = stiffness * stiffnessScale

    fun <T> settle(): FiniteAnimationSpec<T> = if (reduced) snap() else spring(dampingRatio = 0.58f, stiffness = k(300f))
    fun <T> rise(): FiniteAnimationSpec<T> = if (reduced) snap() else spring(dampingRatio = 0.78f, stiffness = k(420f))
    fun <T> land(): FiniteAnimationSpec<T> = if (reduced) snap() else spring(dampingRatio = 0.55f, stiffness = k(520f))
    fun <T> round(): FiniteAnimationSpec<T> = if (reduced) snap() else spring(dampingRatio = 0.7f, stiffness = k(650f))
    fun <T> snapSpring(): FiniteAnimationSpec<T> = if (reduced) snap() else spring(dampingRatio = 0.6f, stiffness = k(900f))
    fun <T> thread(): FiniteAnimationSpec<T> = if (reduced) snap() else spring(dampingRatio = 0.75f, stiffness = k(117f))
    fun <T> fade(ms: Int = STANDARD): FiniteAnimationSpec<T> = tween((ms * (if (reduced) 0.4f else durationScale)).toInt(), easing = Ease)
    fun <T> expand(): FiniteAnimationSpec<T> = if (reduced) tween(120) else tween((EXPAND * durationScale).toInt(), easing = Ease)

    /** Stagger delay for item [index] (used by the icon material transformation). */
    fun stagger(index: Int, step: Int = 18, max: Int = 360): Int =
        if (reduced) 0 else (index * step * durationScale).toInt().coerceAtMost((max * durationScale).toInt())
}

@Suppress("unused")
fun <T> AnimationSpec<T>.orSnap(reduced: Boolean): AnimationSpec<T> = if (reduced) snap() else this
