package com.rovian.forma.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Motion
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.platform.GetState
import com.rovian.forma.platform.GetStep
import com.rovian.forma.resources.Res
import com.rovian.forma.resources.soreno_icon
import com.rovian.forma.state.FormaStore
import org.jetbrains.compose.resources.painterResource

/** Soreno's own icon, the glass "S" on blush. */
@Composable
fun SorenoMark(size: Dp) {
    Image(painterResource(Res.drawable.soreno_icon), "Soreno", Modifier.size(size).clip(RoundedCornerShape(size * 0.24f)), contentScale = ContentScale.Crop)
}

/** What a Soreno state says underneath the card, in plain words. */
fun sorenoLine(s: GetState, installed: Boolean): String = when {
    installed || s.step == GetStep.DONE -> "Soreno is on your phone. Open it any time from your apps."
    s.step == GetStep.LOOKING -> "Finding the newest Soreno…"
    s.step == GetStep.DOWNLOADING -> "Downloading: ${mb(s.done)} of ${mb(s.total)}"
    s.step == GetStep.READY -> "Downloaded and checked. Tap Install and Android will ask you to confirm."
    s.step == GetStep.ALLOW -> "Turn on \"Allow from this source\" for Forma, then come back here."
    s.step == GetStep.INSTALLING -> "Android is asking you to confirm the install."
    s.step == GetStep.FAILED -> s.error ?: "Something went wrong. Try again."
    else -> "It installs and updates every Rovian app, and checks each one before it reaches your phone."
}

private fun mb(bytes: Long): String {
    val tenths = (bytes * 10 / (1024 * 1024)).toInt()
    return "${tenths / 10}.${tenths % 10} MB"
}

/**
 * Soreno as one row: its icon, its name, and an App Store style button that turns into a progress ring while it
 * downloads, then into Open. Used in setup, the App Library and Settings.
 */
@Composable
fun SorenoCard(store: FormaStore, modifier: Modifier = Modifier, showLine: Boolean = true) {
    val apps by store.platform.apps.collectAsState()
    val installed = store.sorenoInstalled(apps)
    val s = store.sorenoGet
    GroupCard(modifier) {
        Row(Modifier.fillMaxWidth().padding(Space.s4), verticalAlignment = Alignment.CenterVertically) {
            SorenoMark(56.dp)
            Spacer(Modifier.width(Space.s3))
            Column(Modifier.weight(1f)) {
                T("Soreno", TypeScale.headline, maxLines = 1)
                Muted("Rovian's app store", TypeScale.caption, maxLines = 1)
            }
            GetButton(s, installed,
                onGet = { store.getSoreno() },
                onOpen = { apps.firstOrNull { it.packageName == store.soreno.packageName }?.let { store.platform.launch(it) } })
        }
        if (showLine) AnimatedContent(sorenoLine(s, installed), label = "soreno-line",
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }) { line ->
            Muted(line, TypeScale.caption, modifier = Modifier.padding(start = Space.s4, end = Space.s4, bottom = Space.s4))
        }
    }
}

private enum class Face { GET, INSTALL, RETRY, SPIN, RING, OPEN }

/** "Get" → a ring that fills as it downloads → "Open". The pill and the ring trade places with a soft scale. */
@Composable
fun GetButton(s: GetState, installed: Boolean, onGet: () -> Unit, onOpen: () -> Unit) {
    val p = LocalPalette.current
    val face = when {
        installed || s.step == GetStep.DONE -> Face.OPEN
        s.step == GetStep.DOWNLOADING -> Face.RING
        s.step == GetStep.LOOKING || s.step == GetStep.ALLOW || s.step == GetStep.INSTALLING -> Face.SPIN
        s.step == GetStep.READY -> Face.INSTALL
        s.step == GetStep.FAILED -> Face.RETRY
        else -> Face.GET
    }
    Box(Modifier.heightIn(min = 44.dp).widthIn(min = 76.dp), contentAlignment = Alignment.Center) {
        AnimatedContent(face, label = "get-button", transitionSpec = {
            (fadeIn(tween(200)) + scaleIn(Motion.rise(), initialScale = 0.7f)) togetherWith (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.7f))
        }) { f ->
            when (f) {
                Face.GET, Face.INSTALL, Face.RETRY, Face.OPEN -> {
                    val label = when (f) { Face.GET -> "Get"; Face.INSTALL -> "Install"; Face.RETRY -> "Try again"; else -> "Open" }
                    val shape = RoundedCornerShape(50)
                    Box(Modifier.pressable(onClick = if (f == Face.OPEN) onOpen else onGet).clip(shape).background(p.accent)
                        .heightIn(min = 36.dp).padding(horizontal = Space.s4, vertical = Space.s2), contentAlignment = Alignment.Center) {
                        T(label, TypeScale.callout, p.accentInk, weight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                Face.RING -> {
                    val f2 by animateFloatAsState(s.fraction, tween(260))
                    Canvas(Modifier.size(34.dp).semantics { contentDescription = "Downloading, ${(s.fraction * 100).toInt()} percent" }) {
                        val w = 3.dp.toPx(); val inset = w / 2
                        val box = Size(size.width - w, size.height - w)
                        drawArc(p.ink.copy(alpha = 0.14f), 0f, 360f, false, Offset(inset, inset), box, style = Stroke(w))
                        drawArc(p.accent, -90f, 360f * f2, false, Offset(inset, inset), box, style = Stroke(w, cap = StrokeCap.Round))
                        val sq = size.width * 0.26f
                        drawRoundRect(p.accent, Offset((size.width - sq) / 2, (size.height - sq) / 2), Size(sq, sq), androidx.compose.ui.geometry.CornerRadius(sq * 0.25f))
                    }
                }
                Face.SPIN -> {
                    val spin by rememberInfiniteTransition(label = "get-spin").animateFloat(0f, 360f,
                        infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "get-spin-angle")
                    Canvas(Modifier.size(34.dp).semantics { contentDescription = "Working" }) {
                        val w = 3.dp.toPx(); val inset = w / 2
                        drawArc(p.ink.copy(alpha = 0.14f), 0f, 360f, false, Offset(inset, inset), Size(size.width - w, size.height - w), style = Stroke(w))
                        drawArc(p.accent, spin - 90f, 90f, false, Offset(inset, inset), Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
                    }
                }
            }
        }
    }
}

/** The setup step: Soreno comes with Forma, the way the App Store comes with an iPhone. */
@Composable
fun SorenoStep(store: FormaStore) {
    T("Soreno comes with Forma", TypeScale.title1)
    Muted("Soreno is Rovian's app store. It gets you every Rovian app, keeps them up to date, and checks each one before it reaches your phone.",
        TypeScale.body, modifier = Modifier.padding(top = Space.s2, bottom = Space.s5))
    SorenoCard(store)
    Spacer(Modifier.size(Space.s3))
    Muted("Soreno comes from Rovian's GitHub releases. Android asks you to confirm before it's installed.", TypeScale.caption)
}

/** The App Library's offer, while Soreno isn't on the phone yet. "Not now" puts it away. */
@Composable
fun SorenoOffer(store: FormaStore, modifier: Modifier = Modifier) {
    val apps by store.platform.apps.collectAsState()
    if (!store.platform.canInstallApps || store.prefs.sorenoLater || store.sorenoInstalled(apps)) return
    Column(modifier) {
        SorenoCard(store)
        if (!store.sorenoGet.busy) Row(Modifier.fillMaxWidth().padding(top = Space.s2), horizontalArrangement = Arrangement.End) {
            PillButton("Not now") { store.updatePrefs { it.copy(sorenoLater = true) } }
        }
    }
}
