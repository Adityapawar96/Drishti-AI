package com.example.drishtijava.ui.haptics

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.drishtijava.AppSettings
import com.example.drishtijava.HapticPattern
import com.example.drishtijava.R
import com.example.drishtijava.ui.components.CollapsingTopAppBar
import com.example.drishtijava.ui.components.DrishtiOutlinedButton
import com.example.drishtijava.ui.components.DrishtiResponsiveContainer
import com.example.drishtijava.ui.components.DrishtiSectionCard
import com.example.drishtijava.ui.components.DynamicNotificationPill
import com.example.drishtijava.ui.components.FloatingCircleIconButton
import com.example.drishtijava.ui.components.expressiveEntrance
import com.example.drishtijava.ui.components.focusOutline
import com.example.drishtijava.ui.theme.DrishtiTheme
import com.example.drishtijava.ui.theme.LocalDrishtiSpacing
import com.example.drishtijava.ui.theme.segmentedGroupShape
import com.example.drishtijava.ui.theme.settingsRowContainerColor
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HapticTestScreen(
    uiState: HapticTestUiState,
    onPlayPattern: (HapticPattern) -> Unit,
    onBack: () -> Unit
) {
    val spacing = LocalDrishtiSpacing.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    val turnOnMessage = stringResource(R.string.turn_on_haptics_to_test)
    val backDesc = stringResource(R.string.back_to_settings_title)

    LaunchedEffect(uiState.hapticsUnavailable) {
        if (uiState.hapticsUnavailable) {
            snackbarHostState.showSnackbar(turnOnMessage)
        }
    }

    val statusText = when {
        uiState.hapticsUnavailable -> stringResource(R.string.haptics_unavailable)
        uiState.lastPlayedPattern != null -> stringResource(
            R.string.pattern_vibration_played,
            stringResource(patternLabelRes(uiState.lastPlayedPattern))
        )
        else -> stringResource(R.string.haptic_test_instruction)
    }

    val intensityLabel = when (uiState.intensity) {
        AppSettings.HAPTICS_INTENSITY_LOW -> stringResource(R.string.low_intensity)
        AppSettings.HAPTICS_INTENSITY_MEDIUM -> stringResource(R.string.medium_intensity)
        else -> stringResource(R.string.high_intensity_pocket)
    }
    val modeSummary = if (uiState.urgentOnly) {
        stringResource(R.string.urgent_only)
    } else {
        stringResource(R.string.haptic_all_alerts)
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CollapsingTopAppBar(
                title = stringResource(R.string.test_haptics),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    FloatingCircleIconButton(
                        onClick = onBack,
                        elevation = false,
                        modifier = Modifier
                            .size(spacing.minTouchTarget)
                            .semantics { contentDescription = backDesc }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null
                        )
                    }
                }
            )
        },
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                DynamicNotificationPill(snackbarData = data)
            }
        }
    ) { innerPadding ->
        DrishtiResponsiveContainer(modifier = Modifier.padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item(key = "status_card") {
                    DrishtiSectionCard(
                        containerColor = if (uiState.hapticsUnavailable) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .padding(bottom = spacing.md)
                            .expressiveEntrance(0)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (uiState.hapticsUnavailable) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.haptic_settings_summary,
                                        intensityLabel,
                                        modeSummary
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(
                                        horizontal = spacing.md,
                                        vertical = spacing.xs
                                    )
                                )
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = HapticPattern.entries,
                    key = { _, pattern -> pattern.name }
                ) { index, pattern ->
                    val isFirst = index == 0
                    val isLast = index == HapticPattern.entries.lastIndex
                    val label = stringResource(patternLabelRes(pattern))
                    val feelDesc = stringResource(patternDescriptionRes(pattern))
                    val accessibilityDesc = stringResource(
                        R.string.test_pattern_description,
                        label.lowercase(Locale.ROOT)
                    )
                    val isLastPlayed = uiState.lastPlayedPattern == pattern && !uiState.hapticsUnavailable

                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()
                    val shape = segmentedGroupShape(isFirst = isFirst, isLast = isLast, pressed = isPressed)
                    val containerColor by animateColorAsState(
                        targetValue = when {
                            isLastPlayed -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.settingsRowContainerColor(isPressed)
                        },
                        label = "hapticItemBg"
                    )
                    val contentColor = if (isLastPlayed) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                    val secondaryColor = if (isLastPlayed) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = spacing.buttonHeight)
                            .clip(shape)
                            .background(containerColor)
                            .then(
                                if (isLastPlayed) {
                                    Modifier.border(
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                        shape
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .focusOutline(shape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Button,
                                onClick = { onPlayPattern(pattern) }
                            )
                            .semantics { contentDescription = "$accessibilityDesc $feelDesc" }
                            .padding(horizontal = spacing.lg, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isLastPlayed) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isLastPlayed) Icons.Rounded.CheckCircle else Icons.Rounded.Vibration,
                                contentDescription = null,
                                tint = if (isLastPlayed) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(spacing.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (isLastPlayed) FontWeight.Bold else FontWeight.SemiBold,
                                color = contentColor
                            )
                            Text(
                                text = feelDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = secondaryColor
                            )
                        }
                    }
                }

                item(key = "return_button") {
                    Spacer(Modifier.height(spacing.md))
                    DrishtiOutlinedButton(onClick = onBack) {
                        Text(stringResource(R.string.return_to_settings))
                    }
                    Spacer(Modifier.height(spacing.lg))
                }
            }
        }
    }
}

private fun patternLabelRes(pattern: HapticPattern): Int = when (pattern) {
    HapticPattern.URGENT_OBSTACLE -> R.string.pattern_urgent_obstacle
    HapticPattern.OBSTACLE_NEAR -> R.string.pattern_obstacle_near
    HapticPattern.POTHOLE -> R.string.pattern_pothole
    HapticPattern.KNOWN_PERSON -> R.string.pattern_known_person
    HapticPattern.GEMINI_STARTED -> R.string.pattern_gemini_started
    HapticPattern.GEMINI_DONE -> R.string.pattern_gemini_done
    HapticPattern.GEMINI_ERROR -> R.string.pattern_gemini_error
    HapticPattern.MODE_OBJECT -> R.string.pattern_mode_object
    HapticPattern.MODE_ROAD -> R.string.pattern_mode_road
}

private fun patternDescriptionRes(pattern: HapticPattern): Int = when (pattern) {
    HapticPattern.URGENT_OBSTACLE -> R.string.pattern_desc_urgent_obstacle
    HapticPattern.OBSTACLE_NEAR -> R.string.pattern_desc_obstacle_near
    HapticPattern.POTHOLE -> R.string.pattern_desc_pothole
    HapticPattern.KNOWN_PERSON -> R.string.pattern_desc_known_person
    HapticPattern.GEMINI_STARTED -> R.string.pattern_desc_gemini_started
    HapticPattern.GEMINI_DONE -> R.string.pattern_desc_gemini_done
    HapticPattern.GEMINI_ERROR -> R.string.pattern_desc_gemini_error
    HapticPattern.MODE_OBJECT -> R.string.pattern_desc_mode_object
    HapticPattern.MODE_ROAD -> R.string.pattern_desc_mode_road
}

@Preview(name = "Haptic Test Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Haptic Test Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Haptic Test Large Font", showBackground = true, fontScale = 2.0f)
@Composable
private fun HapticTestScreenPreview() {
    DrishtiTheme {
        HapticTestScreen(
            uiState = HapticTestUiState(lastPlayedPattern = HapticPattern.POTHOLE),
            onPlayPattern = {},
            onBack = {}
        )
    }
}
