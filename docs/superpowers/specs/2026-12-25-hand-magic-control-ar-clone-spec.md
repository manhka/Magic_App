# Hand Magic: Control AR — Clone Specification

## 1. Product Overview

A native Android AR hand-tracking magic camera app inspired by **Hand Magic: Control AR** (`com.teh.software.hand.magic.control`), running 100% on-device with zero ads, zero cloud dependency, and full video recording with burned-in AR visual effects.

## 2. Target Platform & Technical Constraints

- **Platform:** Native Android (Kotlin 2.2.10, AGP 9.4.1, Jetpack Compose BOM 2026.02.01)
- **SDK Levels:** `minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`
- **Package / Namespace:** `com.example.handtrackingmagiceffect` (existing project namespace)
- **Architecture:** Single-Activity Jetpack Compose + UDF layered architecture (`UI -> ViewModel (StateFlow) -> Domain -> Data`), manual `AppContainer` DI, type-safe Navigation Compose (`@Serializable` routes)
- **Privacy / Offline:** 100% on-device hand tracking (`MediaPipe HandLandmarker` with bundled `hand_landmarker.task` in `assets/`); no network calls or telemetry required.
- **Synchronized VFX Recording:** CameraX `OverlayEffect` (`PREVIEW or VIDEO_CAPTURE`) composites real-time Canvas VFX directly into both live camera preview and recorded MP4 video.

## 3. Screens & User Flows

### 3.1 Home Screen (`Trang chủ`)
- **Top Bar:** Settings icon (`Cài đặt`, left), title `Trang chủ` (center).
- **2 Hero Feature Cards (side-by-side):**
  - `Special effects` — *"Create epic magic with your hand"* → selects `Filter` category.
  - `Finger Character` — *"Put your favourite heroes on your fingers"* → selects `Finger` category.
- **Category Filter Chips:** `Tất cả`, `Anime`, `Filter`, `Finger`, `Magic`.
- **2-Column Effect Grid:** Each card displays custom procedural gradient/icon preview artwork, optional `HOT` badge, and effect name.
- **Bottom Navigation Bar (2 tabs):** `Trang chủ` (Home) | `Bộ sưu tập` (Collection).

### 3.2 Effect Detail Modal Dialog
Opened when tapping any effect card on Home:
- Header preview artwork + Effect Title + Flavor description.
- **Sequence** section (for multi-step gesture effects): numbered steps (`1`, `2`, `3`) with seal/gesture name.
- Primary CTA button: **`Play Now`** → launches Camera AR screen with selected `effectId`.

### 3.3 Camera AR Screen
- **Permissions:** Requests `CAMERA` (required) and `RECORD_AUDIO` (optional; falls back cleanly to video-only recording if denied).
- **Idle State (before recording):**
  - Fullscreen CameraX preview with live hand-tracking VFX active immediately so users can test gestures before recording.
  - Top bar: Back button, Effect name pill, Flip camera (Front/Back), Skeleton debug overlay toggle.
  - Bottom HUD: Horizontal Gesture Sequence Strip (for sequence effects) + Record button.
- **Recording State:**
  - Hides idle top chrome for distraction-free recording.
  - Shows Gesture Sequence Strip with live completion badges (`"<Step> đã hoàn thành"`).
  - Shows elapsed timer formatted `MM:SS` (e.g. `00:06`).
  - Bottom center Stop button (`Dừng`) → stops recording, saves MP4, navigates to **Result (`Kết quả`)**.

### 3.4 Result Screen (`Kết quả`)
- **Top Bar:** Settings icon (left), title `Kết quả` (center), Home icon (`Trang chủ`, right).
- **Center Preview:** 9:16 looping video player (`Media3 ExoPlayer`), tap to play/pause.
- **Primary CTA:** **`Tải xuống HD`** — exports recorded MP4 into device public gallery (`MediaStore` → `Movies/HandMagicAR/`).
- **Secondary Row:**
  - **`Tải xuống`** — exports standard copy / confirms saved in local Collection with snackbar feedback.
  - **`Chia sẻ`** — shares recorded MP4 via Android `ACTION_SEND` using `FileProvider`.

### 3.5 Collection Screen (`Bộ sưu tập`)
- Displays 2-column grid of all locally recorded videos in `filesDir/recordings/` sorted newest-first.
- Each card shows video thumbnail, duration badge (`MM:SS`), and delete icon (with confirmation dialog).
- Tapping a video opens it in the **Result (`Kết quả`)** screen.
- Empty state shows prompt and CTA button to return to `Trang chủ`.

### 3.6 Settings Screen (`Cài đặt`)
- Video quality selector (`HD 720p` / `FHD 1080p`).
- Default camera lens (`Camera trước` / `Camera sau`).
- Show hand landmarks debug overlay (`true` / `false`).
- Gesture completion sound cues (`true` / `false`).
- Privacy notice & version info.

## 4. Effect Catalog (11 Effects across 4 Categories)

| ID | Name | Category | Hot | Trigger / Sequence | Visual Behavior |
|---|---|---|---|---|---|
| `rasenshuriken_chidori` | `Rasenshuriken & Chidori` | `ANIME` | Yes | `1. Ushi (Ox)` → `2. U (Hare)` → `3. Saru (Monkey)` | Left hand: swirling cyan wind shuriken blades; Right hand (or single hand): crackling electric blue Chidori lightning arcs |
| `amaterasu_sharingan` | `Amaterasu Jutsu & Sharingan` | `ANIME` | No | `1. Ram (Pinch)` → `2. Open Palm` | Rising black-and-crimson cursed flame particles + glowing red spinning tomoe sigil |
| `gojo_satoru` | `Gojo Satoru` | `ANIME` | No | `1. Blue (Point)` → `2. Red (Open Palm)` → `3. Hollow Purple (Pinch)` | Step 1 azure orb, Step 2 crimson orb, Step 3 violent violet-white Hollow Purple vortex & shockwaves |
| `rasengan_shuriken` | `Rasengan Shuriken` | `ANIME` | Yes | `1. Charge (Fist)` → `2. Release (Open Palm)` | High-density spinning cyan chakra core with 4 curved energy blades & spiral wind particles |
| `fireball_mastery` | `Fireball Mastery` | `MAGIC` | No | Instant: `OPEN_PALM` (burn) / `CLOSED_FIST` (burst) | Multi-layered orange/gold flame core + rising glowing embers anchored to palm center |
| `lightning_surge` | `Lightning Surge` | `MAGIC` | No | Instant: `OPEN_PALM` or `PINCH` | Recursive midpoint-displaced cyan/white lightning bolts arcing between fingertips or across two palms |
| `mystic_portal` | `Mystic Portal` | `MAGIC` | No | Instant: `OPEN_PALM` | Rotating golden Doctor-Strange-style spark ring with tangential flying ember sparks |
| `finger_heroes` | `Finger Heroes` | `FINGER` | No | Instant: any tracked hand | 5 distinct stylized animated chibi hero badges perched on landmarks 4, 8, 12, 16, 20 with spring smoothing |
| `elemental_finger_orbs` | `Elemental Finger Orbs` | `FINGER` | No | Instant: any tracked hand | 5 elemental glowing orbs (Fire, Ice, Volt, Wind, Void) orbiting each fingertip |
| `neon_light_trails` | `Neon Light Trails` | `FILTER` | No | Instant: index fingertip motion | Smooth tapered rainbow/neon glowing ribbon trail + spark particles following index fingertip |
| `starlight_aura` | `Starlight Aura` | `FILTER` | No | Instant: any tracked hand | Shimmering gold & violet 4-point stars + soft aura halo floating around all 21 hand landmarks |

## 5. Hand Gesture Mapping & Recognition Rules

MediaPipe `HandLandmarker` outputs 21 normalized 3D landmarks `(x, y, z)` per hand in `[0f, 1f]`.
`HandGestureClassifier` classifies geometric poses using scale-invariant distances relative to palm size (`distance(WRIST, MIDDLE_MCP)`):
- **`OPEN_PALM`:** Index, middle, ring, pinky all extended (`tipDist > pipDist * 1.15f`).
- **`CLOSED_FIST`:** All 4 non-thumb fingers curled (`tipDist < pipDist * 0.95f`).
- **`INDEX_POINT`:** Only index extended; middle, ring, pinky curled.
- **`PEACE_VICTORY`:** Index and middle extended and separated; ring and pinky curled.
- **`ROCK_HORNS`:** Index and pinky extended; middle and ring curled.
- **`PINCH`:** Thumb tip (`4`) and index tip (`8`) distance `< 0.35f * palmSize`.
- **`TWO_HAND_CLASP`:** Two hands detected and palm centers within `< 1.4f * avgPalmSize`.

Ninja seal sequences map onto intuitive, reliably detectable poses:
- `Ushi (Ox)` → `ROCK_HORNS`
- `U (Hare)` → `PEACE_VICTORY`
- `Saru (Monkey)` → `TWO_HAND_CLASP` (or `OPEN_PALM` fallback when only 1 hand is visible for 600ms)
- `Ram (Focus)` → `PINCH`
- `Blue (Point)` → `INDEX_POINT`
- `Red (Open Palm)` → `OPEN_PALM`
- `Hollow Purple (Pinch)` → `PINCH`
- `Charge (Fist)` → `CLOSED_FIST`
- `Release (Open Palm)` → `OPEN_PALM`

**Debounce & Stability:**
- Each sequence step requires holding the matching gesture for **350ms** (configurable constant `DEFAULT_HOLD_MS = 350L`) to advance, preventing single-frame flicker misfires.
- Hand-lost grace period: **250ms** before resetting in-progress hold timer; **5000ms** inactivity before resetting an incomplete sequence.
- Once all steps complete, the ultimate effect stays active while any hand remains visible (plus a **2000ms** decay tail after hand leaves frame).
