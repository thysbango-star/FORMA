package com.rovian.forma.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rovian.forma.design.Motion
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.intelligence.Extract
import com.rovian.forma.intelligence.Summarizer
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.model.WallpaperKind
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Ink = Color(0xFFF5F7FA)
private val Obsidian = Color(0xFF05070C)

/**
 * The liquid intelligence panel: a black surface that flows up out of the edge. While it is
 * small its top pinches into a neck with soft shoulders; as it opens the neck widens until the
 * panel is a clean rounded sheet. [open] 0..1 drives the shape.
 */
class LiquidTabShape(private val open: Float, private val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width; val h = size.height
        val r = radius * density.density
        val neckW = w * (0.42f + 0.58f * open)
        val shoulder = (1f - open) * 34f * density.density
        val left = (w - neckW) / 2f; val right = left + neckW
        val path = Path().apply {
            moveTo(0f, h)
            lineTo(0f, shoulder + r)
            quadraticTo(0f, shoulder, r, shoulder)
            if (open < 0.98f) {
                lineTo((left - r).coerceAtLeast(r), shoulder)
                cubicTo(left, shoulder, left - r * 0.2f, 0f, left + r, 0f)
                lineTo(right - r, 0f)
                cubicTo(right + r * 0.2f, 0f, right, shoulder, (right + r).coerceAtMost(w - r), shoulder)
            }
            lineTo(w - r, shoulder)
            quadraticTo(w, shoulder, w, shoulder + r)
            lineTo(w, h)
            close()
        }
        return Outline.Generic(path)
    }
}

/** The glass ring: Rovian's "thinking" mark, a softly lit torus that turns while it works. */
@Composable
fun GlassRing(size: androidx.compose.ui.unit.Dp, spinning: Boolean = true, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "ring")
    val angle by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "a")
    Canvas(modifier.size(size)) {
        val st = this.size.minDimension * 0.2f
        val rr = this.size.minDimension / 2f - st
        rotate(if (spinning && !Motion.reduced) angle else 0f) {
            drawCircle(Brush.sweepGradient(listOf(Color.White, Color(0xFFD9C8FF), Color(0xFFFFD2B8), Color.White, Color(0xFFBFD6FF), Color.White)),
                radius = rr, style = Stroke(st))
        }
        drawCircle(Color.White.copy(alpha = 0.35f), radius = rr + st * 0.7f, style = Stroke(st * 0.25f))
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent)), radius = rr + st * 2f)
    }
}

/** Text that comes into focus character by character ("Hello" in the reference). */
@Composable
fun TextReveal(text: String, style: TextStyle, color: Color = Ink, durationMs: Int = 900, modifier: Modifier = Modifier) {
    val progress = remember(text) { Animatable(if (Motion.reduced) 1f else 0f) }
    LaunchedEffect(text) { if (!Motion.reduced) progress.animateTo(1f, tween(durationMs, easing = LinearEasing)) }
    val n = text.length.coerceAtLeast(1)
    val annotated = buildAnnotatedString {
        text.forEachIndexed { i, c ->
            val local = ((progress.value * (n + 4)) - i).coerceIn(0f, 4f) / 4f
            withStyle(SpanStyle(color = color.copy(alpha = local))) { append(c) }
        }
    }
    Text(annotated, style = style, modifier = modifier)
}

@Composable
fun IntelligenceScreen(store: FormaStore, nav: FormaNav, mode: IntelMode) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))) {
        when (mode) {
            IntelMode.WRITE -> WritingTools(store, nav)
            IntelMode.SUMMARY -> SummaryView(store, nav)
            IntelMode.LOOKUP -> LookUp(store, nav)
        }
    }
}

@Composable
private fun LiquidPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val open = remember { Animatable(0f) }
    LaunchedEffect(Unit) { open.animateTo(1f, Motion.settle()) }
    Box(modifier.fillMaxWidth().clip(LiquidTabShape(open.value.coerceIn(0f, 1f), 30f)).background(Obsidian)
        .padding(top = (40 * (1f - open.value.coerceIn(0f, 1f))).dp)) { content() }
}

@Composable
private fun PanelHeader(title: String, nav: FormaNav) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.s5, vertical = Space.s4), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFD9C8FF), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Space.s2))
        T(title, TypeScale.headline, Ink, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.Close, "Close", tint = Ink.copy(alpha = 0.7f), modifier = Modifier.size(24.dp).pressable { nav.back() })
    }
}

@Composable
private fun DarkChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, primary: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (primary) Color.White else Color.White.copy(alpha = 0.1f)).pressable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = if (primary) Obsidian else Ink, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
        T(label, TypeScale.callout.copy(fontWeight = FontWeight.Medium), if (primary) Obsidian else Ink, maxLines = 1)
    }
}

// ---- Writing tools --------------------------------------------------------------------------

@Composable
private fun WritingTools(store: FormaStore, nav: FormaNav) {
    val platform = store.platform
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(nav.inboxText) }
    var result by remember { mutableStateOf<String?>(null) }
    var label by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).imePadding(), verticalArrangement = Arrangement.Bottom) {
        LiquidPanel {
            Column(Modifier.heightIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(bottom = Space.s5)) {
                PanelHeader("Writing tools", nav)
                Box(Modifier.padding(horizontal = Space.s5).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.07f)).padding(Space.s4)) {
                    BasicTextField(text, { text = it; result = null }, textStyle = TypeScale.body.copy(color = Ink), cursorBrush = SolidColor(Color(0xFFD9C8FF)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp),
                        decorationBox = { inner -> if (text.isEmpty()) T("Write or paste text…", TypeScale.body, Ink.copy(alpha = 0.4f)); inner() })
                }
                LazyRow(Modifier.padding(Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                    item { DarkChip("Paste", Icons.Rounded.ContentPaste) { platform.clipboardText()?.let { text = it; result = null } } }
                    item { DarkChip("Proofread", Icons.Rounded.Spellcheck) {
                        val (fixed, n) = Summarizer.proofread(text); label = if (n == 0) "Looks good. No changes needed." else "Fixed $n ${if (n == 1) "thing" else "things"}."; result = fixed } }
                    item { DarkChip("Summary", Icons.Rounded.ShortText) { label = "Summary"; result = Summarizer.summarize(text, 2).joinToString(" ") } }
                    item { DarkChip("Key points", Icons.Rounded.FormatListBulleted) { label = "Key points"; result = Summarizer.keyPoints(text).joinToString("\n") { "•  $it" } } }
                    item { DarkChip("Shorter", Icons.Rounded.Compress) { label = "Shorter"; result = Summarizer.shorter(text) } }
                    item { DarkChip("Reply ideas", Icons.Rounded.Reply) {
                        working = true; label = "Reply ideas"
                        scope.launch { val r = platform.smartReplies(listOf(text)); result = r.ifEmpty { listOf("Smart replies need a short message in English.") }.joinToString("\n"); working = false } } }
                }
                if (working) Row(Modifier.padding(horizontal = Space.s5), verticalAlignment = Alignment.CenterVertically) { GlassRing(28.dp); Spacer(Modifier.width(Space.s3)); T("Working on it…", TypeScale.callout, Ink) }
                result?.let { r ->
                    Column(Modifier.padding(horizontal = Space.s5).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.1f)).padding(Space.s4)) {
                        T(label, TypeScale.caption, Color(0xFFD9C8FF))
                        Spacer(Modifier.height(6.dp))
                        TextReveal(r, TypeScale.body, durationMs = (r.length * 12).coerceIn(400, 1600))
                        Row(Modifier.padding(top = Space.s3), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                            DarkChip("Use this", Icons.Rounded.Check, primary = true) { text = r; result = null }
                            DarkChip("Share", Icons.Rounded.IosShare) { platform.shareText(label, r) }
                        }
                    }
                }
                T("Runs on this device. Nothing is sent anywhere.", TypeScale.caption, Ink.copy(alpha = 0.45f), modifier = Modifier.padding(horizontal = Space.s5, vertical = Space.s3))
            }
        }
    }
}

// ---- Summaries --------------------------------------------------------------------------------

private data class Article(val title: String, val byline: String?, val body: String)

private fun stripHtml(html: String): Article {
    val title = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)?.groupValues?.get(1)?.trim() ?: "Article"
    val author = Regex("<meta[^>]+name=[\"']author[\"'][^>]+content=[\"']([^\"']+)", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
    val paragraphs = Regex("<p[^>]*>(.*?)</p>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).findAll(html)
        .map { it.groupValues[1].replace(Regex("<[^>]+>"), "").trim() }.filter { it.length > 60 }.toList()
    val body = paragraphs.joinToString(" ").let(::entities)
    return Article(entities(title).take(120), author?.let(::entities), body)
}

private fun entities(s: String) = s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&rsquo;", "’").replace("&lsquo;", "‘")
    .replace("&ldquo;", "“").replace("&rdquo;", "”").replace("&nbsp;", " ").replace("&mdash;", "—").replace("&ndash;", "–").replace(Regex("\\s+"), " ")

@Composable
private fun SummaryView(store: FormaStore, nav: FormaNav) {
    val platform = store.platform
    val input = nav.inboxText.trim()
    var article by remember { mutableStateOf<Article?>(null) }
    var failed by remember { mutableStateOf(false) }
    var showSummary by remember { mutableStateOf(false) }
    LaunchedEffect(input) {
        val url = Regex("https?://\\S+").find(input)?.value
        if (url != null) {
            val html = platform.httpGet(url)
            if (html == null) failed = true else article = stripHtml(html).let { if (it.body.isBlank()) it.copy(body = input) else it }
        } else article = Article(input.split(Regex("[.!?\\n]")).first().take(60).ifBlank { "Your text" }, null, input)
    }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars), verticalArrangement = Arrangement.Bottom) {
        LiquidPanel {
            Column(Modifier.fillMaxWidth().heightIn(max = 620.dp).verticalScroll(rememberScrollState()).padding(bottom = Space.s6), horizontalAlignment = Alignment.CenterHorizontally) {
                PanelHeader("Summary", nav)
                val a = article
                when {
                    failed -> { T("Couldn't open that page. Check your connection.", TypeScale.callout, Ink, modifier = Modifier.padding(Space.s5)) }
                    a == null -> { GlassRing(44.dp, modifier = Modifier.padding(Space.s6)); T("Reading…", TypeScale.callout, Ink.copy(alpha = 0.6f)) }
                    else -> {
                        T(a.title, TypeScale.title2.copy(fontWeight = FontWeight.Normal), Ink, modifier = Modifier.padding(horizontal = Space.s5))
                        a.byline?.let { T("Article by $it", TypeScale.callout, Ink.copy(alpha = 0.4f)) }
                        Spacer(Modifier.height(Space.s4))
                        if (!showSummary) {
                            Box(Modifier.clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(Color(0xFFFFD2B8), Color(0xFFD9C8FF))))
                                .padding(2.dp).clip(RoundedCornerShape(50)).background(Obsidian).pressable { showSummary = true }.padding(horizontal = 20.dp, vertical = 10.dp)) {
                                T("View Summary", TypeScale.callout, Ink)
                            }
                        } else {
                            Column(Modifier.padding(horizontal = Space.s5)) {
                                Summarizer.keyPoints(a.body, 4).forEachIndexed { i, s ->
                                    Row(Modifier.padding(vertical = 5.dp)) {
                                        T("•", TypeScale.body, Color(0xFFD9C8FF)); Spacer(Modifier.width(Space.s2))
                                        TextReveal(s, TypeScale.body, durationMs = 500 + i * 250)
                                    }
                                }
                                Row(Modifier.padding(top = Space.s3), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                                    DarkChip("Share", Icons.Rounded.IosShare) { platform.shareText(a.title, a.title + "\n\n" + Summarizer.keyPoints(a.body, 4).joinToString("\n") { "• $it" }) }
                                    DarkChip("Writing tools", Icons.Rounded.EditNote) { nav.replace(Route.Intelligence(IntelMode.WRITE)); nav.inboxText = a.body }
                                }
                                T("Summarised on this device.", TypeScale.caption, Ink.copy(alpha = 0.45f), modifier = Modifier.padding(top = Space.s3))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---- Visual look up -------------------------------------------------------------------------

@Composable
private fun LookUp(store: FormaStore, nav: FormaNav) {
    val platform = store.platform
    val image = nav.inboxImage
    var labels by remember { mutableStateOf<List<Pair<String, Float>>?>(null) }
    var text by remember { mutableStateOf("") }
    LaunchedEffect(image) {
        if (image != null) {
            delay(350)
            text = try { platform.recognizeText(image) } catch (_: Throwable) { "" }
            labels = try { platform.labelImage(image) } catch (_: Throwable) { emptyList() }
        }
    }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(Space.s4), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        if (image == null) {
            T("Choose a photo to look up.", TypeScale.headline, Ink)
            Spacer(Modifier.height(Space.s3))
            DarkChip("Choose photo", Icons.Rounded.Image, primary = true) { platform.pickImage { if (it != null) { nav.inboxImage = it } } }
            return@Column
        }
        Box(Modifier.fillMaxWidth().aspectRatio(image.width.toFloat() / image.height.coerceAtLeast(1)).heightIn(max = 460.dp).clip(RoundedCornerShape(28.dp)), contentAlignment = Alignment.Center) {
            Image(image, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (labels == null) GlassRing(56.dp)
        }
        AnimatedVisibility(labels != null, enter = expandVertically(Motion.settle()) + fadeIn()) {
            val found = labels.orEmpty()
            Box(Modifier.padding(top = Space.s3)) {
                LiquidPanel {
                    Column(Modifier.padding(Space.s5)) {
                        val top = found.take(4).map { it.first }
                        T(if (top.isEmpty()) "Nothing recognised" else "Looks like " + top.joinToString(", ").lowercase(), TypeScale.headline, Ink)
                        val sugg = remember(text) { Extract.suggestions(text) }
                        LazyRow(Modifier.padding(top = Space.s3), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                            if (top.isNotEmpty()) item { DarkChip("Find this place", Icons.Rounded.TravelExplore, primary = true) { platform.openMaps(top.take(2).joinToString(" ")) } }
                            items(sugg) { s -> DarkChip(s.label, Icons.Rounded.EventAvailable) { runSuggestion(store, s) } }
                            if (text.isNotBlank()) item { DarkChip("Copy text", Icons.Rounded.ContentCopy) { platform.shareText("Text from photo", text) } }
                            if (text.length > 120) item { DarkChip("Summarise", Icons.Rounded.ShortText) { nav.replace(Route.Intelligence(IntelMode.SUMMARY)); nav.inboxText = text } }
                            item { DarkChip("Edit", Icons.Rounded.Edit) { platform.editImage(image) } }
                            item { DarkChip("Make wallpaper", Icons.Rounded.Wallpaper) {
                                store.platform.saveWallpaper(image, "home"); store.platform.saveWallpaper(null, "subject")
                                store.updatePrefs { it.copy(wallpaper = it.wallpaper.copy(kind = WallpaperKind.PHOTO)) }
                                nav.replace(Route.WallpaperStudio)
                            } }
                        }
                        if (text.isNotBlank()) {
                            T("Text in photo", TypeScale.caption, Color(0xFFD9C8FF), modifier = Modifier.padding(top = Space.s3))
                            T(text.take(400), TypeScale.callout, Ink.copy(alpha = 0.8f), maxLines = 6)
                        }
                        T("Recognised on this device. The photo isn't uploaded.", TypeScale.caption, Ink.copy(alpha = 0.45f), modifier = Modifier.padding(top = Space.s3))
                    }
                }
            }
        }
    }
}

