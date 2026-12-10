package com.moltrax.personalnoteapp.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

internal object DhMotion {
    const val press = 75
    const val exit = 145
    const val enter = 220
    const val row = 160
    const val stagger = 22
    val ease = CubicBezierEasing(0.25f, 0f, 0.2f, 1f)
}

/** Keep the hit box stable while the contents respond to a press and release. */
@Composable
internal fun Modifier.dhPress(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val amount by animateFloatAsState(
        if (pressed) 1f else 0f,
        if (pressed) tween(DhMotion.press) else spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return graphicsLayer {
        scaleX = 1f + 0.018f * amount
        scaleY = 1f - 0.055f * amount
    }
}

/** Sequence the leading content without hiding or delaying its touch targets. */
@Composable
internal fun Modifier.dhRowEntrance(index: Int): Modifier {
    if (index !in 0..3) return this
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val translation by animateFloatAsState(
        if (shown) 0f else 1f,
        if (shown) tween(DhMotion.row, index * DhMotion.stagger, DhMotion.ease) else snap(),
        label = "row entrance",
    )
    val distance = with(LocalDensity.current) { 6.dp.toPx() }
    return graphicsLayer { translationY = distance * translation }
}
