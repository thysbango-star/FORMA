package com.rovian.forma.design

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sin

/**
 * UI 27 motion (RovianMotion.kt).
 *
 * The tokens are the UI 27 spec. The helpers below them are what makes motion feel alive rather
 * than played back: every spatial move is a spring that starts from where things are now and
 * keeps the finger's speed when it is let go (interruptible, velocity hand-off), drags follow
 * the finger 1:1 and stretch past their limits (rubber band), and "thinking" states drift on
 * layered, non-repeating waves instead of a linear loop.
 *
 * Inspiration: Apple's "Designing Fluid Interfaces" principles (respond instantly, stay
 * interruptible, hand velocity from the gesture to the animation, project momentum), and the way
 * Siri's orb listens, pulses and morphs.
 */
object RovianMotion {
    /** Durations in milliseconds. */
    object Duration {
        const val Instant = 100
        const val Quick = 160
        const val Standard = 240
        const val Expressive = 320
        const val Spatial = 420
        const val Immersive = 500
    }

    object Ease {
        val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
        val Enter: Easing = CubicBezierEasing(0f, 0f, 0.2f, 1f)
        val Exit: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)
        val Linear: Easing = LinearEasing
    }

    /** Spring tokens from the UI 27 spec. */
    data class SpringToken(val name: String, val dampingRatio: Float, val stiffness: Float) {
        fun <T> spec(visibilityThreshold: T? = null): SpringSpec<T> =
            spring(dampingRatio = dampingRatio, stiffness = stiffness, visibilityThreshold = visibilityThreshold)
    }

    val Soft = SpringToken("Soft", 0.90f, 350f)
    val Standard = SpringToken("Standard", 0.85f, 500f)
    val Firm = SpringToken("Firm", 0.95f, 700f)
    val springs = listOf(Soft, Standard, Firm)

    // Named animations (UI 27 spec).
    const val AppOpenMs = 280
    const val AppOpenScaleFrom = 0.94f
    const val PanelMs = 320
    const val PanelRiseDp = 16f
    const val PanelScaleFrom = 0.97f
    const val CentreMs = 360
    const val CentreBackgroundScale = 0.985f
    const val ButtonPressScale = 0.97f
    const val ButtonPressMs = 90
    const val ButtonReleaseMs = 180
    const val ThemeChangeMs = 450

    // Spatial limits.
    const val MaxTiltDegrees = 2f
    const val MaxParallaxDp = 6f

    fun <T> tweenOf(ms: Int, easing: Easing = Ease.Standard, reduced: Boolean = false): FiniteAnimationSpec<T> =
        if (reduced) tween(Duration.Quick, easing = Ease.Standard) else tween(ms, easing = easing)

    fun <T> springOf(token: SpringToken, reduced: Boolean = false): FiniteAnimationSpec<T> =
        if (reduced) snap() else token.spec()

    /**
     * Where a flick will come to rest (Apple's projection), so a release can pick its target from
     * the finger's speed instead of its position alone. Velocity in px/s.
     */
    fun project(velocity: Float, decelerationRate: Float = 0.998f): Float =
        (velocity / 1000f) * decelerationRate / (1f - decelerationRate)

    /**
     * Rubber band: past a limit, movement shrinks the further you pull, like iOS scroll views.
     * [overshoot] is how far past the limit the finger is; [dimension] the size of the container.
     */
    fun rubberBand(overshoot: Float, dimension: Float, coefficient: Float = 0.55f): Float {
        if (dimension <= 0f) return 0f
        val x = abs(overshoot)
        return sign(overshoot) * (1f - 1f / (x * coefficient / dimension + 1f)) * dimension
    }

    /**
     * A smooth, non-repeating wave in -1..1. Layers incommensurate sines so loops never visibly
     * restart (the "alive" drift used by glows, orbs and the generation box).
     */
    fun organic(t: Float, seed: Float = 0f): Float {
        val a = sin(t * 0.91f + seed * 1.7f)
        val b = sin(t * 1.37f + seed * 3.1f + 1.3f)
        val c = sin(t * 0.53f + seed * 0.7f + 2.1f)
        return (a * 0.5f + b * 0.3f + c * 0.2f)
    }

    const val TwoPi = (2 * PI).toFloat()
}

/** Reduced motion for the UI 27 components (follows the system setting and Forma's own). */
val LocalRovianReducedMotion = staticCompositionLocalOf { false }

/**
 * Seconds since this composable appeared, advanced on every frame. Stays still under reduced
 * motion. Driven by the frame clock, so it is deterministic when rendered offscreen (films).
 */
@Composable
fun rememberLivingTime(running: Boolean = true): State<Float> {
    val reduced = LocalRovianReducedMotion.current
    val t = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running, reduced) {
        if (!running || reduced) return@LaunchedEffect
        var start = -1L
        val base = t.floatValue
        while (true) {
            withFrameNanos { now ->
                if (start < 0) start = now
                t.floatValue = base + (now - start) / 1_000_000_000f
            }
        }
    }
    return t
}

/**
 * UI 27 button press: shrinks to 0.97 in 90 ms when touched, and springs back when released.
 * The release is a spring, so a quick tap that lets go mid-press never jumps.
 */
@Composable
fun Modifier.pressScale(source: InteractionSource, enabled: Boolean = true): Modifier {
    val pressed by source.collectIsPressedAsState()
    val reduced = LocalRovianReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduced) RovianMotion.ButtonPressScale else 1f,
        animationSpec = if (pressed) tween(RovianMotion.ButtonPressMs, easing = RovianMotion.Ease.Standard)
        else spring(dampingRatio = RovianMotion.Firm.dampingRatio, stiffness = 900f),
        label = "press",
    )
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
}
