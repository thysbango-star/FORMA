package com.rovian.forma.ui

import com.rovian.forma.design.GlassRole
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Motion
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.design.shapeLg
import com.rovian.forma.design.shapeMd
import com.rovian.forma.model.MaterialKind

@Composable
fun T(
    text: String,
    style: TextStyle = TypeScale.body,
    color: Color = LocalPalette.current.ink,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    weight: FontWeight? = null,
) {
    Text(text, modifier = modifier, style = if (weight != null) style.copy(fontWeight = weight) else style,
        color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Muted(text: String, style: TextStyle = TypeScale.callout, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) =
    T(text, style, LocalPalette.current.inkMuted, modifier, maxLines)

/**
 * Touch response: the surface compresses slightly and springs back (Settle). Keyboard focus
 * (Windows, a keyboard on Android) draws a ring; touch never does.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressable(
    enabled: Boolean = true,
    scaleDown: Float = 0.94f,
    role: Role? = Role.Button,
    focusShape: Shape = RoundedCornerShape(16.dp),
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val s by animateFloatAsState(if (pressed) scaleDown else 1f, Motion.settle())
    this
        .graphicsLayer { scaleX = s; scaleY = s }
        .then(if (focused) Modifier.border(2.dp, LocalPalette.current.ink.copy(alpha = 0.7f), focusShape) else Modifier)
        .combinedClickable(interactionSource = source, indication = null, enabled = enabled, role = role, onLongClick = onLongClick, onClick = onClick)
}

/** An icon-only control: a small glyph inside a full 44 dp touch area, with a spoken name. */
@Composable
fun IconAction(icon: ImageVector, contentDescription: String, modifier: Modifier = Modifier, tint: Color = LocalPalette.current.ink, glyph: Dp = 22.dp, onClick: () -> Unit) {
    Box(modifier.size(44.dp).pressable(focusShape = CircleShape, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(glyph))
    }
}

/**
 * A delete control that asks once, in place: the first tap turns the bin into a named button
 * ("Delete Gaming"), the second tap deletes. It turns back after four seconds untouched.
 */
@Composable
fun ConfirmDelete(what: String, verb: String = "Delete", onConfirm: () -> Unit) {
    val p = LocalPalette.current
    var armed by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(armed) { if (armed) { kotlinx.coroutines.delay(4000); armed = false } }
    if (!armed) IconAction(Icons.Rounded.Delete, "$verb $what", tint = p.inkMuted, glyph = 20.dp) { armed = true }
    else Box(
        Modifier.heightIn(min = 36.dp).pressable(focusShape = RoundedCornerShape(50)) { armed = false; onConfirm() }
            .clip(RoundedCornerShape(50)).background(Color(0xFFD93A3A)).padding(horizontal = Space.s3, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) { T("$verb $what", TypeScale.callout, Color.White, maxLines = 1, weight = FontWeight.SemiBold) }
}

/** Fades the trailing edge of a horizontal row that scrolls, so cut-off items read as "more". */
fun Modifier.fadeTrailingEdge(show: Boolean, width: Dp = 28.dp): Modifier =
    if (!show) this else this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val w = width.toPx()
            drawRect(
                Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - w, endX = size.width),
                topLeft = Offset(size.width - w, 0f), size = androidx.compose.ui.geometry.Size(w, size.height),
                blendMode = BlendMode.DstIn,
            )
        }

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    role: GlassRole = GlassRole.SECONDARY,
    padding: Dp = Space.s4,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.glass(shapeLg(), role).padding(padding), content = content)
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    T(text, TypeScale.section, LocalPalette.current.inkMuted, modifier.padding(start = Space.s2, top = Space.s6, bottom = Space.s2).semantics { heading() })
}

@Composable
fun PillButton(
    label: String,
    icon: ImageVector? = null,
    primary: Boolean = false,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    val base = if (primary) Modifier.clip(shape).background(p.accent) else Modifier.glass(shape, GlassRole.SOLID)
    Row(
        modifier.pressable(enabled = enabled, onClick = onClick).then(base).heightIn(min = 44.dp)
            .padding(horizontal = Space.s4, vertical = Space.s2).graphicsLayer { alpha = if (enabled) 1f else 0.45f },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        val c = if (primary) p.accentInk else p.ink
        if (icon != null) { Icon(icon, null, tint = c, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(Space.s2)) }
        T(label, TypeScale.callout, c, weight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun RoundIconButton(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = 44.dp, active: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier.size(size).pressable(focusShape = CircleShape, onClick = onClick)
            .then(if (active) Modifier.clip(CircleShape).background(p.accent) else Modifier.glass(CircleShape, GlassRole.SOLID)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription, tint = if (active) p.accentInk else p.ink, modifier = Modifier.size(size * 0.45f)) }
}

/** Rovian toggle: the thumb snaps across with a slight stretch ("a neck thins, then snaps"). */
@Composable
fun RovianToggle(checked: Boolean, onChange: ((Boolean) -> Unit)?, enabled: Boolean = true) {
    val p = LocalPalette.current
    val x by animateDpAsState(if (checked) 22.dp else 2.dp, Motion.snapSpring())
    val stretch by animateFloatAsState(if (checked) 1f else 0f, Motion.snapSpring())
    Box(
        Modifier.size(50.dp, 30.dp).clip(CircleShape)
            .background(if (checked) p.ink else p.ink.copy(alpha = 0.16f))
            .then(
                if (onChange != null) Modifier
                    .semantics { stateDescription = if (checked) "On" else "Off" }
                    .pressable(enabled = enabled, scaleDown = 0.96f, role = Role.Switch, focusShape = CircleShape) { onChange(!checked) }
                else Modifier
            )
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f },
    ) {
        val wobble = (1f - kotlin.math.abs(stretch - 0.5f) * 2f) * 0.25f
        Box(
            Modifier.offset(x = x, y = 2.dp).size(26.dp).graphicsLayer { scaleX = 1f + wobble; scaleY = 1f - wobble * 0.4f }
                .clip(CircleShape).background(if (checked) p.surface else Color.White)
        )
    }
}

@Composable
fun SettingRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    badge: String? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val p = LocalPalette.current
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.pressable(scaleDown = 0.98f, onClick = onClick) else Modifier)
            .heightIn(min = 56.dp).padding(horizontal = Space.s4, vertical = Space.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(p.surface2), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = p.ink, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(Space.s3))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(title, TypeScale.body, maxLines = 2, modifier = Modifier.weight(1f, fill = false))
                if (badge != null) { Spacer(Modifier.width(Space.s2)); Badge(badge) }
            }
            if (subtitle != null) Muted(subtitle, TypeScale.caption.copy(fontWeight = FontWeight.Normal, letterSpacing = 0.sp))
        }
        trailing()
        if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, tint = p.inkMuted, modifier = Modifier.padding(start = Space.s2).size(20.dp))
    }
}

@Composable
fun Badge(text: String, color: Color = LocalPalette.current.ink) {
    // Plain muted text, no pill: it labels, it doesn't decorate.
    T(text, TypeScale.caption.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp), LocalPalette.current.inkMuted, maxLines = 1)
}

@Composable
fun ToggleRow(title: String, subtitle: String? = null, checked: Boolean, icon: ImageVector? = null, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    // The whole row is one switch for touch and for screen readers ("title, switch, on").
    SettingRow(
        title, subtitle, icon,
        modifier = Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
    ) { Spacer(Modifier.width(Space.s3)); RovianToggle(checked, null, enabled) }
}

@Composable
fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float> = 0f..1f, valueText: String? = null, onChange: (Float) -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s2)) {
        Row { T(title, TypeScale.callout, modifier = Modifier.weight(1f)); if (valueText != null) Muted(valueText, TypeScale.callout) }
        RovianSlider(value, onChange, range, Modifier.padding(top = Space.s2), label = title)
    }
}

/**
 * The Rovian slider: one continuous track, ink fill, a white thumb. Drag or tap anywhere on it;
 * arrow keys step by 5 %; screen readers can set the value directly.
 */
@Composable
fun RovianSlider(
    value: Float,
    onChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val p = LocalPalette.current
    val span = (range.endInclusive - range.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - range.start) / span).coerceIn(0f, 1f)
    var focused by remember { mutableStateOf(false) }
    val latest by androidx.compose.runtime.rememberUpdatedState(onChange)
    fun set(f: Float) = latest(range.start + f.coerceIn(0f, 1f) * span)
    BoxWithConstraints(
        modifier.fillMaxWidth().height(32.dp)
            .semantics {
                if (label != null) contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value, range)
                setProgress { v -> onChange(v.coerceIn(range.start, range.endInclusive)); true }
            }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (e.key) {
                    Key.DirectionRight, Key.DirectionUp -> { set(fraction + 0.05f); true }
                    Key.DirectionLeft, Key.DirectionDown -> { set(fraction - 0.05f); true }
                    else -> false
                }
            }
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .pointerInput(range) { detectTapGestures { o -> set(o.x / size.width) } }
            .pointerInput(range) { detectHorizontalDragGestures { change, _ -> set(change.position.x / size.width) } },
        contentAlignment = Alignment.CenterStart,
    ) {
        val thumb = 22.dp
        val travel = maxWidth - thumb
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(p.ink.copy(alpha = 0.10f)))
        Box(Modifier.width(thumb / 2 + travel * fraction).height(6.dp).clip(CircleShape).background(p.ink))
        Box(
            Modifier.graphicsLayer { translationX = (travel * fraction).toPx() }.size(thumb).clip(CircleShape)
                .background(Color.White)
                .border(if (focused) 2.dp else 1.dp, p.ink.copy(alpha = if (focused) 0.7f else 0.12f), CircleShape)
        )
    }
}

@Composable
fun <T> ChoiceChips(options: List<T>, selected: T, label: (T) -> String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val p = LocalPalette.current
    val state = rememberLazyListState()
    LazyRow(modifier.fadeTrailingEdge(state.canScrollForward), state = state, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
        items(options) { o ->
            val on = o == selected
            Box(
                Modifier.semantics { this.selected = on }
                    .pressable(role = Role.Tab, focusShape = RoundedCornerShape(50)) { onSelect(o) }
                    .then(if (on) Modifier.clip(RoundedCornerShape(50)).background(p.ink) else Modifier.clip(RoundedCornerShape(50)).background(p.surface2))
                    .padding(horizontal = Space.s4, vertical = Space.s2)
            ) { T(label(o), TypeScale.callout, if (on) p.surface else p.ink, maxLines = 1) }
        }
    }
}

/**
 * One choice from a short list, shown as rows in a single surface with dividers (not a stack of
 * cards). The chosen row carries an ink check; screen readers hear "selected".
 */
@Composable
fun <T> OptionList(
    options: List<T>,
    selected: T?,
    title: (T) -> String,
    blurb: (T) -> String? = { null },
    modifier: Modifier = Modifier,
    leading: (@Composable (T) -> Unit)? = null,
    onSelect: (T) -> Unit,
) {
    val p = LocalPalette.current
    GroupCard(modifier) {
        options.forEachIndexed { i, o ->
            val on = o == selected
            if (i > 0) Divider()
            Row(
                Modifier.fillMaxWidth().semantics { this.selected = on }
                    .pressable(scaleDown = 0.99f, role = Role.RadioButton) { onSelect(o) }
                    .heightIn(min = 56.dp).padding(horizontal = Space.s4, vertical = Space.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leading != null) { leading(o); Spacer(Modifier.width(Space.s3)) }
                Column(Modifier.weight(1f)) {
                    T(title(o), TypeScale.body, weight = FontWeight.SemiBold)
                    blurb(o)?.let { Muted(it, TypeScale.caption.copy(fontWeight = FontWeight.Normal, letterSpacing = 0.sp)) }
                }
                Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    if (on) Icon(Icons.Rounded.Check, null, tint = p.ink, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = Space.s4).height(1.dp).background(LocalPalette.current.ink.copy(alpha = 0.08f)))
}

@Composable
fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().glass(shapeLg(), GlassRole.SOLID), content = content)
}

@Composable
fun EmptyNote(icon: ImageVector, title: String, body: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(Space.s6), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = LocalPalette.current.inkMuted, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(Space.s2))
        T(title, TypeScale.headline)
        Muted(body, TypeScale.callout, modifier = Modifier.padding(top = Space.s1))
        if (action != null) { Spacer(Modifier.height(Space.s3)); PillButton(action, onClick = onAction) }
    }
}

fun controlIcon(key: String): ImageVector = when (key) {
    "wifi" -> Icons.Rounded.Wifi
    "bluetooth" -> Icons.Rounded.Bluetooth
    "data" -> Icons.Rounded.SignalCellularAlt
    "airplane" -> Icons.Rounded.AirplanemodeActive
    "flashlight" -> Icons.Rounded.FlashlightOn
    "brightness" -> Icons.Rounded.LightMode
    "volume" -> Icons.Rounded.VolumeUp
    "saver" -> Icons.Rounded.BatterySaver
    "dnd" -> Icons.Rounded.DoNotDisturbOn
    "location" -> Icons.Rounded.LocationOn
    "record" -> Icons.Rounded.FiberManualRecord
    "cast" -> Icons.Rounded.Cast
    "hotspot" -> Icons.Rounded.WifiTethering
    "devices" -> Icons.Rounded.Devices
    "rotation" -> Icons.Rounded.ScreenRotation
    "dark" -> Icons.Rounded.DarkMode
    "nfc" -> Icons.Rounded.Nfc
    "night" -> Icons.Rounded.NightsStay
    "vpn" -> Icons.Rounded.VpnKey
    else -> Icons.Rounded.Tune
}

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s3), verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton(Icons.Rounded.ArrowBack, "Back", size = 40.dp, onClick = onBack)
        Spacer(Modifier.width(Space.s3))
        T(title, TypeScale.title2, modifier = Modifier.weight(1f), maxLines = 1)
        trailing()
    }
}

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun ShapeBox(modifier: Modifier, content: @Composable () -> Unit) = Box(modifier.clip(shapeMd())) { content() }

@Composable
fun RovianTextField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null,
    singleLine: Boolean = true,
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    onDone: () -> Unit = {},
) {
    val p = LocalPalette.current
    Row(
        modifier.heightIn(min = 48.dp).glass(RoundedCornerShape(50), GlassRole.SOLID).padding(horizontal = Space.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { Icon(leading, null, tint = p.inkMuted, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(Space.s2)) }
        // The cursor starts after any text already there (type-to-search hands Search its first letter), and moves to
        // the end when the text is replaced from outside (voice, a suggestion).
        var state by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(value, androidx.compose.ui.text.TextRange(value.length))) }
        val shown = if (state.text == value) state else androidx.compose.ui.text.input.TextFieldValue(value, androidx.compose.ui.text.TextRange(value.length))
        androidx.compose.foundation.text.BasicTextField(
            shown, { state = it; if (it.text != value) onChange(it.text) }, singleLine = singleLine,
            textStyle = TypeScale.body.copy(color = p.ink),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(p.accent),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }, onSearch = { onDone() }),
            modifier = Modifier.weight(1f).padding(vertical = Space.s3)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
            decorationBox = { inner -> Box { if (value.isEmpty()) Muted(placeholder, TypeScale.body, maxLines = 1); inner() } },
        )
        if (value.isNotEmpty()) IconAction(Icons.Rounded.Close, "Clear", tint = p.inkMuted, glyph = 20.dp) { onChange("") }
    }
}
