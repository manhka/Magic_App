# Hand Magic: Control AR Clone Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a complete native Android (Kotlin + Jetpack Compose) clone of **Hand Magic: Control AR** featuring real-time on-device MediaPipe hand tracking, geometric gesture/jutsu sequence recognition, 11 GPU-composited Canvas VFX effects across 4 categories, synchronized MP4 video recording via CameraX `OverlayEffect`, and local Gallery/Collection playback & sharing.

**Architecture:** Single-Activity Jetpack Compose app structured on the UDF layered architecture (`ui` -> `domain` -> `data` + `ar` engine). MediaPipe `HandLandmarker` processes CameraX `ImageAnalysis` frames asynchronously into an immutable `HandTrackingFrame` published to an `AtomicReference`, while CameraX `OverlayEffect(PREVIEW or VIDEO_CAPTURE)` reads that latest frame at display refresh rate, advances a zero-allocation `ParticlePool` + `VfxEngine`, and draws directly onto the shared camera surface so live preview and recorded MP4 output match frame-for-frame.

**Tech Stack:** Kotlin 2.2.10, AGP 9.4.1, Jetpack Compose (BOM 2026.02.01), Material 3, Navigation Compose 2.9.x (`@Serializable` routes), Kotlinx Serialization, CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-video`, `camera-view`, `camera-effects`), MediaPipe Tasks Vision (`tasks-vision`), Media3 ExoPlayer (`media3-exoplayer`, `media3-ui`), JUnit 4 + Kotlinx Coroutines Test.

**Spec:** [2026-12-25-hand-magic-control-ar-clone-spec.md](../specs/2026-12-25-hand-magic-control-ar-clone-spec.md)

## Global Constraints

- `namespace = "com.example.handtrackingmagiceffect"`, `minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`, `JavaVersion.VERSION_11`.
- Jetpack Compose only for all app screens (no XML screen layouts; only `AndroidView` wrapping CameraX `PreviewView` and Media3 `PlayerView`).
- State flows down (`StateFlow` collected with `collectAsStateWithLifecycle()`), events flow up; no business logic or `GlobalScope` inside `@Composable`.
- 100% on-device hand tracking using bundled `app/src/main/assets/hand_landmarker.task`; zero network calls at runtime, zero ads.
- Every task ends with green `./gradlew :app:testDebugUnitTest` (and `:app:assembleDebug` where Android/UI code is added).

## Review Focus

1. **Front camera horizontal mirroring vs MediaPipe coordinates:** Front camera previews are mirrored on X while `ImageAnalysis` frames are unmirrored; failing to invert `x = 1f - x` for `LENS_FACING_FRONT` makes fireballs and finger characters move opposite the user's hand. (Pinned by `HandCoordinateMapperTest` in Task 3.)
2. **Audio permission denied when starting recording:** A user granting `CAMERA` but denying `RECORD_AUDIO` must still be able to enter Camera AR and record silent MP4 video without crashing `PendingRecording.withAudioEnabled()`. (Pinned by `CameraArViewModelTest` in Task 8 and safe guard in Task 5.)
3. **Rapid gesture flicker & temporary tracking drops:** MediaPipe can drop a hand for 1–2 frames or misclassify during finger transition; sequence steps must require 350ms sustained hold and tolerate brief `<250ms` tracking gaps without resetting progress. (Pinned by `GestureSequenceEngineTest` in Task 3.)
4. **Particle allocation & unbounded memory growth during long recordings:** Long recordings (60s+) must never exceed fixed pool capacity (`MAX_PARTICLES = 600`) or produce `NaN`/infinite coordinates when `deltaSeconds == 0f` or spikes after pause. (Pinned by `ParticlePoolTest` in Task 4.)
5. **Corrupt/0-byte recording files & missing MediaStore permissions on API 24–28 vs 29+:** Aborted recordings can leave 0-byte `.mp4` files that break Collection thumbnails; `VideoRepository` must filter/clean 0-byte files and export via `MediaStore` cleanly across API 24–37. (Pinned by `VideoRepositoryTest` in Task 6.)

---

## File Structure Map

```text
app/src/main/
  assets/
    hand_landmarker.task                         # Official MediaPipe 2-hand landmark model
  res/xml/
    file_paths.xml                               # FileProvider paths for sharing recorded MP4s
  java/com/example/handtrackingmagiceffect/
    HandMagicApplication.kt                      # Holds lightweight AppContainer DI
    MainActivity.kt                              # Single Activity hosting AppNavHost
    di/
      AppContainer.kt                            # Wires repositories, catalog, dispatchers
    domain/model/
      EffectCategory.kt                          # ALL, ANIME, FILTER, FINGER, MAGIC
      GestureType.kt                             # OPEN_PALM, CLOSED_FIST, INDEX_POINT, PEACE_VICTORY, ROCK_HORNS, PINCH, TWO_HAND_CLASP, NONE
      MagicEffect.kt                             # Effect metadata + GestureStep list + VfxType
      HandLandmarkPoint.kt                       # Pure Kotlin (x, y, z) + HandData + HandTrackingFrame
      RecordedVideo.kt                           # id, filePath, displayName, durationMs, createdAtMs, effectId
      AppSettings.kt                             # VideoQuality, CameraLens, showSkeleton, soundEnabled
    domain/catalog/
      EffectCatalog.kt                           # 11 effects + filter/lookup helpers
    domain/gesture/
      HandCoordinateMapper.kt                    # Pure normalized -> canvas & front-mirror projection
      HandGestureClassifier.kt                   # Pure 21-landmark geometric gesture classifier
      GestureSequenceEngine.kt                   # Dwell-debounced multi-step sequence state machine
    ar/vfx/
      Particle.kt                                # Mutable pooled particle struct
      ParticlePool.kt                            # Fixed-capacity zero-allocation particle pool
      LandmarkSmoother.kt                        # Exponential smoothing for jitter-free fingertip/palm tracking
      VfxRenderer.kt                             # Interface render(canvas, width, height, frame, state, dt)
      AnimeVfxRenderer.kt                        # Rasenshuriken & Chidori, Amaterasu & Sharingan, Gojo Hollow Purple, Rasengan Shuriken
      MagicVfxRenderer.kt                        # Fireball, Lightning Surge, Mystic Portal
      FingerVfxRenderer.kt                       # Finger Heroes, Elemental Finger Orbs
      FilterVfxRenderer.kt                       # Neon Light Trails, Starlight Aura
      SkeletonDebugRenderer.kt                   # 21-point hand wireframe overlay
      VfxEngine.kt                               # Orchestrates active effect renderer + sequence state + debug skeleton
    ar/tracking/
      HandLandmarkerHelper.kt                    # MediaPipe LIVE_STREAM wrapper (GPU->CPU fallback, rotation)
    ar/camera/
      CameraArController.kt                      # CameraX Preview + ImageAnalysis + VideoCapture + OverlayEffect
    data/
      VideoRepository.kt                         # Interface + LocalVideoRepository (filesDir/recordings, MediaStore export, FileProvider URI)
      SettingsRepository.kt                      # Interface + SharedPrefsSettingsRepository (StateFlow<AppSettings>)
      SoundFeedbackPlayer.kt                     # Lightweight synthesized tone cues on gesture match
    ui/theme/
      Color.kt, Theme.kt, Type.kt                # Dark neon magic palette (deep obsidian, electric violet, cyan, flame orange)
    ui/navigation/
      AppRoutes.kt                               # @Serializable routes: Home, Collection, CameraAr, Result, Settings
      AppNavHost.kt                              # Root NavHost + bottom bar scaffold
    ui/home/
      HomeViewModel.kt                           # Category filter, hero shortcuts, selected effect dialog state
      HomeScreen.kt                              # Hero cards, chips, 2-col grid, HOT badges
      EffectDetailDialog.kt                      # Preview, description, Sequence step pills, Play Now CTA
      EffectPreviewArt.kt                        # Procedural Compose Canvas preview cards for all 11 effects
    ui/camera/
      CameraArViewModel.kt                       # Recording state, timer, sequence HUD, camera lens, skeleton toggle
      CameraArScreen.kt                          # Permission gate, PreviewView, idle/recording HUDs, SequenceProgressStrip
    ui/result/
      ResultViewModel.kt                         # Save HD / Save / Share status + snackbar events
      ResultScreen.kt                            # Media3 ExoPlayer 9:16 loop player, Tải xuống HD, Tải xuống, Chia sẻ
    ui/collection/
      CollectionViewModel.kt                     # Observe/refresh/delete recorded videos
      CollectionScreen.kt                        # 2-col video grid, thumbnails, empty state, delete confirmation
    ui/settings/
      SettingsViewModel.kt                       # Toggle/update AppSettings
      SettingsScreen.kt                          # Quality, default lens, skeleton, sound, privacy info
```

---

### Task 1: Project Dependencies, Permissions, MediaPipe Model Asset & Dark Neon Theme

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `build.gradle.kts`
- Modify: `app/build.gradle.kts`
- Modify: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/res/xml/file_paths.xml`
- Create: `app/src/main/assets/hand_landmarker.task`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/java/com/example/handtrackingmagiceffect/ui/theme/Color.kt`
- Modify: `app/src/main/java/com/example/handtrackingmagiceffect/ui/theme/Theme.kt`
- Test: `app/src/test/java/com/example/handtrackingmagiceffect/AssetPresenceTest.kt`

**Interfaces:**
- Consumes: Existing Gradle project (`AGP 9.4.1`, `Kotlin 2.2.10`, `Compose BOM 2026.02.01`).
- Produces: Configured dependencies (`navigation-compose`, `kotlinx-serialization-json`, `camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-video`, `camera-view`, `camera-effects`, `mediapipe:tasks-vision`, `media3-exoplayer`, `media3-ui`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose`, `material-icons-extended`, `kotlinx-coroutines-test`), `FileProvider` authority `${applicationId}.fileprovider`, bundled `hand_landmarker.task`, and `HandMagicTheme` dark neon Material 3 theme.

- [ ] **Step 1: Add library versions and plugins to `gradle/libs.versions.toml` and `build.gradle.kts` / `app/build.gradle.kts`**
  - Add plugin `kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }` to `libs.versions.toml`, root `build.gradle.kts` (`apply false`), and `app/build.gradle.kts`.
  - Add dependencies to `libs.versions.toml` and `app/build.gradle.kts`:
    - `androidx.navigation:navigation-compose:2.9.0`
    - `org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1`
    - `androidx.lifecycle:lifecycle-runtime-compose` & `lifecycle-viewmodel-compose` (using `lifecycleRuntimeKtx` ref)
    - `androidx.compose.material:material-icons-extended` (via Compose BOM)
    - CameraX `1.5.0` (or `1.4.2` if `1.5.0` unresolved — verify during Gradle sync): `camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-video`, `camera-view`, `camera-effects`
    - `com.google.mediapipe:tasks-vision:0.10.26` (verify resolution with Gradle sync; fallback to `0.10.21` if needed)
    - Media3 `1.6.1`: `media3-exoplayer`, `media3-ui`
    - Test: `org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2`
  - Add `androidResources { noCompress += "task" }` inside `android { }` in `app/build.gradle.kts` so `hand_landmarker.task` is uncompressed and memory-mappable by MediaPipe.

- [ ] **Step 2: Download official `hand_landmarker.task` into `app/src/main/assets/hand_landmarker.task`**
  - Download from `https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/1/hand_landmarker.task` into `app/src/main/assets/hand_landmarker.task`.
  - Verify file size is > 5 MB (official float16 model is ~7.5 MB).

- [ ] **Step 3: Configure `AndroidManifest.xml`, `res/xml/file_paths.xml`, and `res/values/strings.xml`**
  - Add permissions in `AndroidManifest.xml`: `CAMERA`, `RECORD_AUDIO`, `WRITE_EXTERNAL_STORAGE` (`android:maxSdkVersion="28"`), and `<uses-feature android:name="android.hardware.camera.any" android:required="false" />`.
  - Register `androidx.core.content.FileProvider` with `android:authorities="${applicationId}.fileprovider"` referencing `@xml/file_paths`.
  - Create `res/xml/file_paths.xml` exposing `<files-path name="recordings" path="recordings/" />`.
  - Set `app_name` in `strings.xml` to `Hand Magic AR`.

- [ ] **Step 4: Update `ui/theme/Color.kt` and `ui/theme/Theme.kt` with Dark Neon Magic palette**
  - Define tokens: `ObsidianBg = Color(0xFF0A0B14)`, `SurfaceCard = Color(0xFF151728)`, `SurfaceElevated = Color(0xFF1F2238)`, `NeonViolet = Color(0xFF9B5CFF)`, `NeonCyan = Color(0xFF00E5FF)`, `FlameOrange = Color(0xFFFF6D2D)`, `HotBadgeRed = Color(0xFFFF2E63)`, `SuccessGreen = Color(0xFF00E676)`.
  - Configure `HandTrackingMagicEffectTheme` to default to dark mode (`darkTheme: Boolean = true`, `dynamicColor: Boolean = false`) so the AR magic aesthetic matches the target app consistently.

- [ ] **Step 5: Write `AssetPresenceTest.kt` and run Gradle build + unit tests**
  ```kotlin
  class AssetPresenceTest {
      @Test
      fun handLandmarkerTaskAssetExistsAndIsNonEmpty() {
          val asset = File("src/main/assets/hand_landmarker.task")
          assertTrue("hand_landmarker.task must exist in app/src/main/assets", asset.exists())
          assertTrue("hand_landmarker.task must be > 1MB", asset.length() > 1_000_000L)
      }
  }
  ```
  - Run: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`
  - Expected: `BUILD SUCCESSFUL`, all tests pass.

- [ ] **Step 6: Initialize git repository (if not initialized) and commit Task 1**
  - Run `git init && git add . && git commit -m "chore: configure CameraX, MediaPipe, Media3, assets, and neon dark theme"`

---

### Task 2: Domain Models & Effect Catalog

**Files:**
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/domain/model/EffectCategory.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/domain/model/GestureType.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/domain/model/MagicEffect.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/domain/model/HandLandmarkPoint.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/domain/model/RecordedVideo.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/domain/model/AppSettings.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/domain/catalog/EffectCatalog.kt`
- Test: `app/src/test/java/com/example/handtrackingmagiceffect/domain/catalog/EffectCatalogTest.kt`

**Interfaces:**
- Consumes: Standard Kotlin stdlib.
- Produces:
  - `enum class EffectCategory(val labelVi: String) { ALL("Tất cả"), ANIME("Anime"), FILTER("Filter"), FINGER("Finger"), MAGIC("Magic") }`
  - `enum class GestureType { NONE, OPEN_PALM, CLOSED_FIST, INDEX_POINT, PEACE_VICTORY, ROCK_HORNS, PINCH, TWO_HAND_CLASP }`
  - `enum class VfxType { RASENSHURIKEN_CHIDORI, AMATERASU_SHARINGAN, GOJO_HOLLOW_PURPLE, RASENGAN_SHURIKEN, FIREBALL, LIGHTNING_SURGE, MYSTIC_PORTAL, FINGER_HEROES, ELEMENTAL_FINGER_ORBS, NEON_LIGHT_TRAILS, STARLIGHT_AURA }`
  - `data class GestureStep(val order: Int, val label: String, val requiredGesture: GestureType, val fallbackGesture: GestureType? = null)`
  - `data class MagicEffect(val id: String, val title: String, val description: String, val category: EffectCategory, val vfxType: VfxType, val isHot: Boolean, val primaryColorHex: Long, val secondaryColorHex: Long, val sequence: List<GestureStep>)`
  - `data class HandLandmarkPoint(val x: Float, val y: Float, val z: Float)`
  - `data class HandData(val landmarks: List<HandLandmarkPoint>, val isRightHand: Boolean, val confidence: Float)`
  - `data class HandTrackingFrame(val hands: List<HandData>, val timestampMs: Long, val isFrontCamera: Boolean)`
  - `object EffectCatalog { val allEffects: List<MagicEffect>; fun byCategory(category: EffectCategory): List<MagicEffect>; fun byId(id: String): MagicEffect? }`

- [ ] **Step 1: Write failing unit tests in `EffectCatalogTest.kt`**
  ```kotlin
  class EffectCatalogTest {
      @Test fun catalogContainsElevenUniqueEffectsAcrossFourRealCategories() {
          val all = EffectCatalog.allEffects
          assertEquals(11, all.size)
          assertEquals(11, all.map { it.id }.distinct().size)
          assertTrue(EffectCatalog.byCategory(EffectCategory.ANIME).size >= 4)
          assertTrue(EffectCatalog.byCategory(EffectCategory.MAGIC).size >= 3)
          assertTrue(EffectCatalog.byCategory(EffectCategory.FINGER).size >= 2)
          assertTrue(EffectCatalog.byCategory(EffectCategory.FILTER).size >= 2)
      }

      @Test fun rasenshurikenChidoriHasExactThreeStepJutsuSequence() {
          val effect = requireNotNull(EffectCatalog.byId("rasenshuriken_chidori"))
          assertTrue(effect.isHot)
          assertEquals(listOf("Ushi (Ox)", "U (Hare)", "Saru (Monkey)"), effect.sequence.map { it.label })
      }

      @Test fun byCategoryAllReturnsEntireCatalog() {
          assertEquals(EffectCatalog.allEffects, EffectCatalog.byCategory(EffectCategory.ALL))
      }
  }
  ```

- [ ] **Step 2: Run test to verify it fails**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.EffectCatalogTest"`
  - Expected: Compilation failure (classes not defined yet).

- [ ] **Step 3: Implement all domain model classes and `EffectCatalog`**
  - Define the 11 effects matching Section 4 of the spec verbatim (titles, descriptions, categories, HOT flags, sequence step names, and gesture mappings).
  - Include `RecordedVideo` (`id`, `filePath`, `displayName`, `durationMs`, `createdAtMs`, `effectId`) and `AppSettings` (`videoQuality: VideoQuality`, `defaultFrontCamera: Boolean`, `showHandSkeleton: Boolean`, `soundEnabled: Boolean`).

- [ ] **Step 4: Run test to verify it passes**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.EffectCatalogTest"`
  - Expected: PASS (3/3 tests).

- [ ] **Step 5: Commit Task 2**
  - `git add . && git commit -m "feat: add domain models and 11-effect catalog"`

---

### Task 3: Geometric Hand Gesture Classifier, Coordinate Mapper & Sequence State Machine

**Files:**
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/domain/gesture/HandCoordinateMapper.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/domain/gesture/HandGestureClassifier.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/domain/gesture/GestureSequenceEngine.kt`
- Test: `app/src/test/java/com/example/handtrackingmagiceffect/domain/gesture/HandCoordinateMapperTest.kt`
- Test: `app/src/test/java/com/example/handtrackingmagiceffect/domain/gesture/HandGestureClassifierTest.kt`
- Test: `app/src/test/java/com/example/handtrackingmagiceffect/domain/gesture/GestureSequenceEngineTest.kt`

**Interfaces:**
- Consumes: `HandLandmarkPoint`, `HandData`, `HandTrackingFrame`, `GestureType`, `GestureStep`.
- Produces:
  - `object HandCoordinateMapper { fun toCanvasPoint(point: HandLandmarkPoint, canvasWidth: Float, canvasHeight: Float, mirrorX: Boolean): Pair<Float, Float>; fun palmCenter(landmarks: List<HandLandmarkPoint>): HandLandmarkPoint; fun palmScale(landmarks: List<HandLandmarkPoint>): Float }`
  - `class HandGestureClassifier { fun classifySingleHand(landmarks: List<HandLandmarkPoint>): GestureType; fun classifyFrame(frame: HandTrackingFrame): GestureType }`
  - `data class SequenceProgress(val steps: List<GestureStep>, val completedCount: Int, val currentHoldProgress: Float, val isUltimateActive: Boolean, val lastCompletedLabel: String?)`
  - `class GestureSequenceEngine(steps: List<GestureStep>, holdDurationMs: Long = 350L, handLostGraceMs: Long = 250L, sequenceTimeoutMs: Long = 5_000L, ultimateDecayMs: Long = 2_000L) { fun update(detectedGesture: GestureType, hasHand: Boolean, timestampMs: Long): SequenceProgress; fun reset() }`

- [ ] **Step 1: Write failing tests for coordinate mapping, gesture classification, and sequence debounce**
  - `HandCoordinateMapperTest`: verifies `mirrorX = true` maps `x = 0.2f` on width `1000f` to `800f`, `mirrorX = false` maps to `200f`, and `palmScale` computes Euclidean distance between landmark `0` (WRIST) and `9` (MIDDLE_MCP) with minimum floor `0.001f`.
  - `HandGestureClassifierTest`: builds synthetic 21-landmark hand fixtures for `OPEN_PALM`, `CLOSED_FIST`, `INDEX_POINT`, `PEACE_VICTORY`, `ROCK_HORNS`, `PINCH`, and 2-hand `TWO_HAND_CLASP`; asserts each classifies accurately and malformed `<21` landmark lists return `GestureType.NONE`.
  - `GestureSequenceEngineTest`: verifies:
    1. Holding step 1 for `< 350ms` does NOT advance `completedCount`; holding `>= 350ms` advances to `1` and sets `lastCompletedLabel`.
    2. A brief `< 250ms` hand-lost glitch does NOT wipe in-progress hold or completed steps (Review Focus #3).
    3. Completing all 3 steps activates `isUltimateActive = true` and stays active for `ultimateDecayMs` after hand leaves.
    4. Empty `steps` list immediately yields `isUltimateActive = hasHand` (for instant Magic/Finger/Filter effects).
    5. `fallbackGesture` (e.g., `OPEN_PALM` on `Saru (Monkey)`) also completes the step when matched.

- [ ] **Step 2: Run tests to verify failure**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.domain.gesture.*"`
  - Expected: Compilation failure.

- [ ] **Step 3: Implement `HandCoordinateMapper`, `HandGestureClassifier`, and `GestureSequenceEngine`**
  - MediaPipe 21-landmark indices: `0=WRIST`, `4=THUMB_TIP`, `5=INDEX_MCP`, `6=INDEX_PIP`, `8=INDEX_TIP`, `9=MIDDLE_MCP`, `10=MIDDLE_PIP`, `12=MIDDLE_TIP`, `13=RING_MCP`, `14=RING_PIP`, `16=RING_TIP`, `17=PINKY_MCP`, `18=PINKY_PIP`, `20=PINKY_TIP`.
  - `HandGestureClassifier` checks two-hand clasp first (`hands.size >= 2` and palm centers `< 1.4f * avgPalmScale`), then checks `PINCH` (`dist(4, 8) < 0.35f * palmScale`), then finger extension bitmask (`index`, `middle`, `ring`, `pinky` where `dist(wrist, tip) > dist(wrist, pip) * 1.12f`) to classify `OPEN_PALM`, `CLOSED_FIST`, `INDEX_POINT`, `PEACE_VICTORY`, `ROCK_HORNS`.
  - `GestureSequenceEngine` tracks `completedCount`, `holdStartMs`, `lastMatchingTimeMs`, `lastStepCompletedMs`, and `lastHandSeenMs` deterministically from the passed `timestampMs` (no `System.currentTimeMillis()` calls inside logic so tests are 100% deterministic!).

- [ ] **Step 4: Run tests to verify pass**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.domain.gesture.*"`
  - Expected: PASS (all gesture & sequence tests green).

- [ ] **Step 5: Commit Task 3**
  - `git add . && git commit -m "feat: add geometric hand gesture classifier and sequence engine"`

---

### Task 4: Real-Time Particle Pool & 11-Effect Canvas VFX Engine

**Files:**
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ar/vfx/Particle.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ar/vfx/ParticlePool.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ar/vfx/LandmarkSmoother.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ar/vfx/VfxRenderer.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ar/vfx/AnimeVfxRenderer.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ar/vfx/MagicVfxRenderer.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ar/vfx/FingerVfxRenderer.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ar/vfx/FilterVfxRenderer.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ar/vfx/SkeletonDebugRenderer.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ar/vfx/VfxEngine.kt`
- Test: `app/src/test/java/com/example/handtrackingmagiceffect/ar/vfx/ParticlePoolTest.kt`
- Test: `app/src/test/java/com/example/handtrackingmagiceffect/ar/vfx/LandmarkSmootherTest.kt`

**Interfaces:**
- Consumes: `MagicEffect`, `VfxType`, `HandTrackingFrame`, `SequenceProgress`, `HandCoordinateMapper`.
- Produces:
  - `class ParticlePool(val maxCapacity: Int = 600) { val activeCount: Int; fun emit(...); fun update(dtSeconds: Float); inline fun forEachActive(block: (Particle) -> Unit); fun clear() }`
  - `class LandmarkSmoother(alpha: Float = 0.45f) { fun smooth(handIndex: Int, rawPoints: List<Pair<Float, Float>>): List<Pair<Float, Float>>; fun reset() }`
  - `class VfxEngine { fun setEffect(effect: MagicEffect); fun setShowSkeleton(enabled: Boolean); fun updateAndDraw(canvas: Canvas, width: Float, height: Float, frame: HandTrackingFrame?, progress: SequenceProgress, nowMs: Long) }`

- [ ] **Step 1: Write failing unit tests for `ParticlePool` and `LandmarkSmoother`**
  - `ParticlePoolTest` (pins Review Focus #4):
    - Emitting `1000` particles into a pool of capacity `600` caps `activeCount <= 600` without crashing or allocating beyond pool.
    - `update(dtSeconds)` advances position/velocity/age and recycles expired particles (`age >= lifetime`).
    - Passing `dtSeconds = 0f`, negative `-0.5f`, or huge pause spike `10f` clamps `dt` to `[0f, 0.05f]` and never produces `NaN` or `Infinity`.
  - `LandmarkSmootherTest`:
    - First sample initializes directly to raw coordinate (no lag from `(0, 0)`).
    - Subsequent samples interpolate smoothly by `alpha` without overshoot.

- [ ] **Step 2: Run tests to verify failure**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.ar.vfx.*"`
  - Expected: Compilation failure.

- [ ] **Step 3: Implement `Particle`, `ParticlePool`, `LandmarkSmoother`, 4 category renderers, `SkeletonDebugRenderer`, and `VfxEngine`**
  - Use pre-allocated `Paint` instances (with `BlurMaskFilter` / `RadialGradient` / `PorterDuffXfermode(PorterDuff.Mode.ADD)` or luminous multi-pass alpha strokes — avoid per-frame object allocations in hot draw paths!).
  - Implement all 11 visual archetypes cleanly:
    - `AnimeVfxRenderer`:
      - `RASENSHURIKEN_CHIDORI`: spinning 4-blade cyan wind shuriken + vortex particles on hand 0; recursive jagged electric Chidori lightning sphere + crackling arcs on hand 1 (or combined when 1 hand visible). During steps 1–2 before ultimate, displays charging chakra sparks around hands.
      - `AMATERASU_SHARINGAN`: rising black-core / crimson-halo flame particles + rotating 3-tomoe Sharingan ring aura.
      - `GOJO_HOLLOW_PURPLE`: step 1 renders azure Lapse Blue orb; step 2 renders crimson Reversal Red orb; ultimate renders massive violet-white Hollow Purple sphere with expanding shockwave rings & gravity streaks.
      - `RASENGAN_SHURIKEN`: dense white-cyan swirling core + 4 curved wind blades + orbital particles.
    - `MagicVfxRenderer`:
      - `FIREBALL`: layered orange/yellow/white flame core + rising ember particles; fist triggers radial ember burst.
      - `LIGHTNING_SURGE`: recursive midpoint-displaced bolts arcing between fingertips (and between both palms when 2 hands detected).
      - `MYSTIC_PORTAL`: rotating golden ring with concentric rune tick marks and tangential flying orange-gold spark particles.
    - `FingerVfxRenderer`:
      - `FINGER_HEROES`: 5 distinct vector-drawn animated chibi hero medallions (Ninja, Sorcerer, Flame Knight, Volt Cat, Star Mage) perched above smoothed fingertip landmarks `[4, 8, 12, 16, 20]` with sinusoidal hover bounce.
      - `ELEMENTAL_FINGER_ORBS`: 5 glowing color-coded elemental orbs (Fire, Ice, Volt, Wind, Void) with mini orbital particles on each fingertip.
    - `FilterVfxRenderer`:
      - `NEON_LIGHT_TRAILS`: ring-buffer of last 28 smoothed index fingertip positions rendered as a tapered rainbow-neon glowing ribbon + trailing sparkles.
      - `STARLIGHT_AURA`: 4-point glowing starburst particles emitted from all 21 landmarks with soft violet-gold halo.
  - `SkeletonDebugRenderer`: draws MediaPipe 21-landmark connections and numbered fingertip dots when enabled.

- [ ] **Step 4: Run tests and assembleDebug to verify compilation & tests**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.ar.vfx.*" :app:assembleDebug`
  - Expected: PASS & `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit Task 4**
  - `git add . && git commit -m "feat: add pooled particle system and 11-effect Canvas VFX engine"`

---

### Task 5: MediaPipe Hand Tracking + CameraX `OverlayEffect` & Video Recording Pipeline

**Files:**
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ar/tracking/HandLandmarkerHelper.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ar/camera/CameraArController.kt`

**Interfaces:**
- Consumes: `HandTrackingFrame`, `HandData`, `HandLandmarkPoint`, `VfxEngine`, `HandGestureClassifier`, `GestureSequenceEngine`, `VideoQuality`.
- Produces:
  - `class HandLandmarkerHelper(context: Context, onResult: (HandTrackingFrame) -> Unit, onError: (Throwable) -> Unit) { fun detectLiveStream(imageProxy: ImageProxy, isFrontCamera: Boolean); fun close() }`
  - `sealed interface RecordingEvent { data object Started : RecordingEvent; data class Finalized(val outputFile: File, val error: Throwable?) : RecordingEvent }`
  - `class CameraArController(context: Context, vfxEngine: VfxEngine, onTrackingUpdate: (GestureType, SequenceProgress) -> Unit, onError: (String) -> Unit) { fun bind(lifecycleOwner: LifecycleOwner, previewView: PreviewView, useFrontCamera: Boolean, quality: VideoQuality); fun setEffect(effect: MagicEffect); fun setShowSkeleton(show: Boolean); fun startRecording(outputFile: File, withAudio: Boolean, onEvent: (RecordingEvent) -> Unit); fun stopRecording(); fun release() }`

- [ ] **Step 1: Implement `HandLandmarkerHelper.kt`**
  - Loads `"hand_landmarker.task"` via `BaseOptions.builder().setModelAssetPath("hand_landmarker.task").setDelegate(Delegate.GPU).build()`; catches GPU init exceptions and automatically falls back to `Delegate.CPU`.
  - Configures `RunningMode.LIVE_STREAM`, `numHands = 2`, `minHandDetectionConfidence = 0.5f`, `minHandPresenceConfidence = 0.5f`, `minTrackingConfidence = 0.5f`.
  - Converts `ImageProxy` (`OUTPUT_IMAGE_FORMAT_RGBA_8888`) into rotated `Bitmap` matching `imageProxy.imageInfo.rotationDegrees`, wraps in `BitmapImageBuilder(bitmap).build()`, calls `detectAsync(mpImage, frameTimeMs)`, and always closes `imageProxy` in `finally`.
  - Converts `HandLandmarkerResult` to domain `HandTrackingFrame` (preserving handedness and normalized coordinates) and invokes `onResult`.

- [ ] **Step 2: Implement `CameraArController.kt` with CameraX `OverlayEffect`**
  - Uses `ProcessCameraProvider.getInstance(context)` and builds a `UseCaseGroup`:
    1. `Preview` attached to `previewView.surfaceProvider`.
    2. `ImageAnalysis` (`OUTPUT_IMAGE_FORMAT_RGBA_8888`, `STRATEGY_KEEP_ONLY_LATEST`) feeding `HandLandmarkerHelper` on a dedicated single-thread `ExecutorService`.
    3. `VideoCapture.withOutput(Recorder.Builder().setQualitySelector(QualitySelector.from(mappedQuality)).build())`.
    4. `OverlayEffect(CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE, 0, Handler(Looper.getMainLooper())) { err -> onError(...) }`:
       - Inside `setOnDrawListener { frame -> ... }`: clears `frame.overlayCanvas` with `PorterDuff.Mode.CLEAR`, reads latest `HandTrackingFrame` from `AtomicReference`, runs `HandGestureClassifier` + `GestureSequenceEngine` (throttling UI callback to ~15Hz or on state change), and calls `vfxEngine.updateAndDraw(canvas, width, height, latestFrame, progress, nowMs)`.
       - Note on coordinate alignment: verify `frame.overlayCanvas.width`/`height` vs `isFrontCamera` mirroring in `OverlayEffect` (CameraX `OverlayEffect` buffer orientation matches camera sensor/target rotation; apply `mirrorX = useFrontCamera` consistently and allow quick verification with the Skeleton Debug toggle on device!).
  - `startRecording(outputFile, withAudio, onEvent)`: prepares `FileOutputOptions.Builder(outputFile).build()`, calls `.withAudioEnabled()` ONLY when `withAudio == true` AND `ContextCompat.checkSelfPermission(RECORD_AUDIO) == GRANTED` (pins Review Focus #2).
  - `release()`: stops active recording, unbinds camera provider, closes `HandLandmarkerHelper`, shuts down analysis executor cleanly.

- [ ] **Step 3: Compile and verify with Gradle**
  - Run: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest`
  - Expected: `BUILD SUCCESSFUL` with zero errors.

- [ ] **Step 4: Commit Task 5**
  - `git add . && git commit -m "feat: integrate MediaPipe HandLandmarker and CameraX OverlayEffect recording"`

---

### Task 6: Local Video Repository, Gallery Exporter, Settings & Sound Cues

**Files:**
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/data/VideoRepository.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/data/SettingsRepository.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/data/SoundFeedbackPlayer.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/di/AppContainer.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/HandMagicApplication.kt`
- Modify: `app/src/main/AndroidManifest.xml` (set `android:name=".HandMagicApplication"`)
- Test: `app/src/test/java/com/example/handtrackingmagiceffect/data/VideoRepositoryTest.kt`
- Test: `app/src/test/java/com/example/handtrackingmagiceffect/data/SettingsRepositoryTest.kt`

**Interfaces:**
- Consumes: `RecordedVideo`, `AppSettings`, `VideoQuality`.
- Produces:
  - `interface VideoRepository { val videos: StateFlow<List<RecordedVideo>>; fun createRecordingFile(effectId: String): File; suspend fun refresh(); suspend fun deleteVideo(videoId: String): Boolean; suspend fun exportToGallery(filePath: String, hdLabel: Boolean): Result<Uri>; fun getShareUri(filePath: String): Uri? }`
  - `interface SettingsRepository { val settings: StateFlow<AppSettings>; fun setVideoQuality(quality: VideoQuality); fun setDefaultFrontCamera(front: Boolean); fun setShowHandSkeleton(show: Boolean); fun setSoundEnabled(enabled: Boolean) }`
  - `class SoundFeedbackPlayer { fun playStepComplete(); fun playUltimateActivated(); fun release() }`
  - `class AppContainer(context: Context)` exposing `videoRepository`, `settingsRepository`, `soundFeedbackPlayer`.

- [ ] **Step 1: Write failing unit tests in `VideoRepositoryTest.kt` and `SettingsRepositoryTest.kt`**
  - `VideoRepositoryTest` (pins Review Focus #5):
    - `createRecordingFile("gojo_satoru")` creates parent directory and returns `.mp4` filename encoding `effectId` and timestamp.
    - `refresh()` ignores & deletes 0-byte corrupt `.mp4` files and sorts valid `.mp4` files newest-first.
    - `deleteVideo(id)` removes the file from disk and updates `videos` `StateFlow`.
  - `SettingsRepositoryTest`:
    - Verifies default `AppSettings` (`HD_720P`, `defaultFrontCamera = true`, `showHandSkeleton = false`, `soundEnabled = true`) and state updates persist via injected backing map/store.

- [ ] **Step 2: Run tests to verify failure**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.data.*"`
  - Expected: Compilation failure.

- [ ] **Step 3: Implement `VideoRepository`, `SettingsRepository`, `SoundFeedbackPlayer`, `AppContainer`, and `HandMagicApplication`**
  - `LocalVideoRepository` takes injectable `recordingsDir: File`, `durationExtractor: (File) -> Long`, `galleryExporter`, `shareUriProvider`, and `ioDispatcher: CoroutineDispatcher` so all file & state logic is 100% JVM unit-testable without Robolectric.
  - Gallery export uses `MediaStore.Video.Media.EXTERNAL_CONTENT_URI` with `RELATIVE_PATH = Environment.DIRECTORY_MOVIES + "/HandMagicAR"` on API 29+ (`IS_PENDING` 1 → copy → 0), and legacy `Environment.getExternalStoragePublicDirectory(DIRECTORY_MOVIES)` fallback on API 24–28.
  - `getShareUri` uses `FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)`.
  - `SoundFeedbackPlayer` wraps Android `ToneGenerator` (`TONE_PROP_ACK` for step complete, `TONE_PROP_BEEP2` for ultimate) safely catching `RuntimeException` on headless devices.

- [ ] **Step 4: Run unit tests and assembleDebug**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.data.*" :app:assembleDebug`
  - Expected: PASS & `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit Task 6**
  - `git add . && git commit -m "feat: add video repository, gallery export, settings, and AppContainer DI"`

---

### Task 7: Navigation, Home Screen, Effect Detail Dialog, Collection & Settings UI

**Files:**
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/navigation/AppRoutes.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/home/HomeViewModel.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/home/EffectPreviewArt.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/home/EffectDetailDialog.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/home/HomeScreen.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/collection/CollectionViewModel.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/collection/CollectionScreen.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/settings/SettingsViewModel.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/settings/SettingsScreen.kt`
- Test: `app/src/test/java/com/example/handtrackingmagiceffect/ui/home/HomeViewModelTest.kt`

**Interfaces:**
- Consumes: `EffectCatalog`, `VideoRepository`, `SettingsRepository`, `AppContainer`.
- Produces:
  - `@Serializable` routes: `HomeRoute`, `CollectionRoute`, `CameraArRoute(val effectId: String)`, `ResultRoute(val videoPath: String, val effectId: String)`, `SettingsRoute`.
  - Stateless screens (`HomeScreen`, `EffectDetailDialog`, `CollectionScreen`, `SettingsScreen`) + Route composables wired to ViewModels using `collectAsStateWithLifecycle()`.

- [ ] **Step 1: Write failing unit tests in `HomeViewModelTest.kt`**
  - Selecting `EffectCategory.ANIME` filters `uiState.value.effects` to only `ANIME` effects.
  - Calling `onSpecialEffectsHeroClick()` switches `selectedCategory` to `EffectCategory.FILTER`.
  - Calling `onFingerCharacterHeroClick()` switches `selectedCategory` to `EffectCategory.FINGER`.
  - Calling `onEffectClick(effect)` populates `selectedEffectForDialog`, and `onDismissDialog()` clears it.

- [ ] **Step 2: Run test to verify failure**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.HomeViewModelTest"`
  - Expected: Compilation failure.

- [ ] **Step 3: Implement routes, ViewModels, and Compose screens**
  - **`HomeScreen`:**
    - Top bar: Settings icon (`Cài đặt`), center title `Trang chủ`.
    - 2 Hero Cards side-by-side (`Row`):
      - `Special effects` / `"Create epic magic with your hand"` (violet-cyan gradient card)
      - `Finger Character` / `"Put your favourite heroes on your fingers"` (amber-magenta gradient card)
    - Horizontal scrollable category chips: `Tất cả`, `Anime`, `Filter`, `Finger`, `Magic`.
    - 2-column `LazyVerticalGrid` of effect cards with `EffectPreviewArt(effect)` (distinct glowing Compose Canvas illustrations per `VfxType`), top-left `HOT` red pill badge when `effect.isHot`, and bottom title overlay.
  - **`EffectDetailDialog`:**
    - Modal card showing `EffectPreviewArt`, effect title, description, optional `Sequence` numbered pills (`1. Ushi (Ox)`, `2. U (Hare)`, `3. Saru (Monkey)`), and full-width gradient **`Play Now`** button.
  - **`CollectionScreen`:**
    - 2-column grid of saved videos with `MediaMetadataRetriever` async thumbnail (`produceState` on IO), duration badge (`MM:SS`), delete button with confirmation dialog, and friendly empty state with CTA to `Trang chủ`.
  - **`SettingsScreen`:**
    - Top bar with Back arrow + `Cài đặt`.
    - Controls for `VideoQuality` (`HD 720p` / `FHD 1080p`), `Camera mặc định` (Trước/Sau), `Hiển thị khung xương bàn tay (Debug)`, `Âm thanh kết ấn`, and on-device privacy card.

- [ ] **Step 4: Run tests and assembleDebug**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.HomeViewModelTest" :app:assembleDebug`
  - Expected: PASS & `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit Task 7**
  - `git add . && git commit -m "feat: add Home, Effect Detail dialog, Collection, and Settings screens"`

---

### Task 8: Camera AR Screen, Result Video Player Screen, AppNavHost Wiring & Device Verification

**Files:**
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/camera/CameraArViewModel.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/camera/CameraArScreen.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/result/ResultViewModel.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/result/ResultScreen.kt`
- Create: `app/src/main/java/com/example/handtrackingmagiceffect/ui/navigation/AppNavHost.kt`
- Modify: `app/src/main/java/com/example/handtrackingmagiceffect/MainActivity.kt`
- Test: `app/src/test/java/com/example/handtrackingmagiceffect/ui/camera/CameraArViewModelTest.kt`
- Test: `app/src/test/java/com/example/handtrackingmagiceffect/ui/result/ResultViewModelTest.kt`

**Interfaces:**
- Consumes: `CameraArController`, `EffectCatalog`, `VideoRepository`, `SettingsRepository`, `SoundFeedbackPlayer`, all Task 7 screens & routes.
- Produces: Complete end-to-end runnable Android application wired in `MainActivity` -> `AppNavHost`.

- [ ] **Step 1: Write failing unit tests in `CameraArViewModelTest.kt` and `ResultViewModelTest.kt`**
  - `CameraArViewModelTest` (pins Review Focus #2):
    - Starting recording sets `isRecording = true`, increments `elapsedSeconds` (`"00:01"`, `"00:02"`), and transitions cleanly when `hasAudioPermission = false` (requests video-only recording without error).
    - `onTrackingUpdate` updates `sequenceProgress` and triggers sound callback only when `completedCount` increases or `isUltimateActive` flips `false -> true`.
    - `onRecordingFinalized(file, error = null)` emits one-shot navigation event to `ResultRoute(file.absolutePath, effect.id)`.
  - `ResultViewModelTest`:
    - `onDownloadHd()` calls `videoRepository.exportToGallery(path, hdLabel = true)` and emits success snackbar message.
    - `onShare()` resolves URI from `videoRepository.getShareUri(path)` and emits share intent event.

- [ ] **Step 2: Run tests to verify failure**
  - Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.ui.camera.*" --tests "*.ui.result.*"`
  - Expected: Compilation failure.

- [ ] **Step 3: Implement `CameraArViewModel`, `CameraArScreen`, `ResultViewModel`, `ResultScreen`, `AppNavHost`, and update `MainActivity`**
  - **`CameraArScreen`:**
    - Uses `rememberLauncherForActivityResult(RequestMultiplePermissions())` for `CAMERA` + `RECORD_AUDIO`; if `CAMERA` denied, displays clear permission explanation card with "Cấp quyền Camera" CTA; if only `RECORD_AUDIO` denied, proceeds seamlessly with silent recording.
    - Embeds CameraX `PreviewView` via `AndroidView`, binds `CameraArController` in `DisposableEffect(useFrontCamera, effectId)` and calls `release()` on dispose.
    - **Idle HUD:** Top bar (Back, Effect title pill, Flip camera, Skeleton toggle) + Sequence step strip + Bottom Record button.
    - **Recording HUD:** Clean fullscreen camera + horizontal Sequence progress cards with green checkmarks (`"${step.label} đã hoàn thành"`) + `MM:SS` timer + bottom-center Stop button (`Dừng`).
  - **`ResultScreen`:**
    - Top bar: Settings (`Cài đặt`, left), title `Kết quả`, Home (`Trang chủ`, right).
    - Center 9:16 `AndroidView` hosting Media3 `PlayerView` (`ExoPlayer` with `REPEAT_MODE_ONE`, released in `DisposableEffect`, tap toggles play/pause).
    - Full-width gradient primary CTA: **`Tải xuống HD`**.
    - Secondary row: **`Tải xuống`** + **`Chia sẻ`** (`Intent.ACTION_SEND` with `video/mp4` and `FLAG_GRANT_READ_URI_PERMISSION`).
  - **`AppNavHost` & `MainActivity`:**
    - Bottom Navigation Bar (`Trang chủ`, `Bộ sưu tập`) shown ONLY on `HomeRoute` and `CollectionRoute`; hidden on `CameraArRoute`, `ResultRoute`, `SettingsRoute`.

- [ ] **Step 4: Run full unit test suite, lint, and debug APK build**
  - Run: `.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
  - Expected: All unit tests PASS, `assembleDebug` produces `app/build/outputs/apk/debug/app-debug.apk`.

- [ ] **Step 5: Install and smoke-test on connected Android device (`581f461`)**
  - Run: `C:\Users\admin\AppData\Local\Android\Sdk\platform-tools\adb.exe -s 581f461 install -r app\build\outputs\apk\debug\app-debug.apk`
  - Launch `com.example.handtrackingmagiceffect/.MainActivity`, verify no crashes in `logcat`, and confirm Home → Detail Dialog → Camera AR → Record → Result → Collection flow on physical device.

- [ ] **Step 6: Commit Task 8**
  - `git add . && git commit -m "feat: add Camera AR, Result player, navigation, and complete Hand Magic AR clone"`
