package com.rovian.bootup

import android.app.KeyguardManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * The Rovian startup, full screen, after Android has started. It waits until the phone is unlocked and this screen
 * is actually in front, so the animation is seen rather than playing behind the lock screen.
 */
class StartupActivity : ComponentActivity() {
    private val playing = mutableStateOf(false)
    private val prefs by lazy { StartupPrefs(this) }
    private var started = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Long after a restart (someone left the phone locked for a while), a startup would only surprise them.
        if (Checks.minutesSinceBoot() > 20 && intent?.getBooleanExtra("preview", false) != true) { finish(); return }
        setContent {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                if (playing.value) StartupSequence(Modifier.fillMaxSize()) { summary, ms ->
                    prefs.lastPlayed = System.currentTimeMillis(); prefs.lastDurationMs = ms; prefs.lastSummary = summary
                    prefs.attemptOpen = false
                    android.util.Log.i("BootUp", "startup finished in $ms ms: $summary")
                    finish()
                    @Suppress("DEPRECATION") overridePendingTransition(0, android.R.anim.fade_out)
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        if (hasFocus && !locked && !playing.value) {
            prefs.attemptOpen = true   // cleared when it ends; still set at the next boot means it never finished
            started = System.currentTimeMillis()
            playing.value = true
            android.util.Log.i("BootUp", "startup playing, ${Checks.minutesSinceBoot()} min after boot")
        }
    }

    override fun onStop() {
        super.onStop()
        // Leaving it (Home, a call) isn't a failure: only a startup that never got to run its course counts.
        if (playing.value) { prefs.attemptOpen = false; finish() }
    }
}
