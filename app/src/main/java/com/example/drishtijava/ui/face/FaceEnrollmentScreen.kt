package com.example.drishtijava.ui.face

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Preview as CameraXPreview
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.drishtijava.R
import com.example.drishtijava.ui.components.DrishtiOutlinedButton
import com.example.drishtijava.ui.components.FloatingCircleIconButton
import com.example.drishtijava.ui.components.FloatingPillSurface
import com.example.drishtijava.ui.theme.BrandCyan
import com.example.drishtijava.ui.theme.ComponentShapes
import com.example.drishtijava.ui.theme.DrishtiTheme
import com.example.drishtijava.ui.theme.LocalDrishtiSpacing
import com.example.drishtijava.ui.theme.rememberReducedMotion
import kotlin.math.min

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FaceEnrollmentScreen(
    uiState: FaceEnrollmentUiState,
    onStartFrontCamera: (LifecycleOwner, CameraXPreview.SurfaceProvider, Int) -> Unit,
    onCameraPermissionDenied: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isInspection = LocalInspectionMode.current
    val haptics = LocalHapticFeedback.current
    val spacing = LocalDrishtiSpacing.current
    val reducedMotion = rememberReducedMotion()
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    LaunchedEffect(uiState.currentPose, uiState.currentPoseSamples) {
        if (uiState.scanning && (uiState.currentPose > 0 || uiState.currentPoseSamples > 0)) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val view = previewViewRef
        if (granted && view != null) {
            val rotation = view.display?.rotation ?: Surface.ROTATION_0
            onStartFrontCamera(lifecycleOwner, view.surfaceProvider, rotation)
        } else if (!granted) {
            onCameraPermissionDenied()
        }
    }

    val startCapture = {
        val view = previewViewRef
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED && view != null
        ) {
            val rotation = view.display?.rotation ?: Surface.ROTATION_0
            onStartFrontCamera(lifecycleOwner, view.surfaceProvider, rotation)
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (isInspection) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1D2920))
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        importantForAccessibility =
                            android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                        previewViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle oval face alignment guide.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { hideFromAccessibility() }
        ) {
            val guideWidth = min(size.width * 0.68f, 320.dp.toPx())
            val guideHeight = guideWidth * 1.28f
            val left = (size.width - guideWidth) * 0.5f
            val top = (size.height - guideHeight) * 0.45f
            drawOval(
                color = BrandCyan.copy(alpha = 0.85f),
                topLeft = Offset(left, top),
                size = Size(guideWidth, guideHeight),
                style = Stroke(width = 3.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = spacing.maxContentWidth),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FloatingPillSurface(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = spacing.buttonHeight),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = if (uiState.personName.isBlank()) {
                                stringResource(R.string.add_known_person_title)
                            } else {
                                stringResource(R.string.enrolling_person, uiState.personName)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                }

                val cancelDesc = stringResource(R.string.cancel_enrollment)
                FloatingCircleIconButton(
                    onClick = onCancel,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(spacing.buttonHeight)
                        .semantics { contentDescription = cancelDesc }
                ) {
                    Icon(imageVector = Icons.Rounded.Close, contentDescription = null)
                }
            }

            Surface(
                shape = ComponentShapes.ControlDockShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = spacing.maxContentWidth)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.md)
                ) {
                    if (uiState.scanning) {
                        PoseStepperRow(
                            currentPose = uiState.currentPose,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val totalSamples = (uiState.samplesPerPose * 3).coerceAtLeast(1)
                        val completedSamples =
                            uiState.currentPose * uiState.samplesPerPose + uiState.currentPoseSamples
                        val targetProgress = (completedSamples / totalSamples.toFloat()).coerceIn(0f, 1f)
                        val animatedProgress by animateFloatAsState(
                            targetValue = targetProgress,
                            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                            label = "enrollmentProgress"
                        )
                        LinearWavyProgressIndicator(
                            progress = { if (reducedMotion) targetProgress else animatedProgress },
                            waveSpeed = if (reducedMotion) 0.dp else 16.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text(
                        text = uiState.statusText,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )

                    Button(
                        onClick = startCapture,
                        enabled = uiState.modelReady && !uiState.scanning,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = spacing.buttonHeight)
                    ) {
                        Text(stringResource(R.string.start_guided_capture))
                    }

                    DrishtiOutlinedButton(onClick = onCancel) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun PoseStepperRow(
    currentPose: Int,
    modifier: Modifier = Modifier
) {
    val spacing = LocalDrishtiSpacing.current
    val labels = listOf(
        stringResource(R.string.pose_front),
        stringResource(R.string.pose_slight_left),
        stringResource(R.string.pose_slight_right)
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val completed = index < currentPose
            val active = index == currentPose
            val bg by animateColorAsState(
                targetValue = when {
                    completed -> MaterialTheme.colorScheme.primaryContainer
                    active -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainer
                },
                label = "poseStepBg"
            )
            val fg by animateColorAsState(
                targetValue = when {
                    completed -> MaterialTheme.colorScheme.onPrimaryContainer
                    active -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                label = "poseStepFg"
            )
            val pillShape = when (index) {
                0 -> RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 6.dp, bottomEnd = 6.dp)
                labels.lastIndex -> RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 20.dp, bottomEnd = 20.dp)
                else -> RoundedCornerShape(6.dp)
            }
            Surface(
                shape = pillShape,
                color = bg,
                contentColor = fg,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = spacing.sm, vertical = spacing.xs),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (completed) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = spacing.xs)
                                .size(14.dp)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active || completed) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Preview(name = "Enrollment Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Enrollment Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Enrollment Large Font", showBackground = true, fontScale = 2.0f)
@Composable
private fun FaceEnrollmentScreenPreview() {
    DrishtiTheme {
        FaceEnrollmentScreen(
            uiState = FaceEnrollmentUiState(
                personName = "Maya",
                modelReady = true,
                scanning = true,
                currentPose = 1,
                currentPoseSamples = 2,
                statusText = "Turn your head slightly to your left. Captured 2 of 3 samples for this pose."
            ),
            onStartFrontCamera = { _, _, _ -> },
            onCameraPermissionDenied = {},
            onCancel = {}
        )
    }
}
