# DLNA-Android 首版设计规格

> **范围：** 将项目主仓库迁移到 `DLNA-Android`，复用 `LyricsSpeaker` 中的 UI / 歌词 / 设置能力，但**重写 DLNA 接入层**，优先使用 `telecoindlna`，若依赖不可用则回退到 `cling 2.x`。首版只服务网易云音乐投屏场景。

**目标：** 在 Android 手机上实现一个稳定的 DLNA MediaRenderer 接收端，优先满足网易云音乐的投屏播放、切歌、进度同步和歌词显示。

**架构：** 分为四层——DLNA 接入层、播放层、状态同步层、歌词/UI 层。DLNA 接入层由第三方库承担，播放层统一使用 ExoPlayer，状态同步层从 ExoPlayer 拉取并分发状态给 DLNA 回写与 ViewModel，歌词/UI 层从 `LyricsSpeaker` 迁移并保留后续动效扩展能力。

**技术栈：** Kotlin、Jetpack Compose、Hilt、ExoPlayer、Coroutines/Flow、telecoindlna（首选）/ cling 2.x（备选）。

## 1. 产品目标

首版只做以下能力：

- 设备可被发现
- 可接收网易云音乐投送
- 可正常播放
- 可暂停、恢复、停止
- 可切歌（上一首/下一首/新 URI 覆盖）
- 可 Seek
- 可展示播放进度
- 可显示歌词

不做：

- 视频
- 多设备同步
- 复杂歌词云源
- 通知栏/锁屏高级控制
- 高阶歌词动效系统

## 2. 当前仓库事实

当前 `DLNA-Android` 为空仓库（仅有 `.git` 与 `.codex`）。

可复用来源：`C:\Users\wqs\Documents\LyricsSpeaker`

### 可直接复用

- `model/LyricLine.kt`
- `model/SongInfo.kt`
- `model/PlaybackState.kt`
- `model/AnimationStyle.kt`
- `util/LrcParser.kt`
- `repository/LyricsRepository.kt`
- `repository/SettingsRepository.kt`
- `viewmodel/LyricsViewModel.kt`
- `ui/component/renderer/*`
- `ui/screen/LyricsScreen.kt`
- `ui/screen/SettingsScreen.kt`
- `ui/navigation/NavGraph.kt`
- `ui/theme/*`
- `res/xml/network_security_config.xml`
- `res/drawable/ic_notification.xml`
- `res/values/strings.xml`
- `res/values/themes.xml`

### 不直接复用

- `service/DlnaReceiverService.kt`（自研 DLNA 过重）
- `service/StreamUrlFetcher.kt`（首版不迁移）
- QPlay / SSDP / SOAP / GENA 自研逻辑

## 3. 架构设计

### 3.1 DLNA 接入层

职责：

- 注册为 `urn:schemas-upnp-org:device:MediaRenderer:1`
- 响应 `AVTransport`
- 响应 `RenderingControl`（首版仅音量基础能力）
- 处理事件订阅与回写

**不允许继续使用 `DlnaReceiverService.kt` 的自研协议栈。**

### 3.2 播放层

职责：

- 使用 ExoPlayer 播放 URI
- 播放、暂停、恢复、停止、Seek
- 提供 `positionMs`、`durationMs`、`playbackState`
- 处理缓冲、错误、完成事件

### 3.3 状态同步层

职责：

- 从 ExoPlayer 统一拉状态
- 更新 ViewModel
- 回写 DLNA 控制端状态
- 保证切歌时状态重置不残留

### 3.4 歌词/UI 层

职责：

- 使用 `LrcParser` 与 `LyricsRepository` 加载歌词
- 根据当前播放时间计算当前行与行进度
- 渲染歌词 UI
- 保留后续动效扩展入口

## 4. 模块拆分

### 4.1 `app`

- 启动入口
- 前台服务
- Compose UI
- 组装依赖

### 4.2 `core/player`

- ExoPlayer 封装
- 播放状态模型
- 播控接口

### 4.3 `core/lyrics`

- `LrcParser`
- `LyricsRepository`
- 歌词时间计算

### 4.4 `feature/renderer`

- 歌词渲染 UI
- 后续动效策略

## 5. 首版接口定义

### 5.1 `DlnaRenderer`

```kotlin
interface DlnaRenderer {
    fun start()
    fun stop()
    fun setTransportCallback(callback: DlnaTransportCallback)
}
```

### 5.2 `DlnaTransportCallback`

```kotlin
interface DlnaTransportCallback {
    fun onSetUri(uri: String, metadata: String?)
    fun onPlay()
    fun onPause()
    fun onStop()
    fun onNext()
    fun onPrevious()
    fun onSeek(positionMs: Long)
}
```

### 5.3 `PlayerController`

```kotlin
interface PlayerController {
    fun setUri(uri: String)
    fun play()
    fun pause()
    fun stop()
    fun seekTo(ms: Long)
    fun next(nextUri: String)
    fun release()
}
```

### 5.4 `PlayerState`

```kotlin
data class PlayerState(
    val playbackState: PlaybackState,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val positionMs: Long,
    val durationMs: Long,
    val errorMessage: String?
)
```

## 6. 数据流

### 6.1 投屏播放

`网易云 -> DLNA 接入层 -> 播放层 -> 状态同步层 -> ViewModel -> UI`

### 6.2 状态回写

`ExoPlayer -> position/duration/state -> DLNA 接入层 -> ViewModel`

### 6.3 切歌

`新 URI -> 停止旧播放 -> 设置新 URI -> 准备 -> 播放 -> 重置歌词 -> 刷新 UI`

## 7. 验收标准

- 局域网内 App 启动后 5 秒内可见
- 网易云推送后 3 秒内开始播放
- 暂停/恢复响应 <= 1 秒
- Seek 后 1 秒内进度正确跳转
- 上一首/下一首 2 秒内响应
- App 进度条实时更新
- 进度误差不超过 1 秒
- 切歌后歌词不残留，当前行高亮正确

## 8. 测试策略

### 8.1 手动真机测试

- 手机 A：网易云
- 手机 B：本 App
- 开发机：`adb` 连两台手机

### 8.2 链路测试

- 启动 App
- 网易云发现设备
- 推送歌曲
- 暂停/恢复/Seek
- 上一首/下一首

### 8.3 回归测试

- 快速连投 3 首
- 弱网播放
- 切歌中途再投新歌
- 无元数据歌曲

## 9. 范围外

- 视频渲染
- 云端歌词平台
- 多接收端同步
- QPlay 专属优化
- 高级锁屏控制
- 高阶歌词动效系统
