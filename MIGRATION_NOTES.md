# Drishti Migration Notes (Java + XML Views -> Kotlin + Jetpack Compose)

## 1. Summary of What Was Converted

### Build & Dependencies
- **AGP & Kotlin**: Kept AGP `9.2.1` (built-in Kotlin `2.2.10`) and added the `org.jetbrains.kotlin.plugin.compose` compiler plugin in `gradle/libs.versions.toml`, `build.gradle.kts`, and `app/build.gradle.kts`.
- **Compose & Lifecycle**: Added Compose BOM (`2025.12.01`), `material3`, `ui`, `ui-graphics`, `ui-tooling-preview`, `material-icons-extended`, `activity-compose`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose`, `navigation-compose`, and `kotlinx-coroutines-android`.
- **Removed**: `androidx.constraintlayout` and legacy XML layouts, color state lists, and View-only drawable shapes.
- **Preserved**: CameraX `1.6.2`, LiteRT `1.4.2` (CPU/GPU), ML Kit Face Detection `16.1.7`, and all TFLite/license assets. Gemini scene analysis was subsequently moved from `local.properties` API keys to a rate-limited Cloudflare Worker proxy (`proxy/cloudflare-worker/`), keeping all secrets off the APK.

### Non-UI Pipeline Converted to Kotlin
- **Core & Settings**: `AppSettings.kt`, `AppTheme.kt`, `Detection.kt`, `SpeechLanguage.kt`, `SpeechLocalizer.kt`, `SpeechAlertArbiter.kt`, `HapticPattern.kt`, `HapticAlertPolicy.kt`, `DrishtiServiceState.kt`. Existing `SharedPreferences` (`camera_preferences`) keys were preserved with zero migration loss, adding `dynamic_color_enabled` for optional Material You colors.
- **Face Recognition (`face/`)**: `FaceProfile.kt`, `FaceMath.kt`, `IdentityConsensus.kt`, `PersonAppearanceTracker.kt`, `CameraBitmapUtils.kt`, `FaceAligner.kt`, `FaceEmbedder.kt`, `FaceProfileStore.kt` (identical AES-GCM + Android Keystore `drishti_face_profiles_v1` format and `face-profiles.enc` file), and `FaceRecognitionManager.kt` (coroutines instead of `Handler`/uncanceled executor callbacks).
- **Detection, Alerts & Gemini**: `YoloDetector.kt` (identical 640x640 preprocessing, tensor validation, thresholds, NMS, GPU delegate + CPU fallback), `HapticAlertManager.kt`, `ObjectAlertSpeaker.kt`, `GeminiSceneAnalyzer.kt` (coroutines + `SceneAnalysisResult` sealed interface, identical `gemini-3.5-flash-lite` endpoint, prompt, and 1024px JPEG payload).
- **Foreground Service & App**: `DrishtiApplication.kt` and `DrishtiService.kt` (exposing `StateFlow<DrishtiServiceSnapshot>`, `StateFlow<DetectionFrame>`, `StateFlow<Preview?>`, `SharedFlow<SceneEvent>`, and `SharedFlow<SpeechLanguage>`, plus `toggleTorch()` alongside existing auto-torch and battery/thermal safeguards).

### Jetpack Compose UI & Material 3
- **Theme (`ui/theme/`)**: Mapped Drishti's Playful Green (light) and Forest Dark (dark) palettes to WCAG AA+ Material 3 `ColorScheme`s, bundled `Baloo 2` typography (`Type.kt`), rounded `Shapes` (`Shape.kt`), and optional Android 12+ dynamic color (`ThemePreferencesStore.kt`).
- **Single-Activity Navigation (`MainActivity.kt`, `ui/navigation/DrishtiNavGraph.kt`)**: Edge-to-edge `MainActivity : ComponentActivity` with `NavHost` routes:
  - `Camera` (`CameraScreen.kt`, `CameraViewModel.kt`)
  - `Settings` (`SettingsScreen.kt`, `SettingsViewModel.kt`)
  - `KnownPeople` (`KnownPeopleScreen.kt`, `KnownPeopleViewModel.kt`)
  - `FaceEnrollment/{personName}` (`FaceEnrollmentScreen.kt`, `FaceEnrollmentViewModel.kt`)
  - `HapticTest` (`HapticTestScreen.kt`, `HapticTestViewModel.kt`)
- **Legacy Files Removed**: `MainActivity.java`, `SettingsActivity.java`, `HapticTestActivity.java`, `KnownPeopleActivity.java`, `FaceEnrollmentActivity.java`, `OverlayView.java`, `StartupLoadingAnimationView.java`, all `res/layout/*.xml`, all `res/color/*.xml`, unused View widget styles in `themes.xml`, and 19 unreferenced View drawables.

---

## 2. New Architecture Diagram

```text
+-------------------------------------------------------------------+
|                   MainActivity : ComponentActivity                |
|  - Edge-to-edge + ThemePreferencesStore (System/Light/Dark/Dyn)   |
|  - Binds/unbinds DrishtiService; runtime permission launchers     |
+---------------------------------+---------------------------------+
                                  |
                                  v
+-------------------------------------------------------------------+
|               DrishtiNavGraph (Navigation Compose)                |
|  Camera <-> Settings <-> KnownPeople -> FaceEnrollment -> Settings|
|                    \---> HapticTest                               |
+--------+-----------------+---------------+---------------+--------+
         |                 |               |               |
         v                 v               v               v
  CameraViewModel   SettingsViewModel  KnownPeopleVM  FaceEnrollmentVM
  (StateFlow)       (StateFlow)        (StateFlow)    (Front CameraX +
         |                 |               |           ML Kit + Embedder)
         |                 v               v
         |         SharedPreferences   FaceProfileStore
         |         ("camera_preferences") ("face-profiles.enc", AES-GCM)
         v
+-------------------------------------------------------------------+
|             DrishtiService : LifecycleService (Camera)            |
|  - Owns back-camera CameraX Preview + ImageAnalysis (single thread|
|    executor, STRATEGY_KEEP_ONLY_LATEST)                           |
|  - YoloDetector (yolo26n.tflite / pothole.tflite)                 |
|  - FaceRecognitionManager (ML Kit + MobileFaceNet)                |
|  - ObjectAlertSpeaker (TTS) + HapticAlertManager                  |
|  - GeminiSceneAnalyzer (on-demand still frame)                    |
|  - Auto-torch (rear lux / frame luminance) + manual toggle        |
|  - Battery & thermal safeguards + foreground notification         |
+-------------------------------------------------------------------+
```

---

## 3. Items Requiring Manual Testing on a Physical Device

1. **CameraX Preview & Overlay Alignment**: Verify `DetectionOverlay` bounding boxes align accurately with `PreviewView` (`FILL_CENTER`) across portrait, 16:9/4:3 sensor aspect ratios, and both Objects (`yolo26n.tflite`) and Road (`pothole.tflite`) modes.
2. **LiteRT GPU Delegate & Fallback**: Verify GPU inference and automatic CPU fallback on target devices (especially devices previously affected by native LiteRT GPU driver crashes).
3. **Foreground Background Detection**: Lock the screen / put the phone in a pocket and verify `DrishtiService` continues detection, spoken alerts, haptics, and notification controls (`Switch mode`, `Stop`).
4. **Pocket Touch Lock & Auto Torch**: Cover the proximity sensor to verify `PocketTouchLockOverlay` blocks all touches and announces via TalkBack; test dark scenes for both rear ambient light sensor and 16px frame-luminance fallback + manual torch override.
5. **Known People Enrollment & Encrypted Persistence**: Enroll a person with the 3-pose front-camera flow (`FaceEnrollmentScreen`), confirm recognition in Objects mode, and verify existing `face-profiles.enc` files from the Java app still decrypt seamlessly.
6. **TalkBack, Font Scale (200%), & Contrast**: Walk through every screen with TalkBack enabled and system font size set to 200%, verifying `LiveRegionMode.Polite` announcements, `Switch`/`SegmentedButton` state descriptions, and triple-tap / TalkBack single-tap Gemini `ModalBottomSheet` narration.
7. **Offline Hindi & Marathi TTS**: Test English, Hindi, and Marathi voice alerts with offline TTS voices installed (and verify missing-voice dialog opens Android TTS data settings).
8. **Battery & Thermal Safeguards**: Confirm throttling (<15% battery or `THERMAL_STATUS_MODERATE`) and safety shutdown (<=5% or `THERMAL_STATUS_SEVERE`) on physical hardware.
