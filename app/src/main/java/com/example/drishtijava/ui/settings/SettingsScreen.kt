package com.example.drishtijava.ui.settings

import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.drishtijava.AppSettings
import com.example.drishtijava.R
import com.example.drishtijava.SpeechLanguage
import com.example.drishtijava.ui.components.DrishtiOutlinedButton
import com.example.drishtijava.ui.components.DrishtiResponsiveContainer
import com.example.drishtijava.ui.components.DrishtiSectionCard
import com.example.drishtijava.ui.components.DrishtiSectionHeading
import com.example.drishtijava.ui.components.DrishtiTonalButton
import com.example.drishtijava.ui.components.DrishtiTopBar
import com.example.drishtijava.ui.theme.DrishtiTheme
import com.example.drishtijava.ui.theme.LocalDrishtiSpacing
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onNavigateHome: () -> Unit,
    onThemeModeSelected: (String) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onSpeechLanguageSelected: (SpeechLanguage) -> Unit,
    onVoiceAlertsChanged: (Boolean) -> Unit,
    onHapticsChanged: (Boolean) -> Unit,
    onHapticsIntensitySelected: (String) -> Unit,
    onUrgentOnlyChanged: (Boolean) -> Unit,
    onAutoTorchChanged: (Boolean) -> Unit,
    onPocketTouchLockChanged: (Boolean) -> Unit,
    onThresholdPreviewChanged: (Int) -> Unit,
    onThresholdChangeFinished: () -> Unit,
    onResetThreshold: () -> Unit = {},
    onOpenKnownPeople: () -> Unit,
    onOpenTestHaptics: () -> Unit,
    onShowHelp: () -> Unit,
    onDismissHelp: () -> Unit,
    onShowBackgroundGuidance: () -> Unit,
    onDismissBackgroundGuidance: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenVendorBackgroundSettings: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val spacing = LocalDrishtiSpacing.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val homeDesc = stringResource(R.string.home)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DrishtiTopBar(
                title = stringResource(R.string.settings_title),
                scrollBehavior = scrollBehavior,
                actions = {
                    FilledTonalIconButton(
                        onClick = onNavigateHome,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .padding(end = spacing.sm)
                            .size(spacing.buttonHeight)
                            .semantics { contentDescription = homeDesc }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = null
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        DrishtiResponsiveContainer(modifier = Modifier.padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.lg)
            ) {
                item(key = "paused_notice") {
                    Text(
                        text = stringResource(R.string.settings_paused_notice),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }

                item(key = "section_appearance") {
                    DrishtiSectionHeading(stringResource(R.string.section_appearance))
                    Spacer(Modifier.height(spacing.sm))
                    DrishtiSectionCard {
                        Column(modifier = Modifier.padding(vertical = spacing.sm)) {
                            Text(
                                text = stringResource(R.string.appearance_summary),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(
                                    horizontal = spacing.lg,
                                    vertical = spacing.sm
                                )
                            )
                            val groupDesc = stringResource(R.string.appearance_group_description)
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = spacing.sm)
                                    .selectableGroup()
                                    .semantics { contentDescription = groupDesc },
                                verticalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                RadioOptionRow(
                                    label = stringResource(R.string.appearance_system),
                                    description = stringResource(R.string.appearance_system_description),
                                    selected = uiState.themeMode == AppSettings.APP_THEME_SYSTEM,
                                    onSelect = { onThemeModeSelected(AppSettings.APP_THEME_SYSTEM) }
                                )
                                RadioOptionRow(
                                    label = stringResource(R.string.appearance_light),
                                    description = stringResource(R.string.appearance_light_description),
                                    selected = uiState.themeMode == AppSettings.APP_THEME_LIGHT,
                                    onSelect = { onThemeModeSelected(AppSettings.APP_THEME_LIGHT) }
                                )
                                RadioOptionRow(
                                    label = stringResource(R.string.appearance_dark),
                                    description = stringResource(R.string.appearance_dark_description),
                                    selected = uiState.themeMode == AppSettings.APP_THEME_DARK,
                                    onSelect = { onThemeModeSelected(AppSettings.APP_THEME_DARK) }
                                )
                            }

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(
                                        horizontal = spacing.lg,
                                        vertical = spacing.xs
                                    )
                                )
                                SwitchSettingRow(
                                    title = stringResource(R.string.dynamic_color),
                                    summary = stringResource(R.string.dynamic_color_summary),
                                    checked = uiState.dynamicColorEnabled,
                                    stateDesc = stringResource(
                                        if (uiState.dynamicColorEnabled) R.string.dynamic_color_state_on
                                        else R.string.dynamic_color_state_off
                                    ),
                                    onCheckedChange = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDynamicColorChanged(it)
                                    }
                                )
                            }
                        }
                    }
                }

                item(key = "section_people") {
                    DrishtiSectionHeading(stringResource(R.string.section_people_recognition))
                    Spacer(Modifier.height(spacing.sm))
                    DrishtiSectionCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.md)
                        ) {
                            Text(
                                text = stringResource(R.string.manage_face_profiles),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            DrishtiTonalButton(onClick = onOpenKnownPeople) {
                                Icon(imageVector = Icons.Rounded.Face, contentDescription = null)
                                Spacer(Modifier.width(spacing.sm))
                                Text(stringResource(R.string.manage_known_people))
                            }
                        }
                    }
                }

                item(key = "section_alerts") {
                    DrishtiSectionHeading(stringResource(R.string.section_alerts_feedback))
                    Spacer(Modifier.height(spacing.sm))
                    DrishtiSectionCard {
                        Column(modifier = Modifier.padding(vertical = spacing.sm)) {
                            Text(
                                text = stringResource(R.string.spoken_alert_language),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(
                                    horizontal = spacing.lg,
                                    vertical = spacing.xs
                                )
                            )
                            Text(
                                text = stringResource(R.string.offline_voice_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(
                                    horizontal = spacing.lg,
                                    vertical = spacing.xs
                                )
                            )
                            val langGroupDesc = stringResource(R.string.speech_language_group_description)
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = spacing.sm)
                                    .selectableGroup()
                                    .semantics { contentDescription = langGroupDesc },
                                verticalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                RadioOptionRow(
                                    label = stringResource(R.string.english),
                                    description = stringResource(R.string.english_speech_alerts),
                                    selected = uiState.speechLanguage == SpeechLanguage.ENGLISH,
                                    onSelect = { onSpeechLanguageSelected(SpeechLanguage.ENGLISH) }
                                )
                                RadioOptionRow(
                                    label = stringResource(R.string.hindi),
                                    description = stringResource(R.string.hindi_speech_alerts),
                                    selected = uiState.speechLanguage == SpeechLanguage.HINDI,
                                    onSelect = { onSpeechLanguageSelected(SpeechLanguage.HINDI) }
                                )
                                RadioOptionRow(
                                    label = stringResource(R.string.marathi),
                                    description = stringResource(R.string.marathi_speech_alerts),
                                    selected = uiState.speechLanguage == SpeechLanguage.MARATHI,
                                    onSelect = { onSpeechLanguageSelected(SpeechLanguage.MARATHI) }
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = spacing.lg))

                            SwitchSettingRow(
                                title = stringResource(R.string.voice_alerts),
                                summary = stringResource(R.string.spoken_alerts_summary),
                                checked = uiState.voiceAlertsEnabled,
                                stateDesc = stringResource(
                                    if (uiState.voiceAlertsEnabled) R.string.voice_alert_state_on
                                    else R.string.voice_alert_state_off
                                ),
                                onCheckedChange = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onVoiceAlertsChanged(it)
                                }
                            )

                            HorizontalDivider(modifier = Modifier.padding(horizontal = spacing.lg))

                            SwitchSettingRow(
                                title = stringResource(R.string.haptic_alerts),
                                summary = stringResource(R.string.haptic_alerts_summary),
                                checked = uiState.hapticsEnabled,
                                stateDesc = stringResource(
                                    if (uiState.hapticsEnabled) R.string.haptic_state_on
                                    else R.string.haptic_state_off
                                ),
                                onCheckedChange = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onHapticsChanged(it)
                                }
                            )

                            HorizontalDivider(modifier = Modifier.padding(horizontal = spacing.lg))

                            Text(
                                text = stringResource(R.string.vibration_intensity),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(
                                    horizontal = spacing.lg,
                                    vertical = spacing.sm
                                )
                            )
                            Text(
                                text = stringResource(R.string.high_intensity_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = spacing.lg)
                            )
                            val intensityGroupDesc = stringResource(R.string.choose_vibration_intensity)
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs)
                                    .selectableGroup()
                                    .semantics { contentDescription = intensityGroupDesc },
                                verticalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                RadioOptionRow(
                                    label = stringResource(R.string.low_intensity),
                                    description = stringResource(R.string.low_vibration_intensity),
                                    selected = uiState.hapticsIntensity == AppSettings.HAPTICS_INTENSITY_LOW,
                                    onSelect = { onHapticsIntensitySelected(AppSettings.HAPTICS_INTENSITY_LOW) }
                                )
                                RadioOptionRow(
                                    label = stringResource(R.string.medium_intensity),
                                    description = stringResource(R.string.medium_vibration_intensity),
                                    selected = uiState.hapticsIntensity == AppSettings.HAPTICS_INTENSITY_MEDIUM,
                                    onSelect = { onHapticsIntensitySelected(AppSettings.HAPTICS_INTENSITY_MEDIUM) }
                                )
                                RadioOptionRow(
                                    label = stringResource(R.string.high_intensity_pocket),
                                    description = stringResource(R.string.high_vibration_intensity),
                                    selected = uiState.hapticsIntensity == AppSettings.HAPTICS_INTENSITY_HIGH,
                                    onSelect = { onHapticsIntensitySelected(AppSettings.HAPTICS_INTENSITY_HIGH) }
                                )
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = spacing.lg))

                            SwitchSettingRow(
                                title = stringResource(R.string.urgent_only),
                                summary = stringResource(R.string.urgent_only_summary),
                                checked = uiState.hapticsUrgentOnly,
                                stateDesc = stringResource(
                                    if (uiState.hapticsUrgentOnly) R.string.urgent_state_on
                                    else R.string.urgent_state_off
                                ),
                                onCheckedChange = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUrgentOnlyChanged(it)
                                }
                            )

                            val testHapticsDesc = stringResource(R.string.test_haptics_description)
                            DrishtiTonalButton(
                                onClick = onOpenTestHaptics,
                                modifier = Modifier
                                    .padding(horizontal = spacing.lg, vertical = spacing.sm)
                                    .semantics { contentDescription = testHapticsDesc }
                            ) {
                                Icon(imageVector = Icons.Rounded.Vibration, contentDescription = null)
                                Spacer(Modifier.width(spacing.sm))
                                Text(stringResource(R.string.test_haptics))
                            }
                        }
                    }
                }

                item(key = "section_lighting") {
                    DrishtiSectionHeading(stringResource(R.string.section_lighting_camera))
                    Spacer(Modifier.height(spacing.sm))
                    DrishtiSectionCard {
                        Column(modifier = Modifier.padding(vertical = spacing.sm)) {
                            SwitchSettingRow(
                                title = stringResource(R.string.auto_torch),
                                summary = stringResource(R.string.torch_cycle_summary),
                                checked = uiState.autoTorchEnabled,
                                stateDesc = stringResource(
                                    if (uiState.autoTorchEnabled) R.string.torch_state_on
                                    else R.string.torch_state_off
                                ),
                                onCheckedChange = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onAutoTorchChanged(it)
                                }
                            )

                            HorizontalDivider(modifier = Modifier.padding(horizontal = spacing.lg))

                            SwitchSettingRow(
                                title = stringResource(R.string.pocket_touch_lock),
                                summary = stringResource(R.string.pocket_touch_lock_summary),
                                checked = uiState.pocketTouchLockEnabled && uiState.pocketTouchLockAvailable,
                                enabled = uiState.pocketTouchLockAvailable,
                                stateDesc = stringResource(
                                    when {
                                        !uiState.pocketTouchLockAvailable -> R.string.pocket_touch_lock_unavailable
                                        uiState.pocketTouchLockEnabled -> R.string.pocket_touch_lock_state_on
                                        else -> R.string.pocket_touch_lock_state_off
                                    }
                                ),
                                onCheckedChange = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPocketTouchLockChanged(it)
                                }
                            )

                            HorizontalDivider(modifier = Modifier.padding(horizontal = spacing.lg))

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spacing.lg, vertical = spacing.md),
                                verticalArrangement = Arrangement.spacedBy(spacing.sm)
                            ) {
                                Text(
                                    text = stringResource(R.string.brightness_threshold_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.brightness_threshold_value,
                                            uiState.cameraBrightnessThreshold
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (uiState.cameraBrightnessThreshold != AppSettings.DEFAULT_CAMERA_DARKNESS_THRESHOLD) {
                                        TextButton(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onResetThreshold()
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = spacing.minTouchTarget)
                                        ) {
                                            Text(stringResource(R.string.reset_default_threshold))
                                        }
                                    }
                                }
                                val sliderDesc = stringResource(
                                    R.string.brightness_threshold_adjustable_description,
                                    uiState.cameraBrightnessThreshold
                                )
                                Slider(
                                    value = uiState.cameraBrightnessThreshold.toFloat(),
                                    onValueChange = { raw ->
                                        val next = raw.roundToInt()
                                        if (next / 16 != uiState.cameraBrightnessThreshold / 16) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onThresholdPreviewChanged(next)
                                    },
                                    onValueChangeFinished = onThresholdChangeFinished,
                                    valueRange = 0f..255f,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics { contentDescription = sliderDesc }
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.brightness_min_label),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = stringResource(R.string.brightness_max_label),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "section_help") {
                    DrishtiSectionHeading(stringResource(R.string.section_help_about))
                    Spacer(Modifier.height(spacing.sm))
                    DrishtiSectionCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.md)
                        ) {
                            val bgDesc = stringResource(R.string.background_settings_description)
                            DrishtiTonalButton(
                                onClick = onShowBackgroundGuidance,
                                modifier = Modifier.semantics { contentDescription = bgDesc }
                            ) {
                                Icon(imageVector = Icons.Rounded.BatterySaver, contentDescription = null)
                                Spacer(Modifier.width(spacing.sm))
                                Text(stringResource(R.string.battery_settings))
                            }

                            DrishtiOutlinedButton(onClick = onShowHelp) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(spacing.sm))
                                Text(stringResource(R.string.help_guidance))
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showHelpDialog) {
        AlertDialog(
            onDismissRequest = onDismissHelp,
            title = { Text(stringResource(R.string.using_drishti_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
                    Text(stringResource(R.string.using_drishti_message))
                    DrishtiTonalButton(onClick = onDismissHelp) {
                        Text(stringResource(R.string.got_it))
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (uiState.showBackgroundGuidanceDialog) {
        AlertDialog(
            onDismissRequest = onDismissBackgroundGuidance,
            title = { Text(stringResource(R.string.keep_detection_background_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
                    Text(stringResource(R.string.keep_detection_background_message))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        DrishtiTonalButton(
                            onClick = {
                                onDismissBackgroundGuidance()
                                onOpenBatterySettings()
                            }
                        ) {
                            Text(stringResource(R.string.battery_settings))
                        }
                        DrishtiTonalButton(
                            onClick = {
                                onDismissBackgroundGuidance()
                                onOpenVendorBackgroundSettings()
                            }
                        ) {
                            Text(stringResource(R.string.phone_background_settings))
                        }
                        DrishtiOutlinedButton(onClick = onDismissBackgroundGuidance) {
                            Text(stringResource(R.string.close))
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun RadioOptionRow(
    label: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val spacing = LocalDrishtiSpacing.current
    val highlight = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        Color.Transparent
    }
    ListItem(
        headlineContent = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        leadingContent = {
            RadioButton(selected = selected, onClick = null)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = spacing.buttonHeight)
            .clip(MaterialTheme.shapes.small)
            .background(highlight)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect
            )
            .semantics { contentDescription = description }
    )
}

@Composable
private fun SwitchSettingRow(
    title: String,
    summary: String,
    checked: Boolean,
    stateDesc: String,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val spacing = LocalDrishtiSpacing.current
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge) },
        supportingContent = { Text(summary, style = MaterialTheme.typography.bodySmall) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = spacing.buttonHeight)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .semantics { stateDescription = stateDesc }
    )
}

@Preview(name = "Settings Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Settings Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Settings Large Font", showBackground = true, fontScale = 2.0f)
@Composable
private fun SettingsScreenPreview() {
    DrishtiTheme {
        SettingsScreen(
            uiState = SettingsUiState(cameraBrightnessThreshold = 40),
            onNavigateHome = {},
            onThemeModeSelected = {},
            onDynamicColorChanged = {},
            onSpeechLanguageSelected = {},
            onVoiceAlertsChanged = {},
            onHapticsChanged = {},
            onHapticsIntensitySelected = {},
            onUrgentOnlyChanged = {},
            onAutoTorchChanged = {},
            onPocketTouchLockChanged = {},
            onThresholdPreviewChanged = {},
            onThresholdChangeFinished = {},
            onResetThreshold = {},
            onOpenKnownPeople = {},
            onOpenTestHaptics = {},
            onShowHelp = {},
            onDismissHelp = {},
            onShowBackgroundGuidance = {},
            onDismissBackgroundGuidance = {},
            onOpenBatterySettings = {},
            onOpenVendorBackgroundSettings = {}
        )
    }
}
