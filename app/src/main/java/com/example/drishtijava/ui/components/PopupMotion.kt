package com.example.drishtijava.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.drishtijava.ui.theme.ComponentShapes
import com.example.drishtijava.ui.theme.rememberReducedMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

internal class PopupTransitionState {
    var targetVisible by mutableStateOf(false)
        private set
    var retained by mutableStateOf(false)
        private set
    var running by mutableStateOf(false)
        private set
    private var generation = 0

    val acceptsInput: Boolean get() = targetVisible && !running

    fun request(visible: Boolean): Boolean {
        if (targetVisible == visible) return false
        generation++
        targetVisible = visible
        running = true
        if (visible) retained = true
        return true
    }

    suspend fun animate(animation: suspend () -> Unit) {
        val request = generation
        try {
            animation()
        } finally {
            if (request == generation) {
                retained = targetVisible
                running = false
            }
        }
    }

    fun dispose() {
        generation++
        targetVisible = false
        retained = false
        running = false
    }
}

internal class PopupSession {
    val state = PopupTransitionState()
    val alpha = Animatable(0f)
    val scale = Animatable(0.95f)
}

internal val LocalPopupSession = staticCompositionLocalOf<PopupSession?> { null }

internal fun Modifier.blockPointerInput(blocked: Boolean): Modifier =
    if (!blocked) {
        this
    } else {
        pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    for (change in event.changes) change.consume()
                }
            }
        }
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rememberPopupSession(visible: Boolean): PopupSession {
    val session = remember { PopupSession() }
    val reducedMotion = rememberReducedMotion()
    session.state.request(visible)
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(visible, reducedMotion) {
        session.state.animate {
            if (reducedMotion) {
                session.alpha.snapTo(if (visible) 1f else 0f)
                session.scale.snapTo(1f)
            } else {
                coroutineScope {
                    launch { session.alpha.animateTo(if (visible) 1f else 0f, effects) }
                    launch { session.scale.animateTo(if (visible) 1f else 0.95f, spatial) }
                }
            }
        }
    }
    DisposableEffect(session) {
        onDispose { session.state.dispose() }
    }
    return session
}

@Composable
fun PopupVisibility(
    visible: Boolean,
    onHidden: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val session = rememberPopupSession(visible)
    val hidden = rememberUpdatedState(onHidden)
    var requested by remember { mutableStateOf(false) }
    LaunchedEffect(visible, session.state.retained) {
        if (visible) requested = true
        if (requested && !visible && !session.state.retained) {
            requested = false
            hidden.value?.invoke()
        }
    }
    if (visible || session.state.retained) {
        CompositionLocalProvider(LocalPopupSession provides session, content = content)
    }
}

@Composable
fun Modifier.popupMotion(interactive: Boolean = true): Modifier {
    val session = LocalPopupSession.current ?: rememberPopupSession(true)
    return graphicsLayer {
        alpha = session.alpha.value.coerceIn(0f, 1f)
        scaleX = session.scale.value
        scaleY = session.scale.value
    }.blockPointerInput(!session.state.acceptsInput || !interactive)
}

@Composable
fun DrishtiAnimatedDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    shape: Shape = ComponentShapes.DialogShape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    PopupVisibility(visible = visible) {
        Dialog(
            onDismissRequest = onDismissRequest,
            properties = properties
        ) {
            CompositionLocalProvider(LocalDensity provides density) {
                Box(Modifier.popupMotion()) {
                    Surface(
                        shape = shape,
                        color = containerColor,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        tonalElevation = 6.dp
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
fun <T : Any> PopupContent(
    value: T?,
    content: @Composable (T) -> Unit
) {
    var retained by remember { mutableStateOf(value) }
    SideEffect {
        if (value != null) retained = value
    }
    PopupVisibility(value != null) {
        retained?.let { content(it) }
    }
}
