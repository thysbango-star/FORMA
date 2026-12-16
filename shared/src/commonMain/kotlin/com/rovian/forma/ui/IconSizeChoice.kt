package com.rovian.forma.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.lerpColor
import com.rovian.forma.state.FormaStore

/** Icon sizes as on iOS: Small keeps app names under the icons; Large makes the icons bigger and drops the names. */
enum class IconSizeChoice(val label: String, val size: Float, val names: Boolean) {
    SMALL("Small", 1f, true),
    LARGE("Large", 1.18f, false);

    companion object {
        /** Names shown is Small, names hidden is Large; the fine-tune slider adjusts either. */
        @Suppress("UNUSED_PARAMETER")
        fun of(size: Float, names: Boolean): IconSizeChoice = if (names) SMALL else LARGE
    }
}

/** Two cards, each a small picture of Home at that size, the chosen one outlined in the accent. */
@Composable
fun IconSizeChooser(store: FormaStore, modifier: Modifier = Modifier) {
    val prefs = store.prefs
    val current = IconSizeChoice.of(prefs.iconSize, prefs.showLabels)
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
        IconSizeChoice.entries.forEach { choice ->
            IconSizeCard(choice, choice == current, Modifier.weight(1f)) {
                store.updatePrefs { it.copy(iconSize = choice.size, showLabels = choice.names) }
            }
        }
    }
}

@Composable
private fun IconSizeCard(choice: IconSizeChoice, selected: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val p = LocalPalette.current
    val ring by animateColorAsState(if (selected) p.accent else p.ink.copy(alpha = 0.10f))
    val grow by animateFloatAsState(if (selected) 1f else 0f)
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.clip(shape).background(lerpColor(p.surface, p.ink, 0.03f + 0.03f * grow))
            .border(if (selected) 2.dp else 1.dp, ring, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onPick)
            .padding(Space.s3),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // A 3 by 2 patch of Home: Small leaves a line under each icon for its name; Large fills that space with icon.
        Canvas(Modifier.fillMaxWidth().height(86.dp)) {
            val cols = 3; val rows = 2
            val cw = size.width / cols; val ch = size.height / rows
            val icon = if (choice.names) minOf(cw, ch) * 0.56f else minOf(cw, ch) * 0.78f
            val r = icon * 0.27f
            for (y in 0 until rows) for (x in 0 until cols) {
                val cx = cw * (x + 0.5f)
                val top = ch * y + (if (choice.names) ch * 0.10f else (ch - icon) / 2f)
                drawRoundRect(lerpColor(p.accent, p.ink, 0.15f * ((x + y) % 3)).copy(alpha = 0.85f),
                    Offset(cx - icon / 2f, top), Size(icon, icon), CornerRadius(r, r))
                if (choice.names) {
                    val lw = icon * 0.9f
                    drawRoundRect(p.ink.copy(alpha = 0.28f), Offset(cx - lw / 2f, top + icon + ch * 0.08f), Size(lw, 3.dp.toPx()), CornerRadius(2.dp.toPx()))
                }
            }
        }
        T(choice.label, TypeScale.headline, modifier = Modifier.padding(top = Space.s2))
        Muted(if (choice.names) "With app names" else "Bigger, no names", TypeScale.caption)
    }
}
