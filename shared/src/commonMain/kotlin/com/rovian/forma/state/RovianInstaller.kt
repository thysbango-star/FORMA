package com.rovian.forma.state

import androidx.compose.runtime.mutableStateMapOf
import com.rovian.forma.model.RovianApp
import com.rovian.forma.platform.FormaPlatform
import com.rovian.forma.platform.GetState
import com.rovian.forma.platform.GetStep
import com.rovian.forma.platform.GitHubApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Gets Rovian apps from their GitHub releases and installs them, one state per app, so the App library can show
 * each one's progress. The platform does the work: it downloads the newest release, checks the file against the
 * SHA-256 GitHub published and that it's the app it says it is, then hands it to Android's installer.
 */
class RovianInstaller(private val platform: FormaPlatform, private val scope: CoroutineScope) {
    private val states = mutableStateMapOf<String, GetState>()

    fun state(app: RovianApp): GetState = states[app.id] ?: GetState()

    /** This Android is new enough for it (always true off Android). */
    fun supported(app: RovianApp): Boolean = platform.androidSdk == 0 || platform.androidSdk >= app.minSdk

    /** It has releases Forma can install, this device can install apps, and its Android is new enough. */
    fun canGet(app: RovianApp): Boolean = app.repo != null && app.asset != null && platform.canInstallApps && supported(app)

    /** Android's version name for an API level, for "Needs Android 10". */
    fun androidName(sdk: Int): String = when (sdk) {
        26 -> "8"; 27 -> "8.1"; 28 -> "9"; 29 -> "10"; 30 -> "11"; 31 -> "12"; 32 -> "12L"; 33 -> "13"; 34 -> "14"; 35 -> "15"
        else -> "$sdk"
    }

    /** Downloads, checks and installs [app]. From [GetStep.ALLOW] or [GetStep.READY] it goes straight to installing. */
    fun get(app: RovianApp) {
        val repo = app.repo ?: return
        val asset = app.asset ?: return
        val now = state(app)
        if (now.step == GetStep.LOOKING || now.step == GetStep.DOWNLOADING || now.step == GetStep.INSTALLING) return
        val gh = GitHubApp(app.name, repo, asset, app.packageName)
        scope.launch {
            val ready = now.step == GetStep.ALLOW || now.step == GetStep.READY || platform.downloadApp(gh) { states[app.id] = it }
            if (ready) platform.installApp(gh) { states[app.id] = it }
        }
    }

    /** Forgets a finished or failed attempt, once the app is installed or the person moves on. */
    fun clear(app: RovianApp) { states.remove(app.id) }
}
