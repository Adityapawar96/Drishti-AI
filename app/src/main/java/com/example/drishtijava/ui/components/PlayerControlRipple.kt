package com.example.drishtijava.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.drishtijava.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Ripple indication that recomputes bounds during draw so it stretches smoothly
 * as connected buttons morph width on press (ported from Metrolist PlayerControlRipple).
 */
internal data class PlayerControlRipple(
    val color: State<Color>,
    val pressedAlpha: Float
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PlayerControlRippleNode(interactionSource, color, pressedAlpha)
}

private class PlayerControlRippleNode(
    private val interactionSource: InteractionSource,
    private val color: State<Color>,
    private val pressedAlpha: Float
) : Modifier.Node(), DrawModifierNode, LayoutAwareModifierNode {
    private val ripples = mutableStateMapOf<PressInteraction.Press, PlayerPressRipple>()
    private var measuredSize = IntSize.Zero

    override fun onRemeasured(size: IntSize) {
        measuredSize = size
    }

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        if (measuredSize.width <= 0 || measuredSize.height <= 0) return@collect
                        ripples.values.forEach { it.release.complete(Unit) }
                        val origin = if (interaction.pressPosition.isSpecified) {
                            Offset(
                                interaction.pressPosition.x / measuredSize.width,
                                interaction.pressPosition.y / measuredSize.height
                            )
                        } else {
                            Offset(0.5f, 0.5f)
                        }
                        val ripple = PlayerPressRipple(origin)
                        ripples[interaction] = ripple
                        launch {
                            try {
                                ripple.animate()
                            } finally {
                                ripples.remove(interaction)
                            }
                        }
                    }
                    is PressInteraction.Release -> ripples[interaction.press]?.release?.complete(Unit)
                    is PressInteraction.Cancel -> ripples[interaction.press]?.release?.complete(Unit)
                }
            }
        }
    }

    override fun onDetach() {
        ripples.clear()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        ripples.values.forEach { ripple ->
            val origin = Offset(ripple.origin.x * size.width, ripple.origin.y * size.height)
            val progress = ripple.progress.value
            val rippleCenter = Offset(lerp(origin.x, center.x, progress), lerp(origin.y, center.y, progress))
            val endRadius = Offset(size.width, size.height).getDistance() / 2f + 10.dp.toPx()
            drawCircle(
                color = color.value,
                radius = lerp(size.maxDimension * 0.3f, endRadius, progress),
                center = rippleCenter,
                alpha = pressedAlpha * ripple.alpha.value
            )
        }
    }
}

private class PlayerPressRipple(val origin: Offset) {
    val alpha = Animatable(0f)
    val progress = Animatable(0f)
    val release = CompletableDeferred<Unit>()

    suspend fun animate() {
        coroutineScope {
            launch { alpha.animateTo(1f, tween(75, easing = LinearEasing)) }
            launch { progress.animateTo(1f, tween(225, easing = FastOutSlowInEasing)) }
        }
        release.await()
        alpha.animateTo(0f, tween(150, easing = LinearEasing))
    }
}

private const val ENTRANCE_STAGGER_MS = 55L

/** Staggered M3 Expressive entrance animation (ported from Metrolist expressiveEntrance). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.expressiveEntrance(index: Int = 0): Modifier {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion) return this
    val progress = remember { Animatable(0f) }
    val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        if (index > 0) delay(index * ENTRANCE_STAGGER_MS)
        progress.animateTo(1f, spatial)
    }
    val rise = 20.dp
    return graphicsLayer {
        val value = progress.value
        alpha = value.coerceIn(0f, 1f)
        translationY = (1f - value) * rise.toPx()
        val scale = 0.97f + 0.03f * value
        scaleX = scale
        scaleY = scale
    }
}

/** Tracks quantized slider steps for crisp haptic detents (ported from Metrolist SliderDetents). */
internal class SliderDetents(
    private val range: ClosedFloatingPointRange<Float>,
    private val steps: Int,
    initialValue: Float
) {
    private var previous = detent(initialValue)

    fun moved(value: Float): Boolean {
        val current = detent(value)
        val changed = current != null && previous != null && current != previous
        previous = current
        return changed
    }

    fun reset(value: Float) {
        previous = detent(value)
    }

    private fun detent(value: Float): Int? {
        val length = range.endInclusive - range.start
        if (steps <= 0 || length <= 0f || !length.isFinite() || !value.isFinite()) return null
        return ((value.coerceIn(range) - range.start) / length * (steps + 1)).roundToInt()
    }
}
