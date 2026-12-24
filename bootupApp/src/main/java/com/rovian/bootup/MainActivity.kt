package com.rovian.bootup

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat

val Inter = FontFamily(Font(R.font.inter, FontWeight.Normal), Font(R.font.inter, FontWeight.Medium), Font(R.font.inter, FontWeight.SemiBold), Font(R.font.inter, FontWeight.Bold))

/** BootUp's palette: the Rovian canvas at night, Rovian Intelligence blue as the one accent. */
object B {
    val canvas = Color(0xFF07080D)
    val ink = Color(0xFFF3F5FA)
    val muted = Color(0xFFA3A9B8)
    val faint = Color(0xFF6E7485)
    val blue = RovianMark.Blue
    val blueSoft = Color(0xFF6F6BFF)
    val good = Color(0xFF4CD9A0)
    val warn = Color(0xFFFFB547)
    val matte = Color(0x0FFFFFFF)      // matted glass for information panels
    val rim = Color(0x1FFFFFFF)
    val solid = Color(0xFF12141C)      // solid surface for what matters most
}

class MainActivity : ComponentActivity() {
    private val resumed = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CI only: turn the startup on without tapping through the confirmation.
        if (intent?.getBooleanExtra("ci_enable", false) == true) StartupPrefs(this).state = StartupState.ON
        intent?.getStringExtra("ci_tab")?.let { t -> Tab.entries.firstOrNull { it.name == t }?.let { startTab.value = it } }
        setContent { BootUpApp(resumed.intValue, startTab) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent); setIntent(intent)
        if (intent.getBooleanExtra("ci_enable", false)) StartupPrefs(this).state = StartupState.ON
        intent.getStringExtra("ci_tab")?.let { t -> Tab.entries.firstOrNull { it.name == t }?.let { startTab.value = it } }
    }

    private val startTab = mutableStateOf(Tab.STARTUP)

    override fun onResume() { super.onResume(); resumed.intValue++ }
}

internal enum class Tab(val label: String) { STARTUP("Startup"), OVERVIEW("Overview"), OPTIMISE("Optimise") }

@Composable
private fun BootUpApp(tick: Int, start: MutableState<Tab>) {
    var tab by start
    Box(Modifier.fillMaxSize().background(B.canvas)) {
        AnimatedContent(tab, label = "tab", transitionSpec = {
            (fadeIn(tween(260)) + slideInVertically(tween(320)) { it / 24 }) togetherWith fadeOut(tween(140))
        }) { t ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 120.dp)) {
                when (t) {
                    Tab.STARTUP -> StartupTab(tick)
                    Tab.OVERVIEW -> OverviewTab(tick)
                    Tab.OPTIMISE -> OptimiseTab(tick)
                }
            }
        }
        // Liquid glass belongs on the one layer that floats: the tab bar.
        Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)
            .clip(RoundedCornerShape(50)).background(Color(0xCC161925)).border(1.dp, B.rim, RoundedCornerShape(50)).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tab.entries.forEach { t ->
                val bg by animateColorAsState(if (t == tab) B.blue else Color.Transparent, tween(240), label = "tab-bg")
                Box(Modifier.clip(RoundedCornerShape(50)).background(bg).clickable { tab = t }.heightIn(min = 44.dp).padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center) {
                    Text(t.label, color = if (t == tab) Color.White else B.muted, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun Title(text: String, sub: String) {
    Text(text, color = B.ink, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 32.sp, letterSpacing = (-0.8).sp)
    Text(sub, color = B.muted, fontFamily = Inter, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 4.dp, bottom = 20.dp))
}

@Composable
private fun Panel(modifier: Modifier = Modifier, solid: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(modifier.fillMaxWidth().clip(shape).background(if (solid) B.solid else B.matte).border(1.dp, B.rim, shape).padding(18.dp), content = content)
}

@Composable
private fun Row2(label: String, value: String, valueColor: Color = B.ink) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Text(label, color = B.muted, fontFamily = Inter, fontSize = 14.sp, modifier = Modifier.weight(0.42f))
        Text(value, color = valueColor, fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(0.58f))
    }
}

@Composable
private fun Pill(text: String, primary: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(if (primary) B.blue else Color(0x1AFFFFFF)).clickable(onClick = onClick)
        .heightIn(min = 44.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

// ---------------------------------------------------------------- Startup

@Composable
private fun StartupTab(tick: Int) {
    val ctx = LocalContext.current
    val prefs = remember { StartupPrefs(ctx) }
    var state by remember(tick) { mutableStateOf(prefs.state) }
    var confirm by remember { mutableStateOf(false) }
    var play by remember { mutableIntStateOf(0) }
    var previewing by remember { mutableStateOf(false) }

    Title("Startup", "A Rovian startup after your phone finishes starting. Your phone's own boot animation stays exactly as it is.")

    // The preview: unmistakably a preview, playing in a card with a label.
    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxWidth().aspectRatio(1.25f).clip(shape).background(Color.Black).border(1.dp, B.rim, shape)) {
        if (previewing) StartupSequence(Modifier.fillMaxSize(), scale = 0.62f, play = play) { _, _ -> previewing = false }
        else Box(Modifier.fillMaxSize().clickable { play++; previewing = true }, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                androidx.compose.foundation.Canvas(Modifier.size(72.dp)) { with(RovianMark) { drawMark(RovianMark.LOOP) } }
                Spacer(Modifier.height(16.dp))
                Pill("Play preview", primary = true) { play++; previewing = true }
            }
        }
        Text("Preview", color = B.ink, fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(14.dp).clip(RoundedCornerShape(50)).background(Color(0x26FFFFFF)).padding(horizontal = 10.dp, vertical = 4.dp))
    }
    Text("The preview runs the same checks the real startup does. It doesn't change anything on your phone.",
        color = B.faint, fontFamily = Inter, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 10.dp, bottom = 18.dp))

    Panel(solid = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Show after each restart", color = B.ink, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(state.label, color = when (state) { StartupState.ON -> B.good; StartupState.PAUSED -> B.warn; else -> B.muted }, fontFamily = Inter, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Switch(state == StartupState.ON, onCheckedChange = { on ->
                if (on) confirm = true else { prefs.state = StartupState.OFF; prefs.unfinished = 0; state = StartupState.OFF }
            }, colors = SwitchDefaults.colors(checkedTrackColor = B.blue))
        }
        if (state == StartupState.PAUSED) {
            Text("It didn't finish twice in a row (the phone switched off mid-way, or BootUp was stopped), so BootUp paused it. Your phone kept starting normally.",
                color = B.muted, fontFamily = Inter, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }
    Spacer(Modifier.height(12.dp))
    Panel {
        Row2("Phone's boot animation", "Unchanged. BootUp never modifies it.", B.good)
        Row2("When it plays", "After Android has started and you've unlocked")
        Row2("Last startup", if (prefs.lastPlayed == 0L) "Not played yet" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(prefs.lastPlayed) + ", ${prefs.lastDurationMs / 100 / 10.0} s")
        if (prefs.lastSummary.isNotBlank()) Row2("What it found", prefs.lastSummary.replace("; ", "\n"))
        Row2("Recovery", if (state == StartupState.PAUSED) "Paused after two unfinished starts" else "Pauses itself after two unfinished starts")
    }

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = B.solid,
        title = { Text("Turn on the Rovian startup?", color = B.ink, fontFamily = Inter, fontWeight = FontWeight.SemiBold) },
        text = { Text("From your next restart, after Android has finished starting and you unlock, you'll see the Rovian startup for a few seconds. Your phone's own boot animation stays exactly as it is. Turn it off here any time.",
            color = B.muted, fontFamily = Inter, lineHeight = 20.sp) },
        confirmButton = { TextButton({ prefs.state = StartupState.ON; prefs.unfinished = 0; state = StartupState.ON; confirm = false }) { Text("Turn on", color = B.blueSoft, fontFamily = Inter, fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton({ confirm = false }) { Text("Not now", color = B.muted, fontFamily = Inter) } },
    )
}

// ---------------------------------------------------------------- Overview

@Composable
private fun OverviewTab(tick: Int) {
    val ctx = LocalContext.current
    val mem = remember(tick) { Device.memory(ctx) }
    val st = remember(tick) { Device.storage() }
    val bat = remember(tick) { Device.battery(ctx) }
    val apps = remember(tick) { Device.apps(ctx) }
    Title("Overview", "Your phone as Android reports it.")
    Panel(solid = true) {
        Text(Device.model(), color = B.ink, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(Device.android(), color = B.muted, fontFamily = Inter, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
        Row2("Running for", Device.uptime())
        Row2("Apps", "${apps.first} installed, ${apps.second} of them yours")
    }
    Spacer(Modifier.height(12.dp))
    Panel {
        Meter("Storage", st.first, st.second, "free")
        Spacer(Modifier.height(14.dp))
        Meter("Memory", mem.first, mem.second, "available")
    }
    Spacer(Modifier.height(12.dp))
    Panel {
        if (bat == null) Text("Android didn't report the battery.", color = B.muted, fontFamily = Inter, fontSize = 14.sp)
        else {
            Row2("Battery", "${bat.percent}%" + if (bat.charging) ", charging" else "")
            Row2("Health", bat.health ?: "Not reported by this phone")
            bat.tempC?.let { Row2("Temperature", "${"%.1f".format(it)} °C") }
        }
    }
}

@Composable
private fun Meter(label: String, free: Long, total: Long, word: String) {
    val used = if (total > 0) 1f - free.toFloat() / total else 0f
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = B.ink, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text("${Checks.gb(free)} $word of ${Checks.gb(total)}", color = B.muted, fontFamily = Inter, fontSize = 13.sp)
    }
    Box(Modifier.padding(top = 8.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(Color(0x1AFFFFFF))) {
        Box(Modifier.fillMaxWidth(used.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(listOf(B.blue, if (used > 0.9f) B.warn else B.blueSoft))))
    }
}

// ---------------------------------------------------------------- Optimise

@Composable
private fun OptimiseTab(tick: Int) {
    val ctx = LocalContext.current
    val recs = remember(tick) { Recommendations.build(ctx) }
    Title("Optimise", "Changes worth making, each with what it does, why, and how to undo it. BootUp never closes your apps or deletes files on its own.")
    recs.forEach { r ->
        Panel {
            Text(r.title, color = B.ink, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            Row2("What it changes", r.what)
            Row2("Why it matters", r.why)
            Row2("Can be undone", r.reversible)
            Row2("Needs", r.permissions)
            Spacer(Modifier.height(10.dp))
            Pill(r.action) { runCatching { ctx.startActivity(r.intent(ctx).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }
        Spacer(Modifier.height(12.dp))
    }
}
