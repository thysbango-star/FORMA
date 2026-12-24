package com.rovian.bootup

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

/**
 * What the Rovian startup is set to. BootUp never touches Android's own boot animation: the Rovian startup only
 * plays after Android has finished starting, so it can't stop the phone from starting.
 */
enum class StartupState(val label: String) {
    OFF("Off"),
    ON("On: plays after each restart"),
    /** Two starts in a row didn't finish (the phone was switched off mid-way, or BootUp stopped). It waits for you. */
    PAUSED("Paused after two unfinished starts"),
}

/** The decision taken when Android reports that it has finished starting. Pure, so it can be tested. */
object StartupGuard {
    const val MAX_UNFINISHED = 2

    data class Boot(val state: StartupState, val unfinished: Int, val play: Boolean, val notifyPaused: Boolean)

    /**
     * [lastAttemptOpen] means the previous startup began but never reached its end. Two of those in a row pause the
     * startup until the person turns it back on; a finished startup resets the count.
     */
    fun onBoot(state: StartupState, unfinished: Int, lastAttemptOpen: Boolean): Boot {
        if (state != StartupState.ON) return Boot(state, unfinished, play = false, notifyPaused = false)
        val count = if (lastAttemptOpen) unfinished + 1 else 0
        return if (count >= MAX_UNFINISHED) Boot(StartupState.PAUSED, count, play = false, notifyPaused = true)
        else Boot(StartupState.ON, count, play = true, notifyPaused = false)
    }
}

class StartupPrefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("bootup", Context.MODE_PRIVATE)
    var state: StartupState
        get() = StartupState.entries.firstOrNull { it.name == p.getString("state", null) } ?: StartupState.OFF
        set(v) { p.edit().putString("state", v.name).commit() }   // written at once: a restart may follow
    var unfinished: Int
        get() = p.getInt("unfinished", 0)
        set(v) = p.edit().putInt("unfinished", v).apply()
    /** Set when a startup begins playing, cleared when it ends. Still set at the next boot = it didn't finish. */
    var attemptOpen: Boolean
        get() = p.getBoolean("attemptOpen", false)
        set(v) { p.edit().putBoolean("attemptOpen", v).commit() }   // written at once: the phone may switch off next
    var lastPlayed: Long
        get() = p.getLong("lastPlayed", 0L)
        set(v) = p.edit().putLong("lastPlayed", v).apply()
    var lastDurationMs: Long
        get() = p.getLong("lastDuration", 0L)
        set(v) = p.edit().putLong("lastDuration", v).apply()
    var lastSummary: String
        get() = p.getString("lastSummary", "") ?: ""
        set(v) = p.edit().putString("lastSummary", v).apply()
    var updatesAvailable: Int
        get() = p.getInt("updates", 0)
        set(v) = p.edit().putInt("updates", v).apply()
}

/** Android has finished starting. If the Rovian startup is on, show it now (after Android's own boot, never instead of it). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = StartupPrefs(ctx)
        val d = StartupGuard.onBoot(prefs.state, prefs.unfinished, prefs.attemptOpen)
        prefs.state = d.state; prefs.unfinished = d.unfinished; prefs.attemptOpen = false
        android.util.Log.i("BootUp", "Android finished starting: startup ${d.state}, play=${d.play}, unfinished=${d.unfinished}")
        if (d.notifyPaused) Startup.notifyPaused(ctx)
        if (d.play) Startup.show(ctx)
    }
}

object Startup {
    private const val CHANNEL = "startup"

    /** Android 8 and 9 let BootUp open the startup itself; Android 10+ only through a full-screen notification. */
    fun show(ctx: Context) {
        val i = Intent(ctx, StartupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        if (Build.VERSION.SDK_INT < 29) { runCatching { ctx.startActivity(i) }; return }
        channel(ctx)
        val pi = PendingIntent.getActivity(ctx, 1, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = android.app.Notification.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_stat_rovian)
            .setContentTitle("Rovian is ready").setContentText("Tap to see the Rovian startup.")
            .setContentIntent(pi).setFullScreenIntent(pi, true).setAutoCancel(true).setCategory(android.app.Notification.CATEGORY_STATUS).build()
        runCatching { ctx.getSystemService(NotificationManager::class.java).notify(1, n) }
    }

    fun notifyPaused(ctx: Context) {
        channel(ctx)
        val pi = PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = android.app.Notification.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_stat_rovian)
            .setContentTitle("BootUp paused the Rovian startup")
            .setContentText("It didn't finish twice in a row. Your phone started normally. Turn it back on in BootUp.")
            .setStyle(android.app.Notification.BigTextStyle().bigText("The Rovian startup didn't finish twice in a row, so BootUp paused it. Your phone started normally, with its own boot animation. You can turn the Rovian startup back on in BootUp."))
            .setContentIntent(pi).setAutoCancel(true).build()
        runCatching { ctx.getSystemService(NotificationManager::class.java).notify(2, n) }
    }

    private fun channel(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Rovian startup", NotificationManager.IMPORTANCE_HIGH).apply { description = "The startup after a restart, and news about it." })
    }
}

/** One real check the startup runs while it plays. Nothing here is decorative: each line reports what it found. */
data class Check(val title: String, val result: String, val warn: Boolean = false)

object Checks {
    /** Apps on the phone that open from the launcher. */
    fun apps(ctx: Context): Check {
        val n = ctx.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }.distinct().size
        return Check("Your apps", "$n apps checked")
    }

    fun storage(): Check {
        val s = StatFs(Environment.getDataDirectory().path)
        val free = s.availableBytes; val total = s.totalBytes
        val low = total > 0 && free.toDouble() / total < 0.10
        return Check("Storage", "${gb(free)} free of ${gb(total)}", warn = low)
    }

    fun battery(ctx: Context): Check? {
        val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0) return null
        val pct = level * 100 / scale.coerceAtLeast(1)
        val charging = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1).let { it == BatteryManager.BATTERY_STATUS_CHARGING || it == BatteryManager.BATTERY_STATUS_FULL }
        return Check("Battery", "$pct%" + if (charging) ", charging" else "", warn = pct <= 15 && !charging)
    }

    /**
     * Newer builds of the Rovian apps on this phone: a release file published after the app was last installed or
     * updated. Asks GitHub's public release lists; gives up quietly if the network isn't up yet.
     */
    fun updates(ctx: Context): Check {
        val apps = RovianApps.installed(ctx)
        if (apps.isEmpty()) return Check("Rovian apps", "None installed yet")
        var newer = 0; var reached = 0
        for (a in apps) {
            val published = runCatching { newestAssetTime(a.repo, a.asset) }.getOrNull() ?: continue
            reached++
            if (published > a.installedAt + 10 * 60_000L) newer++
        }
        StartupPrefs(ctx).updatesAvailable = newer
        return when {
            reached == 0 -> Check("Rovian apps", "${apps.size} installed; couldn't check for updates yet")
            newer == 0 -> Check("Rovian apps", "${apps.size} installed, all up to date")
            else -> Check("Rovian apps", if (newer == 1) "1 update ready in Soreno" else "$newer updates ready in Soreno", warn = true)
        }
    }

    private fun newestAssetTime(repo: String, asset: String): Long? {
        val c = (URL("https://api.github.com/repos/$repo/releases?per_page=5").openConnection() as HttpURLConnection).apply {
            connectTimeout = 2500; readTimeout = 3000
            setRequestProperty("Accept", "application/vnd.github+json"); setRequestProperty("User-Agent", "RovianBootUp/0.1")
        }
        if (c.responseCode !in 200..299) return null
        val a = JSONArray(c.inputStream.bufferedReader().use { it.readText() })
        var best: Long? = null
        for (i in 0 until a.length()) {
            val assets = a.getJSONObject(i).optJSONArray("assets") ?: continue
            for (j in 0 until assets.length()) {
                val f = assets.getJSONObject(j)
                if (f.optString("name") != asset) continue
                val t = runCatching { Instant.parse(f.optString("updated_at")).toEpochMilli() }.getOrNull() ?: continue
                if (best == null || t > best) best = t
            }
        }
        return best
    }

    fun gb(bytes: Long): String {
        val tenths = (bytes * 10 / (1024L * 1024 * 1024)).toInt()
        return "${tenths / 10}.${tenths % 10} GB"
    }

    /** Minutes since Android finished starting (time since the kernel booted, which is within seconds of it). */
    fun minutesSinceBoot() = SystemClock.elapsedRealtime() / 60_000L
}

object RovianApps {
    data class App(val name: String, val pkg: String, val repo: String, val asset: String, val installedAt: Long)

    private val known = listOf(
        Triple("Forma", "com.rovian.forma", "thysbango-star/FORMA" to "Rovian-Forma.apk"),
        Triple("Nebula", "com.nebula.assistant", "thysbango-star/nebula" to "Nebula.apk"),
        Triple("Soreno", "com.rovian.soreno", "thysbango-star/Soreno" to "Soreno.apk"),
        Triple("Rovian Defender", "os.rovian.defender", "thysbango-star/Nude" to "RovianDefender.apk"),
        Triple("Nude Browser", "os.nude.browser", "thysbango-star/Nude" to "Nude-Android.apk"),
        Triple("PassGate", "os.rovian.passgate", "thysbango-star/Nude" to "PassGate.apk"),
        Triple("BootUp", "com.rovian.bootup", "thysbango-star/FORMA" to "Rovian-BootUp.apk"),
        Triple("Rovian Workspace", "com.rovian.workspace", "thysbango-star/FORMA" to "Rovian-Workspace.apk"),
        Triple("The Space", "com.rovian.space", "thysbango-star/FORMA" to "Rovian-The-Space.apk"),
    )

    fun installed(ctx: Context): List<App> = known.mapNotNull { (name, pkg, rel) ->
        val info = try { ctx.packageManager.getPackageInfo(pkg, 0) } catch (_: PackageManager.NameNotFoundException) { null } ?: return@mapNotNull null
        App(name, pkg, rel.first, rel.second, info.lastUpdateTime)
    }
}
