package com.example.drishtijava.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import com.example.drishtijava.ui.theme.LocalDrishtiSpacing
import com.example.drishtijava.ui.theme.segmentedGroupShape
import com.example.drishtijava.ui.theme.settingsRowContainerColor

/**
 * Segmented M3 Expressive settings group (ported from Metrolist Material3SettingsGroup).
 * Each item morphs its corner radii on press and uses subtle 4.dp segmented gaps.
 */
@Composable
fun Material3SettingsGroup(
    title: String? = null,
    items: List<Material3SettingsItem>,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 0.dp
) {
    Column(modifier = modifier.fillMaxWidth()) {
        title?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .padding(bottom = 10.dp, top = 4.dp, start = 16.dp, end = 16.dp)
                    .semantics { heading() }
            )
        }

        if (items.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items.forEachIndexed { index, item ->
                    Material3SettingsItemRow(
                        item = item,
                        isFirst = index == 0,
                        isLast = index == items.lastIndex,
                        horizontalPadding = horizontalPadding
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Material3SettingsItemRow(
    item: Material3SettingsItem,
    isFirst: Boolean,
    isLast: Boolean,
    horizontalPadding: Dp
) {
    val spacing = LocalDrishtiSpacing.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = segmentedGroupShape(isFirst = isFirst, isLast = isLast, pressed = isPressed)
    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    LaunchedEffect(isFocused) {
        if (isFocused) bringIntoViewRequester.bringIntoView()
    }

    val targetContainer = when {
        item.containerColor != null -> item.containerColor
        item.isHighlighted -> if (isPressed) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        }
        else -> MaterialTheme.colorScheme.settingsRowContainerColor(isPressed)
    }
    val backgroundColor by animateColorAsState(
        targetValue = targetContainer,
        label = "settingsRowBg"
    )
    val titleColor = when {
        !item.enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        item.isHighlighted -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val descColor = when {
        !item.enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        item.isHighlighted -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val interactionModifier = when {
        item.customContent != null -> Modifier
        item.checked != null -> Modifier.toggleable(
            value = item.checked,
            enabled = item.enabled && item.onClick != null,
            role = Role.Switch,
            interactionSource = interactionSource,
            indication = null,
            onValueChange = { item.onClick?.invoke() }
        )
        item.selected != null -> Modifier.selectable(
            selected = item.selected,
            enabled = item.enabled && item.onClick != null,
            role = Role.RadioButton,
            interactionSource = interactionSource,
            indication = null,
            onClick = { item.onClick?.invoke() }
        )
        item.onClick != null -> Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = item.enabled,
            onClickLabel = item.onClickLabel,
            onClick = { item.onClick.invoke() }
        )
        else -> Modifier
    }

    val rowBoxModifier = item.modifier
        .fillMaxWidth()
        .bringIntoViewRequester(bringIntoViewRequester)
        .padding(horizontal = horizontalPadding)
        .clip(shape)
        .background(color = backgroundColor)
        .focusOutline(shape)
        .then(interactionModifier)

    if (item.customContent != null) {
        Box(modifier = rowBoxModifier) {
            item.customContent.invoke()
        }
        return
    }

    Row(
        modifier = rowBoxModifier
            .defaultMinSize(minHeight = spacing.buttonHeight)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (item.leadingContent != null) {
            item.leadingContent.invoke()
            Spacer(modifier = Modifier.width(14.dp))
        } else if (item.icon != null) {
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = when {
                        !item.enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        item.iconTint != null -> item.iconTint
                        item.isHighlighted -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            ProvideTextStyle(
                MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (item.isHighlighted) FontWeight.SemiBold else FontWeight.Normal,
                    color = titleColor
                )
            ) {
                item.title()
            }

            item.description?.let { desc ->
                Spacer(modifier = Modifier.height(2.dp))
                ProvideTextStyle(
                    MaterialTheme.typography.bodySmall.copy(color = descColor)
                ) {
                    desc()
                }
            }
        }

        item.trailingContent?.let { trailing ->
            Spacer(modifier = Modifier.width(10.dp))
            trailing()
        }
    }
}

data class Material3SettingsItem(
    val icon: ImageVector? = null,
    val leadingContent: (@Composable () -> Unit)? = null,
    val title: @Composable () -> Unit = {},
    val description: (@Composable () -> Unit)? = null,
    val trailingContent: (@Composable () -> Unit)? = null,
    val isHighlighted: Boolean = false,
    val enabled: Boolean = true,
    val iconTint: Color? = null,
    val containerColor: Color? = null,
    val modifier: Modifier = Modifier,
    val checked: Boolean? = null,
    val selected: Boolean? = null,
    val onClickLabel: String? = null,
    val onClick: (() -> Unit)? = null,
    val customContent: (@Composable () -> Unit)? = null
)
