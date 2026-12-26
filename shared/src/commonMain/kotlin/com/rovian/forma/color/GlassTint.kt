package com.rovian.forma.color

import androidx.compose.ui.graphics.Color
import com.rovian.forma.glass.GlassStyle

/**
 * Liquid Glass in this theme's colours: the glass engine's light or dark style with its frost tinted faintly by
 * the accent, and solid glass (for less transparency) in the theme's surface colour.
 */
fun RovianTheme.glassStyle(): GlassStyle =
    (if (dark) GlassStyle.Dark else GlassStyle.Light).withAccent(accentVivid, if (dark) 0.10f else 0.06f).copy(solid = surface)

/**
 * This glass with its tint moved [amount] (0..1) toward [accent] in OKLab, each tint keeping its transparency.
 * The built-in styles don't change; callers that don't ask for an accent get today's glass.
 */
fun GlassStyle.withAccent(accent: Color, amount: Float = 0.06f): GlassStyle = copy(
    top = Ok.lerp(top.copy(alpha = 1f), accent, amount).copy(alpha = top.alpha),
    bottom = Ok.lerp(bottom.copy(alpha = 1f), accent, amount).copy(alpha = bottom.alpha),
)
