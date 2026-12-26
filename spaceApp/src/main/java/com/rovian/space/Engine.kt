package com.rovian.space

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * The person's own settings. A key typed here stays in this app's private storage (backups are off for this app);
 * without one, The Space uses the Gemini key saved in Nebula, which every Rovian app shares.
 */
class SpacePrefs(private val ctx: Context) {
    private val sp = ctx.getSharedPreferences("space", Context.MODE_PRIVATE)
    var key: String
        get() = sp.getString("gemini_key", "").orEmpty()
        set(v) = sp.edit().putString("gemini_key", v.trim().filter { !it.isWhitespace() }).apply()
    var model: String
        get() = sp.getString("model", DEFAULT_MODEL).orEmpty().ifBlank { DEFAULT_MODEL }
        set(v) = sp.edit().putString("model", v.trim()).apply()
    /** The key a picture is made with: this app's own if one was typed here, else Nebula's. */
    val activeKey: String get() = key.ifEmpty { NebulaKeys.gemini(ctx).orEmpty() }
    /** It's using the key saved in Nebula. */
    val fromNebula: Boolean get() = key.isEmpty() && activeKey.isNotEmpty()
    val hasKey get() = activeKey.length >= 20

    companion object {
        /** Google's image model for the Gemini API. Settings can name another. */
        const val DEFAULT_MODEL = "gemini-2.5-flash-image"
    }
}

/** Something the person should be told in plain words. */
class SpaceProblem(message: String) : Exception(message)

/**
 * Makes pictures with Google's Gemini API, using the person's own key (no key ships with the app).
 * One picture per call: "More" asks again, so nobody pays for versions they didn't want.
 */
class Engine(private val prefs: SpacePrefs) {

    suspend fun make(prompt: String, images: List<Bitmap> = emptyList()): Bitmap = withContext(Dispatchers.IO) {
        if (!prefs.hasKey) throw SpaceProblem("Add your Gemini key in Nebula, or in Settings here.")
        val parts = JSONArray().put(JSONObject().put("text", prompt))
        images.forEach { bmp ->
            parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", jpegBase64(bmp))))
        }
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("TEXT").put("IMAGE")))
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/${prefs.model}:generateContent")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 120_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-goog-api-key", prefs.activeKey)
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw SpaceProblem(explain(code, text))
            decode(text)
        } catch (e: java.io.IOException) {
            throw SpaceProblem("Couldn't reach Google. Check your connection and try again.")
        } catch (e: org.json.JSONException) {
            throw SpaceProblem("Google's answer didn't make sense. Try again.")
        } finally {
            conn.disconnect()
        }
    }

    private fun decode(text: String): Bitmap {
        val json = JSONObject(text)
        json.optJSONObject("promptFeedback")?.optString("blockReason")?.takeIf { it.isNotBlank() }?.let {
            throw SpaceProblem("Google didn't make this one. Try describing something different.")
        }
        val candidates = json.optJSONArray("candidates") ?: throw SpaceProblem("Google sent nothing back. Try again.")
        var said = ""
        for (i in 0 until candidates.length()) {
            val c = candidates.getJSONObject(i)
            val parts = c.optJSONObject("content")?.optJSONArray("parts") ?: continue
            for (j in 0 until parts.length()) {
                val p = parts.getJSONObject(j)
                val data = (p.optJSONObject("inlineData") ?: p.optJSONObject("inline_data"))?.optString("data").orEmpty()
                if (data.isNotEmpty()) {
                    val bytes = Base64.decode(data, Base64.DEFAULT)
                    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw SpaceProblem("The picture didn't open. Try again.")
                }
                if (said.isEmpty()) said = p.optString("text")
            }
            if (c.optString("finishReason") in setOf("SAFETY", "PROHIBITED_CONTENT", "IMAGE_SAFETY", "BLOCKLIST")) {
                throw SpaceProblem("Google didn't make this one. Try describing something different.")
            }
        }
        throw SpaceProblem(if (said.isNotBlank()) "Google answered in words instead of a picture: ${said.take(160)}" else "Google sent no picture. Try again.")
    }

    private fun explain(code: Int, body: String): String {
        val msg = runCatching { JSONObject(body).getJSONObject("error").optString("message") }.getOrNull().orEmpty()
        return when {
            code == 400 && msg.contains("API key", true) -> "Google didn't accept this key. Check it in Settings."
            code == 401 || code == 403 -> "Google didn't accept this key, or it can't use the picture model. Check it in Settings."
            code == 404 -> "Google doesn't know the model \"${prefs.model}\". Check the model name in Settings."
            code == 429 -> "You've reached your Gemini limit for now. Wait a little, or check your plan with Google."
            code >= 500 -> "Google's servers had a problem. Try again in a moment."
            msg.isNotBlank() -> "Google said: ${msg.take(180)}"
            else -> "Google returned an error ($code). Try again."
        }
    }

    private fun jpegBase64(src: Bitmap): String {
        val bmp = Pixels.fit(src, 1024)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}

/** Picture helpers that work on plain pixel arrays, so they can be tested off the phone. */
object Pixels {
    fun fit(src: Bitmap, max: Int): Bitmap {
        val s = maxOf(src.width, src.height)
        if (s <= max) return src
        val k = max.toFloat() / s
        return Bitmap.createScaledBitmap(src, (src.width * k).toInt().coerceAtLeast(1), (src.height * k).toInt().coerceAtLeast(1), true)
    }

    /** An emoji sticker: the plain background the model painted becomes clear. */
    fun clearBackground(src: Bitmap): Bitmap {
        val w = src.width; val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        clearBackground(px, w, h)
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Flood-fills from the edges through pixels close to the background colour (sampled from the corners) and makes
     * them clear; pixels at the boundary fade by how close they are, so edges stay soft. Works in place.
     */
    fun clearBackground(px: IntArray, w: Int, h: Int, tolerance: Int = 38, soft: Int = 30) {
        if (w < 2 || h < 2) return
        val corners = intArrayOf(px[0], px[w - 1], px[(h - 1) * w], px[h * w - 1])
        val bg = averageRgb(corners)
        fun dist(c: Int): Int {
            val dr = ((c shr 16) and 255) - ((bg shr 16) and 255)
            val dg = ((c shr 8) and 255) - ((bg shr 8) and 255)
            val db = (c and 255) - (bg and 255)
            return maxOf(kotlin.math.abs(dr), kotlin.math.abs(dg), kotlin.math.abs(db))
        }
        val seen = BooleanArray(w * h)
        val stack = IntArray(w * h)
        var top = 0
        fun push(i: Int) { if (!seen[i] && dist(px[i]) <= tolerance + soft) { seen[i] = true; stack[top++] = i } }
        for (x in 0 until w) { push(x); push((h - 1) * w + x) }
        for (y in 0 until h) { push(y * w); push(y * w + w - 1) }
        while (top > 0) {
            val i = stack[--top]
            val d = dist(px[i])
            val alpha = if (d <= tolerance) 0 else (((d - tolerance) * 255) / soft).coerceIn(0, 255)
            val a = minOf(alpha, (px[i] ushr 24) and 255)
            px[i] = (a shl 24) or (px[i] and 0xFFFFFF)
            if (d > tolerance) continue // a soft edge pixel: don't spread past it
            val x = i % w; val y = i / w
            if (x > 0) push(i - 1)
            if (x < w - 1) push(i + 1)
            if (y > 0) push(i - w)
            if (y < h - 1) push(i + w)
        }
    }

    private fun averageRgb(c: IntArray): Int {
        var r = 0; var g = 0; var b = 0
        c.forEach { r += (it shr 16) and 255; g += (it shr 8) and 255; b += it and 255 }
        return (0xFF shl 24) or ((r / c.size) shl 16) or ((g / c.size) shl 8) or (b / c.size)
    }
}
