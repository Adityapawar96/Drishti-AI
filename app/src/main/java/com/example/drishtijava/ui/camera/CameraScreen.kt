package com.example.drishtijava.ui.camera

import android.content.res.Configuration
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.PowerManager
import android.view.Surface as AndroidSurface
import android.view.ViewConfiguration
import androidx.camera.core.Preview as CameraXPreview
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RippleDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.drishtijava.Detection
import com.example.drishtijava.DetectionFrame
import com.example.drishtijava.R
import com.example.drishtijava.SpeechLanguage
import com.example.drishtijava.ui.components.DrishtiAnimatedDialog
import com.example.drishtijava.ui.components.DrishtiEmptyStateCard
import com.example.drishtijava.ui.components.DrishtiOutlinedButton
import com.example.drishtijava.ui.components.FloatingCircleIconButton
import com.example.drishtijava.ui.components.FloatingPillSurface
import com.example.drishtijava.ui.components.PlayerControlRipple
import com.example.drishtijava.ui.components.PopupContent
import com.example.drishtijava.ui.theme.BrandCyan
import com.example.drishtijava.ui.theme.ComponentShapes
import com.example.drishtijava.ui.theme.DetectionOuterStroke
import com.example.drishtijava.ui.theme.DrishtiTheme
import com.example.drishtijava.ui.theme.LocalDrishtiColors
import com.example.drishtijava.ui.theme.LocalDrishtiSpacing
import com.example.drishtijava.ui.theme.OnBrandCyan
import com.example.drishtijava.ui.theme.OnRoadIndigo
import com.example.drishtijava.ui.theme.RoadIndigo
import com.example.drishtijava.ui.theme.rememberReducedMotion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CameraScreen(
    uiState: CameraUiState,
    detectionFrameFlow: StateFlow<DetectionFrame>,
    onPreviewSurfaceChanged: (CameraXPreview.SurfaceProvider?, Int) -> Unit,
    onPreviewStreamingChanged: (Boolean) -> Unit,
    onSelectObjectsMode: () -> Unit,
    onSelectRoadMode: () -> Unit,
    onTogglePause: () -> Unit,
    onRequestSceneAnalysis: () -> Unit,
    onDismissGeminiSheet: () -> Unit,
    onOpenSetupInstructions: () -> Unit,
    onDismissSetupInstructions: () -> Unit,
    onOpenSettings: () -> Unit,
    onGrantCameraPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onAcceptNotificationPermission: () -> Unit,
    onDeclineNotificationPermission: () -> Unit,
    onOpenVoiceDataSettings: () -> Unit,
    onDismissOfflineVoiceDialog: () -> Unit
) {
    val hapticFeedback = LocalHapticFeedback.current
    val readyForInput = uiState.startupComplete || uiState.startupFailed

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        CameraPreviewHost(
            readyForAccessibility = readyForInput,
            onPreviewSurfaceChanged = onPreviewSurfaceChanged,
            onPreviewStreamingChanged = onPreviewStreamingChanged,
            onTripleTapSceneAnalysis = {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                onRequestSceneAnalysis()
            }
        )

        DetectionOverlay(
            detectionFrameFlow = detectionFrameFlow,
            isFrontCamera = false,
            modifier = Modifier
                .fillMaxSize()
                .semantics { hideFromAccessibility() }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            CameraTopHud(
                uiState = uiState,
                readyForInput = readyForInput,
                onOpenSettings = onOpenSettings
            )

            if (!uiState.cameraPermissionGranted && uiState.startupFailed) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    DrishtiEmptyStateCard(
                        icon = Icons.Rounded.VideocamOff,
                        title = stringResource(R.string.camera_permission_title),
                        message = stringResource(R.string.camera_permission_denied_settings),
                        modifier = Modifier.widthIn(max = LocalDrishtiSpacing.current.maxContentWidth)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onGrantCameraPermission,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                            ) {
                                Text(stringResource(R.string.grant_camera_permission))
                            }
                            DrishtiOutlinedButton(onClick = onOpenAppSettings) {
                                Text(stringResource(R.string.open_app_settings))
                            }
                        }
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = LocalDrishtiSpacing.current.maxContentWidth)
                    .align(Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!uiState.setupInstructionsSeenThisLaunch && !uiState.pocketTouchLocked) {
                    val setupDesc = stringResource(R.string.setup_instructions_bubble_description)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        FloatingCircleIconButton(
                            onClick = onOpenSetupInstructions,
                            enabled = readyForInput,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                            contentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(56.dp)
                                .semantics { contentDescription = setupDesc }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = null
                            )
                        }
                    }
                }

                CameraBottomControls(
                    uiState = uiState,
                    onSelectObjectsMode = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectObjectsMode()
                    },
                    onSelectRoadMode = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectRoadMode()
                    },
                    onTogglePause = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        onTogglePause()
                    }
                )
            }
        }

        // Pocket touch lock intercepts all pointer input while keeping detection active.
        if (uiState.pocketTouchLocked) {
            PocketTouchLockOverlay(modifier = Modifier.fillMaxSize())
        }

        AnimatedVisibility(
            visible = !uiState.startupComplete && !uiState.startupFailed,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(220))
        ) {
            StartupLoadingOverlay(
                modelReady = uiState.modelReady,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    SetupInstructionsDialog(
        visible = uiState.showSetupInstructions,
        onDismiss = onDismissSetupInstructions
    )

    if (uiState.geminiSheetState !is GeminiSheetState.Hidden) {
        val sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        )
        ModalBottomSheet(
            onDismissRequest = onDismissGeminiSheet,
            sheetState = sheetState,
            shape = ComponentShapes.BottomSheetShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            GeminiResultSheetContent(
                state = uiState.geminiSheetState,
                onRetry = onRequestSceneAnalysis,
                onClose = onDismissGeminiSheet
            )
        }
    }

    DrishtiAnimatedDialog(
        visible = uiState.showNotificationPermissionDialog,
        onDismissRequest = onDeclineNotificationPermission
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.allow_detection_notification_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.allow_detection_notification_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDeclineNotificationPermission,
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text(stringResource(R.string.not_now))
                }
                Button(
                    onClick = onAcceptNotificationPermission,
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text(stringResource(R.string.continue_button))
                }
            }
        }
    }

    PopupContent(uiState.missingOfflineVoiceLanguage) { missingLang ->
        val displayName = when (missingLang) {
            SpeechLanguage.HINDI -> stringResource(R.string.hindi)
            SpeechLanguage.MARATHI -> stringResource(R.string.marathi)
            SpeechLanguage.ENGLISH -> stringResource(R.string.english)
        }
        DrishtiAnimatedDialog(
            visible = uiState.missingOfflineVoiceLanguage != null,
            onDismissRequest = onDismissOfflineVoiceDialog
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.offline_voice_unavailable_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = stringResource(R.string.offline_voice_unavailable_message, displayName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismissOfflineVoiceDialog,
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(R.string.later))
                    }
                    Button(
                        onClick = onOpenVoiceDataSettings,
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(R.string.open_voice_data_settings))
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPreviewHost(
    readyForAccessibility: Boolean,
    onPreviewSurfaceChanged: (CameraXPreview.SurfaceProvider?, Int) -> Unit,
    onPreviewStreamingChanged: (Boolean) -> Unit,
    onTripleTapSceneAnalysis: () -> Unit
) {
    val isPreviewInspection = LocalInspectionMode.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val latestOnTripleTap by rememberUpdatedState(onTripleTapSceneAnalysis)
    val latestOnSurfaceChanged by rememberUpdatedState(onPreviewSurfaceChanged)
    val latestOnStreamingChanged by rememberUpdatedState(onPreviewStreamingChanged)
    val previewDescription = stringResource(R.string.live_preview_description)

    val touchSlopPx = remember(context) { ViewConfiguration.get(context).scaledTouchSlop * 2f }
    val tapSpacingPx = with(density) { 72.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics {
                if (readyForAccessibility) {
                    contentDescription = previewDescription
                    onClick(label = previewDescription) {
                        latestOnTripleTap()
                        true
                    }
                } else {
                    hideFromAccessibility()
                }
            }
            .pointerInput(touchSlopPx, tapSpacingPx) {
                var tapCount = 0
                var previousTapUpMs = 0L
                var previousTapX = 0f
                var previousTapY = 0f
                var downX = 0f
                var downY = 0f
                var downMs = 0L
                var tapCandidate = false

                fun resetTapSequence() {
                    tapCount = 0
                    previousTapUpMs = 0L
                }

                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val changes = event.changes
                        if (changes.size > 1) {
                            tapCandidate = false
                            resetTapSequence()
                            continue
                        }
                        val change = changes.firstOrNull() ?: continue
                        val pos = change.position
                        when {
                            change.changedToDownIgnoreConsumed() -> {
                                downX = pos.x
                                downY = pos.y
                                downMs = change.uptimeMillis
                                tapCandidate = true
                                val dx = downX - previousTapX
                                val dy = downY - previousTapY
                                val continues = tapCount > 0 &&
                                    (downMs - previousTapUpMs <= 500L) &&
                                    (dx * dx + dy * dy <= tapSpacingPx * tapSpacingPx)
                                if (!continues) resetTapSequence()
                            }
                            change.pressed -> {
                                val dx = pos.x - downX
                                val dy = pos.y - downY
                                if (dx * dx + dy * dy > touchSlopPx * touchSlopPx) {
                                    tapCandidate = false
                                    resetTapSequence()
                                }
                            }
                            change.changedToUpIgnoreConsumed() -> {
                                val duration = change.uptimeMillis - downMs
                                val dx = pos.x - downX
                                val dy = pos.y - downY
                                val isTap = tapCandidate && duration <= 400L &&
                                    (dx * dx + dy * dy <= touchSlopPx * touchSlopPx)
                                if (isTap) {
                                    tapCount++
                                    previousTapUpMs = change.uptimeMillis
                                    previousTapX = pos.x
                                    previousTapY = pos.y
                                    if (tapCount == 3) {
                                        resetTapSequence()
                                        latestOnTripleTap()
                                    }
                                } else {
                                    resetTapSequence()
                                }
                                tapCandidate = false
                            }
                        }
                    }
                }
            }
    ) {
        if (isPreviewInspection) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1D2920))
            )
        } else {
            val previewView = remember(context) {
                PreviewView(context).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                }
            }

            DisposableEffect(previewView, lifecycleOwner) {
                val observer = androidx.lifecycle.Observer<PreviewView.StreamState> { state ->
                    latestOnStreamingChanged(state == PreviewView.StreamState.STREAMING)
                }
                previewView.previewStreamState.observe(lifecycleOwner, observer)
                val rotation = previewView.display?.rotation ?: AndroidSurface.ROTATION_0
                latestOnSurfaceChanged(previewView.surfaceProvider, rotation)
                onDispose {
                    previewView.previewStreamState.removeObserver(observer)
                    latestOnSurfaceChanged(null, AndroidSurface.ROTATION_0)
                }
            }

            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun DetectionOverlay(
    detectionFrameFlow: StateFlow<DetectionFrame>,
    isFrontCamera: Boolean = false,
    modifier: Modifier = Modifier
) {
    val frameState = detectionFrameFlow.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val outerStrokePx = with(density) { 7.5.dp.toPx() }
    val innerStrokePx = with(density) { 3.5.dp.toPx() }
    val potholeOuterStrokePx = with(density) { 9.0.dp.toPx() }
    val potholeInnerStrokePx = with(density) { 5.0.dp.toPx() }
    val cornerRadiusPx = with(density) { 8.dp.toPx() }
    val horizontalPadPx = with(density) { 8.dp.toPx() }
    val verticalPadPx = with(density) { 6.dp.toPx() }
    val minLabelHeightPx = with(density) { 34.dp.toPx() }
    val textSizePx = with(density) { 16.sp.toPx().coerceIn(13.dp.toPx(), 22.dp.toPx()) }

    val objectColorArgb = BrandCyan.toArgb()
    val objectTextArgb = OnBrandCyan.toArgb()
    val potholeColorArgb = RoadIndigo.toArgb()
    val potholeTextArgb = OnRoadIndigo.toArgb()
    val outerColorArgb = DetectionOuterStroke.toArgb()

    // Allocate Paint and RectF once outside the Canvas draw path to avoid per-frame allocations.
    val drawScratch = remember(
        outerStrokePx, innerStrokePx, potholeOuterStrokePx, potholeInnerStrokePx, textSizePx
    ) {
        OverlayDrawScratch(
            outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = outerColorArgb
            },
            boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
            },
            bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            },
            textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = textSizePx
                typeface = Typeface.DEFAULT_BOLD
            }
        )
    }

    Canvas(modifier = modifier) {
        val frame = frameState.value
        if (frame.width <= 0 || frame.height <= 0 || frame.detections.isEmpty()) return@Canvas

        val scale = max(size.width / frame.width, size.height / frame.height)
        val offsetX = (size.width - frame.width * scale) * 0.5f
        val offsetY = (size.height - frame.height * scale) * 0.5f
        val fontMetrics = drawScratch.fontMetrics
        drawScratch.textPaint.getFontMetrics(fontMetrics)
        val textHeight = fontMetrics.bottom - fontMetrics.top
        val labelHeight = max(minLabelHeightPx, textHeight + 2f * verticalPadPx)

        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            for (detection in frame.detections) {
                val isPothole = "pothole".equals(detection.label, ignoreCase = true)
                drawScratch.outerPaint.strokeWidth =
                    if (isPothole) potholeOuterStrokePx else outerStrokePx
                drawScratch.boxPaint.strokeWidth =
                    if (isPothole) potholeInnerStrokePx else innerStrokePx
                drawScratch.boxPaint.color = if (isPothole) potholeColorArgb else objectColorArgb
                drawScratch.bgPaint.color = if (isPothole) potholeColorArgb else objectColorArgb
                drawScratch.textPaint.color = if (isPothole) potholeTextArgb else objectTextArgb

                val mappedLeft = offsetX + detection.box.left * scale
                val mappedRight = offsetX + detection.box.right * scale
                val left = if (isFrontCamera) size.width - mappedRight else mappedLeft
                val right = if (isFrontCamera) size.width - mappedLeft else mappedRight
                val top = offsetY + detection.box.top * scale
                val bottom = offsetY + detection.box.bottom * scale

                drawScratch.boxRect.set(left, top, right, bottom)
                native.drawRoundRect(
                    drawScratch.boxRect,
                    cornerRadiusPx,
                    cornerRadiusPx,
                    drawScratch.outerPaint
                )
                native.drawRoundRect(
                    drawScratch.boxRect,
                    cornerRadiusPx,
                    cornerRadiusPx,
                    drawScratch.boxPaint
                )

                val label = "${detection.label} ${(detection.confidence * 100f).roundToInt()}%"
                val labelWidth = drawScratch.textPaint.measureText(label) + 2f * horizontalPadPx
                val labelTop = max(0f, top - labelHeight)
                val labelRight = min(size.width, left + labelWidth)
                drawScratch.labelRect.set(left, labelTop, labelRight, labelTop + labelHeight)
                native.drawRoundRect(
                    drawScratch.labelRect,
                    cornerRadiusPx,
                    cornerRadiusPx,
                    drawScratch.bgPaint
                )
                val baseline = labelTop + (labelHeight - textHeight) * 0.5f - fontMetrics.top
                native.drawText(label, left + horizontalPadPx, baseline, drawScratch.textPaint)
            }
        }
    }
}

private class OverlayDrawScratch(
    val outerPaint: Paint,
    val boxPaint: Paint,
    val bgPaint: Paint,
    val textPaint: Paint,
    val boxRect: RectF = RectF(),
    val labelRect: RectF = RectF(),
    val fontMetrics: Paint.FontMetrics = Paint.FontMetrics()
)

@Composable
private fun CameraTopHud(
    uiState: CameraUiState,
    readyForInput: Boolean,
    onOpenSettings: () -> Unit
) {
    val modelLabel = when {
        !uiState.modelReady || uiState.roadModeLoading -> stringResource(R.string.model_chip_loading)
        uiState.roadMode -> stringResource(R.string.model_chip_road)
        else -> stringResource(R.string.model_chip_objects)
    }
    val thermalLabel = when {
        uiState.thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE -> stringResource(R.string.thermal_hot)
        uiState.thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE -> stringResource(R.string.thermal_warm)
        else -> stringResource(R.string.thermal_normal)
    }
    val statusChipDesc = stringResource(
        R.string.camera_status_chip_description,
        modelLabel,
        uiState.performanceText,
        uiState.batteryPercent,
        thermalLabel
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 56.dp)
                    .animateContentSize()
                    .semantics { liveRegion = LiveRegionMode.Polite },
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 4.dp
            ) {
                Text(
                    text = uiState.statusMessage.ifBlank { stringResource(R.string.camera_starting) },
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                )
            }

            val settingsLabel = stringResource(R.string.open_settings)
            FloatingCircleIconButton(
                onClick = onOpenSettings,
                enabled = readyForInput,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(56.dp)
                    .semantics { contentDescription = settingsLabel }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null
                )
            }
        }

        val isCriticalPower = uiState.batteryPercent <= 5 ||
            uiState.thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
        val isWarmPower = uiState.batteryPercent < 15 ||
            uiState.thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        val chipBg by animateColorAsState(
            targetValue = when {
                isCriticalPower -> MaterialTheme.colorScheme.errorContainer
                isWarmPower -> MaterialTheme.colorScheme.tertiaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)
            },
            label = "hudStatusChipBg"
        )
        val chipFg by animateColorAsState(
            targetValue = when {
                isCriticalPower -> MaterialTheme.colorScheme.onErrorContainer
                isWarmPower -> MaterialTheme.colorScheme.onTertiaryContainer
                else -> MaterialTheme.colorScheme.onSurface
            },
            label = "hudStatusChipFg"
        )
        FloatingPillSurface(
            containerColor = chipBg,
            contentColor = chipFg,
            shadowElevation = 3.dp,
            modifier = Modifier
                .semantics(mergeDescendants = true) {
                    contentDescription = statusChipDesc
                    if (isCriticalPower || isWarmPower) {
                        liveRegion = LiveRegionMode.Polite
                    }
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "$modelLabel · ${uiState.performanceText}",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Rounded.BatteryChargingFull,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.battery_chip_value, uiState.batteryPercent),
                    style = MaterialTheme.typography.labelMedium
                )
                Icon(
                    imageVector = Icons.Rounded.Thermostat,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = thermalLabel,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CameraBottomControls(
    uiState: CameraUiState,
    onSelectObjectsMode: () -> Unit,
    onSelectRoadMode: () -> Unit,
    onTogglePause: () -> Unit
) {
    val extended = LocalDrishtiColors.current
    val reducedMotion = rememberReducedMotion()
    val readyForInput = uiState.startupComplete && uiState.modelReady
    val modeAnnouncement = when {
        !uiState.modelReady -> stringResource(R.string.startup_detection_loading)
        uiState.roadMode -> stringResource(R.string.road_mode_selected)
        else -> stringResource(R.string.object_mode_selected)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = ComponentShapes.ControlDockShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val objectsDesc = stringResource(
                when {
                    !uiState.modelReady -> R.string.object_mode_loading_description
                    uiState.roadMode -> R.string.select_object_mode
                    else -> R.string.object_mode_selected
                }
            )
            val roadDesc = stringResource(
                when {
                    !uiState.modelReady -> R.string.road_mode_loading_description
                    !uiState.roadAvailable && !uiState.roadMode -> R.string.road_mode_unavailable_description
                    uiState.roadMode -> R.string.road_mode_selected
                    else -> R.string.select_road_mode
                }
            )
            val modeGroupDesc = stringResource(R.string.detection_mode_group_description)

            val objectsIconScale = remember { Animatable(1f) }
            val roadIconScale = remember { Animatable(1f) }
            var modeAnimationArmed by remember { mutableStateOf(false) }

            LaunchedEffect(uiState.roadMode, reducedMotion) {
                if (!modeAnimationArmed) {
                    modeAnimationArmed = true
                    return@LaunchedEffect
                }
                if (reducedMotion) {
                    objectsIconScale.snapTo(1f)
                    roadIconScale.snapTo(1f)
                    return@LaunchedEffect
                }
                val activeScale = if (uiState.roadMode) roadIconScale else objectsIconScale
                activeScale.snapTo(1f)
                activeScale.animateTo(0.76f, animationSpec = tween(durationMillis = 85))
                activeScale.animateTo(
                    1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }

            // Metrolist Expressive connected ToggleButton group.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = "$modeGroupDesc: $modeAnnouncement"
                        liveRegion = LiveRegionMode.Polite
                    },
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                ToggleButton(
                    checked = !uiState.roadMode,
                    onCheckedChange = { onSelectObjectsMode() },
                    enabled = readyForInput,
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                    colors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        checkedContainerColor = extended.brandAccent,
                        checkedContentColor = extended.onBrandAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 56.dp)
                        .semantics { contentDescription = objectsDesc }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_objects),
                        contentDescription = null,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                scaleX = objectsIconScale.value
                                scaleY = objectsIconScale.value
                            }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (uiState.modelReady) R.string.mode_objects_short
                            else R.string.mode_objects_loading
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                ToggleButton(
                    checked = uiState.roadMode,
                    onCheckedChange = { onSelectRoadMode() },
                    enabled = readyForInput && (uiState.roadMode || uiState.roadAvailable),
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    colors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        checkedContainerColor = extended.roadHazard,
                        checkedContentColor = extended.onRoadHazard
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 56.dp)
                        .semantics { contentDescription = roadDesc }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_road),
                        contentDescription = null,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                scaleX = roadIconScale.value
                                scaleY = roadIconScale.value
                            }
                    )
                    Spacer(Modifier.width(8.dp))
                    val textRes = when {
                        !uiState.modelReady -> R.string.mode_road_loading
                        !uiState.roadAvailable && !uiState.roadMode -> R.string.mode_road_unavailable
                        else -> R.string.mode_road_short
                    }
                    Text(
                        text = stringResource(textRes),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Metrolist Expressive morphing primary control button (corner radius morphs with state/press).
            val pauseDesc = stringResource(
                if (uiState.detectionPaused) R.string.detection_paused_description
                else R.string.detection_running_description
            )
            val pauseInteraction = remember { MutableInteractionSource() }
            val pausePressed by pauseInteraction.collectIsPressedAsState()
            val pauseCorner = animateDpAsState(
                targetValue = when {
                    pausePressed -> 10.dp
                    uiState.detectionPaused -> 28.dp
                    else -> 16.dp
                },
                animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "pauseCorner"
            )
            val pauseShape = remember(pauseCorner) { AnimatedCornerShape(pauseCorner) }
            val pauseBg by animateColorAsState(
                targetValue = if (uiState.detectionPaused) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                label = "pauseBg"
            )
            val pauseFg by animateColorAsState(
                targetValue = if (uiState.detectionPaused) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                label = "pauseFg"
            )

            MorphingControlButton(
                onClick = onTogglePause,
                enabled = readyForInput,
                shape = pauseShape,
                interactionSource = pauseInteraction,
                containerColor = pauseBg,
                contentColor = pauseFg,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .semantics {
                        contentDescription = pauseDesc
                        stateDescription = pauseDesc
                    }
            ) {
                AnimatedContent(
                    targetState = uiState.detectionPaused,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
                    label = "pauseResumeContent"
                ) { paused ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(if (paused) R.string.resume else R.string.pause),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            if (uiState.lightStatusText.isNotBlank()) {
                Text(
                    text = uiState.lightStatusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private class AnimatedCornerShape(private val radius: State<Dp>) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline = RoundedCornerShape(radius.value).createOutline(size, layoutDirection, density)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Suppress("DEPRECATION")
@Composable
private fun MorphingControlButton(
    onClick: () -> Unit,
    shape: Shape,
    interactionSource: MutableInteractionSource,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val configuration = LocalRippleConfiguration.current
    val rippleAlpha = configuration?.rippleAlpha ?: RippleDefaults.RippleAlpha
    val effectiveContent = if (enabled) contentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val rippleColor = rememberUpdatedState(configuration?.color?.takeOrElse { effectiveContent } ?: effectiveContent)
    val indication = remember(rippleAlpha.pressedAlpha) {
        PlayerControlRipple(rippleColor, rippleAlpha.pressedAlpha)
    }
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            shapes = ButtonShapes(shape, shape),
            interactionSource = interactionSource,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = containerColor,
                contentColor = contentColor
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
            modifier = modifier
        ) {
            CompositionLocalProvider(LocalRippleConfiguration provides configuration) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .indication(interactionSource, ripple(focusRingShape = shape, enablePressIndication = false))
                        .then(if (configuration != null) Modifier.indication(interactionSource, indication) else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun PocketTouchLockOverlay(modifier: Modifier = Modifier) {
    val activeText = stringResource(R.string.pocket_touch_lock_active)
    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.56f))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        for (change in event.changes) change.consume()
                    }
                }
            }
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = ComponentShapes.DialogShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = activeText
            }
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = activeText,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StartupLoadingOverlay(
    modelReady: Boolean,
    modifier: Modifier = Modifier
) {
    val extended = LocalDrishtiColors.current
    val reducedMotion = rememberReducedMotion()
    val walkProgress: Float
    val beaconPulse: Float
    if (reducedMotion) {
        walkProgress = 0.50f
        beaconPulse = 0.35f
    } else {
        val transition = rememberInfiniteTransition(label = "startupWalk")
        val animatedWalk by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "walkProgress"
        )
        val animatedPulse by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "beaconPulse"
        )
        walkProgress = animatedWalk
        beaconPulse = animatedPulse
    }

    val groundColor = MaterialTheme.colorScheme.outlineVariant
    val figureColor = MaterialTheme.colorScheme.onSurface
    val backLimbColor = MaterialTheme.colorScheme.onSurfaceVariant
    val caneColor = MaterialTheme.colorScheme.primary
    val caneTipColor = extended.brandAccent
    val sonarCyan = extended.infoBlue
    val auraColor = MaterialTheme.colorScheme.primaryContainer
    val highlightGold = extended.highlightYellow
    val loadingAnnouncement = stringResource(
        if (modelReady) R.string.startup_camera_loading else R.string.startup_detection_loading
    )

    Surface(
        modifier = modifier.semantics {
            contentDescription = loadingAnnouncement
            liveRegion = LiveRegionMode.Polite
        },
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { hideFromAccessibility() }
            ) {
                val groundY = size.height * 0.58f
                val figureHeight = min(size.height * 0.25f, size.width * 0.54f)
                val figureScale = figureHeight / 66f
                val strokeMain = max(8.5.dp.toPx(), 3.6f * figureScale)
                val strokeCane = max(5.0.dp.toPx(), 2.1f * figureScale)

                val edgePad = figureHeight * 0.45f
                val centerX = -edgePad + (size.width + edgePad * 2f) * walkProgress
                val fade = when {
                    walkProgress < 0.12f -> walkProgress / 0.12f
                    walkProgress > 0.88f -> (1f - walkProgress) / 0.12f
                    else -> 1f
                }.coerceIn(0f, 1f)

                val stridePhase = walkProgress * 4f * (2f * PI.toFloat())
                val bob = kotlin.math.abs(sin(stridePhase)) * 3.5.dp.toPx()

                val thighLen = 15.5f * figureScale
                val shinLen = 15.5f * figureScale
                val torsoLen = 21.5f * figureScale
                val headRadius = 8.4f * figureScale
                val upperArmLen = 12f * figureScale
                val forearmLen = 11f * figureScale

                val hipY = groundY - (thighLen + shinLen) * 0.92f - bob
                val hip = Offset(centerX, hipY)
                val shoulder = Offset(centerX + 2.5f * figureScale, hipY - torsoLen)
                val headCenter = Offset(
                    shoulder.x + 1.5f * figureScale,
                    shoulder.y - 3f * figureScale - headRadius
                )
                val bodyMidY = hipY - torsoLen * 0.5f

                for (i in 0 until 7) {
                    val px = ((i * 0.17f + 0.08f) % 1f) * size.width
                    val basePy = groundY - figureHeight * (0.35f + (i % 4) * 0.26f)
                    val driftY = sin(walkProgress * 2f * PI.toFloat() + i * 1.3f) * 8.dp.toPx()
                    val twinkle = 0.25f + 0.35f * kotlin.math.abs(sin(walkProgress * 4f * PI.toFloat() + i))
                    drawCircle(
                        color = (if (i % 2 == 0) sonarCyan else highlightGold).copy(alpha = twinkle),
                        radius = (2.0f + (i % 2)).dp.toPx(),
                        center = Offset(px, basePy + driftY)
                    )
                }

                val breathScale = 1f + 0.06f * sin(stridePhase)
                drawCircle(
                    color = auraColor.copy(alpha = 0.34f * fade),
                    radius = figureHeight * 0.65f * breathScale,
                    center = Offset(centerX + 6f * figureScale, bodyMidY)
                )
                drawCircle(
                    color = sonarCyan.copy(alpha = 0.10f * fade),
                    radius = figureHeight * 0.92f * breathScale,
                    center = Offset(centerX + 6f * figureScale, bodyMidY)
                )

                drawLine(
                    color = groundColor.copy(alpha = 0.85f),
                    start = Offset(size.width * 0.08f, groundY),
                    end = Offset(size.width * 0.92f, groundY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val dashStep = 28.dp.toPx()
                val scrollOffset = (walkProgress * dashStep * 6f) % dashStep
                var dashX = size.width * 0.10f + (dashStep - scrollOffset)
                while (dashX < size.width * 0.90f) {
                    val edgeFade = min(
                        (dashX - size.width * 0.08f) / (size.width * 0.12f),
                        (size.width * 0.92f - dashX) / (size.width * 0.12f)
                    ).coerceIn(0f, 1f)
                    drawCircle(
                        color = sonarCyan.copy(alpha = 0.35f * edgeFade),
                        radius = 1.8.dp.toPx(),
                        center = Offset(dashX, groundY + 10.dp.toPx())
                    )
                    dashX += dashStep
                }

                val shadowWidth = (28f * figureScale) * (1f - bob / (14.dp.toPx())).coerceIn(0.7f, 1f)
                drawOval(
                    color = groundColor.copy(alpha = 0.45f * fade),
                    topLeft = Offset(centerX - shadowWidth * 0.5f, groundY - 2.dp.toPx()),
                    size = Size(shadowWidth, 4.dp.toPx())
                )

                fun drawLeg(phaseOffset: Float, color: Color) {
                    val thighAngle = sin(stridePhase + phaseOffset) * 0.46f
                    val kneeBend = max(0f, -cos(stridePhase + phaseOffset)) * 0.55f + 0.10f
                    val knee = Offset(
                        hip.x + sin(thighAngle) * thighLen,
                        hip.y + cos(thighAngle) * thighLen
                    )
                    val shinAngle = thighAngle - kneeBend
                    val foot = Offset(
                        knee.x + sin(shinAngle) * shinLen,
                        min(groundY, knee.y + cos(shinAngle) * shinLen)
                    )
                    drawLine(color, hip, knee, strokeWidth = strokeMain, cap = StrokeCap.Round)
                    drawLine(color, knee, foot, strokeWidth = strokeMain, cap = StrokeCap.Round)
                }

                val backArmAngle = -sin(stridePhase) * 0.40f
                val backElbow = Offset(
                    shoulder.x + sin(backArmAngle) * upperArmLen,
                    shoulder.y + cos(backArmAngle) * upperArmLen
                )
                val backHand = Offset(
                    backElbow.x + sin(backArmAngle + 0.25f) * forearmLen,
                    backElbow.y + cos(backArmAngle + 0.25f) * forearmLen
                )
                val backColor = backLimbColor.copy(alpha = 0.55f * fade)
                drawLine(backColor, shoulder, backElbow, strokeWidth = strokeMain * 0.88f, cap = StrokeCap.Round)
                drawLine(backColor, backElbow, backHand, strokeWidth = strokeMain * 0.88f, cap = StrokeCap.Round)

                drawLeg(PI.toFloat(), backColor)
                val mainColor = figureColor.copy(alpha = fade)
                drawLine(mainColor, hip, shoulder, strokeWidth = strokeMain, cap = StrokeCap.Round)
                drawCircle(color = mainColor, radius = headRadius, center = headCenter)
                drawCircle(
                    color = sonarCyan.copy(alpha = 0.90f * fade),
                    radius = 1.6.dp.toPx(),
                    center = Offset(headCenter.x + headRadius * 0.48f, headCenter.y - headRadius * 0.12f)
                )
                drawLeg(0f, mainColor)

                val caneSweep = sin(stridePhase) * 0.14f
                val frontElbow = Offset(
                    shoulder.x + 8f * figureScale,
                    shoulder.y + 9f * figureScale
                )
                val caneHand = Offset(
                    frontElbow.x + 8.5f * figureScale,
                    frontElbow.y + 3.5f * figureScale
                )
                drawLine(mainColor, shoulder, frontElbow, strokeWidth = strokeMain, cap = StrokeCap.Round)
                drawLine(mainColor, frontElbow, caneHand, strokeWidth = strokeMain, cap = StrokeCap.Round)

                val caneTipX = caneHand.x + (26f + caneSweep * 22f) * figureScale
                val caneTipY = groundY - max(0f, sin(stridePhase) * 2.5f * figureScale)
                val caneTip = Offset(caneTipX, caneTipY)

                val arcRadius1 = (10f + beaconPulse * 24f) * figureScale
                val arcAlpha1 = (1f - beaconPulse) * 0.45f * fade
                drawArc(
                    color = sonarCyan.copy(alpha = arcAlpha1),
                    startAngle = -52f,
                    sweepAngle = 56f,
                    useCenter = false,
                    topLeft = Offset(caneTipX - arcRadius1, groundY - arcRadius1),
                    size = Size(arcRadius1 * 2f, arcRadius1 * 2f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                val arcPhase2 = (beaconPulse + 0.5f) % 1f
                val arcRadius2 = (10f + arcPhase2 * 24f) * figureScale
                val arcAlpha2 = (1f - arcPhase2) * 0.35f * fade
                drawArc(
                    color = caneTipColor.copy(alpha = arcAlpha2),
                    startAngle = -52f,
                    sweepAngle = 56f,
                    useCenter = false,
                    topLeft = Offset(caneTipX - arcRadius2, groundY - arcRadius2),
                    size = Size(arcRadius2 * 2f, arcRadius2 * 2f),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )

                drawLine(
                    color = caneColor.copy(alpha = fade),
                    start = caneHand,
                    end = caneTip,
                    strokeWidth = strokeCane,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = caneTipColor.copy(alpha = fade),
                    radius = 5.5.dp.toPx(),
                    center = caneTip
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 48.dp)
                    .semantics { hideFromAccessibility() },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!reducedMotion) {
                    ContainedLoadingIndicator()
                }
                Text(
                    text = loadingAnnouncement,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Preview(name = "Startup Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Startup Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StartupLoadingOverlayPreview() {
    DrishtiTheme {
        StartupLoadingOverlay(
            modelReady = false,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GeminiResultSheetContent(
    state: GeminiSheetState,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = stringResource(R.string.gemini_sheet_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
        }

        when (state) {
            GeminiSheetState.Hidden -> Unit
            is GeminiSheetState.Loading -> {
                LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    ContainedLoadingIndicator(modifier = Modifier.size(36.dp))
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            is GeminiSheetState.Result -> {
                Card(
                    shape = ComponentShapes.CardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = if (state.isError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (state.isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(16.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.isError) {
                        OutlinedButton(
                            onClick = onRetry,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(stringResource(R.string.gemini_retry))
                        }
                    }
                    Button(
                        onClick = onClose,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(stringResource(R.string.close))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SetupInstructionsDialog(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val stepTitles = listOf(
        R.string.camera_setup_step_1,
        R.string.camera_setup_step_2,
        R.string.camera_setup_step_3
    )
    val stepImages = listOf(
        R.drawable.instruction_step_1,
        R.drawable.instruction_step_2,
        R.drawable.instruction_step_3
    )
    val stepImageDescs = listOf(
        R.string.camera_setup_image_1_description,
        R.string.camera_setup_image_2_description,
        R.string.camera_setup_image_3_description
    )
    val dotCurrentDescs = listOf(
        R.string.camera_setup_step_1_dot_current,
        R.string.camera_setup_step_2_dot_current,
        R.string.camera_setup_step_3_dot_current
    )
    val dotActionDescs = listOf(
        R.string.camera_setup_step_1_dot_action,
        R.string.camera_setup_step_2_dot_action,
        R.string.camera_setup_step_3_dot_action
    )

    DrishtiAnimatedDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        shape = ComponentShapes.DialogShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.camera_setup_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() }
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = stringResource(
                            R.string.camera_setup_step_indicator,
                            pagerState.currentPage + 1
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 220.dp, max = 300.dp)
            ) { page ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(stepImages[page]),
                        contentDescription = stringResource(stepImageDescs[page]),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 180.dp)
                    )
                    Text(
                        text = stringResource(stepTitles[page]),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp, max = 96.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    val isCurrent = pagerState.currentPage == index
                    val dotDesc = stringResource(
                        if (isCurrent) dotCurrentDescs[index] else dotActionDescs[index]
                    )
                    val dotWidth by animateDpAsState(
                        targetValue = if (isCurrent) 22.dp else 8.dp,
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        label = "setupDotWidth"
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClickLabel = dotDesc) {
                                scope.launch {
                                    if (reducedMotion) pagerState.scrollToPage(index)
                                    else pagerState.animateScrollToPage(index)
                                }
                            }
                            .semantics { contentDescription = dotDesc },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(if (reducedMotion) (if (isCurrent) 22.dp else 8.dp) else dotWidth)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCurrent) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        scope.launch {
                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                            if (reducedMotion) pagerState.scrollToPage(prev)
                            else pagerState.animateScrollToPage(prev)
                        }
                    },
                    enabled = pagerState.currentPage > 0,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(stringResource(R.string.previous_step))
                }

                val isLast = pagerState.currentPage == 2
                Button(
                    onClick = {
                        if (isLast) {
                            onDismiss()
                        } else {
                            scope.launch {
                                val next = (pagerState.currentPage + 1).coerceAtMost(2)
                                if (reducedMotion) pagerState.scrollToPage(next)
                                else pagerState.animateScrollToPage(next)
                            }
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text(
                        stringResource(
                            if (isLast) R.string.camera_setup_got_it else R.string.next_step
                        )
                    )
                }
            }
        }
    }
}

@Preview(name = "Camera Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Camera Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Camera Large Font", showBackground = true, fontScale = 2.0f)
@Composable
private fun CameraScreenPreview() {
    val sampleDetections = remember {
        MutableStateFlow(
            DetectionFrame(
                detections = listOf(
                    Detection(120f, 180f, 440f, 680f, 0, "person", 0.91f),
                    Detection(520f, 420f, 820f, 700f, 56, "chair", 0.76f)
                ),
                width = 1080,
                height = 1920
            )
        )
    }
    DrishtiTheme {
        CameraScreen(
            uiState = CameraUiState(
                statusMessage = "Object mode is on. Detecting the usual objects.",
                modelReady = true,
                roadAvailable = true,
                cameraBound = true,
                hasFlash = true,
                startupComplete = true,
                cameraPermissionGranted = true,
                performanceText = "18.4 FPS  |  34 ms",
                lightStatusText = "Light 62 / 255 · Dark ≤15",
                batteryPercent = 86
            ),
            detectionFrameFlow = sampleDetections,
            onPreviewSurfaceChanged = { _, _ -> },
            onPreviewStreamingChanged = {},
            onSelectObjectsMode = {},
            onSelectRoadMode = {},
            onTogglePause = {},
            onRequestSceneAnalysis = {},
            onDismissGeminiSheet = {},
            onOpenSetupInstructions = {},
            onDismissSetupInstructions = {},
            onOpenSettings = {},
            onGrantCameraPermission = {},
            onOpenAppSettings = {},
            onAcceptNotificationPermission = {},
            onDeclineNotificationPermission = {},
            onOpenVoiceDataSettings = {},
            onDismissOfflineVoiceDialog = {}
        )
    }
}
