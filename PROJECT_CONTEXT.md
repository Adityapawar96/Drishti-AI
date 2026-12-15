# Drishti AI — Project Context

**Project:** Drishti AI (Android application currently labeled `DrishtiJava`)  
**Package:** `com.example.drishtijava`  
**Purpose:** Assist blind and low-vision users with on-device visual detection and spoken or vibration alerts.

This document describes the current implementation in the repository. It distinguishes implemented features from limitations and does not claim that every feature has been field-validated on every device.

## 1. Project at a glance

| Area | Current implementation |
|---|---|
| Platform | Android, Java, XML layouts, Kotlin DSL Gradle |
| Minimum / target SDK | API 29 / API 36 |
| Camera | CameraX using the back camera |
| Object detector | YOLO26n LiteRT model, 640 × 640 input, 80 COCO classes |
| Pothole detector | Separate one-class LiteRT model |
| Face recognition | ML Kit Face Detection plus MobileFaceNet embeddings |
| Speech | Android TextToSpeech; English, Hindi, and Marathi alert text |
| Haptics | Android vibration patterns with priority, cooldowns, and intensity settings |
| Optional cloud feature | User-triggered single-image Gemini scene description |
| Camera runtime owner | Foreground `DrishtiService` |

The application uses CameraX, LiteRT, ML Kit Face Detection, AppCompat, Material Components, ConstraintLayout, and Android lifecycle libraries. The current build does not include Firebase or Room dependencies.

## 2. Runtime architecture

`MainActivity` requests permissions, displays the camera preview and controls, and connects the UI to `DrishtiService`. The service owns the foreground camera session, CameraX analysis, model lifecycle, face recognition, speech, haptics, optional Gemini requests, and auto torch.

CameraX analysis uses a single-thread executor and `STRATEGY_KEEP_ONLY_LATEST`, which discards stale frames instead of building an inference queue. `YoloDetector` prepares 640 × 640 input and uses a LiteRT GPU delegate when supported. If GPU delegate initialization fails, it falls back to CPU inference using four threads. Detection results update the preview overlay, FPS and processing-time readout, and alert pipeline.

Pausing detection leaves the preview active. Opening Settings suspends the camera; returning to detection resumes it. The service uses a foreground notification with session controls and includes battery and thermal safeguards that reduce inference frequency or stop detection at severe thresholds.

## 3. Detection modes and models

The app has two mutually exclusive detection modes:

- **Objects mode:** Uses `yolo26n.tflite` and `labels.txt` for the 80 COCO classes.
- **Road mode:** Uses `pothole.tflite` and `pothole_labels.txt` for pothole detection only.

The models do **not** run together. Switching modes resets alert tracking, and the pothole detector is loaded when Road mode is first selected. If its model is unavailable, Object mode remains usable.

The repository also contains `tools/prepare_pothole_dataset.py`, `tools/train_pothole_model.py`, `tools/evaluate_pothole_model.py`, and `tools/export_model.py`, plus training notes and requirements. These support dataset preparation, fine-tuning, evaluation, and export. Currency detection is not implemented.

## 4. Face recognition and known people

YOLO person detections provide person boxes and lightweight tracks. When saved profiles are available in Objects mode, the app samples frames for ML Kit face detection, aligns faces, and computes embeddings with the bundled MobileFaceNet model. Face embedding inference runs locally on the CPU.

Matching compares normalized embeddings using cosine similarity. The current match threshold is 0.68, with a 0.04 margin over the next-best profile. Identity must also win at least two of the latest three valid samples before the app announces a saved name. Person boxes are tracked across frames, and generic person alerts are delayed to give face matching time to resolve. Unknown people in the same continuous people-present period can be grouped into a count alert.

Enrollment uses a guided front-camera flow with multiple face poses. The app stores names and averaged face embeddings, not face photographs. Profiles are held in the app-private `face-profiles.enc` file, encrypted with AES-GCM using a key held by Android Keystore. Backup and device-transfer rules exclude this profile file.

This feature recognizes only people whom the user enrolled; it is not general-purpose identification of strangers. Recognition may fail when faces are small, turned away, occluded, or poorly lit.

## 5. Speech and alert arbitration

`ObjectAlertSpeaker` confirms detections across frames, applies confidence and cooldown rules, estimates left/center/right position from the detection box, and combines routine object alerts to reduce repeated speech. Box size is used as a rough proximity proxy; it is not a physical distance measurement.

`SpeechAlertArbiter` controls interruptions:

- Gemini scene narration preempts current speech and remains exclusive while it is spoken.
- Urgent hazard alerts can preempt routine speech.
- Confirmed known-person alerts can preempt routine object or generic-person speech.
- Routine objects and generic-person alerts wait instead of cutting off the current utterance.

Speech localization supports English, Hindi, and Marathi for object and pothole alerts, positions, person alerts, and alert wording. The UI remains in English. Hindi and Marathi speech require the corresponding offline voice to be installed in the phone’s Text-to-Speech engine. If a suitable offline voice is missing, the app provides setup guidance rather than silently substituting English. Saved names are spoken as entered.

## 6. Haptics

`HapticAlertManager` provides patterns for urgent obstacles, nearby obstacles, potholes, known people, Gemini start/completion/errors, and Object/Road mode changes. The speaker reuses its confirmed detections and alert classifications to trigger haptics. Priority and per-pattern cooldown rules limit overlapping or repetitive vibrations. Intensity can be set to low, medium, or high; an urgent-only option is also available. Devices without amplitude control receive timing-based patterns.

Settings includes a haptic enable switch and a test screen with buttons for the patterns.

## 7. Gemini scene analysis and network behavior

The user can triple-tap the live preview, or invoke its accessible action, to request a scene description. The app captures one frame, prepares a resized JPEG, and sends it to Gemini model `gemini-3.5-flash-lite`. The request runs off the camera-analysis thread. The app permits only one active scene request and does not continuously stream video.

The prompt asks for a short description of clearly visible objects and approximate positions, and obvious obstacles or road hazards. It instructs the model not to identify people, infer personal traits, or claim that a route is safe. Gemini remains an internet feature; detection, face matching, and ordinary voice alerts are designed to run on-device.

### Backend proxy & key handling

Gemini scene analysis calls a rate-limited HTTPS proxy endpoint (`BuildConfig.GEMINI_PROXY_URL`, read from ignored `local.properties`) implemented in `proxy/cloudflare-worker/`. Your Gemini API key stays strictly on the Cloudflare Worker server secret (`GEMINI_API_KEY`) and is never included in the app, `BuildConfig`, or built APKs.

## 8. Auto torch and pocket touch lock

Auto torch first looks for an ambient light sensor whose metadata indicates a rear/back placement. If a usable sensor is not found, the service samples camera-frame brightness at a sparse grid of pixels. The sensor threshold is currently 0.5 lux with a one-second darkness dwell. The camera-image fallback threshold is adjustable in Settings on a 0–255 scale; its default is 15.

When darkness is detected, the torch runs for up to 25 seconds, turns off, and checks again after one second. If the scene still appears dark, another cycle can start. The frame-brightness fallback adds some work to the camera analyzer while it is active; the sensor path does not use that image sampling fallback.

Pocket touch lock uses the proximity sensor to ignore touches on the camera screen while the sensor is covered. Detection can continue. The setting is unavailable if the device has no proximity sensor.

## 9. Interface and accessibility

The UI uses Material 3 DayNight themes with saved **System / Light / Dark** choices. It has a playful green visual style, Baloo 2 font assets with Latin and Devanagari support, accessible control descriptions, and a Home icon in Settings. The app screens are portrait-locked.

The camera screen includes three setup instructions: placing the phone in an upper pocket with the back camera forward, adjusting its angle with a small object, and triple-tapping the screen for Gemini scene analysis. The instructions use illustrations and accessible navigation controls.

Settings contains appearance and spoken-language choices, voice alerts, known people, auto torch and its camera-brightness threshold, pocket touch lock, haptic settings and tests, help, and background-operation guidance. TalkBack labels and focus behavior are included in the UI implementation; final accessibility quality still depends on manual testing across devices and font/display settings.

## 10. Privacy and data boundaries

- Object and pothole frames are processed locally for inference.
- Face photos are not saved or uploaded. Names and face embeddings are stored locally in the encrypted profile file.
- A camera image is sent to Gemini only after the user triggers scene analysis. The app does not send a continuous video stream.
- The app requests Internet access for Gemini. The current project has no Firebase or Room integration.
- Debug Gemini keys are embedded in the APK and must be treated as extractable secrets.

## 11. Important limitations and known risks

- The COCO model does not provide dedicated detection classes for many navigation hazards, including stairs, curbs, open manholes, poles, glass doors, and overhead obstacles.
- Road mode detects potholes only and is separate from Objects mode.
- Model accuracy and speed depend on lighting, distance, occlusion, camera placement, GPU/CPU support, heat, and phone power-management behavior.
- A previous device-specific log showed a native LiteRT GPU crash during inference and a `RejectedExecutionException` during face-recognition cleanup. The GPU fallback handles some initialization failures but does not guarantee recovery from every native inference crash. The affected-device scenario needs manual validation.
- The app provides assistive cues; it is not certified navigation equipment and does not guarantee that a path is safe.

## 12. Build and test status

The Gradle configuration uses Java 11, compile SDK 36.1, target SDK 36, and minimum SDK 29. The repository contains JVM tests for speech localization, haptic policy, service state, and face math, plus instrumentation tests for the detector harness and encrypted face-profile storage. The source tree contains 19 JVM `@Test` methods and 3 instrumentation `@Test` methods.

No tests or build were run while preparing this document. The last project context recorded a successful debug build, but that is not a fresh validation of the current workspace. Manual device checks remain important for camera behavior, offline voices, Torch/sensor behavior, TalkBack, performance, and device-specific crashes.

## 13. Short research-paper description

**Drishti AI is an Android assistive application designed to provide blind and low-vision users with real-time environmental cues. It uses on-device YOLO-based object detection and a separate pothole detector, with spoken and haptic alerts for objects, hazards, and user-enrolled people. Face profiles are represented by locally generated embeddings stored in encrypted app-private storage. The application also includes an adjustable auto torch, pocket touch lock, and multilingual speech options. An optional user-triggered Gemini feature sends a single camera image to a cloud model for scene description. Current limitations include device-dependent inference performance, separate object and pothole modes, dependence on installed offline Text-to-Speech voices, and the absence of dedicated models for many navigation hazards.**

## Key implementation files

- `app/src/main/java/com/example/drishtijava/DrishtiService.java` — camera service, detector flow, power policy, torch, and scene requests.
- `app/src/main/java/com/example/drishtijava/YoloDetector.java` — LiteRT model loading, preprocessing, inference, and output parsing.
- `app/src/main/java/com/example/drishtijava/ObjectAlertSpeaker.java` — detection confirmation, speech, haptics, and alert grouping.
- `app/src/main/java/com/example/drishtijava/SpeechAlertArbiter.java` — speech interruption policy.
- `app/src/main/java/com/example/drishtijava/GeminiSceneAnalyzer.java` — user-triggered still-image request to Gemini.
- `app/src/main/java/com/example/drishtijava/face/FaceRecognitionManager.java` — local face detection, matching, and person alerts.
- `app/src/main/java/com/example/drishtijava/face/FaceProfileStore.java` — encrypted local profile persistence.
- `app/src/main/java/com/example/drishtijava/SettingsActivity.java` — user preferences and settings navigation.
- `app/src/main/res/layout/` — camera, settings, known-people, enrollment, haptic-test, and setup-instruction layouts.
- `tools/` — pothole dataset preparation, training, evaluation, export scripts, and usage notes.
