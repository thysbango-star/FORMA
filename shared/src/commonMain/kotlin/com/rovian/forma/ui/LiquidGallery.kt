package com.rovian.forma.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.IconAppearance
import com.rovian.forma.model.LiquidLook
import com.rovian.forma.model.LiquidTone
import com.rovian.forma.platform.LocalPlatform
import com.rovian.forma.state.FormaStore

private data class LiquidChoice(val look: LiquidLook, val dark: Boolean, val label: String)

private val choices = listOf(
    LiquidChoice(LiquidLook.DEFAULT, false, "Default"),
    LiquidChoice(LiquidLook.CLEAR, false, "Clear (light)"),
    LiquidChoice(LiquidLook.TINTED, false, "Tinted (light)"),
    LiquidChoice(LiquidLook.DARK, true, "Dark"),
    LiquidChoice(LiquidLook.CLEAR, true, "Clear (dark)"),
    LiquidChoice(LiquidLook.TINTED, true, "Tinted (dark)"),
)

/**
 * The six Liquid Glass looks, shown with one of your own apps, as on iOS. Tapping one switches every icon to Liquid
 * Glass in that look; the chosen one is outlined. Below, whether Clear and Tinted follow the theme or stay light/dark.
 */
@Composable
fun LiquidGallery(store: FormaStore, app: AppInfo?, apps: List<AppInfo> = emptyList()) {
    val p = LocalPalette.current
    val prefs = store.prefs
    val on = store.globalAppearance == IconAppearance.LIQUID
    val style = LocalIconStyle.current
    Column(Modifier.fillMaxWidth()) {
        choices.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = Space.s2).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                row.forEach { c ->
                    val toned = c.look == LiquidLook.CLEAR || c.look == LiquidLook.TINTED
                    val selected = on && prefs.liquidLook == c.look && (!toned || style.liquidDark == c.dark)
                    val ring by animateColorAsState(if (selected) p.accent else p.ink.copy(alpha = 0f))
                    val shape = RoundedCornerShape(18.dp)
                    Column(
                        Modifier.weight(1f).clip(shape).border(2.dp, ring, shape)
                            .selectable(selected, role = Role.RadioButton) {
                                store.updatePrefs {
                                    it.copy(
                                        iconAppearance = IconAppearance.LIQUID, liquidLook = c.look,
                                        liquidTone = if (toned) (if (c.dark) LiquidTone.DARK else LiquidTone.LIGHT) else it.liquidTone,
                                    )
                                }
                            }
                            .padding(vertical = Space.s3),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        LiquidSample(app, c.look, c.dark, 62.dp)
                        Muted(c.label, TypeScale.caption, modifier = Modifier.padding(top = Space.s2))
                    }
                }
            }
        }
        // Your apps in the chosen look (Default until you pick one), so you see your Home before switching.
        val shown = apps.take(10)
        if (shown.isNotEmpty()) {
            val look = if (on) prefs.liquidLook else LiquidLook.DEFAULT
            val dark = if (on) style.liquidDark else false
            Muted(if (on) "Your apps in ${look.label}" else "Your apps in Liquid Glass", TypeScale.caption, modifier = Modifier.padding(top = Space.s2, bottom = Space.s2))
            shown.chunked(5).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = Space.s2), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { LiquidSample(it, look, dark, 52.dp) }
                    repeat(5 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.size(52.dp)) }
                }
            }
        }
        if (on) {
            T("Clear and Tinted", TypeScale.headline, modifier = Modifier.padding(top = Space.s2, bottom = Space.s2))
            ChoiceChips(LiquidTone.entries, prefs.liquidTone, { it.label }) { t -> store.updatePrefs { it.copy(liquidTone = t) } }
        }
    }
}

/** One app's icon in a given Liquid Glass look, loaded the same way as on Home. */
@Composable
fun LiquidSample(app: AppInfo?, look: LiquidLook, dark: Boolean, size: Dp) {
    val platform = LocalPlatform.current
    val layers by produceState(app?.let { platform.cachedIcon(it) }, app?.key) {
        if (value == null && app != null) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { platform.icon(app) }
    }
    LiquidIcon(layers, app?.label ?: "", look, dark, size)
}
