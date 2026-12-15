package com.example.drishtijava.ui.haptics

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.example.drishtijava.AppSettings
import com.example.drishtijava.HapticPattern
import com.example.drishtijava.R
import com.example.drishtijava.ui.components.DrishtiOutlinedButton
import com.example.drishtijava.ui.components.DrishtiResponsiveContainer
import com.example.drishtijava.ui.components.DrishtiSectionCard
import com.example.drishtijava.ui.components.DrishtiTonalButton
import com.example.drishtijava.ui.components.DrishtiTopBar
import com.example.drishtijava.ui.theme.DrishtiTheme
import com.example.drishtijava.ui.theme.LocalDrishtiSpacing
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HapticTestScreen(
    uiState: HapticTestUiState,
    onPlayPattern: (HapticPattern) -> Unit,
    onBack: () -> Unit
) {
    val spacing = LocalDrishtiSpacing.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    val turnOnMessage = stringResource(R.string.turn_on_haptics_to_test)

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
            DrishtiTopBar(
                title = stringResource(R.string.test_haptics),
                scrollBehavior = scrollBehavior,
                navigationIcon = Icons.AutoMirrored.Rounded.ArrowBack,
                navigationContentDescription = stringResource(R.string.back_to_settings_title),
                onNavigationClick = onBack
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        DrishtiResponsiveContainer(modifier = Modifier.padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.md)
            ) {
                item(key = "status_card") {
                    DrishtiSectionCard(
                        containerColor = if (uiState.hapticsUnavailable) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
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
                                shape = MaterialTheme.shapes.small,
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

                items(items = HapticPattern.entries, key = { it.name }) { pattern ->
                    val label = stringResource(patternLabelRes(pattern))
                    val feelDesc = stringResource(patternDescriptionRes(pattern))
                    val accessibilityDesc = stringResource(
                        R.string.test_pattern_description,
                        label.lowercase(Locale.ROOT)
                    )
                    val isLastPlayed = uiState.lastPlayedPattern == pattern && !uiState.hapticsUnavailable
                    DrishtiTonalButton(
                        onClick = { onPlayPattern(pattern) },
                        highlighted = isLastPlayed,
                        modifier = Modifier.semantics { contentDescription = "$accessibilityDesc $feelDesc" }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isLastPlayed) Icons.Rounded.CheckCircle else Icons.Rounded.Vibration,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(spacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = feelDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isLastPlayed) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    }
                                )
                            }
                        }
                    }
                }

                item(key = "return_button") {
                    DrishtiOutlinedButton(
                        onClick = onBack,
                        modifier = Modifier.padding(top = spacing.sm)
                    ) {
                        Text(stringResource(R.string.return_to_settings))
                    }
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
