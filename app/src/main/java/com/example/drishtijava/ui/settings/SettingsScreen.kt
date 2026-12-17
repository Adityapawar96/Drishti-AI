package com.example.drishtijava.ui.settings

import android.content.res.Configuration
import android.os.Build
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.drishtijava.AppSettings
import com.example.drishtijava.R
import com.example.drishtijava.SpeechLanguage
import com.example.drishtijava.ui.components.CollapsingTopAppBar
import com.example.drishtijava.ui.components.DrishtiAnimatedDialog
import com.example.drishtijava.ui.components.DrishtiOutlinedButton
import com.example.drishtijava.ui.components.DrishtiResponsiveContainer
import com.example.drishtijava.ui.components.DrishtiSectionCard
import com.example.drishtijava.ui.components.DrishtiTonalButton
import com.example.drishtijava.ui.components.ExpressiveSwitch
import com.example.drishtijava.ui.components.FloatingCircleIconButton
import com.example.drishtijava.ui.components.Material3SettingsGroup
import com.example.drishtijava.ui.components.Material3SettingsItem
import com.example.drishtijava.ui.components.SliderDetents
import com.example.drishtijava.ui.components.expressiveEntrance
import com.example.drishtijava.ui.theme.DrishtiTheme
import com.example.drishtijava.ui.theme.LocalDrishtiSpacing
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val homeDesc = stringResource(R.string.home)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CollapsingTopAppBar(
                title = stringResource(R.string.settings_title),
                scrollBehavior = scrollBehavior,
                actions = {
                    FloatingCircleIconButton(
                        onClick = onNavigateHome,
                        elevation = false,
                        modifier = Modifier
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
                contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.lg)
            ) {
                item(key = "paused_notice") {
                    DrishtiSectionCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.expressiveEntrance(0)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_paused_notice),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = spacing.lg, vertical = spacing.md)
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                }

                item(key = "section_appearance") {
                    val groupDesc = stringResource(R.string.appearance_group_description)
                    val appearanceItems = buildList {
                        add(
                            radioSettingsItem(
                                icon = Icons.Rounded.Brightness6,
                                label = stringResource(R.string.appearance_system),
                                description = stringResource(R.string.appearance_system_description),
                                selected = uiState.themeMode == AppSettings.APP_THEME_SYSTEM,
                                onSelect = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onThemeModeSelected(AppSettings.APP_THEME_SYSTEM)
                                }
                            )
                        )
                        add(
                            radioSettingsItem(
                                icon = Icons.Rounded.LightMode,
                                label = stringResource(R.string.appearance_light),
                                description = stringResource(R.string.appearance_light_description),
                                selected = uiState.themeMode == AppSettings.APP_THEME_LIGHT,
                                onSelect = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onThemeModeSelected(AppSettings.APP_THEME_LIGHT)
                                }
                            )
                        )
                        add(
                            radioSettingsItem(
                                icon = Icons.Rounded.DarkMode,
                                label = stringResource(R.string.appearance_dark),
                                description = stringResource(R.string.appearance_dark_description),
                                selected = uiState.themeMode == AppSettings.APP_THEME_DARK,
                                onSelect = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onThemeModeSelected(AppSettings.APP_THEME_DARK)
                                }
                            )
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            add(
                                switchSettingsItem(
                                    icon = Icons.Rounded.Palette,
                                    title = stringResource(R.string.dynamic_color),
                                    summary = stringResource(R.string.dynamic_color_summary),
                                    checked = uiState.dynamicColorEnabled,
                                    stateDesc = stringResource(
                                        if (uiState.dynamicColorEnabled) R.string.dynamic_color_state_on
                                        else R.string.dynamic_color_state_off
                                    ),
                                    onToggle = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDynamicColorChanged(!uiState.dynamicColorEnabled)
                                    }
                                )
                            )
                        }
                    }

                    Material3SettingsGroup(
                        title = stringResource(R.string.section_appearance),
                        items = appearanceItems,
                        modifier = Modifier
                            .expressiveEntrance(1)
                            .selectableGroup()
                            .semantics { contentDescription = groupDesc }
                    )
                }

                item(key = "section_people") {
                    Material3SettingsGroup(
                        title = stringResource(R.string.section_people_recognition),
                        items = listOf(
                            Material3SettingsItem(
                                icon = Icons.Rounded.Face,
                                title = { Text(stringResource(R.string.manage_known_people)) },
                                description = { Text(stringResource(R.string.manage_face_profiles)) },
                                trailingContent = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = onOpenKnownPeople
                            )
                        ),
                        modifier = Modifier.expressiveEntrance(2)
                    )
                }

                item(key = "section_language") {
                    val langGroupDesc = stringResource(R.string.speech_language_group_description)
                    Material3SettingsGroup(
                        title = stringResource(R.string.spoken_alert_language),
                        items = listOf(
                            radioSettingsItem(
                                icon = Icons.Rounded.Translate,
                                label = stringResource(R.string.english),
                                description = stringResource(R.string.english_speech_alerts),
                                selected = uiState.speechLanguage == SpeechLanguage.ENGLISH,
                                onSelect = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSpeechLanguageSelected(SpeechLanguage.ENGLISH)
                                }
                            ),
                            radioSettingsItem(
                                icon = Icons.Rounded.Translate,
                                label = stringResource(R.string.hindi),
                                description = stringResource(R.string.hindi_speech_alerts),
                                selected = uiState.speechLanguage == SpeechLanguage.HINDI,
                                onSelect = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSpeechLanguageSelected(SpeechLanguage.HINDI)
                                }
                            ),
                            radioSettingsItem(
                                icon = Icons.Rounded.Translate,
                                label = stringResource(R.string.marathi),
                                description = stringResource(R.string.marathi_speech_alerts),
                                selected = uiState.speechLanguage == SpeechLanguage.MARATHI,
                                onSelect = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSpeechLanguageSelected(SpeechLanguage.MARATHI)
                                }
                            )
                        ),
                        modifier = Modifier
                            .expressiveEntrance(3)
                            .selectableGroup()
                            .semantics { contentDescription = langGroupDesc }
                    )
                    Spacer(Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.offline_voice_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = spacing.lg)
                    )
                }

                item(key = "section_alerts") {
                    val testHapticsDesc = stringResource(R.string.test_haptics_description)
                    Material3SettingsGroup(
                        title = stringResource(R.string.section_alerts_feedback),
                        items = listOf(
                            switchSettingsItem(
                                icon = Icons.Rounded.RecordVoiceOver,
                                title = stringResource(R.string.voice_alerts),
                                summary = stringResource(R.string.spoken_alerts_summary),
                                checked = uiState.voiceAlertsEnabled,
                                stateDesc = stringResource(
                                    if (uiState.voiceAlertsEnabled) R.string.voice_alert_state_on
                                    else R.string.voice_alert_state_off
                                ),
                                onToggle = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onVoiceAlertsChanged(!uiState.voiceAlertsEnabled)
                                }
                            ),
                            switchSettingsItem(
                                icon = Icons.Rounded.Vibration,
                                title = stringResource(R.string.haptic_alerts),
                                summary = stringResource(R.string.haptic_alerts_summary),
                                checked = uiState.hapticsEnabled,
                                stateDesc = stringResource(
                                    if (uiState.hapticsEnabled) R.string.haptic_state_on
                                    else R.string.haptic_state_off
                                ),
                                onToggle = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onHapticsChanged(!uiState.hapticsEnabled)
                                }
                            ),
                            switchSettingsItem(
                                icon = Icons.Rounded.WarningAmber,
                                title = stringResource(R.string.urgent_only),
                                summary = stringResource(R.string.urgent_only_summary),
                                checked = uiState.hapticsUrgentOnly,
                                stateDesc = stringResource(
                                    if (uiState.hapticsUrgentOnly) R.string.urgent_state_on
                                    else R.string.urgent_state_off
                                ),
                                onToggle = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onUrgentOnlyChanged(!uiState.hapticsUrgentOnly)
                                }
                            ),
                            Material3SettingsItem(
                                icon = Icons.Rounded.Vibration,
                                title = { Text(stringResource(R.string.test_haptics)) },
                                description = { Text(stringResource(R.string.test_haptics_description)) },
                                trailingContent = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                modifier = Modifier.semantics { contentDescription = testHapticsDesc },
                                onClick = onOpenTestHaptics
                            )
                        ),
                        modifier = Modifier.expressiveEntrance(4)
                    )
                }

                item(key = "section_vibration_intensity") {
                    val intensityGroupDesc = stringResource(R.string.choose_vibration_intensity)
                    Material3SettingsGroup(
                        title = stringResource(R.string.vibration_intensity),
                        items = listOf(
                            radioSettingsItem(
                                icon = null,
                                label = stringResource(R.string.low_intensity),
                                description = stringResource(R.string.low_vibration_intensity),
                                selected = uiState.hapticsIntensity == AppSettings.HAPTICS_INTENSITY_LOW,
                                onSelect = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onHapticsIntensitySelected(AppSettings.HAPTICS_INTENSITY_LOW)
                                }
                            ),
                            radioSettingsItem(
                                icon = null,
                                label = stringResource(R.string.medium_intensity),
                                description = stringResource(R.string.medium_vibration_intensity),
                                selected = uiState.hapticsIntensity == AppSettings.HAPTICS_INTENSITY_MEDIUM,
                                onSelect = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onHapticsIntensitySelected(AppSettings.HAPTICS_INTENSITY_MEDIUM)
                                }
                            ),
                            radioSettingsItem(
                                icon = null,
                                label = stringResource(R.string.high_intensity_pocket),
                                description = stringResource(R.string.high_vibration_intensity),
                                selected = uiState.hapticsIntensity == AppSettings.HAPTICS_INTENSITY_HIGH,
                                onSelect = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onHapticsIntensitySelected(AppSettings.HAPTICS_INTENSITY_HIGH)
                                }
                            )
                        ),
                        modifier = Modifier
                            .expressiveEntrance(5)
                            .selectableGroup()
                            .semantics { contentDescription = intensityGroupDesc }
                    )
                    Spacer(Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.high_intensity_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = spacing.lg)
                    )
                }

                item(key = "section_lighting") {
                    Material3SettingsGroup(
                        title = stringResource(R.string.section_lighting_camera),
                        items = listOf(
                            switchSettingsItem(
                                icon = Icons.Rounded.FlashlightOn,
                                title = stringResource(R.string.auto_torch),
                                summary = stringResource(R.string.torch_cycle_summary),
                                checked = uiState.autoTorchEnabled,
                                stateDesc = stringResource(
                                    if (uiState.autoTorchEnabled) R.string.torch_state_on
                                    else R.string.torch_state_off
                                ),
                                onToggle = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onAutoTorchChanged(!uiState.autoTorchEnabled)
                                }
                            ),
                            switchSettingsItem(
                                icon = Icons.Rounded.PhonelinkLock,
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
                                onToggle = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPocketTouchLockChanged(!uiState.pocketTouchLockEnabled)
                                }
                            ),
                            Material3SettingsItem(
                                customContent = {
                                    BrightnessThresholdInlineSlider(
                                        threshold = uiState.cameraBrightnessThreshold,
                                        onThresholdPreviewChanged = onThresholdPreviewChanged,
                                        onThresholdChangeFinished = onThresholdChangeFinished,
                                        onResetThreshold = onResetThreshold
                                    )
                                }
                            )
                        ),
                        modifier = Modifier.expressiveEntrance(6)
                    )
                }

                item(key = "section_help") {
                    val bgDesc = stringResource(R.string.background_settings_description)
                    Material3SettingsGroup(
                        title = stringResource(R.string.section_help_about),
                        items = listOf(
                            Material3SettingsItem(
                                icon = Icons.Rounded.BatterySaver,
                                title = { Text(stringResource(R.string.battery_settings)) },
                                trailingContent = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                modifier = Modifier.semantics { contentDescription = bgDesc },
                                onClick = onShowBackgroundGuidance
                            ),
                            Material3SettingsItem(
                                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                                title = { Text(stringResource(R.string.help_guidance)) },
                                trailingContent = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = onShowHelp
                            )
                        ),
                        modifier = Modifier.expressiveEntrance(7)
                    )
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(spacing.lg))
                }
            }
        }
    }

    DrishtiAnimatedDialog(
        visible = uiState.showHelpDialog,
        onDismissRequest = onDismissHelp
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.using_drishti_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.using_drishti_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            DrishtiTonalButton(onClick = onDismissHelp) {
                Text(stringResource(R.string.got_it))
            }
        }
    }

    DrishtiAnimatedDialog(
        visible = uiState.showBackgroundGuidanceDialog,
        onDismissRequest = onDismissBackgroundGuidance
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.keep_detection_background_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.keep_detection_background_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
    }
}

@Composable
private fun radioSettingsItem(
    icon: ImageVector?,
    label: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit
): Material3SettingsItem = Material3SettingsItem(
    icon = icon,
    title = { Text(label) },
    trailingContent = {
        RadioButton(selected = selected, onClick = null)
    },
    isHighlighted = selected,
    selected = selected,
    modifier = Modifier.semantics { contentDescription = description },
    onClick = onSelect
)

@Composable
private fun switchSettingsItem(
    icon: ImageVector,
    title: String,
    summary: String,
    checked: Boolean,
    stateDesc: String,
    enabled: Boolean = true,
    onToggle: () -> Unit
): Material3SettingsItem = Material3SettingsItem(
    icon = icon,
    title = { Text(title) },
    description = { Text(summary) },
    trailingContent = {
        ExpressiveSwitch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    },
    enabled = enabled,
    checked = checked,
    modifier = Modifier.semantics { stateDescription = stateDesc },
    onClick = onToggle
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BrightnessThresholdInlineSlider(
    threshold: Int,
    onThresholdPreviewChanged: (Int) -> Unit,
    onThresholdChangeFinished: () -> Unit,
    onResetThreshold: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val spacing = LocalDrishtiSpacing.current
    val range = 0f..255f
    val detents = remember { SliderDetents(range = range, steps = 15, initialValue = threshold.toFloat()) }
    detents.reset(threshold.toFloat())

    val sliderState = remember(range) {
        SliderState(
            value = threshold.toFloat(),
            steps = 0,
            trackRange = range
        )
    }
    sliderState.value = threshold.toFloat()

    val sliderDesc = stringResource(
        R.string.brightness_threshold_adjustable_description,
        threshold
    )
    val isModified = threshold != AppSettings.DEFAULT_CAMERA_DARKNESS_THRESHOLD

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.lg, end = spacing.sm, top = spacing.md, bottom = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.brightness_threshold_title),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = stringResource(R.string.brightness_threshold_value, threshold),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (isModified) {
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onResetThreshold()
                    },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.defaultMinSize(
                        minWidth = spacing.minTouchTarget,
                        minHeight = spacing.minTouchTarget
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = stringResource(R.string.reset_default_threshold)
                    )
                }
            }
        }

        Slider(
            state = sliderState,
            onValueChange = { raw ->
                if (detents.moved(raw)) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onThresholdPreviewChanged(raw.roundToInt())
            },
            onValueChangeFinished = onThresholdChangeFinished,
            colors = SliderDefaults.colors(
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = spacing.sm)
                .semantics { contentDescription = sliderDesc }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = spacing.sm),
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
