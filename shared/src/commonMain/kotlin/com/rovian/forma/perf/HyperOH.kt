package com.rovian.forma.perf

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * HyperOH: Rovian's frame-pacing engine, built for Android 8 (API 26–27) phones and tablets and harmless above.
 *
 * Four parts (see the HyperOH spec in the project record):
 * - Touch: the launcher's pagers and grids keep input work allocation-free (Forma's own gesture code).
 * - Motion: shorter, firmer motion on weaker tiers ([MotionProfile]), and the frame guard below, which drops
 *   decoration (ambient light, parallax, dimensional icons, shadows) while frames run over budget, never layout.
 * - Cache: icons decoded at the size they're shown at, a cache sized to the phone, trimmed under memory pressure.
 * - Launch: apps open from the icon you tapped, and work that follows a return Home waits a beat so the closing
 *   animation gets the frames.
 *
 * The platform picks the [tier] at start and feeds rendered frame times to [onFrame].
 */
enum class HyperTier(val label: String, val blurb: String) {
    LEGACY("Legacy", "2 GB of memory or less: lighter icons, firmer and shorter motion"),
    BALANCED("Balanced", "Android 8 with 3 to 4 GB: tuned motion and icon sizes"),
    PERFORMANCE("Performance", "Everything on; HyperOH only guards the frame budget"),
}

data class MotionProfile(
    /** Multiplies tween durations (fades, expands, staggers). */
    val durationScale: Float,
    /** Multiplies spring stiffness, so springs settle sooner. Damping is unchanged: the feel stays Rovian's. */
    val stiffnessScale: Float,
    /** Largest edge, in pixels, an icon layer is decoded at (capped again to the slot it's shown in). */
    val iconPx: Int,
    /** Icon cache budget. */
    val iconCacheMb: Int,
    /** How long work after a return Home waits, so the app-closing animation isn't starved. */
    val postResumeDelayMs: Long,
    /** Share of slow frames in a 60-frame window that counts as falling behind. */
    val slowShare: Float,
)

object HyperOH {
    fun profileFor(tier: HyperTier): MotionProfile = when (tier) {
        HyperTier.LEGACY -> MotionProfile(durationScale = 0.8f, stiffnessScale = 1.3f, iconPx = 144, iconCacheMb = 24, postResumeDelayMs = 420, slowShare = 0.15f)
        HyperTier.BALANCED -> MotionProfile(durationScale = 0.9f, stiffnessScale = 1.15f, iconPx = 176, iconCacheMb = 40, postResumeDelayMs = 300, slowShare = 0.2f)
        HyperTier.PERFORMANCE -> MotionProfile(durationScale = 1f, stiffnessScale = 1f, iconPx = 192, iconCacheMb = 64, postResumeDelayMs = 0, slowShare = 0.25f)
    }

    /** Detected at start by the platform. */
    var tier by mutableStateOf(HyperTier.PERFORMANCE)
    /** Off: Forma behaves as before HyperOH (the person's switch, or safe mode after repeated crashes). */
    var enabled by mutableStateOf(true)
    /** Set when Forma crashed twice in a short time: HyperOH stands down until the next update. */
    var safeMode by mutableStateOf(false)

    val active: Boolean get() = enabled && !safeMode
    val profile: MotionProfile get() = if (active) profileFor(tier) else profileFor(HyperTier.PERFORMANCE)

    // ---- frame guard -------------------------------------------------------------------------------------------

    /** True while frames run over budget: decoration is dropped until they recover. */
    var lightened by mutableStateOf(false)
        private set
    /** How many times the guard stepped in this session (shown in Settings, logged by the platform). */
    var interventions by mutableStateOf(0)
        private set

    /** What the guard has decided; it reaches the screen only through [settle], once nothing is moving. */
    @Volatile private var wanted = false

    /**
     * Applies the guard's decision. The platform calls this once frames have stopped for a moment: changing effects
     * redraws the whole screen, which must never happen in the middle of a swipe or an animation.
     */
    fun settle() {
        if (!active) wanted = false
        if (wanted != lightened) { lightened = wanted; if (wanted) interventions++ }
    }

    private const val WINDOW = 60
    private var frames = 0
    private var slow = 0
    private var badWindows = 0
    private var goodWindows = 0
    private var budgetMs = 1000f / 60f

    fun setRefreshRate(hz: Float) { if (hz in 20f..240f) budgetMs = 1000f / hz }

    /**
     * One rendered frame took [totalMs] (input to swap). No allocation: called for every frame from a frame-metrics
     * thread, so it only counts; the state flips at most once per 60-frame window.
     */
    fun onFrame(totalMs: Float) {
        if (!active) { wanted = false; return }
        frames++
        if (totalMs > budgetMs * 1.5f) slow++
        if (frames < WINDOW) return
        val share = slow.toFloat() / frames
        frames = 0; slow = 0
        val p = profile
        if (share > p.slowShare) {
            goodWindows = 0
            if (++badWindows >= 2) wanted = true
        } else if (share < 0.05f) {
            badWindows = 0
            if (wanted && ++goodWindows >= 4) { wanted = false; goodWindows = 0 }
        } else {
            badWindows = 0; goodWindows = 0
        }
    }

    /** Pure check for tests: how a run of frame times would leave the guard. */
    internal fun resetGuard() { frames = 0; slow = 0; badWindows = 0; goodWindows = 0; wanted = false; lightened = false; interventions = 0; budgetMs = 1000f / 60f }

    /** Tier from the phone's memory and Android version (the platform passes what it knows). */
    fun tierFor(totalMemBytes: Long, lowRam: Boolean, sdk: Int): HyperTier {
        val gb = totalMemBytes / (1024.0 * 1024 * 1024)
        return when {
            lowRam || (totalMemBytes > 0 && gb <= 2.2) -> HyperTier.LEGACY
            sdk in 1..27 || (totalMemBytes > 0 && gb <= 4.5) -> HyperTier.BALANCED
            else -> HyperTier.PERFORMANCE
        }
    }
}
