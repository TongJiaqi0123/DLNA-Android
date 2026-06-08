# DLNA-Android 模块解释文档

## 项目概述

DLNA-Android 是一个 Android DLNA 音乐投屏接收器应用。它将 Android 设备变成一个 DLNA MediaRenderer（媒体渲染器），可以接收局域网内 DLNA 控制点（如 QQ 音乐、网易云音乐等）推送的音乐，并在设备上播放，同时展示歌词动效。

### 核心使用场景

1. 打开应用，设备自动在局域网中广播为 "DMR (设备型号)"
2. 在手机/电脑的音乐 App 中选择 "投送到此设备"
3. 音乐开始在 Android 设备上播放，屏幕显示卡拉 OK 风格的歌词动效

---

## 模块架构

```
DLNA-Android/
├── app/                    # 应用主模块（入口 + UI + 播放器实现）
├── core/                   # 核心库模块
│   ├── dlna/               #   基础设施（HTTP 服务器、日志、工具类）
│   ├── dmr/                #   DLNA 渲染器协议层（UPnP 服务、状态机）
│   ├── lyrics/             #   歌词解析
│   └── player/             #   播放器抽象
├── feature/                # 功能特性模块
│   └── renderer/           #   歌词渲染动效
└── tests/                  # 测试模块
    ├── core/lyrics/        #   歌词解析测试
    └── core/player/        #   播放器控制器测试
```

### 模块依赖关系

```
app
 ├── core:dlna      （基础设施）
 ├── core:dmr       （DLNA 协议）  → 依赖 core:dlna
 ├── core:lyrics    （歌词解析）
 ├── core:player    （播放器抽象）
 └── feature:renderer（歌词动效）  → 依赖 core:lyrics
```

---

## 模块详解

### 1. `core:dlna` — 基础设施层

**包名**: `com.android.cast.dlna.core`

提供整个 DLNA 模块的基础能力，不包含任何 DLNA 协议逻辑。

| 文件 | 职责 |
|------|------|
| `Logger.kt` | 统一日志工具，所有日志带 `DLNA_` 前缀，支持级别过滤、惰性消息、自定义 Printer |
| `Utils.kt` | 工具类：获取 WiFi IP 地址、WiFi 名称、URI 转文件路径 |
| `http/HttpServer.kt` | HTTP 服务器接口 + `LocalServer` 包装类（委托模式） |
| `http/HttpLocalServer.kt` | Jetty 和 NanoHTTPD 两种 HTTP 服务器实现 |
| `http/ContentResourceServlet.kt` | Jetty Servlet，将本地文件路径映射为 HTTP 资源 |

**关键设计**:
- HTTP 服务器用于向 DLNA 控制点提供媒体文件的网络访问（控制点需要通过 HTTP 下载媒体流）
- 提供 Jetty（功能完整）和 NanoHTTPD（轻量备选）两种实现

---

### 2. `core:dmr` — DLNA 渲染器协议层

**包名**: `com.android.cast.dlna.dmr`

基于 [Cling](https://4thline.org/) UPnP 框架实现 DLNA MediaRenderer 设备，是整个项目最复杂的模块。

| 文件 | 职责 |
|------|------|
| `DLNARendererService.kt` | **核心服务**：注册 UPnP 设备、管理三个 UPnP 服务、通知状态变化 |
| `BaseRendererActivity.kt` | Activity 基类，自动绑定/解绑渲染器服务 |
| `RenderControl.kt` | 播放控制接口 + `RenderState` 状态枚举 + `CastAction` 指令数据类 |
| `service/RendererInterface.kt` | `AvTransportControl` 和 `AudioControl` 接口定义 |
| `service/AVTransportController.kt` | **AV 传输控制器**：处理播放/暂停/停止/跳转/切歌指令 |
| `service/AVTransportServiceImpl.java` | Cling 框架的 AVTransport 服务桥接（Java，因 Cling 泛型体系） |
| `service/DmrTransport.java` | Cling 状态机载体，连接状态机与播放控制器 |
| `service/DmrTransportStates.java` | Cling 状态机四个状态类（NoMediaPresent/Stopped/Playing/Paused） |
| `service/AudioRenderController.kt` | 音量控制器，DLNA 0-100 百分比 ↔ Android 系统音量映射 |
| `service/AudioRenderServiceImpl.kt` | Cling 框架的 RenderingControl 服务桥接 |
| `service/DlnaPositionTracker.kt` | 播放位置追踪器，解决切歌瞬间 position 闪跳问题 |

**关键设计**:
- **状态机模式**: Cling 框架使用状态机管理 AVTransport 状态（NoMediaPresent → Stopped → Playing ↔ Paused）
- **LastChange 机制**: 状态变化通过 LastChange 事件推送给控制点，而非等待控制点轮询
- **位置追踪器**: 解决播放器在切歌瞬间返回 position=0 导致控制点进度条闪跳的问题

**DLNA 协议交互流程**:
```
控制点 → setAVTransportURI(uri) → 设置媒体
控制点 → play()                 → 开始播放
渲染器 → LastChange(PLAYING)    → 通知状态
渲染器 → LastChange(position)   → 每秒通知进度
控制点 → pause()                → 暂停
控制点 → seek(target)           → 跳转
控制点 → stop()                 → 停止
```

---

### 3. `core:lyrics` — 歌词解析

**包名**: `com.dlna.android.core.lyrics`

纯逻辑模块，无 Android 依赖，负责解析 LRC 格式歌词。

| 文件 | 职责 |
|------|------|
| `LyricLine.kt` | 歌词行数据模型（time + text） |
| `LrcParser.kt` | LRC 格式解析器，支持 `[mm:ss.xx]` 时间标签 |

**LRC 格式示例**:
```
[00:12.50]Hello World
[00:15.00]Second Line
```

---

### 4. `core:player` — 播放器抽象

**包名**: `com.dlna.android.core.player`

定义播放器的接口和数据模型，不包含具体实现。

| 文件 | 职责 |
|------|------|
| `PlayerController.kt` | 播放控制器接口（setUri/play/pause/stop/seekTo/next/release） |
| `PlayerState.kt` | 播放器状态快照 data class（驱动 UI 更新） |
| `PlaybackState.kt` | 播放状态枚举（IDLE/PREPARING/PLAYING/PAUSED/STOPPED/TRANSITIONING/ERROR） |

**设计意图**: 将播放器抽象为接口，app 模块提供 ExoPlayer 实现，测试时用 Fake 实现替换。

---

### 5. `app` — 应用主模块

**包名**: `com.dlna.android`

应用的入口和核心业务逻辑所在。

| 文件 | 职责 |
|------|------|
| `DlnaAndroidApp.kt` | Application 类，Hilt 依赖注入容器入口 |
| `MainActivity.kt` | 主界面，启动 DLNA 服务，显示"等待连接"提示 |
| `service/PlayerRendererActivity.kt` | **播放界面**：ExoPlayer 管理、DLNA 指令处理、歌词获取、UI 渲染 |
| `lyrics/LyricsFetcher.kt` | 通过网易云音乐 API 获取歌词（支持搜索和 ID 直取） |
| `player/PlayerAdapter.kt` | 播放器抽象接口（ExoPlayer 的抽象层） |
| `player/ExoPlayerAdapter.kt` | PlayerAdapter 的 ExoPlayer 实现 |
| `player/ExoPlayerController.kt` | 播放控制器实现，状态通过 StateFlow 驱动 UI |
| `player/PositionScheduler.kt` | 位置轮询调度器接口 |
| `player/HandlerPositionScheduler.kt` | 基于 Android Handler 的轮询实现 |
| `ui/theme/Color.kt` | 主题颜色定义 |
| `ui/theme/Theme.kt` | Compose 暗色主题配置 |

**关键设计**:
- **双层播放器抽象**: `PlayerAdapter`（底层引擎抽象）+ `RenderControl`（DLNA 协议层抽象）
- **歌词获取**: 通过网易云音乐搜索 API + 歌词 API，内置内存缓存
- **Watchdog 超时保护**: 30 秒无 DLNA 指令自动停止播放，防止控制点断开后无限播放

---

### 6. `feature:renderer` — 歌词渲染动效

**包名**: `com.dlna.android.feature.renderer`

基于 Jetpack Compose Canvas 的歌词动效渲染模块。

| 文件 | 职责 |
|------|------|
| `LyricsRenderer.kt` | 歌词渲染入口，根据当前时间定位歌词行并计算进度 |
| `KaraokeRenderer.kt` | 卡拉 OK 模式：逐字高亮 + 发光效果 + 背景粒子 |
| `FadeRenderer.kt` | 淡入淡出模式：整行渐显渐隐 |
| `AnimationStyle.kt` | 动画风格枚举 |
| `Color.kt` | 颜色常量定义（主题色 + 各模式专用色） |
| `DrawScopeExt.kt` | Canvas 扩展函数（背景粒子绘制） |

**动画实现**:
- 卡拉 OK：将歌词拆分为单个字符，根据 `lineProgress` 逐字符判断是否高亮，高亮字符背后绘制半透明光晕圆
- 淡入淡出：整行透明度在行首 10% 和行尾 10% 区间内线性渐变

---

### 7. `tests/` — 测试模块

| 测试文件 | 覆盖范围 |
|----------|----------|
| `tests/core/lyrics/LrcParserTest.kt` | LRC 解析器：正常格式、空文本、无内容行、未排序 |
| `tests/core/player/ExoPlayerControllerTest.kt` | 播放控制器：状态流转、位置轮询、错误处理 |

---

## 技术栈

| 技术 | 用途 |
|------|------|
| Kotlin / Java | 主要开发语言 |
| Jetpack Compose | UI 框架（歌词动效 + 播放界面） |
| ExoPlayer (Media3) | 媒体播放引擎 |
| Cling (4thline) | UPnP/DLNA 协议栈 |
| Jetty / NanoHTTPD | 本地 HTTP 服务器 |
| Ktor | HTTP 客户端（歌词 API 请求） |
| Hilt | 依赖注入 |
| StateFlow | 响应式状态管理 |

## 数据流概览

```
DLNA 控制点（QQ音乐）
    │
    ▼ UPnP 协议
Cling 框架
    │
    ▼ 状态机转换
DmrTransportStates
    │
    ▼ 方法调用
AVTransportController
    │
    ▼ 转发指令
RenderControl (ExoPlayerRenderControl)
    │
    ▼ 操作播放器
ExoPlayer ──→ 扬声器输出
    │
    ▼ 回调
PlayerRendererActivity
    │
    ├──→ 更新 Compose State → UI 重组（歌词动效 + 进度条）
    ├──→ LastChange 通知 → 控制点状态同步
    └──→ LyricsFetcher → 网易云 API → 歌词数据
```
