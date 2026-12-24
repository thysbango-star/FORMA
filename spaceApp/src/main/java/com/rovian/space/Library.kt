package com.rovian.space

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One picture made in The Space, kept on this phone. */
data class Made(
    val id: String,
    val kind: Kind,
    val prompt: String,
    val label: String,
    val style: String,
    val at: Long,
) {
    enum class Kind { IMAGE, EMOJI }
}

/** Everything made in The Space: PNG files and a small index, in the app's private storage. */
class Library(private val ctx: Context) {
    private val dir = File(ctx.filesDir, "space").apply { mkdirs() }
    private val index = File(dir, "index.json")

    fun file(m: Made) = File(dir, "${m.id}.png")

    suspend fun all(): List<Made> = withContext(Dispatchers.IO) {
        if (!index.exists()) return@withContext emptyList()
        runCatching {
            val a = JSONArray(index.readText())
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                Made(o.getString("id"), Made.Kind.valueOf(o.optString("kind", "IMAGE")), o.optString("prompt"),
                    o.optString("label"), o.optString("style"), o.optLong("at"))
            }.filter { file(it).exists() }.sortedByDescending { it.at }
        }.getOrDefault(emptyList())
    }

    suspend fun add(bmp: Bitmap, kind: Made.Kind, prompt: String, label: String, style: String): Made = withContext(Dispatchers.IO) {
        val m = Made("s" + System.currentTimeMillis().toString(36) + (100..999).random(), kind, prompt, label, style, System.currentTimeMillis())
        file(m).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        write(all() + m)
        m
    }

    suspend fun remove(m: Made) = withContext(Dispatchers.IO) {
        file(m).delete()
        write(all().filter { it.id != m.id })
    }

    suspend fun bitmap(m: Made): Bitmap? = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file(m).path) }

    private fun write(items: List<Made>) {
        val a = JSONArray()
        items.sortedByDescending { it.at }.forEach {
            a.put(JSONObject().put("id", it.id).put("kind", it.kind.name).put("prompt", it.prompt).put("label", it.label)
                .put("style", it.style).put("at", it.at))
        }
        val tmp = File(dir, "index.json.tmp")
        tmp.writeText(a.toString())
        tmp.renameTo(index)
    }

    /** A share sheet for one picture (a sticker shares as a PNG with its clear background). */
    fun share(m: Made): Intent {
        val uri = FileProvider.getUriForFile(ctx, "com.rovian.space.files", file(m))
        return Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share")
    }

    /** Copies a picture into the phone's Pictures, in a "The Space" album. */
    suspend fun saveToPhotos(m: Made): Boolean = withContext(Dispatchers.IO) {
        val name = "The Space ${m.id}.png"
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                val v = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/The Space")
                }
                val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: error("no uri")
                ctx.contentResolver.openOutputStream(uri)!!.use { out -> file(m).inputStream().use { it.copyTo(out) } }
            } else {
                @Suppress("DEPRECATION")
                val album = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "The Space").apply { mkdirs() }
                val out = File(album, name)
                file(m).copyTo(out, overwrite = true)
                ctx.sendBroadcast(Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, Uri.fromFile(out)))
            }
        }.isSuccess
    }
}
