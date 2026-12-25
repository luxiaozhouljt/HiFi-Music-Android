# 星弦 (`HiFi-Music-Android`)

星弦是一款免费、无广告的 Android 音乐播放器。可以播放本机音乐，连接 Navidrome、OpenSubsonic 或 WebDAV 曲库，也可以把歌曲和专辑缓存到手机，离线收听。

---

## 一、发现与播放

**发现** 页的「随心听」优先从近期没听过的歌曲中随机选取最多 30 首。左右滑动「精选专辑」可换一组专辑，点封面打开曲目列表。右上角可以搜索歌曲、歌手和专辑，下方可查看最近播放。再次点选正在播放的歌曲会打开唱片页，保留当前进度和播放队列。

**我的** 页提供全部曲库、我喜欢的、离线与存储，以及自建和导入的歌单。在「离线与存储」里可以单独清理封面缓存。

**设置** 在「我的」右上角。这里可以添加远程曲库、扫描本机音乐、设置扫描过滤和管理通知栏播控。进入「关于星弦」可查看应用版本、简介、MIT 许可原文和上游项目致谢。

### 播放页

- 点迷你播放器进入播放页。点顶部「唱片」「歌词」或左右滑动内容区可切换视图，左上角下拉可收起播放器。歌词页可点选歌词跳转，加载结束仍无歌词时才显示导入 LRC 的入口。
- 点歌名下方的「音质」可查看音频信息。播放未缓存的 Navidrome / OpenSubsonic 歌曲时，可选择原始音质或 320、192、128 kbps，也可在自动模式下分别设置 Wi-Fi 和移动网络的音质。各曲库独立保存偏好，转码取决于服务器支持。
- 当在线转码版本无法播放时，播放器会询问是否临时改用原始音质。整首流量优先按文件大小估算，缺少大小时按原始码率和时长估算。确认后仅切换当前歌曲，保留曲库的音质偏好。
- 播放控制区可切换播放模式、上一首、下一首和播放队列。唱片页底部可加入歌单、打开均衡器、调整倍速、设置睡眠定时和缓存歌曲。加入歌单时，可以直接选歌单或新建歌单，已经收录这首歌的歌单会标出「已加入」。
- Media3 前台播放服务支持锁屏及通知栏播控、音频焦点管理、耳机断开时自动暂停和断点续播。

### 远程曲库与离线收听

- Navidrome / OpenSubsonic 使用 `search3.view` 分页同步曲库，必要时使用 `getAlbumList2`。支持同步歌词和收藏。
- WebDAV 使用 `PROPFIND` 递归扫描目录，匹配封面与同名 `.lrc` 歌词。
- 离线缓存使用 Media3 `SimpleCache` 和 `CacheWriter`，支持单曲与整张专辑。

---

## 二、手机外网连接电脑曲库（一键部署方案）

已内置完整的云服务器 + Windows 电脑一键部署脚本，详见 **[deploy/README.md](deploy/README.md)**：

1. **云服务器转发（推荐，手机免 VPN）**：运行 `deploy/vps-oneclick.sh` 一键部署 `frps`（支持无域名直连或 Caddy 自动 HTTPS），再在存有音乐的 Windows 电脑运行 `deploy/pc-windows-oneclick.ps1` 一键安装启动 `Navidrome + frpc`（含开机静默自启）；
2. **Tailscale 零服务器方案**：电脑与手机安装 [Tailscale](https://tailscale.com/) 组网后，直接在「星弦 → 我的 → 设置 → 远程曲库」添加 `http://100.x.y.z:4533`。

---

## 三、工程架构与核心依赖

```text
HiFi-Music-Android/
├── core-music/                 # 纯 Kotlin/JVM 模块（35 项单元测试）
│   ├── model/                  # Track 复合稳定键、真实音质分级、专辑/歌手分组、远程服务器配置
│   ├── remote/                 # SubsonicProtocol (MD5 鉴权/转码/歌词) & WebDavProtocol (XML PROPFIND)
│   ├── lyrics/                 # LrcParser (UTF-8 BOM / GBK / 多时间戳 / 双语合并 / 二分查找)
│   ├── playlist/               # M3U / M3U8 / JSON 解析与导出
│   ├── queue/                  # 队列状态机（顺序 / 循环 / 单曲 / Fisher-Yates 洗牌 / 插播 / 拖拽）
│   └── library/                # 高音质优先去重、短音频与目录过滤、多字段搜索、RequestSequenceGuard
├── app/                        # Android 原生应用（minSdk 26 / targetSdk 35 / compileSdk 37.1）
│   ├── data/                   # AtomicFile 原子持久化、MediaStore 扫库、Navidrome & WebDAV 客户端
│   ├── player/                 # MediaSessionService、AudioSpectrumProcessor、SimpleCache、AudioFX EQ
│   ├── viewmodel/              # 单向不可变 StateFlow、离线预缓存、精细错误恢复
│   └── ui/                     # Jetpack Compose Material 3 深色界面
└── .github/workflows/
    └── build-android.yml       # 自动单测 -> Android Lint -> 签名 Release APK -> Artifact / Tag Release
```

| 组件 | 版本 | 协议 |
| :--- | :--- | :--- |
| AndroidX Media3 (`exoplayer`, `session`, `datasource-okhttp`, `database`) | `1.11.2` | Apache-2.0 |
| Jetpack Compose BOM / Coil 3 / SplashScreen | `2026.12.00` / `3.7.0` / `1.2.0` | Apache-2.0 |
| Kotlin / AGP / Gradle | `2.5.0` / `9.5.3` / `9.6.0` | Apache-2.0 |

---

## 四、真机安装与开源协议

正式版从 [GitHub Releases](https://github.com/luxiaozhouljt/HiFi-Music-Android/releases) 下载对应的 APK 和 `.sha256` 文件，核对 SHA-256 后可在 Android 8.0 及以上设备安装。

本地运行 `./gradlew :app:assembleDebug` 可生成「星弦·测试」。测试包的应用 ID 带有 `.debug` 后缀，可与正式版共存。两个版本的设置、曲库索引和缓存各自独立。

本项目基于 [MIT License](LICENSE) 开源。
