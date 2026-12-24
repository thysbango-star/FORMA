package com.rovian.bootup

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings

/** A fact about the phone, read from Android. Nothing here is estimated or made up. */
data class Fact(val label: String, val value: String)

data class Battery(val percent: Int, val charging: Boolean, val health: String?, val tempC: Float?)

object Device {
    fun model() = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

    fun android(): String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" +
        (Build.VERSION.SECURITY_PATCH.takeIf { it.isNotBlank() }?.let { ", security patch $it" } ?: "")

    fun memory(ctx: Context): Pair<Long, Long> {
        val mi = ActivityManager.MemoryInfo(); ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
        return mi.availMem to mi.totalMem
    }

    fun storage(): Pair<Long, Long> = StatFs(Environment.getDataDirectory().path).let { it.availableBytes to it.totalBytes }

    fun battery(ctx: Context): Battery? {
        val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0) return null
        val status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        // Android's own word for battery health, only when it gives one: no invented percentages.
        val health = when (b.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Needs replacing"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Too cold"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Fault reported"
            else -> null
        }
        val temp = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }?.let { it / 10f }
        return Battery(level * 100 / scale.coerceAtLeast(1), status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL, health, temp)
    }

    fun uptime(): String {
        val m = SystemClock.elapsedRealtime() / 60_000L
        return when {
            m < 60 -> "$m min"
            m < 48 * 60 -> "${m / 60} h ${m % 60} min"
            else -> "${m / (24 * 60)} days"
        }
    }

    fun apps(ctx: Context): Pair<Int, Int> {
        val all = ctx.packageManager.getInstalledApplications(0)
        return all.size to all.count { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
    }

    /** Apps that ask Android to wake them after a restart (they hold the boot-completed permission). */
    fun startsWithPhone(ctx: Context): List<Pair<String, String>> = try {
        ctx.packageManager.getPackagesHoldingPermissions(arrayOf(Manifest.permission.RECEIVE_BOOT_COMPLETED), 0)
            .filter { it.applicationInfo != null && it.applicationInfo!!.flags and ApplicationInfo.FLAG_SYSTEM == 0 && it.packageName != ctx.packageName }
            .map { it.packageName to it.applicationInfo!!.loadLabel(ctx.packageManager).toString() }
            .sortedBy { it.second.lowercase() }
    } catch (_: Throwable) { emptyList() }

    fun animationScale(ctx: Context): Float = runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f)
}

/** One thing that could make the phone better, with what it changes, why, whether it can be undone, and what it needs. */
data class Recommendation(
    val title: String,
    val what: String,
    val why: String,
    val reversible: String,
    val permissions: String,
    val action: String,
    val intent: (Context) -> Intent,
)

object Recommendations {
    fun build(ctx: Context): List<Recommendation> {
        val list = mutableListOf<Recommendation>()
        val (free, total) = Device.storage()
        if (total > 0 && free.toDouble() / total < 0.15) list += Recommendation(
            "Free up storage", "Opens Android's storage settings, where you choose what to remove.",
            "Only ${Checks.gb(free)} of ${Checks.gb(total)} is free. Android 8 slows down and can't install updates when storage runs low.",
            "Depends on what you remove: Android asks before deleting anything.", "None", "Open storage") { Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) }
        val updates = StartupPrefs(ctx).updatesAvailable
        if (updates > 0) list += Recommendation(
            if (updates == 1) "1 Rovian update ready" else "$updates Rovian updates ready", "Opens Soreno, where you install the updates.",
            "Newer builds of your Rovian apps were published after you installed them.", "Yes: Soreno keeps the version history on GitHub.",
            "None", "Open Soreno") { c -> c.packageManager.getLaunchIntentForPackage("com.rovian.soreno") ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/thysbango-star/Soreno/releases")) }
        val scale = Device.animationScale(ctx)
        if (scale >= 1f) list += Recommendation(
            "Faster animations", "Animation duration scale from ${fmt(scale)}x to 0.5x, in Developer options.",
            "Opening and closing apps feels twice as quick on Android 8, with the same motion.", "Yes: set it back to 1x in the same place.",
            "Developer options must be on (Settings, About phone, tap Build number seven times).", "Open developer options") { Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) }
        val starters = Device.startsWithPhone(ctx)
        if (starters.isNotEmpty()) list += Recommendation(
            "${starters.size} apps start with your phone", "Lets you stop apps you rarely use from running in the background, one at a time, in their App info.",
            "Every app that wakes after a restart uses memory and battery. Stopping the ones you don't need makes Android 8 start faster.",
            "Yes: allow it again in the same screen.", "None", "Review apps") { Intent(Settings.ACTION_APPLICATION_SETTINGS) }
        list += Recommendation(
            "Background battery use", "Opens Android's battery optimisation list, where you choose which apps may run unrestricted.",
            "Apps left unrestricted can drain the battery and slow the phone.", "Yes: change it back in the same list.", "None", "Open battery settings") { Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) }
        return list
    }

    private fun fmt(f: Float) = if (f == f.toInt().toFloat()) f.toInt().toString() else f.toString()
}
