package com.rovian.forma.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.BuiltInThemes
import com.rovian.forma.design.ContinuousRoundedShape
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.LocalRovianReducedMotion
import com.rovian.forma.design.LocalRovianType
import com.rovian.forma.design.Motion
import com.rovian.forma.design.RovianMotion
import com.rovian.forma.design.RovianWeights
import com.rovian.forma.design.overlaySurface
import com.rovian.forma.design.pressScale
import com.rovian.forma.design.rememberLivingTime
import com.rovian.forma.design.rememberRovianTypography
import com.rovian.forma.design.components.ExpandingWidgetGrid
import com.rovian.forma.design.components.FluidPullPanel
import com.rovian.forma.design.components.GenerationBox
import com.rovian.forma.design.components.GenerationRequest
import com.rovian.forma.design.components.GenerationState
import com.rovian.forma.design.components.IntelligenceOrb
import com.rovian.forma.design.components.MiniControls
import com.rovian.forma.design.components.MiniHome
import com.rovian.forma.design.components.OrbState
import com.rovian.forma.design.components.RollingNumber
import com.rovian.forma.design.components.ThemeMorph
import com.rovian.forma.design.components.Samples
import kotlin.math.roundToInt

enum class LabTab(val label: String) { TYPE("Type"), MOTION("Motion"), FLUID("Fluid"), WIDGETS("Widgets"), INTELLIGENCE("Intelligence"), THEME("Theme") }

/**
 * UI 27 lab: the new type, motion and components on their own, for review on a real device.
 * Nothing here changes any other Forma screen.
 */
@Composable
fun Ui27LabScreen(nav: FormaNav) {
    var tab by remember { mutableStateOf(LabTab.TYPE) }
    var localReduced by remember { mutableStateOf(false) }
    val type = rememberRovianTypography()
    CompositionLocalProvider(LocalRovianType provides type, LocalRovianReducedMotion provides (Motion.reduced || localReduced)) {
        Box(Modifier.fillMaxSize().overlaySurface()) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                ScreenHeader("UI 27 lab", onBack = { nav.back() })
                LabTabs(tab) { tab = it }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (tab) {
                        LabTab.TYPE -> TypeSpecimen()
                        LabTab.MOTION -> MotionDemo(localReduced) { localReduced = it }
                        LabTab.FLUID -> FluidDemo()
                        LabTab.WIDGETS -> WidgetsDemo()
                        LabTab.INTELLIGENCE -> IntelligenceDemo()
                        LabTab.THEME -> ThemeDemo()
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}

@Composable
private fun LabTabs(selected: LabTab, onSelect: (LabTab) -> Unit) {
    val p = LocalPalette.current
    val type = LocalRovianType.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LabTab.entries.forEach { t ->
            val on = t == selected
            val interaction = remember { MutableInteractionSource() }
            Box(Modifier.pressScale(interaction).clip(CircleShape)
                .background(if (on) p.ink else p.ink.copy(alpha = 0.06f))
                .clickable(interactionSource = interaction, indication = null, role = Role.Tab) { onSelect(t) }
                .padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(t.label, style = type.labelLarge, color = if (on) p.surface else p.ink)
            }
        }
    }
}

@Composable
fun LabButton(label: String, primary: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val type = LocalRovianType.current
    val interaction = remember { MutableInteractionSource() }
    Box(modifier.pressScale(interaction).clip(CircleShape)
        .background(if (primary) p.accent else p.ink.copy(alpha = 0.07f))
        .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
        .padding(horizontal = 18.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text(label, style = type.labelLarge, color = if (primary) p.accentInk else p.ink)
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = LocalRovianType.current.bodySmall, color = LocalPalette.current.inkMuted)
}

@Composable
private fun Heading(text: String) {
    Text(text, style = LocalRovianType.current.titleLarge, color = LocalPalette.current.ink)
}

@Composable
fun TypeSpecimen() {
    val p = LocalPalette.current
    val type = LocalRovianType.current
    val time by rememberLivingTime()
    Heading("Roboto Flex, 15 styles")
    Caption("Bundled with the app. Width 100, slant 0, grade 0, optical size follows the text size.")
    type.all.forEach { (name, style) ->
        Column(Modifier.fillMaxWidth()) {
            Text("$name  ${style.fontSize.value.roundToInt()}/${style.lineHeight.value.roundToInt()}  weight ${style.fontWeight?.weight}  tracking ${style.letterSpacing.value}",
                style = type.labelSmall, color = p.inkMuted)
            Text("Rovian Forma", style = style, color = p.ink, maxLines = 1)
        }
    }
    Heading("Weights")
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        RovianWeights.forEach { w ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Aa", style = type.headlineMedium.copy(fontWeight = FontWeight(w)), color = p.ink)
                Text("$w", style = type.labelSmall, color = p.inkMuted)
            }
        }
    }
    Heading("Numbers that change")
    val n = (time * 37f).roundToInt() % 2000
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Tabular", style = type.labelMedium, color = p.inkMuted, modifier = Modifier.width(96.dp))
        RollingNumber(n.toString(), type.headlineLarge, p.ink)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Proportional", style = type.labelMedium, color = p.inkMuted, modifier = Modifier.width(96.dp))
        Text(n.toString(), style = type.headlineLarge, color = p.ink)
    }
    Caption("Tabular figures keep the same width, so the text beside a changing number never shifts.")
}

@Composable
fun MotionDemo(localReduced: Boolean, onReduced: (Boolean) -> Unit) {
    val p = LocalPalette.current
    val type = LocalRovianType.current
    val reduced = LocalRovianReducedMotion.current
    Heading("Springs")
    Caption("Tap Play. Each dot moves on one UI 27 spring, from wherever it is, so you can tap again mid-flight.")
    var side by remember { mutableStateOf(false) }
    RovianMotion.springs.forEach { token ->
        val x by animateFloatAsState(if (side) 1f else 0f, RovianMotion.springOf(token, reduced), label = token.name)
        Column {
            Text("${token.name}  damping ${token.dampingRatio}  stiffness ${token.stiffness.roundToInt()}", style = type.labelSmall, color = p.inkMuted)
            BoxWithConstraints(Modifier.fillMaxWidth().height(28.dp)) {
                Box(Modifier.fillMaxWidth().height(2.dp).align(Alignment.Center).background(p.ink.copy(alpha = 0.08f)))
                Box(Modifier.offset(x = (maxWidth - 24.dp) * x).size(24.dp).align(Alignment.CenterStart).clip(CircleShape).background(p.accent))
            }
        }
    }
    LabButton("Play", primary = true) { side = !side }

    Heading("Button press")
    Caption("Down to 0.97 in 90 ms, back on a spring when you let go.")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LabButton("Primary", primary = true) {}
        LabButton("Secondary") {}
    }

    Heading("Floating panel")
    Caption("Rises 16 dp, scales from 0.97 and fades in over 320 ms on the Soft spring.")
    var panel by remember { mutableStateOf(false) }
    LabButton(if (panel) "Hide panel" else "Show panel") { panel = !panel }
    Box(Modifier.fillMaxWidth().height(120.dp)) {
        AnimatedVisibility(
            visible = panel,
            enter = fadeIn(tween(RovianMotion.Duration.Quick)) +
                slideInVertically(RovianMotion.springOf(RovianMotion.Soft, reduced)) { (RovianMotion.PanelRiseDp * 3).roundToInt() } +
                scaleIn(RovianMotion.springOf(RovianMotion.Soft, reduced), initialScale = RovianMotion.PanelScaleFrom),
            exit = fadeOut(tween(RovianMotion.Duration.Quick, easing = RovianMotion.Ease.Exit)) +
                scaleOut(tween(RovianMotion.Duration.Quick, easing = RovianMotion.Ease.Exit), targetScale = RovianMotion.PanelScaleFrom),
        ) {
            Box(Modifier.fillMaxWidth().height(110.dp).clip(ContinuousRoundedShape(28.dp))
                .background(p.ink.copy(alpha = 0.06f)).padding(18.dp)) {
                Text("A floating panel", style = type.titleMedium, color = p.ink)
            }
        }
    }

    Heading("App open")
    Caption("280 ms: scales from 0.94 and fades in while the wallpaper dims a little.")
    var app by remember { mutableStateOf(false) }
    val open by animateFloatAsState(if (app) 1f else 0f, tween(if (reduced) RovianMotion.Duration.Quick else RovianMotion.AppOpenMs,
        easing = RovianMotion.Ease.Standard), label = "open")
    Box(Modifier.fillMaxWidth().height(220.dp).clip(ContinuousRoundedShape(28.dp))
        .background(Brush.verticalGradient(Samples.dusk))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { app = !app }) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f * open)))
        if (open > 0.001f) {
            Box(Modifier.fillMaxSize().padding(10.dp).graphicsLayer {
                val s = RovianMotion.AppOpenScaleFrom + (1f - RovianMotion.AppOpenScaleFrom) * open
                scaleX = s; scaleY = s; alpha = open
            }.clip(ContinuousRoundedShape(22.dp)).background(p.surface).padding(16.dp)) {
                Text("An app", style = type.titleLarge, color = p.ink)
            }
        } else {
            Text("Tap to open", style = type.labelLarge, color = Color.White, modifier = Modifier.align(Alignment.Center))
        }
    }

    Heading("Reduced motion")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LabButton(if (localReduced) "Turn off" else "Turn on") { onReduced(!localReduced) }
        Caption(if (localReduced) "On here: movement becomes quick fades." else "Off here. Forma also follows the system setting.")
    }
}

@Composable
fun FluidDemo() {
    Heading("Control Centre gesture")
    Caption("Drag down anywhere in the frame. The panel follows your finger, the screen behind steps back and blurs, pulling past the end stretches, and a flick keeps its speed.")
    var request by remember { mutableStateOf<Boolean?>(null) }
    FluidPullPanel(Modifier.fillMaxWidth().aspectRatio(0.62f), openRequest = request,
        background = { MiniHome() }, panel = { MiniControls() })
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LabButton("Open", primary = true) { request = true }
        LabButton("Close") { request = false }
    }
}

@Composable
fun WidgetsDemo() {
    Heading("Widgets that grow in place")
    Caption("Tap a widget. It grows where it is and the others step back. Tap again, or around it, to put it back. Sample values, for motion only.")
    var expanded by remember { mutableStateOf<Int?>(null) }
    var temperature by remember { mutableFloatStateOf(21.5f) }
    var playing by remember { mutableStateOf(true) }
    ExpandingWidgetGrid(expanded, { expanded = it }, temperature, { temperature = it.coerceIn(16f, 28f) }, playing, { playing = it })
}

@Composable
fun IntelligenceDemo() {
    val time by rememberLivingTime()
    Heading("Nebula, listening")
    Caption("Drops out of the Island like a bead of liquid, follows your voice, turns while it thinks, and opens into the answer. The voice level here is simulated.")
    var orb by remember { mutableStateOf(OrbState.RESTING) }
    val level = if (orb == OrbState.LISTENING) (0.45f + 0.55f * RovianMotion.organic(time * 3.1f, 1f)).coerceIn(0f, 1f) else 0f
    IntelligenceOrb(orb, level) { AnswerCard() }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LabButton("Listen", primary = orb == OrbState.LISTENING) { orb = OrbState.LISTENING }
        LabButton("Think", primary = orb == OrbState.THINKING) { orb = OrbState.THINKING }
        LabButton("Answer", primary = orb == OrbState.ANSWERING) { orb = OrbState.ANSWERING }
        LabButton("Rest", primary = orb == OrbState.RESTING) { orb = OrbState.RESTING }
    }

    Heading("Generation box")
    Caption("Takes the size and shape that was asked for, and the theme's colour. No progress number unless the generator gives one.")
    var gen by remember { mutableIntStateOf(0) }
    val state = when (gen) { 1 -> GenerationState.DONE; 2 -> GenerationState.FAILED; else -> GenerationState.RUNNING }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GenerationBox(GenerationRequest("Square image", 1f), state, Modifier.weight(1f), onRetry = { gen = 0 }) { SampleResult() }
        GenerationBox(GenerationRequest("Wallpaper", 9f / 16f), state, Modifier.weight(0.6f), onRetry = { gen = 0 }) { SampleResult() }
    }
    GenerationBox(GenerationRequest("Wide widget", 2f), state, Modifier.fillMaxWidth(), corner = 24.dp, onRetry = { gen = 0 }) { SampleResult() }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LabButton("Generating", primary = gen == 0) { gen = 0 }
        LabButton("Done", primary = gen == 1) { gen = 1 }
        LabButton("Failed", primary = gen == 2) { gen = 2 }
    }
}

@Composable
fun AnswerCard() {
    val type = LocalRovianType.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Tomorrow", style = type.labelMedium, color = Color.White.copy(alpha = 0.7f))
        Text("Sunny, 27° at noon", style = type.headlineSmall, color = Color.White)
        Text("A light wind from the south-east in the afternoon.", style = type.bodyMedium, color = Color.White.copy(alpha = 0.8f))
    }
}

@Composable
fun SampleResult() {
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(Samples.result)))
}

@Composable
fun ThemeDemo() {
    Heading("Theme change")
    Caption("450 ms, every colour together, and never a white or black frame in between.")
    var index by remember { mutableIntStateOf(0) }
    ThemeMorph(index, Modifier.fillMaxWidth())
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BuiltInThemes.all.take(8).forEachIndexed { i, t ->
            LabButton(t.name, primary = i == index) { index = i }
        }
    }
}
