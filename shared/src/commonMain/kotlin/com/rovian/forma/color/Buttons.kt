package com.rovian.forma.color

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The four kinds of Rovian button. */
enum class ButtonKind {
    /** The accent, solid: the one main action on a screen. */
    FILLED,
    /** A soft tint of the accent: secondary actions. */
    TINTED,
    /** Liquid Glass: actions floating over a picture or the wallpaper. */
    GLASS,
    /** An accent edge on the page: quiet choices. */
    OUTLINE,
}

/**
 * A button's colours at rest, pressed and disabled. Text passes 4.5:1 at rest and pressed. Disabled text keeps
 * 3:1, readable but clearly off (WCAG doesn't ask more of controls that can't be used). See-through containers
 * (glass, outline) are checked as they look over the theme's background.
 */
@Immutable
data class ButtonColors(
    val container: Color,
    val content: Color,
    val pressedContainer: Color,
    val pressedContent: Color,
    val disabledContainer: Color,
    val disabledContent: Color,
    /** The edge: [Color.Transparent] when the button has none. */
    val border: Color = Color.Transparent,
)

/** Button colours for this theme. */
fun RovianTheme.button(kind: ButtonKind): ButtonColors {
    val disabledContainer = Ok.over(ink.copy(alpha = 0.08f), background)
    val disabledContent = Ok.lerp(ink2, background, 0.12f)
    return when (kind) {
        ButtonKind.FILLED -> {
            val v = Ok.lch(accentVivid)
            // Pressing moves the fill away from its text, so the text only gets clearer.
            val step = if (onAccent == Color.White || Ok.luminance(onAccent) > 0.5) -0.05 else 0.05
            ButtonColors(
                container = accentVivid, content = onAccent,
                pressedContainer = Ok.color(v.l + step, v.c, v.h), pressedContent = onAccent,
                disabledContainer = disabledContainer, disabledContent = disabledContent,
            )
        }
        ButtonKind.TINTED -> {
            val c = Ok.lch(accentContainer)
            val pressed = Ok.color(if (dark) c.l + 0.03 else c.l - 0.03, c.c, c.h)
            ButtonColors(
                container = accentContainer, content = onAccentContainer,
                pressedContainer = pressed, pressedContent = readableOn(onAccentContainer, pressed),
                disabledContainer = disabledContainer, disabledContent = disabledContent,
            )
        }
        ButtonKind.GLASS -> ButtonColors(
            container = glassTop, content = ink,
            pressedContainer = glassTop.copy(alpha = (glassTop.alpha + 0.12f).coerceAtMost(1f)), pressedContent = ink,
            disabledContainer = glassBottom, disabledContent = disabledContent,
            border = Color.White.copy(alpha = if (dark) 0.18f else 0.55f),
        )
        ButtonKind.OUTLINE -> ButtonColors(
            container = Color.Transparent, content = accent,
            pressedContainer = accentContainer, pressedContent = onAccentContainer,
            disabledContainer = Color.Transparent, disabledContent = disabledContent,
            border = accent,
        )
    }
}

/** [text], darkened or lightened in OKLab just enough to read 4.5:1 on [on]. */
internal fun RovianTheme.readableOn(text: Color, on: Color): Color {
    if (Ok.contrast(text, on) >= 4.5) return text
    val t = Ok.lch(text)
    val step = if (dark) 0.005 else -0.005
    var l = t.l
    var c = text
    repeat(200) {
        if (Ok.contrast(c, on) >= 4.5) return c
        l = (l + step).coerceIn(0.0, 1.0)
        c = Ok.color(l, t.c, t.h)
    }
    return c
}
