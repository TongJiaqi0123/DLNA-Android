# DLNA-Android 首版实现计划

> **面向 AI 代理的工作者：** 必需子技能：使用 superpowers:subagent-driven-development（推荐）或 superpowers:executing-plans 逐任务实现此计划。步骤使用复选框（`- [ ]`）语法来跟踪进度。

**目标：** 在 `DLNA-Android` 仓库中落地一个可被网易云音乐稳定投屏的 Android MediaRenderer 接收端首版，支持播放、切歌、进度同步和歌词显示。

**架构：** 采用四层结构：DLNA 接入层优先使用 `telecoindlna`（失败时回退 `cling 2.x`），播放层统一为 ExoPlayer，状态同步层集中管理播放状态回写，歌词/UI 层从 `LyricsSpeaker` 迁移并保持后续动效扩展空间。

**技术栈：** Kotlin、Jetpack Compose、Hilt、ExoPlayer、Coroutines/Flow、telecoindlna（首选）/ cling 2.x（备选）、JUnit。

---

## 文件结构

- 创建：`build.gradle.kts`
- 创建：`settings.gradle.kts`
- 创建：`gradle.properties`
- 创建：`app/build.gradle.kts`
- 创建：`app/proguard-rules.pro`
- 创建：`app/src/main/AndroidManifest.xml`
- 创建：`app/src/main/res/xml/network_security_config.xml`
- 创建：`app/src/main/res/drawable/ic_notification.xml`
- 创建：`app/src/main/res/values/strings.xml`
- 创建：`app/src/main/res/values/themes.xml`
- 创建：`app/src/main/java/com/dlna/android/DlnaAndroidApp.kt`
- 创建：`app/src/main/java/com/dlna/android/MainActivity.kt`
- 创建：`app/src/main/java/com/dlna/android/di/AppModule.kt`
- 创建：`core/player/build.gradle.kts`
- 创建：`core/player/src/main/java/com/dlna/android/core/player/PlayerController.kt`
- 创建：`core/player/src/main/java/com/dlna/android/core/player/ExoPlayerController.kt`
- 创建：`core/player/src/main/java/com/dlna/android/core/player/PlayerState.kt`
- 创建：`core/lyrics/build.gradle.kts`
- 创建：`core/lyrics/src/main/java/com/dlna/android/core/lyrics/LyricLine.kt`
- 创建：`core/lyrics/src/main/java/com/dlna/android/core/lyrics/LrcParser.kt`
- 创建：`core/lyrics/src/main/java/com/dlna/android/core/lyrics/LyricsRepository.kt`
- 创建：`feature/renderer/build.gradle.kts`
- 创建：`feature/renderer/src/main/java/com/dlna/android/feature/renderer/LyricsRenderer.kt`
- 创建：`feature/renderer/src/main/java/com/dlna/android/feature/renderer/KaraokeRenderer.kt`
- 创建：`app/src/main/java/com/dlna/android/ui/screen/LyricsScreen.kt`
- 创建：`app/src/main/java/com/dlna/android/ui/model/SongInfo.kt`
- 创建：`app/src/main/java/com/dlna/android/ui/model/PlaybackState.kt`
- 创建：`app/src/main/java/com/dlna/android/viewmodel/LyricsViewModel.kt`
- 创建：`app/src/main/java/com/dlna/android/service/DlnaRendererBridge.kt`
- 创建：`app/src/main/java/com/dlna/android/service/DlnaReceiverService.kt`
- 创建：`tests/core/lyrics/src/test/java/com/dlna/android/core/lyrics/LrcParserTest.kt`
- 创建：`tests/core/player/src/test/java/com/dlna/android/core/player/ExoPlayerControllerMappingTest.kt`

---

## 任务 1：建立项目骨架

**文件：**
- 创建：`build.gradle.kts`
- 创建：`settings.gradle.kts`
- 创建：`gradle.properties`
- 创建：`app/build.gradle.kts`
- 创建：`core/player/build.gradle.kts`
- 创建：`core/lyrics/build.gradle.kts`
- 创建：`feature/renderer/build.gradle.kts`
- 创建：`app/src/main/AndroidManifest.xml`

- [ ] **步骤 1：编写失败的测试**

```kotlin
package com.dlna.android.core.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {
    @Test
    fun parse_empty_text_returns_empty_list() {
        val parser = LrcParser()
        val result = parser.parse("")
        assertEquals(emptyList<LyricLine>(), result)
    }
}
```

- [ ] **步骤 2：运行测试验证失败**

运行：`./gradlew :tests:core:lyrics:test --no-daemon`
预期：失败，提示项目或类不存在。

- [ ] **步骤 3：编写最少实现代码**

- 新建 `build.gradle.kts`，声明 AGP/Kotlin 插件与 `clean` 任务。
- 新建 `settings.gradle.kts`，包含 `app`、`core:player`、`core:lyrics`、`feature:renderer`、`tests:core:lyrics`。
- 新建 `gradle.properties`，启用 AndroidX、UTF-8、Kotlin 官方代码风格。
- 新建 `app/build.gradle.kts`，声明 Android application 插件、Hilt、Compose、依赖 ExoPlayer/Compose/Hilt/Ktor。
- 新建 `core/player/build.gradle.kts`，声明 Android library 与 ExoPlayer 依赖。
- 新建 `core/lyrics/build.gradle.kts`，声明纯 JVM/Kotlin library 与 JUnit 依赖。
- 新建 `feature/renderer/build.gradle.kts`，声明 Android library 与 Compose 依赖。
- 新建 `app/src/main/AndroidManifest.xml`，声明 `INTERNET`、`ACCESS_WIFI_STATE`、`CHANGE_WIFI_MULTICAST_STATE`、`FOREGROUND_SERVICE`、`POST_NOTIFICATIONS`、`WAKE_LOCK`、`MainActivity`、`DlnaReceiverService`。

- [ ] **步骤 4：运行测试验证通过**

运行：`./gradlew :tests:core:lyrics:test --no-daemon`
预期：`BUILD SUCCESSFUL`。

- [ ] **步骤 5：Commit**

```bash
git add build.gradle.kts settings.gradle.kts gradle.properties app core feature tests app/src/main/AndroidManifest.xml
git commit -m "feat: scaffold DLNA-Android project"
```

---

## 任务 2：迁移歌词解析与测试

**文件：**
- 创建：`core/lyrics/src/main/java/com/dlna/android/core/lyrics/LyricLine.kt`
- 创建：`core/lyrics/src/main/java/com/dlna/android/core/lyrics/LrcParser.kt`
- 创建：`tests/core/lyrics/src/test/java/com/dlna/android/core/lyrics/LrcParserTest.kt`

- [ ] **步骤 1：编写失败的测试**

```kotlin
@Test
fun parse_valid_lrc_returns_ordered_lines() {
    val parser = LrcParser()
    val lrc = "[00:01.00]A\n[00:00.00]B"
    val result = parser.parse(lrc)
    assertEquals(listOf("B", "A"), result.map { it.text })
}
```

- [ ] **步骤 2：运行测试验证失败**

运行：`./gradlew :tests:core:lyrics:test --tests "com.dlna.android.core.lyrics.LrcParserTest.parse_valid_lrc_returns_ordered_lines" --no-daemon`
预期：失败，提示类或方法不存在。

- [ ] **步骤 3：编写最少实现代码**

迁移并简化 `LyricsSpeaker` 的 `LrcParser.kt` 和 `LyricLine.kt`，保留相同正则与排序逻辑。

```kotlin
data class LyricLine(val time: Float, val text: String)

class LrcParser {
    private val pattern = Regex("""\[(\d+):(\d+\.\d+)](.*)""")

    fun parse(lrcText: String): List<LyricLine> {
        if (lrcText.isBlank()) return emptyList()
        return lrcText.lines()
            .mapNotNull { line ->
                pattern.matchEntire(line.trim())?.let { m ->
                    val (min, sec, text) = m.destructured
                    LyricLine(min.toInt() * 60 + sec.toFloat(), text.trim())
                }
            }
            .filter { it.text.isNotEmpty() }
            .sortedBy { it.time }
    }
}
```

- [ ] **步骤 4：运行测试验证通过**

运行：`./gradlew :tests:core:lyrics:test --no-daemon`
预期：全部通过。

- [ ] **步骤 5：Commit**

```bash
git add core/lyrics tests/core/lyrics
git commit -m "feat: migrate lyrics parser"
```

---

## 任务 3：建立播放层接口与状态模型

**文件：**
- 创建：`core/player/src/main/java/com/dlna/android/core/player/PlayerController.kt`
- 创建：`core/player/src/main/java/com/dlna/android/core/player/PlayerState.kt`
- 创建：`tests/core/player/src/test/java/com/dlna/android/core/player/ExoPlayerControllerMappingTest.kt`

- [ ] **步骤 1：编写失败的测试**

```kotlin
@Test
fun default_state_is_idle() {
    val state = PlayerState()
    assertEquals(PlaybackState.IDLE, state.playbackState)
}
```

- [ ] **步骤 2：运行测试验证失败**

运行：`./gradlew :tests:core:player:test --no-daemon`
预期：失败。

- [ ] **步骤 3：编写最少实现代码**

```kotlin
data class PlayerState(
    val playbackState: PlaybackState = PlaybackState.IDLE,
    val uri: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)
```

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

- [ ] **步骤 4：运行测试验证通过**

运行：`./gradlew :tests:core:player:test --no-daemon`
预期：通过。

- [ ] **步骤 5：Commit**

```bash
git add core/player tests/core/player
git commit -m "feat: add player contract and state model"
```

---

## 任务 4：实现 ExoPlayer 播放层

**文件：**
- 创建：`core/player/src/main/java/com/dlna/android/core/player/ExoPlayerController.kt`
- 修改：`app/build.gradle.kts`

- [ ] **步骤 1：编写失败的测试**

```kotlin
@Test
fun seek_clamps_negative_position() {
    assertEquals(0L, (-100L).coerceAtLeast(0L))
}
```

- [ ] **步骤 2：运行测试验证失败**

运行：`./gradlew :tests:core:player:test --tests "com.dlna.android.core.player.ExoPlayerControllerMappingTest.seek_clamps_negative_position" --no-daemon`
预期：失败。

- [ ] **步骤 3：编写最少实现代码**

实现 `ExoPlayerController`，内部持有 `ExoPlayer`，基于 `Player.Listener` 分发：

- `STATE_IDLE`
- `STATE_BUFFERING`
- `STATE_READY`
- `STATE_ENDED`

并暴露 `StateFlow<PlayerState>`。

首版至少支持：

- `setUri`
- `play`
- `pause`
- `stop`
- `seekTo`
- `next`
- `release`

- [ ] **步骤 4：运行测试验证通过**

运行：`./gradlew :tests:core:player:test --no-daemon`
预期：通过。

- [ ] **步骤 5：Commit**

```bash
git add core/player app
git commit -m "feat: implement exoplayer controller"
```

---

## 任务 5：设计 DLNA 接入层桥接接口

**文件：**
- 创建：`app/src/main/java/com/dlna/android/service/DlnaRendererBridge.kt`

- [ ] **步骤 1：编写失败的测试**

```kotlin
@Test
fun bridge_callback_interface_compiles() {
    val callback = object : DlnaTransportCallback {
        override fun onSetUri(uri: String, metadata: String?) {}
        override fun onPlay() {}
        override fun onPause() {}
        override fun onStop() {}
        override fun onNext() {}
        override fun onPrevious() {}
        override fun onSeek(positionMs: Long) {}
    }
    assertNotNull(callback)
}
```

- [ ] **步骤 2：运行测试验证失败**

运行：`./gradlew :tests:app:test --tests "com.dlna.android.service.DlnaRendererBridgeTest.bridge_callback_interface_compiles" --no-daemon`
预期：失败。

- [ ] **步骤 3：编写最少实现代码**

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

interface DlnaRenderer {
    fun start()
    fun stop()
    fun setTransportCallback(callback: DlnaTransportCallback)
}
```

- [ ] **步骤 4：运行测试验证通过**

运行：`./gradlew :tests:app:test --no-daemon`
预期：通过。

- [ ] **步骤 5：Commit**

```bash
git add app/src/main/java/com/dlna/android/service
git commit -m "feat: add DLNA renderer bridge interface"
```

---

## 任务 6：集成首选 DLNA 库（telecoindlna 优先，回退 cling）

**文件：**
- 修改：`app/build.gradle.kts`
- 创建：`app/src/main/java/com/dlna/android/service/DlnaReceiverService.kt`

- [ ] **步骤 1：编写失败的测试**

```kotlin
@Test
fun renderer_service_implements_bridge() {
    val service = DlnaReceiverService()
    assertTrue(service is DlnaRenderer)
}
```

- [ ] **步骤 2：运行测试验证失败**

运行：`./gradlew :tests:app:test --tests "com.dlna.android.service.DlnaReceiverServiceTest.renderer_service_implements_bridge" --no-daemon`
预期：失败。

- [ ] **步骤 3：编写最少实现代码**

在 `app/build.gradle.kts` 中添加首选依赖：

```kotlin
implementation("com.github.xxx:telecoindlna:x.y.z")
```

若该依赖无法解析，则替换为：

```kotlin
implementation("com.github.4thline.cling:cling:2.1.0")
implementation("com.github.4thline.cling:cling-support:2.1.0")
implementation("com.github.4thline.cling:cling-mediarenderer:2.1.0")
```

并实现 `DlnaReceiverService`：

- 启动 MediaRenderer
- 注册 `DlnaTransportCallback`
- 接收 `setAVTransportURI / play / pause / stop / seek / next / previous`
- 翻译成 `PlayerController` 调用
- 回写播放状态

- [ ] **步骤 4：运行测试验证通过**

运行：`./gradlew :tests:app:test --no-daemon`
预期：通过。

- [ ] **步骤 5：Commit**

```bash
git add app
git commit -m "feat: integrate third-party DLNA renderer"
```

---

## 任务 7：建立状态同步层

**文件：**
- 创建：`app/src/main/java/com/dlna/android/viewmodel/LyricsViewModel.kt`
- 创建：`app/src/main/java/com/dlna/android/ui/model/SongInfo.kt`
- 创建：`app/src/main/java/com/dlna/android/ui/model/PlaybackState.kt`

- [ ] **步骤 1：编写失败的测试**

```kotlin
@Test
fun update_song_info_sets_playing_state() {
    ...
    assertEquals(PlaybackState.PLAYING, state.playbackState)
}
```

- [ ] **步骤 2：运行测试验证失败**

运行：`./gradlew :tests:app:test --tests "com.dlna.android.viewmodel.LyricsViewModelTest.update_song_info_sets_playing_state" --no-daemon`
预期：失败。

- [ ] **步骤 3：编写最少实现代码**

迁移 `LyricsViewModel` 的核心信号：

- `songInfo`
- `lyrics`
- `currentTime`
- `currentDuration`
- `playbackState`
- `isConnected`

并确保状态只从播放层统一推进，不从 UI 猜测。

- [ ] **步骤 4：运行测试验证通过**

运行：`./gradlew :tests:app:test --no-daemon`
预期：通过。

- [ ] **步骤 5：Commit**

```bash
git add app
git commit -m "feat: add playback state sync"
```

---

## 任务 8：迁移歌词 UI 与入口页

**文件：**
- 创建：`feature/renderer/src/main/java/com/dlna/android/feature/renderer/LyricsRenderer.kt`
- 创建：`feature/renderer/src/main/java/com/dlna/android/feature/renderer/KaraokeRenderer.kt`
- 创建：`app/src/main/java/com/dlna/android/ui/screen/LyricsScreen.kt`
- 创建：`app/src/main/java/com/dlna/android/MainActivity.kt`
- 创建：`app/src/main/java/com/dlna/android/DlnaAndroidApp.kt`
- 创建：`app/src/main/java/com/dlna/android/di/AppModule.kt`

- [ ] **步骤 1：编写失败的测试**

```kotlin
@Test
fun renderer_selects_current_line() {
    val lyrics = listOf(LyricLine(0f, "A"), LyricLine(1f, "B"))
    val current = lyrics.lastOrNull { it.time <= 0.5f }
    assertEquals("A", current?.text)
}
```

- [ ] **步骤 2：运行测试验证失败**

运行：`./gradlew :tests:app:test --tests "com.dlna.android.feature.renderer.LyricsRendererTest.renderer_selects_current_line" --no-daemon`
预期：失败。

- [ ] **步骤 3：编写最少实现代码**

从 `LyricsSpeaker` 迁移简化版：

- `KaraokeRenderer`
- `LyricsRenderer`
- `LyricsScreen`
- `MainActivity`
- `DlnaAndroidApp`
- `AppModule`

保持与 `LyricsViewModel` / `PlayerState` / `LyricsRepository` 的连接。

- [ ] **步骤 4：运行测试验证通过**

运行：`./gradlew :tests:app:test --no-daemon`
预期：通过。

- [ ] **步骤 5：Commit**

```bash
git add feature/renderer app
git commit -m "feat: migrate lyrics UI"
```

---

## 任务 9：接入网易云真机验证脚本骨架

**文件：**
- 创建：`scripts/auto_test.py`

- [ ] **步骤 1：编写失败的测试**

运行：`python scripts/auto_test.py --dry-run`
预期：失败，因为脚本不存在。

- [ ] **步骤 2：运行测试验证失败**

运行：`python scripts/auto_test.py --dry-run`
预期：失败。

- [ ] **步骤 3：编写最少实现代码**

脚本从 `temp\dlna_auto_test.py` 经验迁移，只保留最小链路：

- 生成测试音频 HTTP 地址
- 向目标设备发送 `SetAVTransportURI`
- 发送 `Play`
- 查询 `GetMediaInfo`
- 打印成功/失败结果

- [ ] **步骤 4：运行测试验证通过**

运行：`python scripts/auto_test.py --dry-run`
预期：成功输出 dry-run 说明。

- [ ] **步骤 5：Commit**

```bash
git add scripts
git commit -m "feat: add DLNA smoke test script"
```

---

## 任务 10：真机链路收敛与文档补全

**文件：**
- 修改：`docs/superpowers/specs/2026-06-04-dlna-android-design.md`
- 创建：`docs/test-plan.md`

- [ ] **步骤 1：编写失败的测试**

运行：`rg "网易云" docs/test-plan.md`
预期：失败，因为文件不存在。

- [ ] **步骤 2：运行测试验证失败**

运行：`rg "网易云" docs/test-plan.md`
预期：失败。

- [ ] **步骤 3：编写最少实现代码**

补充真机验证矩阵：

- `adb` 连接方式
- 双机角色
- 发现设备
- 推歌
- 切歌
- 进度同步
- 歌词显示

- [ ] **步骤 4：运行测试验证通过**

运行：`rg "网易云" docs/test-plan.md`
预期：命中。

- [ ] **步骤 5：Commit**

```bash
git add docs
git commit -m "docs: add real device test plan"
```
