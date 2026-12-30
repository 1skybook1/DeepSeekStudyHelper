# DeepSeek 手机搜题助手 — 正式技术设计文档

**日期**：2026-12-17  
**工程与工具链根目录**：`D:\Apps\DeepSeekStudyHelper`（纯英文路径，替代原 `D:\Apps\自建手机搜题助手`）  
**应用显示名称**：手机搜题助手（Launcher 显示中文名称，本地磁盘路径全英文以保证 Windows AAPT2/SDK 编译零报错）  
**目标平台**：Android 11+（`minSdk = 30`，`compileSdk = 35`，`targetSdk = 35`），重点适配近三年 **vivo（OriginOS）、realme（realme UI / ColorOS）、小米/红米（HyperOS / MIUI）**  
**最终交付**：自签名 Release APK + 完整 Android Kotlin 源码 + 自包含本地构建工具链

---

## 1. 核心目标与边界

### 1.1 我们要实现什么（Goals）
1. **不切出当前应用的全局悬浮体验**：在微信、阅读器、网课、题库或浏览器等任意 App 上使用悬浮窗发起文字提问、静默截屏、拍照搜题与流式查看答案，正常流程全程留在原应用内。
2. **极简纯图标悬浮界面**：悬浮面板顶部快捷栏和底部自定义快捷指令栏**全部采用纯图标**（不带文字标签），最大限度减少对屏幕内容的遮挡。
3. **配置与调用严格分离**：
   - **主应用（`MainActivity`）**：负责全部设置——API Key、Base URL、默认模型、思考模式（Thinking）开关、系统提示词（System Prompt）、自定义「面板快捷指令图标」增删改排序、权限诊断与国产 ROM 专项指引、历史记录。
   - **悬浮窗（`FloatingOverlayService`）**：**只保留询问与调用功能**，不放模型切换、系统设置入口或冗余文字。
4. **无障碍静默截屏（方案 A）**：基于 `AccessibilityService.takeScreenshot()`（Android 11+），授权后每次截屏无系统录屏确认弹窗、自动隐藏自身悬浮窗，并支持交互式框选局部裁剪。
5. **悬浮窗内嵌后置摄像头 + 方案 A 兜底**：
   - 主路径：由主界面在前台启动带有 `specialUse|camera` 类型的悬浮前台服务，在悬浮面板内直接嵌入后置 CameraX 取景框（支持闪光灯、点击对焦、快门、重拍/确认），**不切出当前应用**。
   - 兜底路径（方案 A）：仅当特定手机系统或国产 ROM（vivo/realme/小米）拦截后台开启摄像头硬件并抛出 `SecurityException` / `CameraAccessException` 时，自动拉起一个极简半透明拍照弹窗（`TranslucentCameraActivity`）完成取景后立即关闭并退回原应用，将照片送回悬浮窗继续提问。
6. **DeepSeek 多模态流式接入**：支持 `deepseek-flash`（图文视觉 + 思考模式 + SSE 流式）与 `deepseek-v4-pro`（纯文本深度推理），支持单图多轮追问。
7. **全本地自包含交付**：JDK、Android CLI、Android SDK、Gradle 缓存、项目源码、自签名 keystore 与最终签名 Release APK 全部安装于 `D:\Apps\DeepSeekStudyHelper`。

### 1.2 明确不做的范围（Non-Goals & Anti-Goals）
- **不做**前后摄像头切换（仅使用后置摄像头）。
- **不做**悬浮球自定义手势快捷键（单击仅负责展开/收起面板，拖拽负责移动贴边）。
- **不做**物理音量键等实体按键快捷键拦截（不启用 `flagRequestFilterKeyEvents`）。
- **不做** `MediaProjection` 录屏式截屏回退（按要求仅用无障碍截屏）。
- **不在**悬浮窗内放置任何设置选项、模型下拉框或动作栏文字标签。
- **不在**日志（Logcat）中明文打印 API Key、Authorization 头或 Base64 图片数据。
- **不在**未打开相机预览时占用摄像头硬件（关闭或最小化拍照面板立即 `unbindAll()` 释放硬件，熄灭隐私指示点）。

---

## 2. 系统架构与核心机制

### 2.1 目录结构规划（`D:\Apps\DeepSeekStudyHelper`）
```text
D:\Apps\DeepSeekStudyHelper\
├── toolchain\
│   ├── jdk\                  # 便携版 OpenJDK 17
│   ├── android-cli\          # Google Android CLI
│   ├── android-sdk\          # ANDROID_HOME (platforms;android-35, build-tools;35.0.0, platform-tools)
│   └── gradle-home\          # GRADLE_USER_HOME（本地依赖与 Wrapper 缓存）
├── project\                  # Android Gradle (Kotlin) 项目源码
│   ├── app\
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   ├── gradle.properties
│   └── build-release.ps1     # 一键配置本地环境变量并输出签名 Release APK
├── keystore\
│   ├── release.jks           # 自动生成的自签名 Release 密钥库
│   └── keystore.properties   # 本地签名配置
├── docs\
│   └── superpowers\
│       ├── specs\            # 本设计文档归档
│       └── plans\            # 实施计划
└── output\
    └── DeepSeekStudyHelper-release.apk   # 最终签名安装包
```

### 2.2 权限与 Android 13–16 / 国产 ROM 适配设计

| 权限 / 声明 | 用途与合规关键点 |
| :--- | :--- |
| `SYSTEM_ALERT_WINDOW` | 绘制全局悬浮球与悬浮面板（`TYPE_APPLICATION_OVERLAY`） |
| `CAMERA` | 悬浮窗内嵌或兜底拍照调用后置摄像头 |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` + `FOREGROUND_SERVICE_CAMERA` | `FloatingOverlayService` 声明 `android:foregroundServiceType="specialUse|camera"` 及 `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`，并**严格从前台 `MainActivity` 启动**，使服务进程在运行期间合法持有前台 `camera` 类型授权 |
| `BIND_ACCESSIBILITY_SERVICE` + `android:canTakeScreenshot="true"` | `ScreenCaptureAccessibilityService` 静默截屏（不声明按键拦截标志） |
| `POST_NOTIFICATIONS` | Android 13+ 展示前台常驻服务通知（保证服务不被系统静默降级或拒绝启动） |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` / 电池策略引导 | 引导用户允许后台常驻，防止 vivo / realme / 小米主动清理悬浮窗与无障碍服务 |

#### 国产三品牌（vivo / realme / 小米）专项兼容策略
在 `MainActivity` 首页通过 `Build.MANUFACTURER` / `Build.BRAND` 自动识别设备品牌，提供针对性的**一键跳转 + 图文步骤卡片**：
1. **全品牌通用（Android 13–16 侧载必经步骤）**：
   - 侧载安装 APK 后，首次开启「无障碍服务」会被系统以“受限设置”拦截。权限卡片会明确提示并附带一键打开当前应用「**应用信息页**」按钮：点击右上角 `⋮` → **允许受限设置** → 再一键直达「无障碍设置」启用“手机搜题助手”。
2. **小米 / 红米（HyperOS / MIUI）**：
   - 提示并引导开启：**显示悬浮窗**、**后台弹出界面**（关键：用于保障方案 A 相机兜底弹窗及异常恢复可被顺利唤起）、**省电策略设为“无限制”**、开启自启动（并在最近任务中锁定卡片）。
3. **vivo / iQOO（OriginOS）**：
   - 提示并引导在 i管家/应用权限中开启：**悬浮窗**、**后台弹出界面**、**允许后台高耗电**（防止切到其他应用几分钟后无障碍与悬浮球被系统回收）。
4. **realme / OPPO（realme UI / ColorOS）**：
   - 提示并引导开启：**悬浮窗**、**自启动**、**耗电管理 → 允许完全后台行为**，以及在系统限制后台打开相机时使用方案 A 透明兜底机制。

*注：各厂商隐藏权限页跳转均封装在 `try/catch` 安全工具类中，若某机型 ROM 修改了私有 Activity 类名，自动降级为打开标准系统「应用详情页」，绝不崩溃。*

---

## 3. 各功能模块详细设计

### 3.1 数据与配置层（Main App 独占管理）
1. **加密与配置存储（`SettingsRepository`）**：
   - **`EncryptedSharedPreferences`（AES256-GCM）**：安全存储 `apiKey`。
   - **普通配置项（`SharedPreferences` + `kotlinx.serialization`）**：
     - `baseUrl`：默认 `"https://api.deepseek.com"`
     - `defaultModel`：默认 `"deepseek-flash"`（可选 `"deepseek-flash"`、`"deepseek-v4-pro"` 或自定义模型 ID）
     - `visionFallbackModel`：默认 `"deepseek-flash"`（当用户默认选了纯文本模型 `deepseek-v4-pro` 但发起了截屏/拍照提问时，自动路由至该视觉模型，并在回答区顶部以微弱小标提示实际模型）
     - `thinkingEnabled`：`Boolean`，默认 `true`
     - `systemPrompt`：默认预置适合搜题解题、翻译与图文解析的中文提示词（支持用户自由修改）
     - `maxTokens`：`Int`，默认 `4096`
     - `overlayOpacity`：`Float`，默认 `0.94f`（可在应用内微调悬浮卡片透明度）
     - `shortcuts`：`List<PanelShortcut>`（默认预置 3 个常用快捷图标：解题、翻译、总结；全部可在应用内增删改排序）
2. **自定义「面板快捷指令图标」模型（`PanelShortcut`）**：
   ```kotlin
   @Serializable
   data class PanelShortcut(
       val id: String,
       val iconKey: String,           // 映射内置精选矢量图标库（纯图标展示在悬浮面板）
       val settingName: String,       // 仅在主应用设置列表中显示的名称，悬浮窗不渲染文字
       val promptText: String,        // 发送给 DeepSeek 的指令文本
       val actionMode: ShortcutActionMode
   )

   enum class ShortcutActionMode {
       SCREENSHOT_AND_SEND,           // 点图标 -> 静默截屏 -> 自动附带此指令立即发送
       SCREENSHOT_AND_CROP,           // 点图标 -> 静默截屏 -> 进入框选裁剪并预填此指令
       SEND_TEXT_OR_ATTACHED_IMAGE    // 若面板已有待发图片则带图发送该指令，否则直接纯文字发送
   }
   ```
3. **本地历史数据库（`HistoryDatabase` - Room）**：
   - 字段：`id`、`timestamp`、`prompt`、`model`、`imageThumbnailPath`、`reasoningText`、`answerText`。
   - 缩略图保存至应用私有目录 `filesDir/history_thumbs/`，自动保留最近 100 条以防长期积累占用过多手机存储（支持单条删除与一键清空）。

---

### 3.2 全局悬浮窗系统（`FloatingOverlayService`）
采用原生 Android View + ViewBinding 挂载于 `WindowManager`，以获得最稳定的软键盘弹出控制、`TextureView` 相机兼容性和极低内存开销。

#### 状态 1：悬浮球态
- 约 `46dp` 圆形半透明图标按钮，带 `FLAG_NOT_FOCUSABLE | FLAG_LAYOUT_IN_SCREEN`。
- 支持屏幕任意拖拽，松手自动贴附左/右屏幕边缘并记忆位置。
- **交互**：单击展开提问面板（按需求不绑定双击/长按等手势快捷键）。

#### 状态 2：悬浮提问面板（纯调用、零设置项）
紧凑型圆角半透明卡片（宽度约占屏宽 88%，高度随内容自适应并限制上限防遮挡，支持通过顶栏拖动移动位置）：

```text
┌──────────────────────────────────────┐
│ ⠿  [📸]  [📷]  [🗑]  [—]  [✕]        │ <- 顶部纯图标操作栏 + 拖拽条（无任何文字）
├──────────────────────────────────────┤
│ ┌──────────────────────────────────┐ │
│ │ [图片预览 / 手动框选裁剪框]       │ │ <- 仅在截屏或拍照后显示；带[全图/重选][移除]图标
│ └──────────────────────────────────┘ │
│  [可折叠：思考过程 ...]               │ <- 当模型返回 reasoning_content 时出现
│  DeepSeek 流式回答内容（可复制/滚动）  │ <- 右上角附极小[停止]或[复制]纯图标按钮
├──────────────────────────────────────┤
│ [💡] [🌐] [📝] [➕...]               │ <- 用户在设置里自设的「面板快捷指令图标」（纯图标）
│ [ 输入文字追问或直接提问...    ] [➤]  │ <- 点击输入时动态聚焦弹出输入法，不切出当前App
└──────────────────────────────────────┘
```

- **顶部纯图标栏（5 个核心图标，无文字）**：
  1. `📸` 静默截屏
  2. `📷` 悬浮拍照
  3. `🗑` 清空当前图片与上下文（开启新一轮提问）
  4. `—` 最小化回悬浮球（保留当前对话结果，再点悬浮球可继续看或追问）
  5. `✕` 关闭悬浮助手服务（退出悬浮窗与前台服务）
- **输入法不切出原 App 的焦点切换机制**：
  - 面板平时带有 `FLAG_NOT_FOCUSABLE`，保证底层正在用的 App（如题库、视频、聊天框）保持活动态不失焦。
  - 用户点击面板内输入框时：拦截 `OnTouch` → 通过 `windowManager.updateViewLayout()` 临时移除 `FLAG_NOT_FOCUSABLE` 并设置 `SOFT_INPUT_ADJUST_RESIZE` → `EditText.requestFocus()` + 唤起软键盘。
  - 发送消息、点击面板外区域、按返回键（重写根容器 `dispatchKeyEvent` 拦截 `KEYCODE_BACK`）或最小化时：隐藏软键盘并立即恢复 `FLAG_NOT_FOCUSABLE`。

#### 状态 3：悬浮内嵌后置拍照模式
- 点击顶栏 `📷` 后，预览区域就地展开 4:3 后置摄像头实时取景框（CameraX `PreviewView` 设置为 `COMPATIBLE` / `TextureView` 模式，避免 `SurfaceView` 在悬浮窗层级异常）。
- **无前后摄切换按钮**，仅提供 3 个纯图标按钮：`[⚡ 闪光灯开关]`、`[⚪ 拍照快门]`、`[↩ 取消返回]`；支持轻触画面对焦。
- 拍完后定格预览，显示 `[↺ 重拍]` 与 `[✓ 使用照片]` 纯图标；确认或取消后立即解绑 CameraX 释放摄像头。
- **方案 A 兼容兜底**：若 `ProcessCameraProvider` / `CameraManager` 在该设备上因后台限制抛出 `SecurityException`、`CameraAccessException` 或预览初始化超时，自动平滑拉起 `TranslucentCameraActivity`（透明背景浮层式极简后置拍照弹窗），用户按下快门确认后立即 `finish()` 并将照片回调给悬浮面板，无需再次点击。

---

### 3.3 静默截屏引擎（`ScreenCaptureAccessibilityService`）
- 配置 `android:canTakeScreenshot="true"`，**不配置**按键过滤。
- 执行流程：
  1. 防抖保护（距上次截屏不足 1000ms 时自动排队或提示，规避系统 `ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT` 错误）。
  2. 通知 `FloatingOverlayService` 将悬浮窗根视图设为 `View.INVISIBLE`，通过 `Choreographer.getInstance().postFrameCallback` 等待下一帧刷新（确保截屏画面干净不含悬浮窗遮挡）。
  3. 调用 `takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, callback)`。
  4. 在回调中通过 `Bitmap.wrapHardwareBuffer(hardwareBuffer, colorSpace)?.copy(ARGB_8888, false)` 转存软件位图，并在 `finally` 中立即 `hardwareBuffer.close()` 防止内存泄漏。
  5. 无论成功或失败，立即恢复悬浮窗 `View.VISIBLE`。
  6. 若为无障碍未开启状态，在悬浮面板内显示简洁提示条（仅当用户主动点击提示条上的跳转按钮时才进入设置页，避免意外切出当前应用）。

---

### 3.4 DeepSeek API 多模态客户端（`DeepSeekApiClient`）
- **请求地址**：`${baseUrl.trimEnd('/')}/chat/completions`（默认 `https://api.deepseek.com/chat/completions`），Header 携带 `Authorization: Bearer <apiKey>`。
- **图片预处理（`ImageProcessor`）**：
  - 若用户在截屏/拍照后拉动了裁剪框，先按映射比例裁剪 `Bitmap`；
  - 将长边等比缩放至最大 `1600px`，以 JPEG 质量 `85` 压缩编码为 `data:image/jpeg;base64,...`；
  - 图片严格放在 `role: "user"` 的 `content` 数组中（包含 `image_url` 与 `text` 两块），完全符合 DeepSeek API 规范。
- **模型与思考模式**：
  - 若用户启用 Thinking Mode，请求体附带 `"thinking": {"type": "enabled"}`（关闭时为 `"disabled"`）。
  - 若当前请求含图片且默认模型为纯文本模型（如 `deepseek-v4-pro`），自动改用配置的视觉模型（默认 `deepseek-flash`）。
- **SSE 流式解析与多轮追问**：
  - 使用 OkHttp 发起流式请求，逐行解析 `data: {...}`，分别将 `delta.reasoning_content`（思考过程）与 `delta.content`（正文回答）实时推送给悬浮面板；遇到 `[DONE]` 结束并写入本地 Room 历史记录。
  - 面板内维护当前会话上下文列表（包含首轮图文或纯文与后续追问），点击顶栏 `🗑` 图标即重置上下文。

---

### 3.5 主应用界面（`MainActivity` - Jetpack Compose + Material 3）
底部导航 3 个标签页：
1. **控制台**：
   - 悬浮助手主开关卡片（点击即在前台启动/停止 `FloatingOverlayService`，状态联动实时同步）。
   - 权限体检列表：逐项检测「悬浮窗权限」、「无障碍截屏服务」、「后置相机权限」、「通知权限」、「电池优化白名单」。
   - **vivo / realme / 小米 专属设置引导卡片**：根据当前手机品牌展示对应的权限开启路径与一键跳转按钮（包含 Android 13+“允许受限设置”详细指引）。
2. **快捷键与设置**：
   - **DeepSeek API 设置**：API Key（加密存储、支持明暗文切换与一键连通性测试）、Base URL、默认模型选择、Thinking 思考模式开关、System Prompt 编辑、悬浮窗透明度调节。
   - **面板快捷指令图标管理**：可视化列表展示已添加的快捷键（含设置用名称、选定图标、Prompt 内容、触发动作模式），支持新增、编辑、删除及上下排序；提供清晰矢量图标网格供挑选。
3. **历史记录**：
   - 查看历史搜题/图文问答记录，支持点开大图/详情、一键复制答案、单条删除与清空。

---

## 4. 构建与自签名 Release APK 规范

- 全工具链与项目位于 `D:\Apps\DeepSeekStudyHelper`，通过脚本注入局部环境变量 `JAVA_HOME`、`ANDROID_HOME`、`GRADLE_USER_HOME`，避免污染全局路径。
- 启用 R8 代码压缩与混淆规则（保留 `kotlinx.serialization` DTO、OkHttp、Room、CameraX 反射类）。
- 使用 `keytool` 生成自签名密钥库 `D:\Apps\DeepSeekStudyHelper\keystore\release.jks`，配置于 Gradle `signingConfigs.release`。
- 产出 `D:\Apps\DeepSeekStudyHelper\output\DeepSeekStudyHelper-release.apk`，并通过 `apksigner verify --verbose` 校验 V2/V3 签名通过。

---

## 5. 交由实现阶段决定的细粒度事项
- 悬浮窗内回答区 Markdown 轻量渲染方案（如引入 `Markwon` 或内置样式解析器处理加粗、代码块与公式文本）。
- 矢量图标库具体选型（Material Icons Extended 中精选适合搜题/翻译/总结/代码/公式的图标集）。
- Gradle、AGP、Kotlin、CameraX、OkHttp 与 Room 的具体兼容版本号锁定（与 SDK 35 匹配）。
