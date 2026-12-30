# DeepSeek Study Helper · 手机搜题助手

[简体中文](README.md) · **English**

A minimal floating Android assistant that stays on top of any app and connects directly to the **DeepSeek multimodal API** for text queries, silent accessibility screenshots, and inline rear-camera photos—without switching away from the app you are using.

**v1.0.0** is the initial release, featuring an icon-only floating panel, customizable panel shortcut icons, Android 11+ silent screenshot capture with region cropping, inline CameraX rear-camera capture with a translucent Activity fallback for restrictive OEM ROMs, and guided setup checklists for vivo, realme, and Xiaomi devices. [View bilingual changelog](CHANGELOG.md)

**[Download Release APK](https://github.com/1skybook1/DeepSeekStudyHelper/releases/latest/download/DeepSeekStudyHelper-release.apk)** · [Release Notes](https://github.com/1skybook1/DeepSeekStudyHelper/releases/latest) · [Features](#features)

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
2. Open the app (**手机搜题助手**), switch to **设置与快捷** (Settings & Shortcuts), enter your DeepSeek API key, and tap **Save** → **Test Connection**.
3. Return to **控制台** (Dashboard) and grant the required permissions:
   - Overlay (`Display over other apps`)
   - Camera
   - Notifications (Android 13+ foreground service)
   - Battery optimization exemption
   - Accessibility silent screenshot service (see OEM notes below)
4. Tap **开启悬浮助手** (Start Floating Assistant) and switch to any app to use it.

## OEM Permission Notes (vivo / realme / Xiaomi)

On Android 13+, sideloaded APKs trigger "Restricted settings" protection before Accessibility Services can be enabled. The Dashboard automatically detects the device brand and provides one-tap shortcuts:

| Brand / ROM | Key Settings |
| --- | --- |
| All Android 13+ | **App Info → ⋮ → Allow restricted settings**, then enable **手机搜题助手 - 静默截屏服务** under Accessibility |
| Xiaomi / Redmi (HyperOS / MIUI) | Enable **Display pop-up windows**, **Display pop-up windows while running in the background**, **Autostart**, and set Battery Saver to **No restrictions** |
| vivo / iQOO (OriginOS) | Enable **Floating window** and **Background pop-up**, and allow **High background power consumption** |
| realme / OPPO (realme UI / ColorOS) | Enable **Floating window**, **Auto-launch**, and **Allow full background behavior** |

## Privacy & Security

- API keys are stored locally using Android Keystore-backed `EncryptedSharedPreferences` (AES-256-GCM) and are never logged.
- Requests go directly from your device to your configured DeepSeek HTTPS endpoint with no intermediary relay server.
- The Accessibility Service declares only `android:canTakeScreenshot="true"`—it does **not** filter key events, inspect window node hierarchies, or perform gestures.
- Images are resized to a max edge of `1600px` and JPEG-compressed (`quality = 85`) before encoding to base64 data URLs.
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
- Automated verification passed: **36/36** unit tests, `assembleRelease`, `lintVitalRelease`, R8 minification/shrinking, and `apksigner` v2 signature verification. No physical device was connected during the build, so real-world verification on vivo/realme/Xiaomi devices (IME overlay behavior, accessibility capture, and Scheme A camera fallback) is recommended after installation.
