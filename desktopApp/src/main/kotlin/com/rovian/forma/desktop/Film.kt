package com.rovian.forma.desktop

import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.rovian.forma.state.FormaStore
import com.rovian.forma.ui.FormaTheme
import com.rovian.forma.design.components.UI27_FILM_MS
import com.rovian.forma.design.components.Ui27Film
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/**
 * Renders the UI 27 film offscreen, frame by frame, from the app's own composables, and pipes the
 * frames to ffmpeg. Every animation advances on the scene's frame clock, so the film is exact and
 * repeatable. Writes [out] (MP4) plus a still every 3 seconds beside it. Used by CI (FORMA_FILM).
 */
fun renderFilm(out: File) {
    out.absoluteFile.parentFile?.mkdirs()
    val fps = 30
    val width = 780
    val height = 1688
    val platform = DesktopPlatform()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val store = FormaStore(platform, scope) { System.currentTimeMillis() }
    store.updatePrefs { it.copy(onboarded = true) }
    val clock = mutableLongStateOf(0L)
    val build = System.getenv("FORMA_FILM_BUILD") ?: ""
    val scene = ImageComposeScene(width, height, Density(2f)) {
        FormaTheme(store) { Ui27Film(clock.longValue, build) }
    }
    val stills = File(out.absoluteFile.parentFile, "stills").apply { mkdirs() }
    val ffmpeg = try {
        ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "image2pipe", "-framerate", "$fps", "-i", "-",
            "-c:v", "libx264", "-preset", "veryfast", "-crf", "18", "-pix_fmt", "yuv420p", "-movflags", "+faststart",
            out.absolutePath).redirectErrorStream(true).redirectOutput(File(stills, "ffmpeg.log")).start()
    } catch (e: Throwable) {
        File(stills, "ffmpeg-missing.txt").writeText(e.toString()); null
    }
    val sink = ffmpeg?.outputStream?.buffered()
    // Let the bundled font and the theme settle before recording.
    val base = 5_000_000_000L
    repeat(24) { i ->
        Snapshot.sendApplyNotifications()
        scene.render(i * 16_000_000L)
        Thread.sleep(80)
    }
    val frames = (UI27_FILM_MS * fps / 1000).toInt()
    for (i in 0 until frames) {
        val ms = i * 1000L / fps
        clock.longValue = ms
        Snapshot.sendApplyNotifications()
        val image = scene.render(base + ms * 1_000_000L)
        val bytes = image.encodeToData(EncodedImageFormat.PNG)?.bytes ?: continue
        sink?.write(bytes)
        if (i % (fps * 3) == 0) File(stills, "still-${(i / fps).toString().padStart(2, '0')}s.png").writeBytes(bytes)
        image.close()
    }
    sink?.flush()
    sink?.close()
    ffmpeg?.waitFor()
    scene.close()
}
