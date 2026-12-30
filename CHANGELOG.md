# Changelog / 版本说明

## v1.0.0 · 2026-12-25

### 中文

**手机搜题助手 Android 首个正式版本。** 在任意应用上层通过纯图标悬浮窗调用 DeepSeek 多模态 API 进行文字提问、无障碍静默截屏与后置摄像头拍照，无需切出当前应用。

#### 核心功能
- 全局可拖拽贴边悬浮球与紧凑悬浮提问面板，顶栏与底部自定义快捷栏均为**纯图标**设计，无多余文字和设置项干扰。
- 输入文字时动态切换 `FLAG_NOT_FOCUSABLE`，直接在当前应用上方弹出系统软键盘。
- 基于 `AccessibilityService.takeScreenshot()` 实现 Android 11+ 无障碍静默截屏，自动隐藏悬浮窗并支持交互式框选局部裁剪。
- 悬浮窗内嵌 CameraX 后置相机（闪光灯、点击对焦、拍照、重拍/确认，无前后摄切换）；若系统/国产 ROM 拦截后台开相机，自动隐藏悬浮窗并拉起 **方案 A** 半透明弹窗（`TranslucentCameraActivity`）兜底返回。
- 接入 DeepSeek OpenAI 兼容接口，默认 `deepseek-flash`（图文 + Thinking 思考过程 + SSE 流式），支持 `deepseek-v4-pro` 纯文本推理及发图自动切换视觉模型。
- 主应用包含 **控制台**（权限体检与 vivo / realme / 小米专项引导）、**设置与快捷**（加密 API Key、模型/提示词/透明度、面板快捷指令图标增删改排序）和 **历史记录**（Room 自动保留最近 100 条并清理缩略图）。

#### 质量与稳定性
- 修复了独立代码审查发现的兜底相机遮挡、Android 12–16 前台服务生命周期、SSE JSON `null` 字段解析、CameraX 异步绑定竞态、主线程图像解码/编码/Markdown 节流、非法 Base URL 防崩溃、Keystore 损坏恢复及取消流清理等问题。
- 本地验证：36/36 单元测试通过，`assembleRelease` + `lintVitalRelease` + R8 + `apksigner` V2 签名校验通过。

---

### English

**Initial Android release of DeepSeek Study Helper (`手机搜题助手`).** Query DeepSeek multimodal AI over any foreground app via an icon-only floating overlay using text, silent accessibility screenshots, or inline rear-camera photos—without leaving your current app.

#### Highlights
- Edge-snapping floating ball and compact translucent query panel with **icon-only** top action bar and bottom customizable shortcut strip (zero settings clutter inside the overlay).
- Dynamic `FLAG_NOT_FOCUSABLE` focus switching allows typing with the soft keyboard directly over the underlying app.
- Android 11+ silent screenshots via `AccessibilityService.takeScreenshot()` with automatic overlay hiding and interactive region cropping.
- Inline rear-only CameraX preview (`TextureView` / `COMPATIBLE` mode) with flash toggle, tap-to-focus, shutter, and retake/confirm, plus automatic Scheme A `TranslucentCameraActivity` fallback when OEM ROMs block background camera access.
- Streaming DeepSeek API client (`deepseek-flash` vision + thinking + SSE, optional `deepseek-v4-pro` text mode with automatic vision routing when images are attached).
- Main Compose app with 3 tabs: **Dashboard** (permission checks + vivo / realme / Xiaomi checklists), **Settings & Shortcuts** (encrypted API key, model/prompt/opacity settings, shortcut icon CRUD & reordering), and **History** (Room DB retaining the latest 100 records).

#### Stability & Verification
- Fixed all Critical and Important issues found in final code review: overlay occlusion during camera fallback, Android 12–16 FGS lifecycle & broadcast stop action, SSE JSON `null` parsing, CameraX async bind/unbind race, off-main-thread bitmap decode/encode/thumbnail I/O, throttled streaming Markdown rendering, malformed Base URL handling, corrupted Keystore recovery, and dangling turn cleanup on cancel.
- Verified with 36/36 passing unit tests, `assembleRelease`, `lintVitalRelease`, R8 shrinking, and `apksigner` v2 verification.
