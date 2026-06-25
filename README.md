# DLNA-Android

> 将 Android 设备变成 DLNA 音视频投屏接收器，支持 7 种歌词动效渲染。

<p align="center">
  <img src="https://img.shields.io/badge/Android-26%2B-brightgreen?logo=android" />
  <img src="https://img.shields.io/badge/Kotlin-1.9-blue?logo=kotlin" />
  <img src="https://img.shields.io/badge/Compose-BOM--2023.10-purple?logo=jetpackcompose" />
  <img src="https://img.shields.io/badge/ExoPlayer--Media3-1.2.1-red" />
  <img src="https://img.shields.io/badge/License-Apache--2.0-blue" />
</p>

## 功能特性

### DLNA 投屏接收

- 自动注册为局域网 DLNA MediaRenderer 设备
- 支持 QQ 音乐、网易云音乐、foobar2000 等控制点推送
- 完整的 AVTransport / RenderingControl / ConnectionManager 服务
- 音量控制、播放/暂停/跳转/切歌
- 支持 HTTP URL 和本地文件投屏

### 媒体播放

- 基于 ExoPlayer (Media3) 的播放引擎
- 支持 DASH / HLS / SmoothStreaming 流媒体
- 音频投屏 + 视频投屏双模式
- 播放状态实时同步给 DLNA 控制点

### 歌词系统

- 自动从网易云音乐获取歌词（按歌名搜索或歌曲 ID）
- LRC 格式解析，支持时间标签
- 内存缓存，避免重复请求

### 7 种歌词动效

点击歌词区域即可切换模式，选择自动保存。

| 模式 | 效果 |
|------|------|
| **悬浮透明** | 纯黑背景，当前行大字居中，上下各 1 行预览 |
| **情绪歌词** | 深色渐变背景循环过渡，歌词带发光和呼吸动画 |
| **专辑封面** | 模糊封面背景，封面靠右旋转，歌词在左 |
| **卡拉OK** | 深蓝黑背景，左右交替逐字渐进填充高亮 |
| **水波涟漪** | 深蓝背景，同心圆水波扩散，金色光点漂浮 |
| **壁炉火焰** | 真实壁炉视频循环播放背景 |
| **水墨琉璃** | 浅色宣纸背景，墨色字，淡墨水渍流动装饰 |

### 其他

- 沉浸式全屏显示
- 无歌词时显示时间控件
- 每种模式进度条颜色自动匹配风格
- 歌曲信息栏与歌词背景统一
- 自适应字体：长歌词自动缩小字号，完整显示

## 截图

> TODO: 添加截图/GIF

## 系统要求

- Android 8.0+ (API 26)
- 局域网 WiFi 连接
- 控制端：QQ 音乐、网易云音乐等支持 DLNA 的 App

## 构建

```bash
# 克隆仓库
git clone https://github.com/your-username/DLNA-Android.git
cd DLNA-Android

# Debug 构建
./gradlew :app:assembleDebug

# 安装到设备
adb install app/build/outputs/apk/debug/app-debug.apk
```

### 环境要求

| 工具 | 版本 |
|------|------|
| Android Studio | Hedgehog (2023.1) 或更高 |
| JDK | 17 |
| Android SDK | API 34 |
| Kotlin | 1.9.20 |
| Gradle | 8.5 |

## 项目结构

```
DLNA-Android/
├── app/                     # 应用主模块
│   └── service/
│       ├── PlayerRendererActivity.kt   # 音频投屏 + 歌词动效
│       └── VideoRendererActivity.kt    # 视频投屏
├── core/
│   ├── dlna/                # HTTP 服务器、WiFi 工具
│   ├── dmr/                 # DLNA 渲染器协议层 (Cling UPnP)
│   ├── lyrics/              # LRC 歌词解析器
│   └── player/              # 播放器抽象层
├── feature/
│   └── renderer/            # 7 种歌词动效渲染器 (Compose Canvas)
└── tests/                   # 单元测试
```

## 技术栈

- **语言**: Kotlin 1.9
- **UI**: Jetpack Compose + Material3
- **播放器**: ExoPlayer (Media3) 1.2.1
- **DLNA**: Cling (4thline) 2.1.1
- **HTTP**: Jetty 8.1 / NanoHTTPD 2.3.1
- **网络**: Ktor Client 2.3.0
- **DI**: Dagger Hilt 2.48
- **图片**: Coil Compose 2.5.0

## 使用方法

1. 安装 APK 到 Android 设备
2. 确保设备与控制端（手机/电脑）在同一 WiFi 网络
3. 打开 App，设备自动注册为 DLNA 渲染器
4. 在控制端 App 中选择该设备作为投屏目标
5. 播放音乐/视频，歌词自动获取并显示
6. 点击歌词区域切换 7 种动效模式

## 贡献

欢迎提交 Issue 和 Pull Request！

## 许可证

```
Copyright 2026

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
