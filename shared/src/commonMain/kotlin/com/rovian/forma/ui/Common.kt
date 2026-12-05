package com.rovian.forma.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.focusRequester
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

/** Touch response: the surface compresses slightly and springs back (Settle). */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pressable(
    enabled: Boolean = true,
    scaleDown: Float = 0.94f,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) scaleDown else 1f, Motion.settle())
    this
        .graphicsLayer { scaleX = s; scaleY = s }
        .combinedClickable(interactionSource = source, indication = null, enabled = enabled, onLongClick = onLongClick, onClick = onClick)
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    material: MaterialKind? = null,
    padding: Dp = Space.s4,
    strength: Float = 1f,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.glass(shapeLg(), material, strength).padding(padding), content = content)
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    T(text.uppercase(), TypeScale.caption, LocalPalette.current.inkMuted, modifier.padding(start = Space.s2, top = Space.s6, bottom = Space.s2))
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
    val base = if (primary) Modifier.clip(shape).background(p.accent) else Modifier.glass(shape, strength = 1.2f)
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
        modifier.size(size).pressable(onClick = onClick)
            .then(if (active) Modifier.clip(CircleShape).background(p.accent) else Modifier.glass(CircleShape)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription, tint = if (active) p.accentInk else p.ink, modifier = Modifier.size(size * 0.45f)) }
}

/** Rovian toggle: the thumb snaps across with a slight stretch ("a neck thins, then snaps"). */
@Composable
fun RovianToggle(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val p = LocalPalette.current
    val x by animateDpAsState(if (checked) 22.dp else 2.dp, Motion.snapSpring())
    val stretch by animateFloatAsState(if (checked) 1f else 0f, Motion.snapSpring())
    Box(
        Modifier.size(50.dp, 30.dp).clip(CircleShape)
            .background(if (checked) p.accent else p.ink.copy(alpha = 0.18f))
            .pressable(enabled = enabled, scaleDown = 0.96f) { onChange(!checked) }
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f },
    ) {
        val wobble = (1f - kotlin.math.abs(stretch - 0.5f) * 2f) * 0.25f
        Box(
            Modifier.offset(x = x, y = 2.dp).size(26.dp).graphicsLayer { scaleX = 1f + wobble; scaleY = 1f - wobble * 0.4f }
                .clip(CircleShape).background(Color.White)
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
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(p.accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = p.ink, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(Space.s3))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(title, TypeScale.body, maxLines = 2, modifier = Modifier.weight(1f, fill = false))
                if (badge != null) { Spacer(Modifier.width(Space.s2)); Badge(badge) }
            }
            if (subtitle != null) Muted(subtitle, TypeScale.caption.copy(fontWeight = FontWeight.Normal), maxLines = 3)
        }
        trailing()
        if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, tint = p.inkMuted, modifier = Modifier.padding(start = Space.s2).size(20.dp))
    }
}

@Composable
fun Badge(text: String, color: Color = LocalPalette.current.accent) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 2.dp)) {
        T(text, TypeScale.label.copy(fontWeight = FontWeight.SemiBold), LocalPalette.current.ink, maxLines = 1)
    }
}

@Composable
fun ToggleRow(title: String, subtitle: String? = null, checked: Boolean, icon: ImageVector? = null, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    SettingRow(title, subtitle, icon) { Spacer(Modifier.width(Space.s3)); RovianToggle(checked, onChange, enabled) }
}

@Composable
fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float> = 0f..1f, valueText: String? = null, onChange: (Float) -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s2)) {
        Row { T(title, TypeScale.callout, modifier = Modifier.weight(1f)); if (valueText != null) Muted(valueText, TypeScale.callout) }
        Slider(
            value = value, onValueChange = onChange, valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = p.accent, inactiveTrackColor = p.ink.copy(alpha = 0.15f)),
        )
    }
}

@Composable
fun <T> ChoiceChips(options: List<T>, selected: T, label: (T) -> String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val p = LocalPalette.current
    LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
        items(options) { o ->
            val on = o == selected
            Box(
                Modifier.pressable { onSelect(o) }
                    .then(if (on) Modifier.clip(RoundedCornerShape(50)).background(p.ink) else Modifier.clip(RoundedCornerShape(50)).background(p.surface2))
                    .padding(horizontal = Space.s4, vertical = Space.s2)
            ) { T(label(o), TypeScale.callout, if (on) p.surface else p.ink, maxLines = 1) }
        }
    }
}

@Composable
fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = Space.s4).height(1.dp).background(LocalPalette.current.ink.copy(alpha = 0.08f)))
}

@Composable
fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().glass(shapeLg(), strength = 1.1f), content = content)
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
        modifier.heightIn(min = 48.dp).glass(RoundedCornerShape(50), strength = 1.3f).padding(horizontal = Space.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { Icon(leading, null, tint = p.inkMuted, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(Space.s2)) }
        androidx.compose.foundation.text.BasicTextField(
            value, onChange, singleLine = singleLine,
            textStyle = TypeScale.body.copy(color = p.ink),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(p.accent),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }, onSearch = { onDone() }),
            modifier = Modifier.weight(1f).padding(vertical = Space.s3)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
            decorationBox = { inner -> Box { if (value.isEmpty()) Muted(placeholder, TypeScale.body, maxLines = 1); inner() } },
        )
        if (value.isNotEmpty()) Icon(Icons.Rounded.Close, "Clear", tint = p.inkMuted, modifier = Modifier.size(20.dp).pressable { onChange("") })
    }
}
