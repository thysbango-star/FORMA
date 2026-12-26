package com.rovian.space

import android.content.Context
import android.net.Uri

/**
 * The Gemini key the person saved in Nebula. Rovian apps share it, so it's added once, in Nebula, for everything.
 * Android only lets apps signed with the same Rovian key read it (com.rovian.permission.AI_KEYS); anywhere else,
 * or with Nebula missing, this is simply null.
 */
object NebulaKeys {
    private val GEMINI: Uri = Uri.parse("content://com.nebula.assistant.keys/gemini")

    fun gemini(ctx: Context): String? = try {
        ctx.contentResolver.query(GEMINI, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow("value"))?.takeIf { it.length >= 20 } else null
        }
    } catch (_: SecurityException) {
        null
    } catch (_: Throwable) {
        null
    }
}
