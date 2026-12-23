# VinylHiFi (`HiFi-Music-Android`)

一款免费、无广告、无登录墙、暗黑 Hi-Fi 黑胶沉浸风的 Android 原生音乐播放器。

- **视觉体系**：全局锁定暗黑沉浸风（曜石黑 `#090B10`、深灰卡片 `#11151F`、琥珀金主强调 `#E5A93B`），Android 12+ `SplashScreen` 与 `windowBackground` 同步 `#090B10`，杜绝冷启动白屏闪烁。
- **播放内核**：基于官方活跃维护的 **AndroidX Media3 `1.11.2`**（`ExoPlayer` + `MediaSessionService` + `SimpleCache` + `OkHttpDataSource`），支持真后台/锁屏持续播放、通知栏与锁屏媒体卡片、拔出耳机/断蓝牙自动暂停、音频焦点管理（来电/导航自动压低或暂停恢复）与线控/蓝牙切歌。
- **纯逻辑模块解耦**：歌词解析、M3U/JSON 歌单解析、队列状态机（含无重复 Fisher-Yates 洗牌）、曲目去重与多字段搜索、请求序号防串数据均抽离为纯 Kotlin/JVM 模块 `:core-music`，优先通过 JVM 单元测试再打包 APK。

---

## 一、技术架构

```text
HiFi-Music-Android/
├── core-music/                 # 纯 Kotlin/JVM 核心逻辑模块（无 Android 依赖，毫秒级单测）
│   ├── model/                  # Track 复合稳定键、真实音质角标解析 (AudioQualityResolver)、歌单与队列模型
│   ├── lyrics/                 # LRC 解析器（UTF-8 BOM / GBK 容错 / 多时间戳 / 双语合并 / 乱序排序 / 二分定位）
│   ├── playlist/               # M3U / M3U8 / JSON 歌单解析与导出
│   ├── queue/                  # 队列状态机（顺序 / 列表循环 / 单曲循环 / 无重复 Fisher-Yates 洗牌 / 插播 / 拖拽重排 / 删除边界）
│   └── library/                # 曲目去重（保留高音质）、短音频与目录过滤、多字段搜索、防串数据序号守卫
├── app/                        # Android 原生应用（minSdk 26 / targetSdk 35 / compileSdk 36）
│   ├── data/                   # 内置合规试音曲库、原子落盘状态库 (AtomicFile)、MediaStore 本地扫库
│   ├── player/                 # MediaSessionService、路由缓存数据源 (SimpleCache)、硬件均衡器 (AudioFX)、睡眠定时
│   ├── viewmodel/              # 单向不可变 StateFlow、错误细分恢复、持久化与队列同步
│   └── ui/                     # Jetpack Compose Material 3（发现/曲库/歌单/搜索/底部播控条/全屏黑胶与同步歌词/队列与音效面板）
└── .github/workflows/
    └── build-android.yml       # 自动单测 -> Android Lint -> 签名 Release APK -> Artifact / Tag Release
```

### 核心依赖版本（Version Catalog `gradle/libs.versions.toml`）

| 组件 | 坐标 | 版本 | 协议 |
| :--- | :--- | :--- | :--- |
| AndroidX Media3 | `androidx.media3:media3-{exoplayer,session,datasource-okhttp,database}` | `1.11.2` | Apache-2.0 |
| Jetpack Compose BOM | `androidx.compose:compose-bom` | `2026.12.00` | Apache-2.0 |
| Coil 3 | `io.coil-kt.coil3:coil-{compose,network-okhttp}` | `3.7.0` | Apache-2.0 |
| SplashScreen & Palette | `androidx.core:core-splashscreen` / `androidx.palette:palette-ktx` | `1.2.0` / `1.1.0` | Apache-2.0 |
| Kotlin / AGP / Gradle | Kotlin `2.3.21` / AGP `8.13.2` / Gradle `8.14.9` | Stable | Apache-2.0 |

---

## 二、内置合规试音曲库说明

首次启动即使本机暂无音频，也可免导入直接验证播放、双语同步歌词、队列、收藏、均衡器与离线缓存全链路。所有曲目音质角标严格来自真实文件头或轨道元数据，**绝不虚标无损/Hi-Res**：

| 曲目 | 作曲 / 演奏 | 来源与授权 | 实测真实格式与参数 | 角标 |
| :--- | :--- | :--- | :--- | :--- |
| *Goldberg Variations, BWV 988: Aria* | J. S. Bach | Public Domain · Musopen (Archive.org) | FLAC · 24-bit · 44.1 kHz · ~370 kbps | `Hi-Res` |
| *Peer Gynt Suite No. 1: I. Morning Mood* | Edvard Grieg | Public Domain · Musopen (Archive.org) | FLAC · 24-bit · 48 kHz · ~1373 kbps | `Hi-Res` |
| *The Marriage of Figaro, K. 492: Overture* | W. A. Mozart | Public Domain · Musopen (Archive.org) | MP3 · 44.1 kHz · 201 kbps VBR | `MP3 · 201k` |
| *Peer Gynt Suite No. 1: II. Åse's Death* | Edvard Grieg | Public Domain · Musopen (Archive.org) | MP3 · 44.1 kHz · 184 kbps VBR | `MP3 · 184k` |
| *In the Steppes of Central Asia* | Alexander Borodin | Public Domain · Musopen (Archive.org) | MP3 · 44.1 kHz · 186 kbps VBR | `MP3 · 186k` |
| *Egmont Overture, Op. 84* | L. van Beethoven | Public Domain · Musopen (Archive.org) | MP3 · 44.1 kHz · 190 kbps VBR | `MP3 · 190k` |
| *Obsidian Vinyl Prelude (Offline)* | VinylHiFi Studio | CC0 1.0 · 内置离线兜底音轨 (`res/raw`) | WAV · 16-bit · 22.05 kHz · 706 kbps | `WAV` |

---

## 三、CI 自动化构建与发布

仓库内置 [`.github/workflows/build-android.yml`](.github/workflows/build-android.yml)：

1. 推送至 `main`、发起 PR 或手动触发 `workflow_dispatch` 时，自动在 `ubuntu-latest`（Temurin JDK 21）上依次执行：
   - `./gradlew :core-music:test`（纯 JVM 单元测试，必须全绿）
   - `./gradlew :app:lintRelease`（Android Lint 静态检查）
   - 准备签名证书（优先使用仓库 Secrets：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`；未配置时自动生成标准 RSA-2048 自签名 Release Keystore，确保产物经过 v1/v2/v3 签名可直接安装真机）
   - `./gradlew :app:assembleRelease` + `apksigner verify` 签名验真 + `sha256sum` 生成校验文件
   - 上传 `VinylHiFi-Release-APK`（含 `.apk` 与 `.sha256`）及测试/Lint 报告 Artifact
2. 推送 `v*` 标签（如 `git tag v1.0.0 && git push origin v1.0.0`）时，自动创建 GitHub Release 并附带签名 `.apk` 与 `.sha256`。

---

## 四、真机安装与校验步骤

1. 从 GitHub Releases（或 Actions Artifact `VinylHiFi-Release-APK`）下载 `.apk` 与对应的 `.sha256` 文件；
2. 核验完整性：
   - Windows PowerShell：`Get-FileHash .\VinylHiFi-*-release.apk -Algorithm SHA256`
   - Linux / macOS：`sha256sum -c VinylHiFi-*-release.apk.sha256`
3. 通过 USB / 无线传输至 Android 8.0+（API 26+）真机，允许安装未知来源应用后直接安装即可（已含标准签名）。
4. 如需扫描本机音乐：切至「曲库 -> 本地扫描」，按系统弹窗授予音频读取权限（Android 13+ 为 `READ_MEDIA_AUDIO`，Android 12 及以下为 `READ_EXTERNAL_STORAGE`）。

---

## 五、开源协议

本项目源码基于 [MIT License](LICENSE) 开源。内置古典音频来自 Musopen 公共领域馆藏（Archive.org），离线试音音轨采用 CC0 1.0 协议。
