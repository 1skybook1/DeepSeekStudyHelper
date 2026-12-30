# 手机搜题助手 · DeepSeek Study Helper

**简体中文** · [English](README.en.md)

在 Android 任意应用上层使用极简悬浮窗，直接调用 **DeepSeek 多模态 API** 完成文字提问、无障碍静默截屏搜题和后置摄像头内嵌拍照，全程不切出当前正在使用的应用。

**v1.0.0** 首个正式发布版：实现纯图标悬浮面板、面板快捷指令图标、Android 11+ 无障碍静默截屏（支持框选裁剪）、后置 CameraX 取景（含国产 ROM 方案 A 半透明兜底）与 vivo / realme / 小米专项权限指引。[查看中英文版本说明](CHANGELOG.md)

A lightweight floating Android AI study assistant over other apps. Version 1.0.0 introduces an icon-only overlay panel, silent accessibility screenshots with region cropping, inline rear-camera capture with translucent fallback, and streaming DeepSeek multimodal Q&A.

**[下载 Android 安装包](https://github.com/1skybook1/DeepSeekStudyHelper/releases/latest/download/DeepSeekStudyHelper-release.apk)** · [查看发行说明](https://github.com/1skybook1/DeepSeekStudyHelper/releases/latest) · [功能概览](#功能概览)

## 功能概览

| 模块 | 说明 |
| --- | --- |
| 全局悬浮窗（不切出原 App） | 默认贴边吸附悬浮球，单击展开紧凑卡片；顶栏仅保留纯图标（截屏、拍照、清空、最小化、关闭）；点击输入框动态切换焦点，直接在当前应用上方弹出输入法 |
| 面板快捷指令图标 | 在主应用内自定义图标、备注名、提示词与触发模式（截屏直发 / 截屏框选 / 当前图或纯文）并自由排序；悬浮面板底部仅展示纯图标，零设置项干扰 |
| 无障碍静默截屏 | 基于 `AccessibilityService.takeScreenshot()`（Android 11+），截屏前自动隐藏悬浮窗，零系统录屏确认弹窗，支持手动框选局部区域后发送 |
| 后置内嵌拍照（方案 A 兜底） | 在悬浮面板内嵌 CameraX `TextureView` 后置取景框（支持闪光灯、点击对焦、拍照、重拍/确认，无前后摄切换）；若被系统/ROM 拦截后台开相机，自动隐藏悬浮窗并拉起极简半透明弹窗拍照返回 |
| DeepSeek 多模态流式接入 | 兼容 `https://api.deepseek.com/chat/completions`，默认使用 `deepseek-flash`（图文 + Thinking 思考过程 + SSE 流式），支持切换 `deepseek-v4-pro`（纯文本）并在附带图片时自动路由至视觉模型 |
| 配置与本地记录 | API Key 通过 `EncryptedSharedPreferences` 加密保存；支持自定义 Base URL、System Prompt、悬浮窗透明度与连接测试；本地 Room 数据库自动保留最近 100 条图文问答历史 |

> 本项目刻意**不实现**悬浮球自定义手势快捷键、实体音量键拦截与 `MediaProjection` 录屏截屏，保持权限最小化与极简屏幕占用。

## 安装与首次配置

- **系统要求**：Android 11+（`minSdk = 30`，`compileSdk / targetSdk = 35`），重点适配近三年 **vivo / realme / 小米** 手机。
- **安装包说明**：发行版 APK 为自签名 Release 包（APK Signature Scheme v2），未上架应用商店。

1. 下载发行版中的 **`DeepSeekStudyHelper-release.apk`** 并安装到手机。
2. 打开 **「手机搜题助手」**，切到 **「设置与快捷」** 标签页，填入你的 DeepSeek API Key，点击 **「保存密钥与地址」** → **「测试连通性」**。
3. 切回 **「控制台」**，按体检列表依次授予：
   - 悬浮窗权限（显示在其他应用上层）
   - 后置相机权限
   - 通知权限（Android 13+ 前台常驻服务）
   - 电池优化白名单（防后台查杀）
   - 无障碍静默截屏服务（见下方侧载解锁步骤）
4. 点击 **「开启悬浮助手」**，切到微信、浏览器或网课应用即可使用。

## 国产系统权限适配（vivo / realme / 小米）

侧载安装 APK 后，Android 13+ 默认会对无障碍服务启用“受限设置”保护。主应用控制台会自动识别当前品牌并提供一键跳转按钮：

| 品牌 / 系统 | 关键设置项 |
| --- | --- |
| 通用（Android 13+） | **应用信息 → 右上角 ⋮ → 允许受限设置**，然后再前往「无障碍」开启 **手机搜题助手 - 静默截屏服务** |
| 小米 / 红米（HyperOS / MIUI） | 开启 **显示悬浮窗**、**后台弹出界面**、**自启动**，并将省电策略设为 **无限制** |
| vivo / iQOO（OriginOS） | 在 i管家/权限管理开启 **悬浮窗**、**后台弹出界面**，在耗电管理中允许 **后台高耗电** |
| realme / OPPO（realme UI / ColorOS） | 开启 **悬浮窗**、**允许应用自启动**，在耗电管理中选择 **允许完全后台行为** |

## 隐私与安全

- API Key 使用 Android Keystore（`EncryptedSharedPreferences` / AES-256-GCM）本地加密保存，不会明文写入普通配置或日志。
- 应用直连你配置的 DeepSeek HTTPS 接口，不经过任何第三方中转服务器。
- 无障碍服务仅声明 `android:canTakeScreenshot="true"`，**不**监听按键、**不**读取界面节点内容、**不**执行模拟点击。
- 截图与照片默认经裁剪并等比压缩至长边最大 `1600px`（JPEG 85%）后发送，不保留未压缩原图在日志中。
- 仓库中不包含任何签名私钥或 `keystore.properties`。

## 从源码构建

### 环境要求

- JDK 17
- Android SDK 35（`platforms;android-35`、`build-tools;35.0.1`、`platform-tools`）
- Windows 建议将工程置于**纯英文路径**（如 `D:\Apps\DeepSeekStudyHelper`），避免 Windows 下 AAPT2 处理中文路径出错。

### 步骤

1. 复制根目录的 `keystore.properties.example` 到 `keystore/keystore.properties`，并填入你自己的签名密钥库路径与密码（或使用 `keytool` 生成自签名 `.jks`）。
2. 在 `project/local.properties` 配置 `sdk.dir=<你的 Android SDK 路径>`。
3. 运行单元测试与构建签名 Release APK：

```powershell
# 使用本地自包含工具链（如目录结构与 project/build-release.ps1 一致）
powershell -ExecutionPolicy Bypass -File .\project\build-release.ps1

# 或在 project/ 目录下直接调用 Gradle Wrapper
cd project
.\gradlew.bat testDebugUnitTest assembleRelease
```

输出文件位于 `project/app/build/outputs/apk/release/app-release.apk`。

## 文档与验证状态

- [技术设计文档](docs/superpowers/specs/2026-12-17-deepseek-study-helper-design.md)
- [实施计划](docs/superpowers/plans/2026-12-17-deepseek-study-helper-plan.md)
- 当前版本已在本地完成 **36/36** 单元测试、`assembleRelease`、`lintVitalRelease`、R8 压缩混淆及 `apksigner` V2 签名校验。由于构建机未连接真机，悬浮窗输入法、无障碍截屏及 vivo / realme / 小米后台相机兜底体验仍需在实机上进一步验证。
