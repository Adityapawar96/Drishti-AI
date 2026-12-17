package com.example.drishtijava.ui.components

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * M3 Expressive collapsing top app bar (ported from Metrolist).
 * Smoothly interpolates displaySmall -> titleLarge while shifting horizontally away from controls.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CollapsingTopAppBar(
    title: String?,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        actionIconContentColor = MaterialTheme.colorScheme.onSurface
    ),
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    val fraction = scrollBehavior?.state?.collapsedFraction?.coerceIn(0f, 1f) ?: 0f
    val typography = MaterialTheme.typography
    val density = LocalDensity.current
    val collapsedHeight = maxOf(
        TopAppBarDefaults.LargeAppBarCollapsedHeight,
        with(density) { typography.titleLarge.lineHeight.toDp() } + 16.dp
    )
    val expandedHeight = maxOf(
        TopAppBarDefaults.LargeFlexibleAppBarWithoutSubtitleExpandedHeight,
        collapsedHeight + with(density) { typography.displaySmall.lineHeight.toDp() } + 16.dp
    )

    val dragModifier = if (scrollBehavior != null && !scrollBehavior.isPinned) {
        Modifier.draggable(
            orientation = Orientation.Vertical,
            state = rememberDraggableState { scrollBehavior.state.heightOffset += it },
            onDragStopped = { velocity ->
                scrollBehavior.nestedScrollConnection.onPostFling(Velocity.Zero, Velocity(0f, velocity))
            }
        )
    } else {
        Modifier
    }

    Box(modifier.then(dragModifier).semantics { isTraversalGroup = true }) {
        LargeFlexibleTopAppBar(
            title = {},
            collapsedHeight = collapsedHeight,
            expandedHeight = expandedHeight,
            colors = colors,
            scrollBehavior = scrollBehavior
        )
        Layout(
            modifier = Modifier
                .matchParentSize()
                .windowInsetsPadding(TopAppBarDefaults.windowInsets.exclude(WindowInsets.captionBar))
                .clipToBounds(),
            content = {
                CompositionLocalProvider(LocalContentColor provides colors.navigationIconContentColor) {
                    Box(Modifier.padding(start = 8.dp)) { navigationIcon() }
                }
                Box {
                    if (title != null) {
                        Text(
                            text = title,
                            color = colors.titleContentColor,
                            style = lerp(
                                MaterialTheme.typography.displaySmall,
                                MaterialTheme.typography.titleLarge,
                                fraction
                            ),
                            fontWeight = MaterialTheme.typography.titleLargeEmphasized.fontWeight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                }
                CompositionLocalProvider(LocalContentColor provides colors.actionIconContentColor) {
                    Row(
                        modifier = Modifier.padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions
                    )
                }
            }
        ) { measurables, constraints ->
            val toolbarHeight = collapsedHeight.roundToPx().coerceAtMost(constraints.maxHeight)
            val controlsConstraints = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = toolbarHeight)
            val navigation = measurables[0].measure(controlsConstraints)
            val actionsPlaceable = measurables[2].measure(controlsConstraints)
            val inset = 16.dp.roundToPx()
            val titleHeight = measurables[1]
                .minIntrinsicHeight((constraints.maxWidth - 2 * inset).coerceAtLeast(0))
                .coerceAtMost(constraints.maxHeight)
            val expandedY = (expandedHeight.roundToPx() - titleHeight - 16.dp.roundToPx()).coerceAtLeast(0)
            val collapsedY = (toolbarHeight - titleHeight) / 2
            val titleY = (expandedY + (collapsedY - expandedY) * fraction)
                .roundToInt()
                .coerceIn(0, (constraints.maxHeight - titleHeight).coerceAtLeast(0))

            fun titleInset(controlWidth: Int, controlHeight: Int): Int {
                val controlBottom = (toolbarHeight + controlHeight) / 2
                val distanceToControls = expandedY - controlBottom
                val progress = if (distanceToControls > 0) {
                    ((expandedY - titleY).toFloat() / distanceToControls).coerceIn(0f, 1f)
                } else {
                    1f
                }
                return (inset + (maxOf(inset, controlWidth) - inset) * progress).roundToInt()
            }

            val titleStart = titleInset(navigation.width, navigation.height)
            val titleEnd = titleInset(actionsPlaceable.width, actionsPlaceable.height)
            val titlePlaceable = measurables[1].measure(
                constraints.copy(
                    minWidth = 0,
                    minHeight = 0,
                    maxWidth = (constraints.maxWidth - titleStart - titleEnd).coerceAtLeast(0)
                )
            )
            layout(constraints.maxWidth, constraints.maxHeight) {
                navigation.placeRelative(0, (toolbarHeight - navigation.height) / 2)
                titlePlaceable.placeRelative(titleStart, titleY)
                actionsPlaceable.placeRelative(
                    constraints.maxWidth - actionsPlaceable.width,
                    (toolbarHeight - actionsPlaceable.height) / 2
                )
            }
        }
    }
}

private val FloatingBarElementShadow = 4.dp

/** Floating circular icon button matching Metrolist's FloatingTopAppBar action style. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingCircleIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    elevation: Boolean = true,
    content: @Composable () -> Unit
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        modifier = modifier
            .then(if (elevation) Modifier.shadow(FloatingBarElementShadow, CircleShape) else Modifier)
            .focusOutline(CircleShape),
        content = content
    )
}

/** Floating pill surface matching Metrolist's FloatingTopAppBar title/status pill. */
@Composable
fun FloatingPillSurface(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    shadowElevation: androidx.compose.ui.unit.Dp = FloatingBarElementShadow,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = shadowElevation,
        content = content
    )
}
