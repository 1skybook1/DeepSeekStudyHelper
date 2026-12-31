# 手机搜题助手 · DeepSeek Study Helper

**简体中文** · [English](README.en.md)

在 Android 任意应用上层使用极简悬浮窗，直接调用 **DeepSeek 多模态 API** 完成文字提问、无障碍静默截屏搜题和后置摄像头内嵌拍照，全程不切出当前正在使用的应用。

**v1.1.0** 更新了首页、设置、历史和悬浮窗。现在可以按题目或回答搜索历史，先测试连接再保存密钥，也能在发送失败后继续编辑原问题。[查看中英文版本说明](CHANGELOG.md)

**[下载 Android 安装包](https://github.com/1skybook1/DeepSeekStudyHelper/releases/latest/download/DeepSeekStudyHelper-release.apk)** · [查看发行说明](https://github.com/1skybook1/DeepSeekStudyHelper/releases/latest) · [功能概览](#功能概览)

## 界面预览

以下是 Android 本地渲染的示例，使用模拟权限状态和示例问答。

<p>
  <img src="docs/screenshots/home.png" alt="首页" width="23%" />
  <img src="docs/screenshots/settings.png" alt="设置" width="23%" />
  <img src="docs/screenshots/history.png" alt="历史记录" width="23%" />
  <img src="docs/screenshots/dark.png" alt="深色模式" width="23%" />
</p>
<img src="docs/screenshots/overlay.png" alt="悬浮面板" width="352" />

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
2. 在 **首页 → DeepSeek API** 填入密钥，点 **测试连接** 检查模型列表是否可访问，点 **保存** 生效。也可在 **设置** 中编辑。测试成功仅表明接口返回了模型列表。
3. 点 **允许显示悬浮窗** 并完成授权。返回首页后，点 **开启悬浮助手**。切换到题目所在应用，轻点悬浮球即可打字提问。
4. 使用截屏或拍照时，再分别开启 **截屏搜题** 或 **拍照搜题**。通知和电池选项在 **后台运行** 中。
5. 长按悬浮面板的图标可以查看用途。**截屏直发会立即发送整屏**，只想发送部分内容时请用截屏按钮框选。换题时点清空图标，避免把之前的对话一并发送。
6. 在 **历史** 搜索题目或回答，点开记录可以复制、查看思考过程或删除。最近 100 条记录保存在本机。

从仓库 v1.0.0 升级时直接覆盖安装即可。调试版使用独立包名 `com.deepseek.studyhelper.debug`，不共享正式版的数据和权限。

## 国产系统权限适配（vivo / realme / 小米）

侧载安装 APK 后，Android 13+ 默认会对无障碍服务启用“受限设置”保护。在 **首页 → 后台运行 → 系统设置指引** 可查看品牌对应的操作步骤和跳转按钮。

| 品牌 / 系统 | 关键设置项 |
| --- | --- |
| 通用（Android 13+） | **应用信息 → 右上角 ⋮ → 允许受限设置**，然后再前往「无障碍」开启 **手机搜题助手 - 静默截屏服务** |
| 小米 / 红米（HyperOS / MIUI） | 开启 **显示悬浮窗**、**后台弹出界面**、**自启动**，并将省电策略设为 **无限制** |
| vivo / iQOO（OriginOS） | 在 i管家/权限管理开启 **悬浮窗**、**后台弹出界面**，在耗电管理中允许 **后台高耗电** |
| realme / OPPO（realme UI / ColorOS） | 开启 **悬浮窗**、**允许应用自启动**，在耗电管理中选择 **允许完全后台行为** |

## 隐私与安全

- API Key 使用 Android Keystore（`EncryptedSharedPreferences` / AES-256-GCM）本地加密保存，不会明文写入普通配置或日志。
- 默认直连 DeepSeek。自定义 HTTPS 接口会收到密钥、提问和所附图片，请仅使用你信任的服务。
- 无障碍服务仅声明 `android:canTakeScreenshot="true"`，**不**监听按键、**不**读取界面节点内容、**不**执行模拟点击。
- 选区缩略图只保留选区内容。截图和照片在发送前等比压缩至长边最大 `1600px`（JPEG 85%）后发送，不保留未压缩原图在日志中。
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
- v1.1.0 已通过 47 项自动化测试、`assembleRelease`、`lintVitalRelease`、R8 和 APK v2 签名验证。Debug Lint 有 44 条警告、0 个错误。网络测试使用模拟服务，尚未用真实密钥或真机验证悬浮窗输入、截屏和各品牌后台相机。
