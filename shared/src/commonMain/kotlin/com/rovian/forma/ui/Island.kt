package com.rovian.forma.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rovian.forma.design.LocalEffects
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Motion
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.design.shapeXl
import com.rovian.forma.model.CalendarEvent
import com.rovian.forma.model.ClockStyle
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.model.MediaAction
import com.rovian.forma.model.PermissionKind
import com.rovian.forma.state.FormaStore
import com.rovian.forma.state.weatherLabel
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt

/** Current local time, refreshed on each minute boundary (not every frame). */
@Composable
fun rememberNow(): LocalDateTime {
    val state = produceState(initialValue = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())) {
        while (true) {
            val ms = Clock.System.now().toEpochMilliseconds()
            delay(60_000 - ms % 60_000 + 50)
            value = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        }
    }
    return state.value
}

fun two(n: Int) = n.toString().padStart(2, '0')
fun hm(t: LocalDateTime) = "${two(t.hour)}:${two(t.minute)}"
fun localOf(ms: Long) = Instant.fromEpochMilliseconds(ms).toLocalDateTime(TimeZone.currentSystemDefault())
val dayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
val monthNames = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
fun dateLine(t: LocalDateTime) = "${dayNames[t.dayOfWeek.ordinal].take(3)} ${t.dayOfMonth} ${monthNames[t.monthNumber - 1].take(3)}"

@Composable
fun rememberEvents(store: FormaStore): List<CalendarEvent> {
    val permTick by store.platform.permissionChanges.collectAsState()
    val ev = produceState(emptyList<CalendarEvent>(), permTick, store.wake) {
        value = if (store.platform.hasPermission(PermissionKind.CALENDAR)) try { store.platform.calendarEvents(2) } catch (_: Throwable) { emptyList() } else emptyList()
    }
    return ev.value
}

/**
 * The Context Island. Collapsed it is a quiet obsidian pill that says what matters now (music,
 * the next event, or the day and weather). Tapped, it grows like liquid into a card, with a
 * spring that goes a little past and settles home.
 */
@Composable
fun ContextIsland(store: FormaStore, nav: FormaNav, modifier: Modifier = Modifier) {
    val platform = store.platform
    val media by platform.media.collectAsState()
    val events = rememberEvents(store)
    val now = rememberNow()
    var open by remember { mutableStateOf(false) }
    val nowMs = Clock.System.now().toEpochMilliseconds()
    val next = events.firstOrNull { it.end > nowMs && !it.allDay }
    val w by animateDpAsState(if (open) 340.dp else if (media != null || next != null) 230.dp else 170.dp, Motion.settle())
    val corner by animateDpAsState(if (open) 32.dp else 22.dp, Motion.settle())
    val obsidian = Color(0xFF07090F)

    Box(
        modifier.width(w).clip(RoundedCornerShape(corner)).background(obsidian.copy(alpha = 0.92f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(corner))
            .pressable(scaleDown = 0.97f) { open = !open }
            .padding(horizontal = Space.s4, vertical = if (open) Space.s4 else 9.dp),
    ) {
        AnimatedContent(open, transitionSpec = { fadeIn(tween(220, 80)) togetherWith fadeOut(tween(100)) }, label = "island") { expanded ->
            val ink = Color(0xFFF5F7FA)
            if (!expanded) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    when {
                        media != null -> {
                            EqBars(media!!.playing)
                            Spacer(Modifier.width(8.dp))
                            T(media!!.title, TypeScale.caption, ink, maxLines = 1)
                        }
                        next != null -> {
                            Icon(Icons.Rounded.Event, null, tint = Color(0xFFA8C7FF), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            T("${hm(localOf(next.start))}  ${next.title}", TypeScale.caption, ink, maxLines = 1)
                        }
                        else -> {
                            val wx = store.weather
                            T(dateLine(now) + (wx?.let { "  ·  ${it.tempC.roundToInt()}°" } ?: ""), TypeScale.caption, ink, maxLines = 1)
                        }
                    }
                }
            } else {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        T(hm(now), TypeScale.title2, ink)
                        Spacer(Modifier.width(Space.s2))
                        T(dateLine(now), TypeScale.callout, ink.copy(alpha = 0.6f), modifier = Modifier.weight(1f))
                        store.weather?.let { T("${it.tempC.roundToInt()}° ${weatherLabel(it.code)}", TypeScale.caption, ink.copy(alpha = 0.7f)) }
                    }
                    media?.let { m ->
                        Spacer(Modifier.height(Space.s3))
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.08f)).padding(Space.s3),
                            verticalAlignment = Alignment.CenterVertically) {
                            EqBars(m.playing)
                            Spacer(Modifier.width(Space.s2))
                            Column(Modifier.weight(1f)) { T(m.title, TypeScale.callout, ink, maxLines = 1); T(m.artist, TypeScale.caption, ink.copy(alpha = 0.6f), maxLines = 1) }
                            Icon(Icons.Rounded.SkipPrevious, "Previous", tint = ink, modifier = Modifier.size(30.dp).pressable { platform.mediaAction(MediaAction.PREVIOUS) })
                            Icon(if (m.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", tint = ink, modifier = Modifier.size(34.dp).pressable { platform.mediaAction(MediaAction.PLAY_PAUSE) })
                            Icon(Icons.Rounded.SkipNext, "Next", tint = ink, modifier = Modifier.size(30.dp).pressable { platform.mediaAction(MediaAction.NEXT) })
                        }
                    }
                    Spacer(Modifier.height(Space.s3))
                    val today = events.filter { it.end > nowMs }.take(4)
                    if (today.isEmpty()) {
                        T(if (platform.hasPermission(PermissionKind.CALENDAR)) "Nothing else scheduled." else "Allow calendar access to see your schedule here.",
                            TypeScale.callout, ink.copy(alpha = 0.7f),
                            modifier = Modifier.pressable { if (!platform.hasPermission(PermissionKind.CALENDAR)) platform.requestPermission(PermissionKind.CALENDAR) })
                    } else {
                        T("You have ${today.size} ${if (today.size == 1) "event" else "events"} coming up.", TypeScale.callout, ink)
                        today.forEach { e ->
                            Row(Modifier.padding(top = Space.s2).clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                T(if (e.allDay) "All day" else hm(localOf(e.start)), TypeScale.caption, Color(0xFF080B12).copy(alpha = 0.6f))
                                Spacer(Modifier.width(Space.s2))
                                T(e.title, TypeScale.callout.copy(fontWeight = FontWeight.SemiBold), Color(0xFF080B12), maxLines = 1)
                            }
                        }
                        val gap = freeGap(today, nowMs)
                        if (gap != null) {
                            Box(Modifier.padding(top = Space.s2).border(1.dp, Color(0xFFA8C7FF).copy(alpha = 0.5f), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                                T("You've got $gap free", TypeScale.caption, Color(0xFFA8C7FF))
                            }
                        }
                    }
                    Spacer(Modifier.height(Space.s3))
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                        IslandChip("Ask Nebula", Icons.Rounded.AutoAwesome) { open = false; nav.push(Route.Search(nebula = true)) }
                        IslandChip("Controls", Icons.Rounded.Tune) { open = false; nav.push(Route.Centre(CentreTab.UNIFIED)) }
                    }
                }
            }
        }
    }
}

private fun freeGap(events: List<CalendarEvent>, now: Long): String? {
    val first = events.firstOrNull() ?: return null
    val mins = ((first.start - now) / 60_000).toInt()
    if (mins < 30) return null
    return if (mins >= 60) "${mins / 60}:${two(mins % 60)} hours" else "$mins minutes"
}

@Composable
private fun IslandChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.1f)).pressable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        T(label, TypeScale.caption, Color.White)
    }
}

/** Little equaliser bars; they move only while music is actually playing. */
@Composable
fun EqBars(playing: Boolean, color: Color = Color(0xFFA8C7FF)) {
    val inf = rememberInfiniteTransition(label = "eq")
    val a by inf.animateFloat(0.3f, 1f, infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse), label = "a")
    val b by inf.animateFloat(1f, 0.35f, infiniteRepeatable(tween(530, easing = LinearEasing), RepeatMode.Reverse), label = "b")
    Canvas(Modifier.size(16.dp, 14.dp)) {
        val bw = size.width / 5
        val hs = if (playing && !Motion.reduced) listOf(a, b, (a + b) / 2) else listOf(0.4f, 0.6f, 0.5f)
        hs.forEachIndexed { i, h ->
            val bh = size.height * h
            drawRoundRect(color, Offset(i * bw * 2f, size.height - bh), androidx.compose.ui.geometry.Size(bw, bh), CornerRadius(bw / 2))
        }
    }
}

/**
 * The Nebula prompt bar. Light sweeps around its edge when it first appears, then rests as a
 * soft halo (no endless animation on an idle Home screen).
 */
@Composable
fun PromptBar(
    placeholder: String,
    modifier: Modifier = Modifier,
    thinking: Boolean = false,
    onVoice: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(thinking) {
        if (!Motion.reduced) {
            if (thinking) while (true) { sweep.snapTo(0f); sweep.animateTo(1f, tween(1400, easing = LinearEasing)) }
            else { sweep.snapTo(0f); sweep.animateTo(1f, tween(2200, easing = Motion.Ease)) }
        }
    }
    val glowColors = listOf(Color(0xFF1769FF), Color(0xFF935ABC), Color(0xFFCA7ED8), Color(0xFF25A6D3), Color(0xFF1769FF))
    Row(
        modifier.fillMaxWidth().height(52.dp)
            .drawBehind {
                val r = size.height / 2
                val s = sweep.value
                val brush = Brush.sweepGradient(glowColors, Offset(size.width * (0.2f + 0.6f * s), size.height / 2))
                drawRoundRect(brush, cornerRadius = CornerRadius(r), style = Stroke(width = 2.2f.dp.toPx()), alpha = 0.55f + 0.35f * (1f - s))
                drawRoundRect(brush, cornerRadius = CornerRadius(r), style = Stroke(width = 7.dp.toPx()), alpha = 0.10f + 0.12f * (1f - s))
            }
            .glass(RoundedCornerShape(50), MaterialKind.DEEP)
            .pressable(scaleDown = 0.98f, onClick = onClick)
            .padding(start = Space.s4, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.AutoAwesome, null, tint = p.highlight, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Space.s3))
        T(if (thinking) "Thinking…" else placeholder, TypeScale.callout, Color.White.copy(alpha = 0.75f), modifier = Modifier.weight(1f), maxLines = 1)
        if (onVoice != null) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).pressable(onClick = onVoice), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Mic, "Talk to Nebula", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/** A thinking pill: a soft gradient that glows while Rovian is working. */
@Composable
fun ThinkingPill(label: String, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "think")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "t")
    Row(modifier.clip(RoundedCornerShape(50)).drawBehind {
        drawRect(Brush.linearGradient(listOf(Color(0xFF1769FF), Color(0xFFCA7ED8), Color(0xFF25A6D3), Color(0xFF1769FF)),
            start = Offset(-size.width + size.width * 2 * t, 0f), end = Offset(size.width * 2 * t, size.height)), alpha = 0.85f)
    }.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        T(label, TypeScale.caption, Color.White)
    }
}

/** Big clock used by the Depth wallpaper (drawn between the photo and the separated subject). */
@Composable
fun DepthClock(style: ClockStyle, y: Float, ink: Color = Color.White) {
    val now = rememberNow()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().offset(y = maxHeight * y), horizontalAlignment = Alignment.CenterHorizontally) {
            T(dateLine(now), TypeScale.headline, ink.copy(alpha = 0.9f))
            ClockText(hm(now), style, 112, ink)
        }
    }
}

@Composable
fun ClockText(text: String, style: ClockStyle, sizeSp: Int, color: Color = Color.White) {
    val base = TypeScale.display.copy(fontSize = sizeSp.sp, lineHeight = (sizeSp * 1.02f).sp, textAlign = TextAlign.Center)
    when (style) {
        ClockStyle.MINIMAL -> T(text, base.copy(fontWeight = FontWeight.Light), color)
        ClockStyle.BOLD -> T(text, base.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.04).sp * sizeSp / 10), color)
        ClockStyle.FUTURISTIC -> T(text, base.copy(fontWeight = FontWeight.Thin, letterSpacing = (sizeSp / 12).sp), color)
        ClockStyle.TRANSPARENT -> T(text, base.copy(fontWeight = FontWeight.SemiBold), color.copy(alpha = 0.55f))
        ClockStyle.SPATIAL -> Box {
            val shadow = if (color.luminance() > 0.5f) Color.Black.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.35f)
            T(text, base.copy(fontWeight = FontWeight.SemiBold), shadow, modifier = Modifier.offset(2.dp, 4.dp))
            T(text, base.copy(fontWeight = FontWeight.SemiBold), color.copy(alpha = 0.92f))
        }
    }
}

@Composable
fun SpatialSlabClock(modifier: Modifier = Modifier, slabHeight: Dp = 0.dp) {
    val now = rememberNow()
    val p = LocalPalette.current
    BoxWithConstraints(modifier) {
        val h = if (slabHeight > 0.dp) slabHeight else maxHeight / 2.15f
        val digits = (h.value * 0.95f).roundToInt()
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(two(now.hour), two(now.minute)).forEach { part ->
                Box(Modifier.fillMaxWidth().height(h).glass(shapeXl(), MaterialKind.CRYSTAL, strength = 1.2f), contentAlignment = Alignment.Center) {
                    T(part, TypeScale.display.copy(fontSize = digits.sp, lineHeight = digits.sp, fontWeight = FontWeight.Light,
                        letterSpacing = (-0.02).sp * digits / 10), p.ink, maxLines = 1)
                }
            }
        }
    }
}
