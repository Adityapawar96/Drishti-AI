package com.example.drishtijava.ui.navigation

import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.drishtijava.ui.camera.CameraScreen
import com.example.drishtijava.ui.camera.CameraViewModel
import com.example.drishtijava.ui.face.FaceEnrollmentScreen
import com.example.drishtijava.ui.face.FaceEnrollmentViewModel
import com.example.drishtijava.ui.face.KnownPeopleScreen
import com.example.drishtijava.ui.face.KnownPeopleViewModel
import com.example.drishtijava.ui.haptics.HapticTestScreen
import com.example.drishtijava.ui.haptics.HapticTestViewModel
import com.example.drishtijava.ui.settings.SettingsScreen
import com.example.drishtijava.ui.settings.SettingsViewModel
import com.example.drishtijava.ui.theme.rememberReducedMotion

object DrishtiRoutes {
    const val CAMERA = "camera"
    const val SETTINGS = "settings"
    const val KNOWN_PEOPLE = "known_people"
    const val HAPTIC_TEST = "haptic_test"
    const val FACE_ENROLLMENT_ARG = "personName"
    const val FACE_ENROLLMENT = "face_enrollment/{$FACE_ENROLLMENT_ARG}"

    fun faceEnrollment(personName: String): String =
        "face_enrollment/${Uri.encode(personName)}"
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DrishtiNavGraph(
    cameraViewModel: CameraViewModel,
    onRequestCameraPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenVoiceDataSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenVendorBackgroundSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    navController: NavHostController = rememberNavController()
) {
    val reducedMotion = rememberReducedMotion()
    val motionScheme = MaterialTheme.motionScheme
    val effectsSpec = motionScheme.fastEffectsSpec<Float>()
    val spatialSpec = motionScheme.fastSpatialSpec<Float>()

    NavHost(
        navController = navController,
        startDestination = DrishtiRoutes.CAMERA,
        enterTransition = {
            if (reducedMotion) EnterTransition.None
            else scaleIn(spatialSpec, initialScale = 0.94f) + fadeIn(effectsSpec)
        },
        exitTransition = {
            if (reducedMotion) ExitTransition.None
            else scaleOut(spatialSpec, targetScale = 0.96f) + fadeOut(effectsSpec)
        },
        popEnterTransition = {
            if (reducedMotion) EnterTransition.None
            else scaleIn(spatialSpec, initialScale = 0.96f) + fadeIn(effectsSpec)
        },
        popExitTransition = {
            if (reducedMotion) ExitTransition.None
            else scaleOut(spatialSpec, targetScale = 0.94f) + fadeOut(effectsSpec)
        }
    ) {
        composable(DrishtiRoutes.CAMERA) {
            val uiState by cameraViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                cameraViewModel.resumeFromSettings()
            }

            CameraScreen(
                uiState = uiState,
                detectionFrameFlow = cameraViewModel.detectionFrame,
                onPreviewSurfaceChanged = cameraViewModel::attachPreviewSurface,
                onPreviewStreamingChanged = cameraViewModel::onPreviewStreamingChanged,
                onSelectObjectsMode = cameraViewModel::selectObjectsMode,
                onSelectRoadMode = cameraViewModel::selectRoadMode,
                onTogglePause = cameraViewModel::togglePauseDetection,
                onRequestSceneAnalysis = cameraViewModel::requestSceneAnalysis,
                onDismissGeminiSheet = cameraViewModel::dismissGeminiSheet,
                onOpenSetupInstructions = cameraViewModel::openSetupInstructions,
                onDismissSetupInstructions = cameraViewModel::dismissSetupInstructions,
                onOpenSettings = {
                    cameraViewModel.suspendForSettings()
                    navController.navigate(DrishtiRoutes.SETTINGS)
                },
                onGrantCameraPermission = onRequestCameraPermission,
                onOpenAppSettings = onOpenAppSettings,
                onAcceptNotificationPermission = {
                    cameraViewModel.dismissNotificationPermissionDialog(markPrompted = false)
                    onRequestNotificationPermission()
                },
                onDeclineNotificationPermission = {
                    cameraViewModel.dismissNotificationPermissionDialog(markPrompted = true)
                },
                onOpenVoiceDataSettings = {
                    cameraViewModel.dismissOfflineVoiceDialog()
                    onOpenVoiceDataSettings()
                },
                onDismissOfflineVoiceDialog = cameraViewModel::dismissOfflineVoiceDialog
            )
        }

        composable(DrishtiRoutes.SETTINGS) {
            val settingsViewModel: SettingsViewModel = viewModel()
            val uiState by settingsViewModel.uiState.collectAsStateWithLifecycle()

            DisposableEffect(Unit) {
                onDispose {
                    settingsViewModel.commitCameraThreshold()
                }
            }

            SettingsScreen(
                uiState = uiState,
                onNavigateHome = {
                    navController.popBackStack(DrishtiRoutes.CAMERA, inclusive = false)
                },
                onThemeModeSelected = settingsViewModel::setThemeMode,
                onDynamicColorChanged = settingsViewModel::setDynamicColorEnabled,
                onSpeechLanguageSelected = settingsViewModel::setSpeechLanguage,
                onVoiceAlertsChanged = settingsViewModel::setVoiceAlertsEnabled,
                onHapticsChanged = settingsViewModel::setHapticsEnabled,
                onHapticsIntensitySelected = settingsViewModel::setHapticsIntensity,
                onUrgentOnlyChanged = settingsViewModel::setHapticsUrgentOnly,
                onAutoTorchChanged = settingsViewModel::setAutoTorchEnabled,
                onPocketTouchLockChanged = settingsViewModel::setPocketTouchLockEnabled,
                onThresholdPreviewChanged = settingsViewModel::updateCameraThresholdPreview,
                onThresholdChangeFinished = settingsViewModel::commitCameraThreshold,
                onResetThreshold = settingsViewModel::resetCameraThreshold,
                onOpenKnownPeople = { navController.navigate(DrishtiRoutes.KNOWN_PEOPLE) },
                onOpenTestHaptics = { navController.navigate(DrishtiRoutes.HAPTIC_TEST) },
                onShowHelp = settingsViewModel::showHelpDialog,
                onDismissHelp = settingsViewModel::dismissHelpDialog,
                onShowBackgroundGuidance = settingsViewModel::showBackgroundGuidanceDialog,
                onDismissBackgroundGuidance = settingsViewModel::dismissBackgroundGuidanceDialog,
                onOpenBatterySettings = onOpenBatterySettings,
                onOpenVendorBackgroundSettings = onOpenVendorBackgroundSettings
            )
        }

        composable(DrishtiRoutes.KNOWN_PEOPLE) {
            val knownPeopleViewModel: KnownPeopleViewModel = viewModel()
            val uiState by knownPeopleViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                knownPeopleViewModel.loadProfiles()
            }

            KnownPeopleScreen(
                uiState = uiState,
                removedProfileEvents = knownPeopleViewModel.removedProfileEvents,
                onBack = { navController.popBackStack() },
                onNameChanged = knownPeopleViewModel::onNameChanged,
                onAddPersonClicked = knownPeopleViewModel::requestAddPerson,
                onConfirmConsent = { personName ->
                    knownPeopleViewModel.dismissConsentDialog()
                    navController.navigate(DrishtiRoutes.faceEnrollment(personName))
                },
                onDismissConsent = knownPeopleViewModel::dismissConsentDialog,
                onRequestDelete = knownPeopleViewModel::requestDelete,
                onConfirmDelete = knownPeopleViewModel::confirmDelete,
                onDismissDelete = knownPeopleViewModel::dismissDeleteDialog
            )
        }

        composable(
            route = DrishtiRoutes.FACE_ENROLLMENT,
            arguments = listOf(navArgument(DrishtiRoutes.FACE_ENROLLMENT_ARG) { type = NavType.StringType })
        ) { backStackEntry ->
            val personName = Uri.decode(
                backStackEntry.arguments?.getString(DrishtiRoutes.FACE_ENROLLMENT_ARG).orEmpty()
            )
            val enrollmentViewModel: FaceEnrollmentViewModel = viewModel()
            val uiState by enrollmentViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(personName) {
                if (personName.isBlank()) {
                    navController.popBackStack()
                } else {
                    enrollmentViewModel.initialize(personName)
                }
            }

            LaunchedEffect(uiState.completed) {
                if (uiState.completed) {
                    navController.popBackStack(DrishtiRoutes.SETTINGS, inclusive = false)
                }
            }

            DisposableEffect(Unit) {
                onDispose { enrollmentViewModel.releaseCamera() }
            }

            FaceEnrollmentScreen(
                uiState = uiState,
                onStartFrontCamera = enrollmentViewModel::startFrontCamera,
                onCameraPermissionDenied = enrollmentViewModel::onCameraPermissionDenied,
                onCancel = {
                    enrollmentViewModel.releaseCamera()
                    navController.popBackStack()
                }
            )
        }

        composable(DrishtiRoutes.HAPTIC_TEST) {
            val hapticTestViewModel: HapticTestViewModel = viewModel()
            val uiState by hapticTestViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                hapticTestViewModel.reloadPreferences()
            }

            DisposableEffect(Unit) {
                onDispose { hapticTestViewModel.cancelVibration() }
            }

            HapticTestScreen(
                uiState = uiState,
                onPlayPattern = hapticTestViewModel::playPattern,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
