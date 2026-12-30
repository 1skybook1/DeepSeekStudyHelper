# DeepSeek Study Helper Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a self-signed Android Release APK (`手机搜题助手`) with a global icon-only floating query overlay, Android 11+ silent accessibility screenshot, rear-only in-overlay CameraX capture with Scheme A translucent fallback, and DeepSeek multimodal SSE streaming API, with all toolchain, source, and outputs stored in `D:\Apps\DeepSeekStudyHelper`.

**Architecture:** A foreground-launched `FloatingOverlayService` (`foregroundServiceType="specialUse|camera"`) hosts the `WindowManager` floating ball and compact icon-only panel, dynamically toggling `FLAG_NOT_FOCUSABLE` for in-place IME input without switching apps. Silent screen captures arrive via `ScreenCaptureAccessibilityService.takeScreenshot()` (hiding the overlay during capture), rear-camera photos are captured inline via CameraX `PreviewView` (`COMPATIBLE`/`TextureView` mode) with a `TranslucentCameraActivity` Scheme A fallback only if the OS/ROM throws a background-camera exception, and all configuration (API key, model, thinking toggle, system prompt, custom panel shortcut icons, vivo/realme/Xiaomi permission wizard, and Room history) lives exclusively in the Jetpack Compose `MainActivity`.

**Tech Stack:** Kotlin 2.0+, Android Gradle Plugin 8.x, Jetpack Compose + Material 3 (Main App), Android Views + ViewBinding (`WindowManager` Overlay), CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`), OkHttp 4 + MockWebServer, `kotlinx.serialization`, Room, `androidx.security:security-crypto`, Markwon (lightweight Markdown in overlay), JUnit 4 + Robolectric / MockWebServer.

**Spec:** `D:\Apps\DeepSeekStudyHelper\docs\superpowers\specs\2026-12-17-deepseek-study-helper-design.md`

---

## Global Constraints

- Workspace & toolchain root MUST be pure ASCII: `D:\Apps\DeepSeekStudyHelper` (`toolchain\`, `project\`, `keystore\`, `docs\`, `output\`).
- `minSdk = 30`, `compileSdk = 35`, `targetSdk = 35`; launcher display name `手机搜题助手`.
- Floating window top quick-action bar (`[Screenshot]`, `[Camera]`, `[Clear]`, `[Minimize]`, `[Close]`) and bottom custom `PanelShortcut` bar MUST be pure icons with zero text labels.
- Floating window MUST contain ONLY query/invocation controls; NO settings, model pickers, or thinking switches inside the floating panel.
- Shortcuts feature ONLY `PanelShortcut` icons in the floating panel; NO floating-ball custom tap/long-press gestures and NO volume/hardware key interception (`flagRequestFilterKeyEvents` MUST NOT be declared).
- Camera is rear-only (`DEFAULT_BACK_CAMERA`), NO front/back toggle; CameraX MUST unbind immediately after capture/cancel; Scheme A `TranslucentCameraActivity` runs ONLY on `SecurityException` / `CameraAccessException` / init failure.
- Screenshot uses `AccessibilityService.takeScreenshot()` exclusively (NO `MediaProjection`).
- `FloatingOverlayService` declares `android:foregroundServiceType="specialUse|camera"` and MUST be started from foreground `MainActivity` (Android 14/15 compliance).
- `apiKey` MUST be stored via `EncryptedSharedPreferences` and NEVER logged; base64 image strings MUST NEVER be logged.
- Final artifact MUST be a self-signed Release APK at `D:\Apps\DeepSeekStudyHelper\output\DeepSeekStudyHelper-release.apk`, verified by `apksigner verify`.

## Review Focus

1. **Malformed/chunked DeepSeek SSE stream & non-2xx API error bodies**: Partial JSON lines across chunk boundaries, `[DONE]` termination, interleaved `reasoning_content` / `content` deltas, and HTTP 400/401/429 JSON error payloads -> pinned in Task 3 (`DeepSeekSseParserTest`, `DeepSeekApiClientTest`).
2. **Multimodal model auto-routing & crop bounds**: Selecting `deepseek-v4-pro` in settings and then sending a screenshot/photo must auto-route to `visionFallbackModel` (`deepseek-flash`), and oversized/degenerate crop boxes must clamp safely without crashing -> pinned in Task 3 (`DeepSeekRequestBuilderTest`, `ImageProcessorTest`).
3. **Corrupted/empty shortcut configs & prompt edge cases**: Missing/corrupt JSON or invalid iconKey in preferences must safely recover defaults without crashing the floating panel -> pinned in Task 2 (`SettingsModelsTest`, `SettingsRepositoryTest`).
4. **Silent screenshot rate limits, disabled service, & HardwareBuffer leak**: Rapid double-taps hitting Android's ~1s cooldown or `HardwareBuffer` closure on both success and failure while always restoring overlay visibility -> pinned in Task 4 (`ScreenshotCoordinatorTest`).
5. **`WindowManager` focus lock & camera background failure**: Minimizing/backing out/sending while keyboard is focused must always restore `FLAG_NOT_FOCUSABLE`, and OS/OEM camera rejection (`SecurityException` / `CAMERA_DISABLED`) must cleanly trigger Scheme A fallback without crashing -> pinned in Task 5 & Task 6 (`CameraFallbackPolicyTest`, `OverlayFocusControllerTest`).

---

## File Structure

- `D:\Apps\DeepSeekStudyHelper\toolchain\...` — Portable OpenJDK 17, `android.exe`, Android SDK (`android-35`), Gradle user home.
- `D:\Apps\DeepSeekStudyHelper\keystore\release.jks` + `keystore.properties` — Release signing material.
- `D:\Apps\DeepSeekStudyHelper\project\build-release.ps1` — Reproducible local build script injecting `JAVA_HOME`, `ANDROID_HOME`, `GRADLE_USER_HOME`.
- `project/app/src/main/java/com/deepseek/studyhelper/`
  - `StudyHelperApp.kt` — Application class initializing DI container (`AppContainer`).
  - `data/model/SettingsModels.kt` — `AppSettings`, `PanelShortcut`, `ShortcutActionMode`, `ShortcutIconCatalog`.
  - `data/SettingsRepository.kt` — `EncryptedSharedPreferences` + JSON preferences + `StateFlow`.
  - `data/history/HistoryEntity.kt`, `HistoryDao.kt`, `HistoryDatabase.kt`, `HistoryRepository.kt` — Room persistence & 100-entry pruning + thumbnail cleanup.
  - `media/ImageProcessor.kt` — Crop rect normalization, 1600px resize, JPEG 85 Base64 data URL encoder, thumbnail saver.
  - `network/DeepSeekDtos.kt`, `DeepSeekRequestBuilder.kt`, `DeepSeekSseParser.kt`, `DeepSeekApiClient.kt` — Multimodal request construction & OkHttp SSE streaming.
  - `accessibility/ScreenshotCoordinator.kt` — Coordinates overlay hiding/frame wait + rate-limit cooldown + callback delivery.
  - `accessibility/ScreenCaptureAccessibilityService.kt` — Android 11+ `takeScreenshot()` bridge.
  - `oem/OemHelper.kt` — Detects vivo / realme / Xiaomi & provides safe permission Intent helpers + guides.
  - `camera/CameraFallbackPolicy.kt`, `CameraResultBus.kt`, `ServiceLifecycleOwner.kt`, `OverlayCameraController.kt`, `TranslucentCameraActivity.kt` — Rear CameraX inline controller + Scheme A fallback.
  - `overlay/OverlayFocusController.kt`, `OverlaySessionController.kt`, `RegionCropView.kt`, `FloatingOverlayService.kt` — Floating ball, icon-only panel, crop overlay, dynamic IME focus, multi-turn Q&A.
  - `ui/MainActivity.kt`, `ui/MainViewModel.kt`, `ui/screens/DashboardScreen.kt`, `ui/screens/SettingsShortcutsScreen.kt`, `ui/screens/HistoryScreen.kt`, `ui/theme/Theme.kt` — Compose Material 3 configuration app.

---

### Task 1: Self-Contained Toolchain, Project Scaffolding & Release Signing

**Files:**
- Create: `D:\Apps\DeepSeekStudyHelper\toolchain\` (JDK 17, Android CLI, SDK 35, Gradle home)
- Create: `D:\Apps\DeepSeekStudyHelper\keystore\release.jks`, `D:\Apps\DeepSeekStudyHelper\keystore\keystore.properties`
- Create: `D:\Apps\DeepSeekStudyHelper\project\settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `build-release.ps1`
- Create: `D:\Apps\DeepSeekStudyHelper\project\app\build.gradle.kts`, `proguard-rules.pro`, `src/main/AndroidManifest.xml`, `src/main/res/values/strings.xml`, `src/main/res/xml/accessibility_service_config.xml`
- Create: `D:\Apps\DeepSeekStudyHelper\project\app\src/main/java/com/deepseek/studyhelper/StudyHelperApp.kt`
- Test: `D:\Apps\DeepSeekStudyHelper\project\app\src/test/java/com/deepseek/studyhelper/SmokeTest.kt`

**Interfaces:**
- Produces: Working Gradle build environment (`build-release.ps1`), package `com.deepseek.studyhelper`, launcher label `手机搜题助手`, `BuildConfig` & signing configuration.

- [ ] **Step 1: Install portable OpenJDK 17, `android.exe` CLI, and Android SDK (`platforms;android-35`, `build-tools;35.0.0`, `platform-tools`) into `D:\Apps\DeepSeekStudyHelper\toolchain\`**
  Download Adoptium OpenJDK 17 x64 zip + `android.exe`, accept SDK licenses, set `ANDROID_HOME` & `JAVA_HOME` locally, and generate `D:\Apps\DeepSeekStudyHelper\keystore\release.jks` via `keytool`.
- [ ] **Step 2: Scaffold Gradle multi-file Android project under `D:\Apps\DeepSeekStudyHelper\project\`**
  Configure Kotlin, Compose BOM, CameraX, OkHttp, `kotlinx.serialization`, Room, `security-crypto`, Markwon, JUnit4, Robolectric, MockWebServer, `minSdk = 30`, `compileSdk = 35`, `targetSdk = 35`, `signingConfigs.release`, and `AndroidManifest.xml` permissions/services.
- [ ] **Step 3: Write `SmokeTest.kt` verifying `PackageName` / placeholder assertion and run `./gradlew testDebugUnitTest assembleDebug`**
  Expected: `BUILD SUCCESSFUL` with green smoke test and debug APK generated.

---

### Task 2: Settings, Custom Shortcuts & Room History Storage (`data` layer)

**Files:**
- Create: `project/app/src/main/java/com/deepseek/studyhelper/data/model/SettingsModels.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/data/SettingsRepository.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/data/history/HistoryEntity.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/data/history/HistoryDao.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/data/history/HistoryDatabase.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/data/history/HistoryRepository.kt`
- Test: `project/app/src/test/java/com/deepseek/studyhelper/data/SettingsModelsTest.kt`
- Test: `project/app/src/test/java/com/deepseek/studyhelper/data/HistoryRepositoryTest.kt`

**Interfaces:**
- Produces:
  - `data class AppSettings(val baseUrl: String, val defaultModel: String, val visionFallbackModel: String, val thinkingEnabled: Boolean, val systemPrompt: String, val maxTokens: Int, val overlayOpacity: Float, val shortcuts: List<PanelShortcut>)`
  - `data class PanelShortcut(val id: String, val iconKey: String, val settingName: String, val promptText: String, val actionMode: ShortcutActionMode)`
  - `enum class ShortcutActionMode { SCREENSHOT_AND_SEND, SCREENSHOT_AND_CROP, SEND_TEXT_OR_ATTACHED_IMAGE }`
  - `object ShortcutIconCatalog { fun resolve(iconKey: String): ShortcutIconMeta; fun all(): List<ShortcutIconMeta> }`
  - `class SettingsRepository` (`settingsFlow: StateFlow<AppSettings>`, `apiKeyFlow: StateFlow<String>`, `saveApiKey(key: String)`, `getApiKey(): String`, `updateSettings(transform: (AppSettings) -> AppSettings)`, `decodeShortcutsOrDefault(rawJson: String?): List<PanelShortcut>`)
  - `class HistoryRepository` (`observeAll(): Flow<List<HistoryEntity>>`, `insertAndPrune(entry: HistoryEntity, maxKeep: Int = 100)`, `deleteById(id: Long)`, `clearAll()`)

- [ ] **Step 1: Write failing tests in `SettingsModelsTest.kt` and `HistoryRepositoryTest.kt`**
  Cover: default seeded shortcuts, corrupt JSON fallback to defaults, unknown `iconKey` fallback to default icon, pruning history past 100 items and removing orphaned thumbnail files.
- [ ] **Step 2: Run `./gradlew :app:testDebugUnitTest --tests "*.SettingsModelsTest" --tests "*.HistoryRepositoryTest"`**
  Expected: FAIL (classes not defined).
- [ ] **Step 3: Implement `SettingsModels.kt`, `SettingsRepository.kt`, and Room `History*` classes**
- [ ] **Step 4: Run unit tests to verify PASS**
  Expected: PASS for all assertions in `SettingsModelsTest` and `HistoryRepositoryTest`.

---

### Task 3: Image Processor & DeepSeek Multimodal SSE Client (`media` & `network` layer)

**Files:**
- Create: `project/app/src/main/java/com/deepseek/studyhelper/media/ImageProcessor.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/network/DeepSeekDtos.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/network/DeepSeekRequestBuilder.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/network/DeepSeekSseParser.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/network/DeepSeekApiClient.kt`
- Test: `project/app/src/test/java/com/deepseek/studyhelper/media/ImageProcessorTest.kt`
- Test: `project/app/src/test/java/com/deepseek/studyhelper/network/DeepSeekRequestBuilderTest.kt`
- Test: `project/app/src/test/java/com/deepseek/studyhelper/network/DeepSeekSseParserTest.kt`
- Test: `project/app/src/test/java/com/deepseek/studyhelper/network/DeepSeekApiClientTest.kt`

**Interfaces:**
- Consumes: `AppSettings` from Task 2.
- Produces:
  - `data class NormalizedCropRect(val left: Float, val top: Float, val right: Float, val bottom: Float)`
  - `object ImageProcessor { fun computeTargetDimensions(w: Int, h: Int, maxDim: Int = 1600): Pair<Int, Int>; fun clampCropRect(rect: NormalizedCropRect, w: Int, h: Int): Rect; fun cropResizeAndEncodeBase64(bitmap: Bitmap, cropRect: NormalizedCropRect? = null, maxDim: Int = 1600, jpegQuality: Int = 85): String; fun saveThumbnail(bitmap: Bitmap, dir: File, fileName: String): String }`
  - `data class ConversationTurn(val role: String, val text: String, val imageDataUrl: String? = null)`
  - `sealed interface StreamEvent { data class ThinkingDelta(val text: String): StreamEvent; data class ContentDelta(val text: String): StreamEvent; data class Completed(val usedModel: String, val routedToVision: Boolean): StreamEvent; data class Error(val message: String): StreamEvent }`
  - `object DeepSeekRequestBuilder { fun resolveEffectiveModel(settings: AppSettings, hasImage: Boolean): Pair<String, Boolean>; fun buildChatJson(settings: AppSettings, turns: List<ConversationTurn>, effectiveModel: String): String }`
  - `object DeepSeekSseParser { fun parseDataLine(dataLine: String): ParsedChunk }`
  - `class DeepSeekApiClient(okHttpClient: OkHttpClient) { fun streamChat(settings: AppSettings, apiKey: String, turns: List<ConversationTurn>): Flow<StreamEvent>; suspend fun testConnection(baseUrl: String, apiKey: String): Result<Unit> }`

- [ ] **Step 1: Write failing unit tests**
  - `ImageProcessorTest`: scaling preserves aspect ratio at 1600px max edge, smaller images not upscaled, out-of-bounds/inverted crop coords clamped cleanly; Robolectric bitmap encoding yields `data:image/jpeg;base64,...`.
  - `DeepSeekRequestBuilderTest`: `deepseek-v4-pro` + image auto-routes to `visionFallbackModel` (`deepseek-flash`, `routedToVision = true`); pure text keeps `deepseek-v4-pro`; `image_url` appears strictly in `user` content array; `thinking` object serialized properly.
  - `DeepSeekSseParserTest`: parses `reasoning_content`, `content`, both in same chunk, `[DONE]`, malformed JSON resilience.
  - `DeepSeekApiClientTest`: uses `MockWebServer` to test streaming `ThinkingDelta` + `ContentDelta` + `Completed`, HTTP 401 error extraction, HTTP 429 rate-limit message, and `testConnection`.
- [ ] **Step 2: Run unit tests and verify FAIL**
- [ ] **Step 3: Implement `ImageProcessor.kt`, `DeepSeekDtos.kt`, `DeepSeekRequestBuilder.kt`, `DeepSeekSseParser.kt`, `DeepSeekApiClient.kt`**
- [ ] **Step 4: Run unit tests and verify PASS**

---

### Task 4: Silent Accessibility Screenshot Engine & OEM Helper (`accessibility` & `oem` layer)

**Files:**
- Create: `project/app/src/main/java/com/deepseek/studyhelper/accessibility/ScreenshotCoordinator.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/accessibility/ScreenCaptureAccessibilityService.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/oem/OemHelper.kt`
- Test: `project/app/src/test/java/com/deepseek/studyhelper/accessibility/ScreenshotCoordinatorTest.kt`
- Test: `project/app/src/test/java/com/deepseek/studyhelper/oem/OemHelperTest.kt`

**Interfaces:**
- Produces:
  - `sealed interface ScreenshotResult { data class Success(val bitmap: Bitmap): ScreenshotResult; data class Failure(val reason: ScreenshotFailureReason, val message: String): ScreenshotResult }`
  - `object ScreenshotCoordinator` (`registerCaptureExecutor(executor)`, `unregisterCaptureExecutor()`, `isServiceConnected(): StateFlow<Boolean>`, `suspend fun captureScreen(hideOverlay: suspend () -> Unit, showOverlay: () -> Unit): ScreenshotResult`)
  - `object OemHelper` (`enum class OemBrand { VIVO, REALME_OPPO, XIAOMI, OTHER }; fun detectBrand(manufacturer: String = Build.MANUFACTURER, brand: String = Build.BRAND): OemBrand; fun getChecklistFor(brand: OemBrand): OemChecklist; fun createSettingsIntents(context: Context, brand: OemBrand): List<OemShortcutAction>`)

- [ ] **Step 1: Write failing tests in `ScreenshotCoordinatorTest.kt` and `OemHelperTest.kt`**
  - Verify `hideOverlay` runs before capture executor and `showOverlay` ALWAYS runs even if capture executor throws or returns error; verify service disconnected returns `SERVICE_NOT_ENABLED`; verify 1000ms rate-limit guard enforces spacing; verify `OemHelper` correctly maps `vivo`/`iQOO` -> `VIVO`, `realme`/`OPPO`/`OnePlus` -> `REALME_OPPO`, `Xiaomi`/`Redmi`/`POCO` -> `XIAOMI`, and always includes Android 13+ restricted-settings App Info guidance.
- [ ] **Step 2: Run unit tests and verify FAIL**
- [ ] **Step 3: Implement `ScreenshotCoordinator.kt`, `ScreenCaptureAccessibilityService.kt` (closing `HardwareBuffer` in `finally`), and `OemHelper.kt`**
- [ ] **Step 4: Run unit tests and verify PASS**

---

### Task 5: In-Overlay Rear Camera Controller & Scheme A Fallback (`camera` layer)

**Files:**
- Create: `project/app/src/main/java/com/deepseek/studyhelper/camera/CameraFallbackPolicy.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/camera/CameraResultBus.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/camera/ServiceLifecycleOwner.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/camera/OverlayCameraController.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/camera/TranslucentCameraActivity.kt`
- Create: `project/app/src/main/res/layout/activity_translucent_camera.xml`
- Test: `project/app/src/test/java/com/deepseek/studyhelper/camera/CameraFallbackPolicyTest.kt`

**Interfaces:**
- Produces:
  - `object CameraFallbackPolicy { fun shouldUseTranslucentFallback(error: Throwable): Boolean; fun rotateBitmap(bitmap: Bitmap, rotationDegrees: Int): Bitmap }`
  - `object CameraResultBus` (`deliverPhoto(bitmap: Bitmap)`, `deliverCancelled()`, `awaitOrObserve(): SharedFlow<CameraFallbackResult>`)
  - `class ServiceLifecycleOwner : LifecycleOwner` (`start()`, `resume()`, `pause()`, `stop()`, `destroy()`)
  - `class OverlayCameraController(context: Context, lifecycleOwner: ServiceLifecycleOwner)` (`bindRearCamera(previewView: PreviewView, onError: (Throwable) -> Unit)`, `toggleFlash(): Boolean`, `focusAt(x: Float, y: Float, previewView: PreviewView)`, `capturePhoto(onCaptured: (Bitmap) -> Unit, onError: (Throwable) -> Unit)`, `unbind()`)
  - `class TranslucentCameraActivity : ComponentActivity` (rear-only CameraX + flash + shutter + confirm/retake in minimal translucent popup, returns bitmap via `CameraResultBus` and immediately `finish()`es)

- [ ] **Step 1: Write failing tests in `CameraFallbackPolicyTest.kt`**
  Verify `SecurityException`, `CameraAccessException`, and `IllegalStateException` trigger Scheme A translucent fallback, and verify `rotateBitmap` returns expected dimensions for 0/90/180/270 degrees.
- [ ] **Step 2: Run unit tests and verify FAIL**
- [ ] **Step 3: Implement `CameraFallbackPolicy.kt`, `CameraResultBus.kt`, `ServiceLifecycleOwner.kt`, `OverlayCameraController.kt`, and `TranslucentCameraActivity.kt`**
- [ ] **Step 4: Run unit tests and verify PASS**

---

### Task 6: Global Floating Overlay Service & Icon-Only Panel (`overlay` layer)

**Files:**
- Create: `project/app/src/main/java/com/deepseek/studyhelper/overlay/OverlayFocusController.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/overlay/OverlaySessionController.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/overlay/RegionCropView.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/overlay/FloatingOverlayService.kt`
- Create: `project/app/src/main/res/layout/overlay_floating_ball.xml`
- Create: `project/app/src/main/res/layout/overlay_query_panel.xml`
- Create: `project/app/src/main/res/drawable/` (clean vector icons + rounded translucent background drawables)
- Test: `project/app/src/test/java/com/deepseek/studyhelper/overlay/OverlayFocusControllerTest.kt`
- Test: `project/app/src/test/java/com/deepseek/studyhelper/overlay/OverlaySessionControllerTest.kt`

**Interfaces:**
- Consumes: `SettingsRepository` (Task 2), `HistoryRepository` (Task 2), `ImageProcessor` & `DeepSeekApiClient` (Task 3), `ScreenshotCoordinator` (Task 4), `OverlayCameraController` & `TranslucentCameraActivity` (Task 5).
- Produces:
  - `class OverlayFocusController` (pure focus flag logic: `onInputTapped()`, `onSendOrCloseKeyboard()`, `onMinimizeOrCollapse()`, `currentFlags(baseFlags: Int): Int`, `isFocusable(): Boolean`)
  - `class OverlaySessionController` (manages overlay mode `BALL | PANEL | CAMERA_PREVIEW | CAMERA_REVIEW`, pending image + crop rect, `ConversationTurn` list, active stream job, thinking collapse state, shortcut execution for all 3 `ShortcutActionMode`s)
  - `class FloatingOverlayService : Service()` (`START_STICKY`, `startForeground(..., FOREGROUND_SERVICE_TYPE_SPECIAL_USE | FOREGROUND_SERVICE_TYPE_CAMERA)`, static companion `start(context)` / `stop(context)` / `isRunning: StateFlow<Boolean>`)

- [ ] **Step 1: Write failing tests in `OverlayFocusControllerTest.kt` and `OverlaySessionControllerTest.kt`**
  - Verify `FLAG_NOT_FOCUSABLE` is present initially, cleared on `onInputTapped()`, restored on `onSendOrCloseKeyboard()` and `onMinimizeOrCollapse()`.
  - Verify `OverlaySessionController` executes `SCREENSHOT_AND_SEND` (captures -> streams immediately), `SCREENSHOT_AND_CROP` (captures -> awaits crop confirmation -> pre-fills prompt), `SEND_TEXT_OR_ATTACHED_IMAGE`, and resets multi-turn turns on clear.
- [ ] **Step 2: Run unit tests and verify FAIL**
- [ ] **Step 3: Implement `OverlayFocusController.kt`, `OverlaySessionController.kt`, `RegionCropView.kt`, layouts, and `FloatingOverlayService.kt`**
  Ensure top action bar and shortcut icon strip have ZERO text labels, dynamic `WindowManager.updateViewLayout` toggles focus smoothly for IME without leaving underlying app, Markwon renders streaming answers, and Scheme A `TranslucentCameraActivity` triggers cleanly if `OverlayCameraController` throws a background camera error.
- [ ] **Step 4: Run unit tests and verify PASS**

---

### Task 7: Jetpack Compose Main App (`ui` layer) & Signed Release APK Verification

**Files:**
- Create: `project/app/src/main/java/com/deepseek/studyhelper/AppContainer.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/ui/theme/Theme.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/ui/MainViewModel.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/ui/screens/DashboardScreen.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/ui/screens/SettingsShortcutsScreen.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/ui/screens/HistoryScreen.kt`
- Create: `project/app/src/main/java/com/deepseek/studyhelper/ui/MainActivity.kt`
- Modify: `project/app/proguard-rules.pro`
- Test: `project/app/src/test/java/com/deepseek/studyhelper/ui/MainViewModelTest.kt`

**Interfaces:**
- Consumes: `SettingsRepository`, `HistoryRepository`, `DeepSeekApiClient`, `ScreenshotCoordinator`, `OemHelper`, `FloatingOverlayService`.
- Produces: Complete Material 3 Compose app + `D:\Apps\DeepSeekStudyHelper\output\DeepSeekStudyHelper-release.apk`.

- [ ] **Step 1: Write failing test in `MainViewModelTest.kt`**
  Test shortcut add/update/delete/moveUp/moveDown, API key save & connection test state updates, and settings updates.
- [ ] **Step 2: Run unit test and verify FAIL**
- [ ] **Step 3: Implement `AppContainer.kt`, `Theme.kt`, `MainViewModel.kt`, all 3 Compose screens, `MainActivity.kt`, and R8 `proguard-rules.pro`**
- [ ] **Step 4: Run ALL unit tests (`./gradlew testDebugUnitTest testReleaseUnitTest`)**
  Expected: All unit tests PASS.
- [ ] **Step 5: Build self-signed Release APK & verify signature**
  Run `build-release.ps1` (`./gradlew assembleRelease`), copy signed APK to `D:\Apps\DeepSeekStudyHelper\output\DeepSeekStudyHelper-release.apk`, run `apksigner verify --verbose --print-certs` and verify exit code 0 + valid V2/V3 signature. Check `adb devices` to see if any physical device/emulator is connected for live smoke verification.

---

## Self-Review Results (Checked Against Spec)

1. **Spec coverage**: Every section of `2026-12-17-deepseek-study-helper-design.md` maps directly to Tasks 1–7 (directory layout & signing -> Task 1; settings/shortcuts/Room -> Task 2; DeepSeek multimodal SSE + ImageProcessor -> Task 3; Accessibility screenshot + vivo/realme/Xiaomi OEM guide -> Task 4; rear CameraX + Scheme A translucent fallback -> Task 5; floating ball/icon-only panel/crop/IME focus -> Task 6; Compose 3-tab UI + Release verification -> Task 7).
2. **Type consistency**: Verified `PanelShortcut`, `ShortcutActionMode`, `AppSettings`, `StreamEvent`, `ScreenshotResult`, `OemBrand`, `OverlayFocusController`, `OverlaySessionController` signatures align across task boundaries.
3. **Review Focus coverage**: All 5 high-risk failure modes have explicit unit tests in Tasks 2, 3, 4, 5, and 6.
4. **No placeholders**: Every task names exact files, interfaces, test classes, and verification commands.
