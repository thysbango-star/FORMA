package com.rovian.space

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

val Inter = FontFamily(Font(R.font.inter, FontWeight.Normal), Font(R.font.inter, FontWeight.Medium), Font(R.font.inter, FontWeight.SemiBold), Font(R.font.inter, FontWeight.Bold))

/** The Space's palette: a deep night canvas, Rovian blue, and two playful lights. */
object S {
    val canvas = Color(0xFF0A0B12)
    val ink = Color(0xFFF4F5FB)
    val muted = Color(0xFFA3A9B8)
    val faint = Color(0xFF747A8C)
    val blue = Color(0xFF2621F2)
    val violet = Color(0xFF7F7BFF)
    val pink = Color(0xFFFF7AB6)
    val glass = Color(0x14FFFFFF)
    val glassHi = Color(0x26FFFFFF)
    val rim = Color(0x22FFFFFF)
    val solid = Color(0xFF151724)
    val bad = Color(0xFFFF9C94)
}

enum class Tab(val label: String) { IMAGE("Image"), EMOJI("Emoji"), LIBRARY("Library") }

data class Start(val tab: Tab = Tab.IMAGE, val settings: Boolean = false, val ideas: List<Concept> = emptyList(), val mix: List<String> = emptyList(), val text: String = "")

class Shot(val made: Made, val bitmap: Bitmap) { val image: ImageBitmap = bitmap.asImageBitmap() }

/** What the Image tab holds, kept while you switch tabs. */
class ImageState {
    val concepts = mutableStateListOf<Concept>()
    var style by mutableStateOf(Catalog.styles.first())
    var customStyle by mutableStateOf("")
    var anyStyle by mutableStateOf(false)
    var description by mutableStateOf("")
    var person by mutableStateOf<Bitmap?>(null)
    val results = mutableStateListOf<Shot>()
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var group by mutableStateOf(Concept.Group.THEMES)
}

class EmojiState {
    val mix = mutableStateListOf<String>()
    var description by mutableStateOf("")
    var result by mutableStateOf<Shot?>(null)
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
}

class SpaceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val shared = if (intent?.action == Intent.ACTION_SEND) IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) else null
        // Extras the CI emulator run uses to open a tab with some ideas chosen (it never makes a picture).
        val start = Start(
            tab = intent?.getStringExtra("ci_tab")?.let { t -> Tab.entries.firstOrNull { it.name == t } } ?: Tab.IMAGE,
            settings = intent?.getBooleanExtra("ci_settings", false) == true,
            ideas = intent?.getStringExtra("ci_ideas")?.split(',')?.mapNotNull { Catalog.concept(it.trim()) }.orEmpty(),
            mix = intent?.getStringExtra("ci_mix")?.split(',', ' ')?.filter { it.isNotBlank() }.orEmpty(),
            // Words from Nude (or any app's text menu): they become the idea for a picture.
            text = Nude.ideaFrom(intent),
        )
        setContent { SpaceApp(shared, start) }
    }
}

@Composable
fun reducedMotion(): Boolean {
    val ctx = LocalContext.current
    return remember { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

@Composable
fun SpaceApp(shared: Uri?, start: Start = Start()) {
    val ctx = LocalContext.current
    val prefs = remember { SpacePrefs(ctx) }
    val engine = remember { Engine(prefs) }
    val library = remember { Library(ctx) }
    val scope = rememberCoroutineScope()
    val image = remember { ImageState().apply { concepts.addAll(start.ideas); description = start.text } }
    val emoji = remember { EmojiState().apply { mix.addAll(start.mix.take(3)) } }
    var tab by rememberSaveable { mutableStateOf(start.tab) }
    var settings by remember { mutableStateOf(start.settings) }
    var hasKey by remember { mutableStateOf(prefs.hasKey) }
    var version by remember { mutableIntStateOf(0) }
    val reduced = reducedMotion()
    val save = rememberSaver(library, scope)

    LaunchedEffect(shared) {
        if (shared != null) image.person = loadPhoto(ctx, shared)
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = S.blue, background = S.canvas, surface = S.solid)) {
        CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = Inter, color = S.ink, fontSize = 15.sp)) {
            Box(Modifier.fillMaxSize().background(S.canvas)) {
                Ambient(reduced)
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                    Header(onSettings = { settings = true })
                    TabPill(tab, reduced) { tab = it }
                    AnimatedVisibility(!hasKey && tab != Tab.LIBRARY) { SetupBanner { settings = true } }
                    AnimatedContent(
                        targetState = tab,
                        transitionSpec = {
                            if (reduced) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            else (fadeIn(tween(260)) + slideInVertically(tween(320)) { it / 14 }) togetherWith fadeOut(tween(160))
                        },
                        modifier = Modifier.weight(1f),
                        label = "tab",
                    ) { t ->
                        when (t) {
                            Tab.IMAGE -> ImageTab(image, engine, library, scope, hasKey, reduced, save, onNeedKey = { settings = true }) { version++ }
                            Tab.EMOJI -> EmojiTab(emoji, engine, library, scope, hasKey, reduced, save, onNeedKey = { settings = true }) { version++ }
                            Tab.LIBRARY -> LibraryTab(library, version, save) { version++ }
                        }
                    }
                }
                if (settings) SettingsSheet(prefs, reduced) { settings = false; hasKey = prefs.hasKey }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ chrome

@Composable
fun Ambient(reduced: Boolean) {
    val t by rememberInfiniteTransition(label = "ambient").animateFloat(0f, 1f, infiniteRepeatable(tween(28_000, easing = LinearEasing)), label = "t")
    val k = if (reduced) 0.2f else t
    Canvas(Modifier.fillMaxSize()) {
        val a = k * 2f * PI.toFloat()
        val w = size.width; val h = size.height
        val c1 = Offset(w * (0.2f + 0.1f * cos(a)), h * (0.18f + 0.06f * sin(a)))
        val c2 = Offset(w * (0.85f + 0.08f * sin(a)), h * (0.62f + 0.08f * cos(a)))
        drawCircle(Brush.radialGradient(listOf(S.blue.copy(alpha = 0.30f), Color.Transparent), c1, w * 0.8f), w * 0.8f, c1)
        drawCircle(Brush.radialGradient(listOf(S.pink.copy(alpha = 0.12f), Color.Transparent), c2, w * 0.7f), w * 0.7f, c2)
    }
}

@Composable
fun Header(onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 14.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("The Space", color = S.muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text("What shall we make?", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, lineHeight = 32.sp)
        }
        RoundButton(Icons.Rounded.Settings, "Settings", onSettings)
    }
}

@Composable
fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(S.glass).border(1.dp, S.rim, CircleShape)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = S.ink) }
}

@Composable
fun TabPill(tab: Tab, reduced: Boolean, onTab: (Tab) -> Unit) {
    BoxWithConstraints(
        Modifier.padding(horizontal = 18.dp, vertical = 8.dp).fillMaxWidth().height(46.dp)
            .clip(RoundedCornerShape(50)).background(S.glass).border(1.dp, S.rim, RoundedCornerShape(50)).padding(4.dp),
    ) {
        val seg = maxWidth / Tab.entries.size
        val x by animateDpAsState(seg * tab.ordinal, if (reduced) tween(0) else spring(dampingRatio = 0.78f, stiffness = 520f), label = "pill")
        Box(Modifier.offset(x = x).width(seg).height(38.dp).clip(RoundedCornerShape(50)).background(S.glassHi))
        Row(Modifier.fillMaxSize()) {
            Tab.entries.forEach { t ->
                Box(
                    Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(50))
                        .clickable(role = Role.Tab, onClickLabel = t.label) { onTab(t) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(t.label, fontWeight = if (t == tab) FontWeight.SemiBold else FontWeight.Medium, color = if (t == tab) S.ink else S.muted)
                }
            }
        }
    }
}

@Composable
fun SetupBanner(onSetUp: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 18.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(S.solid)
            .border(1.dp, S.rim, RoundedCornerShape(22.dp)).padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Connect Gemini to start", fontWeight = FontWeight.SemiBold)
            Text("The Space makes pictures with Google's Gemini, using your own key.", color = S.muted, fontSize = 13.sp, lineHeight = 17.sp)
        }
        Pill("Set up", primary = true, onClick = onSetUp)
    }
}

@Composable
fun Pill(label: String, primary: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.height(40.dp).clip(RoundedCornerShape(50))
            .background(if (primary && enabled) S.blue else S.glass)
            .border(1.dp, if (primary) Color.Transparent else S.rim, RoundedCornerShape(50))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (enabled) S.ink else S.faint) }
}

// ------------------------------------------------------------------------------------------------ Image

@Composable
fun ImageTab(
    st: ImageState, engine: Engine, library: Library, scope: CoroutineScope, hasKey: Boolean, reduced: Boolean,
    save: (Made) -> Unit, onNeedKey: () -> Unit, onMade: () -> Unit,
) {
    val ctx = LocalContext.current
    val pager = rememberPagerState { st.results.size }
    LaunchedEffect(st.results.size) { if (st.results.isNotEmpty()) { if (reduced) pager.scrollToPage(st.results.lastIndex) else pager.animateScrollToPage(st.results.lastIndex) } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { st.person = loadPhoto(ctx, uri) ?: run { st.error = "That photo didn't open."; null } }
    }
    val canCreate = st.description.isNotBlank() || st.concepts.isNotEmpty() || st.person != null

    fun create(edit: Boolean) {
        if (!hasKey) { onNeedKey(); return }
        if (st.busy || (!canCreate && !edit)) return
        val previous = if (edit) st.results.getOrNull(pager.currentPage) else null
        val req = Request(st.description, st.concepts.toList(), st.style, if (st.anyStyle) st.customStyle else "", st.person != null, previous != null)
        val prompt = Prompts.image(req)
        val images = buildList { st.person?.let { add(it) }; previous?.let { add(it.bitmap) } }
        val label = st.description.trim().ifEmpty { st.concepts.joinToString(", ") { it.label }.ifEmpty { "A picture" } }
        val styleLabel = if (st.anyStyle && st.customStyle.isNotBlank()) st.customStyle.trim() else st.style.label
        st.busy = true; st.error = null
        scope.launch {
            try {
                val bmp = engine.make(prompt, images)
                val made = library.add(bmp, Made.Kind.IMAGE, prompt, label, styleLabel)
                st.results.add(Shot(made, bmp))
                onMade()
            } catch (e: SpaceProblem) {
                st.error = e.message
            } catch (e: Exception) {
                st.error = "Something went wrong. Try again."
            } finally {
                st.busy = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Stage(st, pager, reduced, Modifier.weight(1f).fillMaxWidth())
        AnimatedVisibility(st.results.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Another version", enabled = !st.busy) { create(false) }
                Pill("Change it", enabled = !st.busy && canCreate) { create(true) }
                Pill("Save to Photos") { st.results.getOrNull(pager.currentPage)?.let { save(it.made) } }
                Pill("Share") { st.results.getOrNull(pager.currentPage)?.let { ctx.startActivity(library.share(it.made)) } }
            }
        }
        AnimatedVisibility(st.error != null) {
            Text(st.error.orEmpty(), color = S.bad, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp))
        }
        StyleRow(st)
        ConceptPicker(st, reduced)
        PromptBar(
            value = st.description, hint = if (st.results.isEmpty()) "Describe an image" else "Describe a change",
            onValue = { st.description = it.take(300) }, enabled = canCreate, busy = st.busy, onGo = { create(false) },
            leading = { PersonButton(st.person, onPick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, onClear = { st.person = null }) },
        )
    }
}

@Composable
fun Stage(st: ImageState, pager: PagerState, reduced: Boolean, modifier: Modifier) {
    BoxWithConstraints(modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight) * 0.74f
        val shape = RoundedCornerShape(side * 0.16f)
        Box(Modifier.size(side).clip(shape).background(S.glass).border(1.dp, S.rim, shape)) {
            if (st.results.isNotEmpty()) {
                HorizontalPager(pager, Modifier.fillMaxSize()) { i ->
                    val r = st.results[i]
                    Image(r.image, contentDescription = r.made.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            } else {
                EmptyStage(st, Modifier.fillMaxSize())
            }
            Fade(st.busy) { LiquidBusy(reduced, "Making your picture", Modifier.fillMaxSize()) }
        }
        Orbit(st.concepts, side, reduced) { st.concepts.remove(it) }
        if (st.results.size > 1) {
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                st.results.indices.forEach { i ->
                    val on = i == pager.currentPage
                    val w by animateDpAsState(if (on) 18.dp else 6.dp, spring(stiffness = Spring.StiffnessMediumLow), label = "dot")
                    Box(Modifier.width(w).height(6.dp).clip(RoundedCornerShape(50)).background(if (on) S.ink else S.faint))
                }
            }
        }
    }
}

@Composable
fun EmptyStage(st: ImageState, modifier: Modifier) {
    Box(modifier.background(Brush.linearGradient(listOf(Color(st.style.swatch).copy(alpha = 0.32f), Color.Transparent))), contentAlignment = Alignment.Center) {
        st.person?.let { p ->
            val img = remember(p) { p.asImageBitmap() }
            Image(img, contentDescription = "The person you chose", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.35f })
        }
        Text(
            when {
                st.person != null -> "Add ideas, or describe what they're doing."
                st.concepts.isNotEmpty() -> "Add more ideas, or describe the picture."
                else -> "Pick ideas below, describe a picture, or add a person."
            },
            color = S.muted, textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(28.dp),
        )
    }
}

/** The chosen ideas float around the picture, like Playground's bubbles. Tap one to take it away. */
@Composable
fun Orbit(concepts: List<Concept>, side: Dp, reduced: Boolean, onRemove: (Concept) -> Unit) {
    if (concepts.isEmpty()) return
    val t by rememberInfiniteTransition(label = "orbit").animateFloat(0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "spin")
    val bob by rememberInfiniteTransition(label = "bob").animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "bob")
    val density = LocalDensity.current
    val radius = with(density) { (side / 2 + 10.dp).toPx() }
    concepts.forEachIndexed { i, c ->
        val base = -PI.toFloat() / 2 + i * (2 * PI.toFloat() / concepts.size)
        val a = base + if (reduced) 0f else t * 2 * PI.toFloat()
        val lift = if (reduced) 0f else sin((bob + i * 0.21f) * 2 * PI.toFloat()) * with(density) { 3.dp.toPx() }
        key(c.id) {
            val grow = remember { Animatable(if (reduced) 1f else 0f) }
            LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 380f)) }
            Box(
                Modifier.offset { IntOffset((radius * cos(a)).roundToInt(), (radius * sin(a) + lift).roundToInt()) }
                    .graphicsLayer { scaleX = grow.value; scaleY = grow.value }
                    .size(46.dp).clip(CircleShape).background(S.solid).border(1.dp, S.glassHi, CircleShape)
                    .clickable(onClickLabel = "Remove ${c.label}", role = Role.Button) { onRemove(c) }
                    .semantics { contentDescription = c.label },
                contentAlignment = Alignment.Center,
            ) { Text(c.emoji, fontSize = 22.sp) }
        }
    }
}

/** Fades content in and out (outside any Column or Row, so it is the plain AnimatedVisibility). */
@Composable
fun Fade(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(tween(220)), exit = fadeOut(tween(320))) { content() }
}

@Composable
fun LiquidBusy(reduced: Boolean, label: String, modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "busy").animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "t")
    val breathe by rememberInfiniteTransition(label = "breathe").animateFloat(0.55f, 1f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "b")
    Box(modifier.semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().background(Color(0xD90A0B12))) {
            val w = size.width; val h = size.height
            val a = (if (reduced) 0.15f else t) * 2f * PI.toFloat()
            listOf(Triple(S.blue, 0f, 0.62f), Triple(S.pink, 2.1f, 0.48f), Triple(S.violet, 4.2f, 0.55f)).forEach { (c, ph, r) ->
                val center = Offset(w * (0.5f + 0.2f * cos(a + ph)), h * (0.5f + 0.17f * sin(a * 1.3f + ph)))
                drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.8f), c.copy(alpha = 0f)), center, w * r), w * r, center)
            }
        }
        Text("$label…", fontWeight = FontWeight.SemiBold, color = S.ink.copy(alpha = if (reduced) 1f else breathe))
    }
}

@Composable
fun StyleRow(st: ImageState) {
    LazyRow(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(Catalog.styles, key = { it.id }) { s ->
            Chip(selected = !st.anyStyle && st.style == s, onClick = { st.style = s; st.anyStyle = false }) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(Color(s.swatch)))
                Spacer(Modifier.width(8.dp))
                Text(s.label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
        item(key = "any") {
            Chip(selected = st.anyStyle, onClick = { st.anyStyle = !st.anyStyle }) { Text("Any style", fontSize = 14.sp, fontWeight = FontWeight.Medium) }
        }
    }
    AnimatedVisibility(st.anyStyle) {
        Field(st.customStyle, "Describe a style, like \"paper cut-out\"", Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) { st.customStyle = it.take(120) }
    }
}

@Composable
fun ConceptPicker(st: ImageState, reduced: Boolean) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 22.dp, end = 18.dp, top = 6.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Concept.Group.entries.forEach { g ->
            val on = g == st.group
            Text(
                g.title, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) S.ink else S.faint, fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Tab) { st.group = g }.padding(vertical = 6.dp),
            )
        }
    }
    LazyRow(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(Catalog.concepts.filter { it.group == st.group }, key = { it.id }) { c ->
            val on = c in st.concepts
            Chip(selected = on, onClick = {
                when {
                    on -> st.concepts.remove(c)
                    st.concepts.size >= 6 -> Toast.makeText(ctx, "Six ideas at most. Tap one around the picture to take it away.", Toast.LENGTH_SHORT).show()
                    else -> st.concepts.add(c)
                }
            }) {
                Text(c.emoji, fontSize = 16.sp)
                Spacer(Modifier.width(6.dp))
                Text(c.label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun Chip(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val scale by animateFloatAsState(if (selected) 1.05f else 1f, spring(dampingRatio = 0.5f, stiffness = 420f), label = "chip")
    Row(
        Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.height(40.dp).clip(RoundedCornerShape(50))
            .background(if (selected) S.blue else S.glass).border(1.dp, if (selected) Color.Transparent else S.rim, RoundedCornerShape(50))
            .clickable(role = Role.Checkbox, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
fun PersonButton(person: Bitmap?, onPick: () -> Unit, onClear: () -> Unit) {
    if (person == null) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(S.glass).clickable(onClickLabel = "Add a person from your photos", role = Role.Button, onClick = onPick),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Face, contentDescription = "Add a person from your photos", tint = S.ink) }
    } else {
        val img = remember(person) { person.asImageBitmap() }
        Box(Modifier.size(44.dp)) {
            Image(img, contentDescription = "The person you chose. Tap to change.", contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onPick))
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(20.dp).clip(CircleShape).background(S.solid)
                    .border(1.dp, S.rim, CircleShape).clickable(onClickLabel = "Remove the person", role = Role.Button, onClick = onClear),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, contentDescription = "Remove the person", tint = S.ink, modifier = Modifier.size(12.dp)) }
        }
    }
}

@Composable
fun PromptBar(value: String, hint: String, onValue: (String) -> Unit, enabled: Boolean, busy: Boolean, onGo: () -> Unit, leading: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(S.solid)
            .border(1.dp, S.rim, RoundedCornerShape(30.dp)).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        BasicTextField(
            value = value, onValueChange = onValue, singleLine = true,
            textStyle = TextStyle(color = S.ink, fontFamily = Inter, fontSize = 16.sp),
            cursorBrush = SolidColor(S.violet),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onGo() }),
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(hint, color = S.faint, fontSize = 16.sp)
                    inner()
                }
            },
        )
        val go = enabled && !busy
        val tint by animateFloatAsState(if (go) 1f else 0f, tween(200), label = "go")
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(androidx.compose.ui.graphics.lerp(S.glass, S.blue, tint))
                .clickable(enabled = go, onClickLabel = "Create", role = Role.Button, onClick = onGo),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Create", tint = if (go) S.ink else S.faint) }
    }
}

@Composable
fun Field(value: String, hint: String, modifier: Modifier = Modifier, secret: Boolean = false, onValue: (String) -> Unit) {
    BasicTextField(
        value = value, onValueChange = onValue, singleLine = true,
        textStyle = TextStyle(color = S.ink, fontFamily = Inter, fontSize = 15.sp),
        cursorBrush = SolidColor(S.violet),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(S.solid).border(1.dp, S.rim, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 13.dp),
        decorationBox = { inner -> Box { if (value.isEmpty()) Text(hint, color = S.faint, fontSize = 15.sp); inner() } },
    )
}

// ------------------------------------------------------------------------------------------------ Emoji

@Composable
fun EmojiTab(
    st: EmojiState, engine: Engine, library: Library, scope: CoroutineScope, hasKey: Boolean, reduced: Boolean,
    save: (Made) -> Unit, onNeedKey: () -> Unit, onMade: () -> Unit,
) {
    val ctx = LocalContext.current
    val canCreate = st.mix.isNotEmpty() || st.description.isNotBlank()
    fun create() {
        if (!hasKey) { onNeedKey(); return }
        if (st.busy || !canCreate) return
        val prompt = Prompts.emoji(st.mix.toList(), st.description)
        val label = (st.mix.joinToString("") + " " + st.description.trim()).trim()
        st.busy = true; st.error = null
        scope.launch {
            try {
                val sticker = withContext(Dispatchers.Default) { Pixels.clearBackground(engine.make(prompt)) }
                val made = library.add(sticker, Made.Kind.EMOJI, prompt, label, "Emoji")
                st.result = Shot(made, sticker)
                onMade()
            } catch (e: SpaceProblem) {
                st.error = e.message
            } catch (e: Exception) {
                st.error = "Something went wrong. Try again."
            } finally {
                st.busy = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight) * 0.78f
            Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Brush.radialGradient(listOf(S.violet.copy(alpha = 0.28f), Color.Transparent)), size.minDimension / 2)
                }
                val r = st.result
                when {
                    r != null -> Image(r.image, contentDescription = "Your new emoji: ${r.made.label}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(0.8f))
                    st.mix.isNotEmpty() -> Row(horizontalArrangement = Arrangement.spacedBy((-14).dp), verticalAlignment = Alignment.CenterVertically) {
                        st.mix.forEach { e -> Text(e, fontSize = 64.sp) }
                    }
                    else -> Text("Pick up to three emoji to mix, or describe a new one.", color = S.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(36.dp))
                }
                Fade(st.busy) { LiquidBusy(reduced, "Mixing", Modifier.fillMaxSize().clip(CircleShape)) }
            }
        }
        AnimatedVisibility(st.result != null) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Make another", enabled = !st.busy && canCreate) { create() }
                Pill("Share") { st.result?.let { ctx.startActivity(library.share(it.made)) } }
                Pill("Save to Photos") { st.result?.let { save(it.made) } }
                Pill("Start over") { st.result = null; st.mix.clear(); st.description = "" }
            }
        }
        AnimatedVisibility(st.error != null) {
            Text(st.error.orEmpty(), color = S.bad, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp))
        }
        val drawable = rememberDrawableEmoji()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(52.dp), modifier = Modifier.fillMaxWidth().height(184.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        ) {
            items(drawable, key = { it }) { e ->
                val on = e in st.mix
                val scale by animateFloatAsState(if (on) 1.12f else 1f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "e")
                Box(
                    Modifier.padding(3.dp).size(46.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
                        .background(if (on) S.blue.copy(alpha = 0.55f) else Color.Transparent)
                        .clickable(role = Role.Checkbox) {
                            when {
                                on -> st.mix.remove(e)
                                st.mix.size >= 3 -> st.mix.removeAt(0).also { st.mix.add(e) }
                                else -> st.mix.add(e)
                            }
                            st.result = null
                        },
                    contentAlignment = Alignment.Center,
                ) { Text(e, fontSize = 26.sp) }
            }
        }
        PromptBar(st.description, "Describe an emoji", { st.description = it.take(200) }, canCreate, st.busy, onGo = { create() })
    }
}

/**
 * The emoji this phone can draw: older Android (8 and 9) lacks the newer ones and shows a box instead. Android's
 * emoji compatibility font (downloaded through Google Play services) fills the gaps when it's there; the grid
 * grows once it has loaded.
 */
@Composable
fun rememberDrawableEmoji(): List<String> {
    var version by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        runCatching {
            androidx.emoji2.text.EmojiCompat.get().registerInitCallback(object : androidx.emoji2.text.EmojiCompat.InitCallback() {
                override fun onInitialized() { version++ }
            })
        }
    }
    return remember(version) {
        val paint = android.graphics.Paint()
        val compat = runCatching { androidx.emoji2.text.EmojiCompat.get().takeIf { it.loadState == androidx.emoji2.text.EmojiCompat.LOAD_STATE_SUCCEEDED } }.getOrNull()
        Catalog.emoji.filter { e ->
            paint.hasGlyph(e) || (compat != null && runCatching { compat.getEmojiMatch(e, Int.MAX_VALUE) == androidx.emoji2.text.EmojiCompat.EMOJI_SUPPORTED }.getOrDefault(false))
        }
    }
}

// ------------------------------------------------------------------------------------------------ Library

@Composable
fun LibraryTab(library: Library, version: Int, save: (Made) -> Unit, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by produceState<List<Made>?>(null, version) { value = library.all() }
    var open by remember { mutableStateOf<Made?>(null) }
    var confirm by remember { mutableStateOf<Made?>(null) }
    val list = items
    when {
        list == null -> Box(Modifier.fillMaxSize())
        list.isEmpty() -> Box(Modifier.fillMaxSize().padding(36.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Nothing here yet", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text("Pictures and emoji you make are kept here, on this phone.", color = S.muted, textAlign = TextAlign.Center)
            }
        }
        else -> LazyVerticalGrid(
            columns = GridCells.Adaptive(108.dp), modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(list, key = { it.id }) { m ->
                val thumb by produceState<ImageBitmap?>(null, m.id) { value = withContext(Dispatchers.IO) { thumbnail(library, m) } }
                Box(
                    Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(20.dp)).background(S.glass)
                        .clickable(onClickLabel = "Open ${m.label}", role = Role.Button) { open = m },
                    contentAlignment = Alignment.Center,
                ) {
                    thumb?.let {
                        Image(it, contentDescription = m.label, contentScale = if (m.kind == Made.Kind.EMOJI) ContentScale.Fit else ContentScale.Crop,
                            modifier = if (m.kind == Made.Kind.EMOJI) Modifier.fillMaxSize(0.8f) else Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
    open?.let { m ->
        BackHandler { open = null }
        val full by produceState<ImageBitmap?>(null, m.id) { value = library.bitmap(m)?.asImageBitmap() }
        Box(
            Modifier.fillMaxSize().background(Color(0xF00A0B12)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { open = null },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(18.dp)) {
                full?.let { Image(it, contentDescription = m.label, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(28.dp))) }
                Spacer(Modifier.height(12.dp))
                Text(m.label, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                Text(m.style, color = S.muted, fontSize = 13.sp)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Share") { ctx.startActivity(library.share(m)) }
                    Pill("Save to Photos") { save(m) }
                    Pill("Delete") { confirm = m }
                }
            }
        }
    }
    confirm?.let { m ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Delete this from The Space?") },
            text = { Text("It's removed from The Space on this phone. Copies you saved to Photos stay.") },
            confirmButton = { TextButton(onClick = { confirm = null; open = null; scope.launch { library.remove(m); onChanged() } }) { Text("Delete", color = S.bad) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Keep") } },
            containerColor = S.solid,
        )
    }
}

private fun thumbnail(library: Library, m: Made): ImageBitmap? {
    val o = BitmapFactory.Options().apply { inSampleSize = 4 }
    return BitmapFactory.decodeFile(library.file(m).path, o)?.asImageBitmap()
}

// ------------------------------------------------------------------------------------------------ Settings

@Composable
fun SettingsSheet(prefs: SpacePrefs, reduced: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var key by remember { mutableStateOf(prefs.key) }
    var model by remember { mutableStateOf(prefs.model) }
    var show by remember { mutableStateOf(false) }
    val rise = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 420f)) }
    BackHandler(onBack = onClose)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f * rise.value))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth().graphicsLayer { translationY = (1f - rise.value) * size.height }
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(S.solid)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .navigationBarsPadding().imePadding().padding(22.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(5.dp).clip(RoundedCornerShape(50)).background(S.rim))
            Spacer(Modifier.height(16.dp))
            Text("Connect Gemini", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "The Space makes pictures with Google's Gemini. Use your own key from Google AI Studio. " +
                    "Google may charge for pictures, depending on your plan with them.",
                color = S.muted, lineHeight = 21.sp,
            )
            if (prefs.fromNebula) {
                Spacer(Modifier.height(12.dp))
                Text("Using the Gemini key saved in Nebula. Paste one below only if The Space should use a different key.",
                    color = S.muted, lineHeight = 21.sp, fontSize = 14.sp)
            }
            Spacer(Modifier.height(16.dp))
            Text("Your key", fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Field(key, "Paste your Gemini API key", Modifier.weight(1f), secret = !show) { key = it }
                Spacer(Modifier.width(8.dp))
                Pill(if (show) "Hide" else "Show") { show = !show }
            }
            Spacer(Modifier.height(10.dp))
            Pill("Get a key from Google AI Studio") {
                Nude.open(ctx, "https://aistudio.google.com/apikey")
            }
            Spacer(Modifier.height(16.dp))
            Text("Picture model", fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Field(model, SpacePrefs.DEFAULT_MODEL) { model = it }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (prefs.key.isNotEmpty()) Pill("Remove key") { prefs.key = ""; key = ""; onClose() }
                Pill("Save", primary = true, enabled = key.trim().length >= 20) {
                    prefs.key = key; prefs.model = model.ifBlank { SpacePrefs.DEFAULT_MODEL }; onClose()
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Your key stays on this phone and is sent only to Google, when you make something.", color = S.faint, fontSize = 13.sp)
        }
    }
}

// ------------------------------------------------------------------------------------------------ helpers

/** Saves a picture to the phone's Photos, asking for storage on Android 8 and 9 the first time. */
@Composable
fun rememberSaver(library: Library, scope: CoroutineScope): (Made) -> Unit {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<Made?>(null) }
    fun run(m: Made) = scope.launch {
        val ok = library.saveToPhotos(m)
        Toast.makeText(ctx, if (ok) "Saved to Photos, in The Space album" else "Couldn't save to Photos", Toast.LENGTH_SHORT).show()
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val m = pending; pending = null
        if (granted && m != null) run(m) else if (m != null) Toast.makeText(ctx, "The Space needs storage access to save to Photos on this phone.", Toast.LENGTH_LONG).show()
    }
    return { m ->
        if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pending = m; ask.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else run(m)
    }
}

/** Opens a photo at a sensible size, the right way up. */
suspend fun loadPhoto(ctx: Context, uri: Uri, max: Int = 1024): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= max) sample *= 2
        val bmp = ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return@runCatching null
        val turn = ctx.contentResolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        val upright = if (turn != 0) Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(turn.toFloat()) }, true) else bmp
        Pixels.fit(upright, max)
    }.getOrNull()
}
