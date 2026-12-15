# Drishti UX Audit & Design System

## 1. Audit Findings & Resolution Table

| Screen | Issue | Severity | Before -> After | Status |
|---|---|---|---|---|
| **Global / Motion** | Infinite startup & spring animations ignored Android's **Remove animations** accessibility setting | **High** | Added `rememberReducedMotion()` (`Motion.kt`) checking `ANIMATOR_DURATION_SCALE`; renders calm static pose & skips spring bounce when disabled | **Fixed** (needs device toggle check) |
| **Global / Responsiveness** | Tablet/foldable screens stretched cards full-width; portrait lock kept for pocket safety | **High** | Added `DrishtiResponsiveContainer` (`widthIn(max = 640.dp)`) across Settings, Known People, Haptic Test, Enrollment, and Camera permission/control overlays; kept `portrait` lock per approval | **Fixed** |
| **Camera (`SetupInstructionsDialog`)** | Fixed `232.dp` pager & `48.dp` text height clipped copy at 200% font scale; lacked readable step indicator | **High** | Replaced fixed heights with `heightIn(min/max)` + `verticalScroll`, added `Step X of 3` header badge, and kept `beyondViewportPageCount = 2` | **Fixed** (needs 200% font check on device) |
| **Camera (`CameraTopHud`)** | Disabled `AssistChip` could be skipped/announced as disabled by TalkBack; no visual warning for low battery/heat | **High** | Replaced with focusable semantic `Surface` (`mergeDescendants = true`), adding `tertiaryContainer`/`errorContainer` warning colors & `LiveRegionMode.Polite` | **Fixed** (needs TalkBack check) |
| **Camera (`DetectionOverlay`)** | Label text used fixed `16.dp` rather than font-scaled `sp` | **Med** | Updated to `16.sp.toPx().coerceIn(13.dp, 22.dp)` while preserving zero per-frame allocations | **Fixed** |
| **Camera (Permissions)** | Denied camera permission showed a single plain button with no App Settings shortcut for permanent denial | **Med** | Added centered `DrishtiEmptyStateCard` (`VideocamOff`) with `Allow camera` and `App settings` buttons | **Fixed** (needs device permission check) |
| **Camera / Content** | `CameraViewModel` hardcoded Gemini capturing/analyzing strings; `DrishtiService` emits English status strings | **Med** | Moved `CameraViewModel` strings to `strings.xml`; `DrishtiService` internal status strings remain English-prefixed for TTS `localize()` matching | **Partially Fixed** (`DrishtiService` deferred to preserve TTS matching) |
| **Settings** | `TopAppBar` lacked scroll separation; active radio items had no highlight tint; Help vs Battery dialogs had inconsistent buttons; brightness slider lacked min/max & reset | **Med** | Added `TopAppBarDefaults.pinnedScrollBehavior()`, selected radio pill highlight, unified `DrishtiTonalButton`/`DrishtiOutlinedButton` dialogs, `0`/`255` slider labels, `Reset (15)` button, and haptic ticks | **Fixed** |
| **Settings / Components** | Duplicated button colors, borders, spacing, and card styles across screens | **Med** | Extracted `DrishtiSpacing` (`Spacing.kt`) and reusable `DrishtiComponents.kt` (`DrishtiTopBar`, `DrishtiSectionCard`, `DrishtiTonalButton`, `DrishtiOutlinedButton`, `DrishtiEmptyStateCard`) | **Fixed** |
| **Known People** | Empty state was a single line; lacked `ImeAction.Done` submit, delete confirmation feedback, and consistent header back button | **Med** | Added `DrishtiEmptyStateCard`, keyboard `ImeAction.Done`, `"Removed <name>"` `Snackbar`, and `DrishtiTopBar` tonal back button | **Fixed** |
| **Face Enrollment** | Thin linear bar didn't clearly show the 3-pose sequence (`Front`, `Slight-left`, `Slight-right`); no haptic feedback per pose/sample | **Med** | Added `PoseStepperRow` (completed checkmarks + active highlight) and subtle `TextHandleMove` haptic feedback on sample/pose progress | **Fixed** (needs physical enrollment test) |
| **Haptic Test** | Missing active intensity/urgent-only summary, pattern feel descriptions, and highlight on the last-played button | **Low** | Added settings summary chip (`Intensity · Mode`), per-pattern feel subtitle, and `primaryContainer` + checkmark highlight on the active pattern | **Fixed** (needs physical device vibration test) |

---

## 2. Design System Reference

### Palette (`ui/theme/Color.kt`)
- **Light Scheme**:
  - Background: `#F1F5F9` (`LightBackground`)
  - Card Surface: `#FFFFFF` (`LightSurfaceContainerLow`), Subtle Surface: `#EFF5FA` (`LightSurfaceContainer`)
  - Primary: `#005C85` on `#FFFFFF` (`primaryContainer = #CDE9FA`, `onPrimaryContainer = #06283D`)
  - Secondary / Tonal Buttons: `#C5E6FA` (`secondaryContainer`), `#06283D` (`onSecondaryContainer`)
  - Outline / Hairline Border: `#BAC8D6` (`outlineVariant`), `#526375` (`outline`)
  - Error: `#B3261E` (`errorContainer = #FFDAD6`)
- **Dark Scheme**:
  - Background: `#091016` (`DarkBackground`)
  - Card Surface: `#15222E` (`DarkSurfaceContainerLow`), Subtle Surface: `#1A2A38` (`DarkSurfaceContainer`)
  - Primary: `#7CD4FF` on `#00344B` (`primaryContainer = #1C415A`, `onPrimaryContainer = #E0F4FF`)
  - Secondary / Tonal Buttons: `#1C415A` (`secondaryContainer`), `#E0F4FF` (`onSecondaryContainer`)
  - Outline / Hairline Border: `#2D4152` (`outlineVariant`), `#7D93A6` (`outline`)
  - Error: `#FF9A9A` (`errorContainer = #5D1D22`)
- **Semantic / Extended (`DrishtiExtendedColors`)**:
  - Objects Mode / Detection Box: `BrandCyan = #38BDF8` (`OnBrandCyan = #082F49`)
  - Road Mode / Pothole Box: `RoadIndigo = #3B4CCA` (`OnRoadIndigo = #FFFFFF`)
  - Optional Dynamic Color (Android 12+) controlled via `Settings -> Appearance -> Dynamic color`.

### Typography (`ui/theme/Type.kt`)
- Font Family: **Baloo 2** (`baloo2_regular.ttf`, `baloo2_bold.ttf`)
- Key Scale:
  - `headlineMedium`: 26sp Bold / 32sp line-height
  - `headlineSmall`: 22sp Bold / 28sp line-height
  - `titleLarge`: 20sp Bold / 26sp line-height
  - `titleMedium`: 18sp SemiBold / 24sp line-height
  - `titleSmall`: 15sp SemiBold / 20sp line-height (Section headings)
  - `bodyLarge`: 18sp Regular / 24sp line-height
  - `bodyMedium`: 16sp Regular / 22sp line-height
  - `bodySmall`: 14sp Regular / 20sp line-height
  - `labelLarge`: 17sp Bold / 22sp line-height
  - `labelMedium`: 14sp SemiBold / 18sp line-height

### Shapes & Spacing (`ui/theme/Shape.kt`, `ui/theme/Spacing.kt`)
- **Shapes**: `extraSmall = 8.dp`, `small = 12.dp`, `medium = 16.dp` (buttons), `large = 24.dp` (cards/sheets), `extraLarge = 28.dp`
- **8dp Grid (`LocalDrishtiSpacing`)**:
  - `xs = 4.dp`, `sm = 8.dp`, `md = 12.dp`, `lg = 16.dp`, `xl = 24.dp`, `xxl = 32.dp`
  - Accessibility & Layout: `minTouchTarget = 48.dp`, `buttonHeight = 56.dp`, `maxContentWidth = 640.dp`

### Reusable Components (`ui/components/DrishtiComponents.kt`)
- `DrishtiResponsiveContainer`: Centers screen content within `640.dp` on wide displays.
- `DrishtiTopBar`: Pinned-scroll `TopAppBar` with heading semantics and `48.dp` tonal navigation button.
- `DrishtiSectionHeading` & `DrishtiSectionCard`: Standardized section headers and rounded `surfaceContainerLow` cards.
- `DrishtiTonalButton` & `DrishtiOutlinedButton`: Full-width `56.dp` minimum-height buttons with `1.dp` `outlineVariant` borders and optional `highlighted` (`primaryContainer`) state.
- `DrishtiEmptyStateCard`: High-contrast empty/permission card with icon, heading, body, and optional action slot.

---

## 3. Manual Physical-Device Checks

1. **TalkBack Walkthrough**: Verify `CameraTopHud` status surface announcement, mode `SegmentedButton` live-region announcements, `Settings` radio/switch state descriptions, and `KnownPeople` delete button descriptions.
2. **200% Font Scale & Reduce Motion**: Enable Android `Font size = Largest` and `Remove animations` (`ANIMATOR_DURATION_SCALE = 0`), then verify `SetupInstructionsDialog`, `SettingsScreen`, `HapticTestScreen`, and `StartupLoadingOverlay`.
3. **Camera, Triple-Tap Gemini, & Pocket Lock**: Test live camera preview, Objects/Road switching, triple-tap Gemini `ModalBottomSheet`, proximity pocket touch lock, and denied-permission `App settings` shortcut.
4. **Face Enrollment & Haptics**: Verify 3-pose front-camera enrollment (`PoseStepperRow` + haptics per sample) and all 9 vibration patterns in `HapticTestScreen`.
