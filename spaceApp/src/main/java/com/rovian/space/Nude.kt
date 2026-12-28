package com.rovian.space

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * The Space and Nude Browser, working together.
 *
 * Nude hands The Space a picture from a web page (long-press it, then Make with The Space) or words you selected
 * (the text menu's Make in The Space, which Android shows in every app). The Space turns those words into the idea
 * for a picture. The other way round, The Space opens web pages in Nude when Nude is on the phone.
 */
object Nude {
    const val PACKAGE = "os.nude.browser"

    private val URL = Regex("""(?i)\bhttps?://\S+""")

    /** Words handed to The Space, made into a picture idea: links dropped, spaces tidied, at most 300 characters. */
    fun idea(text: CharSequence?): String {
        if (text == null) return ""
        return URL.replace(text, " ").replace(Regex("""\s+"""), " ").trim().trim('"', '“', '”').trim().take(300)
    }

    /** The words in an incoming share or text-menu intent, as a picture idea ("" if there are none). */
    fun ideaFrom(intent: Intent?): String = when (intent?.action) {
        Intent.ACTION_PROCESS_TEXT -> idea(intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT))
        Intent.ACTION_SEND -> idea(intent.getCharSequenceExtra(Intent.EXTRA_TEXT))
        else -> ""
    }

    /** Opens a web page in Nude when it's installed, otherwise in the phone's usual browser. */
    fun open(ctx: Context, url: String) {
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val inNude = Intent(view).setPackage(PACKAGE)
        val ok = runCatching { if (inNude.resolveActivity(ctx.packageManager) != null) { ctx.startActivity(inNude); true } else false }.getOrDefault(false)
        if (!ok) runCatching { ctx.startActivity(view) }
    }
}
