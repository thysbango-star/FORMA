package com.rovian.forma.intelligence

import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * Rovian on-device intelligence. Everything here runs locally with no network and no model
 * download: extractive summaries, key points, proofreading, and detection of events, places,
 * links and phone numbers. Richer generative features come from Nebula over EXO when installed.
 */
object Summarizer {
    private val stop = setOf(
        "the", "a", "an", "and", "or", "but", "of", "to", "in", "on", "at", "for", "with", "is", "are", "was", "were", "be", "been",
        "it", "this", "that", "these", "those", "as", "by", "from", "has", "have", "had", "will", "would", "can", "could", "you",
        "your", "we", "our", "they", "their", "he", "she", "his", "her", "i", "me", "my", "not", "so", "if", "than", "then", "there",
        "about", "into", "also", "just", "more", "most", "some", "such", "what", "which", "who", "when", "where", "how", "all", "any",
        "its", "do", "does", "did", "up", "out", "over", "new", "one", "very", "said",
    )

    fun sentences(text: String): List<String> =
        text.replace(Regex("\\s+"), " ").split(Regex("(?<=[.!?])\\s+(?=[A-Z0-9\"“])")).map { it.trim() }.filter { it.length > 20 }

    private fun words(s: String) = s.lowercase().split(Regex("[^a-z0-9']+")).filter { it.length > 2 && it !in stop }

    /** The [count] most representative sentences, in their original order. */
    fun summarize(text: String, count: Int = 3): List<String> {
        val ss = sentences(text)
        if (ss.size <= count) return ss.ifEmpty { listOf(text.trim().take(280)) }
        val freq = HashMap<String, Int>()
        ss.forEach { s -> words(s).forEach { w -> freq[w] = (freq[w] ?: 0) + 1 } }
        val max = (freq.values.maxOrNull() ?: 1).toDouble()
        val scored = ss.mapIndexed { i, s ->
            val ws = words(s)
            val base = if (ws.isEmpty()) 0.0 else ws.sumOf { (freq[it] ?: 0) / max } / kotlin.math.sqrt(ws.size.toDouble())
            val position = if (i == 0) 0.35 else if (i < 3) 0.12 else 0.0
            Triple(i, s, base + position)
        }
        return scored.sortedByDescending { it.third }.take(count).sortedBy { it.first }.map { it.second }
    }

    fun keyPoints(text: String, count: Int = 5): List<String> = summarize(text, count).map { s ->
        s.removeSuffix(".").let { if (it.length > 140) it.take(137).trimEnd() + "…" else it }
    }

    fun shorter(text: String): String = summarize(text, (sentences(text).size / 2).coerceAtLeast(1)).joinToString(" ")

    /** One line that covers a stack of notifications from the same app. */
    fun notificationSummary(items: List<Pair<String, String>>): String {
        val people = items.map { it.first }.filter { it.isNotBlank() }.distinct()
        val lead = when {
            people.size >= 3 -> "${people[0]}, ${people[1]} and ${people.size - 2} more"
            people.size == 2 -> "${people[0]} and ${people[1]}"
            people.size == 1 -> people[0]
            else -> "${items.size} updates"
        }
        val body = items.joinToString(". ") { it.second.trim().trimEnd('.') }
        val gist = summarize(body, 1).firstOrNull() ?: body
        val g = if (gist.length > 110) gist.take(107).trimEnd() + "…" else gist
        return "$lead: $g"
    }

    /** Light proofreading: spacing, capitals, repeated words, common slips. Returns text and change count. */
    fun proofread(text: String): Pair<String, Int> {
        var t = text
        var changes = 0
        fun rep(r: Regex, f: (MatchResult) -> CharSequence) { val n = t.replace(r, f); if (n != t) { changes += r.findAll(t).count(); t = n } }
        rep(Regex(" {2,}")) { " " }
        rep(Regex("\\s+([,.!?;:])")) { it.groupValues[1] }
        rep(Regex("([,.!?;:])(?=[A-Za-z])")) { it.groupValues[1] + " " }
        rep(Regex("\\b(\\w+) \\1\\b", RegexOption.IGNORE_CASE)) { it.groupValues[1] }
        rep(Regex("(?<=^|[.!?]\\s)([a-z])")) { it.value.uppercase() }
        rep(Regex("\\bi\\b")) { "I" }
        rep(Regex("\\bteh\\b")) { "the" }
        rep(Regex("\\brecieve")) { "receive" }
        rep(Regex("\\bdefinately\\b")) { "definitely" }
        rep(Regex("\\bseperate")) { "separate" }
        rep(Regex("\\boccured\\b")) { "occurred" }
        rep(Regex("\\btommorow\\b|\\btomorow\\b")) { "tomorrow" }
        return t to changes
    }
}

object Extract {
    enum class Kind { EVENT, PLACE, LINK, PHONE }
    data class Suggestion(val kind: Kind, val label: String, val title: String, val startMs: Long = 0, val place: String? = null)

    private val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val days = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
    private val placeWords = "Theat(?:er|re)s?|Cinema|Mall|Cent(?:er|re)|Restaurant|Hotel|Airport|Station|Street|St|Road|Rd|Avenue|Ave|Drive|Park|Stadium|Museum|Gallery|Institute|Hospital|Clinic|Office|Campus|Square|Plaza|Arena|Hall"
    private val placeRe = Regex("\\b(?:at|@|to|in)\\s+((?:[A-Z][\\w'&-]*\\s){0,4}(?:$placeWords)\\b(?:\\s[A-Z][\\w-]*)?)")
    private val urlRe = Regex("https?://[^\\s)]+")
    private val phoneRe = Regex("(?<![\\d])(?:\\+27|0)[\\s-]?\\d{2}[\\s-]?\\d{3}[\\s-]?\\d{4}(?![\\d])")
    private val timeRe = Regex("\\b(\\d{1,2})(?::|h)(\\d{2})\\s*(am|pm)?\\b|\\b(\\d{1,2})\\s*(am|pm)\\b", RegexOption.IGNORE_CASE)
    private val dateRe1 = Regex("\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\b", RegexOption.IGNORE_CASE)
    private val dateRe2 = Regex("\\b(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\s+(\\d{1,2})(?:st|nd|rd|th)?\\b", RegexOption.IGNORE_CASE)
    private val eventWords = Regex("\\b(booking|booked|reservation|reserved|ticket|tickets|meeting|appointment|interview|flight|check-in|dinner|lunch|call|session|class|event|screening|show|concert|match|delivery)\\b", RegexOption.IGNORE_CASE)

    fun suggestions(text: String): List<Suggestion> {
        val out = mutableListOf<Suggestion>()
        val place = placeRe.find(text)?.groupValues?.get(1)?.trim()
        findDateTime(text)?.let { ms ->
            if (eventWords.containsMatchIn(text) || place != null) {
                val title = eventWords.find(text)?.value?.replaceFirstChar { it.uppercase() }?.let { w ->
                    place?.let { "$w · $it" } ?: w
                } ?: text.split(Regex("[.!\\n]")).first().take(40)
                val t = localOf(ms)
                out += Suggestion(Kind.EVENT, "Add to calendar · ${t.dayOfMonth} ${months[t.monthNumber - 1].replaceFirstChar { it.uppercase() }} ${two(t.hour)}:${two(t.minute)}", title, ms, place)
            }
        }
        if (place != null) out += Suggestion(Kind.PLACE, "Directions to $place", place, place = place)
        urlRe.find(text)?.let { out += Suggestion(Kind.LINK, "Open link", it.value) }
        phoneRe.find(text)?.let { out += Suggestion(Kind.PHONE, "Call ${it.value}", it.value) }
        return out
    }

    private fun two(n: Int) = n.toString().padStart(2, '0')
    private fun localOf(ms: Long) = kotlinx.datetime.Instant.fromEpochMilliseconds(ms).toLocalDateTime(TimeZone.currentSystemDefault())

    /** Finds a date and time in free text ("23 Aug 19:40", "tomorrow at 2pm", "Friday 10:30"). */
    fun findDateTime(text: String): Long? {
        val tz = TimeZone.currentSystemDefault()
        val now = Clock.System.now().toLocalDateTime(tz)
        val tm = timeRe.find(text) ?: return null
        val hour: Int; val minute: Int
        if (tm.groupValues[1].isNotEmpty()) {
            var h = tm.groupValues[1].toInt(); minute = tm.groupValues[2].toInt()
            val ap = tm.groupValues[3].lowercase()
            if (ap == "pm" && h < 12) h += 12; if (ap == "am" && h == 12) h = 0
            hour = h
        } else {
            var h = tm.groupValues[4].toInt(); minute = 0
            val ap = tm.groupValues[5].lowercase()
            if (ap == "pm" && h < 12) h += 12; if (ap == "am" && h == 12) h = 0
            hour = h
        }
        if (hour > 23 || minute > 59) return null
        val lower = text.lowercase()
        var date: LocalDate = now.date
        val d1 = dateRe1.find(text); val d2 = dateRe2.find(text)
        when {
            d1 != null -> date = safeDate(now.year, months.indexOf(d1.groupValues[2].lowercase().take(3)) + 1, d1.groupValues[1].toInt()) ?: return null
            d2 != null -> date = safeDate(now.year, months.indexOf(d2.groupValues[1].lowercase().take(3)) + 1, d2.groupValues[2].toInt()) ?: return null
            lower.contains("tomorrow") -> date = now.date.plus(DatePeriod(days = 1))
            days.any { lower.contains(it) } -> {
                val target = DayOfWeek(days.indexOfFirst { lower.contains(it) } + 1)
                var dd = now.date
                repeat(7) { if (dd.dayOfWeek != target) dd = dd.plus(DatePeriod(days = 1)) }
                date = dd
            }
        }
        if (date < now.date && (d1 != null || d2 != null)) date = date.plus(DatePeriod(years = 1))
        return LocalDateTime(date, LocalTime(hour, minute)).toInstant(tz).toEpochMilliseconds()
    }

    private fun safeDate(y: Int, m: Int, d: Int): LocalDate? = try { LocalDate(y, m, d) } catch (_: Throwable) { null }
}
