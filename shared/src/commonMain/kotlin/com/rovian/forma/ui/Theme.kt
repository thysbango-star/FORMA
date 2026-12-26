package com.rovian.forma.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.rovian.forma.color.ColorEngine
import com.rovian.forma.color.RovianTheme
import com.rovian.forma.color.glassStyle
import com.rovian.forma.glass.Glass
import com.rovian.forma.glass.GlassSurface

/** The theme the colour engine made for this Look: electric blue on warm neutrals, light or dark. */
val LocalRovian = staticCompositionLocalOf { ColorEngine.theme() }

/** The person asked for less motion (the phone's setting, or Forma's). Springs become instant changes. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Forma's springs: critically damped for things that just appear, a little bounce after a fling. */
object Motion {
    fun <T> settle(reduce: Boolean): FiniteAnimationSpec<T> = if (reduce) snap() else spring(dampingRatio = 1f, stiffness = 420f)
    fun <T> fling(reduce: Boolean): FiniteAnimationSpec<T> = if (reduce) snap() else spring(dampingRatio = 0.82f, stiffness = 380f)
    fun <T> quick(reduce: Boolean): FiniteAnimationSpec<T> = if (reduce) snap() else spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)
}

/** Type, from the designs: tight large numerals, calm body text. Tracking tightens as size grows. */
object Type {
    val date = TextStyle(fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em)
    val title = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em)
    val heading = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val body = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
    val label = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
    val small = TextStyle(fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
}

/**
 * A glass panel in the current theme. On Home it frosts the wallpaper; in something open over Home ([overlay]) it
 * frosts the captured Home beneath, falling back to the wallpaper until that capture is ready.
 */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(30.dp),
    overlay: Boolean = false,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val theme = LocalRovian.current
    val backdrop = if (overlay) Glass.overlay ?: Glass.wallpaper else Glass.wallpaper
    GlassSurface(modifier, shape, theme.glassStyle(), backdrop) {
        // Dark mode makes everything dark: the frost is deepened, so glass over a light wallpaper still reads dark.
        if (theme.dark) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.42f), shape))
        content()
    }
}
