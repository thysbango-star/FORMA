package com.rovian.forma.design.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LocalRovianReducedMotion
import com.rovian.forma.design.RovianMotion
import com.rovian.forma.design.tabular

/**
 * Rolling digits (from the heart-rate and focus-timer references): when a value changes, only the
 * digits that changed move. The new digit rises in from below and comes into focus while the old
 * one drifts up, softens and fades. Tabular figures keep the width steady, so nothing beside the
 * number shifts. Under reduced motion digits simply change in place.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun RollingNumber(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val reduced = LocalRovianReducedMotion.current
    val chars = text.toList()
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        chars.forEachIndexed { i, ch ->
            // Keyed from the right, so "99" -> "100" keeps the units digit in place.
            key(chars.size - i) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        if (reduced || !initialState.isDigit() || !targetState.isDigit()) {
                            (fadeIn(tween(0)) togetherWith fadeOut(tween(0))) using SizeTransform(clip = true)
                        } else {
                            val move = spring<androidx.compose.ui.unit.IntOffset>(
                                dampingRatio = RovianMotion.Standard.dampingRatio, stiffness = RovianMotion.Standard.stiffness)
                            ((slideInVertically(move) { h -> h } +
                                fadeIn(tween(RovianMotion.Duration.Standard, easing = RovianMotion.Ease.Enter)) +
                                scaleIn(initialScale = 0.9f)) togetherWith
                                (slideOutVertically(move) { h -> -h * 6 / 10 } +
                                    fadeOut(tween(RovianMotion.Duration.Quick, easing = RovianMotion.Ease.Exit)) +
                                    scaleOut(targetScale = 0.9f))) using SizeTransform(clip = true)
                        }
                    },
                    label = "digit",
                ) { c ->
                    val soften by transition.animateDp(label = "soften") { s -> if (s == EnterExitState.Visible) 0.dp else 5.dp }
                    Text(
                        c.toString(),
                        style = style.tabular(),
                        color = color,
                        modifier = if (reduced) Modifier else Modifier.blur(soften),
                    )
                }
            }
        }
    }
}
