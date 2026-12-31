# DeepSeek Study Helper · 手机搜题助手

[简体中文](README.md) · **English**

A minimal floating Android assistant that stays on top of any app and connects directly to the **DeepSeek multimodal API** for text queries, silent accessibility screenshots, and inline rear-camera photos—without switching away from the app you are using.

**v1.1.0** refreshes Home, Settings, History and the floating panel. Search local questions and answers, test a connection before saving it, and recover a draft after a failed send. [Read the bilingual changelog](CHANGELOG.md)

**[Download Release APK](https://github.com/1skybook1/DeepSeekStudyHelper/releases/latest/download/DeepSeekStudyHelper-release.apk)** · [Release Notes](https://github.com/1skybook1/DeepSeekStudyHelper/releases/latest) · [Features](#features)

## UI previews

These Android renders use sample permissions and example questions. The app interface is in Simplified Chinese.

<p>
  <img src="docs/screenshots/home.png" alt="Home" width="23%" />
  <img src="docs/screenshots/settings.png" alt="Settings" width="23%" />
  <img src="docs/screenshots/history.png" alt="History" width="23%" />
  <img src="docs/screenshots/dark.png" alt="Dark mode" width="23%" />
</p>
<img src="docs/screenshots/overlay.png" alt="Floating panel" width="352" />

## Features

| Module | Details |
| --- | --- |
| Global Floating Overlay | Edge-snapping floating ball that expands into a compact translucent panel on tap. Top bar contains pure icons only (screenshot, camera, clear, minimize, close). Tapping the input field dynamically toggles `FLAG_NOT_FOCUSABLE` so the IME opens over the current app without leaving it. |
| Panel Shortcut Icons | Configure icon, internal note name, prompt text, trigger mode (`screenshot & send`, `screenshot & crop`, or `current image / text`), and display order inside the main app. The overlay displays icon-only buttons with zero settings clutter. |
| Silent Screenshot Capture | Uses Android 11+ `AccessibilityService.takeScreenshot()` (no `MediaProjection` prompt). Temporarily hides the overlay during capture and supports an interactive crop box before sending. |
| Inline Rear Camera (+ Scheme A Fallback) | Embeds CameraX `PreviewView` (`TextureView` / `COMPATIBLE` mode) inside the panel with flash toggle, tap-to-focus, shutter, and retake/confirm (rear camera only, no front/back toggle). Automatically falls back to a minimal `TranslucentCameraActivity` only if the OS/OEM blocks background camera access. |
| DeepSeek Multimodal Streaming | OpenAI-compatible `https://api.deepseek.com/chat/completions` client with SSE streaming, collapsible `reasoning_content` thinking block, Markwon Markdown rendering (throttled during streaming), and auto-routing from text-only `deepseek-v4-pro` to a vision-capable model (`deepseek-flash`) when an image is attached. |
| Settings & Local History | API key encrypted via `EncryptedSharedPreferences`. Configurable Base URL, model ID, thinking toggle, system prompt, overlay opacity, and connection test. Room database keeps the latest 100 Q&A records with automatic thumbnail cleanup. |

> By design, this app does **not** include floating-ball custom gesture bindings, hardware volume-key interception, or `MediaProjection` screen recording.

## Installation & First-Time Setup

- **Requirements**: Android 11+ (`minSdk = 30`, `compileSdk / targetSdk = 35`). Prioritized for recent **vivo (OriginOS)**, **realme (realme UI / ColorOS)**, and **Xiaomi (HyperOS / MIUI)** devices.
- **Signing**: The release APK is self-signed with APK Signature Scheme v2.

1. Download **`DeepSeekStudyHelper-release.apk`** from the latest Release and install it on your phone.
2. From **首页 (Home) → DeepSeek API**, enter your key. Tap **测试连接 (Test)** to check model list access and **保存 (Save)** to apply changes. You can also edit the connection from **设置 (Settings)**.
3. Tap **允许显示悬浮窗** to allow display over other apps. Return to Home and tap **开启悬浮助手**. Switch to a question and tap the floating ball to start typing.
4. Enable **截屏搜题** for screenshots or **拍照搜题** for photos when needed. Notification and battery controls are under **后台运行**.
5. Long-press an icon to see its label. **Instant-send shortcuts transmit the entire screen.** Use the screenshot button to crop first. Clear the conversation before starting an unrelated question.
6. In **历史 (History)**, search the latest 100 local entries by question or answer. Expand an entry to copy its answer, read its reasoning or delete it.

Install the release APK over v1.0.0 from this repository. Debug builds use `com.deepseek.studyhelper.debug` with separate data and permissions.

## OEM Permission Notes (vivo / realme / Xiaomi)

On Android 13+, sideloaded APKs trigger "Restricted settings" protection before Accessibility Services can be enabled. Open **首页 → 后台运行 → 系统设置指引** for the device-specific guide and shortcuts.

| Brand / ROM | Key Settings |
| --- | --- |
| All Android 13+ | **App Info → ⋮ → Allow restricted settings**, then enable **手机搜题助手 - 静默截屏服务** under Accessibility |
| Xiaomi / Redmi (HyperOS / MIUI) | Enable **Display pop-up windows**, **Display pop-up windows while running in the background**, **Autostart**, and set Battery Saver to **No restrictions** |
| vivo / iQOO (OriginOS) | Enable **Floating window** and **Background pop-up**, and allow **High background power consumption** |
| realme / OPPO (realme UI / ColorOS) | Enable **Floating window**, **Auto-launch**, and **Allow full background behavior** |

## Privacy & Security

- API keys are stored locally using Android Keystore-backed `EncryptedSharedPreferences` (AES-256-GCM) and are never logged.
- DeepSeek is the default endpoint. A custom HTTPS endpoint receives your API key, questions and attachments. Choose a service you trust.
- The Accessibility Service declares only `android:canTakeScreenshot="true"`—it does **not** filter key events, inspect window node hierarchies, or perform gestures.
- New thumbnails of cropped images contain only the selected area. Images are resized to a max edge of `1600px` and JPEG-compressed (`quality = 85`) before encoding to base64 data URLs.
- No private signing keys or `keystore.properties` files are committed to this repository.

## Build from Source

### Prerequisites

- JDK 17
- Android SDK 35 (`platforms;android-35`, `build-tools;35.0.1`, `platform-tools`)
- On Windows, place the project in a **pure ASCII path** (such as `D:\Apps\DeepSeekStudyHelper`) to avoid AAPT2 non-ASCII path issues.

### Commands

1. Copy `keystore.properties.example` to `keystore/keystore.properties` and point it to your own `.jks` keystore.
2. Set `sdk.dir=<path-to-android-sdk>` in `project/local.properties`.
3. Run unit tests and build the signed release APK:

```powershell
# With a self-contained layout matching project/build-release.ps1
powershell -ExecutionPolicy Bypass -File .\project\build-release.ps1

# Or directly via Gradle Wrapper inside project/
cd project
.\gradlew.bat testDebugUnitTest assembleRelease
```

The built APK is written to `project/app/build/outputs/apk/release/app-release.apk`.

## Docs & Verification Status

- [Technical Design Spec](docs/superpowers/specs/2026-12-17-deepseek-study-helper-design.md)
- [Implementation Plan](docs/superpowers/plans/2026-12-17-deepseek-study-helper-plan.md)
- v1.1.0 passed 47 automated tests, `assembleRelease`, `lintVitalRelease`, R8 and APK v2 signature verification. Debug lint reported 44 warnings and zero errors. Network tests used mock responses. Verification with live credentials and on-device keyboard, accessibility and camera tests remain open.
