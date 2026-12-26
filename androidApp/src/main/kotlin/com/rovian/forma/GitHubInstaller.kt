package com.rovian.forma

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.rovian.forma.platform.GetState
import com.rovian.forma.platform.GetStep
import com.rovian.forma.platform.GitHubApp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Fetches an app's newest GitHub release and installs it through Android's own installer. This is how Soreno,
 * Rovian's app store, comes with Forma.
 *
 * Checks before anything is installed: the file's SHA-256 must match the digest GitHub published for it (when a
 * release has one), it must be no larger than [MAX_BYTES], and Android must read it as the expected package.
 * Android then shows its own install confirmation, which the person approves.
 */
object GitHubInstaller {
    private const val MAX_BYTES = 200L * 1024 * 1024
    private val results = ConcurrentHashMap<Int, CompletableDeferred<String?>>()

    private fun dir(ctx: Context) = File(ctx.cacheDir, "apps").apply { mkdirs() }
    private fun apk(ctx: Context, app: GitHubApp) = File(dir(ctx), "${app.packageName}.apk")
    private fun stamp(ctx: Context, app: GitHubApp) = File(dir(ctx), "${app.packageName}.ok")

    suspend fun download(ctx: Context, app: GitHubApp, report: (GetState) -> Unit): Boolean = withContext(Dispatchers.IO) {
        report(GetState(GetStep.LOOKING))
        val release = runCatching { newest(app) }.getOrNull()
        if (release == null) {
            report(GetState(GetStep.FAILED, error = "Couldn't reach GitHub. Check your connection and try again."))
            return@withContext false
        }
        val (url, size, digest) = release
        if (size > MAX_BYTES) { report(GetState(GetStep.FAILED, error = "${app.name} is larger than expected, so Forma didn't download it.")); return@withContext false }
        val file = apk(ctx, app); val ok = stamp(ctx, app)
        // Already downloaded and checked (for example while you were choosing a theme): nothing to fetch.
        if (file.exists() && ok.exists() && ok.readText() == "$url|$digest" && file.length() == size) {
            report(GetState(GetStep.READY, size, size)); return@withContext true
        }
        ok.delete()
        val part = File(dir(ctx), "${app.packageName}.part")
        val sha = MessageDigest.getInstance("SHA-256")
        try {
            val c = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 20_000; instanceFollowRedirects = true
                setRequestProperty("User-Agent", "RovianForma/1.0")
            }
            if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
            val total = c.contentLengthLong.takeIf { it > 0 } ?: size
            var done = 0L; var last = 0L
            c.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        out.write(buf, 0, n); sha.update(buf, 0, n); done += n
                        if (done > MAX_BYTES) error("too large")
                        if (done - last > 256 * 1024 || done == total) { last = done; report(GetState(GetStep.DOWNLOADING, done, total)) }
                    }
                }
            }
        } catch (e: Throwable) {
            part.delete()
            report(GetState(GetStep.FAILED, error = "The download stopped. Try again when you're connected."))
            return@withContext false
        }
        val hex = sha.digest().joinToString("") { "%02x".format(it) }
        if (digest != null && !digest.equals("sha256:$hex", ignoreCase = true)) {
            part.delete()
            report(GetState(GetStep.FAILED, error = "The file didn't match the one GitHub published, so Forma threw it away."))
            return@withContext false
        }
        @Suppress("DEPRECATION")
        val info = ctx.packageManager.getPackageArchiveInfo(part.path, 0)
        if (info == null) {
            part.delete()
            report(GetState(GetStep.FAILED, error = "This version of Android can't open ${app.name}. It may need a newer one."))
            return@withContext false
        }
        if (info.packageName != app.packageName) {
            part.delete()
            report(GetState(GetStep.FAILED, error = "That file isn't ${app.name}, so Forma threw it away."))
            return@withContext false
        }
        file.delete(); part.renameTo(file); ok.writeText("$url|$digest")
        report(GetState(GetStep.READY, file.length(), file.length()))
        true
    }

    suspend fun install(ctx: Context, app: GitHubApp, report: (GetState) -> Unit) = withContext(Dispatchers.IO) {
        val file = apk(ctx, app)
        if (!file.exists() || !stamp(ctx, app).exists()) { report(GetState(GetStep.FAILED, error = "Download ${app.name} first.")); return@withContext }
        val pm = ctx.packageManager
        if (!pm.canRequestPackageInstalls()) {
            // Android asks once whether Forma may install apps. Wait (up to five minutes) for the switch.
            report(GetState(GetStep.ALLOW))
            withContext(Dispatchers.Main) {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            val allowed = withTimeoutOrNull(5 * 60_000L) { while (!pm.canRequestPackageInstalls()) delay(500); true } ?: false
            if (!allowed) { report(GetState(GetStep.FAILED, error = "Forma needs your OK to install apps. Try again when you're ready.")); return@withContext }
            // Bring Forma back in front so Android's install question appears over it.
            withContext(Dispatchers.Main) {
                runCatching { ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)?.let { ctx.startActivity(it) } }
            }
        }
        report(GetState(GetStep.INSTALLING))
        val error = try {
            val installer = pm.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(app.packageName)
                setSize(file.length())
            }
            val id = installer.createSession(params)
            val done = CompletableDeferred<String?>().also { results[id] = it }
            installer.openSession(id).use { session ->
                session.openWrite("base.apk", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) }; session.fsync(out) }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val pi = PendingIntent.getBroadcast(ctx, id, Intent(ctx, InstallResultReceiver::class.java).putExtra(EXTRA_ID, id), flags)
                session.commit(pi.intentSender)
            }
            // The person answers Android's question; give them time. (A null answer means it worked.)
            val answer = withTimeoutOrNull(10 * 60_000L) { listOf(done.await()) }
            if (answer == null) { results.remove(id); "Android didn't finish installing ${app.name}." } else answer.first()
        } catch (e: Throwable) {
            "Android couldn't install ${app.name}."
        }
        if (error == null) {
            file.delete(); stamp(ctx, app).delete()
            report(GetState(GetStep.DONE))
        } else report(GetState(GetStep.FAILED, error = error))
    }

    /** The newest release with [GitHubApp.asset]: download URL, size, and GitHub's digest ("sha256:…") if it has one. */
    private fun newest(app: GitHubApp): Triple<String, Long, String?>? {
        val c = (URL("https://api.github.com/repos/${app.repo}/releases?per_page=10").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000; readTimeout = 10000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "RovianForma/1.0")
        }
        if (c.responseCode !in 200..299) return null
        val releases = JSONArray(c.inputStream.bufferedReader().use { it.readText() })
        for (i in 0 until releases.length()) {
            val r = releases.getJSONObject(i)
            if (r.optBoolean("draft")) continue
            val assets = r.optJSONArray("assets") ?: continue
            for (j in 0 until assets.length()) {
                val a = assets.getJSONObject(j)
                if (a.optString("name") != app.asset) continue
                val url = a.optString("browser_download_url").takeIf { it.startsWith("https://github.com/") } ?: continue
                return Triple(url, a.optLong("size"), a.optString("digest").takeIf { it.startsWith("sha256:") })
            }
        }
        return null
    }

    internal const val EXTRA_ID = "com.rovian.forma.INSTALL_ID"

    internal fun finish(id: Int, error: String?) { results.remove(id)?.complete(error) }
}

/** Android reports each install here: it asks the person (we show its screen), then says whether it worked. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(GitHubInstaller.EXTRA_ID, -1)
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else intent.getParcelableExtra(Intent.EXTRA_INTENT)
                if (confirm == null) GitHubInstaller.finish(id, "Android couldn't show its install question.")
                else runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { GitHubInstaller.finish(id, "Android couldn't show its install question.") }
            }
            PackageInstaller.STATUS_SUCCESS -> GitHubInstaller.finish(id, null)
            PackageInstaller.STATUS_FAILURE_ABORTED -> GitHubInstaller.finish(id, "Install cancelled. Tap Get to try again.")
            PackageInstaller.STATUS_FAILURE_STORAGE -> GitHubInstaller.finish(id, "Not enough space on your phone.")
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> GitHubInstaller.finish(id, "This phone can't run that version.")
            PackageInstaller.STATUS_FAILURE_CONFLICT -> GitHubInstaller.finish(id, "A different copy is already installed. Uninstall it first.")
            else -> GitHubInstaller.finish(id, "Android couldn't install it.")
        }
    }
}
