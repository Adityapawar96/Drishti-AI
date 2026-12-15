# Firebase AI Logic + App Check Migration Notes

## 1. Summary of Changes

Replaced the direct Gemini REST client and embedded `local.properties` / `BuildConfig.GEMINI_API_KEY` secret handling with **Firebase AI Logic** (`com.google.firebase:firebase-ai`) and **Firebase App Check** (`firebase-appcheck-playintegrity` + debug-only `firebase-appcheck-debug`). No Gemini API key exists anywhere in the source code, `BuildConfig`, `local.properties`, or built APKs.

### Files Changed
- [gradle/libs.versions.toml](gradle/libs.versions.toml): Added `google-services` (`4.4.4`) Gradle plugin and Firebase BoM (`35.3.0`) dependencies (`firebase-bom`, `firebase-ai`, `firebase-appcheck-playintegrity`, `firebase-appcheck-debug`).
- [build.gradle.kts](build.gradle.kts): Registered `com.google.gms.google-services` (`apply false`).
- [app/build.gradle.kts](app/build.gradle.kts): Applied `com.google.gms.google-services`; added `firebase-bom`, `firebase-ai`, `firebase-appcheck-playintegrity`, and `debugImplementation(libs.firebase.appcheck.debug)`; removed `local.properties` `geminiApiKey` parsing and all `BuildConfig.GEMINI_API_KEY` fields.
- [app/google-services.json](app/google-services.json): Placed downloaded Firebase Android configuration for `com.example.drishtijava` (renamed from `google-services (2).json`).
- [DrishtiApplication.kt](app/src/main/java/com/example/drishtijava/DrishtiApplication.kt): Initializes `FirebaseApp` and installs `FirebaseAppCheck` before any activity or service call — `DebugAppCheckProviderFactory` in `BuildConfig.DEBUG` (via reflection so `firebase-appcheck-debug` stays `debugImplementation` only) and `PlayIntegrityAppCheckProviderFactory` in release builds, plus a debug Logcat hint.
- [GeminiSceneAnalyzer.kt](app/src/main/java/com/example/drishtijava/GeminiSceneAnalyzer.kt): Replaced the `HttpURLConnection` REST client and `rawApiKey` parameter with `Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel("gemini-3.5-flash-lite", ...)` using `ThinkingLevel.MINIMAL`, `temperature = 0.2f`, `maxOutputTokens = 120`, `systemInstruction`, and `RequestOptions(timeoutInMillis = 25_000L)`. Preserved `RgbaFrame.toBitmap(1024)`, JPEG compression (quality `80`), immediate bitmap recycling, coroutine cancellation, connectivity check, and structured user-friendly error mapping (network, App Check / unauthenticated, quota, safety block, timeout, empty response).
- [DrishtiService.kt](app/src/main/java/com/example/drishtijava/DrishtiService.kt): Updated `GeminiSceneAnalyzer(applicationContext)` instantiation, removed `BuildConfig.GEMINI_API_KEY` checks, added a 3-second cooldown (`SCENE_ANALYSIS_COOLDOWN_MS`) alongside the in-flight lock, speaks `"Analyzing the scene."` via `ObjectAlertSpeaker.speakOperationalStatus(...)`, and speaks error messages via `ObjectAlertSpeaker.speakSceneSummary(...)`.
- [local.properties](local.properties): Removed the `geminiApiKey` property.
- [.gitignore](.gitignore): Added local keystore patterns (`*.jks`, `*.keystore`, `*.p12`, `*.pepk`) and a commented `# /app/google-services.json` option.
- [README.md](README.md), [PROJECT_CONTEXT.md](PROJECT_CONTEXT.md), [MIGRATION_NOTES.md](MIGRATION_NOTES.md): Updated documentation for Firebase AI Logic + App Check.

---

## 2. Manual Firebase & Cloud Console Checklist

1. **Firebase project & Android app registration** *(verify both debug & release fingerprints)*
   - Open Firebase Console → **Project Settings** → **Your apps** (`com.example.drishtijava`).
   - Confirm your **debug** SHA-1 and **SHA-256** fingerprints (from `.\gradlew.bat signingReport`) are added.
   - Before distributing release builds, also add your **release keystore** SHA-1 and SHA-256 fingerprints.
2. **`app/google-services.json`** *(done)*
   - Verified `app/google-services.json` is present and configured for `com.example.drishtijava`. If you add new SHA fingerprints later, re-download `google-services.json` into `app/`.
3. **Firebase AI Logic, App Check, quotas, and budget alert**
   - In Firebase Console → **AI Logic**: confirm **Gemini Developer API** backend is enabled.
   - In Firebase Console → **App Check → Apps**: confirm **Play Integrity** is registered for `com.example.drishtijava`.
   - Set **per-user / per-minute rate limits** in Firebase AI Logic / Google Cloud Quotas, and configure a **Billing budget alert** in Google Cloud Console if billing is enabled.
4. **Rotate/delete the old Gemini API key (REQUIRED)**
   - **Important:** Even after removing the old key from source code and `local.properties`, any earlier `app-debug.apk` or previous git commit still contains that old key.
   - Open Google AI Studio API Keys (`https://aistudio.google.com/apikey`) or Google Cloud Console → **APIs & Services → Credentials** and **delete/revoke** the old key. *(Do not rewrite git history unless intentionally scrubbing a public repo; key rotation is what neutralizes exposure.)*

---

## 3. Registering Your App Check Debug Token (Required Since Enforcement Is On)

Because your project's Firebase AI Logic App Check is already **Enforced**, debug builds will fail verification until your phone's debug token is allowlisted:

1. Run the updated debug app on your USB-connected phone (already installed) and filter Logcat for `DebugAppCheckProvider`:
   ```powershell
   C:\Users\ADITYA\AppData\Local\Android\Sdk\platform-tools\adb.exe logcat -s DebugAppCheckProvider
   ```
2. Copy the printed UUID secret token from the line `Enter this debug secret into the allow list in the Firebase Console for your project: ...`.
3. In Firebase Console → **Build → App Check → Apps**, click **`⋮`** next to your Android app → **Manage debug tokens** → **Add debug token**, paste the UUID, name the device, and save.

---

## 4. App Check Enforcement Status

- Your Firebase Console currently shows App Check **Registered (Enforced)**.
- **Temporary toggle if needed:** In Firebase Console → **App Check → APIs → Firebase AI Logic**, you can click **Unenforce** if you ever need to isolate network/model behavior from App Check during testing, then click **Enforce** again once verified.

---

## 5. Verification & Device Test Checklist

### Automated / Build Checks (Completed After Final Code Edits)
- `.\gradlew.bat assembleDebug testDebugUnitTest --offline --no-daemon`: **PASSED** (0 errors, 0 Kotlin warnings)
- `.\gradlew.bat installDebug assembleRelease -x lintVitalAnalyzeRelease -x lintVitalReportRelease -x lintVitalRelease --offline --no-daemon`: **PASSED** (installed `app-debug.apk` on `M2101K6P - 12`, release APK built cleanly; release vital lint tasks excluded because `material-icons-extended-desktop:1.7.8` is absent from the offline cache)
- `.\gradlew.bat assembleDebugAndroidTest --offline --no-daemon`: **PASSED**
- Repo scan for `AIza|GEMINI_API_KEY|geminiApiKey|x-goog-api-key|generativelanguage.googleapis.com`: only non-secret Firebase client config [app/google-services.json](app/google-services.json#L18) matched (`AIza`); zero `GEMINI_API_KEY` fields found in debug, release, or androidTest `BuildConfig.java`; merged manifests show `DrishtiApplication`.

### Physical Device Test Checklist (Manual Verification Needed)
1. [ ] **Debug build with debug App Check token registered:** Triple-tap camera preview -> Gemini speaks `"Analyzing the scene."` and returns & speaks scene description.
2. [ ] **Airplane mode / offline:** Triple-tap -> speaks `"No internet connection. Check Wi-Fi or mobile data and try again."` without crashing.
3. [ ] **Rapid repeated triggers:** Triple-tap twice in a row -> second request is ignored with `"Scene analysis is already in progress. Please wait."` or `"Please wait a moment before asking Gemini again."`; only 1 network request is sent.
4. [ ] **Release build from Play testing track (Internal/Closed Testing):** Play Integrity attestation passes and scene description succeeds with App Check enforced.
5. [ ] **Tampered / plain sideloaded unsigned or unregistered build / plain curl:** Rejected by Firebase App Check once enforcement is active (`"App verification failed..."`).
